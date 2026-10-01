package energy.lux.LUX_Demo_Model.woonwijk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.CatalogGroup;
import energy.lux.dto.CatalogResponse;
import energy.lux.dto.CatalogTab;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.loader.Loader;
import energy.lux.mapper.CatalogMapper;
import energy.lux.service.SimulationSession;
import energy.lux.uiservices.inputs.InputCatalog;
import energy.lux.uiservices.inputs.InputCatalogFactory;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Who may join an energy hub, and which pages a hub then shows.
 *
 * <p>A hub is about businesses. A house can never join one. A hub needs at least two connections, and at
 * least one of them must be a company. Any other kind of connection may join, as long as it is drawn on the
 * map.
 *
 * <p>The residential demo is the right place for these rules. It is full of houses, so it is where a hub
 * can most easily be built wrongly, and it also has companies, so a correct hub can be built too.
 *
 * <p>One model load for the class. Nothing here recomputes, so the anchor values are untouched.
 */
public class EnergyHubScopeTest {

    private static EnergyModel em;
    private static InputCatalog modelCatalog;

    /** Two connections that may join a hub, at least one of them a company. */
    private static List<String> hubMembers;
    /** Two houses, which may not. */
    private static List<String> houseMembers;

    @BeforeAll
    static void loadWoonwijk() {
        em = Loader.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .user(UserBuilder.getUser())
                .db(new DataReaderWoonwijk())
                .build()
                .loadAndBuild();
        modelCatalog = InputCatalogFactory.builder().project(ProjectSettingsBuilder.getProjectSettings()).build().createInputCatalog(em);

        List<String> houses = new ArrayList<>();
        for (GCHouse house : em.Houses) {
            if (house.f_isActive() && houses.size() < 2) {
                houses.add(house.p_gridConnectionID);
            }
        }
        assertEquals(2, houses.size(), "the residential demo needs two active houses");
        houseMembers = List.copyOf(houses);

        // A company first, because a hub needs one, then any second connection that is not a house.
        List<String> members = new ArrayList<>();
        for (GCUtility company : em.UtilityConnections) {
            if (company.v_isActive) {
                members.add(company.p_gridConnectionID);
                break;
            }
        }
        assertEquals(1, members.size(), "the residential demo needs an active company");
        for (GridConnection gc : em.f_getAllGridConnections()) {
            if (!(gc instanceof GCHouse) && !members.contains(gc.p_gridConnectionID)) {
                members.add(gc.p_gridConnectionID);
                break;
            }
        }
        assertEquals(2, members.size(), "the residential demo needs a second connection that is not a house");
        hubMembers = List.copyOf(members);
    }

    /**
     * A house cannot join a hub, and the message says which id was the problem.
     *
     * <p>This is checked on the server and not only in the interface, because a request can arrive without
     * the interface.
     */
    @Test
    void aHouseCannotJoinAHub() {
        SimulationSession session = session();

        IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> session.configureEnergyHub(houseMembers));

        assertTrue(thrown.getMessage().contains("house"), thrown.getMessage());
        assertTrue(thrown.getMessage().contains(houseMembers.get(0)), thrown.getMessage());
    }

    /** One connection is not a hub, whatever kind it is. */
    @Test
    void aHubNeedsTwoConnections() {
        SimulationSession session = session();

        assertThrows(IllegalArgumentException.class,
                () -> session.configureEnergyHub(List.of(hubMembers.get(0))));
    }

    /** Two connections are not enough on their own. One of them has to be a company. */
    @Test
    void aHubNeedsACompany() {
        SimulationSession session = session();
        List<String> withoutACompany = new ArrayList<>();
        for (GridConnection gc : em.f_getAllGridConnections()) {
            if (!(gc instanceof GCHouse) && !(gc instanceof GCUtility) && withoutACompany.size() < 2) {
                withoutACompany.add(gc.p_gridConnectionID);
            }
        }
        if (withoutACompany.size() < 2) {
            return;   // this dataset has no two non-house, non-company connections to try it with
        }

        IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> session.configureEnergyHub(withoutACompany));

        assertTrue(thrown.getMessage().contains("company"), thrown.getMessage());
    }

    /**
     * A hub shows the company pages and the collective page. It does not show the household pages.
     *
     * <p>A hub is about businesses, so the household rows have nothing to say on it. The whole area still
     * shows them, which is the other half of the claim: the rail is shortened for the hub only, and the
     * main screen is untouched.
     */
    @Test
    void aHubShowsCompanyAndCollectivePagesOnly() {
        SimulationSession session = session();
        String coopId = session.configureEnergyHub(hubMembers).getCoopId();

        Set<String> hubGroups = groupIds(session.getCatalog(coopId));
        Set<String> areaGroups = groupIds(session.getCatalog(null));

        assertTrue(hubGroups.contains("el_companies"), hubGroups.toString());
        assertTrue(hubGroups.contains("el_collective"), hubGroups.toString());
        for (String household : List.of("el_households", "wm_households", "mob_households1",
                "mob_households2")) {
            assertFalse(hubGroups.contains(household), household + " should not be on a hub: " + hubGroups);
        }

        assertTrue(areaGroups.contains("el_households"), "the whole area still shows its household pages");
        assertTrue(areaGroups.size() > hubGroups.size(), areaGroups + " vs " + hubGroups);
    }

    /**
     * Naming a coop is not on its own a reason to shorten the rail. Only the HUB shortens it.
     *
     * <p>A committed map filter has a coop too. A filter is a way of looking at the model, not a way of
     * editing part of it, so it keeps every page. Told apart by "is a coop named at all", every filter would
     * quietly lose the household pages.
     *
     * <p>Asked of the mapper rather than of the session, because the same coop can be read both ways here.
     * A filter coop cannot serve a catalogue at all: it holds only the connections the user selected, and
     * the collective sliders need a slider connection in scope. A hub's coop has them because the hub adds
     * them; a filter's never will.
     */
    @Test
    void onlyTheHubShortensTheRail() {
        SimulationSession session = session();
        String coopId = session.configureEnergyHub(hubMembers).getCoopId();

        Set<String> asHub = groupIds(
                CatalogMapper.INSTANCE.toResponse(modelCatalog, em, coopId, null, true));
        Set<String> asAnyCoop = groupIds(
                CatalogMapper.INSTANCE.toResponse(modelCatalog, em, coopId, null, false));

        assertTrue(asAnyCoop.contains("el_households"), asAnyCoop.toString());
        assertFalse(asHub.contains("el_households"), asHub.toString());
        assertEquals(groupIds(session.getCatalog(null)), asAnyCoop, "the same rail as the whole area");
    }

    // ------------------------------------------------------------------ helpers

    private static SimulationSession session() {
        return new SimulationSession(em, modelCatalog, "woonwijk", "Woonwijk");
    }

    private static Set<String> groupIds(CatalogResponse catalog) {
        Set<String> out = new LinkedHashSet<>();
        for (CatalogTab tab : catalog.getTabs()) {
            for (CatalogGroup group : tab.getGroups()) {
                out.add(group.getId());
            }
        }
        return out;
    }
}
