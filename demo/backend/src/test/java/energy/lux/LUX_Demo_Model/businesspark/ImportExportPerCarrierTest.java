package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.ResultsData;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.service.ResultsScopeRequest;
import energy.lux.service.SimulationSession;
import energy.lux.uiservices.inputs.InputCatalog;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** What the engine says a scope took from and fed into the grid, per carrier, on the demo business park. */
public class ImportExportPerCarrierTest {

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
    void aCarrierTheAreaDoesNotUseCountsAsZero() {
        J_RapidRunData area = energyModel.getRapidRunData();

        for (OL_EnergyCarriers carrier : OL_EnergyCarriers.values()) {
            double expectedImport_MWh = area.activeConsumptionEnergyCarriers.contains(carrier)
                    ? area.getTotalImport_MWh(carrier) : 0.0;
            double expectedExport_MWh = area.activeProductionEnergyCarriers.contains(carrier)
                    ? area.getTotalExport_MWh(carrier) : 0.0;
            assertEquals(expectedImport_MWh, area.getTotalImportIfConsumed_MWh(carrier), 0.0, carrier.toString());
            assertEquals(expectedExport_MWh, area.getTotalExportIfProduced_MWh(carrier), 0.0, carrier.toString());
        }
        assertTrue(area.getTotalImportIfConsumed_MWh(OL_EnergyCarriers.ELECTRICITY) > 0,
                "the business park takes electricity from the grid");
    }

    @Test
    void theEnergyFlowChartShowsTheEnginesNumbers() {
        J_RapidRunData area = energyModel.getRapidRunData();

        ResultsData results = new SimulationSession(energyModel,
                InputCatalog.forProject(energyModel, ProjectSettingsBuilder.getProjectSettings(), null),
                "businesspark", "Bedrijventerrein").getResultsData(ResultsScopeRequest.Model.INSTANCE);

        assertEquals(area.getTotalImportIfConsumed_MWh(OL_EnergyCarriers.ELECTRICITY),
                results.getSankey().getImportElectricity_MWh(), 0.0);
        assertEquals(area.getTotalImportIfConsumed_MWh(OL_EnergyCarriers.METHANE),
                results.getSankey().getImportMethane_MWh(), 0.0);
        assertEquals(area.getTotalExportIfProduced_MWh(OL_EnergyCarriers.ELECTRICITY),
                results.getSankey().getExportElectricity_MWh(), 0.0);
    }
}
