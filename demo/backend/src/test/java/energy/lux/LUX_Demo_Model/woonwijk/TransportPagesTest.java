package energy.lux.LUX_Demo_Model.woonwijk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.CatalogGroup;
import energy.lux.dto.CatalogSlider;
import energy.lux.dto.CatalogTab;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.loader.Loader;
import energy.lux.mapper.CatalogMapper;
import energy.lux.uiservices.inputs.CompanyInputsFactory;
import energy.lux.uiservices.inputs.InputCatalog;
import energy.lux.uiservices.inputs.InputCatalogFactory;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The company Transport pages show only while the companies own vehicles those pages can act on.
 *
 * <p>The residential demo starts with companies but no company vehicles, so it starts without these pages.
 * A company dashboard can add vehicles later, and the next catalog read must then show them.
 */
public class TransportPagesTest {

    @Test
    void companyTransportPagesFollowTheCompanyFleet() {
        EnergyModel em = Loader.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .user(UserBuilder.getUser())
                .db(new DataReaderWoonwijk())
                .build()
                .loadAndBuild();
        InputCatalog catalog = InputCatalogFactory.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .build()
                .createInputCatalog(em);

        Map<String, List<String>> before = mobilityGroups(catalog, em);
        assertTrue(before.keySet().stream().noneMatch(id -> id.startsWith("mob_companies")),
                "no company vehicles, so no company Transport pages: " + before.keySet());

        GCUtility company = em.UtilityConnections.stream().filter(gc -> gc.v_isActive).findFirst().orElseThrow();
        new CompanyInputsFactory().create().applyValue(em, "sl_petroleumFuelCarsCompany", 10, company);

        Map<String, List<String>> after = mobilityGroups(catalog, em);
        assertEquals(
                List.of("company_spread_charging", "company_mobility_demand_reduction_pct"),
                after.get("mob_companies1"));
        assertEquals(
                List.of("company_cars_petroleum_pct", "company_cars_electric_pct", "company_cars_hydrogen_pct"),
                after.get("mob_companies2"),
                "cars only: the van rows stay hidden");
        assertTrue(!after.containsKey("mob_companies3"), "no trucks, so no truck page");
    }

    private static Map<String, List<String>> mobilityGroups(InputCatalog catalog, EnergyModel em) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (CatalogTab tab : CatalogMapper.INSTANCE.toResponse(catalog, em, null, null, false).getTabs()) {
            if (!tab.getId().equals("mobility")) {
                continue;
            }
            for (CatalogGroup group : tab.getGroups()) {
                out.put(group.getId(), group.getSliders().stream()
                        .filter(slider -> !slider.getHidden())
                        .map(CatalogSlider::getId)
                        .toList());
            }
        }
        return out;
    }
}
