package energy.lux.engine;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import energy.lux.engine.actors.ConnectionOwner;
import energy.lux.engine.dataclasses.J_Address;
import energy.lux.engine.gis.GIS_Building;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.gridconnections.GCUtility;
import org.junit.jupiter.api.Test;

/**
 * The name a connection is shown by: its company name when it has one, otherwise its address.
 */
public class ConnectionNameTest {

    private static GCUtility company(String id) {
        GCUtility company = new GCUtility();
        company.p_gridConnectionID = id;
        // A company from the buildings sheet is its own owner, under the same id.
        company.p_ownerID = id;
        company.p_owner = new ConnectionOwner();
        company.p_address = new J_Address("rijksstraatweg", 52, "b", "bis", "3316 eh", "dordrecht");
        return company;
    }

    @Test
    void aCompanyWithoutANameIsKnownByItsStreetAndHouseNumber() {
        assertEquals("Rijksstraatweg 52 b bis", company("addressuid.1").getDisplayName());
    }

    @Test
    void aNameGivenInTheDataWinsOverTheAddress() {
        GCUtility company = company("addressuid.1");
        company.p_annotation = "Bakkerij Jansen";

        assertEquals("Bakkerij Jansen", company.getDisplayName());
    }

    @Test
    void aSurveyedCompanyIsKnownByItsOwnName() {
        GCUtility company = company("1122");
        company.p_ownerID = "Demo bedrijf D";
        company.p_owner.p_detailedCompany = true;

        assertEquals("Demo bedrijf D", company.getDisplayName());
    }

    @Test
    void anOwnerThatIsNotASurveyedCompanyIsNotUsedAsAName() {
        GCUtility company = company("addressuid.1");
        company.p_ownerID = "Woonhuis12";

        assertEquals("Rijksstraatweg 52 b bis", company.getDisplayName());
    }

    @Test
    void anAssetWithoutAnAddressIsKnownByTheNameOfItsOwnShape() {
        GCEnergyProduction solarpark = new GCEnergyProduction();
        solarpark.p_gridConnectionID = "Custom_Solarfarm_1";
        GIS_Object area = new GIS_Object();
        area.p_annotation = "Zonnepark 1";
        solarpark.c_connectedGISObjects.add(area);

        assertEquals("Zonnepark 1", solarpark.getDisplayName());
    }

    @Test
    void aBuildingsNameIsNotTheNameOfEveryConnectionInIt() {
        GCUtility company = company("addressuid.1");
        company.p_address = null;
        GIS_Building building = new GIS_Building();
        building.p_annotation = "Demo bedrijf D";
        company.c_connectedGISObjects.add(building);

        assertEquals("addressuid.1", company.getDisplayName());
    }

    @Test
    void theIdIsTheLastResort() {
        GCUtility company = company("addressuid.1");
        company.p_address = new J_Address();

        assertEquals("addressuid.1", company.getDisplayName());
    }

    @Test
    void theFullAddressStillAddsPostalCodeAndCity() {
        J_Address address = new J_Address("rijksstraatweg", 52, "b", null, "3316 eh", "dordrecht");

        assertEquals("Rijksstraatweg 52 b", address.getStreetAddress());
        assertEquals("Rijksstraatweg 52 b, 3316EH Dordrecht", address.getAddress());
    }

    @Test
    void anAddressWithoutAStreetHasNoShortForm() {
        J_Address address = new J_Address(null, 52, null, null, "3316 eh", "dordrecht");

        assertNull(address.getStreetAddress());
        assertEquals("Onbekend adres", address.getAddress());
    }
}
