package energy.lux.LUX_Demo_Model.region;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.TotalsPeriodTotal;
import energy.lux.dto.TotalsSplit;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.loader.Loader;
import energy.lux.uiservices.charts.TotalsChart;
import org.junit.jupiter.api.Test;

/**
 * The Warmte bars of Totalen add up: what the heat is used for equals where it comes from, in every
 * neighbourhood of the region and in every period. Neighbourhoods mix gas, heat pumps that take heat from the
 * air, heat pumps that take it from the heat network, and delivery sets on the heat network.
 */
public class HeatTotalsResultsTest {
    /** Parts under 1 kWh are left out of a bar, so a side can miss a few of them. */
    private static final double CUT_OFF_MARGIN_MWh = 0.01;

    @Test
    void heatUseEqualsItsSourcesInEveryNeighbourhoodAndPeriod() {
        EnergyModel energyModel = Loader.builder()
            .project(ProjectSettingsBuilder.getProjectSettings())
            .user(UserBuilder.getUser())
            .db(new DataReaderRegion())
            .build()
            .loadAndBuild();
        energyModel.f_runRapidSimulation();

        int checked = 0;
        for (GridConnection gridConnection : energyModel.c_gridConnections) {
            J_RapidRunData data = gridConnection.v_rapidRunData;
            if (!(gridConnection instanceof GCNeighborhood)
                    || data == null
                    || !data.activeEnergyCarriers.contains(OL_EnergyCarriers.HEAT)) {
                continue;
            }
            for (TotalsPeriodTotal total : TotalsChart.of(data, energyModel.p_timeParameters, false).getPeriodTotals()) {
                if (total.getSplit() != TotalsSplit.HEAT) {
                    continue;
                }
                assertEquals(
                        total.getSides()[0].getTotal_MWh(),
                        total.getSides()[1].getTotal_MWh(),
                        CUT_OFF_MARGIN_MWh,
                        gridConnection.p_gridConnectionID + " " + total.getPeriod()
                );
                checked++;
            }
        }
        assertTrue(checked > 100, "neighbourhoods with heat checked: " + checked);
    }
}
