package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.anylogic.engine.UtilitiesCollection;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.EnergyCoop;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.service.SimulationSession;
import energy.lux.uiservices.ProjectSettings;
import energy.lux.uiservices.inputs.EnergyHubInputs;
import energy.lux.uiservices.inputs.InputCatalog;
import energy.lux.uiservices.inputs.InputCatalogFactory;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

/**
 * The lifetime of the coop behind an energy hub, and of the one behind a committed map filter.
 *
 * <p>Against a real dataset, because {@code f_initializeCustomCoop} reads live data only the loader fills —
 * a hand-made {@code GridConnection} will not do.
 *
 * <p><b>Two tests are {@link Disabled}.</b> A coop lives on ONE {@link EnergyModel} instance and a scenario
 * press deserializes a new one, so a hub's coop does not come across and its id stops resolving. That is
 * being fixed separately; the two tests are written against the current API so re-enabling them is the only
 * step left.
 *
 * <p>A fresh model per test, since these add and remove coops. Nothing recomputes, so the anchors are
 * untouched.
 */
public class EnergyHubCoopLifetimeTest {

    private EnergyModel em;
    private List<String> pick;

    @BeforeEach
    void loadBusinesspark() {
        em = businesspark();

        List<String> picked = new ArrayList<>();
        for (GCUtility gc : em.UtilityConnections) {
            if (gc.v_isActive) {
                picked.add(gc.p_gridConnectionID);
            }
            if (picked.size() == 3) {
                break;
            }
        }
        assertEquals(3, picked.size(), "the demo needs three active company connections");
        pick = List.copyOf(picked);
    }

    /**
     * Configuring a hub puts exactly one coop on the model, and hands back the id that names it.
     *
     * <p>The id is the whole answer. The hub object keeps nothing, so a caller that wants the coop looks it
     * up with that id on whichever model it is holding.
     */
    @Test
    void configuringAHubPutsOneCoopOnTheModel() {
        int before = em.pop_energyCoops.size();

        String coopId = session().configureEnergyHub(pick).getCoopId();

        assertEquals(before + 1, em.pop_energyCoops.size());
        assertNotNull(coopId);
        EnergyCoop coop = EnergyHubInputs.getCoopByUid(em, coopId);
        assertNotNull(coop, "and the lookup finds it");
        assertEquals(coopId, coop.p_uid);
        assertTrue(coop.f_getMemberGridConnectionsCollectionPointer().size() >= pick.size(),
                "its members, plus whatever collective assets came with them");
    }

    /**
     * Closing a hub takes its coop off the population AND off {@code c_actors}, or a long session
     * accumulates coops that every later {@code f_updateActiveAssetsMetaData} keeps refreshing. Removing
     * twice is quiet, since a clear can arrive after a dataset switch.
     */
    @Test
    void closingAHubLeavesNothingBehind() {
        SimulationSession session = session();
        int before = em.pop_energyCoops.size();
        String coopId = session.configureEnergyHub(pick).getCoopId();
        EnergyCoop coop = EnergyHubInputs.getCoopByUid(em, coopId);

        session.clearEnergyHub();

        assertEquals(before, em.pop_energyCoops.size(), "off the population");
        assertTrue(em.c_actors.stream().noneMatch(a -> a == coop), "and off c_actors");
        assertNull(EnergyHubInputs.getCoopByUid(em, coopId), "and the id finds nothing any more");
        session.clearEnergyHub();
        assertEquals(before, em.pop_energyCoops.size());
    }

    /**
     * Closing a hub removes its coop, and the model keeps whatever the hub's sliders did to it. A coop is a
     * SCOPE, not a container: the effects wrote to the member connections, so unbinding them leaves their
     * assets alone.
     */
    @Test
    void closingAHubDoesNotUndoWhatItsSlidersDid() {
        SimulationSession session = session();
        session.configureEnergyHub(pick);
        GCUtility member = (GCUtility) UtilitiesCollection.findFirst(
                em.c_gridConnections, gc -> gc.p_gridConnectionID.equals(pick.get(0)));
        assertNotNull(member);
        boolean wasActive = member.v_isActive;

        session.clearEnergyHub();

        assertTrue(member.c_parentCoops.isEmpty(), "the member is unbound from the coop that is gone");
        assertEquals(wasActive, member.v_isActive, "and is otherwise untouched");
        assertNotNull(member.v_liveData, "its live data is the model's, not the coop's");
    }

    /**
     * There is only ever ONE custom coop. Committing a map filter while a hub stands replaces it.
     *
     * <p>A hub and a filter are both a selection a user made, and the engine holds one of those at a time.
     * Every path that makes one takes the previous one off first, so the count never goes above one.
     */
    @Test
    void makingASecondSelectionReplacesTheFirst() {
        SimulationSession session = session();
        int before = em.pop_energyCoops.size();

        String hubCoopId = session.configureEnergyHub(pick).getCoopId();
        assertEquals(before + 1, em.pop_energyCoops.size());

        String filterCoopId = session.configureFilterCoop(pick);

        assertNotEquals(hubCoopId, filterCoopId, "a new selection is a new coop");
        assertEquals(before + 1, em.pop_energyCoops.size(), "and still only one of them");
        assertNull(EnergyHubInputs.getCoopByUid(em, hubCoopId), "the hub's coop is gone");
        assertNotNull(EnergyHubInputs.getCoopByUid(em, filterCoopId), "the filter's took its place");

        session.clearFilterCoop();
        assertEquals(before, em.pop_energyCoops.size());
    }

    /**
     * A hub survives the model being replaced. This is what would let a scenario press leave one standing.
     *
     * <p>The id is the caller's, so it does not change on its own. What has to become true is that the same
     * id finds the hub's coop again on the model the press deserialized. Until then the hub has to be
     * configured a second time.
     *
     * <p>DISABLED: the coop is not put back on the new model yet, so the lookup answers null after a swap.
     */
    @Test
    @Disabled("a hub's coop is not yet rebuilt on the model a scenario press deserializes")
    void aHubKeepsWorkingAfterTheModelIsReplaced() {
        String coopId = session().configureEnergyHub(pick).getCoopId();
        assertNotNull(EnergyHubInputs.getCoopByUid(em, coopId), "the coop is on the model it was made for");

        EnergyModel afterTheScenarioPress = businesspark();

        assertNotNull(EnergyHubInputs.getCoopByUid(afterTheScenarioPress, coopId),
                "and the same id finds it again on the model that replaced it");
    }

    // ------------------------------------------------------------------ helpers

    private static EnergyModel businesspark() {
        SurveyProvider.assertFixture();
        return Loader.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .user(User.builder().build())
                .db(new DataReaderBusinesspark())
                .zormCompanyBuilder(new ZormCompanyBuilderBusinesspark())
                .build()
                .loadAndBuild();
    }

    private SimulationSession session() {
        ProjectSettings project = ProjectSettingsBuilder.getProjectSettings();
        return new SimulationSession(
                em, InputCatalogFactory.builder().project(project).build().createInputCatalog(em), "businesspark", "Bedrijventerrein");
    }
}
