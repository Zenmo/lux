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
     * Configuring a hub puts exactly one coop on the model, and the hub answers to its {@code p_uid}. The
     * hub holds that ID and looks the coop up — a stored reference could go stale without saying so.
     */
    @Test
    void configuringAHubPutsOneCoopOnTheModel() {
        int before = em.pop_energyCoops.size();

        EnergyHubInputs hub = EnergyHubInputs.configure(em, pick);

        assertEquals(before + 1, em.pop_energyCoops.size());
        assertNotNull(hub.coopId());
        EnergyCoop coop = hub.coopOn(em);
        assertNotNull(coop, "and the lookup finds it");
        assertEquals(hub.coopId(), coop.p_uid);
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
        int before = em.pop_energyCoops.size();
        EnergyHubInputs hub = EnergyHubInputs.configure(em, pick);
        EnergyCoop coop = hub.coopOn(em);

        hub.removeFrom(em);

        assertEquals(before, em.pop_energyCoops.size(), "off the population");
        assertTrue(em.c_actors.stream().noneMatch(a -> a == coop), "and off c_actors");
        assertNull(hub.coopId(), "with nothing left to name it by");
        hub.removeFrom(em);
        assertEquals(before, em.pop_energyCoops.size());
    }

    /**
     * Closing a hub removes its coop, and the model keeps whatever the hub's sliders did to it. A coop is a
     * SCOPE, not a container: the effects wrote to the member connections, so unbinding them leaves their
     * assets alone.
     */
    @Test
    void closingAHubDoesNotUndoWhatItsSlidersDid() {
        EnergyHubInputs hub = EnergyHubInputs.configure(em, pick);
        GCUtility member = (GCUtility) UtilitiesCollection.findFirst(
                em.c_gridConnections, gc -> gc.p_gridConnectionID.equals(pick.get(0)));
        assertNotNull(member);
        boolean wasActive = member.v_isActive;

        hub.removeFrom(em);

        assertTrue(member.c_parentCoops.isEmpty(), "the member is unbound from the coop that is gone");
        assertEquals(wasActive, member.v_isActive, "and is otherwise untouched");
        assertNotNull(member.v_liveData, "its live data is the model's, not the coop's");
    }

    /**
     * A hub and a committed map filter stand at the same time, and ending one does not end the other — the
     * arrangement the two are for, since a hub narrows the sliders AND the results and a filter only the
     * results. The engine allows it: every loop walks {@code pop_energyCoops}.
     */
    @Test
    void aHubAndAFilterStandTogetherAndEndSeparately() {
        SimulationSession session = session();
        EnergyHubInputs hub = EnergyHubInputs.configure(em, pick);
        String filterCoopId = session.configureFilterCoop(pick);

        assertNotEquals(hub.coopId(), filterCoopId, "two selections, two coops");
        assertNotNull(coopById(hub.coopId()));
        assertNotNull(coopById(filterCoopId));

        hub.removeFrom(em);

        assertNull(coopById(hub.coopId()), "the hub's is gone");
        assertNotNull(coopById(filterCoopId), "the filter's is not");

        session.clearFilterCoop();
        assertNull(coopById(filterCoopId));
    }

    /**
     * A hub survives the model being replaced, which is what would let a scenario press leave it standing.
     *
     * <p>DISABLED: the coop is not rebuilt on the new model yet, so {@code coopOn} answers null after a swap.
     */
    @Test
    @Disabled("a hub's coop is not yet rebuilt on the model a scenario press deserializes")
    void aHubKeepsWorkingAfterTheModelIsReplaced() {
        EnergyHubInputs hub = EnergyHubInputs.configure(em, pick);
        assertNotNull(hub.coopOn(em));

        assertNotNull(hub.coopOn(businesspark()),
                "the hub puts its coop back on whatever model it is handed");
    }

    /**
     * And it keeps the SAME id across that rebuild — the sharper of the two, because the request that
     * presses a scenario is CARRYING the id from before the press. An id that changed mid-request would 404
     * the slider writes and results read in that same request.
     *
     * <p>DISABLED alongside the one above.
     */
    @Test
    @Disabled("a hub's coop id does not yet survive the model being replaced")
    void theHubKeepsOneIdAcrossThatRebuild() {
        EnergyHubInputs hub = EnergyHubInputs.configure(em, pick);
        String idBefore = hub.coopId();

        hub.coopOn(businesspark());

        assertEquals(idBefore, hub.coopId(), "the id the interface is holding still names the hub");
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
                em, InputCatalog.forProject(em, project, null), "businesspark", false, "Bedrijventerrein");
    }

    private EnergyCoop coopById(String uid) {
        return UtilitiesCollection.findFirst(em.pop_energyCoops, c -> c.p_uid.equals(uid));
    }
}
