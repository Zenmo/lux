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
        double[] loadWithBattery_kW = Arrays.copyOf(previousLoadProfile_kW, previousLoadProfile_kW.length);

        double[] marginalPriceCurveUpwards_eurpMWh = market.getMarginalPriceCurveUpwards(
                subtractArrays(loadWithBattery_kW, previousLoadProfile_kW),
                loadWithBattery_kW
        );
        double lastChargePrice_eurpMWh = minimumWhereAvailable(marginalPriceCurveUpwards_eurpMWh, availableToCharge);
        double[] marginalPriceCurveDownwards_eurpMWh = market.getMarginalPriceCurveDownwards(
                subtractArrays(loadWithBattery_kW, previousLoadProfile_kW),
                loadWithBattery_kW
        );
        double lastDischargePrice_eurpMWh = maximumWhereAvailable(marginalPriceCurveDownwards_eurpMWh, availableToDischarge);

        int i = 0;
        boolean skipSeparateChargeAndDischarge = false;
        double addedBatteryChargePower_kW = 0;
        double addedBatteryDischargePower_kW = 0;
        int indexScheduleBefore = loadWithBattery_kW.length;

        while (i < 5000) {
            double[] localMarginalPriceCurveUpwards_eurpMWh;
            double[] localMarginalPriceCurveDownwards_eurpMWh;
            int[] cheapestTimeIndexesUpwardsSorted;
            int[] cheapestTimeIndexesDownwardsSorted;
            if (!skipSeparateChargeAndDischarge) {
                localMarginalPriceCurveUpwards_eurpMWh = market.getMarginalPriceCurveUpwards(
                        subtractArrays(loadWithBattery_kW, previousLoadProfile_kW),
                        loadWithBattery_kW
                );
                localMarginalPriceCurveDownwards_eurpMWh = market.getMarginalPriceCurveDownwards(
                        subtractArrays(loadWithBattery_kW, previousLoadProfile_kW),
                        loadWithBattery_kW
                );

                cheapestTimeIndexesUpwardsSorted = argsort(localMarginalPriceCurveUpwards_eurpMWh);
                cheapestTimeIndexesDownwardsSorted = argsort(localMarginalPriceCurveDownwards_eurpMWh);

                ChargingStep chargeStep = scheduleChargingIteration(
                        loadWithBattery_kW,
                        battery,
                        cheapestTimeIndexesUpwardsSorted,
                        timeStep_h,
                        availableToCharge
                );
                addedBatteryChargePower_kW = chargeStep.addedPower_kW;

                // A timestep that charged may not discharge in the next iterations, and the other way around.
                if (chargeStep.chargeTimeStep_n != null) {
                    availableToDischarge[chargeStep.chargeTimeStep_n] = false;
                } else {
                    chargeStep.chargeTimeStep_n = cheapestTimeIndexesUpwardsSorted[0];
                }

                ChargingStep dischargeStep = scheduleDischargingIteration(
                        loadWithBattery_kW,
                        battery,
                        cheapestTimeIndexesDownwardsSorted,
                        timeStep_h,
                        availableToDischarge
                );
                addedBatteryDischargePower_kW = dischargeStep.addedPower_kW;
                if (dischargeStep.chargeTimeStep_n != null) {
                    availableToCharge[dischargeStep.chargeTimeStep_n] = false;
                } else {
                    dischargeStep.chargeTimeStep_n =
                            cheapestTimeIndexesDownwardsSorted[cheapestTimeIndexesDownwardsSorted.length - 1];
                }

                if (chargeStep.addedPower_kW == 0 && dischargeStep.addedPower_kW == 0) {
                    boolean hasMaximumStateOfCharge = reachesCeiling(battery, 0, battery.stateOfCharge_kWh.length);
                    boolean hasMinimumStateOfCharge = reachesFloor(battery, 0, battery.stateOfCharge_kWh.length);

                    if (hasMaximumStateOfCharge || hasMinimumStateOfCharge) {
                        skipSeparateChargeAndDischarge = true;
                    } else {
                        // No charging or discharging opportunity found and battery not full or empty
                        break;
                    }
                }
                if (addedBatteryChargePower_kW > 0) {
                    lastChargePrice_eurpMWh = localMarginalPriceCurveUpwards_eurpMWh[chargeStep.chargeTimeStep_n];
                }
                if (addedBatteryDischargePower_kW > 0) {
                    lastDischargePrice_eurpMWh =
                            localMarginalPriceCurveDownwards_eurpMWh[dischargeStep.chargeTimeStep_n];
                }

                if (priceSpread_eurpMWh(battery, lastDischargePrice_eurpMWh, lastChargePrice_eurpMWh)
                        < priceSpreadThreshold_eurpMWh) {
                    boolean hasMaximumStateOfCharge = reachesCeiling(battery, 0, battery.stateOfCharge_kWh.length);
                    boolean hasMinimumStateOfCharge = reachesFloor(battery, 0, battery.stateOfCharge_kWh.length);

                    if (hasMaximumStateOfCharge || hasMinimumStateOfCharge) {
                        skipSeparateChargeAndDischarge = true;
                    } else {
                        // Price spread too small and battery not full or empty
                        break;
                    }
                }
            }

            if (skipSeparateChargeAndDischarge) {
                boolean hasMaximumStateOfCharge = reachesCeiling(battery, 0, indexScheduleBefore);
                boolean hasMinimumStateOfCharge = reachesFloor(battery, 0, indexScheduleBefore);

                boolean startWithCharge = true;

                if (hasMaximumStateOfCharge && hasMinimumStateOfCharge) {
                    // Last index where the SOC is maximal and minimal
                    int maximumStateOfChargeIndex = 0;
                    for (int j = 0; j < indexScheduleBefore; j++) {
                        if (isAtCeiling(battery, j)) {
                            maximumStateOfChargeIndex = j;
                        }
                    }
                    int minimumStateOfChargeIndex = 0;
                    for (int j = 0; j < indexScheduleBefore; j++) {
                        if (isAtFloor(battery, j)) {
                            minimumStateOfChargeIndex = j;
                        }
                    }
                    startWithCharge = maximumStateOfChargeIndex < minimumStateOfChargeIndex;
                } else if (hasMinimumStateOfCharge) {
                    startWithCharge = true;
                } else if (hasMaximumStateOfCharge) {
                    startWithCharge = false;
                }

                availableToCharge = Arrays.copyOfRange(availableToCharge, 0, indexScheduleBefore);
                availableToDischarge = Arrays.copyOfRange(availableToDischarge, 0, indexScheduleBefore);

                double[] loadWithBatteryPartial_kW = Arrays.copyOfRange(loadWithBattery_kW, 0, indexScheduleBefore);
                localMarginalPriceCurveUpwards_eurpMWh = market.getMarginalPriceCurveUpwards(
                        subtractArrays(
                                loadWithBatteryPartial_kW,
                                Arrays.copyOfRange(previousLoadProfile_kW, 0, indexScheduleBefore)
                        ),
                        loadWithBatteryPartial_kW
                );
                localMarginalPriceCurveDownwards_eurpMWh = market.getMarginalPriceCurveDownwards(
                        subtractArrays(
                                loadWithBatteryPartial_kW,
                                Arrays.copyOfRange(previousLoadProfile_kW, 0, indexScheduleBefore)
                        ),
                        loadWithBatteryPartial_kW
                );

                cheapestTimeIndexesUpwardsSorted = argsort(localMarginalPriceCurveUpwards_eurpMWh);
                cheapestTimeIndexesDownwardsSorted = argsort(localMarginalPriceCurveDownwards_eurpMWh);

                ChargingDischargingStep chargeDischargeStep = scheduleBatteryDischargingAndChargingIteration(
                        loadWithBatteryPartial_kW,
                        battery,
                        localMarginalPriceCurveUpwards_eurpMWh,
                        localMarginalPriceCurveDownwards_eurpMWh,
                        cheapestTimeIndexesUpwardsSorted,
                        cheapestTimeIndexesDownwardsSorted,
                        timeStep_h,
                        availableToCharge,
                        availableToDischarge,
                        startWithCharge,
                        priceSpreadThreshold_eurpMWh
                );

                for (int j = 0; j < loadWithBatteryPartial_kW.length; j++) {
                    loadWithBattery_kW[j] = loadWithBatteryPartial_kW[j];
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
            double[] loadWithBattery_kW,
            VirtualBattery battery,
            double[] localMarginalPriceCurveUpwards_eurpMWh,
            double[] localMarginalPriceCurveDownwards_eurpMWh,
            int[] cheapestTimeIndexesUpwardsSorted,
            int[] cheapestTimeIndexesDownwardsSorted,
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
                    loadWithBattery_kW,
                    battery,
                    cheapestTimeIndexesUpwardsSorted,
                    timeStep_h,
                    availableToCharge,
                    null
            );
            if (chargeStep.chargeTimeStep_n == null) {
                return new ChargingDischargingStep(null, null, 0.0, 0.0);
            }

            dischargeStep = findBatteryDischargingOpportunity(
                    loadWithBattery_kW,
                    battery,
                    cheapestTimeIndexesDownwardsSorted,
                    timeStep_h,
                    availableToDischarge,
                    chargeStep
            );
        } else {
            dischargeStep = findBatteryDischargingOpportunity(
                    loadWithBattery_kW,
                    battery,
                    cheapestTimeIndexesDownwardsSorted,
                    timeStep_h,
                    availableToDischarge,
                    null
            );
            if (dischargeStep.chargeTimeStep_n == null) {
                return new ChargingDischargingStep(null, null, 0.0, 0.0);
            }

            chargeStep = findBatteryChargingOpportunity(
                    loadWithBattery_kW,
                    battery,
                    cheapestTimeIndexesUpwardsSorted,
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

        double deltaStateOfCharge_kWh = internalChargePower_kW * timeStep_h;

        loadWithBattery_kW[chargeStep.chargeTimeStep_n] += addedChargePower_kW;
        battery.profile_kW[chargeStep.chargeTimeStep_n] += addedChargePower_kW;

        for (int i = chargeStep.chargeTimeStep_n; i < battery.stateOfCharge_kWh.length; i++) {
            battery.stateOfCharge_kWh[i] += deltaStateOfCharge_kWh;
        }

        loadWithBattery_kW[dischargeStep.chargeTimeStep_n] -= addedDischargePower_kW;
        battery.profile_kW[dischargeStep.chargeTimeStep_n] -= addedDischargePower_kW;

        for (int i = dischargeStep.chargeTimeStep_n; i < battery.stateOfCharge_kWh.length; i++) {
            battery.stateOfCharge_kWh[i] -= deltaStateOfCharge_kWh;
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
            int[] cheapestTimeIndexesUpwardsSorted,
            double timeStep_h,
            boolean[] availableToCharge
    ) {
        ChargingStep chargeStep = findBatteryChargingOpportunity(
                loadProfile_kW,
                battery,
                cheapestTimeIndexesUpwardsSorted,
                timeStep_h,
                availableToCharge,
                null
        );

        if (chargeStep.chargeTimeStep_n != null) {
            loadProfile_kW[chargeStep.chargeTimeStep_n] += chargeStep.addedPower_kW;
            battery.profile_kW[chargeStep.chargeTimeStep_n] += chargeStep.addedPower_kW;

            double deltaStateOfCharge_kWh = battery.etaCharge_fr * chargeStep.addedPower_kW * timeStep_h;
            for (int i = chargeStep.chargeTimeStep_n; i < battery.stateOfCharge_kWh.length; i++) {
                battery.stateOfCharge_kWh[i] += deltaStateOfCharge_kWh;
            }
        }
        return chargeStep;
    }

    // Modifies loadProfile_kW in place.
    public static ChargingStep scheduleDischargingIteration(
            double[] loadProfile_kW,
            VirtualBattery battery,
            int[] cheapestTimeIndexesDownwardsSorted,
            double timeStep_h,
            boolean[] availableToDischarge
    ) {
        ChargingStep dischargeStep = findBatteryDischargingOpportunity(
                loadProfile_kW,
                battery,
                cheapestTimeIndexesDownwardsSorted,
                timeStep_h,
                availableToDischarge,
                null
        );

        if (dischargeStep.chargeTimeStep_n != null) {
            loadProfile_kW[dischargeStep.chargeTimeStep_n] -= dischargeStep.addedPower_kW;
            battery.profile_kW[dischargeStep.chargeTimeStep_n] -= dischargeStep.addedPower_kW;

            double deltaStateOfCharge_kWh = dischargeStep.addedPower_kW * timeStep_h / battery.etaDischarge_fr;
            for (int i = dischargeStep.chargeTimeStep_n; i < battery.stateOfCharge_kWh.length; i++) {
                battery.stateOfCharge_kWh[i] -= deltaStateOfCharge_kWh;
            }
        }
        return dischargeStep;
    }

    public static ChargingStep findBatteryChargingOpportunity(
            double[] loadProfile_kW,
            VirtualBattery battery,
            int[] cheapestTimeIndexesSorted,
            double timeStep_h,
            boolean[] availableToCharge,
            ChargingStep dischargeStep
    ) {
        int chargeIndex = 0;

        double roomToCharge_kWh =
                calculateRoomToCharge_kWh(battery, cheapestTimeIndexesSorted[chargeIndex], loadProfile_kW.length);

        if (dischargeStep != null && dischargeStep.chargeTimeStep_n != null) {
            if (dischargeStep.chargeTimeStep_n < cheapestTimeIndexesSorted[chargeIndex]) {
                roomToCharge_kWh += dischargeStep.addedPower_kW * timeStep_h / battery.etaDischarge_fr;
            }
        }

        // The Python original rounds to six decimals here; the condition is used as is.
        while (battery.profile_kW[cheapestTimeIndexesSorted[chargeIndex]] >= battery.maximumChargePower_kW
                || roomToCharge_kWh <= 0
                || !availableToCharge[cheapestTimeIndexesSorted[chargeIndex]]) {
            if (chargeIndex == loadProfile_kW.length - 1) {
                return new ChargingStep(null, 0);
            }
            chargeIndex++;
            roomToCharge_kWh =
                    calculateRoomToCharge_kWh(battery, cheapestTimeIndexesSorted[chargeIndex], loadProfile_kW.length);
            if (dischargeStep != null && dischargeStep.chargeTimeStep_n != null) {
                if (dischargeStep.chargeTimeStep_n < cheapestTimeIndexesSorted[chargeIndex]) {
                    roomToCharge_kWh += dischargeStep.addedPower_kW * timeStep_h / battery.etaDischarge_fr;
                }
            }
        }
        double addedPower_kW = Math.min(
                Math.min(battery.powerStep_kW, roomToCharge_kWh / timeStep_h / battery.etaCharge_fr),
                battery.maximumChargePower_kW - battery.profile_kW[cheapestTimeIndexesSorted[chargeIndex]]
        );
        return new ChargingStep(cheapestTimeIndexesSorted[chargeIndex], addedPower_kW);
    }

    public static ChargingStep findBatteryDischargingOpportunity(
            double[] loadProfile_kW,
            VirtualBattery battery,
            int[] cheapestTimeIndexesSorted,
            double timeStep_h,
            boolean[] availableToDischarge,
            ChargingStep chargeStep
    ) {
        int dischargeIndex = loadProfile_kW.length - 1;

        double roomToDischarge_kWh =
                calculateRoomToDischarge_kWh(battery, cheapestTimeIndexesSorted[dischargeIndex], loadProfile_kW.length);

        if (chargeStep != null && chargeStep.chargeTimeStep_n != null) {
            if (chargeStep.chargeTimeStep_n < cheapestTimeIndexesSorted[dischargeIndex]) {
                roomToDischarge_kWh += chargeStep.addedPower_kW * timeStep_h * battery.etaCharge_fr;
            }
        }

        // The Python original rounds to six decimals here; the condition is used as is.
        while (battery.profile_kW[cheapestTimeIndexesSorted[dischargeIndex]] <= -battery.maximumDischargePower_kW
                || roomToDischarge_kWh <= 0
                || !availableToDischarge[cheapestTimeIndexesSorted[dischargeIndex]]) {
            if (dischargeIndex == 0) {
                return new ChargingStep(null, 0);
            }
            dischargeIndex--;
            roomToDischarge_kWh =
                    calculateRoomToDischarge_kWh(battery, cheapestTimeIndexesSorted[dischargeIndex], loadProfile_kW.length);
            if (chargeStep != null && chargeStep.chargeTimeStep_n != null) {
                if (chargeStep.chargeTimeStep_n < cheapestTimeIndexesSorted[dischargeIndex]) {
                    roomToDischarge_kWh += chargeStep.addedPower_kW * timeStep_h * battery.etaCharge_fr;
                }
            }
        }
        double addedPower_kW = Math.min(
                Math.min(battery.powerStep_kW, roomToDischarge_kWh / timeStep_h * battery.etaDischarge_fr),
                battery.maximumDischargePower_kW + battery.profile_kW[cheapestTimeIndexesSorted[dischargeIndex]]
        );
        return new ChargingStep(cheapestTimeIndexesSorted[dischargeIndex], addedPower_kW);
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

    public static double maximumInRange(double[] array, int start, int end) {
        double maximum = array[start];
        for (int i = start + 1; i < end; i++) {
            if (array[i] > maximum) {
                maximum = array[i];
            }
        }
        return maximum;
    }

    public static double minimumInRange(double[] array, int start, int end) {
        double minimum = array[start];
        for (int i = start + 1; i < end; i++) {
            if (array[i] < minimum) {
                minimum = array[i];
            }
        }
        return minimum;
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
