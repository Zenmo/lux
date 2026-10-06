package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.ResultsGridConnectionDto;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.gis.GIS_Building;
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
        GCUtility company = em.UtilityConnections.stream()
                .filter(gc -> gc.p_owner != null && gc.p_owner.p_detailedCompany)
                .findFirst()
                .orElseThrow(() -> new AssertionError("the demo needs a surveyed company"));

        // The survey gives the connection a number as id and the company its name, such as "Demo bedrijf D".
        assertEquals(company.p_ownerID, company.getDisplayName());
        assertNotEquals(company.p_gridConnectionID, company.getDisplayName());
    }

    @Test
    void aCompanyFromTheBuildingsSheetIsShownByItsStreetAndHouseNumber() {
        GCUtility company = em.UtilityConnections.stream()
                .filter(gc -> gc.p_owner != null && !gc.p_owner.p_detailedCompany)
                .filter(gc -> gc.p_address != null && gc.p_address.getHouseNumber() != null
                        && gc.p_address.getCity() != null)
                .findFirst()
                .orElseThrow(() -> new AssertionError("the demo needs a company with a full address"));

        String name = company.getDisplayName();

        assertTrue(name.startsWith(company.p_address.getStreetName() + " " + company.p_address.getHouseNumber()),
                name);
        assertNotEquals(company.p_address.getAddress(), name, "the name leaves the postal code and city out");
    }

    @Test
    void noConnectionInABuildingIsShownByItsId() {
        for (GIS_Building building : em.pop_GIS_Buildings) {
            for (GridConnection gc : building.c_containedGridConnections) {
                String name = gc.getDisplayName();
                assertNotNull(name, gc.p_gridConnectionID);
                assertFalse(name.isBlank(), gc.p_gridConnectionID);
                assertFalse(name.equals(gc.p_gridConnectionID),
                        "connection " + gc.p_gridConnectionID + " has neither a company name nor an address");
            }
        }
    }

    @Test
    void theRowTheInterfaceReadsCarriesThatName() {
        ResultsBuilder builder = new ResultsBuilder();
        for (GridConnection gc : em.c_gridConnections) {
            ResultsGridConnectionDto row = builder.gridConnectionDto(gc);
            assertEquals(gc.getDisplayName(), row.getName(), gc.p_gridConnectionID);
        }
    }
}
