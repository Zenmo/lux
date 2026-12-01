package energy.lux.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.optionlists.OL_ProfileUnits;
import org.junit.jupiter.api.Test;

/** A scenario switches the model to the electricity price of its year by copying that price into the model's price. */
class ElectricityPriceProfileTest {

    private static EnergyModel modelWithPrices() {
        EnergyModel em = new EnergyModel();
        em.p_timeVariables = new J_TimeVariables();
        em.p_weatherYear = 2012;
        em.c_electricityPricePerScenarioYear_eurpMWh.put(2025, new J_ProfilePointer("day_ahead_price_2025_eurpMWh", new double[] {10, 20, 30, 40}, 1.0, 0.0, OL_ProfileUnits.PRICE_EURPMWH));
        em.c_electricityPricePerScenarioYear_eurpMWh.put(2050, new J_ProfilePointer("day_ahead_price_2050_eurpMWh", new double[] {1, 2, 3, 4}, 1.0, 0.0, OL_ProfileUnits.PRICE_EURPMWH));
        em.pp_dayAheadElectricityPricing_eurpMWh = new J_ProfilePointer("epex_price_eurpMWh", new double[] {10, 20, 30, 40}, 1.0, 0.0, OL_ProfileUnits.PRICE_EURPMWH);
        em.f_addProfile(em.pp_dayAheadElectricityPricing_eurpMWh);
        em.v_electricityPriceScenarioYear = 2025;
        return em;
    }

    @Test
    void scenarioYearPriceReplacesTheValuesOfTheModelPrice() {
        EnergyModel em = modelWithPrices();
        J_ProfilePointer modelPrice = em.pp_dayAheadElectricityPricing_eurpMWh;

        em.f_setElectricityPriceScenarioYear(2050);

        // Same object (forecasters and management classes hold it), new values.
        assertEquals(modelPrice, em.pp_dayAheadElectricityPricing_eurpMWh);
        assertArrayEquals(new double[] {1, 2, 3, 4}, modelPrice.getAllValues());
        assertEquals(3.0, modelPrice.getValue(2.5));
        assertEquals(2050, em.v_electricityPriceScenarioYear);
    }

    @Test
    void yearWithoutPriceIsRefused() {
        EnergyModel em = modelWithPrices();
        assertThrows(IllegalArgumentException.class, () -> em.f_setElectricityPriceScenarioYear(2040));
        assertArrayEquals(new double[] {10, 20, 30, 40}, em.pp_dayAheadElectricityPricing_eurpMWh.getAllValues());
        assertEquals(2025, em.v_electricityPriceScenarioYear);
    }

    @Test
    void profileWithAnotherResolutionIsRefused() {
        J_ProfilePointer hourly = new J_ProfilePointer("a", new double[] {1, 2}, 1.0, 0.0, OL_ProfileUnits.PRICE_EURPMWH);
        J_ProfilePointer quarterHourly = new J_ProfilePointer("b", new double[] {1, 2}, 0.25, 0.0, OL_ProfileUnits.PRICE_EURPMWH);
        assertThrows(IllegalArgumentException.class, () -> hourly.copyValuesFrom(quarterHourly));
    }
}
