package energy.lux.LUX_Demo_Model.businesspark;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.*;
import energy.lux.loader.Loader;
import energy.lux.loader.ProjectSettings;
import energy.lux.loader.User;
import energy.lux.uiservices.catalog.SliderCatalog;
import energy.lux.uiservices.catalog.SliderScope;

import java.util.*;

import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Issue #155 gate test for the GC-SCOPED slider catalogue — the sliders of one energy hub.
 *
 * <p>What it pins, and why each one is worth pinning:
 * <ul>
 *   <li><b>The whole-model path did not move.</b> {@code forProject} must be exactly
 *       {@code forScope(…, wholeModel())}, compared as the SERIALISED document rather than by reading the
 *       delegation in the source. Threading a scope through ~80 population reads is the kind of change that
 *       silently narrows one of them, and the anchor tests would not catch it: they exercise the catalogue
 *       only on the residential 2030 scenarios.</li>
 *   <li><b>A hub of companies serves no household sliders, and vice versa.</b> That is the issue's own
 *       wording ("only show the house sliders when there are houses included in your ehub configuration").
 *       It is asserted on the DOCUMENT, because it is meant to fall out of the existing presence gates —
 *       if someone later "fixes" it with a filter somewhere else, this test still holds, and if the gates
 *       stop working it fails.</li>
 *   <li><b>The hub's collective sliders drive the hub's OWN slider-GCs.</b> The loader has created
 *       {@code EnergyHub solarfarm/windfarm/battery slider} since it was ported and nothing read them; if a
 *       scoped catalogue bound them back to the {@code Main *} GCs, a hub's solar slider would silently move
 *       the whole area's solar park.</li>
 *   <li><b>An empty / unknown scope cannot throw.</b> A member id that no connection carries (a hub whose
 *       model was reloaded under it) must narrow the population, not blow up a request.</li>
 * </ul>
 *
 * <p>One model load for the whole class, like {@link CompanyCatalogTest}.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public class SliderScopeTest {

    private static EnergyModel em;
    private static ProjectSettings project;
    /** Two real, active company connections — the smallest thing that is a hub. */
    private static final List<String> COMPANY_IDS = new ArrayList<>();

    @BeforeAll
    static void loadBusinesspark() {
        SurveyProvider.assertFixture();
        project = ProjectSettingsBuilder.getProjectSettings();
        em = Loader.builder().project(project).user(User.builder().build())
                .db(new DataReaderBusinesspark()).zormCompanyBuilder(new ZormCompanyBuilderBusinesspark())
                .build().loadAndBuild();
        em.f_runRapidSimulation();
        for (GCUtility gc : em.UtilityConnections) {
            if (gc.v_isActive) COMPANY_IDS.add(gc.p_gridConnectionID);
            if (COMPANY_IDS.size() == 2) break;
        }
        assertEquals(2, COMPANY_IDS.size(), "businesspark must contain at least two active company connections");
        System.out.println("[#155] hub members = " + COMPANY_IDS);
    }

    /** The main interface is the whole model, byte for byte — the delegation is not a claim, it is measured. */
    @Test
    void theWholeModelCatalogueIsUnchangedByTheScopeParameter() {
        Map<String, Object> viaProject = SliderCatalog.forProject(em, project).toMap(em, "Huidige situatie");
        Map<String, Object> viaScope =
                SliderCatalog.forScope(em, project, SliderScope.wholeModel()).toMap(em, "Huidige situatie");
        assertEquals(viaProject.toString(), viaScope.toString(),
                "forProject must be forScope(wholeModel()) — same tabs, same groups, same sliders, same values");
    }

    /**
     * A hub of two COMPANIES: company groups yes, household groups no.
     *
     * <p>Read off the document's own group ids rather than off a hardcoded slider list, so the assertion
     * survives a group gaining or losing a slider.
     */
    @Test
    void aHubOfCompaniesServesNoHouseholdSliders() {
        Set<String> groups = groupIds(SliderCatalog
                .forScope(em, project, SliderScope.members(COMPANY_IDS))
                .toMap(em, "Huidige situatie"));

        assertTrue(groups.contains("el_companies"),
                "a hub of companies must still serve the company sliders, got " + groups);
        for (String g : groups) {
            assertFalse(g.contains("households"),
                    "a hub with no houses must serve no household group, but got " + g);
        }
    }

    /** The mirror image, and the reason the rule is not "companies are special": an EMPTY hub serves neither. */
    @Test
    void aHubWithNeitherHousesNorCompaniesServesNeitherSet() {
        Set<String> groups = groupIds(SliderCatalog
                .forScope(em, project, SliderScope.members(List.of("no such connection", "nor this one")))
                .toMap(em, "Huidige situatie"));

        for (String g : groups) {
            assertFalse(g.contains("households") || g.contains("companies"),
                    "an empty hub must serve no household and no company group, but got " + g);
        }
    }

    /**
     * The collective sliders of a hub are bound to the hub's OWN slider-GCs.
     *
     * <p>`boundGcId` is the field the document carries for exactly this, so the test reads what the frontend
     * reads. If the loader did not create the e-hub slider GCs for this project the sliders are absent
     * altogether — which is the honest outcome, and is asserted as such rather than skipped silently.
     */
    @Test
    void theHubsCollectiveSlidersDriveTheHubsOwnSliderConnections() {
        Map<String, String> modelBinds = boundGcIds(SliderCatalog
                .forProject(em, project).toMap(em, "Huidige situatie"));
        Map<String, String> hubBinds = boundGcIds(SliderCatalog
                .forScope(em, project, SliderScope.members(COMPANY_IDS)).toMap(em, "Huidige situatie"));

        assertEquals(SliderScope.MAIN_SOLAR_SLIDER, modelBinds.get("large_scale_pv_ha"));
        assertEquals(SliderScope.MAIN_WIND_SLIDER, modelBinds.get("large_scale_wind_mw"));
        assertEquals(SliderScope.MAIN_BATTERY_SLIDER, modelBinds.get("grid_batteries_mwh"));

        // The loader creates these three whenever the project has more than one company building, which the
        // businesspark does — so on THIS project they must be there and must be the hub's own.
        assertNotNull(findProduction(SliderScope.EHUB_SOLAR_SLIDER), "loader must create the e-hub solar slider GC");
        assertEquals(SliderScope.EHUB_SOLAR_SLIDER, hubBinds.get("large_scale_pv_ha"));
        assertEquals(SliderScope.EHUB_WIND_SLIDER, hubBinds.get("large_scale_wind_mw"));
        assertEquals(SliderScope.EHUB_BATTERY_SLIDER, hubBinds.get("grid_batteries_mwh"));
    }

    /** Order and duplicates in the member list must not produce two different catalogues. */
    @Test
    void theScopeKeyIsOrderAndDuplicateInsensitive() {
        List<String> reversed = new ArrayList<>(COMPANY_IDS);
        Collections.reverse(reversed);
        reversed.add(COMPANY_IDS.get(0)); // a duplicate, as a careless caller would send it

        assertEquals(SliderScope.members(COMPANY_IDS).cacheKey(), SliderScope.members(reversed).cacheKey(),
                "the same hub named in a different order is the same hub");
    }

    // ------------------------------------------------------------------ helpers

    private static GCEnergyProduction findProduction(String id) {
        for (GCEnergyProduction gc : em.EnergyProductionSites) {
            if (id.equals(gc.p_gridConnectionID)) return gc;
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static Set<String> groupIds(Map<String, Object> doc) {
        Set<String> out = new LinkedHashSet<>();
        for (Map<String, Object> tab : (List<Map<String, Object>>) doc.get("tabs")) {
            for (Map<String, Object> group : (List<Map<String, Object>>) tab.get("groups")) {
                out.add((String) group.get("id"));
            }
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> boundGcIds(Map<String, Object> doc) {
        Map<String, String> out = new LinkedHashMap<>();
        for (Map<String, Object> tab : (List<Map<String, Object>>) doc.get("tabs")) {
            for (Map<String, Object> group : (List<Map<String, Object>>) tab.get("groups")) {
                for (Map<String, Object> slider : (List<Map<String, Object>>) group.get("sliders")) {
                    Object bound = slider.get("boundGcId");
                    if (bound != null) out.put((String) slider.get("id"), (String) bound);
                }
            }
        }
        return out;
    }
}
