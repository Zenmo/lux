package energy.lux.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import energy.lux.engine.dataclasses.TimeVariables;
import energy.lux.engine.optionlists.OL_ProfileUnits;
import org.junit.jupiter.api.Test;

/** A scenario switches the model to the electricity price of its year by copying that price into the model's price. */
class ElectricityPriceProfileTest {

    private static EnergyModel modelWithPrices() {
        EnergyModel em = new EnergyModel();
        em.timeVariables = new TimeVariables();
        em.electricityPricePerScenarioYear_eurpMWh.put(2025, new ProfilePointer("day_ahead_price_2025_eurpMWh", new double[] {10, 20, 30, 40}, 1.0, 0.0, OL_ProfileUnits.PRICE_EURPMWH));
        em.electricityPricePerScenarioYear_eurpMWh.put(2050, new ProfilePointer("day_ahead_price_2050_eurpMWh", new double[] {1, 2, 3, 4}, 1.0, 0.0, OL_ProfileUnits.PRICE_EURPMWH));
        em.dayAheadElectricityPricingProfilePointer_eurpMWh = new ProfilePointer("epex_price_eurpMWh", new double[] {10, 20, 30, 40}, 1.0, 0.0, OL_ProfileUnits.PRICE_EURPMWH);
        em.addProfile(em.dayAheadElectricityPricingProfilePointer_eurpMWh);
        em.electricityPriceScenarioYear = 2025;
        return em;
    }

    @Test
    void scenarioYearPriceReplacesTheValuesOfTheModelPrice() {
        EnergyModel em = modelWithPrices();
        ProfilePointer modelPrice = em.dayAheadElectricityPricingProfilePointer_eurpMWh;

        em.setElectricityPriceScenarioYear(2050);

        // Same object (forecasters and management classes hold it), new values.
        assertEquals(modelPrice, em.dayAheadElectricityPricingProfilePointer_eurpMWh);
        assertArrayEquals(new double[] {1, 2, 3, 4}, modelPrice.getAllValues());
        assertEquals(3.0, modelPrice.getValue(2.5));
        assertEquals(2050, em.electricityPriceScenarioYear);
    }

    @Test
    void yearWithoutPriceIsRefused() {
        EnergyModel em = modelWithPrices();
        assertThrows(IllegalArgumentException.class, () -> em.setElectricityPriceScenarioYear(2040));
        assertArrayEquals(new double[] {10, 20, 30, 40}, em.dayAheadElectricityPricingProfilePointer_eurpMWh.getAllValues());
        assertEquals(2025, em.electricityPriceScenarioYear);
    }

    @Test
    void profileWithAnotherResolutionIsRefused() {
        ProfilePointer hourly = new ProfilePointer("a", new double[] {1, 2}, 1.0, 0.0, OL_ProfileUnits.PRICE_EURPMWH);
        ProfilePointer quarterHourly = new ProfilePointer("b", new double[] {1, 2}, 0.25, 0.0, OL_ProfileUnits.PRICE_EURPMWH);
        assertThrows(IllegalArgumentException.class, () -> hourly.copyValuesFrom(quarterHourly));
    }
}
