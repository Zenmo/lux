package energy.lux.engine.holonalgorithms;

import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.IntStream;

/**
 * BatteryScheduler
 */
public class BatteryScheduler {
    private static final double stateOfChargeMargin_kWh = 0.001;

    protected static class ChargingStep {
        public Integer chargeTimeStep_n;
        public double addedPower_kW;

        ChargingStep(Integer chargeTimeStep_n, double addedPower_kW) {
            this.chargeTimeStep_n = chargeTimeStep_n;
            this.addedPower_kW = addedPower_kW;
        }
    }

    protected static class ChargingDischargingStep {
        public Integer chargeTimeStep_n;
        public Integer dischargeTimeStep_n;
        public double addedChargePower_kW;
        public double addedDischargePower_kW;

        ChargingDischargingStep(
                Integer chargeTimeStep_n,
                Integer dischargeTimeStep_n,
                double addedChargePower_kW,
                double addedDischargePower_kW
        ) {
            this.chargeTimeStep_n = chargeTimeStep_n;
            this.dischargeTimeStep_n = dischargeTimeStep_n;
            this.addedChargePower_kW = addedChargePower_kW;
            this.addedDischargePower_kW = addedDischargePower_kW;
        }
    }

    /**
     * Returns the battery profile, not the total load (unlike FlexAssetScheduler).
     */
    public static double[] scheduleWrapper(
            double[] previousLoadProfile_kW,
            VirtualBattery battery,
            VirtualMarket market,
            double timeStep_h,
            double priceSpreadThreshold_eurpMWh
    ) {
        if (battery.storageCapacity_kWh == 0) {
            return battery.profile_kW;
        }
        // Copies: the scheduler also closes timesteps itself, once they have charged or discharged.
        boolean[] availableToCharge = Arrays.copyOf(battery.allowedOperatingTimes, battery.allowedOperatingTimes.length);
        boolean[] availableToDischarge = Arrays.copyOf(battery.allowedOperatingTimes, battery.allowedOperatingTimes.length);
        if (!containsTrue(availableToCharge)) {
            return battery.profile_kW;
        }
        double[] loadWithBES_kW = Arrays.copyOf(previousLoadProfile_kW, previousLoadProfile_kW.length);

        double[] marginalPriceCurveUpwards_eurpMWh = market.getMarginalPriceCurveUpwards(
                subtractArrays(loadWithBES_kW, previousLoadProfile_kW),
                loadWithBES_kW
        );
        double lastChargePrice_eurpMWh = minimumWhereAvailable(marginalPriceCurveUpwards_eurpMWh, availableToCharge);
        double[] marginalPriceCurveDownwards_eurpMWh = market.getMarginalPriceCurveDownwards(
                subtractArrays(loadWithBES_kW, previousLoadProfile_kW),
                loadWithBES_kW
        );
        double lastDischargePrice_eurpMWh = maximumWhereAvailable(marginalPriceCurveDownwards_eurpMWh, availableToDischarge);

        int i = 0;
        boolean skipSeperateChargeAndDischarge = false;
        double addedBESChargePower_kW = 0;
        double addedBESDischargePower_kW = 0;
        int indexScheduleBefore = loadWithBES_kW.length;

        while (i < 5000) {
            double[] localMarginalPriceCurveUpwards_eurpMWh;
            double[] localMarginalPriceCurveDownwards_eurpMWh;
            int[] cheapestTimeIdxsUpwardsSorted;
            int[] cheapestTimeIdxsDownwardsSorted;
            if (!skipSeperateChargeAndDischarge) {
                localMarginalPriceCurveUpwards_eurpMWh = market.getMarginalPriceCurveUpwards(
                        subtractArrays(loadWithBES_kW, previousLoadProfile_kW),
                        loadWithBES_kW
                );
                localMarginalPriceCurveDownwards_eurpMWh = market.getMarginalPriceCurveDownwards(
                        subtractArrays(loadWithBES_kW, previousLoadProfile_kW),
                        loadWithBES_kW
                );

                cheapestTimeIdxsUpwardsSorted = argsort(localMarginalPriceCurveUpwards_eurpMWh);
                cheapestTimeIdxsDownwardsSorted = argsort(localMarginalPriceCurveDownwards_eurpMWh);

                ChargingStep chargeStep = scheduleChargingIteration(
                        loadWithBES_kW,
                        battery,
                        cheapestTimeIdxsUpwardsSorted,
                        timeStep_h,
                        availableToCharge
                );
                addedBESChargePower_kW = chargeStep.addedPower_kW;

                // A timestep that charged may not discharge in the next iterations, and the other way around.
                if (chargeStep.chargeTimeStep_n != null) {
                    availableToDischarge[chargeStep.chargeTimeStep_n] = false;
                } else {
                    chargeStep.chargeTimeStep_n = cheapestTimeIdxsUpwardsSorted[0];
                }

                ChargingStep dischargeStep = scheduleDischargingIteration(
                        loadWithBES_kW,
                        battery,
                        cheapestTimeIdxsDownwardsSorted,
                        timeStep_h,
                        availableToDischarge
                );
                addedBESDischargePower_kW = dischargeStep.addedPower_kW;
                if (dischargeStep.chargeTimeStep_n != null) {
                    availableToCharge[dischargeStep.chargeTimeStep_n] = false;
                } else {
                    dischargeStep.chargeTimeStep_n =
                            cheapestTimeIdxsDownwardsSorted[cheapestTimeIdxsDownwardsSorted.length - 1];
                }

                if (chargeStep.addedPower_kW == 0 && dischargeStep.addedPower_kW == 0) {
                    boolean b_hasSOCmax = reachesCeiling(battery, 0, battery.stateOfCharge_kWh.length);
                    boolean b_hasSOCmin = reachesFloor(battery, 0, battery.stateOfCharge_kWh.length);

                    if (b_hasSOCmax || b_hasSOCmin) {
                        skipSeperateChargeAndDischarge = true;
                    } else {
                        // No charging or discharging opportunity found and battery not full or empty
                        break;
                    }
                }
                if (addedBESChargePower_kW > 0) {
                    lastChargePrice_eurpMWh = localMarginalPriceCurveUpwards_eurpMWh[chargeStep.chargeTimeStep_n];
                }
                if (addedBESDischargePower_kW > 0) {
                    lastDischargePrice_eurpMWh =
                            localMarginalPriceCurveDownwards_eurpMWh[dischargeStep.chargeTimeStep_n];
                }

                if (priceSpread_eurpMWh(battery, lastDischargePrice_eurpMWh, lastChargePrice_eurpMWh)
                        < priceSpreadThreshold_eurpMWh) {
                    boolean b_hasSOCmax = reachesCeiling(battery, 0, battery.stateOfCharge_kWh.length);
                    boolean b_hasSOCmin = reachesFloor(battery, 0, battery.stateOfCharge_kWh.length);

                    if (b_hasSOCmax || b_hasSOCmin) {
                        skipSeperateChargeAndDischarge = true;
                    } else {
                        // Price spread too small and battery not full or empty
                        break;
                    }
                }
            }

            if (skipSeperateChargeAndDischarge) {
                boolean b_hasSOCmax = reachesCeiling(battery, 0, indexScheduleBefore);
                boolean b_hasSOCmin = reachesFloor(battery, 0, indexScheduleBefore);

                boolean startWithCharge = true;

                if (b_hasSOCmax && b_hasSOCmin) {
                    // Last index where the SOC is maximal and minimal
                    int idxSOCmax = 0;
                    for (int j = 0; j < indexScheduleBefore; j++) {
                        if (isAtCeiling(battery, j)) {
                            idxSOCmax = j;
                        }
                    }
                    int idxSOCmin = 0;
                    for (int j = 0; j < indexScheduleBefore; j++) {
                        if (isAtFloor(battery, j)) {
                            idxSOCmin = j;
                        }
                    }
                    startWithCharge = idxSOCmax < idxSOCmin;
                } else if (b_hasSOCmin) {
                    startWithCharge = true;
                } else if (b_hasSOCmax) {
                    startWithCharge = false;
                }

                availableToCharge = Arrays.copyOfRange(availableToCharge, 0, indexScheduleBefore);
                availableToDischarge = Arrays.copyOfRange(availableToDischarge, 0, indexScheduleBefore);

                double[] loadWithBESpartial_kW = Arrays.copyOfRange(loadWithBES_kW, 0, indexScheduleBefore);
                localMarginalPriceCurveUpwards_eurpMWh = market.getMarginalPriceCurveUpwards(
                        subtractArrays(
                                loadWithBESpartial_kW,
                                Arrays.copyOfRange(previousLoadProfile_kW, 0, indexScheduleBefore)
                        ),
                        loadWithBESpartial_kW
                );
                localMarginalPriceCurveDownwards_eurpMWh = market.getMarginalPriceCurveDownwards(
                        subtractArrays(
                                loadWithBESpartial_kW,
                                Arrays.copyOfRange(previousLoadProfile_kW, 0, indexScheduleBefore)
                        ),
                        loadWithBESpartial_kW
                );

                cheapestTimeIdxsUpwardsSorted = argsort(localMarginalPriceCurveUpwards_eurpMWh);
                cheapestTimeIdxsDownwardsSorted = argsort(localMarginalPriceCurveDownwards_eurpMWh);

                ChargingDischargingStep chargeDischargeStep = scheduleBatteryDischargingAndChargingIteration(
                        loadWithBESpartial_kW,
                        battery,
                        localMarginalPriceCurveUpwards_eurpMWh,
                        localMarginalPriceCurveDownwards_eurpMWh,
                        cheapestTimeIdxsUpwardsSorted,
                        cheapestTimeIdxsDownwardsSorted,
                        timeStep_h,
                        availableToCharge,
                        availableToDischarge,
                        startWithCharge,
                        priceSpreadThreshold_eurpMWh
                );

                for (int j = 0; j < loadWithBESpartial_kW.length; j++) {
                    loadWithBES_kW[j] = loadWithBESpartial_kW[j];
                }
                // why the 0.01??
                if (chargeDischargeStep.addedChargePower_kW > battery.powerStep_kW * 0.01) {
                    availableToCharge[chargeDischargeStep.dischargeTimeStep_n] = false;
                    availableToDischarge[chargeDischargeStep.chargeTimeStep_n] = false;
                } else {
                    if (leavesItsBounds(battery)) {
                        System.out.printf(
                                "%n Max SOC: "
                                + arrayMaximum(battery.stateOfCharge_kWh) / battery.storageCapacity_kWh * 100
                                + "%%, Min SOC: "
                                + arrayMinimum(battery.stateOfCharge_kWh) / battery.storageCapacity_kWh * 100
                                + "%%"
                        );
                        System.out.printf(
                                "Battery SoC lowest at: "
                                + argsort(battery.stateOfCharge_kWh)[0]
                                + ", highest at: "
                                + argsort(battery.stateOfCharge_kWh)[battery.stateOfCharge_kWh.length - 1]
                        );
                    }
                    indexScheduleBefore--;
                    if (indexScheduleBefore < 2) {
                        break;
                    }
                }
            }
            i++;
        }
        return battery.profile_kW;
    }

    public static ChargingDischargingStep scheduleBatteryDischargingAndChargingIteration(
            double[] loadWithBES_kW,
            VirtualBattery battery,
            double[] localMarginalPriceCurveUpwards_eurpMWh,
            double[] localMarginalPriceCurveDownwards_eurpMWh,
            int[] cheapestTimeIdxsUpwardsSorted,
            int[] cheapestTimeIdxsDownwardsSorted,
            double timeStep_h,
            boolean[] availableToCharge,
            boolean[] availableToDischarge,
            boolean startWithCharge,
            double priceSpreadThreshold_eurpMWh
    ) {
        ChargingStep chargeStep;
        ChargingStep dischargeStep;
        if (startWithCharge) {
            chargeStep = findBatteryChargingOpportunity(
                    loadWithBES_kW,
                    battery,
                    cheapestTimeIdxsUpwardsSorted,
                    timeStep_h,
                    availableToCharge,
                    null
            );
            if (chargeStep.chargeTimeStep_n == null) {
                return new ChargingDischargingStep(null, null, 0.0, 0.0);
            }

            dischargeStep = findBatteryDischargingOpportunity(
                    loadWithBES_kW,
                    battery,
                    cheapestTimeIdxsDownwardsSorted,
                    timeStep_h,
                    availableToDischarge,
                    chargeStep
            );
        } else {
            dischargeStep = findBatteryDischargingOpportunity(
                    loadWithBES_kW,
                    battery,
                    cheapestTimeIdxsDownwardsSorted,
                    timeStep_h,
                    availableToDischarge,
                    null
            );
            if (dischargeStep.chargeTimeStep_n == null) {
                return new ChargingDischargingStep(null, null, 0.0, 0.0);
            }

            chargeStep = findBatteryChargingOpportunity(
                    loadWithBES_kW,
                    battery,
                    cheapestTimeIdxsUpwardsSorted,
                    timeStep_h,
                    availableToCharge,
                    dischargeStep
            );
        }
        if (chargeStep.chargeTimeStep_n == null || dischargeStep.chargeTimeStep_n == null) {
            return new ChargingDischargingStep(null, null, 0.0, 0.0);
        } else if (priceSpread_eurpMWh(
                battery,
                localMarginalPriceCurveDownwards_eurpMWh[dischargeStep.chargeTimeStep_n],
                localMarginalPriceCurveUpwards_eurpMWh[chargeStep.chargeTimeStep_n]
        ) < priceSpreadThreshold_eurpMWh) {
            return new ChargingDischargingStep(null, null, 0.0, 0.0);
        }
        double internalChargePower_kW = Math.min(
                chargeStep.addedPower_kW * battery.etaCharge_fr,
                dischargeStep.addedPower_kW / battery.etaDischarge_fr
        );

        double addedChargePower_kW = internalChargePower_kW / battery.etaCharge_fr;
        double addedDischargePower_kW = internalChargePower_kW * battery.etaDischarge_fr;

        double dSoC_kWh = internalChargePower_kW * timeStep_h;

        loadWithBES_kW[chargeStep.chargeTimeStep_n] += addedChargePower_kW;
        battery.profile_kW[chargeStep.chargeTimeStep_n] += addedChargePower_kW;

        for (int i = chargeStep.chargeTimeStep_n; i < battery.stateOfCharge_kWh.length; i++) {
            battery.stateOfCharge_kWh[i] += dSoC_kWh;
        }

        loadWithBES_kW[dischargeStep.chargeTimeStep_n] -= addedDischargePower_kW;
        battery.profile_kW[dischargeStep.chargeTimeStep_n] -= addedDischargePower_kW;

        for (int i = dischargeStep.chargeTimeStep_n; i < battery.stateOfCharge_kWh.length; i++) {
            battery.stateOfCharge_kWh[i] -= dSoC_kWh;
        }

        return new ChargingDischargingStep(
                chargeStep.chargeTimeStep_n,
                dischargeStep.chargeTimeStep_n,
                addedChargePower_kW,
                addedDischargePower_kW
        );
    }

    // Modifies loadProfile_kW in place.
    public static ChargingStep scheduleChargingIteration(
            double[] loadProfile_kW,
            VirtualBattery battery,
            int[] cheapestTimeIdxsUpwardsSorted,
            double timeStep_h,
            boolean[] availableToCharge
    ) {
        ChargingStep chargeStep = findBatteryChargingOpportunity(
                loadProfile_kW,
                battery,
                cheapestTimeIdxsUpwardsSorted,
                timeStep_h,
                availableToCharge,
                null
        );

        if (chargeStep.chargeTimeStep_n != null) {
            loadProfile_kW[chargeStep.chargeTimeStep_n] += chargeStep.addedPower_kW;
            battery.profile_kW[chargeStep.chargeTimeStep_n] += chargeStep.addedPower_kW;

            double dSOC_kWh = battery.etaCharge_fr * chargeStep.addedPower_kW * timeStep_h;
            for (int i = chargeStep.chargeTimeStep_n; i < battery.stateOfCharge_kWh.length; i++) {
                battery.stateOfCharge_kWh[i] += dSOC_kWh;
            }
        }
        return chargeStep;
    }

    // Modifies loadProfile_kW in place.
    public static ChargingStep scheduleDischargingIteration(
            double[] loadProfile_kW,
            VirtualBattery battery,
            int[] cheapestTimeIdxsDownwardsSorted,
            double timeStep_h,
            boolean[] availableToDischarge
    ) {
        ChargingStep dischargeStep = findBatteryDischargingOpportunity(
                loadProfile_kW,
                battery,
                cheapestTimeIdxsDownwardsSorted,
                timeStep_h,
                availableToDischarge,
                null
        );

        if (dischargeStep.chargeTimeStep_n != null) {
            loadProfile_kW[dischargeStep.chargeTimeStep_n] -= dischargeStep.addedPower_kW;
            battery.profile_kW[dischargeStep.chargeTimeStep_n] -= dischargeStep.addedPower_kW;

            double dSOC_kWh = dischargeStep.addedPower_kW * timeStep_h / battery.etaDischarge_fr;
            for (int i = dischargeStep.chargeTimeStep_n; i < battery.stateOfCharge_kWh.length; i++) {
                battery.stateOfCharge_kWh[i] -= dSOC_kWh;
            }
        }
        return dischargeStep;
    }

    public static ChargingStep findBatteryChargingOpportunity(
            double[] loadProfile_kW,
            VirtualBattery battery,
            int[] cheapestTimeIdxsSorted,
            double timeStep_h,
            boolean[] availableToCharge,
            ChargingStep dischargeStep
    ) {
        int i_charge = 0;

        double roomToCharge_kWh =
                calculateRoomToCharge_kWh(battery, cheapestTimeIdxsSorted[i_charge], loadProfile_kW.length);

        if (dischargeStep != null && dischargeStep.chargeTimeStep_n != null) {
            if (dischargeStep.chargeTimeStep_n < cheapestTimeIdxsSorted[i_charge]) {
                roomToCharge_kWh += dischargeStep.addedPower_kW * timeStep_h / battery.etaDischarge_fr;
            }
        }

        // The Python original rounds to six decimals here; the condition is used as is.
        while (battery.profile_kW[cheapestTimeIdxsSorted[i_charge]] >= battery.maximumChargePower_kW
                || roomToCharge_kWh <= 0
                || !availableToCharge[cheapestTimeIdxsSorted[i_charge]]) {
            if (i_charge == loadProfile_kW.length - 1) {
                return new ChargingStep(null, 0);
            }
            i_charge++;
            roomToCharge_kWh =
                    calculateRoomToCharge_kWh(battery, cheapestTimeIdxsSorted[i_charge], loadProfile_kW.length);
            if (dischargeStep != null && dischargeStep.chargeTimeStep_n != null) {
                if (dischargeStep.chargeTimeStep_n < cheapestTimeIdxsSorted[i_charge]) {
                    roomToCharge_kWh += dischargeStep.addedPower_kW * timeStep_h / battery.etaDischarge_fr;
                }
            }
        }
        double addedPower_kW = Math.min(
                Math.min(battery.powerStep_kW, roomToCharge_kWh / timeStep_h / battery.etaCharge_fr),
                battery.maximumChargePower_kW - battery.profile_kW[cheapestTimeIdxsSorted[i_charge]]
        );
        return new ChargingStep(cheapestTimeIdxsSorted[i_charge], addedPower_kW);
    }

    public static ChargingStep findBatteryDischargingOpportunity(
            double[] loadProfile_kW,
            VirtualBattery battery,
            int[] cheapestTimeIdxsSorted,
            double timeStep_h,
            boolean[] availableToDischarge,
            ChargingStep chargeStep
    ) {
        int i_discharge = loadProfile_kW.length - 1;

        double roomToDischarge_kWh =
                calculateRoomToDischarge_kWh(battery, cheapestTimeIdxsSorted[i_discharge], loadProfile_kW.length);

        if (chargeStep != null && chargeStep.chargeTimeStep_n != null) {
            if (chargeStep.chargeTimeStep_n < cheapestTimeIdxsSorted[i_discharge]) {
                roomToDischarge_kWh += chargeStep.addedPower_kW * timeStep_h * battery.etaCharge_fr;
            }
        }

        // The Python original rounds to six decimals here; the condition is used as is.
        while (battery.profile_kW[cheapestTimeIdxsSorted[i_discharge]] <= -battery.maximumDischargePower_kW
                || roomToDischarge_kWh <= 0
                || !availableToDischarge[cheapestTimeIdxsSorted[i_discharge]]) {
            if (i_discharge == 0) {
                return new ChargingStep(null, 0);
            }
            i_discharge--;
            roomToDischarge_kWh =
                    calculateRoomToDischarge_kWh(battery, cheapestTimeIdxsSorted[i_discharge], loadProfile_kW.length);
            if (chargeStep != null && chargeStep.chargeTimeStep_n != null) {
                if (chargeStep.chargeTimeStep_n < cheapestTimeIdxsSorted[i_discharge]) {
                    roomToDischarge_kWh += chargeStep.addedPower_kW * timeStep_h * battery.etaCharge_fr;
                }
            }
        }
        double addedPower_kW = Math.min(
                Math.min(battery.powerStep_kW, roomToDischarge_kWh / timeStep_h * battery.etaDischarge_fr),
                battery.maximumDischargePower_kW + battery.profile_kW[cheapestTimeIdxsSorted[i_discharge]]
        );
        return new ChargingStep(cheapestTimeIdxsSorted[i_discharge], addedPower_kW);
    }

    /**
     * The energy a charge in timestep start can add. A charge raises the state of charge of every later timestep
     * as well, so the timestep with the least room under its ceiling decides.
     */
    static double calculateRoomToCharge_kWh(VirtualBattery battery, int start, int end) {
        double room_kWh = battery.maximumStateOfCharge_kWh[start] - battery.stateOfCharge_kWh[start];
        for (int i = start + 1; i < end; i++) {
            double roomAtTimeStep_kWh = battery.maximumStateOfCharge_kWh[i] - battery.stateOfCharge_kWh[i];
            if (roomAtTimeStep_kWh < room_kWh) {
                room_kWh = roomAtTimeStep_kWh;
            }
        }
        return room_kWh;
    }

    /**
     * The energy a discharge in timestep start can take: the least room above the floor in that timestep or any
     * later one.
     */
    static double calculateRoomToDischarge_kWh(VirtualBattery battery, int start, int end) {
        double room_kWh = battery.stateOfCharge_kWh[start] - battery.minimumStateOfCharge_kWh[start];
        for (int i = start + 1; i < end; i++) {
            double roomAtTimeStep_kWh = battery.stateOfCharge_kWh[i] - battery.minimumStateOfCharge_kWh[i];
            if (roomAtTimeStep_kWh < room_kWh) {
                room_kWh = roomAtTimeStep_kWh;
            }
        }
        return room_kWh;
    }

    // Per kWh in the battery, so the losses of charging and of discharging count against the spread.
    private static double priceSpread_eurpMWh(
            VirtualBattery battery,
            double dischargePrice_eurpMWh,
            double chargePrice_eurpMWh
    ) {
        return dischargePrice_eurpMWh * battery.etaDischarge_fr - chargePrice_eurpMWh / battery.etaCharge_fr;
    }

    private static boolean isAtCeiling(VirtualBattery battery, int timeStep) {
        return battery.stateOfCharge_kWh[timeStep] >= battery.maximumStateOfCharge_kWh[timeStep] - stateOfChargeMargin_kWh;
    }

    private static boolean isAtFloor(VirtualBattery battery, int timeStep) {
        return battery.stateOfCharge_kWh[timeStep] <= battery.minimumStateOfCharge_kWh[timeStep] + stateOfChargeMargin_kWh;
    }

    private static boolean reachesCeiling(VirtualBattery battery, int start, int end) {
        for (int i = start; i < end; i++) {
            if (isAtCeiling(battery, i)) {
                return true;
            }
        }
        return false;
    }

    private static boolean reachesFloor(VirtualBattery battery, int start, int end) {
        for (int i = start; i < end; i++) {
            if (isAtFloor(battery, i)) {
                return true;
            }
        }
        return false;
    }

    // The scheduler itself never takes the state of charge out of its bounds if it wasn't yet. If it was it doesn't get worse.
    private static boolean leavesItsBounds(VirtualBattery battery) {
        for (int i = 0; i < battery.stateOfCharge_kWh.length; i++) {
            if (battery.stateOfCharge_kWh[i] < battery.minimumStateOfCharge_kWh[i] - stateOfChargeMargin_kWh
                    || battery.stateOfCharge_kWh[i] > battery.maximumStateOfCharge_kWh[i] + stateOfChargeMargin_kWh) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsTrue(boolean[] values) {
        for (boolean value : values) {
            if (value) {
                return true;
            }
        }
        return false;
    }

    // A price in a timestep the battery cannot use is no reference for the ones it can.
    private static double minimumWhereAvailable(double[] values, boolean[] available) {
        return IntStream.range(0, values.length).filter(i -> available[i]).mapToDouble(i -> values[i]).min().getAsDouble();
    }

    private static double maximumWhereAvailable(double[] values, boolean[] available) {
        return IntStream.range(0, values.length).filter(i -> available[i]).mapToDouble(i -> values[i]).max().getAsDouble();
    }

    public static int[] argsort(final double[] a) {
        return argsort(a, true);
    }

    private static int[] argsort(final double[] a, final boolean ascending) {
        Integer[] indexes = new Integer[a.length];
        for (int i = 0; i < indexes.length; i++) {
            indexes[i] = i;
        }
        Arrays.sort(indexes, new Comparator<Integer>() {
            @Override
            public int compare(final Integer i1, final Integer i2) {
                return (ascending ? 1 : -1) * Double.compare(a[i1], a[i2]);
            }
        });
        return asArray(indexes);
    }

    private static <T extends Number> int[] asArray(final T... a) {
        int[] b = new int[a.length];
        for (int i = 0; i < b.length; i++) {
            b[i] = a[i].intValue();
        }
        return b;
    }

    public static double maximumInRange(double[] arr, int start, int end) {
        double max = arr[start];
        for (int i = start + 1; i < end; i++) {
            if (arr[i] > max) {
                max = arr[i];
            }
        }
        return max;
    }

    public static double minimumInRange(double[] arr, int start, int end) {
        double min = arr[start];
        for (int i = start + 1; i < end; i++) {
            if (arr[i] < min) {
                min = arr[i];
            }
        }
        return min;
    }

    public static double arrayMinimum(double[] array) {
        if (array == null || array.length == 0) {
            throw new IllegalArgumentException("Array must not be null or empty");
        }
        return Arrays.stream(array).min().getAsDouble();
    }

    public static double arrayMaximum(double[] array) {
        if (array == null || array.length == 0) {
            throw new IllegalArgumentException("Array must not be null or empty");
        }
        return Arrays.stream(array).max().getAsDouble();
    }

    public static double[] subtractArrays(double[] a, double[] b) {
        double[] result = new double[a.length];
        for (int i = 0; i < a.length; i++) {
            result[i] = a[i] - b[i];
        }
        return result;
    }
}
