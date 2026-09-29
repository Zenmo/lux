package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import energy.lux.dto.Co2Carrier;
import energy.lux.dto.ResultsData;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.datastructures.ZeroAccumulator;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.results.CO2Emissions;
import energy.lux.engine.results.CO2Emissions.CarrierEmissions;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.service.ResultsScopeRequest;
import energy.lux.service.SimulationSession;
import energy.lux.uiservices.inputs.InputCatalog;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The CO2 the engine works out for the results column, on the demo business park after a year run. */
public class CO2EmissionsTest {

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
    void onlyEnergyTakenFromTheGridCounts() {
        ZeroAccumulator electricity = energyModel.getRapidRunData().am_totalBalanceAccumulators_kW
                .get(OL_EnergyCarriers.ELECTRICITY);
        double[] onlyFedIn = Arrays.stream(electricity.getTimeSeries_kW()).map(v -> -Math.abs(v)).toArray();

        double[] monthly_kg = CO2Emissions.monthly_kg(
                energyModel, onlyFedIn, electricity.getSignalResolution_h(), OL_EnergyCarriers.ELECTRICITY);

        assertEquals(12, monthly_kg.length);
        for (double month_kg : monthly_kg) {
            assertEquals(0.0, month_kg, 0.0, "feeding in brings no CO2 with it");
        }
    }

    @Test
    void theYearIsTheSumOfItsMonths() {
        List<CarrierEmissions> area = CO2Emissions.ofScope(energyModel, energyModel.getRapidRunData());

        assertFalse(area.isEmpty(), "the business park takes electricity from the grid");
        for (CarrierEmissions carrier : area) {
            double sum_kg = 0;
            for (double month_kg : carrier.monthly_kg()) {
                sum_kg += month_kg;
            }
            assertEquals(sum_kg, carrier.total_kg(), 0.0, carrier.carrier().toString());
        }
    }

    @Test
    void theResultsColumnShowsTheEnginesNumbers() {
        List<CarrierEmissions> expected = CO2Emissions.ofScope(energyModel, energyModel.getRapidRunData());

        ResultsData results = new SimulationSession(energyModel,
                InputCatalog.forProject(energyModel, ProjectSettingsBuilder.getProjectSettings(), null),
                "businesspark", "Bedrijventerrein").getResultsData(ResultsScopeRequest.Model.INSTANCE);

        Co2Carrier[] served = results.getCo2().getCarriers();
        assertEquals(expected.size(), served.length);
        for (int i = 0; i < served.length; i++) {
            assertEquals(expected.get(i).carrier().toString(), served[i].getCarrier(), "the chart's own order");
            for (int month = 0; month < 12; month++) {
                assertEquals(expected.get(i).monthly_kg()[month], served[i].getMonthly_kg()[month], 0.0);
            }
            assertEquals(expected.get(i).total_kg(), served[i].getTotal_kg(), 0.0);
        }
    }
}
