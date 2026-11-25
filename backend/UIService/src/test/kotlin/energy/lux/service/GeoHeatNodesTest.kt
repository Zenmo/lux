package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.engine.GridNode
import energy.lux.engine.J_ProfilePointer
import energy.lux.engine.dataclasses.J_AVGC_data
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.engine.energyassets.J_EAConsumption
import energy.lux.engine.energyassets.J_EAConversionGasBurner
import energy.lux.engine.energyassets.J_EAConversionHeatDeliverySet
import energy.lux.engine.energyassets.J_EAConversionHeatPump
import energy.lux.engine.gridconnections.GCHouse
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementSimple
import energy.lux.engine.optionlists.OL_AmbientTempType
import energy.lux.engine.optionlists.OL_EnergyAssetType
import energy.lux.engine.optionlists.OL_EnergyCarriers
import energy.lux.engine.optionlists.OL_GISObjectType
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType
import energy.lux.engine.optionlists.OL_GridNodeType
import energy.lux.engine.optionlists.OL_HeatNodeType
import energy.lux.engine.optionlists.OL_ProfileUnits
import energy.lux.inputs.HeatSliderIds
import energy.lux.loader.DefaultHeatingStrategySettings
import energy.lux.loader.SliderGCBuilder
import energy.lux.mapper.CatalogMapper
import energy.lux.uiservices.ProjectSettings
import energy.lux.uiservices.engineinterfaces.heat.HeatingSystemsUtil
import energy.lux.uiservices.engineinterfaces.heat.companyDashboard.CompanyHeatingSystemsRadioButton
import energy.lux.uiservices.maplayers.HeatGridLayer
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
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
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
        .avgLowTempHeatGridHPCOP(5.0)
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
        val precreatedSliderHeat = sliderHeatGrid(em)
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
        assertNull(HeatGridLayer.idsOf(em, precreatedSliderHeat))

        val gcs = listOf<energy.lux.engine.gridconnections.GridConnection>(house)
        val ordered = em.orderedCollections.orderedHeatingHouses

        // Connect to district heating via slider -> connects to the pre-created slider ROOT node rather than H2.
        HeatingSystemsUtil.setHeatingClamped(em, gcs, ordered, OL_GridConnectionHeatingType.DISTRICTHEAT, 100.0)
        assertEquals(OL_GridConnectionHeatingType.DISTRICTHEAT, house.f_getCurrentHeatingType())
        val sliderHeatGrid = house.p_parentNodeHeat
        assertSame(precreatedSliderHeat, sliderHeatGrid)
        assertEquals(SliderGCBuilder.SLIDER_HEAT_GRID_ID, sliderHeatGrid?.p_gridNodeID)
        assertSame(OL_HeatNodeType.ROOT, sliderHeatGrid?.p_heatNodeType)
        assertEquals(SliderGCBuilder.SLIDER_HEAT_GRID_ID, house.p_parentNodeHeatID)
        assertFalse(h2.c_connectedGridConnections.contains(house))
        assertTrue(sliderHeatGrid!!.c_connectedGridConnections.contains(house))
        assertEquals(SliderGCBuilder.SLIDER_HEAT_GRID_ID, HeatGridLayer.idsOf(em, precreatedSliderHeat)?.root)

        // Lowering district heating converts back to GAS_BURNER (consistent with other sliders) and disconnects heat node while preserving scenario metadata.
        HeatingSystemsUtil.setHeatingClamped(em, gcs, ordered, OL_GridConnectionHeatingType.DISTRICTHEAT, 0.0)
        assertEquals(OL_GridConnectionHeatingType.GAS_BURNER, house.f_getCurrentHeatingType())
        assertNull(house.p_parentNodeHeat)
        assertNull(house.p_parentNodeHeatID)
        assertFalse(sliderHeatGrid.c_connectedGridConnections.contains(house))
        assertNull(HeatGridLayer.idsOf(em, precreatedSliderHeat))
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
        val precreatedSliderHeat = sliderHeatGrid(em)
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
        assertSame(precreatedSliderHeat, company.p_parentNodeHeat)
        assertEquals(SliderGCBuilder.SLIDER_HEAT_GRID_ID, company.p_parentNodeHeatID)
        assertFalse(h2.c_connectedGridConnections.contains(company))
        assertTrue(precreatedSliderHeat.c_connectedGridConnections.contains(company))

        CompanyHeatingSystemsRadioButton.setCompanyHeatingType(em, company, OL_GridConnectionHeatingType.GAS_BURNER)
        assertEquals(OL_GridConnectionHeatingType.GAS_BURNER, company.f_getCurrentHeatingType())
        assertNull(company.p_parentNodeHeat)
        assertNull(company.p_parentNodeHeatID)
        assertFalse(precreatedSliderHeat.c_connectedGridConnections.contains(company))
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

    @Test
    fun ltDistrictHeatingConnectsSwitchesBetweenTypesAndFallsBackToGasBurner() {
        val em = newHeatModel()
        val h2 = heatNode(em, "H2", OL_HeatNodeType.DISTRIBUTION, 52.265, 6.134)
        val house = activeHouse(
            em,
            "HOUSE_LT",
            heatNodeId = "H2",
            initialType = OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP,
            yearlyHeatDemand_kWh = 15_000.0,
        )
        em.orderedCollections.orderedHeatingHouses = ArrayList(listOf(house))
        val gcs = listOf<energy.lux.engine.gridconnections.GridConnection>(house)
        val ordered = em.orderedCollections.orderedHeatingHouses

        // Switch house to LT district heating -> creates HEAT_GRID heat pump with configured COP and attaches to pre-created slider ROOT node (not H2).
        HeatingSystemsUtil.setHeatingClamped(em, gcs, ordered, OL_GridConnectionHeatingType.LT_DISTRICTHEAT, 100.0)
        assertEquals(OL_GridConnectionHeatingType.LT_DISTRICTHEAT, house.f_getCurrentHeatingType())
        val sliderHeatGrid = house.p_parentNodeHeat
        assertNotNull(sliderHeatGrid)
        assertEquals(SliderGCBuilder.SLIDER_HEAT_GRID_ID, sliderHeatGrid?.p_gridNodeID)
        assertSame(OL_HeatNodeType.ROOT, sliderHeatGrid?.p_heatNodeType)
        assertFalse(h2.c_connectedGridConnections.contains(house))
        assertTrue(sliderHeatGrid!!.c_connectedGridConnections.contains(house))

        val ltPump = house.c_heatingAssets.filterIsInstance<J_EAConversionHeatPump>().single()
        assertSame(OL_AmbientTempType.HEAT_GRID, ltPump.getAmbientTempType())
        assertEquals(5.0, ltPump.getCOP(), 1e-9)
        assertTrue(ltPump.getOutputCapacity_kW() >= 1.0 * 5.0 - 1e-9)

        // Switch from LT DH directly to HT DH -> replaces asset with delivery set and reuses the same slider ROOT node.
        HeatingSystemsUtil.setHeatingClamped(em, gcs, ordered, OL_GridConnectionHeatingType.DISTRICTHEAT, 100.0)
        assertEquals(OL_GridConnectionHeatingType.DISTRICTHEAT, house.f_getCurrentHeatingType())
        assertTrue(house.c_heatingAssets.any { it is J_EAConversionHeatDeliverySet })
        assertSame(sliderHeatGrid, house.p_parentNodeHeat)
        assertTrue(sliderHeatGrid.c_connectedGridConnections.contains(house))
        assertFalse(h2.c_connectedGridConnections.contains(house))

        // Lowering HT DH back falls back to GAS_BURNER (consistent with other sliders) and disconnects cleanly while preserving scenario metadata.
        HeatingSystemsUtil.setHeatingClamped(em, gcs, ordered, OL_GridConnectionHeatingType.DISTRICTHEAT, 0.0)
        assertEquals(OL_GridConnectionHeatingType.GAS_BURNER, house.f_getCurrentHeatingType())
        assertNull(house.p_parentNodeHeat)
        assertNull(house.p_parentNodeHeatID)
        assertFalse(sliderHeatGrid.c_connectedGridConnections.contains(house))
        assertEquals("H2", house.v_scenarioMetaData.heatNodeID)
        assertEquals(OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, house.v_scenarioMetaData.initialHeatingType)
    }

    @Test
    fun districtHeatingSlidersAlwaysConnectToDedicatedSliderRootGridNode() {
        // Subcase A: Excel defines ROOT + DISTRIBUTION heat nodes and a house designates H2_FIRST -> HT & LT sliders still create and share one new slider ROOT node.
        val emExisting = newHeatModel()
        val dist = heatNode(emExisting, "H2_FIRST", OL_HeatNodeType.DISTRIBUTION, 52.265, 6.134)
        val excelRoot = heatNode(emExisting, "H0_ROOT", OL_HeatNodeType.ROOT, 52.263, 6.132)
        val houseNull = activeHouse(
            emExisting,
            "HOUSE_NO_HEATNODE",
            heatNodeId = null,
            initialType = OL_GridConnectionHeatingType.GAS_BURNER,
        )
        val houseDesignated = activeHouse(
            emExisting,
            "HOUSE_DESIGNATED",
            heatNodeId = "H2_FIRST",
            initialType = OL_GridConnectionHeatingType.GAS_BURNER,
        )
        val existingHouses = listOf<energy.lux.engine.gridconnections.GridConnection>(houseNull, houseDesignated)
        emExisting.orderedCollections.orderedHeatingHouses = ArrayList(existingHouses)
        HeatingSystemsUtil.setHeatingClamped(
            emExisting,
            existingHouses,
            emExisting.orderedCollections.orderedHeatingHouses,
            OL_GridConnectionHeatingType.LT_DISTRICTHEAT,
            50.0,
        )
        HeatingSystemsUtil.setHeatingClamped(
            emExisting,
            existingHouses,
            emExisting.orderedCollections.orderedHeatingHouses,
            OL_GridConnectionHeatingType.DISTRICTHEAT,
            50.0,
        )
        val sliderForExisting = emExisting.pop_gridNodes.single { it.p_gridNodeID == SliderGCBuilder.SLIDER_HEAT_GRID_ID }
        assertSame(OL_HeatNodeType.ROOT, sliderForExisting.p_heatNodeType)
        assertEquals(setOf(houseNull, houseDesignated), sliderForExisting.c_connectedGridConnections.toSet())
        assertTrue(excelRoot.c_connectedGridConnections.isEmpty())
        assertTrue(dist.c_connectedGridConnections.isEmpty())

        // Subcase B: project with only the pre-created slider heat node -> HT and LT share it without creating extra heat nodes.
        val emFallback = newHeatModel()
        val houseHt = activeHouse(emFallback, "H_HT", heatNodeId = null, initialType = OL_GridConnectionHeatingType.GAS_BURNER)
        val houseLt = activeHouse(emFallback, "H_LT", heatNodeId = null, initialType = OL_GridConnectionHeatingType.GAS_BURNER)
        val houses = listOf<energy.lux.engine.gridconnections.GridConnection>(houseHt, houseLt)
        emFallback.orderedCollections.orderedHeatingHouses = ArrayList(listOf(houseHt, houseLt))

        HeatingSystemsUtil.setHeatingClamped(
            emFallback,
            houses,
            emFallback.orderedCollections.orderedHeatingHouses,
            OL_GridConnectionHeatingType.DISTRICTHEAT,
            50.0,
        )
        HeatingSystemsUtil.setHeatingClamped(
            emFallback,
            houses,
            emFallback.orderedCollections.orderedHeatingHouses,
            OL_GridConnectionHeatingType.LT_DISTRICTHEAT,
            50.0,
        )

        val heatNodes = emFallback.pop_gridNodes.filter { it.p_energyCarrier == OL_EnergyCarriers.HEAT }
        assertEquals(1, heatNodes.size)
        val heatGrid = heatNodes.single()
        assertEquals(SliderGCBuilder.SLIDER_HEAT_GRID_ID, heatGrid.p_gridNodeID)
        assertSame(OL_HeatNodeType.ROOT, heatGrid.p_heatNodeType)
        assertEquals(setOf(houseHt, houseLt), heatGrid.c_connectedGridConnections.toSet())

        // Subcase C: Excel already defines a ROOT node named "Heatgrid" -> sliders still connect to "Slider Heatgrid" and leave "Heatgrid" untouched.
        val emCollision = newHeatModel()
        val excelNamedHeatgrid = heatNode(emCollision, "Heatgrid", OL_HeatNodeType.ROOT, 52.265, 6.134)
        val houseCollision = activeHouse(
            emCollision,
            "HOUSE_COLLISION",
            heatNodeId = "Heatgrid",
            initialType = OL_GridConnectionHeatingType.GAS_BURNER,
        )
        emCollision.orderedCollections.orderedHeatingHouses = ArrayList(listOf(houseCollision))
        HeatingSystemsUtil.setHeatingClamped(
            emCollision,
            listOf<energy.lux.engine.gridconnections.GridConnection>(houseCollision),
            emCollision.orderedCollections.orderedHeatingHouses,
            OL_GridConnectionHeatingType.DISTRICTHEAT,
            100.0,
        )
        val sliderRoot = emCollision.pop_gridNodes.single { it.p_gridNodeID == SliderGCBuilder.SLIDER_HEAT_GRID_ID }
        assertSame(OL_HeatNodeType.ROOT, sliderRoot.p_heatNodeType)
        assertSame(sliderRoot, houseCollision.p_parentNodeHeat)
        assertFalse(excelNamedHeatgrid.c_connectedGridConnections.contains(houseCollision))

        // Subcase D: model without the pre-created slider heat node -> fails loudly instead of silently creating a runtime node.
        val emMissingSliderHeat = newHeatModel(withSliderHeatGrid = false)
        val houseMissing = activeHouse(
            emMissingSliderHeat,
            "HOUSE_MISSING",
            heatNodeId = null,
            initialType = OL_GridConnectionHeatingType.GAS_BURNER,
        )
        emMissingSliderHeat.orderedCollections.orderedHeatingHouses = ArrayList(listOf(houseMissing))
        assertThrows(IllegalStateException::class.java) {
            HeatingSystemsUtil.setHeatingClamped(
                emMissingSliderHeat,
                listOf<energy.lux.engine.gridconnections.GridConnection>(houseMissing),
                emMissingSliderHeat.orderedCollections.orderedHeatingHouses,
                OL_GridConnectionHeatingType.DISTRICTHEAT,
                100.0,
            )
        }
    }

    @Test
    fun heatInputsFactoryExposesHouseholdDistrictHeatingSlidersAndCoupling() {
        val em = newHeatModel()
        val gas1 = activeHouse(em, "H1", heatNodeId = null, initialType = OL_GridConnectionHeatingType.GAS_BURNER)
        val gas2 = activeHouse(em, "H2", heatNodeId = null, initialType = OL_GridConnectionHeatingType.GAS_BURNER)
        val ghostHt = activeHouse(
            em,
            "H3_GHOST",
            heatNodeId = null,
            initialType = OL_GridConnectionHeatingType.DISTRICTHEAT,
            isGhost = true,
        )
        val hybrid = activeHouse(em, "H4", heatNodeId = null, initialType = OL_GridConnectionHeatingType.HYBRID_HEATPUMP)
        val houses = listOf(gas1, gas2, ghostHt, hybrid)
        val gcs = listOf<energy.lux.engine.gridconnections.GridConnection>(gas1, gas2, ghostHt, hybrid)
        em.orderedCollections.orderedHeatingHouses = ArrayList(houses)

        val heatInputs = HeatInputsFactory().create(em)
        val defsById = heatInputs.inputObjects.associateBy { it.id() }
        val heatingSliderIds = heatInputs.inputObjects.filter { it.group() == "wm_households" }.map { it.id() }

        val expectedOrder = listOf(
            HeatSliderIds.HOUSEHOLD_GAS_BURNER_PCT,
            HeatSliderIds.HOUSEHOLD_HEAT_PUMP_PCT,
            HeatSliderIds.HOUSEHOLD_HYBRID_HEATPUMP_PCT,
            HeatSliderIds.HOUSEHOLD_HT_DISTRICT_HEATING,
            HeatSliderIds.HOUSEHOLD_LT_DISTRICT_HEATING,
        )
        val indices = expectedOrder.map { id ->
            val idx = heatingSliderIds.indexOf(id)
            assertTrue(idx >= 0, "Expected $id in wm_households")
            idx
        }
        assertEquals(indices.sorted(), indices, "Household heating sliders must follow the configured order")

        for (dhId in listOf(HeatSliderIds.HOUSEHOLD_HT_DISTRICT_HEATING, HeatSliderIds.HOUSEHOLD_LT_DISTRICT_HEATING)) {
            val def = defsById.getValue(dhId)
            assertFalse(def.infoDutch().contains("knop", ignoreCase = true))
            assertFalse(def.infoDutch().contains("alle huizen", ignoreCase = true))
            assertFalse(def.infoEnglish().contains("button", ignoreCase = true))
            assertFalse(def.infoEnglish().contains("all homes", ignoreCase = true))
        }

        val htDef = defsById.getValue(HeatSliderIds.HOUSEHOLD_HT_DISTRICT_HEATING)
        val ltDef = defsById.getValue(HeatSliderIds.HOUSEHOLD_LT_DISTRICT_HEATING)
        val gasDef = defsById.getValue(HeatSliderIds.HOUSEHOLD_GAS_BURNER_PCT)

        // With 1 ghost HT house out of 4 houses, HT DH starts at 25% and min reachable slider % is 13% (round(4 * 13%) = 1).
        assertEquals(25.0, htDef.reader().read(em, gcs), 1e-6)
        assertEquals(13.0, htDef.range().read(em, gcs)[0], 1e-6)
        assertEquals(0.0, ltDef.reader().read(em, gcs), 1e-6)

        // Increasing LT DH to 50% lowers convertible gas/hybrid houses while leaving the ghost HT house untouched.
        ltDef.effect().apply(em, 50.0, gcs)
        assertEquals(50.0, ltDef.reader().read(em, gcs), 1e-6)
        assertEquals(25.0, htDef.reader().read(em, gcs), 1e-6)
        assertEquals(0.0, gasDef.reader().read(em, gcs), 1e-6)

        // Increasing HT DH to 75% pushes LT DH down to 25%.
        htDef.effect().apply(em, 75.0, gcs)
        assertEquals(75.0, htDef.reader().read(em, gcs), 1e-6)
        assertEquals(25.0, ltDef.reader().read(em, gcs), 1e-6)

        // Attempting to lower HT DH below its 25% ghost minimum clamps at 25%.
        htDef.effect().apply(em, 0.0, gcs)
        assertEquals(25.0, htDef.reader().read(em, gcs), 1e-6)
    }

    @Test
    fun householdDistrictHeatingSlidersRunCleanlyAndDisconnectWhenReset() {
        val economicAvgc = energy.lux.engine.dataclasses.J_AVGC_Economic_data().apply {
            setVAT_energy_fr(0.21)
            setMap_avgCostOfEnergyCarrier_eurpkWh(
                mapOf(
                    OL_EnergyCarriers.ELECTRICITY to 0.12,
                    OL_EnergyCarriers.METHANE to 0.08,
                    OL_EnergyCarriers.HEAT to 0.10,
                ),
            )
            setMap_energyTaxesECImport_eurpkWh(
                mapOf(
                    OL_EnergyCarriers.ELECTRICITY to 0.05,
                    OL_EnergyCarriers.METHANE to 0.04,
                    OL_EnergyCarriers.HEAT to 0.06,
                ),
            )
            setMap_bracketDependentEnergyTaxesECImport_eurpkWh(emptyMap())
        }
        val em = newHeatModel().apply {
            avgc_data = avgc_data.toBuilder()
                .map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh(
                    mapOf(
                        OL_EnergyCarriers.ELECTRICITY to 0.30,
                        OL_EnergyCarriers.METHANE to 0.20,
                        OL_EnergyCarriers.HEAT to 0.10,
                    ),
                )
                .economicAVGC(economicAvgc)
                .build()
            pp_ambientTemperature_degC = flatProfile(this, "ambient", OL_ProfileUnits.TEMPERATURE_DEGC, 10.0)
            pp_PVProduction35DegSouth_fr = flatProfile(this, "solar south", OL_ProfileUnits.NORMALIZEDPOWER, 0.0)
            pp_PVProduction15DegEastWest_fr = flatProfile(this, "solar east west", OL_ProfileUnits.NORMALIZEDPOWER, 0.0)
            pp_windProduction_fr = flatProfile(this, "wind", OL_ProfileUnits.NORMALIZEDPOWER, 0.0)
            pp_dayAheadElectricityPricing_eurpMWh = flatProfile(this, "price", OL_ProfileUnits.PRICE_EURPMWH, 100.0)
            pp_CO2EmissionFactorElectricityImport_kgpkWh = flatProfile(this, "co2", OL_ProfileUnits.CO2EMISSION_KGPKWH, 0.3)
        }
        val heatDemandProfile = flatProfile(em, "heat_demand", OL_ProfileUnits.YEARLYTOTALFRACTION, 1.0 / 8760.0)

        // Pre-existing Excel heat network that household sliders must not join.
        val existingExcelHeat = heatNode(em, "H_EXCEL", OL_HeatNodeType.DISTRIBUTION, 52.26, 6.13)

        val houses = (1..4).map { idx ->
            em.add_Houses().apply {
                energyModel = em
                onCreate()
                p_gridConnectionID = "HOUSE_$idx"
                p_parentNodeElectricID = "E1"
                v_scenarioMetaData.initialHeatingType = OL_GridConnectionHeatingType.GAS_BURNER
                v_scenarioMetaData.heatNodeID = existingExcelHeat.p_gridNodeID
                v_isActive = true
                energy.lux.engine.energyassets.J_EAConsumption(
                    this,
                    energy.lux.engine.optionlists.OL_EnergyAssetType.HEAT_DEMAND,
                    "Space Heating",
                    10_000.0,
                    OL_EnergyCarriers.HEAT,
                    em.p_timeParameters,
                    heatDemandProfile,
                )
                energy.lux.engine.energyassets.J_EAConversionGasBurner(
                    this,
                    30.0,
                    0.9,
                    em.p_timeParameters,
                    70.0,
                )
                f_setHeatingManagement(
                    energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementSimple(
                        this,
                        em.p_timeParameters,
                        OL_GridConnectionHeatingType.GAS_BURNER,
                    ),
                )
            }
        }
        em.f_initializeEngine()
        em.orderedCollections.orderedHeatingHouses = ArrayList(houses)

        val catalog = energy.lux.uiservices.inputs.InputCatalogFactory.builder()
            .project(energy.lux.uiservices.ProjectSettings.builder().build())
            .build()
            .createInputCatalog(em)

        val sliderHeatGrid = em.pop_gridNodes.single { it.p_gridNodeID == SliderGCBuilder.SLIDER_HEAT_GRID_ID }
        assertNull(HeatGridLayer.idsOf(em, sliderHeatGrid), "Empty slider heat grid must stay hidden from HEAT_GRID overlay")

        catalog.applyValue(em, HeatSliderIds.HOUSEHOLD_HT_DISTRICT_HEATING, 25.0, null)
        catalog.applyValue(em, HeatSliderIds.HOUSEHOLD_LT_DISTRICT_HEATING, 25.0, null)

        assertEquals(OL_HeatNodeType.ROOT, sliderHeatGrid.p_heatNodeType)
        assertTrue(em.c_gridNodeExecutionList.contains(sliderHeatGrid))
        assertNull(sliderHeatGrid.acc_annualHeatBalance_kW, "Node accumulator starts null before rapid run")
        assertEquals(SliderGCBuilder.SLIDER_HEAT_GRID_ID, HeatGridLayer.idsOf(em, sliderHeatGrid)?.root)
        assertEquals(1, houses.count { it.f_getCurrentHeatingType() == OL_GridConnectionHeatingType.DISTRICTHEAT })
        assertEquals(1, houses.count { it.f_getCurrentHeatingType() == OL_GridConnectionHeatingType.LT_DISTRICTHEAT })
        assertTrue(existingExcelHeat.c_connectedGridConnections.isEmpty())
        assertEquals(
            setOf("DISTRICTHEAT", "LT_DISTRICTHEAT"),
            sliderHeatGrid.c_connectedGridConnections.map { it.f_getCurrentHeatingType().name }.toSet(),
        )

        val heatDefs = catalog.inputObjects.associateBy { it.id() }
        val allGcs = em.f_getAllGridConnections()
        assertEquals(25.0, heatDefs[HeatSliderIds.HOUSEHOLD_HT_DISTRICT_HEATING]!!.reader()!!.read(em, allGcs))
        assertEquals(25.0, heatDefs[HeatSliderIds.HOUSEHOLD_LT_DISTRICT_HEATING]!!.reader()!!.read(em, allGcs))
        assertEquals(50.0, heatDefs[HeatSliderIds.HOUSEHOLD_GAS_BURNER_PCT]!!.reader()!!.read(em, allGcs))

        em.f_runRapidSimulation()

        val imbalanceWithDh = kotlin.math.abs(
            em.v_totalEnergyImport_MWh + em.v_totalEnergyProduced_MWh -
                (em.v_totalEnergyExport_MWh + em.v_totalEnergyConsumed_MWh + em.v_totalDeltaStoredEnergy_MWh),
        )
        assertTrue(imbalanceWithDh < 1e-9, "Energy balance imbalance with HT/LT DH was $imbalanceWithDh")
        assertNotNull(sliderHeatGrid.acc_annualHeatBalance_kW)
        assertTrue(sliderHeatGrid.acc_annualHeatBalance_kW.getIntegralPos_kWh() > 0.0)
        assertTrue(em.v_rapidRunData.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.HEAT).getIntegralPos_kWh() > 0.0)

        // With both HT and LT DH active, CO2, energy costs, and profiles all include external heat without double counting.
        assertTrue(
            energy.lux.uiservices.charts.Co2Chart.of(em, em.v_rapidRunData).carriers
                .single { it.carrier == "HEAT" }.total_kg!! > 0.0,
        )
        assertTrue(
            energy.lux.uiservices.charts.EnergyCostsChart.of(em, em.v_rapidRunData, null).carriers
                .single { it.carrier == "HEAT" }.amounts.importCosts.scenario_eur!! > 0.0,
        )
        val mixedProfiles = energy.lux.uiservices.charts.ProfilesChart.of(em.v_rapidRunData, em.p_timeParameters, emptyList())
        assertTrue(mixedProfiles.carrierBalances.any { it.carrier == energy.lux.dto.EnergyCarrier.HEAT })
        val mixedAllYear = mixedProfiles.windows.first().stacks.single { it.carrier == energy.lux.dto.CarrierSelection.ALL }
        val htSeriesMWh = mixedAllYear.consumption.series.single { it.key == "districtHeatDelivery_kW" }.kW.sum() * 24.0 / 1000.0
        val ltHeatSeriesMWh = mixedAllYear.consumption.series.filterIsInstance<energy.lux.dto.ProfilesSeries.Carrier>()
            .single { it.carrier == energy.lux.dto.EnergyCarrier.HEAT }.kW.sum() * 24.0 / 1000.0
        assertTrue(htSeriesMWh > 0.0 && ltHeatSeriesMWh > 0.0)
        assertEquals(
            em.v_rapidRunData.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.HEAT).getIntegralPos_MWh(),
            htSeriesMWh + ltHeatSeriesMWh,
            1e-3,
        )

        // Setting HT DH back to 0% leaves only LT DH active, which still appears across all charts.
        catalog.applyValue(em, HeatSliderIds.HOUSEHOLD_HT_DISTRICT_HEATING, 0.0, null)
        em.f_runRapidSimulation()
        val imbalanceWithLtOnly = kotlin.math.abs(
            em.v_totalEnergyImport_MWh + em.v_totalEnergyProduced_MWh -
                (em.v_totalEnergyExport_MWh + em.v_totalEnergyConsumed_MWh + em.v_totalDeltaStoredEnergy_MWh),
        )
        assertTrue(imbalanceWithLtOnly < 1e-9, "Energy balance imbalance with LT DH only was $imbalanceWithLtOnly")
        assertTrue(
            energy.lux.uiservices.charts.Co2Chart.of(em, em.v_rapidRunData).carriers
                .single { it.carrier == "HEAT" }.total_kg!! > 0.0,
        )
        assertTrue(
            energy.lux.uiservices.charts.EnergyCostsChart.of(em, em.v_rapidRunData, null).carriers
                .single { it.carrier == "HEAT" }.amounts.importCosts.scenario_eur!! > 0.0,
        )
        val ltProfiles = energy.lux.uiservices.charts.ProfilesChart.of(em.v_rapidRunData, em.p_timeParameters, emptyList())
        assertTrue(ltProfiles.carrierBalances.any { it.carrier == energy.lux.dto.EnergyCarrier.HEAT })
        val ltAllYear = ltProfiles.windows.first().stacks.single { it.carrier == energy.lux.dto.CarrierSelection.ALL }
        val ltOnlyHtSeriesMWh = (ltAllYear.consumption.series.firstOrNull { it.key == "districtHeatDelivery_kW" }?.kW?.sum() ?: 0.0) * 24.0 / 1000.0
        val ltOnlyHeatSeriesMWh = ltAllYear.consumption.series.filterIsInstance<energy.lux.dto.ProfilesSeries.Carrier>()
            .single { it.carrier == energy.lux.dto.EnergyCarrier.HEAT }.kW.sum() * 24.0 / 1000.0
        assertEquals(0.0, ltOnlyHtSeriesMWh, 1e-9)
        assertTrue(ltOnlyHeatSeriesMWh > 0.0)
        assertEquals(
            em.v_rapidRunData.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.HEAT).getIntegralPos_MWh(),
            ltOnlyHeatSeriesMWh,
            1e-3,
        )

        // Setting LT DH back to 0% as well restores gas burners, disconnects the runtime heat grid, and drops HEAT from charts.
        catalog.applyValue(em, HeatSliderIds.HOUSEHOLD_LT_DISTRICT_HEATING, 0.0, null)

        assertTrue(houses.all { it.f_getCurrentHeatingType() == OL_GridConnectionHeatingType.GAS_BURNER })
        assertTrue(sliderHeatGrid.c_connectedGridConnections.isEmpty())
        assertTrue(existingExcelHeat.c_connectedGridConnections.isEmpty())
        assertNull(HeatGridLayer.idsOf(em, sliderHeatGrid), "Slider heat grid hides again once disconnected")

        assertEquals(0.0, heatDefs[HeatSliderIds.HOUSEHOLD_HT_DISTRICT_HEATING]!!.reader()!!.read(em, allGcs))
        assertEquals(0.0, heatDefs[HeatSliderIds.HOUSEHOLD_LT_DISTRICT_HEATING]!!.reader()!!.read(em, allGcs))
        assertEquals(100.0, heatDefs[HeatSliderIds.HOUSEHOLD_GAS_BURNER_PCT]!!.reader()!!.read(em, allGcs))

        em.f_runRapidSimulation()

        val imbalanceAfterReset = kotlin.math.abs(
            em.v_totalEnergyImport_MWh + em.v_totalEnergyProduced_MWh -
                (em.v_totalEnergyExport_MWh + em.v_totalEnergyConsumed_MWh + em.v_totalDeltaStoredEnergy_MWh),
        )
        assertTrue(imbalanceAfterReset < 1e-9, "Energy balance imbalance after reset was $imbalanceAfterReset")
        assertEquals(0.0, sliderHeatGrid.acc_annualHeatBalance_kW.getIntegralPos_kWh(), 1e-9)
        assertEquals(
            0.0,
            em.v_rapidRunData.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.HEAT).getIntegralPos_kWh(),
            1e-9,
        )
        assertTrue(energy.lux.uiservices.charts.Co2Chart.of(em, em.v_rapidRunData).carriers.none { it.carrier == "HEAT" })
        assertTrue(energy.lux.uiservices.charts.EnergyCostsChart.of(em, em.v_rapidRunData, null).carriers.none { it.carrier == "HEAT" })
        assertTrue(
            energy.lux.uiservices.charts.ProfilesChart.of(em.v_rapidRunData, em.p_timeParameters, emptyList())
                .carrierBalances.none { it.carrier == energy.lux.dto.EnergyCarrier.HEAT },
        )
    }

    private fun flatProfile(em: EnergyModel, name: String, unit: OL_ProfileUnits, value: Double) =
        J_ProfilePointer(name, DoubleArray(8760) { value }, 1.0, 0.0, unit).also { em.c_profiles.add(it) }

    private fun sliderHeatGrid(em: EnergyModel): GridNode =
        heatNode(em, SliderGCBuilder.SLIDER_HEAT_GRID_ID, OL_HeatNodeType.ROOT, 0.0, 0.0).apply {
            onCreate()
            p_capacity_kW = 1_000_000.0
            p_realCapacityAvailable = false
            p_description = "Custom toegevoegde Warmtenet"
            gisObject.p_showOnMap = false
        }

    private fun newHeatModel(withSliderHeatGrid: Boolean = true): EnergyModel {
        val em = EnergyModel()
        em.p_timeParameters = J_TimeParameters(0.25, 2023, 0.0, 24.0, 26, 2)
        em.p_timeVariables = energy.lux.engine.dataclasses.J_TimeVariables(0, em.p_timeParameters)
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
        if (withSliderHeatGrid) {
            sliderHeatGrid(em)
        }
        return em
    }

    private fun activeHouse(
        em: EnergyModel,
        id: String,
        heatNodeId: String?,
        initialType: OL_GridConnectionHeatingType,
        yearlyHeatDemand_kWh: Double = 0.0,
        isGhost: Boolean = false,
    ): GCHouse {
        val house = em.add_Houses().apply {
            energyModel = em
            onCreate()
            p_gridConnectionID = id
            p_parentNodeElectricID = "E1"
            v_scenarioMetaData.heatNodeID = heatNodeId
            v_scenarioMetaData.initialHeatingType = initialType
            if (initialType == OL_GridConnectionHeatingType.DISTRICTHEAT ||
                initialType == OL_GridConnectionHeatingType.LT_DISTRICTHEAT
            ) {
                p_parentNodeHeatID = heatNodeId
            }
            v_isActive = true
        }
        if (yearlyHeatDemand_kWh > 0.0) {
            val heatDemandProfile = J_ProfilePointer(
                "heat_$id",
                doubleArrayOf(1.0 / 35040.0),
                1.0,
                0.0,
                OL_ProfileUnits.YEARLYTOTALFRACTION,
            )
            J_EAConsumption(
                house,
                OL_EnergyAssetType.HEAT_DEMAND,
                "Heat demand",
                yearlyHeatDemand_kWh,
                OL_EnergyCarriers.HEAT,
                em.p_timeParameters,
                heatDemandProfile,
            )
        }
        when (initialType) {
            OL_GridConnectionHeatingType.GAS_BURNER -> {
                J_EAConversionGasBurner(house, 10.0, 0.9, em.p_timeParameters, 70.0)
            }
            OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP -> {
                J_EAConversionHeatPump(
                    house,
                    3.0,
                    0.5,
                    em.p_timeParameters,
                    45.0,
                    10.0,
                    0.0,
                    1.0,
                    OL_AmbientTempType.AMBIENT_AIR,
                )
            }
            OL_GridConnectionHeatingType.HYBRID_HEATPUMP -> {
                J_EAConversionHeatPump(
                    house,
                    2.0,
                    0.5,
                    em.p_timeParameters,
                    45.0,
                    10.0,
                    0.0,
                    1.0,
                    OL_AmbientTempType.AMBIENT_AIR,
                )
                J_EAConversionGasBurner(house, 10.0, 0.9, em.p_timeParameters, 70.0)
            }
            OL_GridConnectionHeatingType.DISTRICTHEAT -> {
                J_EAConversionHeatDeliverySet(house, 10.0, 0.95, em.p_timeParameters, 70.0)
                HeatingSystemsUtil.connectToSliderHeatGrid(em, house)
            }
            else -> {}
        }
        house.f_addHeatManagement(initialType, isGhost)
        house.f_initialize(em.p_timeParameters, em.p_timeVariables)
        return house
    }
}
