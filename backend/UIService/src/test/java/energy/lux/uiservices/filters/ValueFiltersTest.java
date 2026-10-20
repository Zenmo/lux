package energy.lux.uiservices.filters;

import static org.junit.jupiter.api.Assertions.assertEquals;

import energy.lux.dto.ValueFilter;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.gridconnections.GridConnection;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The connection filters on a figure of the year that was run.
 */
public class ValueFiltersTest {

    private static void connection(
            EnergyModel energyModel,
            String id,
            double consumed_MWh,
            double peak_kW,
            double import_MWh,
            double export_MWh
    ) {
        GridConnection gridConnection = energyModel.add_pop_gridConnections();
        gridConnection.p_gridConnectionID = id;
        gridConnection.v_isActive = true;
        gridConnection.v_rapidRunData = new J_RapidRunData(new J_TimeParameters(1.0, 2023, 0.0, 168.0, 26, 2), false) {
            @Override
            public double getTotalElectricityConsumed_MWh() {
                return consumed_MWh;
            }

            @Override
            public double getPeakDelivery_kW() {
                return peak_kW;
            }

            @Override
            public double getTotalEnergyImport_MWh() {
                return import_MWh;
            }

            @Override
            public double getTotalEnergyExport_MWh() {
                return export_MWh;
            }
        };
        energyModel.c_gridConnections.add(gridConnection);
    }

    private static EnergyModel area() {
        EnergyModel energyModel = new EnergyModel();
        connection(energyModel, "SMALL", 4.0, 3.0, 4.0, 1.0);
        connection(energyModel, "LARGE", 400.0, 300.0, 50.0, 80.0);
        connection(energyModel, "EDGE", 100.0, 250.0, 10.0, 10.0);
        return energyModel;
    }

    @Test
    void useAboveANumberIncludesTheNumberItself() {
        assertEquals(List.of("LARGE", "EDGE"), ValueFilters.matchingIds(area(), ValueFilter.CONSUMPTION_ABOVE, 100.0));
    }

    @Test
    void peakAboveANumber() {
        assertEquals(List.of("LARGE"), ValueFilters.matchingIds(area(), ValueFilter.PEAK_ABOVE, 260.0));
    }

    @Test
    void aNetExporterFeedsInMoreThanItTakes() {
        assertEquals(List.of("LARGE"), ValueFilters.matchingIds(area(), ValueFilter.NET_EXPORTER, 0.0));
    }
}
