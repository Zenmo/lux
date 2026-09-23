package energy.lux.LUX_Demo_Model.woonwijk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
 * An energy hub is a SCOPE, not a different screen: it is shown the same rail as the whole area, and only
 * the values and ranges those rows report narrow to its members.
 *
 * <p>Which sliders a project serves is settled once, when the catalog is built from the loaded model —
 * {@code f_initializeElectricityPages}' {@code hasHouses} / {@code hasCompanies} and their siblings.
 * Configuring a hub afterwards cannot add or remove a row. The residential demo is where that can be shown
 * from both sides, because it has houses AND companies: a hub of houses still serves the company page, and
 * the company sliders on it simply have no company of their own to report on or move.
 *
 * <p>One model load for the class; the write test puts its value back.
 */
public class EnergyHubScopeTest {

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

    /**
     * The same rail, row for row. This is the claim the whole design rests on: the interface renders one
     * document with one component, and entering a hub does not reshuffle it under the user.
     */
    @Test
    void aHubIsShownTheSameRailAsTheWholeArea() {
        SimulationSession session = session();
        CatalogResponse area = session.getCatalog(false);
        session.configureEnergyHub(houseMembers);
        CatalogResponse hub = session.getCatalog(true);
        assertNotNull(hub);

        assertEquals(groupIds(area), groupIds(hub), "same tabs and groups, in the same order");
        assertEquals(sliderIds(area), sliderIds(hub), "and the same sliders in each of them");
        assertTrue(groupIds(hub).contains("el_households"), "the residential demo serves the household page");
        assertTrue(groupIds(hub).contains("el_companies"),
                "...and the company page too, even for a hub with no company in it — which sliders exist "
                        + "is a property of the project, not of the hub");
    }

    /** What DOES narrow is the reading: the hub's household slider counts its four houses, not all of them. */
    @Test
    void theHouseholdSliderReadsTheHubsOwnHouses() {
        SimulationSession session = session();
        session.configureEnergyHub(houseMembers);

        String pv = ElectricitySliderIds.HOUSEHOLD_ROOFTOP_PV_PCT;
        double areaBefore = sliderValue(session.getCatalog(false), pv);
        double hubBefore = sliderValue(session.getCatalog(true), pv);

        session.updateValues(new ValuesRequest(null, Map.of(pv, 100.0)), false, true);

        assertEquals(100.0, sliderValue(session.getCatalog(true), pv), 0.5,
                "every house in the hub now has PV");
        double areaAfter = sliderValue(session.getCatalog(false), pv);
        assertTrue(areaAfter >= areaBefore,
                "the area counts the hub's houses too — it is one model (equal when they already had PV)");
        assertTrue(areaAfter < 100.0,
                "but only the hub's houses moved, so the area is nowhere near 100 % — this is the "
                        + "assertion that would fail if the write had escaped the hub");

        session.updateValues(new ValuesRequest(null, Map.of(pv, hubBefore)), false, true);
        assertEquals(areaBefore, sliderValue(session.getCatalog(false), pv), 0.5,
                "and putting the hub's reading back puts the area's back");
    }

    /**
     * A company slider IS served to a hub of houses — and moving it changes nothing, because the hub has no
     * company among its connections for the effect to walk.
     *
     * <p>That is the guarantee, and it is a stronger one than hiding the row: it holds for any request,
     * including a stale or hand-made body aimed at {@code ?hub=true}. What an input may reach is bounded by
     * the connections it is handed, never by what the screen happened to draw.
     */
    @Test
    void aCompanySliderOnAHubOfHousesMovesNoCompany() {
        SimulationSession session = session();
        session.configureEnergyHub(houseMembers);

        String companyPv = ElectricitySliderIds.COMPANY_ROOFTOP_PV_PCT;
        assertTrue(groupIds(session.getCatalog(true)).contains("el_companies"),
                "precondition: the hub IS served the company page");
        double areaBefore = sliderValue(session.getCatalog(false), companyPv);

        session.updateValues(new ValuesRequest(null, Map.of(companyPv, 100.0)), false, true);

        assertEquals(areaBefore, sliderValue(session.getCatalog(false), companyPv), 1e-9,
                "a hub of houses cannot put PV on every company in the area");
    }

    /** A hub of houses reads its own connections, so its company slider need not agree with the area's. */
    @Test
    void theHubAndTheAreaAnswerSeparately() {
        SimulationSession session = session();
        session.configureEnergyHub(houseMembers);

        String pv = ElectricitySliderIds.HOUSEHOLD_ROOFTOP_PV_PCT;
        session.updateValues(new ValuesRequest(null, Map.of(pv, 100.0)), false, true);
        assertNotEquals(
                sliderValue(session.getCatalog(true), pv),
                sliderValue(session.getCatalog(false), pv),
                "one slider, two readings — the whole point of scoping by connections");
    }

    private static SimulationSession session() {
        return new SimulationSession(em, modelCatalog, "woonwijk", true, "Woonwijk");
    }

    /** The value the document reports for one slider. Fails loudly if it does not serve it. */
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

    private static List<String> groupIds(CatalogResponse catalog) {
        List<String> out = new ArrayList<>();
        for (CatalogTab tab : catalog.getTabs()) {
            for (CatalogGroup group : tab.getGroups()) {
                out.add(group.getId());
            }
        }
        return out;
    }

    private static Set<String> sliderIds(CatalogResponse catalog) {
        Set<String> out = new LinkedHashSet<>();
        for (CatalogTab tab : catalog.getTabs()) {
            for (CatalogGroup group : tab.getGroups()) {
                for (CatalogSlider slider : group.getSliders()) {
                    out.add(slider.getId());
                }
            }
        }
        return out;
    }
}
