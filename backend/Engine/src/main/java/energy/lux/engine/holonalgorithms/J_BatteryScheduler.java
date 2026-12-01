package energy.lux.engine.holonalgorithms;

import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.IntStream;

/**
 * J_BatteryScheduler
 */
public class J_BatteryScheduler {
    private static final double stateOfChargeMargin_kWh = 0.001;
    private static final double energyBalanceMargin_kWh = 1e-9;

    protected static class ChargingStep {
        public Integer chargeTimeStep_n;
        public double addedPower_kW;

        ChargingStep(Integer chargeTimeStep_n, double addedPower_kW) {
            this.chargeTimeStep_n = chargeTimeStep_n;
            this.addedPower_kW = addedPower_kW;
        }
    }

    protected static class ChargingDischaringStep {
        public Integer chargeTimeStep_n;
        public Integer dischargeTimeStep_n;
        public double addedChargePower_kW;
        public double addedDischargePower_kW;

        ChargingDischaringStep(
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
     * Returns the battery profile, not the total load (unlike J_FlexAssetScheduler).
     */
    public static double[] scheduleWrapper(
            double[] previousLoadProfile_kW,
            J_VirtualBattery battery,
            J_VirtualMarket market,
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
        J_ZeroNetLoad zeroNetLoad = new J_ZeroNetLoad(market, battery.profile_kW.clone());

        double[] marginalPriceCurveUpwards_eurpMWh = market.getMarginalPriceCurveUpwards(
                subtractArrays(loadWithBES_kW, previousLoadProfile_kW),
                loadWithBES_kW,
                nextChargeSteps_kW(battery, loadWithBES_kW.length, timeStep_h, zeroNetLoad)
        );
        double lastChargePrice_eurpMWh = minimumWhereAvailable(marginalPriceCurveUpwards_eurpMWh, availableToCharge);
        double[] marginalPriceCurveDownwards_eurpMWh = market.getMarginalPriceCurveDownwards(
                subtractArrays(loadWithBES_kW, previousLoadProfile_kW),
                loadWithBES_kW,
                nextDischargeSteps_kW(battery, loadWithBES_kW.length, timeStep_h, zeroNetLoad)
        );
        double lastDischargePrice_eurpMWh = maximumWhereAvailable(marginalPriceCurveDownwards_eurpMWh, availableToDischarge);

        int i = 0;
        boolean skipSeperateChargeAndDischarge = false;
        double addedBESChargePower_kW = 0;
        double addedBESDischargePower_kW = 0;
        int indexScheduleBefore = loadWithBES_kW.length;
        double energyAddedBySeparateSteps_kWh = 0;

        while (i < 5000) {
            double[] localMarginalPriceCurveUpwards_eurpMWh;
            double[] localMarginalPriceCurveDownwards_eurpMWh;
            int[] cheapestTimeIdxsUpwardsSorted;
            int[] cheapestTimeIdxsDownwardsSorted;
            if (!skipSeperateChargeAndDischarge) {
                localMarginalPriceCurveUpwards_eurpMWh = market.getMarginalPriceCurveUpwards(
                        subtractArrays(loadWithBES_kW, previousLoadProfile_kW),
                        loadWithBES_kW,
                        nextChargeSteps_kW(battery, loadWithBES_kW.length, timeStep_h, zeroNetLoad)
                );
                localMarginalPriceCurveDownwards_eurpMWh = market.getMarginalPriceCurveDownwards(
                        subtractArrays(loadWithBES_kW, previousLoadProfile_kW),
                        loadWithBES_kW,
                        nextDischargeSteps_kW(battery, loadWithBES_kW.length, timeStep_h, zeroNetLoad)
                );

                cheapestTimeIdxsUpwardsSorted = argsort(localMarginalPriceCurveUpwards_eurpMWh);
                cheapestTimeIdxsDownwardsSorted = argsort(localMarginalPriceCurveDownwards_eurpMWh);

                ChargingStep chargeStep = findBatteryChargingOpportunity(
                        loadWithBES_kW,
                        battery,
                        cheapestTimeIdxsUpwardsSorted,
                        timeStep_h,
                        availableToCharge,
                        null,
                        zeroNetLoad
                );
                addedBESChargePower_kW = chargeStep.addedPower_kW;
                double chargedEnergy_kWh = chargeStep.addedPower_kW * battery.etaCharge_fr * timeStep_h;

                // A timestep that charges may not discharge in the next iterations, and the other way around.
                if (chargeStep.chargeTimeStep_n != null) {
                    availableToDischarge[chargeStep.chargeTimeStep_n] = false;
                }

                // The charge step is applied only after the price spread check, so it is passed on for the
                // discharge to count on its energy, as in the paired steps further on.
                ChargingStep dischargeStep = mustDischargeWait(battery, energyAddedBySeparateSteps_kWh + chargedEnergy_kWh)
                        ? new ChargingStep(null, 0)
                        : findBatteryDischargingOpportunity(
                                loadWithBES_kW,
                                battery,
                                cheapestTimeIdxsDownwardsSorted,
                                timeStep_h,
                                availableToDischarge,
                                chargeStep,
                                zeroNetLoad
                        );
                addedBESDischargePower_kW = dischargeStep.addedPower_kW;
                double dischargedEnergy_kWh = dischargeStep.addedPower_kW / battery.etaDischarge_fr * timeStep_h;
                if (dischargeStep.chargeTimeStep_n != null) {
                    availableToCharge[dischargeStep.chargeTimeStep_n] = false;
                }

                if (chargeStep.addedPower_kW == 0 && dischargeStep.addedPower_kW == 0) {
                    boolean b_hasSOCmax = reachesCeiling(battery, 0, battery.SOC_kWh.length);
                    boolean b_hasSOCmin = reachesFloor(battery, 0, battery.SOC_kWh.length);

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
                    // The steps of this iteration are not applied: a pair without gain would only carry the house
                    // over zero net load.
                    boolean b_hasSOCmax = reachesCeiling(battery, 0, battery.SOC_kWh.length);
                    boolean b_hasSOCmin = reachesFloor(battery, 0, battery.SOC_kWh.length);

                    if (b_hasSOCmax || b_hasSOCmin) {
                        skipSeperateChargeAndDischarge = true;
                    } else {
                        // Price spread too small and battery not full or empty
                        break;
                    }
                } else {
                    applyChargeStep(loadWithBES_kW, battery, chargeStep, timeStep_h);
                    applyDischargeStep(loadWithBES_kW, battery, dischargeStep, timeStep_h);
                    energyAddedBySeparateSteps_kWh += chargedEnergy_kWh - dischargedEnergy_kWh;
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
                        loadWithBESpartial_kW,
                        nextChargeSteps_kW(battery, indexScheduleBefore, timeStep_h, zeroNetLoad)
                );
                localMarginalPriceCurveDownwards_eurpMWh = market.getMarginalPriceCurveDownwards(
                        subtractArrays(
                                loadWithBESpartial_kW,
                                Arrays.copyOfRange(previousLoadProfile_kW, 0, indexScheduleBefore)
                        ),
                        loadWithBESpartial_kW,
                        nextDischargeSteps_kW(battery, indexScheduleBefore, timeStep_h, zeroNetLoad)
                );

                cheapestTimeIdxsUpwardsSorted = argsort(localMarginalPriceCurveUpwards_eurpMWh);
                cheapestTimeIdxsDownwardsSorted = argsort(localMarginalPriceCurveDownwards_eurpMWh);

                ChargingDischaringStep chargeDischargeStep = schedule_battery_discharging_and_charging_iteration(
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
                        priceSpreadThreshold_eurpMWh,
                        zeroNetLoad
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
                                + arrayMax(battery.SOC_kWh) / battery.storageCapacity_kWh * 100
                                + "%%, Min SOC: "
                                + arrayMin(battery.SOC_kWh) / battery.storageCapacity_kWh * 100
                                + "%%"
                        );
                        System.out.printf(
                                "Battery SoC lowest at: "
                                + argsort(battery.SOC_kWh)[0]
                                + ", highest at: "
                                + argsort(battery.SOC_kWh)[battery.SOC_kWh.length - 1]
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

    public static ChargingDischaringStep schedule_battery_discharging_and_charging_iteration(
            double[] loadWithBES_kW,
            J_VirtualBattery battery,
            double[] localMarginalPriceCurveUpwards_eurpMWh,
            double[] localMarginalPriceCurveDownwards_eurpMWh,
            int[] cheapestTimeIdxsUpwardsSorted,
            int[] cheapestTimeIdxsDownwardsSorted,
            double timeStep_h,
            boolean[] availableToCharge,
            boolean[] availableToDischarge,
            boolean startWithCharge,
            double priceSpreadThreshold_eurpMWh,
            J_ZeroNetLoad zeroNetLoad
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
                    null,
                    zeroNetLoad
            );
            if (chargeStep.chargeTimeStep_n == null) {
                return new ChargingDischaringStep(null, null, 0.0, 0.0);
            }

            dischargeStep = findBatteryDischargingOpportunity(
                    loadWithBES_kW,
                    battery,
                    cheapestTimeIdxsDownwardsSorted,
                    timeStep_h,
                    without(availableToDischarge, chargeStep.chargeTimeStep_n),
                    chargeStep,
                    zeroNetLoad
            );
        } else {
            dischargeStep = findBatteryDischargingOpportunity(
                    loadWithBES_kW,
                    battery,
                    cheapestTimeIdxsDownwardsSorted,
                    timeStep_h,
                    availableToDischarge,
                    null,
                    zeroNetLoad
            );
            if (dischargeStep.chargeTimeStep_n == null) {
                return new ChargingDischaringStep(null, null, 0.0, 0.0);
            }

            chargeStep = findBatteryChargingOpportunity(
                    loadWithBES_kW,
                    battery,
                    cheapestTimeIdxsUpwardsSorted,
                    timeStep_h,
                    without(availableToCharge, dischargeStep.chargeTimeStep_n),
                    dischargeStep,
                    zeroNetLoad
            );
        }
        if (chargeStep.chargeTimeStep_n == null || dischargeStep.chargeTimeStep_n == null) {
            return new ChargingDischaringStep(null, null, 0.0, 0.0);
        } else if (priceSpread_eurpMWh(
                battery,
                localMarginalPriceCurveDownwards_eurpMWh[dischargeStep.chargeTimeStep_n],
                localMarginalPriceCurveUpwards_eurpMWh[chargeStep.chargeTimeStep_n]
        ) < priceSpreadThreshold_eurpMWh) {
            return new ChargingDischaringStep(null, null, 0.0, 0.0);
        }
        double internalChargePower_kW = Math.min(
                chargeStep.addedPower_kW * battery.etaCharge_fr,
                dischargeStep.addedPower_kW / battery.etaDischarge_fr
        );
        // The pair moves equal energy, but a minimum power makes its two moves differ a lot in size. Shrinking the
        // larger one can end in a forbidden band, so then the smaller one grows instead.
        if (!pairLandsOnAllowedPowers(battery, chargeStep, dischargeStep, internalChargePower_kW)) {
            internalChargePower_kW = Math.max(
                    chargeStep.addedPower_kW * battery.etaCharge_fr,
                    dischargeStep.addedPower_kW / battery.etaDischarge_fr
            );
            if (!canPairGrow(battery, chargeStep, dischargeStep, internalChargePower_kW, timeStep_h)) {
                return new ChargingDischaringStep(null, null, 0.0, 0.0);
            }
        }

        double addedChargePower_kW = internalChargePower_kW / battery.etaCharge_fr;
        double addedDischargePower_kW = internalChargePower_kW * battery.etaDischarge_fr;

        double dSoC_kWh = internalChargePower_kW * timeStep_h;

        loadWithBES_kW[chargeStep.chargeTimeStep_n] += addedChargePower_kW;
        battery.profile_kW[chargeStep.chargeTimeStep_n] += addedChargePower_kW;

        for (int i = chargeStep.chargeTimeStep_n; i < battery.SOC_kWh.length; i++) {
            battery.SOC_kWh[i] += dSoC_kWh;
        }

        loadWithBES_kW[dischargeStep.chargeTimeStep_n] -= addedDischargePower_kW;
        battery.profile_kW[dischargeStep.chargeTimeStep_n] -= addedDischargePower_kW;

        for (int i = dischargeStep.chargeTimeStep_n; i < battery.SOC_kWh.length; i++) {
            battery.SOC_kWh[i] -= dSoC_kWh;
        }

        return new ChargingDischaringStep(
                chargeStep.chargeTimeStep_n,
                dischargeStep.chargeTimeStep_n,
                addedChargePower_kW,
                addedDischargePower_kW
        );
    }

    /**
     * The size of the next charge move in each timestep, for the market to price a move that crosses zero net load by
     * its share on each side. It is the move after stopping on zero, so only a move that cannot stop there crosses
     * it. The room in the state of charge is left out: it depends on which timesteps are picked, and only makes a
     * move smaller.
     */
    private static double[] nextChargeSteps_kW(
            J_VirtualBattery battery,
            int timeSteps,
            double timeStep_h,
            J_ZeroNetLoad zeroNetLoad
    ) {
        double[] step_kW = new double[timeSteps];
        for (int i = 0; i < timeSteps; i++) {
            step_kW[i] = Math.max(
                    0.0,
                    calculateAddedChargePower_kW(battery, i, Double.POSITIVE_INFINITY, timeStep_h, zeroNetLoad)
            );
        }
        return step_kW;
    }

    // The mirror image of nextChargeSteps_kW, as positive numbers.
    private static double[] nextDischargeSteps_kW(
            J_VirtualBattery battery,
            int timeSteps,
            double timeStep_h,
            J_ZeroNetLoad zeroNetLoad
    ) {
        double[] step_kW = new double[timeSteps];
        for (int i = 0; i < timeSteps; i++) {
            step_kW[i] = Math.max(
                    0.0,
                    calculateAddedDischargePower_kW(battery, i, Double.POSITIVE_INFINITY, timeStep_h, zeroNetLoad)
            );
        }
        return step_kW;
    }

    // Modifies loadProfile_kW in place. A step without a timestep changes nothing.
    private static void applyChargeStep(
            double[] loadProfile_kW,
            J_VirtualBattery battery,
            ChargingStep chargeStep,
            double timeStep_h
    ) {
        if (chargeStep.chargeTimeStep_n == null) {
            return;
        }
        loadProfile_kW[chargeStep.chargeTimeStep_n] += chargeStep.addedPower_kW;
        battery.profile_kW[chargeStep.chargeTimeStep_n] += chargeStep.addedPower_kW;
        double dSOC_kWh = battery.etaCharge_fr * chargeStep.addedPower_kW * timeStep_h;
        for (int i = chargeStep.chargeTimeStep_n; i < battery.SOC_kWh.length; i++) {
            battery.SOC_kWh[i] += dSOC_kWh;
        }
    }

    // Modifies loadProfile_kW in place. A step without a timestep changes nothing.
    private static void applyDischargeStep(
            double[] loadProfile_kW,
            J_VirtualBattery battery,
            ChargingStep dischargeStep,
            double timeStep_h
    ) {
        if (dischargeStep.chargeTimeStep_n == null) {
            return;
        }
        loadProfile_kW[dischargeStep.chargeTimeStep_n] -= dischargeStep.addedPower_kW;
        battery.profile_kW[dischargeStep.chargeTimeStep_n] -= dischargeStep.addedPower_kW;
        double dSOC_kWh = dischargeStep.addedPower_kW * timeStep_h / battery.etaDischarge_fr;
        for (int i = dischargeStep.chargeTimeStep_n; i < battery.SOC_kWh.length; i++) {
            battery.SOC_kWh[i] -= dSOC_kWh;
        }
    }

    public static ChargingStep findBatteryChargingOpportunity(
            double[] loadProfile_kW,
            J_VirtualBattery battery,
            int[] cheapestTimeIdxsSorted,
            double timeStep_h,
            boolean[] availableToCharge,
            ChargingStep dischargeStep,
            J_ZeroNetLoad zeroNetLoad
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
        while (battery.profile_kW[cheapestTimeIdxsSorted[i_charge]] >= battery.maxChargePower_kW
                || roomToCharge_kWh <= 0
                || !availableToCharge[cheapestTimeIdxsSorted[i_charge]]
                || !chargeLandsOnAllowedPower(
                        battery,
                        cheapestTimeIdxsSorted[i_charge],
                        roomToCharge_kWh,
                        timeStep_h,
                        zeroNetLoad
                )) {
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
        double addedPower_kW = calculateAddedChargePower_kW(
                battery,
                cheapestTimeIdxsSorted[i_charge],
                roomToCharge_kWh,
                timeStep_h,
                zeroNetLoad
        );
        return new ChargingStep(cheapestTimeIdxsSorted[i_charge], addedPower_kW);
    }

    public static ChargingStep findBatteryDischargingOpportunity(
            double[] loadProfile_kW,
            J_VirtualBattery battery,
            int[] cheapestTimeIdxsSorted,
            double timeStep_h,
            boolean[] availableToDischarge,
            ChargingStep chargeStep,
            J_ZeroNetLoad zeroNetLoad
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
        while (battery.profile_kW[cheapestTimeIdxsSorted[i_discharge]] <= -battery.maxDischargePower_kW
                || roomToDischarge_kWh <= 0
                || !availableToDischarge[cheapestTimeIdxsSorted[i_discharge]]
                || !dischargeLandsOnAllowedPower(
                        battery,
                        cheapestTimeIdxsSorted[i_discharge],
                        roomToDischarge_kWh,
                        timeStep_h,
                        zeroNetLoad
                )) {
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
        double addedPower_kW = calculateAddedDischargePower_kW(
                battery,
                cheapestTimeIdxsSorted[i_discharge],
                roomToDischarge_kWh,
                timeStep_h,
                zeroNetLoad
        );
        return new ChargingStep(cheapestTimeIdxsSorted[i_discharge], addedPower_kW);
    }

    private static double calculateAddedChargePower_kW(
            J_VirtualBattery battery,
            int timeStep,
            double roomToCharge_kWh,
            double timeStep_h,
            J_ZeroNetLoad zeroNetLoad
    ) {
        double power_kW = battery.profile_kW[timeStep];
        double addedPower_kW = Math.min(
                Math.min(battery.powerRange.moveUp_kW(power_kW), roomToCharge_kWh / timeStep_h / battery.etaCharge_fr),
                battery.maxChargePower_kW - power_kW
        );
        return stopChargeAtZeroNetLoad_kW(battery, timeStep, addedPower_kW, zeroNetLoad);
    }

    private static double calculateAddedDischargePower_kW(
            J_VirtualBattery battery,
            int timeStep,
            double roomToDischarge_kWh,
            double timeStep_h,
            J_ZeroNetLoad zeroNetLoad
    ) {
        double power_kW = battery.profile_kW[timeStep];
        double addedPower_kW = Math.min(
                Math.min(
                        battery.powerRange.moveDown_kW(power_kW),
                        roomToDischarge_kWh / timeStep_h * battery.etaDischarge_fr
                ),
                battery.maxDischargePower_kW + power_kW
        );
        return stopDischargeAtZeroNetLoad_kW(battery, timeStep, addedPower_kW, zeroNetLoad);
    }

    /**
     * See J_ZeroNetLoad. An EV that charges at its minimum power cannot stop on zero when the house feeds in less than
     * that minimum; its move is then left whole, and the market prices it by its share on each side.
     */
    private static double stopChargeAtZeroNetLoad_kW(
            J_VirtualBattery battery,
            int timeStep,
            double addedPower_kW,
            J_ZeroNetLoad zeroNetLoad
    ) {
        double shortenedPower_kW = Math.min(addedPower_kW, zeroNetLoad.roomUp_kW(battery.profile_kW, timeStep));
        if (!battery.powerRange.allows(battery.profile_kW[timeStep] + shortenedPower_kW)) {
            return addedPower_kW;
        }
        return shortenedPower_kW;
    }

    // The mirror image of stopChargeAtZeroNetLoad_kW, with the minimum discharge power of a V2G EV.
    private static double stopDischargeAtZeroNetLoad_kW(
            J_VirtualBattery battery,
            int timeStep,
            double addedPower_kW,
            J_ZeroNetLoad zeroNetLoad
    ) {
        double shortenedPower_kW = Math.min(addedPower_kW, zeroNetLoad.roomDown_kW(battery.profile_kW, timeStep));
        if (!battery.powerRange.allows(battery.profile_kW[timeStep] - shortenedPower_kW)) {
            return addedPower_kW;
        }
        return shortenedPower_kW;
    }

    /**
     * A move that the room in the battery cuts short can end in a forbidden band. That timestep is passed over, as a
     * full one is, for the next best one.
     */
    private static boolean chargeLandsOnAllowedPower(
            J_VirtualBattery battery,
            int timeStep,
            double roomToCharge_kWh,
            double timeStep_h,
            J_ZeroNetLoad zeroNetLoad
    ) {
        double addedPower_kW =
                calculateAddedChargePower_kW(battery, timeStep, roomToCharge_kWh, timeStep_h, zeroNetLoad);
        return battery.powerRange.allows(battery.profile_kW[timeStep] + addedPower_kW);
    }

    private static boolean dischargeLandsOnAllowedPower(
            J_VirtualBattery battery,
            int timeStep,
            double roomToDischarge_kWh,
            double timeStep_h,
            J_ZeroNetLoad zeroNetLoad
    ) {
        double addedPower_kW =
                calculateAddedDischargePower_kW(battery, timeStep, roomToDischarge_kWh, timeStep_h, zeroNetLoad);
        return battery.powerRange.allows(battery.profile_kW[timeStep] - addedPower_kW);
    }

    /**
     * With a minimum power a discharge moves far more energy than a charge: 4.1 kW against 0.55 kW, once a timestep
     * is charging. Taking one of each per iteration would empty the battery to its floor, so in the separate steps
     * the discharge waits until the charges have made up for it. Charging is not held back in the same way: a day of
     * low prices may still end fuller.
     */
    private static boolean mustDischargeWait(J_VirtualBattery battery, double energyAddedBySeparateSteps_kWh) {
        return battery.powerRange.hasMinimumPower() && energyAddedBySeparateSteps_kWh < -energyBalanceMargin_kWh;
    }

    /**
     * The timesteps still available to the second move of a pair: not the one of its first move. The prices of a move up
     * and a move down are found apart, and with congestion they can differ in one timestep, so the cheapest charge and
     * the dearest discharge can fall together. That pair would only lose energy, and its two moves are each checked
     * against the minimum powers on their own, so together they could end in a forbidden band.
     */
    private static boolean[] without(boolean[] available, int timeStep) {
        boolean[] otherTimeSteps = available.clone();
        otherTimeSteps[timeStep] = false;
        return otherTimeSteps;
    }

    private static boolean pairLandsOnAllowedPowers(
            J_VirtualBattery battery,
            ChargingStep chargeStep,
            ChargingStep dischargeStep,
            double internalChargePower_kW
    ) {
        double powerAfterCharge_kW =
                battery.profile_kW[chargeStep.chargeTimeStep_n] + internalChargePower_kW / battery.etaCharge_fr;
        double powerAfterDischarge_kW =
                battery.profile_kW[dischargeStep.chargeTimeStep_n] - internalChargePower_kW * battery.etaDischarge_fr;
        return battery.powerRange.allows(powerAfterCharge_kW) && battery.powerRange.allows(powerAfterDischarge_kW);
    }

    private static boolean canPairGrow(
            J_VirtualBattery battery,
            ChargingStep chargeStep,
            ChargingStep dischargeStep,
            double internalChargePower_kW,
            double timeStep_h
    ) {
        double powerAfterCharge_kW =
                battery.profile_kW[chargeStep.chargeTimeStep_n] + internalChargePower_kW / battery.etaCharge_fr;
        double powerAfterDischarge_kW =
                battery.profile_kW[dischargeStep.chargeTimeStep_n] - internalChargePower_kW * battery.etaDischarge_fr;
        return powerAfterCharge_kW <= battery.maxChargePower_kW
                && powerAfterDischarge_kW >= -battery.maxDischargePower_kW
                && pairLandsOnAllowedPowers(battery, chargeStep, dischargeStep, internalChargePower_kW)
                && pairStaysWithinBounds(
                        battery,
                        chargeStep.chargeTimeStep_n,
                        dischargeStep.chargeTimeStep_n,
                        internalChargePower_kW * timeStep_h
                );
    }

    /**
     * A pair moves the same energy both ways, so it only changes the state of charge between its two timesteps. The
     * room the two moves were found with does not cover a pair that has grown.
     */
    private static boolean pairStaysWithinBounds(
            J_VirtualBattery battery,
            int chargeTimeStep,
            int dischargeTimeStep,
            double energy_kWh
    ) {
        int endTimeStep = Math.max(chargeTimeStep, dischargeTimeStep);
        for (int i = Math.min(chargeTimeStep, dischargeTimeStep); i < endTimeStep; i++) {
            if (chargeTimeStep < dischargeTimeStep && battery.SOC_kWh[i] + energy_kWh > battery.maximumSOC_kWh[i]) {
                return false;
            }
            if (dischargeTimeStep < chargeTimeStep && battery.SOC_kWh[i] - energy_kWh < battery.minimumSOC_kWh[i]) {
                return false;
            }
        }
        return true;
    }

    /**
     * The energy a charge in timestep start can add. A charge raises the state of charge of every later timestep
     * as well, so the timestep with the least room under its ceiling decides.
     */
    static double calculateRoomToCharge_kWh(J_VirtualBattery battery, int start, int end) {
        double room_kWh = battery.maximumSOC_kWh[start] - battery.SOC_kWh[start];
        for (int i = start + 1; i < end; i++) {
            double roomAtTimeStep_kWh = battery.maximumSOC_kWh[i] - battery.SOC_kWh[i];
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
    static double calculateRoomToDischarge_kWh(J_VirtualBattery battery, int start, int end) {
        double room_kWh = battery.SOC_kWh[start] - battery.minimumSOC_kWh[start];
        for (int i = start + 1; i < end; i++) {
            double roomAtTimeStep_kWh = battery.SOC_kWh[i] - battery.minimumSOC_kWh[i];
            if (roomAtTimeStep_kWh < room_kWh) {
                room_kWh = roomAtTimeStep_kWh;
            }
        }
        return room_kWh;
    }

    // Per kWh in the battery, so the losses of charging and of discharging count against the spread.
    private static double priceSpread_eurpMWh(
            J_VirtualBattery battery,
            double dischargePrice_eurpMWh,
            double chargePrice_eurpMWh
    ) {
        return dischargePrice_eurpMWh * battery.etaDischarge_fr - chargePrice_eurpMWh / battery.etaCharge_fr;
    }

    private static boolean isAtCeiling(J_VirtualBattery battery, int timeStep) {
        return battery.SOC_kWh[timeStep] >= battery.maximumSOC_kWh[timeStep] - stateOfChargeMargin_kWh;
    }

    private static boolean isAtFloor(J_VirtualBattery battery, int timeStep) {
        return battery.SOC_kWh[timeStep] <= battery.minimumSOC_kWh[timeStep] + stateOfChargeMargin_kWh;
    }

    private static boolean reachesCeiling(J_VirtualBattery battery, int start, int end) {
        for (int i = start; i < end; i++) {
            if (isAtCeiling(battery, i)) {
                return true;
            }
        }
        return false;
    }

    private static boolean reachesFloor(J_VirtualBattery battery, int start, int end) {
        for (int i = start; i < end; i++) {
            if (isAtFloor(battery, i)) {
                return true;
            }
        }
        return false;
    }

    // The scheduler itself never takes the state of charge out of its bounds if it wasn't yet. If it was it doesn't get worse.
    private static boolean leavesItsBounds(J_VirtualBattery battery) {
        for (int i = 0; i < battery.SOC_kWh.length; i++) {
            if (battery.SOC_kWh[i] < battery.minimumSOC_kWh[i] - stateOfChargeMargin_kWh
                    || battery.SOC_kWh[i] > battery.maximumSOC_kWh[i] + stateOfChargeMargin_kWh) {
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

    public static double maxInRange(double[] arr, int start, int end) {
        double max = arr[start];
        for (int i = start + 1; i < end; i++) {
            if (arr[i] > max) {
                max = arr[i];
            }
        }
        return max;
    }

    public static double minInRange(double[] arr, int start, int end) {
        double min = arr[start];
        for (int i = start + 1; i < end; i++) {
            if (arr[i] < min) {
                min = arr[i];
            }
        }
        return min;
    }

    public static double arrayMin(double[] array) {
        if (array == null || array.length == 0) {
            throw new IllegalArgumentException("Array must not be null or empty");
        }
        return Arrays.stream(array).min().getAsDouble();
    }

    public static double arrayMax(double[] array) {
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
