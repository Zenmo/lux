package energy.lux.LUX_Demo_Model.woonwijk;

import static org.junit.jupiter.api.Assertions.assertEquals;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.optionlists.OL_VehicleType;
import energy.lux.loader.Loader;
import energy.lux.uiservices.inputs.CompanyInputsFactory;
import energy.lux.uiservices.inputs.InputCatalog;
import energy.lux.uiservices.inputs.InputCatalogFactory;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Lowering a company fuel slider converts vehicles to another fuel; it does not remove them (#382).
 *
 * <p>The residential demo starts with no company vehicles, so the cars are added the way a user would: on a
 * company dashboard.
 */
public class VehicleMixConversionTest {

    @Test
    void loweringTheFossilCarSliderTurnsTheCarsElectric() {
        EnergyModel em = Loader.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .user(UserBuilder.getUser())
                .db(new DataReaderWoonwijk())
                .build()
                .loadAndBuild();
        InputCatalog catalog = InputCatalogFactory.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .build()
                .createInputCatalog(em);

        GCUtility company = em.UtilityConnections.stream().filter(gc -> gc.v_isActive).findFirst().orElseThrow();
        new CompanyInputsFactory().create().applyValue(em, "sl_petroleumFuelCarsCompany", 10, company);
        assertEquals(10, countCars(company));
        assertEquals(100.0, catalog.currentValues(em, null).get("company_cars_petroleum_pct"), 0.5);

        catalog.applyValue(em, "company_cars_petroleum_pct", 0, null);

        Map<String, Double> values = catalog.currentValues(em, null);
        assertEquals(10, countCars(company), "the cars are converted, not removed");
        assertEquals(0.0, values.get("company_cars_petroleum_pct"), 0.5);
        assertEquals(100.0, values.get("company_cars_electric_pct"), 0.5);

        catalog.applyValue(em, "company_cars_electric_pct", 0, null);

        values = catalog.currentValues(em, null);
        assertEquals(10, countCars(company), "and back again, still without removing any");
        assertEquals(0.0, values.get("company_cars_electric_pct"), 0.5);
        assertEquals(100.0, values.get("company_cars_petroleum_pct"), 0.5);
    }

    private static long countCars(GCUtility company) {
        return company.c_vehicleAssets.stream().filter(v -> v.getVehicleType() == OL_VehicleType.CAR).count();
    }
}
