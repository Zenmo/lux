package energy.lux.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.AverageGCData;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.loader.datareader.DataReader;
import energy.lux.loader.optionlists.OL_UserNBHAccessType;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Company totals from the neighbourhood file, all the way to the generic companies that share them.
 */
public class NeighbourhoodTotalsTest {

    private static final double TOL = 1e-6;
    private static final double GAS_KWH_PER_M3 = 10.0;

    private static final String HEADER = "neighbourhoodcode,neighbourhoodname,districtcode,neighbourhoodtype,"
            + "total_comp_elec_delivery_kwh_p_yr,total_comp_gas_delivery_m3_p_yr,latitude,longitude,polygon\n";
    // Two squares next to each other: longitude 4-5 and 5-6, latitude 51-52.
    private static final String WEST = "BU00000001,West,WK000000,REGION,1000,50,51.5,4.5,\"Polygon ((4 51, 5 51, 5 52, 4 52, 4 51))\"\n";
    private static final String EAST = "BU00000002,East,WK000000,REGION,3000,,51.5,5.5,\"Polygon ((5 51, 6 51, 6 52, 5 52, 5 51))\"\n";

    @TempDir
    Path dataDir;

    private static final class Reader extends DataReader {
        void readNeighbourhoods(Path dataDir, LoaderProjectSettings project, User user) throws IOException {
            readNeighbourhoodData(dataDir, project, user);
        }
    }

    private static final class Settings extends LoaderProjectSettings {
        private Settings(SettingsBuilder b) {
            super(b);
        }
    }

    private static final class SettingsBuilder
            extends LoaderProjectSettings.LoaderProjectSettingsBuilder<Settings, SettingsBuilder> {
        @Override
        protected SettingsBuilder self() {
            return this;
        }

        @Override
        public Settings build() {
            return new Settings(this);
        }
    }

    private final EnergyModel energyModel = new EnergyModel();

    private RemainingTotalsManager load() throws IOException {
        Files.writeString(dataDir.resolve("Neighbourhoods_Test.csv"), HEADER + WEST + EAST);
        Settings project = new SettingsBuilder().project_name("Test").build();
        User user = User.builder().NBHAccessType(OL_UserNBHAccessType.FULL).build();

        Reader reader = new Reader();
        reader.readNeighbourhoods(dataDir, project, user);

        RemainingTotalsManager totals =
                new RemainingTotalsManager(AverageGCData.builder().gas_kWhpm3(GAS_KWH_PER_M3).build());
        totals.initializeModelTotals(project, user);
        return new GISBuilder().f_createGISRegions(reader.c_neighbourhood_data, totals, energyModel);
    }

    private GridConnection company(double latitude, double longitude) {
        GridConnection gc = energyModel.add_pop_gridConnections();
        gc.energyModel = energyModel;
        gc.p_latitude = latitude;
        gc.p_longitude = longitude;
        return gc;
    }

    @Test
    void aCompanyGetsTheTotalOfTheNeighbourhoodItLiesIn() throws IOException {
        RemainingTotalsManager totals = load();

        assertEquals(1000, totals.getRemainingElectricityDeliveryCompanies_kWh(company(51.5, 4.5)), TOL);
        assertEquals(3000, totals.getRemainingElectricityDeliveryCompanies_kWh(company(51.5, 5.5)), TOL);
        assertEquals(0, totals.getRemainingElectricityDeliveryCompanies_kWh(company(50.0, 4.5)), TOL);
    }

    @Test
    void theTotalIsSharedByFloorSurfaceAfterTheKnownCompaniesAreTakenOut() throws IOException {
        RemainingTotalsManager totals = load();
        GridConnection small = company(51.5, 4.4);
        GridConnection large = company(51.5, 4.6);
        GridConnection east = company(51.5, 5.5);
        totals.adjustRemainingElectricityDeliveryCompanies_kWh(company(51.5, 4.5), -400);
        totals.adjustTotalFloorSurfaceAnonymousCompanies_m2(small, 10);
        totals.adjustTotalFloorSurfaceAnonymousCompanies_m2(large, 20);
        totals.adjustTotalFloorSurfaceAnonymousCompanies_m2(east, 30);
        totals.finalizeRemainingTotalsDistributionCompanies();

        assertEquals(600.0 / 30, totals.getElectricityDeliveryOfAnonymousCompanies_kWhpm2(small), TOL);
        assertEquals(600.0 / 30, totals.getElectricityDeliveryOfAnonymousCompanies_kWhpm2(large), TOL);
        assertEquals(3000.0 / 30, totals.getElectricityDeliveryOfAnonymousCompanies_kWhpm2(east), TOL);
        assertEquals(50.0 / 30, totals.getGasDeliveryOfAnonymousCompanies_m3pm2(small), TOL);
        // An empty cell falls back to the total of the whole model, which is nothing here.
        assertEquals(0, totals.getGasDeliveryOfAnonymousCompanies_m3pm2(east), TOL);
    }
}
