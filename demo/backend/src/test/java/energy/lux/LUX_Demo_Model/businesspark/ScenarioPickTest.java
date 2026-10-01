package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import energy.lux.dto.ValuesAppliedResponse;
import energy.lux.dto.ValuesRequest;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.service.SimulationSession;
import energy.lux.service.ValuesResult;
import energy.lux.uiservices.inputs.InputCatalog;
import energy.lux.uiservices.inputs.InputCatalogFactory;
import energy.lux.uiservices.scenarios.I_Scenario;

import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * A scenario pick in the interface, on a REAL model: the scenario is applied first and the sliders are
 * set to its presets, and only after that does the year run, once.
 *
 * <p>The interface sends two requests for one pick. The first applies the scenario with
 * {@code recompute=false} and answers the slider standings. The second is an empty recompute. The
 * route-level tests in {@code UIService} answer from fixtures, so they cannot show that the first
 * request leaves the year unrun, or that the standings it answers are the ones the run keeps.
 */
public class ScenarioPickTest {

    @Test
    void aScenarioPickSetsTheSlidersFirstAndRunsTheYearOnceAfterwards() {
        SimulationSession session = loadedSession();
        EnergyModel before = session.em;
        J_RapidRunData runBefore = before.v_rapidRunData;
        Map<String, Double> slidersBefore = session.catalog.currentValues(before, null);
        String battery = scenarioUUID(session, "Neighbourhood battery");

        ValuesResult picked = session.updateValues(new ValuesRequest(battery, Map.of(), null), false);

        ValuesAppliedResponse standings = assertInstanceOf(ValuesResult.Applied.class, picked).getResponse();
        assertEquals(battery, standings.getScenarioUUID());
        assertNotSame(before, session.em, "a scenario replaces the model");
        assertSame(runBefore, session.em.v_rapidRunData,
                "no year was run: the new model still holds the run it took over from the old one");
        assertEquals(session.catalog.currentValues(session.em, null), standings.getValues(),
                "the standings are the new model's");
        assertNotEquals(slidersBefore, standings.getValues(), "the scenario's presets moved the sliders");

        ValuesResult run = session.updateValues(new ValuesRequest(null, Map.of(), null), true);

        assertEquals(battery, assertInstanceOf(ValuesResult.Recomputed.class, run).getResults().getScenarioUUID(),
                "an empty run keeps the scenario");
        assertNotSame(runBefore, session.em.v_rapidRunData, "the run happened");
        assertEquals(standings.getValues(), session.catalog.currentValues(session.em, null),
                "the run leaves every slider where the pick put it, so none moves after the run");
    }

    /** Built the way {@code SessionRegistry} builds one: the catalog before the first run. */
    private static SimulationSession loadedSession() {
        SurveyProvider.assertFixture();
        EnergyModel energyModel = Loader.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .user(User.builder().build())
                .db(new DataReaderBusinesspark())
                .zormCompanyBuilder(new ZormCompanyBuilderBusinesspark())
                .build()
                .loadAndBuild();
        InputCatalog catalog = InputCatalogFactory.builder().project(ProjectSettingsBuilder.getProjectSettings()).build().createInputCatalog(energyModel);
        energyModel.f_runRapidSimulation();
        return new SimulationSession(energyModel, catalog, "businesspark", "Bedrijventerrein");
    }

    private static String scenarioUUID(SimulationSession session, String englishName) {
        for (I_Scenario scenario : session.catalog.scenarios().getScenarios()) {
            if (englishName.equals(scenario.getScenarioNameEnglish())) {
                return scenario.getScenarioUUID().toString();
            }
        }
        throw new AssertionError("the businesspark demo serves no scenario named " + englishName);
    }
}
