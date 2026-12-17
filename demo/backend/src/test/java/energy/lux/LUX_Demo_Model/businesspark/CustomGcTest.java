package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.CatalogGroup;
import energy.lux.dto.CatalogResponse;
import energy.lux.dto.CatalogSlider;
import energy.lux.dto.CatalogTab;
import energy.lux.dto.CustomGcControl;
import energy.lux.dto.CustomGcRequest;
import energy.lux.dto.CustomGcResponse;
import energy.lux.dto.CustomGcSettings;
import energy.lux.dto.GeoConnection;
import energy.lux.dto.GeoGisObject;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.energyassets.J_EAStorageElectric;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.gridconnections.GCGridBattery;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementPeakShaving;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementPrice;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.I_CurtailManagement;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.optionlists.OL_PVOrientation;
import energy.lux.engine.utils.GISUtil;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.mapper.CatalogMapper;
import energy.lux.mapper.CustomGcMapper;
import energy.lux.service.SimulationSession;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcRemoveButton;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcUtil;
import energy.lux.uiservices.engineinterfaces.electricity.collective.custombattery.CustomBatteryAddButton;
import energy.lux.uiservices.engineinterfaces.electricity.collective.custombattery.customgridbatterysettings.CustomBatteryOperationModeDropdown;
import energy.lux.uiservices.engineinterfaces.electricity.collective.custombattery.customgridbatterysettings.CustomBatteryPowerSlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.custombattery.customgridbatterysettings.CustomBatteryStorageSlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.CustomSolarfarmAddButton;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.customsolarfarmsettings.CustomSolarfarmCapacitySlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.customsolarfarmsettings.CustomSolarfarmCurtailmentCheckbox;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.customsolarfarmsettings.CustomSolarfarmFeedinCapacitySlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.customsolarfarmsettings.CustomSolarfarmOrientationDropdown;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customwindfarm.CustomWindfarmAddButton;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customwindfarm.customwindfarmsettings.CustomWindfarmCapacitySlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customwindfarm.customwindfarmsettings.CustomWindfarmCurtailmentCheckbox;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customwindfarm.customwindfarmsettings.CustomWindfarmFeedinCapacitySlider;
import energy.lux.uiservices.inputs.ElectricityInputs;
import energy.lux.uiservices.inputs.ElectricityInputsFactory;
import energy.lux.uiservices.inputs.InputCatalog;
import energy.lux.uiservices.inputs.InputCatalogFactory;
import energy.lux.uiservices.inputs.InputDef;
import energy.lux.uiservices.scenarios.ScenarioCurrent;
import energy.lux.uiservices.scenarios.SerializedScenario;
import energy.lux.uiservices.serialization.SerializerUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

public class CustomGcTest {

    private static final double ONE_HECTARE_M2 = 10_000;
    private static final double AREA_TOLERANCE = 0.01;

    private static EnergyModel energyModel;
    private static ElectricityInputs electricity;
    private static GridNode node;
    private static double[] oneHectareRing;

    @BeforeAll
    static void loadBusinesspark() {
        SurveyProvider.assertFixture();
        energyModel = Loader.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .user(User.builder().build())
                .db(new DataReaderBusinesspark())
                .zormCompanyBuilder(new ZormCompanyBuilderBusinesspark())
                .build()
                .loadAndBuild();
        energyModel.f_runRapidSimulation();
        electricity = new ElectricityInputsFactory().create(energyModel);

        node = energyModel.f_getNonRootGridNodes().stream()
                .filter(gn -> gn.p_latitude != 0 || gn.p_longitude != 0)
                .findFirst()
                .orElseThrow(() -> new AssertionError("the demo needs a placed grid node to connect to"));
        oneHectareRing = GISUtil.calculateSquareCoordinates(node.p_latitude, node.p_longitude, ONE_HECTARE_M2);
    }

    @AfterEach
    void removeWhatThisTestDrew() {
        electricity.customGcRemoveAllButton().press(energyModel, electricity.customGcRemoveButton());
    }

    @Test
    void aDrawnSolarParkBecomesALiveConnectionSizedOffItsOwnArea() {
        int productionSitesBefore = energyModel.EnergyProductionSites.size();

        GridConnection park = CustomSolarfarmAddButton.add(energyModel, oneHectareRing, node.p_gridNodeID);

        assertEquals("Custom_Solarfarm_1", park.p_gridConnectionID);
        assertEquals(productionSitesBefore + 1, energyModel.EnergyProductionSites.size());
        assertTrue(energyModel.EnergyProductionSites.contains(park), "the park joins the production population");
        assertTrue(energyModel.c_gridConnections.contains(park), "and the collection the engine walks");
        assertTrue(park.v_isActive, "a freshly drawn asset is on");
        assertEquals(OL_GISObjectType.SOLARFARM, CustomGcUtil.kindOf(park));

        J_EAProduction pv = productionAsset(park, OL_EnergyAssetType.PHOTOVOLTAIC);
        assertNotNull(pv, "a solar park has a PV asset");
        assertEquals(energyModel.avgc_data.avgSolarFieldPower_kWppha(), pv.getCapacityElectric_kW(),
                energyModel.avgc_data.avgSolarFieldPower_kWppha() * AREA_TOLERANCE);
        assertEquals(OL_PVOrientation.SOUTH, park.v_scenarioMetaData.PVOrientation);

        double expectedContracted_kW = Math.ceil(pv.getCapacityElectric_kW() / 10.0) * 10.0;
        assertEquals(expectedContracted_kW, park.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(), 1e-9);
        assertEquals(expectedContracted_kW, park.v_liveConnectionMetaData.getPhysicalCapacity_kW(), 1e-9);
        assertEquals(0.0, park.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(), 1e-9);

        assertEquals(node, park.p_parentNodeElectric, "hung off the transformer that was clicked");
    }

    @Test
    void aCustomAssetHasARealOwner() {
        GridConnection park = CustomSolarfarmAddButton.add(energyModel, oneHectareRing, node.p_gridNodeID);
        GridConnection windpark = CustomWindfarmAddButton.add(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);
        GridConnection battery = CustomBatteryAddButton.add(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);

        assertNotNull(park.p_owner, "a custom solar park must be owned");
        assertNotNull(windpark.p_owner, "a custom wind park must be owned");
        assertNotNull(battery.p_owner, "a custom battery must be owned");
    }

    @Test
    void aCustomAssetCarriesTheCoordinatesOfItsOwnShape() {
        GridConnection park = CustomSolarfarmAddButton.add(energyModel, oneHectareRing, node.p_gridNodeID);

        assertEquals(oneHectareRing[0], park.p_latitude, 1e-9);
        assertEquals(oneHectareRing[1], park.p_longitude, 1e-9);
        assertFalse(park.p_latitude == 0 && park.p_longitude == 0, "/geo drops a connection at (0, 0)");
    }

    @Test
    void theDrawnShapeSurvivesTheWktRoundTrip() {
        GridConnection park = CustomSolarfarmAddButton.add(energyModel, oneHectareRing, node.p_gridNodeID);

        assertEquals(1, park.c_connectedGISObjects.size());
        GIS_Object area = park.c_connectedGISObjects.get(0);
        assertEquals(OL_GISObjectType.SOLARFARM, area.p_GISObjectType);
        assertEquals("Zonnepark 1", area.p_annotation);
        assertTrue(area.c_containedGridConnections.contains(park), "the shape points back at its connection");

        double[] parsed = energy.lux.loader.GISBuilder.f_createGISObjectTokens(
                area.p_GISRegion_coords, area.p_GISObjectType);
        assertEquals(ONE_HECTARE_M2, GISUtil.polygonArea_m2(parsed), ONE_HECTARE_M2 * AREA_TOLERANCE);
    }

    @Test
    void aWindParkIsOneTurbineOfOneMegawattOnItsOwnFootprint() {
        GridConnection windpark = CustomWindfarmAddButton.add(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);

        assertEquals("Custom_Windfarm_1", windpark.p_gridConnectionID);
        assertEquals(OL_GISObjectType.WINDFARM, CustomGcUtil.kindOf(windpark));
        J_EAProduction turbine = productionAsset(windpark, OL_EnergyAssetType.WINDMILL);
        assertNotNull(turbine, "a wind park has a turbine");
        assertEquals(1000.0, turbine.getCapacityElectric_kW(), 1e-9);
        assertEquals(1000.0, windpark.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(), 1e-9);
        assertEquals(OL_GISObjectType.WINDFARM, windpark.c_connectedGISObjects.get(0).p_GISObjectType);
        assertEquals("Windpark 1", windpark.c_connectedGISObjects.get(0).p_annotation);
    }

    @Test
    void aBatteryIsOneMegawattAtTheProjectsOwnStorageRatio() {
        GridConnection battery = CustomBatteryAddButton.add(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);

        assertEquals("Custom_Grid_Battery_1", battery.p_gridConnectionID);
        assertEquals(OL_GISObjectType.BATTERY, CustomGcUtil.kindOf(battery));
        assertTrue(energyModel.GridBatteries.contains(battery), "the battery joins the battery population");
        J_EAStorageElectric asset = battery.p_batteryAsset;
        assertNotNull(asset, "a custom battery has a storage asset");
        assertEquals(1000.0, asset.getCapacityElectric_kW(), 1e-9);
        assertEquals(energyModel.avgc_data.avgRatioBatteryCapacity_v_Power() * 1000.0, asset.getStorageCapacity_kWh(), 1e-9);
        assertNotNull(battery.f_getBatteryManagement(), "and an operation mode");
        assertEquals(OL_GISObjectType.BATTERY, battery.c_connectedGISObjects.get(0).p_GISObjectType);
    }

    @Test
    void aParkNeedsThreeCornersAndARealTransformer() {
        assertThrows(IllegalArgumentException.class,
                () -> CustomSolarfarmAddButton.add(energyModel, new double[] {52.0, 4.0, 52.1, 4.1}, node.p_gridNodeID),
                "two corners is not a shape");
        assertThrows(IllegalArgumentException.class,
                () -> CustomWindfarmAddButton.add(energyModel, node.p_latitude, node.p_longitude, "no such transformer"));
    }

    @Test
    void theSolarSettingsPageCarriesTheSourcesOwnRanges() {
        GridConnection park = CustomSolarfarmAddButton.add(energyModel, oneHectareRing, node.p_gridNodeID);
        CustomGcSettings settings = CustomGcMapper.INSTANCE.toSettings(energyModel, park, electricity);

        assertNotNull(settings);
        assertEquals("SOLARFARM", settings.getKind());
        assertEquals("Zonnepark 1", settings.getName());
        assertEquals(1.0, readout(settings, "area_ha"), AREA_TOLERANCE);

        double avg = energyModel.avgc_data.avgSolarFieldPower_kWppha();
        CustomGcControl perHectare = control(settings, CustomSolarfarmCapacitySlider.ID);
        assertEquals((double) (int) (0.8 * avg), perHectare.getMin(), 1e-9);
        assertEquals((double) (int) (1.2 * avg), perHectare.getMax(), 1e-9);
        assertEquals(10.0, perHectare.getStep(), 1e-9);
        assertEquals(avg, perHectare.getValue(), avg * AREA_TOLERANCE);

        CustomGcControl orientation = control(settings, CustomSolarfarmOrientationDropdown.ID);
        assertEquals("ENUM", orientation.getKind());
        assertEquals(List.of("Zuid (35°)", "Oost/West (15°)"), orientation.getOptions());
        assertEquals(0.0, orientation.getValue(), 1e-9, "a new park is south-facing");

        assertEquals("CHECKBOX", control(settings, CustomSolarfarmCurtailmentCheckbox.ID).getKind());
        assertEquals(0.0, control(settings, CustomSolarfarmCurtailmentCheckbox.ID).getValue(), 1e-9);
    }

    @Test
    void theContractedCapacityIsOnlyOnThePageWhileCurtailmentIsOn() {
        GridConnection park = CustomSolarfarmAddButton.add(energyModel, oneHectareRing, node.p_gridNodeID);
        assertFalse(hasControl(CustomGcMapper.INSTANCE.toSettings(energyModel, park, electricity), CustomSolarfarmFeedinCapacitySlider.ID));

        electricity.applyCustomGcValue(energyModel, park, CustomSolarfarmCurtailmentCheckbox.ID, 1.0);

        assertTrue(hasControl(CustomGcMapper.INSTANCE.toSettings(energyModel, park, electricity), CustomSolarfarmFeedinCapacitySlider.ID));
    }

    @Test
    void aControlCarriesItsLabelInBothLanguages() {
        GridConnection battery = CustomBatteryAddButton.add(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);
        CustomGcControl storage = control(CustomGcMapper.INSTANCE.toSettings(energyModel, battery, electricity), CustomBatteryStorageSlider.ID);

        assertEquals("Opslagcapaciteit", storage.getLabelDutch());
        assertEquals("Storage capacity", storage.getLabelEnglish());
        assertEquals(new CustomBatteryStorageSlider().getDutchDescription(), storage.getInfoDutch());
        assertEquals(new CustomBatteryStorageSlider().getEnglishDescription(), storage.getInfoEnglish());
    }

    @Test
    void everySettingExplainsItselfInBothLanguages() {
        assertEquals(4, electricity.customGcInputsOf(OL_GISObjectType.SOLARFARM).size());
        assertEquals(3, electricity.customGcInputsOf(OL_GISObjectType.WINDFARM).size());
        assertEquals(3, electricity.customGcInputsOf(OL_GISObjectType.BATTERY).size());
        assertTrue(electricity.customGcInputsOf(OL_GISObjectType.REGION).isEmpty(), "a region cannot be drawn, so it has no settings");

        for (OL_GISObjectType kind : List.of(OL_GISObjectType.SOLARFARM, OL_GISObjectType.WINDFARM, OL_GISObjectType.BATTERY)) {
            for (InputDef setting : electricity.customGcInputsOf(kind)) {
                assertFalse(setting.infoDutch() == null || setting.infoDutch().isBlank(), setting.id() + " has no Dutch info text");
                assertFalse(setting.infoEnglish() == null || setting.infoEnglish().isBlank(), setting.id() + " has no English info text");
                assertEquals(kind.toString(), setting.group(), setting.id() + " belongs to the page of its own kind");
            }
        }
    }

    @Test
    void theWindSettingsPageStopsAtTheLargestTurbineThatExists() {
        GridConnection windpark = CustomWindfarmAddButton.add(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);
        CustomGcSettings settings = CustomGcMapper.INSTANCE.toSettings(energyModel, windpark, electricity);

        CustomGcControl capacity = control(settings, CustomWindfarmCapacitySlider.ID);
        assertEquals(0.1, capacity.getMin(), 1e-9);
        assertEquals(energyModel.avgc_data.largestWindTurbine_land_MW(), capacity.getMax(), 1e-9);
        assertEquals(7.5, capacity.getMax(), 1e-9, "the AVGC default the source states");
        assertEquals(1.0, capacity.getValue(), 1e-9);
    }

    @Test
    void theBatterySettingsPageCarriesTheSourcesOwnBounds() {
        GridConnection battery = CustomBatteryAddButton.add(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);
        CustomGcSettings settings = CustomGcMapper.INSTANCE.toSettings(energyModel, battery, electricity);

        CustomGcControl storage = control(settings, CustomBatteryStorageSlider.ID);
        assertEquals(0.2, storage.getMin(), 1e-9);
        assertEquals(20.0, storage.getMax(), 1e-9);
        assertEquals(energyModel.avgc_data.avgRatioBatteryCapacity_v_Power(), storage.getValue(), 1e-9);

        CustomGcControl algorithm = control(settings, CustomBatteryOperationModeDropdown.ID);
        assertEquals(List.of("Zelfverbruik", "Peak shaving", "Prijssturing"), algorithm.getOptions());
        assertEquals(0.0, algorithm.getValue(), 1e-9, "a new battery runs on self-consumption");
    }

    @Test
    void onlyACustomAssetHasASettingsPage() {
        GridConnection anyExisting = energyModel.c_gridConnections.get(0);
        assertNull(CustomGcUtil.kindOf(anyExisting));
        assertNull(CustomGcUtil.find(energyModel, anyExisting.p_gridConnectionID));
        assertThrows(IllegalArgumentException.class, () -> session().getCustomGcs(anyExisting.p_gridConnectionID));
    }

    @Test
    void solarPowerPerHectareResizesThePanelAndDragsTheContractWithIt() {
        GridConnection park = CustomSolarfarmAddButton.add(energyModel, oneHectareRing, node.p_gridNodeID);
        double area_ha = readout(CustomGcMapper.INSTANCE.toSettings(energyModel, park, electricity), "area_ha");

        assertTrue(electricity.applyCustomGcValue(energyModel, park, CustomSolarfarmCapacitySlider.ID, 1200.0));

        J_EAProduction pv = productionAsset(park, OL_EnergyAssetType.PHOTOVOLTAIC);
        double expected_kW = 1200.0 * area_ha;
        assertEquals(expected_kW, pv.getCapacityElectric_kW(), 1e-6);
        assertEquals(Math.ceil(expected_kW / 10.0) * 10.0,
                park.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(), 1e-6,
                "the contract follows the panel to the next whole 10 kW");
    }

    @Test
    void aContractedCapacityMovesWithoutTouchingThePhysicalOne() {
        GridConnection park = CustomSolarfarmAddButton.add(energyModel, oneHectareRing, node.p_gridNodeID);
        double physical_kW = park.v_liveConnectionMetaData.getPhysicalCapacity_kW();

        electricity.applyCustomGcValue(energyModel, park, CustomSolarfarmFeedinCapacitySlider.ID, 250.0);

        assertEquals(250.0, park.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(), 1e-9);
        assertEquals(physical_kW, park.v_liveConnectionMetaData.getPhysicalCapacity_kW(), 1e-9);

        electricity.applyCustomGcValue(energyModel, park, CustomSolarfarmCurtailmentCheckbox.ID, 1.0);
        CustomGcControl contracted = control(CustomGcMapper.INSTANCE.toSettings(energyModel, park, electricity), CustomSolarfarmFeedinCapacitySlider.ID);
        assertEquals(250.0, contracted.getValue(), 1e-9, "the page shows what was set");
        assertEquals(0.0, contracted.getMin(), 1e-9);
        assertEquals(physical_kW, contracted.getMax(), 1e-9, "up to what the connection can carry");
    }

    @Test
    void aWindParksContractedCapacityIsSetInMegawatt() {
        GridConnection windpark = CustomWindfarmAddButton.add(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);
        electricity.applyCustomGcValue(energyModel, windpark, CustomWindfarmCurtailmentCheckbox.ID, 1.0);

        electricity.applyCustomGcValue(energyModel, windpark, CustomWindfarmFeedinCapacitySlider.ID, 0.4);

        assertEquals(400.0, windpark.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(), 1e-9);
        assertEquals(1000.0, windpark.v_liveConnectionMetaData.getPhysicalCapacity_kW(), 1e-9, "the turbine itself is untouched");
        CustomGcControl contracted = control(CustomGcMapper.INSTANCE.toSettings(energyModel, windpark, electricity), CustomWindfarmFeedinCapacitySlider.ID);
        assertEquals(0.4, contracted.getValue(), 1e-9);
        assertEquals(1.0, contracted.getMax(), 1e-6, "up to the installed capacity of the park");
    }

    @Test
    void curtailmentGoesOnAndOffAgain() {
        GridConnection park = CustomSolarfarmAddButton.add(energyModel, oneHectareRing, node.p_gridNodeID);
        assertFalse(park.f_isAssetManagementActive(I_CurtailManagement.class));

        electricity.applyCustomGcValue(energyModel, park, CustomSolarfarmCurtailmentCheckbox.ID, 1.0);
        assertTrue(park.f_isAssetManagementActive(I_CurtailManagement.class));
        assertEquals(1.0, control(CustomGcMapper.INSTANCE.toSettings(energyModel, park, electricity),
                CustomSolarfarmCurtailmentCheckbox.ID).getValue(), 1e-9);

        electricity.applyCustomGcValue(energyModel, park, CustomSolarfarmCurtailmentCheckbox.ID, 0.0);
        assertFalse(park.f_isAssetManagementActive(I_CurtailManagement.class));
    }

    @Test
    void turningAParkEastWestKeepsItsPowerAndSwapsItsProfile() {
        GridConnection park = CustomSolarfarmAddButton.add(energyModel, oneHectareRing, node.p_gridNodeID);
        double capacity_kW = productionAsset(park, OL_EnergyAssetType.PHOTOVOLTAIC).getCapacityElectric_kW();

        electricity.applyCustomGcValue(energyModel, park, CustomSolarfarmOrientationDropdown.ID, 1.0);

        J_EAProduction pv = productionAsset(park, OL_EnergyAssetType.PHOTOVOLTAIC);
        assertNotNull(pv, "the park still has exactly one live panel");
        assertEquals(1, livePvAssets(park), "the old panel is gone, not left alongside the new one");
        assertEquals(capacity_kW, pv.getCapacityElectric_kW(), 1e-9);
        assertEquals(energyModel.pp_PVProduction15DegEastWest_fr, pv.getProfilePointer());
        assertEquals(OL_PVOrientation.EASTWEST, park.v_scenarioMetaData.PVOrientation);
        assertEquals(1.0, control(CustomGcMapper.INSTANCE.toSettings(energyModel, park, electricity),
                CustomSolarfarmOrientationDropdown.ID).getValue(), 1e-9);
    }

    @Test
    void aBatterysStorageDragsItsChargePowerAlongButNotTheOtherWayRound() {
        GridConnection battery = CustomBatteryAddButton.add(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);
        double ratio = energyModel.avgc_data.avgRatioBatteryCapacity_v_Power();

        electricity.applyCustomGcValue(energyModel, battery, CustomBatteryStorageSlider.ID, 10.0);
        J_EAStorageElectric asset = battery.p_batteryAsset;
        assertEquals(10_000.0, asset.getStorageCapacity_kWh(), 1e-6);
        assertEquals(10_000.0 / ratio, asset.getCapacityElectric_kW(), 1e-6);

        electricity.applyCustomGcValue(energyModel, battery, CustomBatteryPowerSlider.ID, 1.5);
        assertEquals(1500.0, asset.getCapacityElectric_kW(), 1e-6);
        assertEquals(10_000.0, asset.getStorageCapacity_kWh(), 1e-6, "storage stays where it was put");
        assertEquals(1500.0, battery.v_liveConnectionMetaData.getPhysicalCapacity_kW(), 1e-6);
    }

    @Test
    void theBatteryOperationModeIsSwappable() {
        GridConnection battery = CustomBatteryAddButton.add(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);

        electricity.applyCustomGcValue(energyModel, battery, CustomBatteryOperationModeDropdown.ID, 1.0);
        assertTrue(battery.f_getBatteryManagement() instanceof J_BatteryManagementPeakShaving);
        assertEquals(1.0, control(CustomGcMapper.INSTANCE.toSettings(energyModel, battery, electricity),
                CustomBatteryOperationModeDropdown.ID).getValue(), 1e-9);

        electricity.applyCustomGcValue(energyModel, battery, CustomBatteryOperationModeDropdown.ID, 2.0);
        assertTrue(battery.f_getBatteryManagement() instanceof J_BatteryManagementPrice);
    }

    @Test
    void aControlFromAnotherKindsPageDoesNotApply() {
        GridConnection park = CustomSolarfarmAddButton.add(energyModel, oneHectareRing, node.p_gridNodeID);

        assertFalse(electricity.applyCustomGcValue(energyModel, park, CustomBatteryStorageSlider.ID, 5.0),
                "a battery slider is not on a solar park's page");
    }

    @Test
    void aCustomSolarParkRaisesTheCollectiveSlidersFloorAndItsReading() {
        InputCatalog catalog = InputCatalogFactory.builder().project(ProjectSettingsBuilder.getProjectSettings()).build().createInputCatalog(energyModel);
        double minBefore = collectiveSlider(catalog, "large_scale_pv_ha").getMin();
        double valueBefore = collectiveSlider(catalog, "large_scale_pv_ha").getValue();

        GridConnection park = CustomSolarfarmAddButton.add(energyModel, oneHectareRing, node.p_gridNodeID);
        double added_ha = productionAsset(park, OL_EnergyAssetType.PHOTOVOLTAIC).getCapacityElectric_kW()
                / energyModel.avgc_data.avgSolarFieldPower_kWppha();

        CatalogSlider after = collectiveSlider(catalog, "large_scale_pv_ha");
        assertEquals(minBefore + added_ha, after.getMin(), 1e-6);
        assertEquals(valueBefore + added_ha, after.getValue(), 1e-6);
        assertEquals(after.getMin() + 50, after.getMax(), 1e-6, "the 50 ha of play above the floor");
    }

    @Test
    void aCustomBatteryRaisesTheCollectiveBatterySlidersFloor() {
        InputCatalog catalog = InputCatalogFactory.builder().project(ProjectSettingsBuilder.getProjectSettings()).build().createInputCatalog(energyModel);
        double minBefore = collectiveSlider(catalog, "grid_batteries_mwh").getMin();

        CustomBatteryAddButton.add(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);
        double added_MWh = energyModel.avgc_data.avgRatioBatteryCapacity_v_Power() * 1000.0 / 1000.0;

        assertEquals(minBefore + added_MWh, collectiveSlider(catalog, "grid_batteries_mwh").getMin(), 1e-6);
    }

    @Test
    void removingLeavesNothingBehindInAnyCollectionTheEngineWalks() {
        int productionSitesBefore = energyModel.EnergyProductionSites.size();
        int connectionsBefore = energyModel.c_gridConnections.size();
        int gisObjectsBefore = energyModel.pop_GIS_Objects.size();
        int pausedBefore = energyModel.c_pausedGridConnections.size();

        GridConnection park = CustomSolarfarmAddButton.add(energyModel, oneHectareRing, node.p_gridNodeID);
        assertTrue(CustomGcRemoveButton.remove(energyModel, park.p_gridConnectionID));

        assertEquals(productionSitesBefore, energyModel.EnergyProductionSites.size());
        assertEquals(connectionsBefore, energyModel.c_gridConnections.size());
        assertEquals(gisObjectsBefore, energyModel.pop_GIS_Objects.size());
        assertEquals(pausedBefore, energyModel.c_pausedGridConnections.size(), "not left in the paused pool either");
        assertNull(CustomGcUtil.find(energyModel, park.p_gridConnectionID));
        assertTrue(CustomGcUtil.list(energyModel).isEmpty());
        assertFalse(CustomGcRemoveButton.remove(energyModel, park.p_gridConnectionID), "and it cannot be removed twice");
    }

    @Test
    void aLoadedConnectionCannotBeRemoved() {
        GridConnection anyExisting = energyModel.c_gridConnections.get(0);
        assertFalse(CustomGcRemoveButton.remove(energyModel, anyExisting.p_gridConnectionID));
        assertTrue(energyModel.c_gridConnections.contains(anyExisting));
    }

    @Test
    void removeAllClearsEveryKindAndPutsTheModelBack() {
        int productionSitesBefore = energyModel.EnergyProductionSites.size();
        int batteriesBefore = energyModel.GridBatteries.size();
        int gisObjectsBefore = energyModel.pop_GIS_Objects.size();

        CustomSolarfarmAddButton.add(energyModel, oneHectareRing, node.p_gridNodeID);
        CustomWindfarmAddButton.add(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);
        CustomBatteryAddButton.add(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);
        assertEquals(3, CustomGcUtil.list(energyModel).size());

        electricity.customGcRemoveAllButton().press(energyModel, electricity.customGcRemoveButton());

        assertTrue(CustomGcUtil.list(energyModel).isEmpty());
        assertEquals(productionSitesBefore, energyModel.EnergyProductionSites.size());
        assertEquals(batteriesBefore, energyModel.GridBatteries.size());
        assertEquals(gisObjectsBefore, energyModel.pop_GIS_Objects.size());
    }

    @Test
    void aNewAssetGetsTheNumberAfterTheHighestOnTheModel() {
        GridConnection first = CustomSolarfarmAddButton.add(energyModel, oneHectareRing, node.p_gridNodeID);
        GridConnection second = CustomSolarfarmAddButton.add(energyModel, oneHectareRing, node.p_gridNodeID);
        CustomGcRemoveButton.remove(energyModel, first.p_gridConnectionID);
        GridConnection third = CustomSolarfarmAddButton.add(energyModel, oneHectareRing, node.p_gridNodeID);
        assertEquals("Custom_Solarfarm_3", third.p_gridConnectionID, "an older removed number is not used again");

        CustomGcRemoveButton.remove(energyModel, third.p_gridConnectionID);
        GridConnection fourth = CustomSolarfarmAddButton.add(energyModel, oneHectareRing, node.p_gridNodeID);
        assertEquals("Custom_Solarfarm_3", fourth.p_gridConnectionID, "the number of the newest one is free again once it is removed");
        assertEquals("Custom_Solarfarm_2", second.p_gridConnectionID);
    }

    @Test
    void aDrawnAssetIsStillADrawnAssetAfterItsScenarioIsSavedAndLoaded() {
        GridConnection park = CustomSolarfarmAddButton.add(energyModel, oneHectareRing, node.p_gridNodeID);
        electricity.applyCustomGcValue(energyModel, park, CustomSolarfarmOrientationDropdown.ID, 1.0);

        EnergyModel loaded = new SerializedScenario("t", "t", "t", "t", SerializerUtil.serialize(energyModel)).applyScenario(energyModel);

        GridConnection loadedPark = CustomGcUtil.find(loaded, park.p_gridConnectionID);
        assertNotNull(loadedPark, "the loaded model still knows the park as one the user drew");
        assertEquals(OL_GISObjectType.SOLARFARM, CustomGcUtil.kindOf(loadedPark));
        CustomGcSettings settings = CustomGcMapper.INSTANCE.toSettings(loaded, loadedPark, electricity);
        assertEquals("Zonnepark 1", settings.getName());
        assertEquals(1.0, readout(settings, "area_ha"), AREA_TOLERANCE);
        assertEquals(1.0, control(settings, CustomSolarfarmOrientationDropdown.ID).getValue(), 1e-9, "its settings came along");

        GridConnection next = CustomSolarfarmAddButton.add(loaded, oneHectareRing, node.p_gridNodeID);
        assertEquals("Custom_Solarfarm_2", next.p_gridConnectionID, "numbering goes on from what the loaded model holds");
    }

    @Test
    void theShapeCheckNamesWhatIsWrongWithoutTouchingTheModel() {
        SimulationSession session = session();
        int connectionsBefore = energyModel.c_gridConnections.size();

        CustomGcResponse fine = session.mutateCustomGcs(check(ringAsPairs(oneHectareRing)));
        CustomGcResponse twoCorners = session.mutateCustomGcs(check(List.of(List.of(52.0, 4.0), List.of(52.1, 4.1))));
        CustomGcResponse bowTie = session.mutateCustomGcs(check(List.of(
                List.of(52.0, 4.0), List.of(52.1, 4.1), List.of(52.1, 4.0), List.of(52.0, 4.1))));

        assertNull(fine.getShapeProblem());
        assertEquals(3, fine.getMinCorners());
        assertEquals(CustomSolarfarmAddButton.TOO_FEW_CORNERS, twoCorners.getShapeProblem());
        assertEquals(CustomSolarfarmAddButton.LINES_CROSS, bowTie.getShapeProblem());
        assertEquals(connectionsBefore, energyModel.c_gridConnections.size());
        assertEquals(ScenarioCurrent.SCENARIO_CURRENT_UUID.toString(), session.scenarioUUID, "a check is not a change");
    }

    @Test
    void aDrawnParkReachesTheMapThroughSlashGeo() {
        SimulationSession session = session();
        session.mutateCustomGcs(new CustomGcRequest("add", "SOLARFARM", node.p_gridNodeID,
                ringAsPairs(oneHectareRing), null, null, null, Map.of()));

        GeoConnection served = null;
        for (GeoConnection connection : session.getGeo().getConnections()) {
            if ("Custom_Solarfarm_1".equals(connection.getId())) served = connection;
        }
        assertNotNull(served, "/geo has to carry the asset the user just drew");
        assertEquals("SOLARFARM", served.getGisType());
        assertTrue(served.getCustom(), "marked as drawn by the user");
        for (GeoConnection connection : session.getGeo().getConnections()) {
            if (!"Custom_Solarfarm_1".equals(connection.getId())) assertFalse(connection.getCustom(), connection.getId() + " came with the project");
        }
        assertEquals(Boolean.TRUE, served.getActive());
        List<GeoGisObject> shapes = new ArrayList<>();
        for (GeoGisObject gisObject : session.getGeo().getGisObjects()) {
            if (gisObject.getGridConnectionIds().contains("Custom_Solarfarm_1")) {
                shapes.add(gisObject);
            }
        }
        assertEquals(1, shapes.size(), "one ring, the one that was drawn");
        assertEquals("SOLARFARM", shapes.get(0).getType());
        assertNotNull(shapes.get(0).getPolygon());
        assertEquals(4, shapes.get(0).getPolygon().size(), "a square has four corners");
    }

    @Test
    void placingAnAssetPutsTheSessionOnTheCustomScenario() {
        SimulationSession session = session();
        assertEquals(ScenarioCurrent.SCENARIO_CURRENT_UUID.toString(), session.scenarioUUID);

        CustomGcResponse response = session.mutateCustomGcs(new CustomGcRequest("add", "BATTERY",
                node.p_gridNodeID, List.of(), node.p_latitude, node.p_longitude, null, Map.of()));

        assertNull(session.scenarioUUID, "Custom is the absence of a scenario");
        assertNull(response.getScenarioUUID());
        assertNotNull(response.getSettings(), "an add answers with the new asset's settings page");
        assertEquals("BATTERY", response.getSettings().getKind());
        assertEquals("Custom_Grid_Battery_1", response.getSettings().getId());
    }

    @Test
    void anApplyAnswersWithWhatTheModelNowHolds() {
        SimulationSession session = session();
        session.mutateCustomGcs(new CustomGcRequest("add", "SOLARFARM", node.p_gridNodeID,
                ringAsPairs(oneHectareRing), null, null, null, Map.of()));

        CustomGcResponse response = session.mutateCustomGcs(new CustomGcRequest("apply", null, null,
                List.of(), null, null, "Custom_Solarfarm_1",
                Map.of(CustomSolarfarmCapacitySlider.ID, 1200.0)));

        assertEquals(List.of(CustomSolarfarmCapacitySlider.ID), response.getApplied());
        CustomGcControl perHectare = null;
        for (CustomGcControl control : response.getSettings().getControls()) {
            if (CustomSolarfarmCapacitySlider.ID.equals(control.getId())) perHectare = control;
        }
        assertNotNull(perHectare);
        assertEquals(1200.0, perHectare.getValue(), 1.0, "the page comes back showing the model");
    }

    @Test
    void theApiRefusesAnIdThatIsNotACustomAsset() {
        SimulationSession session = session();
        String loadedId = energyModel.c_gridConnections.get(0).p_gridConnectionID;

        assertThrows(IllegalArgumentException.class, () -> session.getCustomGcs(loadedId));
        assertThrows(IllegalArgumentException.class, () -> session.mutateCustomGcs(
                new CustomGcRequest("remove", null, null, List.of(), null, null, loadedId, Map.of())));
        assertThrows(IllegalArgumentException.class, () -> session.mutateCustomGcs(
                new CustomGcRequest("nonsense", null, null, List.of(), null, null, null, Map.of())));
    }

    private static SimulationSession session() {
        return new SimulationSession(energyModel, InputCatalogFactory.builder().project(ProjectSettingsBuilder.getProjectSettings()).build().createInputCatalog(energyModel),
                "businesspark", "Bedrijventerrein");
    }

    private static CustomGcRequest check(List<List<Double>> polygon) {
        return new CustomGcRequest("check", null, null, polygon, null, null, null, Map.of());
    }

    private static List<List<Double>> ringAsPairs(double[] ring) {
        List<List<Double>> pairs = new ArrayList<>();
        for (int i = 0; i < ring.length; i += 2) {
            pairs.add(List.of(ring[i], ring[i + 1]));
        }
        return pairs;
    }

    private static J_EAProduction productionAsset(GridConnection gc, OL_EnergyAssetType type) {
        for (J_EAProduction ea : gc.c_productionAssets) {
            if (ea.getEAType() == type) return ea;
        }
        return null;
    }

    private static int livePvAssets(GridConnection gc) {
        int n = 0;
        for (J_EAProduction ea : gc.c_productionAssets) {
            if (ea.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC) n++;
        }
        return n;
    }

    private static CustomGcControl control(CustomGcSettings settings, String id) {
        for (CustomGcControl control : settings.getControls()) {
            if (id.equals(control.getId())) return control;
        }
        throw new AssertionError("no control " + id + " on this settings page");
    }

    private static boolean hasControl(CustomGcSettings settings, String id) {
        for (CustomGcControl control : settings.getControls()) {
            if (id.equals(control.getId())) return true;
        }
        return false;
    }

    private static double readout(CustomGcSettings settings, String key) {
        Double value = settings.getReadouts().get(key);
        if (value == null) throw new AssertionError("no readout " + key + " on this settings page");
        return value;
    }

    private static CatalogSlider collectiveSlider(InputCatalog catalog, String sliderId) {
        CatalogResponse document = CatalogMapper.INSTANCE.toResponse(
                catalog, energyModel, null, null, false);
        for (CatalogTab tab : document.getTabs()) {
            for (CatalogGroup group : tab.getGroups()) {
                for (CatalogSlider slider : group.getSliders()) {
                    if (sliderId.equals(slider.getId())) return slider;
                }
            }
        }
        throw new AssertionError("the catalog does not serve " + sliderId);
    }
}
