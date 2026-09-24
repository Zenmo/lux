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
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * What {@link GridConnectionFilters} means against a real dataset.
 *
 * <p>The unit test beside it pins the empty-set behaviour. These are the three claims that need actual
 * connections:
 *
 * <ul>
 *   <li><b>{@code active} is the model's own word.</b> The filters work on a list that has already left the
 *       model's hands, so they ask {@code gc.f_isActive()} where the model asks which collection a
 *       connection is in. If those two ever disagree, every "active houses" reading in the interface is
 *       quietly wrong, and this is the only place that would say so.</li>
 *   <li><b>A filter hands back a copy.</b> The sliders hold on to what they are given; handing back one of
 *       {@code c_gridConnections} / {@code c_pausedGridConnections} would let an effect reorder the model
 *       by accident.</li>
 *   <li><b>Name priority tells the two screens apart.</b> The area is handed every connection the model
 *       holds, which carries BOTH the {@code Main *} and {@code EnergyHub *} sets, and gets the main one.
 *       A hub is handed its coop, which carries only its own, and gets that. No list has to be in any
 *       particular order for either answer to be right.</li>
 * </ul>
 *
 * <p>One model load for the class (~10 s); nothing here mutates the model, so the anchors are untouched.
 */
public class GridConnectionFiltersTest {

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
                idsOf(GridConnectionFilters.getActive(all)),
                "f_isActive() has to answer for a list the model no longer owns");
        assertEquals(all.size(),
                GridConnectionFilters.getActive(all).size() + GridConnectionFilters.getPaused(all).size(),
                "and every connection is one or the other");
    }

    @Test
    void everyFilterHandsBackACopy() {
        List<GridConnection> all = em.f_getAllGridConnections();
        int sizeBefore = all.size();

        List<GridConnection> active = GridConnectionFilters.getActive(all);
        assertNotSame(all, active);
        active.clear();

        assertEquals(sizeBefore, all.size(), "clearing a filter's answer left the input alone");
        assertFalse(em.f_getActiveGridConnections().isEmpty(), "...and the model alone");
    }

    /**
     * The area is driven BY NAME, a hub BY FLAG — and they still land on different connections.
     *
     * <p>The area carries both sets, so {@code Main solarfarm slider} picks its own out of them. A hub is
     * handed its coop, which does not contain the main connection at all, so the lookup falls through to
     * {@code p_isSliderGC} and finds the {@code EnergyHub *} asset the hub took in. Only the main ids are
     * looked up by name anywhere, which is what the source does.
     */
    @Test
    void theAreaDrivesTheMainConnectionsAndAHubItsOwn() {
        List<GridConnection> area = em.f_getAllGridConnections();
        List<GridConnection> hub = EnergyHubInputs.configure(em, hubMembers)
                .coopOn(em)
                .f_getMemberGridConnectionsCollectionPointer();

        assertEquals(GridConnectionFilters.MAIN_SOLAR_SLIDER_GC_ID,
                GridConnectionFilters.getSliderSolarFarm(area).p_gridConnectionID);
        assertEquals(GridConnectionFilters.MAIN_WIND_SLIDER_GC_ID,
                GridConnectionFilters.getSliderWindFarm(area).p_gridConnectionID);
        assertEquals(GridConnectionFilters.MAIN_BATTERY_SLIDER_GC_ID,
                GridConnectionFilters.getSliderBattery(area).p_gridConnectionID);

        assertEquals(EnergyHubInputs.EHUB_SOLAR_SLIDER_GC_ID,
                GridConnectionFilters.getSliderSolarFarm(hub).p_gridConnectionID);
        assertEquals(EnergyHubInputs.EHUB_WIND_SLIDER_GC_ID,
                GridConnectionFilters.getSliderWindFarm(hub).p_gridConnectionID);
        assertEquals(EnergyHubInputs.EHUB_BATTERY_SLIDER_GC_ID,
                GridConnectionFilters.getSliderBattery(hub).p_gridConnectionID);
    }

    /**
     * The area's set still CONTAINS the hub's synthetic connections — it is one model, and a solar farm a
     * hub builds stands in the area. Only which one the area's slider DRIVES differs, and the main id
     * settles that: both are flagged {@code p_isSliderGC}, so without the name the area could pick either.
     */
    @Test
    void theAreaCountsTheHubsConnectionsWithoutDrivingThem() {
        List<GridConnection> area = em.f_getAllGridConnections();

        assertNotNull(GridConnectionFilters.getById(area, EnergyHubInputs.EHUB_SOLAR_SLIDER_GC_ID));
        assertNotSame(
                GridConnectionFilters.getById(area, EnergyHubInputs.EHUB_SOLAR_SLIDER_GC_ID),
                GridConnectionFilters.getSliderSolarFarm(area));
    }

    private static Set<String> idsOf(List<GridConnection> gridConnections) {
        Set<String> out = new LinkedHashSet<>();
        for (GridConnection gc : gridConnections) {
            out.add(gc.p_gridConnectionID);
        }
        return out;
    }
}
