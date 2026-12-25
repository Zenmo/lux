package energy.lux.engine.dataclasses;

import static org.junit.jupiter.api.Assertions.assertEquals;

import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import java.util.EnumSet;
import org.junit.jupiter.api.Test;

/**
 * The weekend accumulators cover two sevenths of the run, plus two days of margin. Before, 2 / 7 was integer division
 * and they covered only the two days.
 */
class WeekendAccumulatorDurationTest {
    private final TimeParameters timeParameters = new TimeParameters(0.25, 2023, 0.0, 8760.0, 18, 49);
    private final EnumSet<OL_EnergyCarriers> electricity = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
    private final double weekendDuration_h = 2.0 / 7 * timeParameters.getRunDuration_h() + 48;

    @Test
    void weekendAccumulatorsCoverTwoSeventhsOfTheRun() {
        RapidRunData rapidRunData = new RapidRunData(timeParameters, false);
        rapidRunData.assetsMetaData = new AssetsMetaData();
        rapidRunData.initializeAccumulators(electricity, electricity, electricity, EnumSet.noneOf(OL_AssetFlowCategories.class));
        assertWeekendDurations(rapidRunData);

        rapidRunData.resetAccumulators(electricity, electricity, electricity);
        assertWeekendDurations(rapidRunData);
    }

    private void assertWeekendDurations(RapidRunData rapidRunData) {
        assertEquals(weekendDuration_h, rapidRunData.weekendElectricityConsumptionAccumulator_kW.getDuration(), 1e-9);
        assertEquals(weekendDuration_h, rapidRunData.weekendEnergyProductionAccumulator_kW.getDuration(), 1e-9);
        assertEquals(weekendDuration_h, rapidRunData.weekendImportsAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getDuration(), 1e-9);
        assertEquals(weekendDuration_h, rapidRunData.weekendExportsAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getDuration(), 1e-9);
    }
}
