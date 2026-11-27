package energy.lux.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.optionlists.OL_ProfileUnits;
import org.junit.jupiter.api.Test;

/** A scenario switches the model's electricity price by copying another price profile into it. */
class ElectricityPriceProfileTest {

    private static EnergyModel modelWithPrices() {
        EnergyModel em = new EnergyModel();
        em.p_timeVariables = new J_TimeVariables();
        em.pp_dayAheadElectricityPricing_eurpMWh = new J_ProfilePointer("epex_price_eurpMWh", new double[] {10, 20, 30, 40}, 1.0, 0.0, OL_ProfileUnits.PRICE_EURPMWH);
        em.f_addProfile(em.pp_dayAheadElectricityPricing_eurpMWh);
        em.f_addProfile(new J_ProfilePointer("day_ahead_price_nbnl_km_2050_eur_p_mwh", new double[] {1, 2, 3, 4}, 1.0, 0.0, OL_ProfileUnits.PRICE_EURPMWH));
        em.f_addProfile(new J_ProfilePointer("default_house_electricity_demand_fr", new double[] {0.25, 0.25, 0.25, 0.25}, 1.0, 0.0, OL_ProfileUnits.YEARLYTOTALFRACTION));
        return em;
    }

    @Test
    void scenarioPriceReplacesTheValuesOfTheModelPrice() {
        EnergyModel em = modelWithPrices();
        J_ProfilePointer modelPrice = em.pp_dayAheadElectricityPricing_eurpMWh;

        em.f_setElectricityPriceProfile("day_ahead_price_nbnl_km_2050_eur_p_mwh");

        // Same object (forecasters and management classes hold it), new values.
        assertEquals(modelPrice, em.pp_dayAheadElectricityPricing_eurpMWh);
        assertArrayEquals(new double[] {1, 2, 3, 4}, modelPrice.getAllValues());
        assertEquals(3.0, modelPrice.getValue(2.5));
    }

    @Test
    void unknownOrNonPriceProfileIsRefused() {
        EnergyModel em = modelWithPrices();
        assertThrows(IllegalArgumentException.class, () -> em.f_setElectricityPriceProfile("day_ahead_price_unknown"));
        assertThrows(IllegalArgumentException.class, () -> em.f_setElectricityPriceProfile("default_house_electricity_demand_fr"));
        assertArrayEquals(new double[] {10, 20, 30, 40}, em.pp_dayAheadElectricityPricing_eurpMWh.getAllValues());
    }

    @Test
    void profileWithAnotherResolutionIsRefused() {
        J_ProfilePointer hourly = new J_ProfilePointer("a", new double[] {1, 2}, 1.0, 0.0, OL_ProfileUnits.PRICE_EURPMWH);
        J_ProfilePointer quarterHourly = new J_ProfilePointer("b", new double[] {1, 2}, 0.25, 0.0, OL_ProfileUnits.PRICE_EURPMWH);
        assertThrows(IllegalArgumentException.class, () -> hourly.copyValuesFrom(quarterHourly));
    }
}
