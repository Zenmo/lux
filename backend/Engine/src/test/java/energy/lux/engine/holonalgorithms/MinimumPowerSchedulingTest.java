package energy.lux.engine.holonalgorithms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/**
 * An EV of 11 kW and 60 kWh that charges at 1.4 kW or more and discharges at 4.1 kW or more, in timesteps of 15
 * minutes. The golden master proves that the schedulers without a minimum behave as before; this test proves the
 * minimums themselves.
 */
public class MinimumPowerSchedulingTest {
    private static final double timeStep_h = 0.25;
    private static final double maxPower_kW = 11.0;
    private static final int powerSteps = 20;
    private static final double powerStep_kW = maxPower_kW / powerSteps;
    private static final double minimumChargePower_kW = 1.4;
    private static final double minimumDischargePower_kW = 4.1;
    private static final double storageCapacity_kWh = 60.0;
    private static final double tolerance = 1e-9;
    // V1G and V2G feedback of J_ISIE_Aggregator_EMS, and its V2G price spread threshold.
    private static final double v1gFeedback_eurpMWhpkW = 25.0;
    private static final double v2gFeedback_eurpMWhpkW = 4.55;
    private static final double v2gPriceSpreadThreshold_eurpMWh = 50.0;
    private static final J_PowerRange powerRange =
            new J_PowerRange(powerStep_kW, minimumChargePower_kW, minimumDischargePower_kW);
    private static final double[] risingPrice_eurpMWh = {10, 20, 30, 40, 50, 60, 70, 80};

    @Test
    void aSpreadOutChargeRunsAtTheMinimumOrMore() {
        double[] priceCurve_eurpMWh = dayOfPrices();
        J_VirtualFlexAsset asset = createFlexAsset(priceCurve_eurpMWh.length, null);

        schedule(asset, 22.0, priceCurve_eurpMWh, v1gFeedback_eurpMWhpkW);

        assertNoForbiddenPowers(asset.profile_kW);
        assertEquals(22.0, energy_kWh(asset.profile_kW), minimumChargePower_kW * timeStep_h);
        assertTrue(energy_kWh(asset.profile_kW) >= 22.0 - tolerance, "work not done");
    }

    @Test
    void aSmallWorkIsRoundedUpToOneBlockAtTheMinimum() {
        J_VirtualFlexAsset asset = createFlexAsset(risingPrice_eurpMWh.length, null);

        schedule(asset, 0.1, risingPrice_eurpMWh, 0.0);

        assertEquals(minimumChargePower_kW, asset.profile_kW[0]);
        assertEquals(minimumChargePower_kW * timeStep_h, energy_kWh(asset.profile_kW), tolerance);
    }

    @Test
    void theLastBitGoesToATimeStepThatIsRunningAlready() {
        J_VirtualFlexAsset asset = createFlexAsset(risingPrice_eurpMWh.length, null);

        schedule(asset, 0.45, risingPrice_eurpMWh, 0.0);

        assertEquals(1.8, asset.profile_kW[0], tolerance);
        assertEquals(0.45, energy_kWh(asset.profile_kW), tolerance);
    }

    @Test
    void theLastBitOpensTheNextTimeStepWhenTheRunningOnesAreFull() {
        J_VirtualFlexAsset asset = createFlexAsset(risingPrice_eurpMWh.length, null);

        schedule(asset, maxPower_kW * timeStep_h + 0.1, risingPrice_eurpMWh, 0.0);

        assertEquals(maxPower_kW, asset.profile_kW[0], tolerance);
        assertEquals(minimumChargePower_kW, asset.profile_kW[1]);
    }

    @Test
    void aRoundingRemainderDoesNotOpenATimeStep() {
        J_VirtualFlexAsset asset = createFlexAsset(risingPrice_eurpMWh.length, null);

        schedule(asset, 0.001, risingPrice_eurpMWh, 0.0);

        assertEquals(0.0, energy_kWh(asset.profile_kW));
    }

    @Test
    void workThatDoesNotFitStillFails() {
        boolean[] oneTimeStep = new boolean[risingPrice_eurpMWh.length];
        oneTimeStep[0] = true;
        J_VirtualFlexAsset asset = createFlexAsset(risingPrice_eurpMWh.length, oneTimeStep);

        assertThrows(RuntimeException.class, () -> schedule(asset, 3.0, risingPrice_eurpMWh, 0.0));
    }

    @Test
    void withoutAMinimumASmallWorkIsNotRoundedUp() {
        J_VirtualFlexAsset asset =
                new J_VirtualFlexAsset(
                        maxPower_kW,
                        powerSteps,
                        timeStep_h,
                        risingPrice_eurpMWh.length * timeStep_h,
                        null
        );

        schedule(asset, 0.1, risingPrice_eurpMWh, 0.0);

        assertEquals(0.4, asset.profile_kW[0], tolerance);
    }

    @Test
    void aDayOfV2GRunsAtTheMinimumsOrMoreBetweenItsBounds() {
        double[] priceCurve_eurpMWh = dayOfPrices();
        J_VirtualBattery electricVehicle = createElectricVehicle(priceCurve_eurpMWh.length, 30.0);
        double[] floor_kWh = new double[priceCurve_eurpMWh.length];
        double[] ceiling_kWh = new double[priceCurve_eurpMWh.length];
        Arrays.fill(floor_kWh, 25.0);
        Arrays.fill(ceiling_kWh, 35.0);
        electricVehicle.setStateOfChargeBounds(floor_kWh, ceiling_kWh);

        double[] profile_kW = scheduleV2G(electricVehicle, priceCurve_eurpMWh, v2gFeedback_eurpMWhpkW);

        assertNoForbiddenPowers(profile_kW);
        assertTrue(Arrays
            .stream(profile_kW)
            .anyMatch(power_kW -> power_kW < 0), "never discharged");
        for (int i = 0; i < profile_kW.length; i++) {
            assertTrue(electricVehicle.SOC_kWh[i] >= floor_kWh[i] - tolerance, "below the floor at " + i);
            assertTrue(electricVehicle.SOC_kWh[i] <= ceiling_kWh[i] + tolerance, "above the ceiling at " + i);
            assertTrue(Math.abs(profile_kW[i]) <= maxPower_kW + tolerance, "over the power at " + i);
        }
    }

    /**
     * Without waiting, every charge of 0.55 kW would be followed by a discharge of 4.1 kW, and the day would end many
     * kWh lower. Waiting leaves at most one discharge at the minimum not made up for.
     */
    @Test
    void aDischargeWaitsForTheChargesToMakeUpForIt() {
        double[] priceCurve_eurpMWh = dayOfPrices();
        J_VirtualBattery electricVehicle = createElectricVehicle(priceCurve_eurpMWh.length, 30.0);

        scheduleV2G(electricVehicle, priceCurve_eurpMWh, v2gFeedback_eurpMWhpkW);

        double lastStateOfCharge_kWh = electricVehicle.SOC_kWh[priceCurve_eurpMWh.length - 1];
        assertTrue(
                lastStateOfCharge_kWh >= 30.0 - minimumDischargePower_kW * timeStep_h - tolerance,
                "the day ended at " + lastStateOfCharge_kWh + " kWh"
        );
    }

    @Test
    void anObligationCanBeTakenThroughZero() {
        double[] priceCurve_eurpMWh = {50, 50, 50, 50, 500, 50, 50, 50};
        J_VirtualBattery electricVehicle = createElectricVehicle(priceCurve_eurpMWh.length, 30.0);
        electricVehicle.profile_kW[4] = minimumChargePower_kW;
        for (int i = 4; i < electricVehicle.SOC_kWh.length; i++) {
            electricVehicle.SOC_kWh[i] += minimumChargePower_kW * timeStep_h;
        }

        double[] profile_kW = scheduleV2G(electricVehicle, priceCurve_eurpMWh, 0.0);

        assertTrue(profile_kW[4] <= -minimumDischargePower_kW + tolerance, "still at " + profile_kW[4] + " kW");
        assertNoForbiddenPowers(profile_kW);
    }

    @Test
    void aPairGrowsWhenShrinkingWouldEndInAForbiddenBand() {
        J_VirtualBattery electricVehicle = createElectricVehicle(4, 30.0);
        electricVehicle.profile_kW[3] = -5.0;

        J_BatteryScheduler.ChargingDischaringStep step = schedulePair(electricVehicle);

        assertEquals(minimumChargePower_kW, step.addedChargePower_kW, tolerance);
        assertEquals(minimumChargePower_kW, electricVehicle.profile_kW[0], tolerance);
        assertEquals(-5.0 - minimumChargePower_kW, electricVehicle.profile_kW[3], tolerance);
    }

    @Test
    void aPairDoesNotGrowOverTheMaximumPower() {
        J_VirtualBattery electricVehicle = createElectricVehicle(4, 30.0);
        electricVehicle.profile_kW[3] = -10.9;

        J_BatteryScheduler.ChargingDischaringStep step = schedulePair(electricVehicle);

        assertEquals(0.0, step.addedChargePower_kW);
        assertEquals(0.0, electricVehicle.profile_kW[0]);
        assertEquals(-10.9, electricVehicle.profile_kW[3]);
    }

    @Test
    void aPairDoesNotGrowOverTheCeilingBetweenItsTimeSteps() {
        J_VirtualBattery electricVehicle = createElectricVehicle(4, 30.0);
        electricVehicle.profile_kW[0] = 2.0;
        double[] ceiling_kWh = {30.05, 30.05, 30.05, 30.05};
        electricVehicle.setStateOfChargeBounds(new double[4], ceiling_kWh);

        J_BatteryScheduler.ChargingDischaringStep step = schedulePair(electricVehicle);

        assertEquals(0.0, step.addedChargePower_kW);
        assertEquals(2.0, electricVehicle.profile_kW[0]);
        assertEquals(0.0, electricVehicle.profile_kW[3]);
    }

    // With congestion a move up and a move down are priced apart, so the best charge and discharge can be one timestep.
    @Test
    void aPairDoesNotChargeAndDischargeInOneTimeStep() {
        J_VirtualBattery electricVehicle = createElectricVehicle(4, 30.0);
        double[] upwards_eurpMWh = {10, 100, 100, 200};
        double[] downwards_eurpMWh = {500, 100, 100, 300};
        boolean[] available = {true, true, true, true};

        J_BatteryScheduler.ChargingDischaringStep step = J_BatteryScheduler.schedule_battery_discharging_and_charging_iteration(
                new double[4],
                electricVehicle,
                upwards_eurpMWh,
                downwards_eurpMWh,
                J_BatteryScheduler.argsort(upwards_eurpMWh),
                J_BatteryScheduler.argsort(downwards_eurpMWh),
                timeStep_h,
                available,
                available.clone(),
                true,
                v2gPriceSpreadThreshold_eurpMWh,
                J_ZeroNetLoad.none()
        );

        assertEquals(Integer.valueOf(0), step.chargeTimeStep_n);
        assertEquals(Integer.valueOf(3), step.dischargeTimeStep_n);
        assertEquals(minimumDischargePower_kW, electricVehicle.profile_kW[0], tolerance);
        assertEquals(-minimumDischargePower_kW, electricVehicle.profile_kW[3], tolerance);
    }

    // Cheapest at timestep 0 and most expensive at the last one, whatever the prices are.
    private static J_BatteryScheduler.ChargingDischaringStep schedulePair(J_VirtualBattery electricVehicle) {
        double[] priceCurve_eurpMWh = {10, 100, 100, 500};
        boolean[] available = {true, true, true, true};
        return J_BatteryScheduler.schedule_battery_discharging_and_charging_iteration(
                new double[priceCurve_eurpMWh.length],
                electricVehicle,
                priceCurve_eurpMWh,
                priceCurve_eurpMWh,
                J_BatteryScheduler.argsort(priceCurve_eurpMWh),
                J_BatteryScheduler.argsort(priceCurve_eurpMWh),
                timeStep_h,
                available,
                available.clone(),
                true,
                v2gPriceSpreadThreshold_eurpMWh,
                J_ZeroNetLoad.none()
        );
    }

    private static J_VirtualFlexAsset createFlexAsset(int timeSteps, boolean[] allowedOperatingTimes) {
        J_VirtualFlexAsset asset =
                new J_VirtualFlexAsset(
                        maxPower_kW,
                        powerSteps,
                        timeStep_h,
                        timeSteps * timeStep_h,
                        allowedOperatingTimes
        );
        asset.setMinimumPower(minimumChargePower_kW);
        return asset;
    }

    private static J_VirtualBattery createElectricVehicle(int timeSteps, double stateOfCharge_kWh) {
        J_VirtualBattery electricVehicle = new J_VirtualBattery(
                maxPower_kW,
                powerStep_kW,
                storageCapacity_kWh,
                stateOfCharge_kWh / storageCapacity_kWh,
                1.0,
                1.0,
                timeStep_h,
                timeSteps * timeStep_h,
                null
        );
        electricVehicle.setMinimumPowers(minimumChargePower_kW, minimumDischargePower_kW);
        return electricVehicle;
    }

    private static void schedule(
            J_VirtualFlexAsset asset,
            double work_kWh,
            double[] priceCurve_eurpMWh,
            double marketFeedback_eurpMWhpkW
    ) {
        J_FlexAssetScheduler.scheduleWrapper(
                new double[priceCurve_eurpMWh.length],
                asset,
                work_kWh,
                new J_VirtualMarket(priceCurve_eurpMWh, marketFeedback_eurpMWhpkW, Double.MAX_VALUE, 0.0),
                timeStep_h
        );
    }

    private static double[] scheduleV2G(
            J_VirtualBattery electricVehicle,
            double[] priceCurve_eurpMWh,
            double marketFeedback_eurpMWhpkW
    ) {
        return J_BatteryScheduler.scheduleWrapper(
                new double[priceCurve_eurpMWh.length],
                electricVehicle,
                new J_VirtualMarket(priceCurve_eurpMWh, marketFeedback_eurpMWhpkW, Double.MAX_VALUE, 0.0),
                timeStep_h,
                v2gPriceSpreadThreshold_eurpMWh
        );
    }

    // A day with a cheap night and midday and an expensive morning and evening, with a wide spread.
    private static double[] dayOfPrices() {
        double[] priceCurve_eurpMWh = new double[96];
        for (int i = 0; i < priceCurve_eurpMWh.length; i++) {
            priceCurve_eurpMWh[i] = 100 - 80 * Math.cos(2 * Math.PI * i / 48.0);
        }
        return priceCurve_eurpMWh;
    }

    private static void assertNoForbiddenPowers(double[] profile_kW) {
        for (int i = 0; i < profile_kW.length; i++) {
            assertTrue(powerRange.allows(profile_kW[i]), profile_kW[i] + " kW at " + i);
        }
    }

    private static double energy_kWh(double[] profile_kW) {
        return Arrays.stream(profile_kW).sum() * timeStep_h;
    }
}
