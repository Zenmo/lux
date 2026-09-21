package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.uiservices.inputs.EnergyHubInputs;
import energy.lux.uiservices.inputs.GridConnectionFilters;
import energy.lux.uiservices.inputs.GridConnectionScopes;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * What {@link GridConnectionScopes} and {@link GridConnectionFilters} mean against a real dataset.
 *
 * <p>The unit test beside them (`backend/…/service/GridConnectionScopesTest`) pins the list arithmetic on
 * a bare model. These are the three claims that need actual connections:
 *
 * <ul>
 *   <li><b>{@code active} is the model's own word.</b> The filters work on a list that has already left
 *       the model's hands, so they ask {@code gc.f_isActive()} where the model asks which collection a
 *       connection is in. If those two ever disagree, every "active houses" reading in the interface is
 *       quietly wrong, and this is the only place that would say so.</li>
 *   <li><b>A filter hands back a copy.</b> The sliders hold on to what they are given; handing back one
 *       of {@code c_gridConnections} / {@code c_pausedGridConnections} would let an effect reorder the
 *       model by accident.</li>
 *   <li><b>The ordering contract.</b> A scope's own collective connections come first, which is the whole
 *       reason {@code sliderSolarFarm} can answer with {@code Main solarfarm slider} for the area and
 *       {@code EnergyHub solarfarm slider} for a hub — out of a model that carries both.</li>
 * </ul>
 *
 * <p>One model load for the class (~10 s); nothing here mutates the model, so the anchors are untouched.
 */
public class GridConnectionScopesTest {

    private static EnergyModel em;
    private static List<String> hubMembers;

    @BeforeAll
    static void loadBusinesspark() {
        SurveyProvider.assertFixture();
        em = Loader.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .user(User.builder().build())
                .db(new DataReaderBusinesspark())
                .zormCompanyBuilder(new ZormCompanyBuilderBusinesspark())
                .build()
                .loadAndBuild();

        List<String> members = new ArrayList<>();
        for (GCUtility gc : em.UtilityConnections) {
            if (gc.v_isActive) {
                members.add(gc.p_gridConnectionID);
            }
            if (members.size() == 3) {
                break;
            }
        }
        assertEquals(3, members.size(), "the demo needs three active company connections");
        hubMembers = List.copyOf(members);
    }

    @Test
    void activeMeansWhatTheModelMeansByIt() {
        List<GridConnection> all = em.f_getAllGridConnections();

        assertEquals(
                idsOf(em.f_getActiveGridConnections()),
                idsOf(GridConnectionFilters.active(all)),
                "f_isActive() has to answer for a list the model no longer owns");
        assertEquals(all.size(),
                GridConnectionFilters.active(all).size() + GridConnectionFilters.paused(all).size(),
                "and every connection is one or the other");
    }

    @Test
    void everyFilterHandsBackACopy() {
        List<GridConnection> all = em.f_getAllGridConnections();
        int sizeBefore = all.size();

        List<GridConnection> active = GridConnectionFilters.active(all);
        assertNotSame(all, active);
        active.clear();

        assertEquals(sizeBefore, all.size(), "clearing a filter's answer left the input alone");
        assertFalse(em.f_getActiveGridConnections().isEmpty(), "...and the model alone");
    }

    @Test
    void theAreaDrivesItsOwnCollectiveConnectionsAndSoDoesAHub() {
        List<GridConnection> area = GridConnectionScopes.resolve(em, GridConnectionScopes.wholeModel(em));
        List<GridConnection> hub = GridConnectionScopes.resolve(
                em, EnergyHubInputs.configure(em, hubMembers).sliderConnectionIds());

        assertNotNull(GridConnectionFilters.sliderSolarFarm(area));
        assertEquals(GridConnectionScopes.MAIN_SOLAR_SLIDER_GC_ID,
                GridConnectionFilters.sliderSolarFarm(area).p_gridConnectionID);
        assertEquals(GridConnectionScopes.MAIN_WIND_SLIDER_GC_ID,
                GridConnectionFilters.sliderWindFarm(area).p_gridConnectionID);
        assertEquals(GridConnectionScopes.MAIN_BATTERY_SLIDER_GC_ID,
                GridConnectionFilters.sliderBattery(area).p_gridConnectionID);

        assertEquals(EnergyHubInputs.EHUB_SOLAR_SLIDER_GC_ID,
                GridConnectionFilters.sliderSolarFarm(hub).p_gridConnectionID);
        assertEquals(EnergyHubInputs.EHUB_WIND_SLIDER_GC_ID,
                GridConnectionFilters.sliderWindFarm(hub).p_gridConnectionID);
        assertEquals(EnergyHubInputs.EHUB_BATTERY_SLIDER_GC_ID,
                GridConnectionFilters.sliderBattery(hub).p_gridConnectionID);
    }

    /**
     * The area's set still CONTAINS the hub's synthetic connections — it is one model, and a solar farm a
     * hub builds stands in the area. Only which one the area's slider DRIVES is decided by the order.
     */
    @Test
    void theAreaCountsTheHubsConnectionsWithoutDrivingThem() {
        List<GridConnection> area = GridConnectionScopes.resolve(em, GridConnectionScopes.wholeModel(em));

        assertNotNull(GridConnectionFilters.byId(area, EnergyHubInputs.EHUB_SOLAR_SLIDER_GC_ID));
        assertNotSame(
                GridConnectionFilters.byId(area, EnergyHubInputs.EHUB_SOLAR_SLIDER_GC_ID),
                GridConnectionFilters.sliderSolarFarm(area));
    }

    /** Every connection the model holds, each of them once, and nothing invented. */
    @Test
    void theWholeModelIsEveryConnectionExactlyOnce() {
        List<String> ids = GridConnectionScopes.wholeModel(em);
        Set<String> distinct = new LinkedHashSet<>(ids);

        assertEquals(ids.size(), distinct.size(), "no connection is named twice");
        assertEquals(idsOf(em.f_getAllGridConnections()), distinct, "and none is missing or invented");
        assertEquals(GridConnectionScopes.MAIN_SOLAR_SLIDER_GC_ID, ids.get(0));
        assertTrue(ids.indexOf(EnergyHubInputs.EHUB_SOLAR_SLIDER_GC_ID) > 2,
                "the hub's connections are in the set, behind the area's own");
        assertEquals(em.f_getAllGridConnections().size(), ids.size());
    }

    private static Set<String> idsOf(List<GridConnection> gridConnections) {
        Set<String> out = new LinkedHashSet<>();
        for (GridConnection gc : gridConnections) {
            out.add(gc.p_gridConnectionID);
        }
        return out;
    }
}
