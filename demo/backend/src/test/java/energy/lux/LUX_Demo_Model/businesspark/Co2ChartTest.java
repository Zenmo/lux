package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.Co2CarrierDto;
import energy.lux.dto.Co2Dto;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.uiservices.charts.Co2Chart;

import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The numbers of the CO2 chart, on the real business park after a year run.
 *
 * <p>One model load and one run for the class; nothing here changes the model.
 */
public class Co2ChartTest {

    private static final double ROUNDING = 1e-9;

    private static EnergyModel energyModel;

    @BeforeAll
    static void loadAndRunBusinesspark() {
        SurveyProvider.assertFixture();
        energyModel = Loader.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .user(User.builder().build())
                .db(new DataReaderBusinesspark())
                .zormCompanyBuilder(new ZormCompanyBuilderBusinesspark())
                .build()
                .loadAndBuild();
        energyModel.f_runRapidSimulation();
    }

    @Test
    void theAreaListsItsCarriersInAFixedOrderWithTwelveMonthsEach() {
        Co2Dto chart = Co2Chart.of(energyModel, energyModel.getRapidRunData());

        List<String> carriers = chart.getCarriers().stream().map(Co2CarrierDto::getCarrier).toList();
        assertEquals(List.of("ELECTRICITY", "METHANE", "PETROLEUM_FUEL"), carriers);
        for (Co2CarrierDto carrier : chart.getCarriers()) {
            assertEquals(12, carrier.getMonthly_kg().size());
            assertTrue(carrier.getTotal_kg() > 0, carrier.getCarrier() + " is taken from the grid in this area");
        }
        assertEquals(12, chart.getMonthly_kg().size());
    }

    @Test
    void totalsAndSharesAddUpForTheAreaAndForEveryConnection() {
        assertAddsUp("area", Co2Chart.of(energyModel, energyModel.getRapidRunData()));
        for (GridConnection gridConnection : energyModel.c_gridConnections) {
            if (gridConnection.getRapidRunData() == null) continue;
            assertAddsUp(gridConnection.p_gridConnectionID, Co2Chart.of(energyModel, gridConnection.getRapidRunData()));
        }
    }

    /** A carrier with a fixed CO2 content: the year total is that content times the energy taken from the grid. */
    @Test
    void gasCountsItsFixedCo2ContentForEveryKilowattHourTaken() {
        double takenFromGrid_kWh = 0;
        for (double balance_kW : balanceOf(OL_EnergyCarriers.METHANE)) {
            takenFromGrid_kWh += Math.max(0, balance_kW) * timeStepOf(OL_EnergyCarriers.METHANE);
        }
        double co2Content_kgpkWh = energyModel.avgc_data.map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh().get(OL_EnergyCarriers.METHANE);

        double total_kg = carrierOf(Co2Chart.of(energyModel, energyModel.getRapidRunData()), "METHANE").getTotal_kg();

        assertEquals(co2Content_kgpkWh * takenFromGrid_kWh, total_kg, total_kg * ROUNDING);
    }

    /** Electricity that is fed back in does not lower the CO2 of the electricity that is taken. */
    @Test
    void electricityFedBackInDoesNotLowerTheCo2() {
        double[] balance_kW = balanceOf(OL_EnergyCarriers.ELECTRICITY);
        double timeStep_h = timeStepOf(OL_EnergyCarriers.ELECTRICITY);
        double runStartTime_h = energyModel.p_timeParameters.getRunStartTime_h();
        double expected_kg = 0;
        int stepsFedBackIn = 0;
        for (int step = 0; step < balance_kW.length; step++) {
            if (balance_kW[step] < 0) stepsFedBackIn++;
            if (balance_kW[step] <= 0) continue;
            double co2Content_kgpkWh = energyModel.pp_CO2EmissionFactorElectricityImport_kgpkWh
                    .getValue((step * timeStep_h + runStartTime_h) % 8760);
            expected_kg += co2Content_kgpkWh * balance_kW[step] * timeStep_h;
        }
        assertTrue(stepsFedBackIn > 0, "the area feeds electricity back in at some moments");

        double total_kg = carrierOf(Co2Chart.of(energyModel, energyModel.getRapidRunData()), "ELECTRICITY").getTotal_kg();

        assertEquals(expected_kg, total_kg, total_kg * ROUNDING);
    }

    /** A grid node is for electricity or for heat. One with another carrier gets no chart, not a guessed one. */
    @Test
    void aGridNodeForAnotherCarrierThanElectricityOrHeatIsRefused() {
        GridNode gasNode = new GridNode();
        gasNode.p_gridNodeID = "gas node";
        gasNode.p_energyCarrier = OL_EnergyCarriers.METHANE;

        assertThrows(IllegalStateException.class, () -> Co2Chart.ofGridNode(energyModel, gasNode));
    }

    private static void assertAddsUp(String scope, Co2Dto chart) {
        double[] monthlyOfCarriers_kg = new double[12];
        double totalOfCarriers_kg = 0;
        double shares_pct = 0;
        for (Co2CarrierDto carrier : chart.getCarriers()) {
            double sumOfMonths_kg = 0;
            for (int month = 0; month < 12; month++) {
                sumOfMonths_kg += carrier.getMonthly_kg().get(month);
                monthlyOfCarriers_kg[month] += carrier.getMonthly_kg().get(month);
            }
            assertEquals(sumOfMonths_kg, carrier.getTotal_kg(), sumOfMonths_kg * ROUNDING, scope + ": year of " + carrier.getCarrier());
            totalOfCarriers_kg += carrier.getTotal_kg();
            if (carrier.getShare_pct() != null) shares_pct += carrier.getShare_pct();
        }
        for (int month = 0; month < 12; month++) {
            assertEquals(monthlyOfCarriers_kg[month], chart.getMonthly_kg().get(month),
                    monthlyOfCarriers_kg[month] * ROUNDING, scope + ": month " + month + " of all carriers");
        }
        assertEquals(totalOfCarriers_kg, chart.getTotal_kg(), totalOfCarriers_kg * ROUNDING, scope + ": year of all carriers");
        if (chart.getTotal_kg() > 0) {
            assertEquals(100.0, shares_pct, 100.0 * ROUNDING, scope + ": the shares together");
        } else {
            // Nothing taken from the grid: there is nothing to take a share of.
            for (Co2CarrierDto carrier : chart.getCarriers()) {
                assertNull(carrier.getShare_pct(), scope + ": share of " + carrier.getCarrier());
            }
        }
    }

    private static double[] balanceOf(OL_EnergyCarriers carrier) {
        return energyModel.getRapidRunData().am_totalBalanceAccumulators_kW.get(carrier).getTimeSeries_kW();
    }

    private static double timeStepOf(OL_EnergyCarriers carrier) {
        return energyModel.getRapidRunData().am_totalBalanceAccumulators_kW.get(carrier).getSignalResolution_h();
    }

    private static Co2CarrierDto carrierOf(Co2Dto chart, String carrier) {
        return chart.getCarriers().stream()
                .filter(candidate -> carrier.equals(candidate.getCarrier()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("the chart has no " + carrier));
    }
}
