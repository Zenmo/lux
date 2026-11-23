package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.engine.GridNode
import energy.lux.engine.J_ProfilePointer
import energy.lux.engine.dataclasses.J_AVGC_data
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.engine.energyassets.J_EAConsumption
import energy.lux.engine.gridconnections.GCHouse
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementSimple
import energy.lux.engine.optionlists.OL_EnergyAssetType
import energy.lux.engine.optionlists.OL_EnergyCarriers
import energy.lux.engine.optionlists.OL_GISObjectType
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType
import energy.lux.engine.optionlists.OL_GridNodeType
import energy.lux.engine.optionlists.OL_HeatNodeType
import energy.lux.engine.optionlists.OL_ProfileUnits
import energy.lux.loader.DefaultHeatingStrategySettings
import energy.lux.mapper.CatalogMapper
import energy.lux.uiservices.ProjectSettings
import energy.lux.uiservices.engineinterfaces.heat.HeatingSystemsUtil
import energy.lux.uiservices.engineinterfaces.heat.companyDashboard.CompanyHeatingSystemsRadioButton
import energy.lux.uiservices.inputs.ElectricityInputs
import energy.lux.uiservices.inputs.ElectricityInputsFactory
import energy.lux.uiservices.inputs.HeatInputs
import energy.lux.uiservices.inputs.HeatInputsFactory
import energy.lux.uiservices.inputs.InputCatalogFactory
import energy.lux.uiservices.inputs.InputDef
import energy.lux.uiservices.inputs.InputType
import energy.lux.uiservices.inputs.MainInterfaceInputsFactory
import energy.lux.uiservices.inputs.MobilityInputs
import energy.lux.uiservices.inputs.MobilityInputsFactory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Tests for dynamic heat-node visibility in /geo, uniform slider heat-node connect/disconnect,
 * and catalog mapping of the Warmtenet group.
 */
class GeoHeatNodesTest {

    private fun testAvgcData(): J_AVGC_data = J_AVGC_data.builder()
        .minGasBurnerOutputCapacity_kW(5.0)
        .avgEfficiencyGasBurner_fr(0.9)
        .avgOutputTemperatureGasBurner_degC(70.0)
        .minHeatpumpElectricCapacity_kW(1.0)
        .avgEfficiencyHeatpump_fr(0.5)
        .avgOutputTemperatureHybridHeatpump_degC(45.0)
        .avgOutputTemperatureElectricHeatpump_degC(45.0)
        .minDistrictHeatingDeliverySetOutputCapacity_kW(5.0)
        .avgOutputTemperatureDistrictHeatingDeliverySet_degC(70.0)
        .avgEfficiencyDistrictHeatingDeliverySet_fr(0.95)
        .build()

    private fun heatNode(
        em: EnergyModel,
        id: String,
        type: OL_HeatNodeType,
        lat: Double,
        lon: Double,
    ): GridNode = em.add_pop_gridNodes().apply {
        val node = this
        energyModel = em
        p_gridNodeID = id
        p_nodeType = OL_GridNodeType.MT
        p_heatNodeType = type
        p_energyCarrier = OL_EnergyCarriers.HEAT
        p_latitude = lat
        p_longitude = lon
        gisObject = em.add_pop_GIS_Objects().apply {
            p_id = id
            p_GISObjectType = OL_GISObjectType.GRIDNODE
            p_latitude = lat
            p_longitude = lon
            containedGridNodes.add(node)
        }
    }

    @Test
    fun geoPayloadGatesTransportAndDistributionHeatNodes() {
        val em = EnergyModel()
        heatNode(em, "H0", OL_HeatNodeType.ROOT, 52.263, 6.132)
        val h1 = heatNode(em, "H1", OL_HeatNodeType.TRANSPORT, 52.264, 6.133)
        val h1Empty = heatNode(em, "H1_EMPTY", OL_HeatNodeType.TRANSPORT, 52.2645, 6.1335)
        val h2 = heatNode(em, "H2", OL_HeatNodeType.DISTRIBUTION, 52.265, 6.134)
        val h3 = heatNode(em, "H3", OL_HeatNodeType.DISTRIBUTION, 52.266, 6.135)
        h1.c_connectedGridNodes.add(h2)
        h1Empty.c_connectedGridNodes.add(h3)
        em.add_pop_gridNodes().apply {
            val node = this
            energyModel = em
            p_gridNodeID = "E1"
            p_nodeType = OL_GridNodeType.MVLV
            p_energyCarrier = OL_EnergyCarriers.ELECTRICITY
            p_latitude = 52.267
            p_longitude = 6.136
            gisObject = em.add_pop_GIS_Objects().apply {
                p_id = "E1"
                p_GISObjectType = OL_GISObjectType.GRIDNODE
                p_latitude = 52.267
                p_longitude = 6.136
                containedGridNodes.add(node)
            }
        }

        val dh = em.add_DistrictHeatingSystems().apply {
            energyModel = em
            p_gridConnectionID = "GC_DH"
            v_isActive = false
        }
        val house = em.add_Houses().apply {
            energyModel = em
            p_gridConnectionID = "HOUSE_1"
            v_isActive = true
        }

        val session = testSession(em)

        // With no buildings connected on H2/H3, both DISTRIBUTION and empty TRANSPORT nodes stay hidden even when DH is active.
        dh.v_isActive = true
        assertEquals(setOf("H0", "E1"), session.getGeo().gridNodes.map { it.id }.toSet())

        // Connecting a building under H2 makes H2 and its ancestor H1 visible, while empty H1_EMPTY / H3 stay hidden,
        // even when GCDistrictHeating is inactive/paused (heat import mode).
        dh.v_isActive = false
        h2.c_connectedGridConnections.add(house)
        assertEquals(setOf("H0", "H1", "H2", "E1"), session.getGeo().gridNodes.map { it.id }.toSet())
    }

    @Test
    fun heatingSystemsUtilConnectsAndDisconnectsHeatNodeCleanly() {
        val em = EnergyModel()
        em.p_timeParameters = J_TimeParameters(0.25, 2023, 0.0, 24.0, 26, 2)
        val tv = energy.lux.engine.dataclasses.J_TimeVariables(0, em.p_timeParameters)
        em.p_timeVariables = tv
        em.pp_ambientTemperature_degC = J_ProfilePointer(
            "ambient",
            doubleArrayOf(10.0),
            1.0,
            0.0,
            OL_ProfileUnits.TEMPERATURE_DEGC,
        )
        em.avgc_data = testAvgcData()
        DefaultHeatingStrategySettings().setDefaultHeatingStrategies(em)

        em.add_pop_gridNodes().apply {
            energyModel = em
            onCreate()
            p_gridNodeID = "E1"
            p_nodeType = OL_GridNodeType.MVLV
            p_energyCarrier = OL_EnergyCarriers.ELECTRICITY
        }
        val h2 = heatNode(em, "H2", OL_HeatNodeType.DISTRIBUTION, 52.265, 6.134)
        val house = em.add_Houses().apply {
            energyModel = em
            onCreate()
            p_gridConnectionID = "HOUSE_1"
            p_parentNodeElectricID = "E1"
            v_scenarioMetaData.heatNodeID = "H2"
            v_scenarioMetaData.initialHeatingType = OL_GridConnectionHeatingType.HYBRID_HEATPUMP
            v_isActive = true
            f_setHeatingManagement(
                J_HeatingManagementSimple(this, em.p_timeParameters, OL_GridConnectionHeatingType.HYBRID_HEATPUMP),
            )
        }
        house.f_initialize(em.p_timeParameters, tv)
        em.orderedCollections.orderedHeatingHouses = ArrayList(listOf(house))

        assertEquals(OL_GridConnectionHeatingType.HYBRID_HEATPUMP, house.v_scenarioMetaData.initialHeatingType)
        assertNull(house.p_parentNodeHeat)
        assertNull(house.p_parentNodeHeatID)

        val gcs = listOf<energy.lux.engine.gridconnections.GridConnection>(house)
        val ordered = em.orderedCollections.orderedHeatingHouses

        // Connect to district heating.
        HeatingSystemsUtil.setHeatingClamped(em, gcs, ordered, OL_GridConnectionHeatingType.DISTRICTHEAT, 100.0)
        assertEquals(OL_GridConnectionHeatingType.DISTRICTHEAT, house.f_getCurrentHeatingType())
        assertSame(h2, house.p_parentNodeHeat)
        assertEquals("H2", house.p_parentNodeHeatID)
        assertTrue(h2.c_connectedGridConnections.contains(house))

        // Lowering district heating converts back to GAS_BURNER (consistent with other sliders) and disconnects heat node while preserving scenario metadata.
        HeatingSystemsUtil.setHeatingClamped(em, gcs, ordered, OL_GridConnectionHeatingType.DISTRICTHEAT, 0.0)
        assertEquals(OL_GridConnectionHeatingType.GAS_BURNER, house.f_getCurrentHeatingType())
        assertNull(house.p_parentNodeHeat)
        assertNull(house.p_parentNodeHeatID)
        assertFalse(h2.c_connectedGridConnections.contains(house))
        assertEquals("H2", house.v_scenarioMetaData.heatNodeID)
        assertEquals(OL_GridConnectionHeatingType.HYBRID_HEATPUMP, house.v_scenarioMetaData.initialHeatingType)
    }

    @Test
    fun companyRadioButtonConnectsAndDisconnectsHeatNodeCleanly() {
        val em = EnergyModel()
        em.p_timeParameters = J_TimeParameters(0.25, 2023, 0.0, 24.0, 26, 2)
        val tv = energy.lux.engine.dataclasses.J_TimeVariables(0, em.p_timeParameters)
        em.p_timeVariables = tv
        em.pp_ambientTemperature_degC = J_ProfilePointer(
            "ambient",
            doubleArrayOf(10.0),
            1.0,
            0.0,
            OL_ProfileUnits.TEMPERATURE_DEGC,
        )
        em.avgc_data = testAvgcData()
        DefaultHeatingStrategySettings().setDefaultHeatingStrategies(em)

        em.add_pop_gridNodes().apply {
            energyModel = em
            onCreate()
            p_gridNodeID = "E1"
            p_nodeType = OL_GridNodeType.MVLV
            p_energyCarrier = OL_EnergyCarriers.ELECTRICITY
        }
        val h2 = heatNode(em, "H2", OL_HeatNodeType.DISTRIBUTION, 52.265, 6.134)
        val company = em.add_UtilityConnections().apply {
            energyModel = em
            onCreate()
            p_gridConnectionID = "COMP_1"
            p_parentNodeElectricID = "E1"
            v_scenarioMetaData.heatNodeID = "H2"
            v_scenarioMetaData.initialHeatingType = OL_GridConnectionHeatingType.GAS_BURNER
            v_isActive = true
            f_setHeatingManagement(
                J_HeatingManagementSimple(this, em.p_timeParameters, OL_GridConnectionHeatingType.GAS_BURNER),
            )
        }
        val heatDemandProfile = J_ProfilePointer(
            "heat_demand",
            doubleArrayOf(1.0 / 35040.0),
            1.0,
            0.0,
            OL_ProfileUnits.YEARLYTOTALFRACTION,
        )
        J_EAConsumption(
            company,
            OL_EnergyAssetType.HEAT_DEMAND,
            "Heat demand",
            10_000.0,
            OL_EnergyCarriers.HEAT,
            em.p_timeParameters,
            heatDemandProfile,
        )
        company.f_initialize(em.p_timeParameters, tv)

        assertNull(company.p_parentNodeHeat)
        assertNull(company.p_parentNodeHeatID)

        CompanyHeatingSystemsRadioButton.setCompanyHeatingType(em, company, OL_GridConnectionHeatingType.DISTRICTHEAT)
        assertEquals(OL_GridConnectionHeatingType.DISTRICTHEAT, company.f_getCurrentHeatingType())
        assertSame(h2, company.p_parentNodeHeat)
        assertEquals("H2", company.p_parentNodeHeatID)
        assertTrue(h2.c_connectedGridConnections.contains(company))

        CompanyHeatingSystemsRadioButton.setCompanyHeatingType(em, company, OL_GridConnectionHeatingType.GAS_BURNER)
        assertEquals(OL_GridConnectionHeatingType.GAS_BURNER, company.f_getCurrentHeatingType())
        assertNull(company.p_parentNodeHeat)
        assertNull(company.p_parentNodeHeatID)
        assertFalse(h2.c_connectedGridConnections.contains(company))
        assertEquals("H2", company.v_scenarioMetaData.heatNodeID)
    }

    @Test
    fun catalogMapperDefinesWarmtenetGroupOrder() {
        val em = EnergyModel()
        em.p_timeParameters = J_TimeParameters(0.25, 2023, 0.0, 24.0, 26, 2)
        em.p_timeVariables = energy.lux.engine.dataclasses.J_TimeVariables(0, em.p_timeParameters)
        val settings = ProjectSettings.builder().build()
        val warmtenetInput = InputDef(
            "cb_dh_test",
            "Zet warmtenet aan",
            "Enable district heating",
            "wm_district_heating",
            0.0,
            InputType.CHECKBOX,
            InputDef.Reader { _, _ -> 0.0 },
            InputDef.Effect { _, _, _ -> },
        )
        val mainInputs = MainInterfaceInputsFactory.builder()
            .electricityInputs(object : ElectricityInputsFactory() {
                override fun create(model: EnergyModel): ElectricityInputs = ElectricityInputs(emptyList())
            })
            .heatInputs(object : HeatInputsFactory() {
                override fun create(model: EnergyModel): HeatInputs = HeatInputs(listOf(warmtenetInput))
            })
            .mobilityInputs(object : MobilityInputsFactory() {
                override fun create(model: EnergyModel): MobilityInputs = MobilityInputs(emptyList())
            })
            .build()
        val catalog = InputCatalogFactory.builder()
            .project(settings)
            .mainInterfaceInputs(mainInputs)
            .build()
            .createInputCatalog(em)
        val response = CatalogMapper.toResponse(catalog, em, null, null)
        val warmteTab = response.tabs.first { it.id == "warmte" }
        val group = warmteTab.groups.first { it.id == "wm_district_heating" }
        assertEquals("Warmtenet", group.label)
    }
}
