package energy.lux.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.J_AVGC_data;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.energyassets.J_EAStorageHeat;
import energy.lux.engine.gridconnections.GCDistrictHeating;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.loader.datareader.DataReader;
import energy.lux.loader.datarecords.DistrictHeatingStationData;
import energy.lux.loader.gridconnectionbuilders.DistrictHeatingStationBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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
                "capacity_heat_kw", "connection_capacity_heat_kw", "contracted_delivery_capacity_heat_kw",
                "contracted_feed_in_capacity_heat_kw", "storage_power_kw", "storage_capacity_kwh",
                "latitude", "longitude", "polygon");
        String rowWithStorage = "DH1,Station 1,OWN1,T0,H0,CUSTOM,TRUE,,,,,5000,5000,,,750,3000,52.26,6.13,";
        String rowBlankStorage = "DH2,Station 2,OWN1,T0,H0,GAS_BURNER,TRUE,,,,,5000,5000,,,,,52.26,6.13,";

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
        String rowLegacy = "DH3,Station 3,OWN1,T0,H0,GAS_BURNER,TRUE,,,,,5000,5000,,,52.26,6.13,";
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
    void demoWorkbooksContainStorageColumnsAndShiftedComments() throws Exception {
        for (String project : new String[]{"Demo_Woonwijk", "Demo_Bedrijventerrein"}) {
            Path dataDir = resolveDemoDataDir(project);
            Path xlsx = dataDir.resolve("DistrictHeatingStations_" + project + ".xlsx");
            assertTrue(Files.exists(xlsx), "Missing demo workbook: " + xlsx);

            try (XSSFWorkbook wb = new XSSFWorkbook(OPCPackage.open(xlsx.toFile(), PackageAccess.READ))) {
                Sheet sheet = wb.getSheetAt(0);
                Row header = sheet.getRow(0);
                assertEquals(20, header.getLastCellNum());
                assertEquals("contracted_feed_in_capacity_heat_kw", header.getCell(14).getStringCellValue());
                assertEquals("storage_power_kw", header.getCell(15).getStringCellValue());
                assertEquals("storage_capacity_kwh", header.getCell(16).getStringCellValue());
                assertEquals("latitude", header.getCell(17).getStringCellValue());
                assertEquals("longitude", header.getCell(18).getStringCellValue());
                assertEquals("polygon", header.getCell(19).getStringCellValue());

                for (int col = 0; col < 20; col++) {
                    assertNotNull(header.getCell(col).getCellComment(),
                            "Missing header cell comment at col " + col + " in " + xlsx.getFileName());
                }
                assertTrue(header.getCell(19).getCellComment().getString().getString().contains("Polygon"));
            }

            TestDataReader reader = new TestDataReader();
            reader.readStations(dataDir, project);
            assertEquals(0, reader.c_districtHeatingStation_data.size());
        }
    }

    @Test
    void standardHeatingTypesRejectHeatStorageWhenSpecified() {
        for (OL_GridConnectionHeatingType type : new OL_GridConnectionHeatingType[]{
                OL_GridConnectionHeatingType.GAS_BURNER,
                OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP,
                OL_GridConnectionHeatingType.HYDROGENBURNER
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
                .connection_capacity_heat_kw(5000.0)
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
    }

    private static final class TestProjectSettings extends LoaderProjectSettings {
        private TestProjectSettings(String projectName, Path dataDir) {
            super(new Builder().project_name(projectName).dataPath(dataDir));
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
