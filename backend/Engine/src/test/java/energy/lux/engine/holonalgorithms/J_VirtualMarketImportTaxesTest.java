package energy.lux.engine.holonalgorithms;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A house pays (price + energy tax) * (1 + VAT) for what it imports and earns the bare price for what it exports.
 * At a flat price of 100 EUR/MWh with 21 % VAT and 100 EUR/MWh energy tax, importing costs 242 and exporting
 * earns 100. The schedulers should then charge from a PV surplus first, and discharge to cover the house, not to
 * export. A time of use tariff is charged the same way as the energy tax.
 */
public class J_VirtualMarketImportTaxesTest {
    private static final double VAT_fr = 0.21;
    private static final double energyTax_eurpMWh = 100.0;
    private static final double flatPrice_eurpMWh = 100.0;
    private static final double importPrice_eurpMWh = (flatPrice_eurpMWh + energyTax_eurpMWh) * (1 + VAT_fr);
    private static final double timeStep_h = 1.0;
    private static final double tolerance = 1e-9;

    @Test
    void importingCostsTheTaxesAndExportingTheBarePrice() {
        // Importing, exporting, and exactly balanced.
        J_VirtualMarket market = createTaxedMarket(new double[] {1.0, -1.0, 0.0});
        double[] noFlex_kW = new double[3];

        assertArrayEquals(
                new double[] {importPrice_eurpMWh, flatPrice_eurpMWh, importPrice_eurpMWh},
                market.getMarginalPriceCurveUpwards(noFlex_kW, noFlex_kW),
                tolerance
        );
        // A block downwards from exactly zero is exported.
        assertArrayEquals(
                new double[] {importPrice_eurpMWh, flatPrice_eurpMWh, flatPrice_eurpMWh},
                market.getMarginalPriceCurveDownwards(noFlex_kW, noFlex_kW),
                tolerance
        );
    }

    @Test
    void theAssetsOwnProfileCountsTowardsTheHouse() {
        J_VirtualMarket market = createTaxedMarket(new double[] {-1.0});

        // Charging 1.5 kW on a 1 kW surplus turns the house into an importer.
        assertEquals(flatPrice_eurpMWh, market.getMarginalPriceCurveUpwards(new double[] {0.5}, new double[1])[0]);
        assertEquals(importPrice_eurpMWh, market.getMarginalPriceCurveUpwards(new double[] {1.5}, new double[1])[0], tolerance);
    }

    @Test
    void anEVChargesFromThePVSurplusFirst() {
        double[] houseLoad_kW = {1, 1, -3, -3, -3, 1, 1, 1};
        J_VirtualFlexAsset electricVehicle = new J_VirtualFlexAsset(11.0, 20, timeStep_h, houseLoad_kW.length, null);
        J_VirtualMarket market = createTaxedMarket(houseLoad_kW);

        J_FlexAssetScheduler.scheduleWrapper(new double[houseLoad_kW.length], electricVehicle, 6.0, market, timeStep_h);

        for (int i = 0; i < houseLoad_kW.length; i++) {
            if (houseLoad_kW[i] >= 0) {
                assertEquals(0.0, electricVehicle.profile_kW[i], "charged while the house imports, at " + i);
            }
        }
        assertEquals(6.0, Arrays.stream(electricVehicle.profile_kW).sum() * timeStep_h, tolerance);
    }

    /**
     * An EV that charges at 1.4 kW or not at all, next to a surplus of only 0.2 kW, imports most of its jump to the
     * minimum: (0.2 * 100 + 1.2 * 242) / 1.4 = 222 EUR/MWh. An hour later the house imports, but at half the price:
     * (50 + 100) * 1.21 = 182 EUR/MWh. Priced only on the side it starts on, the surplus would look cheaper.
     */
    @Test
    void anElectricVehicleChargesWhereItsWholeJumpIsCheapest() {
        double[] houseLoad_kW = {-0.2, 1.0};
        J_VirtualFlexAsset electricVehicle = new J_VirtualFlexAsset(11.0, 20, timeStep_h, houseLoad_kW.length, null);
        electricVehicle.setMinimumPower(1.4);
        J_VirtualMarket market = new J_VirtualMarket(new double[] {flatPrice_eurpMWh, 50.0}, 0.0, Double.MAX_VALUE, 0.0);
        market.setImportTaxes(houseLoad_kW, VAT_fr, energyTax_eurpMWh);

        J_FlexAssetScheduler.scheduleWrapper(new double[houseLoad_kW.length], electricVehicle, 1.4, market, timeStep_h);

        assertArrayEquals(new double[] {0.0, 1.4}, electricVehicle.profile_kW, tolerance);
    }

    /**
     * The steps of 0.55 kW are no multiple of the surplus of 0.3 kW. A whole step would carry the house into import
     * at the export price, so the EV should stop on zero and take the rest from the other surplus.
     */
    @Test
    void aFlexAssetStopsOnZeroNetLoad() {
        double[] houseLoad_kW = {-0.3, -0.3, 1.0, 1.0};
        J_VirtualFlexAsset electricVehicle = new J_VirtualFlexAsset(11.0, 20, timeStep_h, houseLoad_kW.length, null);
        J_VirtualMarket market = createTaxedMarket(houseLoad_kW);

        J_FlexAssetScheduler.scheduleWrapper(new double[houseLoad_kW.length], electricVehicle, 0.6, market, timeStep_h);

        assertArrayEquals(new double[] {0.3, 0.3, 0.0, 0.0}, electricVehicle.profile_kW, tolerance);
    }

    /**
     * The heat pump places heat in steps of 0.25 kW of electricity, at a COP of 2. The draw of 1.2 kWh of heat takes
     * 0.6 kWh of electricity, just the surplus of the first two hours, so the heat pump should stop on zero there.
     */
    @Test
    void aHeatPumpStopsOnZeroNetLoad() {
        double[] houseLoad_kW = {-0.3, -0.3, 1.0, 1.0};
        J_VirtualHeatChain chain =
                new J_VirtualHeatChain(10.0, 10.0, Double.POSITIVE_INFINITY, 0.0, new double[] {0, 0, 0, 1.2});
        J_VirtualHeatPump heatPump =
                new J_VirtualHeatPump(new double[] {4, 4, 4, 4}, new double[] {2, 2, 2, 2}, 0.25, List.of(chain));
        J_VirtualMarket market = createTaxedMarket(houseLoad_kW);

        double[] electricProfile_kW =
                J_HeatPumpScheduler.scheduleWrapper(new double[houseLoad_kW.length], heatPump, market, timeStep_h);

        assertArrayEquals(new double[] {0.3, 0.3, 0.0, 0.0}, electricProfile_kW, tolerance);
    }

    @Test
    void aBatteryDischargesToCoverTheHouseNotToExport() {
        double[] houseLoad_kW = {-3, -3, 2, 2, 2, 2, 2, 2};
        double maxPower_kW = 5.0;
        double powerStep_kW = maxPower_kW / 20;
        J_VirtualBattery battery = new J_VirtualBattery(
                maxPower_kW,
                powerStep_kW,
                10.0,
                0.5,
                1.0,
                1.0,
                timeStep_h,
                houseLoad_kW.length,
                null
        );
        J_VirtualMarket market = createTaxedMarket(houseLoad_kW);

        double[] profile_kW =
                J_BatteryScheduler.scheduleWrapper(new double[houseLoad_kW.length], battery, market, timeStep_h, 10.0);

        assertTrue(Arrays.stream(profile_kW).anyMatch(power_kW -> power_kW < 0), "the battery should cover the house");
        for (int i = 0; i < houseLoad_kW.length; i++) {
            double houseWithBattery_kW = houseLoad_kW[i] + profile_kW[i];
            if (profile_kW[i] < 0) {
                assertTrue(houseWithBattery_kW >= -tolerance, "discharged into export at " + i);
            }
            if (profile_kW[i] > 0) {
                assertTrue(houseLoad_kW[i] < 0, "charged while the house imports, at " + i);
                assertTrue(houseWithBattery_kW <= tolerance, "charged into import at " + i);
            }
        }
    }

    /**
     * The house loads are no multiple of the power step of 0.25 kW. A whole step would carry the house over zero, into
     * import while charging and into export while discharging, so the battery should stop on zero instead. The import
     * equals the surplus, so moving the surplus brings the house to zero everywhere.
     */
    @Test
    void aStepThatWouldCrossZeroNetLoadStopsOnIt() {
        double[] houseLoad_kW = {-0.3, -0.3, 0.3, 0.3};
        J_VirtualBattery battery = createBattery(houseLoad_kW.length);
        J_VirtualMarket market = createTaxedMarket(houseLoad_kW);

        double[] profile_kW =
                J_BatteryScheduler.scheduleWrapper(new double[houseLoad_kW.length], battery, market, timeStep_h, 10.0);

        for (int i = 0; i < houseLoad_kW.length; i++) {
            assertEquals(0.0, houseLoad_kW[i] + profile_kW[i], tolerance, "the house should end on zero at " + i);
        }
    }

    @Test
    void aStepThatCrossesZeroIsPricedByItsShareOnEachSide() {
        // Importing 0.5 kW and exporting 0.5 kW.
        J_VirtualMarket market = createTaxedMarket(new double[] {0.5, -0.5});
        double[] noFlex_kW = new double[2];
        double[] step_kW = {2.0, 2.0};

        // Up from -0.5 by 2: a quarter exported, three quarters imported.
        assertEquals(
                0.75 * importPrice_eurpMWh + 0.25 * flatPrice_eurpMWh,
                market.getMarginalPriceCurveUpwards(noFlex_kW, noFlex_kW, step_kW)[1],
                tolerance
        );
        // Down from 0.5 by 2: a quarter imported, three quarters exported.
        assertEquals(
                0.25 * importPrice_eurpMWh + 0.75 * flatPrice_eurpMWh,
                market.getMarginalPriceCurveDownwards(noFlex_kW, noFlex_kW, step_kW)[0],
                tolerance
        );
    }

    /**
     * An EV discharges at 4.1 kW or not at all, so it cannot stop on zero next to a house that takes 0.5 kW. Most of
     * the jump to the minimum is exported, so it is worth little more than the bare price: (0.5 * 242 + 3.6 * 100) /
     * 4.1 = 117 EUR/MWh, a spread of 17 over charging from the surplus, below the threshold of 30.
     */
    @Test
    void anElectricVehicleDoesNotJumpToItsMinimumIntoExport() {
        double[] houseLoad_kW = {-5.0, 0.5};
        J_VirtualBattery electricVehicle = createBattery(houseLoad_kW.length);
        electricVehicle.setMinimumPowers(0.0, 4.1);
        J_VirtualMarket market = createTaxedMarket(houseLoad_kW);

        double[] profile_kW = J_BatteryScheduler.scheduleWrapper(
                new double[houseLoad_kW.length],
                electricVehicle,
                market,
                timeStep_h,
                30.0
        );

        assertEquals(0.0, profile_kW[1], tolerance, "discharged into export");
    }

    @Test
    void theTimeOfUseTariffIsChargedWithVATOnlyOnImport() {
        J_VirtualMarket market = createTaxedMarket(new double[] {1.0, -1.0});
        market.setTimeOfUseTariff(new double[] {300.0, 300.0});
        double[] noFlex_kW = new double[2];

        assertArrayEquals(
                new double[] {importPrice_eurpMWh + 300.0 * (1 + VAT_fr), flatPrice_eurpMWh},
                market.getMarginalPriceCurveUpwards(noFlex_kW, noFlex_kW),
                tolerance
        );
    }

    @Test
    void aBatteryCoversTheHouseInTheTariffPeakButDoesNotExportIntoIt() {
        double[] houseLoad_kW = {1, 1, 1, 1, 1, 1, 1, 1};
        double[] tariff_eurpMWh = {0, 0, 0, 0, 600, 600, 600, 600};
        double maxPower_kW = 5.0;
        double powerStep_kW = maxPower_kW / 20;
        J_VirtualBattery battery = new J_VirtualBattery(
                maxPower_kW,
                powerStep_kW,
                10.0,
                0.5,
                1.0,
                1.0,
                timeStep_h,
                houseLoad_kW.length,
                null
        );
        double[] flatPriceCurve_eurpMWh = new double[houseLoad_kW.length];
        Arrays.fill(flatPriceCurve_eurpMWh, flatPrice_eurpMWh);
        J_VirtualMarket market = new J_VirtualMarket(flatPriceCurve_eurpMWh, 0.0, Double.MAX_VALUE, 0.0);
        market.setImportTaxes(houseLoad_kW, 0.0, 0.0);
        market.setTimeOfUseTariff(tariff_eurpMWh);

        double[] profile_kW =
                J_BatteryScheduler.scheduleWrapper(new double[houseLoad_kW.length], battery, market, timeStep_h, 10.0);

        for (int i = 4; i < houseLoad_kW.length; i++) {
            assertEquals(-houseLoad_kW[i], profile_kW[i], powerStep_kW, "should cover the house in the peak at " + i);
        }
        for (int i = 0; i < houseLoad_kW.length; i++) {
            assertTrue(houseLoad_kW[i] + profile_kW[i] >= -tolerance, "discharged into export at " + i);
        }
    }

    @Test
    void theTimeOfUseTariffNeedsTheGridConnectionLoad() {
        J_VirtualMarket market = new J_VirtualMarket(new double[] {flatPrice_eurpMWh}, 0.0, Double.MAX_VALUE, 0.0);

        assertThrows(IllegalStateException.class, () -> market.setTimeOfUseTariff(new double[] {300.0}));
    }

    // 5 kW in steps of 0.25 kW, 10 kWh half full, without losses.
    private static J_VirtualBattery createBattery(int timeSteps) {
        double maxPower_kW = 5.0;
        return new J_VirtualBattery(maxPower_kW, maxPower_kW / 20, 10.0, 0.5, 1.0, 1.0, timeStep_h, timeSteps, null);
    }

    private static J_VirtualMarket createTaxedMarket(double[] houseLoad_kW) {
        double[] flatPriceCurve_eurpMWh = new double[houseLoad_kW.length];
        Arrays.fill(flatPriceCurve_eurpMWh, flatPrice_eurpMWh);
        J_VirtualMarket market = new J_VirtualMarket(flatPriceCurve_eurpMWh, 0.0, Double.MAX_VALUE, 0.0);
        market.setImportTaxes(houseLoad_kW, VAT_fr, energyTax_eurpMWh);
        return market;
    }
}
