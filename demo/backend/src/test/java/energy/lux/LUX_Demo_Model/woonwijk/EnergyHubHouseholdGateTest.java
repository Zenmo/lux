package energy.lux.LUX_Demo_Model.woonwijk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.CatalogGroup;
import energy.lux.dto.CatalogResponse;
import energy.lux.dto.CatalogSlider;
import energy.lux.dto.CatalogTab;
import energy.lux.dto.ValuesRequest;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.loader.Loader;
import energy.lux.service.SimulationSession;
import energy.lux.uiservices.inputs.InputCatalog;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The other half of {@code businesspark/EnergyHubCatalogTest}'s page gate (issue #155): a hub of HOUSES serves
 * the household groups. Businesspark cannot show this — it has no houses at all — so the assertion that the
 * gate is a gate and not a blanket "companies only" belongs here.
 *
 * <p>This is `f_initializeElectricityPages`' {@code hasHouses} over the hub's connections rather than the
 * model's:
 *
 * <pre>{@code
 * boolean hasHouses = uI_Tabs.f_getActiveSliderGridConnections_houses().size() > 0;
 * if (hasHouses) { c_loadedPageGroups.add(gr_electricitySliders_households); }
 * }</pre>
 *
 * <p>One model load for the class; nothing here mutates the model, so the anchors are untouched.
 */
public class EnergyHubHouseholdGateTest {

    private static EnergyModel em;
    private static InputCatalog modelCatalog;
    private static List<String> houseMembers;

    @BeforeAll
    static void loadWoonwijk() {
        em = Loader.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .user(UserBuilder.getUser())
                .db(new DataReaderWoonwijk())
                .build()
                .loadAndBuild();
        modelCatalog = InputCatalog.forProject(em, ProjectSettingsBuilder.getProjectSettings(), null);

        List<String> members = new ArrayList<>();
        for (GCHouse house : em.Houses) {
            if (house.f_isActive()) {
                members.add(house.p_gridConnectionID);
            }
            if (members.size() == 4) {
                break;
            }
        }
        assertTrue(members.size() >= 2, "the residential demo needs at least two active houses");
        houseMembers = List.copyOf(members);
    }

    @Test
    void aHubOfHousesServesTheHouseholdGroupsAndNoCompanyGroup() {
        SimulationSession session =
                new SimulationSession(em, modelCatalog, "woonwijk", true, "Woonwijk");

        session.configureEnergyHub(houseMembers);
        CatalogResponse hubCatalog = session.getCatalog(true);
        assertNotNull(hubCatalog);
        Set<String> groups = groupIds(hubCatalog);

        assertTrue(groups.contains("el_households"), "a hub of houses serves the household electricity page");
        assertFalse(groups.contains("el_companies"),
                "no company joined this hub, so no company page - the gate is a gate, not a preference");
        assertFalse(groups.contains("wm_companies"));
        assertTrue(groupIds(session.getCatalog(false)).containsAll(groups),
                "a hub can only narrow the model's groups, never widen them");
    }

    /**
     * The other side of the gate: a value for a slider the hub is NOT served cannot move anything from the
     * hub, however it got into the request.
     *
     * <p>This is what makes one set of sliders safe to serve to two screens. The presence predicate that
     * hides the company page from a hub of houses is the same one {@code InputCatalog.applyValues} asks
     * before it applies anything, so a stale or hand-made body aimed at `?hub=true` is skipped rather than
     * quietly converting every company in the area.
     */
    @Test
    void aHubWriteCannotReachASliderTheHubIsNotServed() {
        SimulationSession session =
                new SimulationSession(em, modelCatalog, "woonwijk", true, "Woonwijk");
        session.configureEnergyHub(houseMembers);

        String companySlider = ElectricitySliderIds.COMPANY_ROOFTOP_PV_PCT;
        double areaBefore = sliderValue(session.getCatalog(false), companySlider);
        assertFalse(groupIds(session.getCatalog(true)).contains("el_companies"),
                "precondition: this hub is not served the company page");

        session.updateValues(new ValuesRequest(null, Map.of(companySlider, 100.0)), false, true);

        assertEquals(areaBefore, sliderValue(session.getCatalog(false), companySlider), 1e-9,
                "a hub of houses must not be able to put PV on every company in the area");
    }

    /** The value the model-wide document reports for one slider. Fails loudly if it does not serve it. */
    private static double sliderValue(CatalogResponse catalog, String sliderId) {
        for (CatalogTab tab : catalog.getTabs()) {
            for (CatalogGroup group : tab.getGroups()) {
                for (CatalogSlider slider : group.getSliders()) {
                    if (sliderId.equals(slider.getId())) {
                        return slider.getValue();
                    }
                }
            }
        }
        throw new AssertionError("catalogue does not serve " + sliderId);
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
