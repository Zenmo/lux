package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.CustomGcControl;
import energy.lux.dto.CustomGcRequest;
import energy.lux.dto.CustomGcResponse;
import energy.lux.dto.GeoConnection;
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
import energy.lux.service.SimulationSession;
import energy.lux.uiservices.catalog.SliderCatalog;
import energy.lux.uiservices.customgc.CustomGcKind;
import energy.lux.uiservices.customgc.CustomGcService;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

public class CustomGcTest {

    private static final double ONE_HECTARE_M2 = 10_000;
    private static final double AREA_TOLERANCE = 0.01;

    private static EnergyModel energyModel;
    private static GridNode node;
    private static double[] oneHectareRing;

    private CustomGcService service;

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

        node = energyModel.f_getNonRootGridNodes().stream()
                .filter(gn -> gn.p_latitude != 0 || gn.p_longitude != 0)
                .findFirst()
                .orElseThrow(() -> new AssertionError("the demo needs a placed grid node to connect to"));
        oneHectareRing = GISUtil.calculateSquareCoordinates(node.p_latitude, node.p_longitude, ONE_HECTARE_M2);
    }

    @org.junit.jupiter.api.BeforeEach
    void freshRegistry() {
        service = new CustomGcService();
    }

    @AfterEach
    void removeWhatThisTestDrew() {
        service.removeAll(energyModel);
    }

    @Test
    void aDrawnSolarParkBecomesALiveConnectionSizedOffItsOwnArea() {
        int productionSitesBefore = energyModel.EnergyProductionSites.size();

        GridConnection park = service.addSolarfarm(energyModel, oneHectareRing, node.p_gridNodeID);

        assertEquals("Custom_Solarfarm_1", park.p_gridConnectionID);
        assertEquals(productionSitesBefore + 1, energyModel.EnergyProductionSites.size());
        assertTrue(energyModel.EnergyProductionSites.contains(park), "the park joins the production population");
        assertTrue(energyModel.c_gridConnections.contains(park), "and the collection the engine walks");
        assertTrue(park.v_isActive, "a freshly drawn asset is on");
        assertEquals(CustomGcKind.SOLARFARM, service.kindOf(park.p_gridConnectionID));

        J_EAProduction pv = productionAsset(park, OL_EnergyAssetType.PHOTOVOLTAIC);
        assertNotNull(pv, "a solar park has a PV asset");
        assertEquals(energyModel.avgc_data.avgSolarFieldPower_kWppha(), pv.getCapacityElectric_kW(),
                energyModel.avgc_data.avgSolarFieldPower_kWppha() * AREA_TOLERANCE);
        assertEquals(OL_PVOrientation.SOUTH, park.v_liveAssetsMetaData.PVOrientation);

        double expectedContracted_kW = Math.ceil(pv.getCapacityElectric_kW() / 10.0) * 10.0;
        assertEquals(expectedContracted_kW, park.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(), 1e-9);
        assertEquals(expectedContracted_kW, park.v_liveConnectionMetaData.getPhysicalCapacity_kW(), 1e-9);
        assertEquals(0.0, park.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(), 1e-9);

        assertEquals(node, park.p_parentNodeElectric, "hung off the transformer that was clicked");
    }

    @Test
    void aCustomAssetHasARealOwner() {
        GridConnection park = service.addSolarfarm(energyModel, oneHectareRing, node.p_gridNodeID);
        GridConnection windpark = service.addWindfarm(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);
        GridConnection battery = service.addBattery(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);

        assertNotNull(park.p_owner, "a custom solar park must be owned");
        assertNotNull(windpark.p_owner, "a custom wind park must be owned");
        assertNotNull(battery.p_owner, "a custom battery must be owned");
    }

    @Test
    void aCustomAssetCarriesTheCoordinatesOfItsOwnShape() {
        GridConnection park = service.addSolarfarm(energyModel, oneHectareRing, node.p_gridNodeID);

        assertEquals(oneHectareRing[0], park.p_latitude, 1e-9);
        assertEquals(oneHectareRing[1], park.p_longitude, 1e-9);
        assertFalse(park.p_latitude == 0 && park.p_longitude == 0, "/geo drops a connection at (0, 0)");
    }

    @Test
    void theDrawnShapeSurvivesTheWktRoundTrip() {
        GridConnection park = service.addSolarfarm(energyModel, oneHectareRing, node.p_gridNodeID);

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
        GridConnection windpark = service.addWindfarm(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);

        assertEquals("Custom_Windfarm_1", windpark.p_gridConnectionID);
        assertEquals(CustomGcKind.WINDFARM, service.kindOf(windpark.p_gridConnectionID));
        J_EAProduction turbine = productionAsset(windpark, OL_EnergyAssetType.WINDMILL);
        assertNotNull(turbine, "a wind park has a turbine");
        assertEquals(1000.0, turbine.getCapacityElectric_kW(), 1e-9);
        assertEquals(1000.0, windpark.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(), 1e-9);
        assertEquals(OL_GISObjectType.WINDFARM, windpark.c_connectedGISObjects.get(0).p_GISObjectType);
        assertEquals("Windpark 1", windpark.c_connectedGISObjects.get(0).p_annotation);
    }

    @Test
    void aBatteryIsOneMegawattAtTheProjectsOwnStorageRatio() {
        GridConnection battery = service.addBattery(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);

        assertEquals("Custom_Grid_Battery_1", battery.p_gridConnectionID);
        assertEquals(CustomGcKind.BATTERY, service.kindOf(battery.p_gridConnectionID));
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
                () -> service.addSolarfarm(energyModel, new double[] {52.0, 4.0, 52.1, 4.1}, node.p_gridNodeID),
                "two corners is not a shape");
        assertThrows(IllegalArgumentException.class,
                () -> service.addWindfarm(energyModel, node.p_latitude, node.p_longitude, "no such transformer"));
    }

    @Test
    void theSolarSettingsPageCarriesTheSourcesOwnRanges() {
        GridConnection park = service.addSolarfarm(energyModel, oneHectareRing, node.p_gridNodeID);
        Map<String, Object> settings = service.settings(energyModel, park.p_gridConnectionID);

        assertNotNull(settings);
        assertEquals("SOLARFARM", settings.get("kind"));
        assertEquals("Zonnepark 1", settings.get("name"));
        assertEquals(1.0, readout(settings, "area_ha"), AREA_TOLERANCE);

        double avg = energyModel.avgc_data.avgSolarFieldPower_kWppha();
        Map<String, Object> perHectare = control(settings, CustomGcService.SOLAR_CAPACITY_KWPHA);
        assertEquals((double) (int) (0.8 * avg), num(perHectare, "min"), 1e-9);
        assertEquals((double) (int) (1.2 * avg), num(perHectare, "max"), 1e-9);
        assertEquals(10.0, num(perHectare, "step"), 1e-9);
        assertEquals(avg, num(perHectare, "value"), avg * AREA_TOLERANCE);

        Map<String, Object> orientation = control(settings, CustomGcService.SOLAR_ORIENTATION);
        assertEquals("ENUM", orientation.get("kind"));
        assertEquals(List.of("Zuid (15°)", "Oost/West (35°)"), orientation.get("options"));
        assertEquals(0.0, num(orientation, "value"), 1e-9, "a new park is south-facing");

        assertEquals("CHECKBOX", control(settings, CustomGcService.SOLAR_CURTAILMENT).get("kind"));
        assertEquals(0.0, num(control(settings, CustomGcService.SOLAR_CURTAILMENT), "value"), 1e-9);
    }

    @Test
    void theWindSettingsPageStopsAtTheLargestTurbineThatExists() {
        GridConnection windpark = service.addWindfarm(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);
        Map<String, Object> settings = service.settings(energyModel, windpark.p_gridConnectionID);

        Map<String, Object> capacity = control(settings, CustomGcService.WIND_CAPACITY_MW);
        assertEquals(0.1, num(capacity, "min"), 1e-9);
        assertEquals(energyModel.avgc_data.largestWindTurbine_land_MW(), num(capacity, "max"), 1e-9);
        assertEquals(7.5, num(capacity, "max"), 1e-9, "the AVGC default the source states");
        assertEquals(1.0, num(capacity, "value"), 1e-9);
    }

    @Test
    void theBatterySettingsPageCarriesTheSourcesOwnBounds() {
        GridConnection battery = service.addBattery(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);
        Map<String, Object> settings = service.settings(energyModel, battery.p_gridConnectionID);

        Map<String, Object> storage = control(settings, CustomGcService.BATTERY_STORAGE_MWH);
        assertEquals(0.2, num(storage, "min"), 1e-9);
        assertEquals(20.0, num(storage, "max"), 1e-9);
        assertEquals(energyModel.avgc_data.avgRatioBatteryCapacity_v_Power(), num(storage, "value"), 1e-9);

        Map<String, Object> algorithm = control(settings, CustomGcService.BATTERY_ALGORITHM);
        assertEquals(List.of("Zelfverbruik", "Peak shaving", "Prijssturing"), algorithm.get("options"));
        assertEquals(0.0, num(algorithm, "value"), 1e-9, "a new battery runs on self-consumption");
    }

    @Test
    void onlyACustomAssetHasASettingsPage() {
        GridConnection anyExisting = energyModel.c_gridConnections.get(0);
        assertNull(service.settings(energyModel, anyExisting.p_gridConnectionID));
        assertNull(service.kindOf(anyExisting.p_gridConnectionID));
        assertTrue(service.apply(energyModel, anyExisting.p_gridConnectionID,
                Map.of(CustomGcService.SOLAR_CONTRACTED_KW, 10.0)).isEmpty());
    }

    @Test
    void solarPowerPerHectareResizesThePanelAndDragsTheContractWithIt() {
        GridConnection park = service.addSolarfarm(energyModel, oneHectareRing, node.p_gridNodeID);
        double area_ha = readout(service.settings(energyModel, park.p_gridConnectionID), "area_ha");

        List<String> applied = service.apply(energyModel, park.p_gridConnectionID,
                Map.of(CustomGcService.SOLAR_CAPACITY_KWPHA, 1200.0));

        assertEquals(List.of(CustomGcService.SOLAR_CAPACITY_KWPHA), applied);
        J_EAProduction pv = productionAsset(park, OL_EnergyAssetType.PHOTOVOLTAIC);
        double expected_kW = 1200.0 * area_ha;
        assertEquals(expected_kW, pv.getCapacityElectric_kW(), 1e-6);
        assertEquals(Math.ceil(expected_kW / 10.0) * 10.0,
                park.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(), 1e-6,
                "the contract follows the panel to the next whole 10 kW");
    }

    @Test
    void aContractedCapacityMovesWithoutTouchingThePhysicalOne() {
        GridConnection park = service.addSolarfarm(energyModel, oneHectareRing, node.p_gridNodeID);
        double physical_kW = park.v_liveConnectionMetaData.getPhysicalCapacity_kW();

        service.apply(energyModel, park.p_gridConnectionID, Map.of(CustomGcService.SOLAR_CONTRACTED_KW, 250.0));

        assertEquals(250.0, park.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(), 1e-9);
        assertEquals(physical_kW, park.v_liveConnectionMetaData.getPhysicalCapacity_kW(), 1e-9);
    }

    @Test
    void curtailmentGoesOnAndOffAgain() {
        GridConnection park = service.addSolarfarm(energyModel, oneHectareRing, node.p_gridNodeID);
        assertFalse(park.f_isAssetManagementActive(I_CurtailManagement.class));

        service.apply(energyModel, park.p_gridConnectionID, Map.of(CustomGcService.SOLAR_CURTAILMENT, 1.0));
        assertTrue(park.f_isAssetManagementActive(I_CurtailManagement.class));
        assertEquals(1.0, num(control(service.settings(energyModel, park.p_gridConnectionID),
                CustomGcService.SOLAR_CURTAILMENT), "value"), 1e-9);

        service.apply(energyModel, park.p_gridConnectionID, Map.of(CustomGcService.SOLAR_CURTAILMENT, 0.0));
        assertFalse(park.f_isAssetManagementActive(I_CurtailManagement.class));
    }

    @Test
    void turningAParkEastWestKeepsItsPowerAndSwapsItsProfile() {
        GridConnection park = service.addSolarfarm(energyModel, oneHectareRing, node.p_gridNodeID);
        double capacity_kW = productionAsset(park, OL_EnergyAssetType.PHOTOVOLTAIC).getCapacityElectric_kW();

        service.apply(energyModel, park.p_gridConnectionID, Map.of(CustomGcService.SOLAR_ORIENTATION, 1.0));

        J_EAProduction pv = productionAsset(park, OL_EnergyAssetType.PHOTOVOLTAIC);
        assertNotNull(pv, "the park still has exactly one live panel");
        assertEquals(1, livePvAssets(park), "the old panel is gone, not left alongside the new one");
        assertEquals(capacity_kW, pv.getCapacityElectric_kW(), 1e-9);
        assertEquals(energyModel.pp_PVProduction15DegEastWest_fr, pv.getProfilePointer());
        assertEquals(OL_PVOrientation.EASTWEST, park.v_liveAssetsMetaData.PVOrientation);
        assertEquals(1.0, num(control(service.settings(energyModel, park.p_gridConnectionID),
                CustomGcService.SOLAR_ORIENTATION), "value"), 1e-9);
    }

    @Test
    void aBatterysStorageDragsItsChargePowerAlongButNotTheOtherWayRound() {
        GridConnection battery = service.addBattery(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);
        double ratio = energyModel.avgc_data.avgRatioBatteryCapacity_v_Power();

        service.apply(energyModel, battery.p_gridConnectionID, Map.of(CustomGcService.BATTERY_STORAGE_MWH, 10.0));
        J_EAStorageElectric asset = battery.p_batteryAsset;
        assertEquals(10_000.0, asset.getStorageCapacity_kWh(), 1e-6);
        assertEquals(10_000.0 / ratio, asset.getCapacityElectric_kW(), 1e-6);

        service.apply(energyModel, battery.p_gridConnectionID, Map.of(CustomGcService.BATTERY_POWER_MW, 1.5));
        assertEquals(1500.0, asset.getCapacityElectric_kW(), 1e-6);
        assertEquals(10_000.0, asset.getStorageCapacity_kWh(), 1e-6, "storage stays where it was put");
        assertEquals(1500.0, battery.v_liveConnectionMetaData.getPhysicalCapacity_kW(), 1e-6);
    }

    @Test
    void theBatteryOperationModeIsSwappable() {
        GridConnection battery = service.addBattery(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);

        service.apply(energyModel, battery.p_gridConnectionID, Map.of(CustomGcService.BATTERY_ALGORITHM, 1.0));
        assertTrue(battery.f_getBatteryManagement() instanceof J_BatteryManagementPeakShaving);
        assertEquals(1.0, num(control(service.settings(energyModel, battery.p_gridConnectionID),
                CustomGcService.BATTERY_ALGORITHM), "value"), 1e-9);

        service.apply(energyModel, battery.p_gridConnectionID, Map.of(CustomGcService.BATTERY_ALGORITHM, 2.0));
        assertTrue(battery.f_getBatteryManagement() instanceof J_BatteryManagementPrice);
    }

    @Test
    void aControlFromAnotherKindsPageDoesNotApply() {
        GridConnection park = service.addSolarfarm(energyModel, oneHectareRing, node.p_gridNodeID);

        List<String> applied = service.apply(energyModel, park.p_gridConnectionID, new LinkedHashMap<>(Map.of(
                CustomGcService.BATTERY_STORAGE_MWH, 5.0)));

        assertTrue(applied.isEmpty(), "a battery slider is not on a solar park's page");
    }

    @Test
    void aCustomSolarParkRaisesTheCollectiveSlidersFloorAndItsReading() {
        SliderCatalog catalog = SliderCatalog.forProject(energyModel, ProjectSettingsBuilder.getProjectSettings());
        double minBefore = num(collectiveSlider(catalog, "large_scale_pv_ha"), "min");
        double valueBefore = num(collectiveSlider(catalog, "large_scale_pv_ha"), "value");

        GridConnection park = service.addSolarfarm(energyModel, oneHectareRing, node.p_gridNodeID);
        double added_ha = productionAsset(park, OL_EnergyAssetType.PHOTOVOLTAIC).getCapacityElectric_kW()
                / energyModel.avgc_data.avgSolarFieldPower_kWppha();

        Map<String, Object> after = collectiveSlider(catalog, "large_scale_pv_ha");
        assertEquals(minBefore + added_ha, num(after, "min"), 1e-6);
        assertEquals(valueBefore + added_ha, num(after, "value"), 1e-6);
        assertEquals(num(after, "min") + 50, num(after, "max"), 1e-6, "the 50 ha of play above the floor");
    }

    @Test
    void aCustomBatteryRaisesTheCollectiveBatterySlidersFloor() {
        SliderCatalog catalog = SliderCatalog.forProject(energyModel, ProjectSettingsBuilder.getProjectSettings());
        double minBefore = num(collectiveSlider(catalog, "grid_batteries_mwh"), "min");

        service.addBattery(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);
        double added_MWh = energyModel.avgc_data.avgRatioBatteryCapacity_v_Power() * 1000.0 / 1000.0;

        assertEquals(minBefore + added_MWh, num(collectiveSlider(catalog, "grid_batteries_mwh"), "min"), 1e-6);
    }

    @Test
    void removingLeavesNothingBehindInAnyCollectionTheEngineWalks() {
        int productionSitesBefore = energyModel.EnergyProductionSites.size();
        int connectionsBefore = energyModel.c_gridConnections.size();
        int gisObjectsBefore = energyModel.pop_GIS_Objects.size();
        int pausedBefore = energyModel.c_pausedGridConnections.size();

        GridConnection park = service.addSolarfarm(energyModel, oneHectareRing, node.p_gridNodeID);
        assertTrue(service.remove(energyModel, park.p_gridConnectionID));

        assertEquals(productionSitesBefore, energyModel.EnergyProductionSites.size());
        assertEquals(connectionsBefore, energyModel.c_gridConnections.size());
        assertEquals(gisObjectsBefore, energyModel.pop_GIS_Objects.size());
        assertEquals(pausedBefore, energyModel.c_pausedGridConnections.size(), "not left in the paused pool either");
        assertNull(service.kindOf(park.p_gridConnectionID));
        assertTrue(service.isEmpty());
        assertFalse(service.remove(energyModel, park.p_gridConnectionID), "and it cannot be removed twice");
    }

    @Test
    void aLoadedConnectionCannotBeRemoved() {
        GridConnection anyExisting = energyModel.c_gridConnections.get(0);
        assertFalse(service.remove(energyModel, anyExisting.p_gridConnectionID));
        assertTrue(energyModel.c_gridConnections.contains(anyExisting));
    }

    @Test
    void removeAllClearsEveryKindAndPutsTheModelBack() {
        int productionSitesBefore = energyModel.EnergyProductionSites.size();
        int batteriesBefore = energyModel.GridBatteries.size();
        int gisObjectsBefore = energyModel.pop_GIS_Objects.size();

        service.addSolarfarm(energyModel, oneHectareRing, node.p_gridNodeID);
        service.addWindfarm(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);
        service.addBattery(energyModel, node.p_latitude, node.p_longitude, node.p_gridNodeID);
        assertEquals(3, service.list().size());

        service.removeAll(energyModel);

        assertTrue(service.isEmpty());
        assertTrue(service.list().isEmpty());
        assertEquals(productionSitesBefore, energyModel.EnergyProductionSites.size());
        assertEquals(batteriesBefore, energyModel.GridBatteries.size());
        assertEquals(gisObjectsBefore, energyModel.pop_GIS_Objects.size());
    }

    @Test
    void aDeletedNameIsNotReused() {
        GridConnection first = service.addSolarfarm(energyModel, oneHectareRing, node.p_gridNodeID);
        service.remove(energyModel, first.p_gridConnectionID);
        GridConnection second = service.addSolarfarm(energyModel, oneHectareRing, node.p_gridNodeID);

        assertEquals("Custom_Solarfarm_2", second.p_gridConnectionID);
    }

    @Test
    void forgetDropsTheRegistryWithoutTouchingTheModel() {
        service.addSolarfarm(energyModel, oneHectareRing, node.p_gridNodeID);
        int productionSites = energyModel.EnergyProductionSites.size();

        service.forget();

        assertTrue(service.isEmpty());
        assertEquals(productionSites, energyModel.EnergyProductionSites.size(), "the model is left exactly as it was");
        List<GridConnection> strays = new ArrayList<>();
        for (GCEnergyProduction gc : energyModel.EnergyProductionSites) {
            if (gc.p_gridConnectionID.startsWith("Custom_")) strays.add(gc);
        }
        for (GridConnection stray : strays) {
            energyModel.EnergyProductionSites.remove((GCEnergyProduction) stray);
            energyModel.c_gridConnections.remove(stray);
            for (GIS_Object obj : new ArrayList<>(stray.c_connectedGISObjects)) {
                energyModel.remove_pop_GIS_Objects(obj);
            }
        }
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
        assertEquals(Boolean.TRUE, served.getActive());
        assertEquals(1, served.getPolygons().size(), "one ring, the one that was drawn");
        assertEquals(4, served.getPolygons().get(0).size(), "a square has four corners");
    }

    @Test
    void placingAnAssetPutsTheSessionOnTheCustomScenario() {
        SimulationSession session = session();
        assertEquals("Huidige situatie", session.scenario);

        CustomGcResponse response = session.mutateCustomGcs(new CustomGcRequest("add", "BATTERY",
                node.p_gridNodeID, List.of(), node.p_latitude, node.p_longitude, null, Map.of()));

        assertEquals("Custom", session.scenario);
        assertEquals("Custom", response.getScenario());
        assertEquals(1, response.getAssets().size());
        assertEquals("BATTERY", response.getAssets().get(0).getKind());
        assertNotNull(response.getSettings(), "an add answers with the new asset's settings page");
        assertEquals("Custom_Grid_Battery_1", response.getSettings().getId());
    }

    @Test
    void anApplyAnswersWithWhatTheModelNowHolds() {
        SimulationSession session = session();
        session.mutateCustomGcs(new CustomGcRequest("add", "SOLARFARM", node.p_gridNodeID,
                ringAsPairs(oneHectareRing), null, null, null, Map.of()));

        CustomGcResponse response = session.mutateCustomGcs(new CustomGcRequest("apply", null, null,
                List.of(), null, null, "Custom_Solarfarm_1",
                Map.of(CustomGcService.SOLAR_CAPACITY_KWPHA, 1200.0)));

        assertEquals(List.of(CustomGcService.SOLAR_CAPACITY_KWPHA), response.getApplied());
        CustomGcControl perHectare = null;
        for (CustomGcControl control : response.getSettings().getControls()) {
            if (CustomGcService.SOLAR_CAPACITY_KWPHA.equals(control.getId())) perHectare = control;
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
        return new SimulationSession(energyModel, SliderCatalog.forProject(energyModel, ProjectSettingsBuilder.getProjectSettings()),
                "businesspark", false, "Bedrijventerrein");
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

    @SuppressWarnings("unchecked")
    private static Map<String, Object> control(Map<String, Object> settings, String id) {
        for (Object raw : (List<Object>) settings.get("controls")) {
            Map<String, Object> control = (Map<String, Object>) raw;
            if (id.equals(control.get("id"))) return control;
        }
        throw new AssertionError("no control " + id + " on this settings page");
    }

    @SuppressWarnings("unchecked")
    private static double readout(Map<String, Object> settings, String key) {
        return ((Number) ((Map<String, Object>) settings.get("readouts")).get(key)).doubleValue();
    }

    private static double num(Map<String, Object> control, String key) {
        return ((Number) control.get(key)).doubleValue();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> collectiveSlider(SliderCatalog catalog, String sliderId) {
        Map<String, Object> document = catalog.toMap(energyModel, "Custom");
        for (Object rawTab : (List<Object>) document.get("tabs")) {
            Map<String, Object> tab = (Map<String, Object>) rawTab;
            for (Object rawGroup : (List<Object>) tab.get("groups")) {
                Map<String, Object> group = (Map<String, Object>) rawGroup;
                for (Object rawSlider : (List<Object>) group.get("sliders")) {
                    Map<String, Object> slider = (Map<String, Object>) rawSlider;
                    if (sliderId.equals(slider.get("id"))) return slider;
                }
            }
        }
        throw new AssertionError("the catalog does not serve " + sliderId);
    }
}
