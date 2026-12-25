package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.GridConnectionSummary;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.gis.GISBuilding;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.mapper.ResultsBuilder;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The names the interface shows for connections, on the real business park.
 *
 * <p>A connection is shown by its company name when it has one and by its address otherwise, never by its
 * id. The rule itself has its own test in the engine; this one checks that the loaded data really gives every
 * connection in a building something to be called.
 *
 * <p>One model load for the class, no run; nothing here changes the model.
 */
public class ConnectionNamesTest {

    private static EnergyModel em;

    @BeforeAll
    static void loadBusinesspark() {
        SurveyProvider.assertFixture();
        em = Loader.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .user(User.builder().build())
                .db(new DataReaderBusinesspark())
                .zormCompanyBuilder(new ZormCompanyBuilderBusinesspark())
                .build()
                .loadAndBuild();
    }

    @Test
    void aSurveyedCompanyIsShownByItsCompanyName() {
        GCUtility company = em.utilityConnections.stream()
                .filter(gc -> gc.owner != null && gc.owner.detailedCompany)
                .findFirst()
                .orElseThrow(() -> new AssertionError("the demo needs a surveyed company"));

        // The survey gives the connection a number as id and the company its name, such as "Demo bedrijf D".
        assertEquals(company.ownerID, company.getDisplayName());
        assertNotEquals(company.gridConnectionID, company.getDisplayName());
    }

    @Test
    void aCompanyFromTheBuildingsSheetIsShownByItsStreetAndHouseNumber() {
        GCUtility company = em.utilityConnections.stream()
                .filter(gc -> gc.owner != null && !gc.owner.detailedCompany)
                .filter(gc -> gc.address != null && gc.address.getHouseNumber() != null
                        && gc.address.getCity() != null)
                .findFirst()
                .orElseThrow(() -> new AssertionError("the demo needs a company with a full address"));

        String name = company.getDisplayName();

        assertTrue(name.startsWith(company.address.getStreetName() + " " + company.address.getHouseNumber()),
                name);
        assertNotEquals(company.address.getAddress(), name, "the name leaves the postal code and city out");
    }

    @Test
    void noConnectionInABuildingIsShownByItsId() {
        for (GISBuilding building : em.gisBuildings) {
            for (GridConnection gc : building.containedGridConnections) {
                String name = gc.getDisplayName();
                assertNotNull(name, gc.gridConnectionID);
                assertFalse(name.isBlank(), gc.gridConnectionID);
                assertFalse(name.equals(gc.gridConnectionID),
                        "connection " + gc.gridConnectionID + " has neither a company name nor an address");
            }
        }
    }

    @Test
    void theRowTheInterfaceReadsCarriesThatName() {
        ResultsBuilder builder = new ResultsBuilder();
        for (GridConnection gc : em.gridConnections) {
            GridConnectionSummary row = builder.gridConnectionSummary(gc);
            assertEquals(gc.getDisplayName(), row.getName(), gc.gridConnectionID);
        }
    }
}
