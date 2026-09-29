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
import energy.lux.dto.CustomGcKindRule;
import energy.lux.dto.CustomGcReadout;
import energy.lux.dto.CustomGcRequest;
import energy.lux.dto.CustomGcResponse;
import energy.lux.dto.CustomGcSettings;
import energy.lux.dto.GeoConnection;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.energyassets.J_EAStorageElectric;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.CustomGridConnections;
import energy.lux.engine.gridconnections.CustomGridConnections.AreaProblem;
import energy.lux.engine.gridconnections.CustomGridConnections.Kind;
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
import energy.lux.service.SimulationSession;
import energy.lux.uiservices.inputs.CustomGcInputs;
import energy.lux.uiservices.inputs.InputCatalog;
import energy.lux.uiservices.scenarios.ScenarioCurrent;
import energy.lux.uiservices.serialization.SerializerUtil;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The solar parks, wind parks and batteries a user draws on the map: how the engine builds, changes and removes
 * them, and what the settings page and the map are told about them.
 */
public class CustomGcTest {

    private static final double ONE_HECTARE_M2 = 10_000;
    private static final double AREA_TOLERANCE = 0.01;

    private static EnergyModel energyModel;
    private static InputCatalog catalog;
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
        catalog = InputCatalog.forProject(energyModel, ProjectSettingsBuilder.getProjectSettings(), null);

        node = energyModel.f_getNonRootGridNodes().stream()
                .filter(gn -> gn.p_latitude != 0 || gn.p_longitude != 0)
                .findFirst()
                .orElseThrow(() -> new AssertionError("the demo needs a placed grid node to connect to"));
        oneHectareRing = GISUtil.calculateSquareCoordinates(node.p_latitude, node.p_longitude, ONE_HECTARE_M2);
    }

    /** Every test starts on a model that has never had a drawn asset, so the numbering starts at 1. */
    @BeforeEach
    void aModelWithoutDrawnAssets() {
        energyModel.customGridConnectionNumbers.clear();
    }

    @AfterEach
    void removeWhatThisTestDrew() {
        for (GridConnection gc : CustomGridConnections.all(energyModel)) {
            CustomGridConnections.remove(energyModel, gc);
        }
    }

    // ------------------------------------------------------------------ building them

    @Test
    void aDrawnSolarParkBecomesALiveConnectionSizedOffItsOwnArea() {
        int productionSitesBefore = energyModel.EnergyProductionSites.size();

        GridConnection park = CustomGridConnections.addSolarfarm(energyModel, oneHectareRing, node);

        assertEquals("Custom_Solarfarm_1", park.p_gridConnectionID);
        assertEquals(productionSitesBefore + 1, energyModel.EnergyProductionSites.size());
        assertTrue(energyModel.EnergyProductionSites.contains(park), "the park joins the production population");
        assertTrue(energyModel.c_gridConnections.contains(park), "and the collection the engine walks");
        assertTrue(park.v_isActive, "a freshly drawn asset is on");
        assertEquals(Kind.SOLARFARM, CustomGridConnections.kindOf(park));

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
        GridConnection park = CustomGridConnections.addSolarfarm(energyModel, oneHectareRing, node);
        GridConnection windpark = CustomGridConnections.addWindfarm(energyModel, node.p_latitude, node.p_longitude, node);
        GridConnection battery = CustomGridConnections.addBattery(energyModel, node.p_latitude, node.p_longitude, node);

        assertNotNull(park.p_owner, "a custom solar park must be owned");
        assertNotNull(windpark.p_owner, "a custom wind park must be owned");
        assertNotNull(battery.p_owner, "a custom battery must be owned");
    }

    @Test
    void aCustomAssetCarriesTheCoordinatesOfItsOwnShape() {
        GridConnection park = CustomGridConnections.addSolarfarm(energyModel, oneHectareRing, node);

        assertEquals(oneHectareRing[0], park.p_latitude, 1e-9);
        assertEquals(oneHectareRing[1], park.p_longitude, 1e-9);
        assertFalse(park.p_latitude == 0 && park.p_longitude == 0, "/geo drops a connection at (0, 0)");
    }

    @Test
    void theDrawnShapeSurvivesTheWktRoundTrip() {
        GridConnection park = CustomGridConnections.addSolarfarm(energyModel, oneHectareRing, node);

        assertEquals(1, park.c_connectedGISObjects.size());
        GIS_Object area = park.c_connectedGISObjects.get(0);
        assertEquals(OL_GISObjectType.SOLARFARM, area.p_GISObjectType);
        assertEquals("Zonnepark 1", area.p_annotation);
        assertEquals("Zonnepark 1", CustomGridConnections.nameOf(park));
        assertTrue(area.c_containedGridConnections.contains(park), "the shape points back at its connection");

        double[] parsed = energy.lux.loader.GISBuilder.f_createGISObjectTokens(
                area.p_GISRegion_coords, area.p_GISObjectType);
        assertEquals(ONE_HECTARE_M2, GISUtil.polygonArea_m2(parsed), ONE_HECTARE_M2 * AREA_TOLERANCE);
        assertEquals(GISUtil.polygonArea_m2(parsed) / ONE_HECTARE_M2, CustomGridConnections.area_ha(park), 1e-12,
                "the engine reads back the same area the map draws");
    }

    @Test
    void aWindParkIsOneTurbineOfOneMegawattOnItsOwnFootprint() {
        GridConnection windpark = CustomGridConnections.addWindfarm(energyModel, node.p_latitude, node.p_longitude, node);

        assertEquals("Custom_Windfarm_1", windpark.p_gridConnectionID);
        assertEquals(Kind.WINDFARM, CustomGridConnections.kindOf(windpark));
        J_EAProduction turbine = productionAsset(windpark, OL_EnergyAssetType.WINDMILL);
        assertNotNull(turbine, "a wind park has a turbine");
        assertEquals(1000.0, turbine.getCapacityElectric_kW(), 1e-9);
        assertEquals(1000.0, windpark.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(), 1e-9);
        assertEquals(OL_GISObjectType.WINDFARM, windpark.c_connectedGISObjects.get(0).p_GISObjectType);
        assertEquals("Windpark 1", windpark.c_connectedGISObjects.get(0).p_annotation);
    }

    @Test
    void aBatteryIsOneMegawattAtTheProjectsOwnStorageRatio() {
        GridConnection battery = CustomGridConnections.addBattery(energyModel, node.p_latitude, node.p_longitude, node);

        assertEquals("Custom_Grid_Battery_1", battery.p_gridConnectionID);
        assertEquals(Kind.BATTERY, CustomGridConnections.kindOf(battery));
        assertTrue(energyModel.GridBatteries.contains(battery), "the battery joins the battery population");
        J_EAStorageElectric asset = battery.p_batteryAsset;
        assertNotNull(asset, "a custom battery has a storage asset");
        assertEquals(1000.0, asset.getCapacityElectric_kW(), 1e-9);
        assertEquals(energyModel.avgc_data.avgRatioBatteryCapacity_v_Power() * 1000.0, asset.getStorageCapacity_kWh(), 1e-9);
        assertNotNull(battery.f_getBatteryManagement(), "and an operation mode");
        assertEquals(OL_GISObjectType.BATTERY, battery.c_connectedGISObjects.get(0).p_GISObjectType);
    }

    @Test
    void aDrawnAreaNeedsThreeCornersAndLinesThatDoNotCross() {
        double[] twoCorners = {52.0, 4.0, 52.1, 4.1};
        double[] bowTie = {52.0, 4.0, 52.1, 4.1, 52.0, 4.1, 52.1, 4.0};

        assertEquals(AreaProblem.TOO_FEW_CORNERS, CustomGridConnections.checkArea(twoCorners));
        assertEquals(AreaProblem.LINES_CROSS, CustomGridConnections.checkArea(bowTie));
        assertNull(CustomGridConnections.checkArea(oneHectareRing), "a square is a usable area");

        assertThrows(IllegalArgumentException.class,
                () -> CustomGridConnections.addSolarfarm(energyModel, twoCorners, node), "two corners is not a shape");
        assertThrows(IllegalArgumentException.class,
                () -> CustomGridConnections.addSolarfarm(energyModel, bowTie, node), "crossing lines are not a shape");
        assertTrue(CustomGridConnections.all(energyModel).isEmpty(), "a refused area builds nothing");
    }

    @Test
    void theServerAnswersTheAreaCheckWithoutChangingAnything() {
        SimulationSession session = session();
        double[] bowTie = {52.0, 4.0, 52.1, 4.1, 52.0, 4.1, 52.1, 4.0};

        CustomGcResponse crossing = session.mutateCustomGcs(request("check", null, null, ringAsPairs(bowTie), null, null, null));
        CustomGcResponse fine = session.mutateCustomGcs(request("check", null, null, ringAsPairs(oneHectareRing), null, null, null));

        assertEquals("LINES_CROSS", crossing.getAreaProblem());
        assertNull(fine.getAreaProblem());
        assertTrue(CustomGridConnections.all(energyModel).isEmpty(), "a check builds nothing");
        assertEquals(ScenarioCurrent.SCENARIO_CURRENT_UUID.toString(), session.scenarioUUID,
                "and does not put the session on Custom");
    }

    @Test
    void theDrawingRulesComeFromTheServer() {
        CustomGcResponse rules = session().getCustomGcs(null);

        assertEquals(CustomGridConnections.MIN_CORNERS, rules.getMinCorners());
        assertEquals(3, rules.getKinds().size());
        for (CustomGcKindRule rule : rules.getKinds()) {
            assertEquals(rule.getKind().equals("SOLARFARM"), rule.getArea(),
                    "only a solar park is drawn as an area: " + rule.getKind());
        }
    }

    @Test
    void anAssetNeedsARealTransformer() {
        assertThrows(IllegalArgumentException.class, () -> session().mutateCustomGcs(
                request("add", "WINDFARM", "no such transformer", List.of(), node.p_latitude, node.p_longitude, null)));
        assertTrue(CustomGridConnections.all(energyModel).isEmpty());
    }

    // ------------------------------------------------------------------ the settings page

    @Test
    void theSolarSettingsPageCarriesTheSourcesOwnRanges() {
        GridConnection park = CustomGridConnections.addSolarfarm(energyModel, oneHectareRing, node);
        CustomGcSettings settings = settingsOf(session(), park);

        assertNotNull(settings);
        assertEquals("SOLARFARM", settings.getKind());
        assertEquals("Zonnepark 1", settings.getName());
        assertEquals(1.0, readout(settings, "area").getValue(), AREA_TOLERANCE);
        assertEquals("ha", readout(settings, "area").getUnit());
        assertEquals(productionAsset(park, OL_EnergyAssetType.PHOTOVOLTAIC).getCapacityElectric_kW(),
                readout(settings, "installed").getValue(), 1e-9);

        double avg = energyModel.avgc_data.avgSolarFieldPower_kWppha();
        CustomGcControl perHectare = control(settings, CustomGcInputs.SOLAR_CAPACITY_KWPHA);
        assertEquals((double) (int) (0.8 * avg), perHectare.getMin(), 1e-9);
        assertEquals((double) (int) (1.2 * avg), perHectare.getMax(), 1e-9);
        assertEquals(10.0, perHectare.getStep(), 1e-9);
        assertEquals(avg, perHectare.getValue(), avg * AREA_TOLERANCE);

        CustomGcControl orientation = control(settings, CustomGcInputs.SOLAR_ORIENTATION);
        assertEquals("ENUM", orientation.getKind());
        assertEquals(List.of("Zuid (15°)", "Oost/West (35°)"), orientation.getOptions());
        assertEquals(0.0, orientation.getValue(), 1e-9, "a new park is south-facing");

        assertEquals("CHECKBOX", control(settings, CustomGcInputs.SOLAR_CURTAILMENT).getKind());
        assertEquals(0.0, control(settings, CustomGcInputs.SOLAR_CURTAILMENT).getValue(), 1e-9);
        assertFalse(hasControl(settings, CustomGcInputs.SOLAR_CONTRACTED_KW),
                "the contract only matters while curtailment is on, so it is not on the page yet");
    }

    @Test
    void theWindSettingsPageStopsAtTheLargestTurbineThatExists() {
        GridConnection windpark = CustomGridConnections.addWindfarm(energyModel, node.p_latitude, node.p_longitude, node);
        CustomGcSettings settings = settingsOf(session(), windpark);

        CustomGcControl capacity = control(settings, CustomGcInputs.WIND_CAPACITY_MW);
        assertEquals(0.1, capacity.getMin(), 1e-9);
        assertEquals(energyModel.avgc_data.largestWindTurbine_land_MW(), capacity.getMax(), 1e-9);
        assertEquals(7.5, capacity.getMax(), 1e-9, "the AVGC default the source states");
        assertEquals(1.0, capacity.getValue(), 1e-9);
        assertTrue(settings.getReadouts().isEmpty(), "a wind park has no readouts");
    }

    @Test
    void theBatterySettingsPageCarriesTheSourcesOwnBounds() {
        GridConnection battery = CustomGridConnections.addBattery(energyModel, node.p_latitude, node.p_longitude, node);
        CustomGcSettings settings = settingsOf(session(), battery);

        CustomGcControl storage = control(settings, CustomGcInputs.BATTERY_STORAGE_MWH);
        assertEquals(0.2, storage.getMin(), 1e-9);
        assertEquals(20.0, storage.getMax(), 1e-9);
        assertEquals(energyModel.avgc_data.avgRatioBatteryCapacity_v_Power(), storage.getValue(), 1e-9);

        CustomGcControl algorithm = control(settings, CustomGcInputs.BATTERY_ALGORITHM);
        assertEquals(List.of("Zelfverbruik", "Peak shaving", "Prijssturing"), algorithm.getOptions());
        assertEquals(0.0, algorithm.getValue(), 1e-9, "a new battery runs on self-consumption");
    }

    @Test
    void onlyACustomAssetHasASettingsPage() {
        GridConnection anyExisting = energyModel.c_gridConnections.get(0);
        SimulationSession session = session();

        assertNull(CustomGridConnections.kindOf(anyExisting));
        assertThrows(IllegalArgumentException.class, () -> session.getCustomGcs(anyExisting.p_gridConnectionID));
        assertThrows(IllegalArgumentException.class, () -> apply(session, anyExisting.p_gridConnectionID,
                CustomGcInputs.SOLAR_CONTRACTED_KW, 10.0));
    }

    @Test
    void aNewAssetHasNoResultsUntilTheYearIsRun() {
        GridConnection park = CustomGridConnections.addSolarfarm(energyModel, oneHectareRing, node);
        assertFalse(settingsOf(session(), park).getHasResults(), "drawn after the last run");

        energyModel.f_runRapidSimulation();

        assertTrue(settingsOf(session(), park).getHasResults(), "the run gave it results");
    }

    // ------------------------------------------------------------------ changing the settings

    @Test
    void solarPowerPerHectareResizesThePanelAndDragsTheContractWithIt() {
        GridConnection park = CustomGridConnections.addSolarfarm(energyModel, oneHectareRing, node);
        double area_ha = CustomGridConnections.area_ha(park);

        apply(session(), park.p_gridConnectionID, CustomGcInputs.SOLAR_CAPACITY_KWPHA, 1200.0);

        J_EAProduction pv = productionAsset(park, OL_EnergyAssetType.PHOTOVOLTAIC);
        double expected_kW = 1200.0 * area_ha;
        assertEquals(expected_kW, pv.getCapacityElectric_kW(), 1e-6);
        assertEquals(Math.ceil(expected_kW / 10.0) * 10.0,
                park.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(), 1e-6,
                "the contract follows the panel to the next whole 10 kW");
    }

    @Test
    void aContractedCapacityMovesWithoutTouchingThePhysicalOne() {
        GridConnection park = CustomGridConnections.addSolarfarm(energyModel, oneHectareRing, node);
        double physical_kW = park.v_liveConnectionMetaData.getPhysicalCapacity_kW();

        apply(session(), park.p_gridConnectionID, CustomGcInputs.SOLAR_CONTRACTED_KW, 250.0);

        assertEquals(250.0, park.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(), 1e-9);
        assertEquals(physical_kW, park.v_liveConnectionMetaData.getPhysicalCapacity_kW(), 1e-9);
    }

    @Test
    void curtailmentGoesOnAndOffAgainAndBringsTheContractWithIt() {
        GridConnection park = CustomGridConnections.addSolarfarm(energyModel, oneHectareRing, node);
        SimulationSession session = session();
        assertFalse(park.f_isAssetManagementActive(I_CurtailManagement.class));

        CustomGcSettings on = apply(session, park.p_gridConnectionID, CustomGcInputs.SOLAR_CURTAILMENT, 1.0).getSettings();
        assertTrue(park.f_isAssetManagementActive(I_CurtailManagement.class));
        assertEquals(1.0, control(on, CustomGcInputs.SOLAR_CURTAILMENT).getValue(), 1e-9);
        assertTrue(hasControl(on, CustomGcInputs.SOLAR_CONTRACTED_KW), "with curtailment on, the contract is shown");

        CustomGcSettings off = apply(session, park.p_gridConnectionID, CustomGcInputs.SOLAR_CURTAILMENT, 0.0).getSettings();
        assertFalse(park.f_isAssetManagementActive(I_CurtailManagement.class));
        assertFalse(hasControl(off, CustomGcInputs.SOLAR_CONTRACTED_KW), "and hidden again once it is off");
    }

    @Test
    void turningAParkEastWestKeepsItsPowerAndSwapsItsProfile() {
        GridConnection park = CustomGridConnections.addSolarfarm(energyModel, oneHectareRing, node);
        double capacity_kW = productionAsset(park, OL_EnergyAssetType.PHOTOVOLTAIC).getCapacityElectric_kW();

        CustomGcSettings settings = apply(session(), park.p_gridConnectionID, CustomGcInputs.SOLAR_ORIENTATION, 1.0)
                .getSettings();

        J_EAProduction pv = productionAsset(park, OL_EnergyAssetType.PHOTOVOLTAIC);
        assertNotNull(pv, "the park still has exactly one live panel");
        assertEquals(1, livePvAssets(park), "the old panel is gone, not left alongside the new one");
        assertEquals(capacity_kW, pv.getCapacityElectric_kW(), 1e-9);
        assertEquals(energyModel.pp_PVProduction15DegEastWest_fr, pv.getProfilePointer());
        assertEquals(OL_PVOrientation.EASTWEST, park.v_liveAssetsMetaData.PVOrientation);
        assertEquals(1.0, control(settings, CustomGcInputs.SOLAR_ORIENTATION).getValue(), 1e-9);
    }

    @Test
    void aBatterysStorageDragsItsChargePowerAlongButNotTheOtherWayRound() {
        GridConnection battery = CustomGridConnections.addBattery(energyModel, node.p_latitude, node.p_longitude, node);
        SimulationSession session = session();
        double ratio = energyModel.avgc_data.avgRatioBatteryCapacity_v_Power();

        apply(session, battery.p_gridConnectionID, CustomGcInputs.BATTERY_STORAGE_MWH, 10.0);
        J_EAStorageElectric asset = battery.p_batteryAsset;
        assertEquals(10_000.0, asset.getStorageCapacity_kWh(), 1e-6);
        assertEquals(10_000.0 / ratio, asset.getCapacityElectric_kW(), 1e-6);

        apply(session, battery.p_gridConnectionID, CustomGcInputs.BATTERY_POWER_MW, 1.5);
        assertEquals(1500.0, asset.getCapacityElectric_kW(), 1e-6);
        assertEquals(10_000.0, asset.getStorageCapacity_kWh(), 1e-6, "storage stays where it was put");
        assertEquals(1500.0, battery.v_liveConnectionMetaData.getPhysicalCapacity_kW(), 1e-6);
    }

    @Test
    void theBatteryOperationModeIsSwappable() {
        GridConnection battery = CustomGridConnections.addBattery(energyModel, node.p_latitude, node.p_longitude, node);
        SimulationSession session = session();

        CustomGcSettings settings = apply(session, battery.p_gridConnectionID, CustomGcInputs.BATTERY_ALGORITHM, 1.0)
                .getSettings();
        assertTrue(battery.f_getBatteryManagement() instanceof J_BatteryManagementPeakShaving);
        assertEquals(1.0, control(settings, CustomGcInputs.BATTERY_ALGORITHM).getValue(), 1e-9);

        apply(session, battery.p_gridConnectionID, CustomGcInputs.BATTERY_ALGORITHM, 2.0);
        assertTrue(battery.f_getBatteryManagement() instanceof J_BatteryManagementPrice);

        assertThrows(IllegalArgumentException.class,
                () -> apply(session, battery.p_gridConnectionID, CustomGcInputs.BATTERY_ALGORITHM, 3.0),
                "there is no fourth option");
    }

    @Test
    void aControlFromAnotherKindsPageDoesNotApply() {
        GridConnection park = CustomGridConnections.addSolarfarm(energyModel, oneHectareRing, node);

        assertFalse(catalog.customGc().applyValue(energyModel, Kind.SOLARFARM, CustomGcInputs.BATTERY_STORAGE_MWH, 5.0, park),
                "a battery slider is not on a solar park's page");
    }

    // ------------------------------------------------------------------ the rest of the model

    @Test
    void aCustomSolarParkRaisesTheCollectiveSlidersFloorAndItsReading() {
        double minBefore = collectiveSlider("large_scale_pv_ha").getMin();
        double valueBefore = collectiveSlider("large_scale_pv_ha").getValue();

        GridConnection park = CustomGridConnections.addSolarfarm(energyModel, oneHectareRing, node);
        double added_ha = productionAsset(park, OL_EnergyAssetType.PHOTOVOLTAIC).getCapacityElectric_kW()
                / energyModel.avgc_data.avgSolarFieldPower_kWppha();

        CatalogSlider after = collectiveSlider("large_scale_pv_ha");
        assertEquals(minBefore + added_ha, after.getMin(), 1e-6);
        assertEquals(valueBefore + added_ha, after.getValue(), 1e-6);
        assertEquals(after.getMin() + 50, after.getMax(), 1e-6, "the 50 ha of play above the floor");
    }

    @Test
    void aCustomBatteryRaisesTheCollectiveBatterySlidersFloor() {
        double minBefore = collectiveSlider("grid_batteries_mwh").getMin();

        CustomGridConnections.addBattery(energyModel, node.p_latitude, node.p_longitude, node);
        double added_MWh = energyModel.avgc_data.avgRatioBatteryCapacity_v_Power() * 1000.0 / 1000.0;

        assertEquals(minBefore + added_MWh, collectiveSlider("grid_batteries_mwh").getMin(), 1e-6);
    }

    // ------------------------------------------------------------------ removing them

    @Test
    void removingLeavesNothingBehindInAnyCollectionTheEngineWalks() {
        int productionSitesBefore = energyModel.EnergyProductionSites.size();
        int connectionsBefore = energyModel.c_gridConnections.size();
        int gisObjectsBefore = energyModel.pop_GIS_Objects.size();
        int pausedBefore = energyModel.c_pausedGridConnections.size();

        GridConnection park = CustomGridConnections.addSolarfarm(energyModel, oneHectareRing, node);
        CustomGridConnections.remove(energyModel, park);

        assertEquals(productionSitesBefore, energyModel.EnergyProductionSites.size());
        assertEquals(connectionsBefore, energyModel.c_gridConnections.size());
        assertEquals(gisObjectsBefore, energyModel.pop_GIS_Objects.size());
        assertEquals(pausedBefore, energyModel.c_pausedGridConnections.size(), "not left in the paused pool either");
        assertFalse(node.c_connectedGridConnections.contains(park), "nor under its transformer");
        assertFalse(park.p_owner.c_ownedGridConnections.contains(park), "nor with its owner");
        assertNull(CustomGridConnections.find(energyModel, park.p_gridConnectionID));
        assertTrue(CustomGridConnections.all(energyModel).isEmpty());
    }

    @Test
    void aLoadedConnectionCannotBeRemoved() {
        GridConnection anyExisting = energyModel.c_gridConnections.get(0);

        assertThrows(IllegalArgumentException.class, () -> session().mutateCustomGcs(
                request("remove", null, null, List.of(), null, null, anyExisting.p_gridConnectionID)));
        assertTrue(energyModel.c_gridConnections.contains(anyExisting));
    }

    @Test
    void removeAllClearsEveryKindAndPutsTheModelBack() {
        int productionSitesBefore = energyModel.EnergyProductionSites.size();
        int batteriesBefore = energyModel.GridBatteries.size();
        int gisObjectsBefore = energyModel.pop_GIS_Objects.size();

        CustomGridConnections.addSolarfarm(energyModel, oneHectareRing, node);
        CustomGridConnections.addWindfarm(energyModel, node.p_latitude, node.p_longitude, node);
        CustomGridConnections.addBattery(energyModel, node.p_latitude, node.p_longitude, node);
        assertEquals(3, CustomGridConnections.all(energyModel).size());

        session().mutateCustomGcs(request("removeAll", null, null, List.of(), null, null, null));

        assertTrue(CustomGridConnections.all(energyModel).isEmpty());
        assertEquals(productionSitesBefore, energyModel.EnergyProductionSites.size());
        assertEquals(batteriesBefore, energyModel.GridBatteries.size());
        assertEquals(gisObjectsBefore, energyModel.pop_GIS_Objects.size());
    }

    @Test
    void aDeletedNameIsNotReused() {
        GridConnection first = CustomGridConnections.addSolarfarm(energyModel, oneHectareRing, node);
        CustomGridConnections.remove(energyModel, first);
        GridConnection second = CustomGridConnections.addSolarfarm(energyModel, oneHectareRing, node);

        assertEquals("Custom_Solarfarm_2", second.p_gridConnectionID);
    }

    @Test
    void theNumberingIsSavedWithTheModel() {
        GridConnection first = CustomGridConnections.addSolarfarm(energyModel, oneHectareRing, node);
        CustomGridConnections.remove(energyModel, first);

        EnergyModel saved = SerializerUtil.deserialize(SerializerUtil.serialize(energyModel), EnergyModel.class);

        assertEquals(1, saved.customGridConnectionNumbers.get(Kind.SOLARFARM.name()),
                "a saved model remembers the numbers it handed out");
    }

    // ------------------------------------------------------------------ what the interface is told

    @Test
    void aDrawnParkReachesTheMapThroughSlashGeo() {
        SimulationSession session = session();
        session.mutateCustomGcs(request("add", "SOLARFARM", node.p_gridNodeID, ringAsPairs(oneHectareRing), null, null, null));

        GeoConnection served = null;
        GeoConnection loaded = null;
        for (GeoConnection connection : session.getGeo().getConnections()) {
            if ("Custom_Solarfarm_1".equals(connection.getId())) {
                served = connection;
            } else if (loaded == null) {
                loaded = connection;
            }
        }
        assertNotNull(served, "/geo has to carry the asset the user just drew");
        assertEquals("SOLARFARM", served.getGisType());
        assertEquals("SOLARFARM", served.getCustomKind(), "and say it was drawn");
        assertEquals(Boolean.TRUE, served.getActive());
        assertEquals(1, served.getPolygons().size(), "one ring, the one that was drawn");
        assertEquals(4, served.getPolygons().get(0).size(), "a square has four corners");
        assertNotNull(loaded);
        assertNull(loaded.getCustomKind(), "a connection from the data was not drawn");
    }

    @Test
    void placingAnAssetPutsTheSessionOnTheCustomScenario() {
        SimulationSession session = session();
        assertEquals(ScenarioCurrent.SCENARIO_CURRENT_UUID.toString(), session.scenarioUUID);

        CustomGcResponse response = session.mutateCustomGcs(
                request("add", "BATTERY", node.p_gridNodeID, List.of(), node.p_latitude, node.p_longitude, null));

        assertNull(session.scenarioUUID, "Custom is the absence of a scenario");
        assertNull(response.getScenarioUUID());
        assertNotNull(response.getSettings(), "an add answers with the new asset's settings page");
        assertEquals("Custom_Grid_Battery_1", response.getSettings().getId());
        assertEquals("BATTERY", response.getSettings().getKind());
    }

    @Test
    void anApplyAnswersWithWhatTheModelNowHolds() {
        SimulationSession session = session();
        session.mutateCustomGcs(request("add", "SOLARFARM", node.p_gridNodeID, ringAsPairs(oneHectareRing), null, null, null));

        CustomGcResponse response = apply(session, "Custom_Solarfarm_1", CustomGcInputs.SOLAR_CAPACITY_KWPHA, 1200.0);

        assertEquals(1200.0, control(response.getSettings(), CustomGcInputs.SOLAR_CAPACITY_KWPHA).getValue(), 1.0,
                "the page comes back showing the model");
    }

    @Test
    void theApiRefusesAnIdThatIsNotACustomAsset() {
        SimulationSession session = session();
        String loadedId = energyModel.c_gridConnections.get(0).p_gridConnectionID;

        assertThrows(IllegalArgumentException.class, () -> session.getCustomGcs(loadedId));
        assertThrows(IllegalArgumentException.class, () -> session.mutateCustomGcs(
                request("remove", null, null, List.of(), null, null, loadedId)));
        assertThrows(IllegalArgumentException.class, () -> session.mutateCustomGcs(
                request("nonsense", null, null, List.of(), null, null, null)));
    }

    // ------------------------------------------------------------------ helpers

    private static SimulationSession session() {
        return new SimulationSession(energyModel, catalog, "businesspark", "Bedrijventerrein");
    }

    private static CustomGcRequest request(String action, String kind, String gridNodeId, List<List<Double>> polygon,
                                           Double lat, Double lon, String id) {
        return new CustomGcRequest(action, kind, gridNodeId, polygon, lat, lon, id, null, null);
    }

    private static CustomGcResponse apply(SimulationSession session, String id, String inputId, double value) {
        return session.mutateCustomGcs(new CustomGcRequest("apply", null, null, List.of(), null, null, id, inputId, value));
    }

    private static CustomGcSettings settingsOf(SimulationSession session, GridConnection gc) {
        return session.getCustomGcs(gc.p_gridConnectionID).getSettings();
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

    private static boolean hasControl(CustomGcSettings settings, String id) {
        for (CustomGcControl control : settings.getControls()) {
            if (id.equals(control.getId())) return true;
        }
        return false;
    }

    private static CustomGcControl control(CustomGcSettings settings, String id) {
        for (CustomGcControl control : settings.getControls()) {
            if (id.equals(control.getId())) return control;
        }
        throw new AssertionError("no control " + id + " on this settings page");
    }

    private static CustomGcReadout readout(CustomGcSettings settings, String id) {
        for (CustomGcReadout readout : settings.getReadouts()) {
            if (id.equals(readout.getId())) return readout;
        }
        throw new AssertionError("no readout " + id + " on this settings page");
    }

    private static CatalogSlider collectiveSlider(String sliderId) {
        CatalogResponse document = CatalogMapper.INSTANCE.toResponse(catalog, energyModel, null, null, false);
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
