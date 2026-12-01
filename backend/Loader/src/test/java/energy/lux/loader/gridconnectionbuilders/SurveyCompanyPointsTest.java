package energy.lux.loader.gridconnectionbuilders;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.zenmo.bag.Pand;
import com.zenmo.zummon.companysurvey.Survey;
import com.zenmo.zummon.companysurvey.SurveyKt;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.J_AVGC_data;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.loader.EnergyAssetCreator;
import energy.lux.loader.GISBuilder;
import energy.lux.loader.LoaderProjectSettings;
import energy.lux.loader.RemainingTotalsManager;
import energy.lux.loader.User;
import energy.lux.loader.datareader.DataReader;
import energy.lux.loader.datarecords.BuildingData;
import energy.lux.loader.temporary.LoaderRandom;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.geotools.geometry.jts.ReferencedEnvelope;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Polygon;

/**
 * A survey company takes its grid point and its heat point from its buildings: for each of the two, the first
 * building that has one decides. A building without points, like one that only the building service knows,
 * never takes away the points that the company's other buildings have in the data.
 */
public class SurveyCompanyPointsTest {

    private static final String IN_DATA_1 = "0000100000000001";
    private static final String IN_DATA_2 = "0000100000000002";
    private static final String IN_DATA_3 = "0000100000000003";
    private static final String SERVICE_ONLY = "0000100000000009";

    private static final Polygon FOOTPRINT = new GeometryFactory().createPolygon(new Coordinate[] {
            new Coordinate(5.0, 51.0),
            new Coordinate(5.0001, 51.0),
            new Coordinate(5.0001, 51.0001),
            new Coordinate(5.0, 51.0)});

    @Test
    void aBuildingFromTheBuildingServiceThatComesLastKeepsThePointsFromTheData() {
        DataReader db = new DataReader();
        db.c_companyBuilding_data.add(buildingInData(IN_DATA_1, "T32", "H1"));
        db.c_companyBuilding_data.add(buildingInData(IN_DATA_2, "T32", "H1"));

        GCUtility company = buildSurveyCompany(db, IN_DATA_1, IN_DATA_2, SERVICE_ONLY);

        assertEquals(List.of(IN_DATA_1, IN_DATA_2, SERVICE_ONLY), buildingIds(company));
        assertEquals("T32", company.p_parentNodeElectricID);
        assertEquals("H1", company.v_scenarioMetaData.heatNodeID);
    }

    @Test
    void whenTheBuildingsAreOnDifferentPointsTheFirstBuildingWithAPointDecides() {
        DataReader db = new DataReader();
        db.c_companyBuilding_data.add(buildingInData(IN_DATA_1, "T32", null));
        db.c_companyBuilding_data.add(buildingInData(IN_DATA_2, "T33", "H2"));
        db.c_companyBuilding_data.add(buildingInData(IN_DATA_3, "T34", "H3"));

        GCUtility company = buildSurveyCompany(db, SERVICE_ONLY, IN_DATA_1, IN_DATA_2, IN_DATA_3);

        assertEquals(List.of(SERVICE_ONLY, IN_DATA_1, IN_DATA_2, IN_DATA_3), buildingIds(company));
        assertEquals("T32", company.p_parentNodeElectricID, "the first building with a grid point");
        assertEquals("H2", company.v_scenarioMetaData.heatNodeID, "the first building with a heat point");
    }

    /** Makes the one survey company whose survey lists these buildings, in this order. */
    private static GCUtility buildSurveyCompany(DataReader db, String... buildingIds) {
        EnergyModel energyModel = new EnergyModel();
        new TestCompanyBuilder(survey(buildingIds)).f_createSurveyCompanies_Zorm(
                energyModel, db, new GISBuilder(), null, null, User.builder().build(),
                new SettingsBuilder().project_name("Test").build(), null, Set.of("T32", "T33", "T34"), null);

        assertEquals(1, energyModel.UtilityConnections.size());
        return energyModel.UtilityConnections.get(0);
    }

    private static Survey survey(String... buildingIds) {
        String ids = Arrays.stream(buildingIds).map(id -> "\"" + id + "\"").collect(Collectors.joining(", "));
        return SurveyKt.surveyFromJson("""
                {
                  "id": "00000000-0000-0000-0000-000000000001",
                  "createdAt": "2026-01-01T00:00:00Z",
                  "zenmoProject": "Test",
                  "companyName": "Survey company",
                  "personName": "",
                  "addresses": [{
                    "id": "00000000-0000-0000-0000-000000000002",
                    "street": "Teststraat",
                    "houseNumber": 8,
                    "postalCode": "1234 AB",
                    "city": "Testdorp",
                    "gridConnections": [{
                      "id": "00000000-0000-0000-0000-000000000003",
                      "sequence": 1,
                      "electricity": {"hasConnection": true},
                      "pandIds": [%s]
                    }]
                  }]
                }
                """.formatted(ids));
    }

    /** A building in the project's buildings file, on these points. */
    private static BuildingData buildingInData(String buildingId, String gridPoint, String heatPoint) {
        return BuildingData.builder()
                .building_id(buildingId)
                .address_floor_surface_m2(100.0)
                .polygon(FOOTPRINT.toString())
                .gridnode_id(gridPoint)
                .heatnode_id(heatPoint)
                .build();
    }

    private static List<String> buildingIds(GridConnection company) {
        return company.c_connectedGISObjects.stream().map(building -> building.p_id).toList();
    }

    /** Reads the survey from the test, and has a building service that knows only the building missing from the data. */
    private static final class TestCompanyBuilder extends ZormCompanyBuilder {
        private final Survey survey;

        private TestCompanyBuilder(Survey survey) {
            this.survey = survey;
        }

        @Override
        protected List<Survey> getSurveys(LoaderProjectSettings project, User user) {
            return List.of(survey);
        }

        @Override
        protected void f_loadBagBuildings(DataReader db, List<Survey> surveys) {
            db.map_buildingData_Vallum = Map.of(SERVICE_ONLY, new Pand(SERVICE_ONLY, "pand." + SERVICE_ONLY, 1990,
                    "Pand in gebruik", List.of(), 1, new ReferencedEnvelope(FOOTPRINT.getEnvelopeInternal(), null), FOOTPRINT));
        }

        @Override
        protected void f_iEASurveyCompanies_Zorm(GridConnection companyGC, com.zenmo.zummon.companysurvey.GridConnection gridConnection,
                EnergyModel energyModel, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgc_data, LoaderProjectSettings project,
                RemainingTotalsManager p_remainingTotals, LoaderRandom random) {
            // The company's energy assets play no part in its points.
        }
    }

    private static final class Settings extends LoaderProjectSettings {
        private Settings(SettingsBuilder b) {
            super(b);
        }
    }

    private static final class SettingsBuilder extends LoaderProjectSettings.LoaderProjectSettingsBuilder<Settings, SettingsBuilder> {
        @Override
        protected SettingsBuilder self() {
            return this;
        }

        @Override
        public Settings build() {
            return new Settings(this);
        }
    }
}
