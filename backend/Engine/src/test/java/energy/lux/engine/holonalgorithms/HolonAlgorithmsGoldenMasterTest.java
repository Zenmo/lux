package energy.lux.engine.holonalgorithms;

import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Pins the exact output of the Holon schedulers and the virtual market on seeded synthetic days.
 * <p>
 * The V2G work generalizes BatteryScheduler to a floor and a ceiling per timestep, and gives VirtualMarket
 * import and export prices. With their defaults those changes must reproduce today's schedules bit for bit,
 * which a tolerance would hide, so the outputs are recorded once (see {@link GoldenMaster}) and compared
 * exactly. The days are synthetic rather than read from a model, so a change in an ESDL or a loader does not
 * move them.
 * <p>
 * The parameters follow ISIEAggregatorEnergyManagement: 20 power steps, a price spread threshold of 10 EUR/MWh, a
 * congestion factor of 1000 EUR/MWh per kW and market feedback from the national power of each asset kind.
 * Seeds 2 and 6 schedule for a house that pays VAT and energy tax on what it imports.
 */
public class HolonAlgorithmsGoldenMasterTest {
    private static final double timeStep_h = SyntheticDay.timeStep_h;
    private static final double forecastLength_h = SyntheticDay.timeStepsInDay * timeStep_h;
    private static final int powerStepsNumber = 20;
    private static final double priceSpreadThreshold_eurpMWh = 10.0;
    private static final double congestionFactor_eurpMWhpkW = 1000.0;
    private static final double valueAddedTax_fr = 0.21;
    private static final double energyTax_eurpMWh = 100.0;
    // Its own stream, so the house load leaves the random draws of the other inputs as they were.
    private static final long houseLoadSeedOffset = 1_000_000L;

    // The national energy system as ISIEAggregatorEnergyManagement assumes it.
    private static final double nationalPriceElasticity_eurpMWhpGW = 5.0;
    private static final double nationalBatteryPower_GW = 20.0;
    private static final double nationalElectricVehiclePower_GW = 33.0 + 22.0;

    private static final int batterySeedCount = 8;
    private static final int flexAssetSeedCount = 8;
    private static final int marketSeedCount = 4;

    @Test
    void batterySchedulerKeepsItsRecordedSchedules() {
        GoldenMaster goldenMaster = GoldenMaster.open("battery-scheduler.txt");
        for (int seed = 1; seed <= batterySeedCount; seed++) {
            scheduleBattery(goldenMaster, seed);
        }
        goldenMaster.assertUnchanged();
    }

    @Test
    void flexAssetSchedulerKeepsItsRecordedSchedules() {
        GoldenMaster goldenMaster = GoldenMaster.open("flex-asset-scheduler.txt");
        for (int seed = 1; seed <= flexAssetSeedCount; seed++) {
            scheduleFlexAsset(goldenMaster, seed);
        }
        goldenMaster.assertUnchanged();
    }

    @Test
    void virtualMarketKeepsItsRecordedPriceCurves() {
        GoldenMaster goldenMaster = GoldenMaster.open("virtual-market.txt");
        for (int seed = 1; seed <= marketSeedCount; seed++) {
            calculatePriceCurves(goldenMaster, seed);
        }
        goldenMaster.assertUnchanged();
    }

    private static void scheduleBattery(GoldenMaster goldenMaster, int seed) {
        Random random = new Random(seed);
        SyntheticDay day = SyntheticDay.generate(random);
        double maximumPower_kW = 3 + 7 * random.nextDouble();
        double storageCapacity_kWh = 5 + 15 * random.nextDouble();
        double initialStateOfCharge_fr = 0.1 + 0.8 * random.nextDouble();
        double efficiency_fr = 0.88 + 0.08 * random.nextDouble();

        VirtualBattery battery = new VirtualBattery(
                maximumPower_kW,
                maximumPower_kW / powerStepsNumber,
                storageCapacity_kWh,
                initialStateOfCharge_fr,
                efficiency_fr,
                efficiency_fr,
                timeStep_h,
                forecastLength_h,
                null
        );
        VirtualMarket market = createMarket(day, seed, marketFeedback_eurpMWhpkW(nationalBatteryPower_GW, maximumPower_kW));

        double[] batteryProfile_kW = BatteryScheduler.scheduleWrapper(
                day.load_kW(),
                battery,
                market,
                timeStep_h,
                priceSpreadThreshold_eurpMWh
        );

        goldenMaster.put("battery seed " + seed + " profile_kW", batteryProfile_kW);
        goldenMaster.put("battery seed " + seed + " SOC_kWh", battery.stateOfCharge_kWh);
    }

    /**
     * One charging session, like an EV between two trips: the asset may only run inside its window, and the work
     * is a share of what fits in it, so the scheduler never runs out of room.
     */
    private static void scheduleFlexAsset(GoldenMaster goldenMaster, int seed) {
        Random random = new Random(seed);
        SyntheticDay day = SyntheticDay.generate(random);
        double maximumPower_kW = 3.7 + 7.3 * random.nextDouble();
        int firstAllowedTimeStep = random.nextInt(40);
        int lastAllowedTimeStep = 56 + random.nextInt(40);
        boolean[] allowedOperatingTimes = seed % 4 == 0
                ? null
                : allowedBetween(firstAllowedTimeStep, lastAllowedTimeStep);
        int allowedTimeStepCount = seed % 4 == 0
                ? SyntheticDay.timeStepsInDay
                : lastAllowedTimeStep - firstAllowedTimeStep + 1;
        double work_kWh = (0.2 + 0.7 * random.nextDouble()) * allowedTimeStepCount * timeStep_h * maximumPower_kW;

        VirtualFlexAsset asset = new VirtualFlexAsset(
                maximumPower_kW,
                powerStepsNumber,
                timeStep_h,
                forecastLength_h,
                allowedOperatingTimes
        );
        VirtualMarket market = createMarket(
                day,
                seed,
                marketFeedback_eurpMWhpkW(nationalElectricVehiclePower_GW, maximumPower_kW)
        );

        double[] totalLoad_kW = FlexAssetScheduler.scheduleWrapper(
                day.load_kW(),
                asset,
                work_kWh,
                market,
                timeStep_h
        );

        goldenMaster.put("flex asset seed " + seed + " profile_kW", asset.profile_kW);
        goldenMaster.put("flex asset seed " + seed + " total load_kW", totalLoad_kW);
    }

    /**
     * Every public curve of the market, for a flex profile that both charges and discharges around a load that
     * crosses the congestion deadzone on some days.
     */
    private static void calculatePriceCurves(GoldenMaster goldenMaster, int seed) {
        Random random = new Random(seed);
        SyntheticDay day = SyntheticDay.generate(random);
        double[] flexProfile_kW = new double[SyntheticDay.timeStepsInDay];
        double[] load_kW = day.load_kW().clone();
        for (int i = 0; i < flexProfile_kW.length; i++) {
            flexProfile_kW[i] = 22 * random.nextDouble() - 11;
            load_kW[i] += flexProfile_kW[i];
        }
        VirtualMarket market = createMarket(day, seed, marketFeedback_eurpMWhpkW(nationalBatteryPower_GW, 11));

        String prefix = "market seed " + seed + " ";
        goldenMaster.put(prefix + "upwards_eurpMWh", market.getMarginalPriceCurveUpwards(flexProfile_kW, load_kW));
        goldenMaster.put(prefix + "downwards_eurpMWh", market.getMarginalPriceCurveDownwards(flexProfile_kW, load_kW));
        goldenMaster.put(
                prefix + "feedback curve_eurpMWh",
                market.getMarketFeedbackDailyPriceCurve_eurpMWh(flexProfile_kW)
        );
    }

    private static VirtualMarket createMarket(SyntheticDay day, int seed, double marketFeedback_eurpMWhpkW) {
        VirtualMarket market = new VirtualMarket(
                day.priceCurve_eurpMWh(),
                marketFeedback_eurpMWhpkW,
                day.congestionDeadzone_kW(),
                congestionFactor_eurpMWhpkW
        );
        if (paysImportTaxes(seed)) {
            double[] houseLoad_kW = SyntheticDay.generateHouseLoad(new Random(seed + houseLoadSeedOffset));
            market.setImportTaxes(houseLoad_kW, valueAddedTax_fr, energyTax_eurpMWh);
        }
        return market;
    }

    private static boolean paysImportTaxes(int seed) {
        return seed % 4 == 2;
    }

    private static double marketFeedback_eurpMWhpkW(double nationalPower_GW, double maximumPower_kW) {
        return nationalPriceElasticity_eurpMWhpGW * nationalPower_GW / maximumPower_kW;
    }

    private static boolean[] allowedBetween(int firstAllowedTimeStep, int lastAllowedTimeStep) {
        boolean[] allowedOperatingTimes = new boolean[SyntheticDay.timeStepsInDay];
        Arrays.fill(allowedOperatingTimes, firstAllowedTimeStep, lastAllowedTimeStep + 1, true);
        return allowedOperatingTimes;
    }
}
