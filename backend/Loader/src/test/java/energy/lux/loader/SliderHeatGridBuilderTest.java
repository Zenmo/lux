package energy.lux.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.dataclasses.J_AVGC_data;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_GridNodeType;
import energy.lux.engine.optionlists.OL_GridOperator;
import energy.lux.engine.optionlists.OL_HeatNodeType;
import energy.lux.loader.datareader.DataReader;
import energy.lux.loader.datarecords.DistrictHeatingNodeData;
import energy.lux.loader.datarecords.GridNodeData;
import energy.lux.loader.gridconnectionbuilders.GCNeighbourhoodBuilder;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * Verifies that {@link SliderGCBuilder} pre-creates the dedicated slider heat-grid node at startup
 * and that load-time default heat-grid fallbacks keep using {@code "Heatgrid"} instead of it.
 */
public class SliderHeatGridBuilderTest {

    @Test
    void sliderGCBuilderPreCreatesHiddenRootSliderHeatGridAndDefaultFallbacksSkipIt() {
        DataReader db = new DataReader();
        db.c_gridNode_data.add(GridNodeData.builder()
                .gridnode_id("T0")
                .status(true)
                .type(OL_GridNodeType.HVMV)
                .description("Top electric node")
                .latitude(52.26)
                .longitude(6.13)
                .parent_node_id(null)
                .is_capacity_available(true)
                .capacity_kw(10_000.0)
                .build());

        SliderGCBuilder sliderGCBuilder = new SliderGCBuilder();
        sliderGCBuilder.initializeSpecificSliderGC(db);
        // Calling a second time must not duplicate the slider heat-grid node.
        sliderGCBuilder.initializeSpecificSliderGC(db);

        assertEquals(1, db.c_districtHeatingNode_data.size());
        DistrictHeatingNodeData data = db.c_districtHeatingNode_data.get(0);
        assertEquals(SliderGCBuilder.SLIDER_HEAT_GRID_ID, data.gridnode_id());
        assertTrue(data.status());
        assertSame(OL_HeatNodeType.ROOT, data.type());
        assertNull(data.parent_node_id());
        assertEquals(1_000_000.0, data.capacity_kw(), 1e-9);
        assertEquals(Boolean.FALSE, data.show_on_map());

        EnergyModel em = new EnergyModel();
        em.p_timeParameters = new J_TimeParameters(0.25, 2023, 0.0, 24.0, 26, 2);
        em.p_timeVariables = new J_TimeVariables(0, em.p_timeParameters);
        J_AVGC_data avgc = J_AVGC_data.builder()
                .minDistrictHeatingDeliverySetOutputCapacity_kW(10.0)
                .avgOutputTemperatureDistrictHeatingDeliverySet_degC(70.0)
                .avgEfficiencyDistrictHeatingDeliverySet_fr(0.95)
                .build();
        em.avgc_data = avgc;

        LoaderProjectSettings settings = new TestProjectSettings();
        GridNodeBuilder gridNodeBuilder = new GridNodeBuilder();
        gridNodeBuilder.createGridOperator(settings, em);
        EnergyAssetCreator assetCreator = new EnergyAssetCreator();
        gridNodeBuilder.f_createGridNodes(db, settings, assetCreator, new GISBuilder(), em);

        GridNode sliderNode = em.pop_gridNodes.stream()
                .filter(n -> SliderGCBuilder.SLIDER_HEAT_GRID_ID.equals(n.p_gridNodeID))
                .findFirst()
                .orElseThrow();
        assertSame(OL_EnergyCarriers.HEAT, sliderNode.p_energyCarrier);
        assertSame(OL_HeatNodeType.ROOT, sliderNode.p_heatNodeType);
        assertEquals(1_000_000.0, sliderNode.p_capacity_kW, 1e-9);
        assertFalse(sliderNode.p_realCapacityAvailable);
        assertNotNull(sliderNode.gisObject);
        assertFalse(sliderNode.gisObject.p_showOnMap);

        // EnergyAssetCreator fallback for a GC without heatNodeID must skip Slider Heatgrid and create "Heatgrid".
        GCHouse house = em.add_Houses();
        house.energyModel = em;
        house.onCreate();
        house.p_gridConnectionID = "HOUSE_DH";
        assetCreator.f_addHeatAsset(house, OL_GridConnectionHeatingType.DISTRICTHEAT, 10.0, em, avgc);
        assertEquals("Heatgrid", house.p_parentNodeHeatID);

        // GCNeighbourhoodBuilder fallback must also skip Slider Heatgrid and reuse "Heatgrid".
        String nbhHeatId = new ExposedNeighbourhoodBuilder().defaultHeatGridId(assetCreator, em);
        assertEquals("Heatgrid", nbhHeatId);
    }

    private static final class ExposedNeighbourhoodBuilder extends GCNeighbourhoodBuilder {
        String defaultHeatGridId(EnergyAssetCreator creator, EnergyModel em) {
            return getDefaultHeatGridNodeID(creator, em);
        }
    }

    private static final class TestProjectSettings extends LoaderProjectSettings {
        private TestProjectSettings() {
            super(new Builder()
                    .project_name("test")
                    .dataPath(Path.of("."))
                    .grid_operator(OL_GridOperator.ENEXIS)
                    .has_congestion_pricing(false));
        }

        private static final class Builder extends LoaderProjectSettingsBuilder<TestProjectSettings, Builder> {
            @Override
            protected Builder self() {
                return this;
            }

            @Override
            public TestProjectSettings build() {
                return null;
            }
        }
    }
}
