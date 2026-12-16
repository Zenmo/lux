package energy.lux.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.dataclasses.J_AVGC_data;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.energyassets.J_EAConversionIronPowderBurner;
import energy.lux.engine.energyassets.J_EAStorageHeat;
import energy.lux.engine.energyassets.J_EAStorageHeatATES;
import energy.lux.engine.gridconnections.GCDistrictHeating;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementDistrictHeating;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementDistrictHeatingATES;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_GridNodeType;
import energy.lux.engine.optionlists.OL_GridOperator;
import energy.lux.engine.optionlists.OL_HeatNodeType;
import energy.lux.loader.datareader.DataReader;
import energy.lux.loader.datarecords.DistrictHeatingNodeData;
import energy.lux.loader.datarecords.DistrictHeatingStationData;
import energy.lux.loader.datarecords.GridNodeData;
import energy.lux.loader.gridconnectionbuilders.DistrictHeatingStationBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackageAccess;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests for {@code storage_power_kw} and {@code storage_capacity_kwh} loading, validation,
 * unsupported-type rejection, and 50%-midpoint buffer construction in {@link DistrictHeatingStationBuilder}.
 */
public class DistrictHeatingStationStorageTest {

    private static final double TOL = 1e-6;

    @Test
    void readsStorageColumnsAndDefaultsToNullWhenMissing(@TempDir Path tempDir) throws IOException {
        String headerWithStorage = String.join(",",
                "gc_id", "gc_name", "owner_id", "gridnode_id", "heatnode_id", "heating_type",
                "initially_active", "capacity_electricity_kw", "connection_capacity_electricity_kw",
                "contracted_delivery_capacity_electricity_kw", "contracted_feed_in_capacity_electricity_kw",
                "capacity_heat_kw", "storage_power_kw", "storage_capacity_kwh",
                "latitude", "longitude", "polygon");
        String rowWithStorage = "DH1,Station 1,OWN1,T0,H0,CUSTOM,TRUE,,,,,5000,750,3000,52.26,6.13,";
        String rowBlankStorage = "DH2,Station 2,OWN1,T0,H0,GAS_BURNER,TRUE,,,,,5000,,,52.26,6.13,";

        Files.writeString(
                tempDir.resolve("DistrictHeatingStations_WithStorage.csv"),
                headerWithStorage + "\n" + rowWithStorage + "\n" + rowBlankStorage + "\n");

        TestDataReader withStorageReader = new TestDataReader();
        withStorageReader.readStations(tempDir, "WithStorage");
        assertEquals(2, withStorageReader.c_districtHeatingStation_data.size());
        assertEquals(750.0, withStorageReader.c_districtHeatingStation_data.get(0).storage_power_kw(), TOL);
        assertEquals(3000.0, withStorageReader.c_districtHeatingStation_data.get(0).storage_capacity_kwh(), TOL);
        assertNull(withStorageReader.c_districtHeatingStation_data.get(1).storage_power_kw());
        assertNull(withStorageReader.c_districtHeatingStation_data.get(1).storage_capacity_kwh());

        String headerLegacy = headerWithStorage.replace(",storage_power_kw,storage_capacity_kwh", "");
        String rowLegacy = "DH3,Station 3,OWN1,T0,H0,GAS_BURNER,TRUE,,,,,5000,52.26,6.13,";
        Files.writeString(
                tempDir.resolve("DistrictHeatingStations_Legacy.csv"),
                headerLegacy + "\n" + rowLegacy + "\n");

        TestDataReader legacyReader = new TestDataReader();
        legacyReader.readStations(tempDir, "Legacy");
        assertEquals(1, legacyReader.c_districtHeatingStation_data.size());
        assertNull(legacyReader.c_districtHeatingStation_data.get(0).storage_power_kw());
        assertNull(legacyReader.c_districtHeatingStation_data.get(0).storage_capacity_kwh());
    }

    @Test
    void woonwijkWorkbooksContainCleanedSchemasAndComments() throws Exception {
        Path dataDir = resolveDemoDataDir("Demo_Woonwijk");
        Path stationsXlsx = dataDir.resolve("DistrictHeatingStations_Demo_Woonwijk.xlsx");
        Path nodesXlsx = dataDir.resolve("DistrictHeatingNodes_Demo_Woonwijk.xlsx");
        assertTrue(Files.exists(stationsXlsx), "Missing demo workbook: " + stationsXlsx);
        assertTrue(Files.exists(nodesXlsx), "Missing demo workbook: " + nodesXlsx);

        try (XSSFWorkbook wb = new XSSFWorkbook(OPCPackage.open(stationsXlsx.toFile(), PackageAccess.READ))) {
            Sheet sheet = wb.getSheetAt(0);
            Row header = sheet.getRow(0);
            assertEquals(17, header.getLastCellNum());
            assertEquals("capacity_heat_kw", header.getCell(11).getStringCellValue());
            assertEquals("storage_power_kw", header.getCell(12).getStringCellValue());
            assertEquals("storage_capacity_kwh", header.getCell(13).getStringCellValue());
            assertEquals("latitude", header.getCell(14).getStringCellValue());
            assertEquals("longitude", header.getCell(15).getStringCellValue());
            assertEquals("polygon", header.getCell(16).getStringCellValue());

            for (int col = 0; col < 17; col++) {
                assertNotNull(header.getCell(col).getCellComment(),
                        "Missing header cell comment at col " + col + " in " + stationsXlsx.getFileName());
            }
            assertTrue(header.getCell(16).getCellComment().getString().getString().contains("Polygon"));
        }

        try (XSSFWorkbook wb = new XSSFWorkbook(OPCPackage.open(nodesXlsx.toFile(), PackageAccess.READ))) {
            Sheet sheet = wb.getSheetAt(0);
            Row header = sheet.getRow(0);
            assertEquals(10, header.getLastCellNum());
            assertEquals("gridnode_id", header.getCell(0).getStringCellValue());
            assertEquals("fid", header.getCell(1).getStringCellValue());
            assertEquals("type", header.getCell(3).getStringCellValue());
            assertEquals("parent_node_id", header.getCell(7).getStringCellValue());
            assertEquals("capacity_kw", header.getCell(8).getStringCellValue());
            assertEquals("show_on_map", header.getCell(9).getStringCellValue());

            for (int col = 0; col < 10; col++) {
                assertNotNull(header.getCell(col).getCellComment(),
                        "Missing header cell comment at col " + col + " in " + nodesXlsx.getFileName());
            }
            String typeComment = header.getCell(3).getCellComment().getString().getString();
            assertTrue(typeComment.contains("ROOT"));
            assertFalse(typeComment.contains("STATION"));
            assertTrue(header.getCell(9).getCellComment().getString().getString().contains("TRUE"));
        }

        TestDataReader reader = new TestDataReader();
        reader.readStations(dataDir, "Demo_Woonwijk");
        reader.readNodes(dataDir, "Demo_Woonwijk");
        assertEquals(0, reader.c_districtHeatingStation_data.size());
        assertEquals(0, reader.c_districtHeatingNode_data.size());
    }

    @Test
    void electricityConnectionCapacitiesWireToLiveMetaData() {
        EnergyModel em = createModel();
        DistrictHeatingStationData defaultedContract = DistrictHeatingStationData.builder()
                .gc_id("DH_ELEC_1")
                .gc_name("Heatpump Station")
                .owner_id("OWN1")
                .gridnode_id("T0")
                .heatnode_id("H0")
                .heating_type(OL_GridConnectionHeatingType.GAS_BURNER)
                .initially_active(true)
                .capacity_electricity_kw(3333.0)
                .connection_capacity_electricity_kw(4000.0)
                .capacity_heat_kw(10000.0)
                .latitude(52.26)
                .longitude(6.13)
                .build();
        DistrictHeatingStationData explicitContract = DistrictHeatingStationData.builder()
                .gc_id("DH_ELEC_2")
                .gc_name("Heatpump Station 2")
                .owner_id("OWN1")
                .gridnode_id("T0")
                .heatnode_id("H0")
                .heating_type(OL_GridConnectionHeatingType.GAS_BURNER)
                .initially_active(true)
                .capacity_electricity_kw(3333.0)
                .connection_capacity_electricity_kw(4000.0)
                .contracted_delivery_capacity_electricity_kw(2500.0)
                .contracted_feed_in_capacity_electricity_kw(0.0)
                .capacity_heat_kw(10000.0)
                .latitude(52.26)
                .longitude(6.13)
                .build();

        new DistrictHeatingStationBuilder().f_createDistrictHeatingStations(
                List.of(defaultedContract, explicitContract), new GISBuilder(), avgcData(), em);

        GCDistrictHeating first = em.DistrictHeatingSystems.get(0);
        assertEquals(4000.0, first.v_liveConnectionMetaData.getPhysicalCapacity_kW(), TOL);
        assertEquals(4000.0, first.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(), TOL);
        assertEquals(4000.0, first.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(), TOL);
        assertTrue(first.v_liveConnectionMetaData.getPhysicalCapacityKnown());
        assertFalse(first.v_liveConnectionMetaData.getContractedDeliveryCapacityKnown());
        assertFalse(first.v_liveConnectionMetaData.getContractedFeedinCapacityKnown());

        GCDistrictHeating second = em.DistrictHeatingSystems.get(1);
        assertEquals(4000.0, second.v_liveConnectionMetaData.getPhysicalCapacity_kW(), TOL);
        assertEquals(2500.0, second.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(), TOL);
        assertEquals(0.0, second.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(), TOL);
        assertTrue(second.v_liveConnectionMetaData.getContractedDeliveryCapacityKnown());
        assertTrue(second.v_liveConnectionMetaData.getContractedFeedinCapacityKnown());
    }

    @Test
    void gridNodeBuilderSplitsElectricityAndHeatNodesAndSetsDefaults() {
        EnergyModel em = createModel();
        LoaderProjectSettings settings = new TestProjectSettings("SplitTest", Path.of("."));
        TestDataReader dr = new TestDataReader();
        dr.c_gridNode_data.add(GridNodeData.builder()
                .gridnode_id("E1")
                .status(true)
                .type(OL_GridNodeType.MVLV)
                .latitude(52.26)
                .longitude(6.13)
                .is_capacity_available(true)
                .capacity_kw(630.0)
                .build());
        dr.c_districtHeatingNode_data.add(DistrictHeatingNodeData.builder()
                .gridnode_id("H0")
                .status(true)
                .type(OL_HeatNodeType.ROOT)
                .description("Heat root")
                .latitude(52.26)
                .longitude(6.13)
                .capacity_kw(50000.0)
                .build());
        dr.c_districtHeatingNode_data.add(DistrictHeatingNodeData.builder()
                .gridnode_id("H1")
                .status(true)
                .type(OL_HeatNodeType.TRANSPORT)
                .parent_node_id("H0")
                .latitude(52.265)
                .longitude(6.135)
                .capacity_kw(50000.0)
                .build());

        GridNodeBuilder builder = new GridNodeBuilder();
        builder.createGridOperator(settings, em);
        Set<String> inScope = builder.f_createGridNodes(dr, settings, new EnergyAssetCreator(), new GISBuilder(), em);

        assertEquals(Set.of("E1", "H0", "H1"), inScope);
        assertEquals(1, em.pop_gridOperators.get(0).c_electricityGridNodes.size());
        assertEquals(2, em.pop_gridOperators.get(0).c_heatGridNodes.size());

        GridNode h0 = em.pop_gridNodes.stream().filter(n -> "H0".equals(n.p_gridNodeID)).findFirst().orElseThrow();
        assertSame(OL_EnergyCarriers.HEAT, h0.p_energyCarrier);
        assertSame(OL_HeatNodeType.ROOT, h0.p_heatNodeType);
        assertFalse(h0.p_realCapacityAvailable);
        assertEquals(50000.0, h0.p_capacity_kW, TOL);
    }

    @Test
    void showOnMapDefaultsToTrueKeepsGisObjectAndRequiresCoordinates(@TempDir Path tempDir) throws IOException {
        String gridHeader = "gridnode_id,fid,status,type,description,latitude,longitude,parent_node_id,is_capacity_available,capacity_kw,show_on_map";
        String dhHeader = "gridnode_id,fid,status,type,description,latitude,longitude,parent_node_id,capacity_kw,show_on_map";
        Files.writeString(tempDir.resolve("GridNodes_MapFlag.csv"), gridHeader + "\n"
                + "T0,T0,TRUE,HVMV,Top,52.26,6.13,,FALSE,10000,FALSE\n"
                + "T1,T1,TRUE,MVLV,Sub,52.261,6.131,T0,TRUE,630,\n");
        Files.writeString(tempDir.resolve("DistrictHeatingNodes_MapFlag.csv"), dhHeader + "\n"
                + "H0,H0,TRUE,ROOT,Root,52.264,6.133,,100000,FALSE\n"
                + "H1,H1,TRUE,TRANSPORT,Transport,52.265,6.134,H0,100000,TRUE\n");

        TestDataReader dr = new TestDataReader();
        dr.readElectricityNodes(tempDir, "MapFlag");
        dr.readNodes(tempDir, "MapFlag");
        assertEquals(Boolean.FALSE, dr.c_gridNode_data.get(0).show_on_map());
        assertNull(dr.c_gridNode_data.get(1).show_on_map());
        assertEquals(Boolean.FALSE, dr.c_districtHeatingNode_data.get(0).show_on_map());
        assertEquals(Boolean.TRUE, dr.c_districtHeatingNode_data.get(1).show_on_map());

        // Legacy file without show_on_map column leaves show_on_map null (treated as true in GridNodeBuilder).
        Files.writeString(tempDir.resolve("GridNodes_LegacyNodes.csv"),
                gridHeader.replace(",show_on_map", "") + "\n"
                        + "T0,T0,TRUE,HVMV,Top,52.26,6.13,,FALSE,10000\n");
        Files.writeString(tempDir.resolve("DistrictHeatingNodes_LegacyNodes.csv"),
                dhHeader.replace(",show_on_map", "") + "\n"
                        + "H0,H0,TRUE,ROOT,Root,52.264,6.133,,100000\n");
        TestDataReader legacy = new TestDataReader();
        legacy.readElectricityNodes(tempDir, "LegacyNodes");
        legacy.readNodes(tempDir, "LegacyNodes");
        assertNull(legacy.c_gridNode_data.get(0).show_on_map());
        assertNull(legacy.c_districtHeatingNode_data.get(0).show_on_map());

        EnergyModel legacyModel = createModel();
        LoaderProjectSettings legacySettings = new TestProjectSettings("LegacyNodes", tempDir);
        GridNodeBuilder legacyBuilder = new GridNodeBuilder();
        legacyBuilder.createGridOperator(legacySettings, legacyModel);
        legacyBuilder.f_createGridNodes(legacy, legacySettings, new EnergyAssetCreator(), new GISBuilder(), legacyModel);
        assertTrue(legacyModel.pop_gridNodes.get(0).gisObject.p_showOnMap);
        assertTrue(legacyModel.pop_gridNodes.get(1).gisObject.p_showOnMap);

        // Missing coordinates on top-level nodes must be rejected.
        Files.writeString(tempDir.resolve("GridNodes_MissingCoords.csv"),
                gridHeader + "\nT0,T0,TRUE,HVMV,Top,,,,FALSE,10000,FALSE\n");
        Files.writeString(tempDir.resolve("DistrictHeatingNodes_MissingCoords.csv"),
                dhHeader + "\nH0,H0,TRUE,ROOT,Root,,,,100000,FALSE\n");
        assertThrows(RuntimeException.class, () -> new TestDataReader().readElectricityNodes(tempDir, "MissingCoords"));
        assertThrows(RuntimeException.class, () -> new TestDataReader().readNodes(tempDir, "MissingCoords"));

        EnergyModel em = createModel();
        LoaderProjectSettings settings = new TestProjectSettings("MapFlag", tempDir);
        GridNodeBuilder builder = new GridNodeBuilder();
        builder.createGridOperator(settings, em);
        builder.f_createGridNodes(dr, settings, new EnergyAssetCreator(), new GISBuilder(), em);

        GridNode t0 = em.pop_gridNodes.stream().filter(n -> "T0".equals(n.p_gridNodeID)).findFirst().orElseThrow();
        GridNode t1 = em.pop_gridNodes.stream().filter(n -> "T1".equals(n.p_gridNodeID)).findFirst().orElseThrow();
        GridNode h0 = em.pop_gridNodes.stream().filter(n -> "H0".equals(n.p_gridNodeID)).findFirst().orElseThrow();
        GridNode h1 = em.pop_gridNodes.stream().filter(n -> "H1".equals(n.p_gridNodeID)).findFirst().orElseThrow();

        assertEquals(52.26, t0.p_latitude, TOL);
        assertEquals(6.13, t0.p_longitude, TOL);
        assertNotNull(t0.gisObject);
        assertFalse(t0.gisObject.p_showOnMap);
        assertTrue(t1.gisObject.p_showOnMap);

        assertEquals(52.264, h0.p_latitude, TOL);
        assertEquals(6.133, h0.p_longitude, TOL);
        assertNotNull(h0.gisObject);
        assertFalse(h0.gisObject.p_showOnMap);
        assertTrue(h1.gisObject.p_showOnMap);
    }

    @Test
    void standardHeatingTypesRejectHeatStorageWhenSpecified() {
        for (OL_GridConnectionHeatingType type : new OL_GridConnectionHeatingType[]{
                OL_GridConnectionHeatingType.GAS_BURNER,
                OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP,
                OL_GridConnectionHeatingType.HYDROGENBURNER,
                OL_GridConnectionHeatingType.IRON_POWDER_BURNER
        }) {
            EnergyModel em = createModel();
            GCDistrictHeating gc = createStation(em);
            DistrictHeatingStationData station = baseStation(type, 500.0, 2000.0);
            assertThrows(RuntimeException.class,
                    () -> new TestStationBuilder().addAssetAndManagement(gc, station, avgcData(), em));
        }

        // Blank/zero storage leaves existing standard types working cleanly.
        EnergyModel em = createModel();
        GCDistrictHeating gc = createStation(em);
        new TestStationBuilder().addAssetAndManagement(
                gc, baseStation(OL_GridConnectionHeatingType.GAS_BURNER, null, null), avgcData(), em);
        assertNull(gc.p_heatBuffer);
        assertEquals(1, gc.c_heatingAssets.size());
    }

    @Test
    void ironPowderBurnerStationGetsTheBurnerAndTheStationManagement() {
        EnergyModel em = createModel();
        GCDistrictHeating gc = createStation(em);

        new TestStationBuilder().addAssetAndManagement(
                gc, baseStation(OL_GridConnectionHeatingType.IRON_POWDER_BURNER, null, null), avgcData(), em);

        assertEquals(1, gc.c_heatingAssets.size());
        J_EAConversionIronPowderBurner burner =
                assertInstanceOf(J_EAConversionIronPowderBurner.class, gc.c_heatingAssets.get(0));
        assertEquals(5000.0, burner.getOutputCapacity_kW(), TOL);
        assertEquals(0.9, burner.getEta_r(), TOL);
        assertInstanceOf(J_HeatingManagementDistrictHeating.class, gc.f_getHeatingManagement());
        assertNull(gc.p_heatBuffer);
    }

    @Test
    void atesStationGetsAFullAtesAndTheAtesManagement() {
        EnergyModel em = createModel();
        GCDistrictHeating gc = createStation(em);

        new TestStationBuilder().addAssetAndManagement(
                gc, baseStation(OL_GridConnectionHeatingType.ATES, 750.0, 3.0e6), avgcData(), em);

        J_EAStorageHeatATES ates = assertInstanceOf(J_EAStorageHeatATES.class, gc.p_heatBuffer);
        assertEquals(750.0, ates.getCapacityHeat_kW(), TOL);
        assertEquals(3.0e6, ates.getStorageCapacity_kWh(), 1e-3);
        assertEquals(1.0, ates.getCurrentStateOfCharge_fr(), TOL);
        assertTrue(gc.c_heatingAssets.isEmpty(), "The ATES is the plant's only heat source");
        assertInstanceOf(J_HeatingManagementDistrictHeatingATES.class, gc.f_getHeatingManagement());
        assertEquals(OL_GridConnectionHeatingType.ATES, gc.f_getCurrentHeatingType());

        // Without storage columns an ATES station has nothing to draw from.
        EnergyModel emEmpty = createModel();
        GCDistrictHeating emptyGc = createStation(emEmpty);
        assertThrows(RuntimeException.class, () -> new TestStationBuilder().addAssetAndManagement(
                emptyGc, baseStation(OL_GridConnectionHeatingType.ATES, null, null), avgcData(), emEmpty));
    }

    @Test
    void partialOrNegativeStorageConfigThrows() {
        double[][] invalidPairs = {
                {500.0, Double.NaN},
                {500.0, 0.0},
                {Double.NaN, 2000.0},
                {0.0, 2000.0},
                {-10.0, 2000.0},
                {500.0, -5.0},
        };
        TestStationBuilder builder = new TestStationBuilder();
        for (double[] pair : invalidPairs) {
            Double power = Double.isNaN(pair[0]) ? null : pair[0];
            Double cap = Double.isNaN(pair[1]) ? null : pair[1];
            EnergyModel em = createModel();
            GCDistrictHeating gc = createStation(em);
            DistrictHeatingStationData customStation = baseStation(OL_GridConnectionHeatingType.CUSTOM, power, cap);

            assertThrows(RuntimeException.class,
                    () -> builder.addAssetAndManagement(gc, customStation, avgcData(), em));
            assertThrows(RuntimeException.class,
                    () -> builder.addCustomHeatStorage(gc, customStation, avgcData(), em));
        }
    }

    @Test
    void customStorageHelperCreatesBufferAtFiftyPercentMidpoint() {
        EnergyModel em = createModel();
        GCDistrictHeating gc = createStation(em);
        TestStationBuilder builder = new TestStationBuilder();

        J_EAStorageHeat buffer = builder.addCustomHeatStorage(
                gc, baseStation(OL_GridConnectionHeatingType.CUSTOM, 750.0, 3000.0), avgcData(), em);

        assertNotNull(buffer);
        assertSame(buffer, gc.p_heatBuffer);
        assertEquals(750.0, buffer.getCapacityHeat_kW(), TOL);
        assertEquals(3000.0, buffer.getStorageCapacity_kWh(), TOL);
        assertEquals(0.0, buffer.getLossFactor_WpK(), TOL);
        assertEquals(40.0, buffer.getMinTemperature_degC(), TOL);
        assertEquals(80.0, buffer.getMaxTemperature_degC(), TOL);
        assertEquals(60.0, buffer.getInitialTemperature_degC(), TOL);
        assertEquals(60.0, buffer.getCurrentTemperature(), TOL);
        assertEquals(1500.0, buffer.getStartingHeatStorageHeat_kWh(), TOL);
        assertEquals(1500.0, buffer.getRemainingHeatStorageHeat_kWh(), TOL);

        GCDistrictHeating emptyGc = createStation(em);
        assertNull(builder.addCustomHeatStorage(
                emptyGc, baseStation(OL_GridConnectionHeatingType.CUSTOM, null, null), avgcData(), em));
        assertNull(emptyGc.p_heatBuffer);
    }

    private static Path resolveDemoDataDir(String project) {
        Path fromRepoRoot = Path.of("demo", "backend", "data", "data_" + project);
        if (Files.isDirectory(fromRepoRoot)) {
            return fromRepoRoot;
        }
        return Path.of("..", "..", "demo", "backend", "data", "data_" + project);
    }

    private static EnergyModel createModel() {
        EnergyModel em = new EnergyModel();
        em.p_timeParameters = new J_TimeParameters(0.25, 2025, 0.0, 8760.0, 18, 49);
        em.p_timeVariables = new J_TimeVariables(0, em.p_timeParameters);
        return em;
    }

    private static GCDistrictHeating createStation(EnergyModel em) {
        GCDistrictHeating gc = em.add_DistrictHeatingSystems();
        gc.energyModel = em;
        gc.onCreate();
        return gc;
    }

    private static DistrictHeatingStationData baseStation(
            OL_GridConnectionHeatingType type, Double storagePower_kW, Double storageCapacity_kWh) {
        return DistrictHeatingStationData.builder()
                .gc_id("DH1")
                .gc_name("Warmtehuis")
                .owner_id("OWN1")
                .gridnode_id("T0")
                .heatnode_id("H0")
                .heating_type(type)
                .initially_active(true)
                .capacity_heat_kw(5000.0)
                .storage_power_kw(storagePower_kW)
                .storage_capacity_kwh(storageCapacity_kWh)
                .latitude(52.26)
                .longitude(6.13)
                .build();
    }

    private static J_AVGC_data avgcData() {
        return J_AVGC_data.builder()
                .avgEfficiencyGasBurner_fr(0.95)
                .avgOutputTemperatureGasBurner_degC(80.0)
                .avgEfficiencyHeatpump_fr(0.5)
                .avgOutputTemperatureElectricHeatpump_degC(70.0)
                .avgEfficiencyHydrogenBurner_fr(0.95)
                .avgOutputTemperatureHydrogenBurner_degC(80.0)
                .avgEfficiencyIronPowderBurner_fr(0.9)
                .avgOutputTemperatureIronPowderBurner_degC(90.0)
                .defaultATESTemperature_degC(15.0)
                .avgMinHeatBufferTemperature_degC(40.0)
                .avgMaxHeatBufferTemperature_degC(80.0)
                .build();
    }

    private static final class TestStationBuilder extends DistrictHeatingStationBuilder {
        void addAssetAndManagement(
                GCDistrictHeating gc, DistrictHeatingStationData data, J_AVGC_data avgc, EnergyModel em) {
            f_addDistrictHeatingAssetAndManagement(gc, data, avgc, em);
        }

        J_EAStorageHeat addCustomHeatStorage(
                GCDistrictHeating gc, DistrictHeatingStationData data, J_AVGC_data avgc, EnergyModel em) {
            return f_addDistrictHeatingHeatStorage(gc, data, avgc, em);
        }
    }

    private static final class TestDataReader extends DataReader {
        void readStations(Path dataDir, String projectName) throws IOException {
            LoaderProjectSettings settings = new TestProjectSettings(projectName, dataDir);
            readDistrictHeatingStationData(dataDir, settings);
        }

        void readElectricityNodes(Path dataDir, String projectName) throws IOException {
            LoaderProjectSettings settings = new TestProjectSettings(projectName, dataDir);
            readGridNodeData(dataDir, settings);
        }

        void readNodes(Path dataDir, String projectName) throws IOException {
            LoaderProjectSettings settings = new TestProjectSettings(projectName, dataDir);
            readDistrictHeatingNodeData(dataDir, settings);
        }
    }

    private static final class TestProjectSettings extends LoaderProjectSettings {
        private TestProjectSettings(String projectName, Path dataDir) {
            super(new Builder()
                    .project_name(projectName)
                    .dataPath(dataDir)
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
