package energy.lux.uiservices.filters;

import energy.lux.dto.ValueFilter;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.RapidRunData;
import energy.lux.engine.gridconnections.GridConnection;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * The connection filters on a figure of the year that was run: yearly use above a number, peak above a
 * number, and feeding in more than taking. A connection without year results counts as zero.
 */
public final class ValueFilters {

    private ValueFilters() {
    }

    /**
     * The ids of the connections that are switched on and pass the filter. The number is ignored by the
     * filter that has none.
     */
    public static List<String> matchingIds(EnergyModel energyModel, ValueFilter filter, double threshold) {
        List<String> ids = new ArrayList<>();
        for (GridConnection gridConnection : energyModel.c_gridConnections) {
            if (matches(gridConnection.getRapidRunData(), filter, threshold)) {
                ids.add(gridConnection.p_gridConnectionID);
            }
        }
        return ids;
    }

    private static boolean matches(RapidRunData yearResults, ValueFilter filter, double threshold) {
        return switch (filter) {
            case CONSUMPTION_ABOVE -> figureOf(yearResults, RapidRunData::getTotalElectricityConsumed_MWh) >= threshold;
            case PEAK_ABOVE -> figureOf(yearResults, RapidRunData::getPeakDelivery_kW) >= threshold;
            case NET_EXPORTER -> figureOf(yearResults, RapidRunData::getTotalEnergyExport_MWh)
                    > figureOf(yearResults, RapidRunData::getTotalEnergyImport_MWh);
        };
    }

    private static double figureOf(RapidRunData yearResults, ToDoubleFunction<RapidRunData> figure) {
        if (yearResults == null) {
            return 0.0;
        }
        double value = figure.applyAsDouble(yearResults);
        return Double.isFinite(value) ? value : 0.0;
    }
}
