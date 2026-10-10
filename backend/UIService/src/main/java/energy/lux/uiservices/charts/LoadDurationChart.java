package energy.lux.uiservices.charts;

import com.anylogic.engine.analysis.DataSet;
import energy.lux.dto.DurationCurveKind;
import energy.lux.dto.LoadCurveDto;
import energy.lux.dto.LoadDurationPeriod;
import energy.lux.dto.LoadPeriodDto;
import energy.lux.dto.NetLoadDto;
import energy.lux.engine.GridNode;
import energy.lux.engine.J_LoadDurationCurves;
import energy.lux.engine.dataclasses.J_ConnectionMetaData;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.datastructures.ZeroAccumulator;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import java.util.ArrayList;
import java.util.List;

/**
 * The numbers of the load duration chart: the net load of a year sorted from the highest offtake to the
 * highest feed-in, for the whole year and split by season, by day and night and by weekdays and weekend.
 * With each curve come its peaks, and with each period how much of the limits is used and for how long
 * the load is over them. Worked out on every request, nothing is kept.
 */
public final class LoadDurationChart {
    /**
     * A curve is thinned to this many points before it is sent. Its two ends, the peaks, are always kept.
     */
    private static final int MAX_POINTS_PER_CURVE = 2000;

    private LoadDurationChart() {
    }

    /**
     * The chart of a scope with year results of its own: the area, a connection or a group of connections.
     * The limits are the contracted capacities.
     */
    public static NetLoadDto of(J_RapidRunData rapidRunData, double timeStep_h) {
        J_ConnectionMetaData connection = rapidRunData.connectionMetaData;
        var flexPotential = rapidRunData.getFlexPotential();
        return chartOf(
                rapidRunData.getLoadDurationCurves(),
                timeStep_h,
                connection == null ? null : finiteOrNull(connection.getContractedDeliveryCapacity_kW()),
                connection == null ? null : finiteOrNull(connection.getContractedFeedinCapacity_kW()),
                connection == null ? null : connection.getContractedDeliveryCapacityKnown(),
                connection == null ? null : connection.getContractedFeedinCapacityKnown(),
                finiteOrNull(rapidRunData.getPeakDelivery_kW()),
                finiteOrNull(rapidRunData.getPeakFeedin_kW()),
                finiteOrNull(flexPotential.getFirst()),
                finiteOrNull(flexPotential.getSecond()),
                null
        );
    }

    /**
     * The chart of a grid node, from the node's own balance. Both limits are the capacity of the node, which
     * comes from the grid data and is never an estimate. Null as long as no year has been run. A grid node is
     * for electricity or for heat; any other carrier is refused.
     */
    public static NetLoadDto ofGridNode(GridNode gridNode, J_TimeParameters timeParameters) {
        ZeroAccumulator balance = balanceOf(gridNode);
        if (balance == null) {
            return null;
        }
        Double capacity_kW = finiteOrNull(gridNode.p_capacity_kW);
        return chartOf(
                new J_LoadDurationCurves(balance.getTimeSeries_kW(), timeParameters),
                timeParameters.getTimeStep_h(),
                capacity_kW,
                capacity_kW,
                true,
                true,
                finiteOrNull(Math.max(0, balance.getMaxPower_kW())),
                finiteOrNull(Math.max(0, -balance.getMinPower_kW())),
                null,
                null,
                capacity_kW
        );
    }

    /**
     * The curves of a grid node on their own: the capacity of the node is passed along, but nothing is measured
     * against it. Null as long as no year has been run, and any other carrier than electricity or heat is
     * refused.
     */
    public static NetLoadDto ofGridNodeWithoutLimits(GridNode gridNode, J_TimeParameters timeParameters) {
        ZeroAccumulator balance = balanceOf(gridNode);
        if (balance == null) {
            return null;
        }
        return chartOf(
                new J_LoadDurationCurves(balance.getTimeSeries_kW(), timeParameters),
                timeParameters.getTimeStep_h(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                finiteOrNull(gridNode.p_capacity_kW)
        );
    }

    /**
     * The four periods of the chart, each with the curves it shows in the order they are drawn.
     */
    private static NetLoadDto chartOf(
            J_LoadDurationCurves curves,
            double timeStep_h,
            Double deliveryLimit_kW,
            Double feedinLimit_kW,
            Boolean deliveryLimitKnown,
            Boolean feedinLimitKnown,
            Double peakDelivery_kW,
            Double peakFeedin_kW,
            Double growthFactor_fr,
            Double requiredBatteryCapacity_kWh,
            Double capacity_kW
    ) {
        List<LoadPeriodDto> periods = List.of(
                periodOf(
                        LoadDurationPeriod.YEAR, timeStep_h, deliveryLimit_kW, feedinLimit_kW,
                        new SortedCurve(DurationCurveKind.TOTAL, curves.loadDuractionCurveTotal_kW)
                ),
                periodOf(
                        LoadDurationPeriod.SEASON, timeStep_h, deliveryLimit_kW, feedinLimit_kW,
                        sortedCurveOf(DurationCurveKind.SUMMER, curves.ds_loadDurationCurveSummer_kW),
                        sortedCurveOf(DurationCurveKind.WINTER, curves.ds_loadDurationCurveWinter_kW)
                ),
                periodOf(
                        LoadDurationPeriod.DAY_NIGHT, timeStep_h, deliveryLimit_kW, feedinLimit_kW,
                        sortedCurveOf(DurationCurveKind.DAYTIME, curves.ds_loadDurationCurveDaytime_kW),
                        sortedCurveOf(DurationCurveKind.NIGHTTIME, curves.ds_loadDurationCurveNighttime_kW)
                ),
                periodOf(
                        LoadDurationPeriod.WEEK_WEEKEND, timeStep_h, deliveryLimit_kW, feedinLimit_kW,
                        sortedCurveOf(DurationCurveKind.WEEKDAY, curves.ds_loadDurationCurveWeekday_kW),
                        sortedCurveOf(DurationCurveKind.WEEKEND, curves.ds_loadDurationCurveWeekend_kW)
                )
        );
        return new NetLoadDto(
                periods,
                deliveryLimit_kW,
                feedinLimit_kW,
                deliveryLimitKnown,
                feedinLimitKnown,
                peakDelivery_kW,
                peakFeedin_kW,
                growthFactor_fr,
                requiredBatteryCapacity_kWh,
                capacity_kW
        );
    }

    /**
     * One period: its curves as they are drawn, and the figures of those curves together. A limit that is not
     * there gives no figures about it.
     */
    private static LoadPeriodDto periodOf(
            LoadDurationPeriod period,
            double timeStep_h,
            Double deliveryLimit_kW,
            Double feedinLimit_kW,
            SortedCurve... curves
    ) {
        boolean hasDeliveryLimit = deliveryLimit_kW != null && deliveryLimit_kW > 0;
        boolean hasFeedinLimit = feedinLimit_kW != null && feedinLimit_kW > 0;
        List<LoadCurveDto> drawnCurves = new ArrayList<>(curves.length);
        double peakDelivery_kW = 0;
        double peakFeedin_kW = 0;
        int stepsOverDeliveryLimit = 0;
        int stepsOverFeedinLimit = 0;
        double longestCurve_h = 0;
        for (SortedCurve curve : curves) {
            double[] sorted_kW = curve.load_kW();
            drawnCurves.add(curveOf(curve.kind(), sorted_kW, timeStep_h));
            if (sorted_kW.length == 0) {
                continue;
            }
            peakDelivery_kW = Math.max(peakDelivery_kW, peakDeliveryOf(sorted_kW));
            peakFeedin_kW = Math.max(peakFeedin_kW, peakFeedinOf(sorted_kW));
            longestCurve_h = Math.max(longestCurve_h, (sorted_kW.length - 1) * timeStep_h);
            for (double load_kW : sorted_kW) {
                if (hasDeliveryLimit && load_kW > deliveryLimit_kW) {
                    stepsOverDeliveryLimit++;
                }
                if (hasFeedinLimit && -load_kW > feedinLimit_kW) {
                    stepsOverFeedinLimit++;
                }
            }
        }
        return new LoadPeriodDto(
                period,
                drawnCurves,
                finiteOrNull(peakDelivery_kW),
                finiteOrNull(peakFeedin_kW),
                hasDeliveryLimit ? finiteOrNull(peakDelivery_kW / deliveryLimit_kW * 100) : null,
                hasFeedinLimit ? finiteOrNull(peakFeedin_kW / feedinLimit_kW * 100) : null,
                hasDeliveryLimit ? stepsOverDeliveryLimit * timeStep_h : null,
                hasFeedinLimit ? stepsOverFeedinLimit * timeStep_h : null,
                Math.ceil(longestCurve_h)
        );
    }

    /**
     * One curve as it is drawn: the thinned points with the hour of each, and the two peaks.
     */
    private static LoadCurveDto curveOf(DurationCurveKind kind, double[] sorted_kW, double timeStep_h) {
        int size = sorted_kW.length;
        if (size == 0) {
            return new LoadCurveDto(kind, null, 0.0, null, null, null);
        }
        int points = Math.min(size, MAX_POINTS_PER_CURVE);
        List<Double> load_kW = new ArrayList<>(points);
        List<Double> time_h = new ArrayList<>(points);
        for (int point = 0; point < points; point++) {
            int index = points == size ? point : (int) Math.round((long) point * (size - 1) / (double) (points - 1));
            load_kW.add(sorted_kW[index]);
            time_h.add(index * timeStep_h);
        }
        return new LoadCurveDto(
                kind,
                load_kW,
                (size - 1) * timeStep_h,
                time_h,
                finiteOrNull(peakDeliveryOf(sorted_kW)),
                finiteOrNull(peakFeedinOf(sorted_kW))
        );
    }

    /**
     * A sorted curve starts at its highest offtake and ends at its highest feed-in.
     */
    private static double peakDeliveryOf(double[] sorted_kW) {
        return Math.max(0, sorted_kW[0]);
    }

    private static double peakFeedinOf(double[] sorted_kW) {
        return Math.max(0, -sorted_kW[sorted_kW.length - 1]);
    }

    /**
     * One curve before it is thinned: which curve it is and its load, from the highest offtake to the highest
     * feed-in.
     */
    private record SortedCurve(DurationCurveKind kind, double[] load_kW) {
    }

    private static SortedCurve sortedCurveOf(DurationCurveKind kind, DataSet curve) {
        if (curve == null) {
            return new SortedCurve(kind, new double[0]);
        }
        double[] load_kW = new double[curve.size()];
        for (int index = 0; index < load_kW.length; index++) {
            load_kW[index] = curve.getY(index);
        }
        return new SortedCurve(kind, load_kW);
    }

    private static ZeroAccumulator balanceOf(GridNode gridNode) {
        OL_EnergyCarriers carrier = gridNode.p_energyCarrier;
        if (carrier == OL_EnergyCarriers.ELECTRICITY) {
            return gridNode.acc_annualElectricityBalance_kW;
        }
        if (carrier == OL_EnergyCarriers.HEAT) {
            return gridNode.acc_annualHeatBalance_kW;
        }
        throw new IllegalStateException(
                "grid node " + gridNode.p_gridNodeID + " keeps no balance for carrier " + carrier
        );
    }

    private static Double finiteOrNull(Double value) {
        return value != null && Double.isFinite(value) ? value : null;
    }
}
