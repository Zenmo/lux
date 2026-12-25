package energy.lux.uiservices.charts;

import energy.lux.dto.AssetFlowCategory;
import energy.lux.dto.AssetFlowSide;
import energy.lux.dto.EnergyCarrier;
import energy.lux.dto.Totals;
import energy.lux.dto.TotalsItem;
import energy.lux.dto.TotalsPart;
import energy.lux.dto.TotalsPeriod;
import energy.lux.dto.TotalsPeriodTotal;
import energy.lux.dto.TotalsSide;
import energy.lux.dto.TotalsSideTotal;
import energy.lux.dto.TotalsSplit;
import energy.lux.engine.dataclasses.RapidRunData;
import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.dataclasses.TimeVariables;
import energy.lux.engine.datastructures.AccumulatorMap;
import energy.lux.engine.datastructures.Accumulator;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The numbers of the totals chart: per period, two sides with what they are made of.
 *
 * <ul>
 *   <li>Electricity, self-consumption: what is used, split into what was generated locally and what came from
 *       outside, and what is produced, split into what was used locally and what went back to the grid.</li>
 *   <li>Electricity, devices: what each device used or produced.</li>
 *   <li>Heat: what the heat is used for, and where it comes from.</li>
 *   <li>Every carrier: what is taken in and what is sent out, per carrier.</li>
 * </ul>
 *
 * The periods are the year, the model's fixed winter and summer week, day and night, and weekdays and the
 * weekend. Electricity taken in and sent out is counted from the selection's own year data per time step, with
 * the model's own clock, so a group of connections is netted the same way as its year. Everything else uses
 * the model's own totals per period. A part under one kWh is left out. Worked out on every request, nothing is
 * kept.
 */
public final class TotalsChart {
    private static final double CUT_OFF_MWH = 0.001;

    private TotalsChart() {
    }

    /**
     * The totals of the area, a connection or a group. A group gets every carrier for the year and the two
     * weeks only: by day and in the weekend the model keeps each member's own import and export, which do not
     * net out within the group.
     */
    public static Totals of(RapidRunData data, TimeParameters timeParameters, boolean group) {
        Map<TotalsPeriod, PeriodNumbers> periods = periodNumbersOf(data, timeParameters);
        boolean electricity = data.activeEnergyCarriers.contains(OL_EnergyCarriers.ELECTRICITY);
        boolean heat = data.activeEnergyCarriers.contains(OL_EnergyCarriers.HEAT);
        boolean hasDevices = data.assetsMetaData.activeAssetFlows
            .stream()
            .anyMatch(category -> ResultsEnums.deviceOf(category).getCarrier() == EnergyCarrier.ELECTRICITY);
        List<TotalsPeriodTotal> totals = new ArrayList<>();
        for (Map.Entry<TotalsPeriod, PeriodNumbers> entry : periods.entrySet()) {
            TotalsPeriod period = entry.getKey();
            PeriodNumbers numbers = entry.getValue();
            if (electricity) {
                totals.add(selfConsumption(period, numbers));
            }
            if (hasDevices) {
                totals.add(devices(period, numbers, data));
            }
            if (heat) {
                totals.add(heat(period, numbers));
            }
            boolean nettedForGroup =
                    period == TotalsPeriod.YEAR
                    || period == TotalsPeriod.WINTER_WEEK
                    || period == TotalsPeriod.SUMMER_WEEK;
            if (!group || nettedForGroup) {
                totals.add(allCarriers(period, numbers, data));
            }
        }
        return new Totals(totals.toArray(new TotalsPeriodTotal[0]));
    }

    // ---- the four splits ----------------------------------------------------------------------------------------
    private static TotalsPeriodTotal selfConsumption(TotalsPeriod period, PeriodNumbers numbers) {
        double imported_MWh = numbers.import_MWh(OL_EnergyCarriers.ELECTRICITY);
        double exported_MWh = numbers.export_MWh(OL_EnergyCarriers.ELECTRICITY);
        double selfConsumed_MWh = Math.max(0, numbers.electricityConsumed_MWh - imported_MWh);
        Parts consumption = new Parts()
            .item(TotalsItem.LOCALLY_GENERATED, selfConsumed_MWh)
            .item(TotalsItem.EXTERNAL_SOURCES, imported_MWh);
        Parts production =
                new Parts()
            .item(TotalsItem.LOCALLY_USED, selfConsumed_MWh)
            .item(TotalsItem.RETURNED_TO_GRID, exported_MWh);
        return periodTotal(
                period,
                TotalsSplit.SELF_CONSUMPTION,
                TotalsSide.CONSUMPTION,
                consumption,
                TotalsSide.PRODUCTION,
                production
        );
    }

    private static TotalsPeriodTotal devices(TotalsPeriod period, PeriodNumbers numbers, RapidRunData data) {
        Parts consumption = new Parts();
        Parts production = new Parts();
        for (OL_AssetFlowCategories category : data.assetsMetaData.activeAssetFlows) {
            AssetFlowCategory device = ResultsEnums.deviceOf(category);
            if (device.getCarrier() != EnergyCarrier.ELECTRICITY) {
                continue;
            }
            double value_MWh = Math.abs(numbers.flow_MWh(category));
            (device.getSide() == AssetFlowSide.CONSUMPTION ? consumption : production).device(device, value_MWh);
        }
        return periodTotal(
                period,
                TotalsSplit.DEVICES,
                TotalsSide.CONSUMPTION,
                consumption,
                TotalsSide.PRODUCTION,
                production
        );
    }

    /**
     * What the heat is used for, and where it comes from, so that the two add up. Burning a fuel loses part of
     * it, and a delivery set passes on less heat from the heat network than it takes; both losses count as use.
     * Heat from the surroundings, which heat pumps take from the air or the ground, is a source too. A heat pump
     * that takes its heat from the heat network adds none of it, because that heat already counts as heat from
     * the heat network.
     */
    private static TotalsPeriodTotal heat(TotalsPeriod period, PeriodNumbers numbers) {
        Parts use = new Parts()
            .device(AssetFlowCategory.spaceHeating_kW, numbers.flow_MWh(OL_AssetFlowCategories.spaceHeating_kW))
            .device(
                    AssetFlowCategory.hotWaterConsumption_kW,
                    numbers.flow_MWh(OL_AssetFlowCategories.hotWaterConsumption_kW)
            );
            // .device(AssetFlowCategory.heatIntoATES_kW, numbers.flow_MWh(OL_AssetFlowCategories.heatIntoATES_kW)); // is for now always zero. Enable when fixed.
        Parts source = new Parts();
        for (EnergyCarrier carrier : EnergyCarrier.values()) {
            OL_EnergyCarriers engineCarrier = ResultsEnums.engineCarrierOf(carrier);
            if (carrier == EnergyCarrier.HEAT
                    || carrier == EnergyCarrier.ELECTRICITY
                    || !numbers.heatFromCarrier_MWh.containsKey(engineCarrier)) {
                continue;
            }
            double burned_MWh = numbers.consumptionForHeating_MWh.getOrDefault(engineCarrier, 0.0);
            double heat_MWh = numbers.heatFromCarrier_MWh.get(engineCarrier);
            source.carrier(carrier, burned_MWh);
            use.losses(carrier, Math.max(0, burned_MWh - heat_MWh));
        }
        double heatNetwork_MWh = numbers.import_MWh(OL_EnergyCarriers.HEAT);
        boolean fromHeatNetwork = heatNetwork_MWh > CUT_OFF_MWH;
        if (fromHeatNetwork) {
            source.carrier(EnergyCarrier.HEAT, heatNetwork_MWh);
            // What the delivery sets take from the heat network and do not pass on.
            double deliverySetLosses_MWh = numbers.consumptionForHeating_MWh.getOrDefault(OL_EnergyCarriers.HEAT, 0.0);
            use.losses(EnergyCarrier.HEAT, Math.max(0, deliverySetLosses_MWh));
        }
        double heatPump_MWh = numbers.flow_MWh(OL_AssetFlowCategories.heatPumpElectricityConsumption_kW);
        source.device(AssetFlowCategory.heatPumpElectricityConsumption_kW, heatPump_MWh);
        if (heatPump_MWh > CUT_OFF_MWH) {
            source.item(TotalsItem.AMBIENT_HEAT, numbers.ambientHeat_MWh);
        }
        source.device(
                AssetFlowCategory.electricHeaterElectricityConsumption_kW,
                numbers.flow_MWh(OL_AssetFlowCategories.electricHeaterElectricityConsumption_kW)
        );
        source.device(
                AssetFlowCategory.ptProductionHeat_kW,
                numbers.flow_MWh(OL_AssetFlowCategories.ptProductionHeat_kW)
        );
        source.device(AssetFlowCategory.heatOutOfATES_kW, numbers.flow_MWh(OL_AssetFlowCategories.heatOutOfATES_kW));
        return periodTotal(period, TotalsSplit.HEAT, TotalsSide.USE, use, TotalsSide.SOURCE, source);
    }

    private static TotalsPeriodTotal allCarriers(TotalsPeriod period, PeriodNumbers numbers, RapidRunData data) {
        Parts imports = new Parts();
        Parts exports = new Parts();
        for (EnergyCarrier carrier : EnergyCarrier.values()) {
            OL_EnergyCarriers engineCarrier = ResultsEnums.engineCarrierOf(carrier);
            if (data.activeConsumptionEnergyCarriers.contains(engineCarrier)) {
                imports.carrier(carrier, numbers.import_MWh(engineCarrier));
            }
            if (data.activeProductionEnergyCarriers.contains(engineCarrier)) {
                exports.carrier(carrier, numbers.export_MWh(engineCarrier));
            }
        }
        return periodTotal(period, TotalsSplit.ALL_CARRIERS, TotalsSide.IMPORT, imports, TotalsSide.EXPORT, exports);
    }

    private static TotalsPeriodTotal periodTotal(
            TotalsPeriod period,
            TotalsSplit split,
            TotalsSide firstSide,
            Parts first,
            TotalsSide secondSide,
            Parts second
    ) {
        return new TotalsPeriodTotal(
                period,
                split,
                new TotalsSideTotal[] {
                new TotalsSideTotal(firstSide, first.toArray()),
                new TotalsSideTotal(secondSide, second.toArray())
                }
        );
    }

    /**
     * The parts of one side, in the order they are added. A part under the cut-off is left out.
     */
    private static final class Parts {
        private final List<TotalsPart> parts = new ArrayList<>();

        Parts device(AssetFlowCategory device, double value_MWh) {
            return add(value_MWh, new TotalsPart.Device(device, value_MWh));
        }

        Parts carrier(EnergyCarrier carrier, double value_MWh) {
            return add(value_MWh, new TotalsPart.Carrier(carrier, value_MWh));
        }

        Parts losses(EnergyCarrier carrier, double value_MWh) {
            return add(value_MWh, new TotalsPart.Losses(carrier, value_MWh));
        }

        Parts item(TotalsItem item, double value_MWh) {
            return add(value_MWh, new TotalsPart.Item(item, value_MWh));
        }

        private Parts add(double value_MWh, TotalsPart part) {
            if (Double.isFinite(value_MWh) && value_MWh > CUT_OFF_MWH) {
                parts.add(part);
            }
            return this;
        }

        TotalsPart[] toArray() {
            return parts.toArray(new TotalsPart[0]);
        }
    }

    // ---- the numbers of one period ------------------------------------------------------------------------------
    /**
     * The totals of one period that the splits are made of, in MWh.
     */
    private static final class PeriodNumbers {
        final Map<OL_AssetFlowCategories, Double> flows_MWh = new EnumMap<>(OL_AssetFlowCategories.class);
        final Map<OL_EnergyCarriers, Double> consumptionForHeating_MWh = new EnumMap<>(OL_EnergyCarriers.class);
        final Map<OL_EnergyCarriers, Double> heatFromCarrier_MWh = new EnumMap<>(OL_EnergyCarriers.class);
        final Map<OL_EnergyCarriers, Double> imports_MWh = new EnumMap<>(OL_EnergyCarriers.class);
        final Map<OL_EnergyCarriers, Double> exports_MWh = new EnumMap<>(OL_EnergyCarriers.class);
        double ambientHeat_MWh;
        double electricityConsumed_MWh;

        double flow_MWh(OL_AssetFlowCategories category) {
            return flows_MWh.getOrDefault(category, 0.0);
        }

        double import_MWh(OL_EnergyCarriers carrier) {
            return imports_MWh.getOrDefault(carrier, 0.0);
        }

        double export_MWh(OL_EnergyCarriers carrier) {
            return exports_MWh.getOrDefault(carrier, 0.0);
        }

        /**
         * This period without [part]: the night is the year without the day, weekdays the year without the weekend.
         */
        PeriodNumbers minus(PeriodNumbers part) {
            PeriodNumbers rest = new PeriodNumbers();
            subtract(flows_MWh, part.flows_MWh, rest.flows_MWh);
            subtract(consumptionForHeating_MWh, part.consumptionForHeating_MWh, rest.consumptionForHeating_MWh);
            subtract(heatFromCarrier_MWh, part.heatFromCarrier_MWh, rest.heatFromCarrier_MWh);
            subtract(imports_MWh, part.imports_MWh, rest.imports_MWh);
            subtract(exports_MWh, part.exports_MWh, rest.exports_MWh);
            rest.ambientHeat_MWh = ambientHeat_MWh - part.ambientHeat_MWh;
            rest.electricityConsumed_MWh = electricityConsumed_MWh - part.electricityConsumed_MWh;
            return rest;
        }

        private static <K> void subtract(Map<K, Double> whole, Map<K, Double> part, Map<K, Double> rest) {
            for (Map.Entry<K, Double> entry : whole.entrySet()) {
                rest.put(entry.getKey(), entry.getValue() - part.getOrDefault(entry.getKey(), 0.0));
            }
        }
    }

    private static Map<TotalsPeriod, PeriodNumbers> periodNumbersOf(
            RapidRunData data,
            TimeParameters timeParameters
    ) {
        PeriodNumbers year = new PeriodNumbers();
        PeriodNumbers winter = new PeriodNumbers();
        PeriodNumbers summer = new PeriodNumbers();
        PeriodNumbers daytime = new PeriodNumbers();
        PeriodNumbers weekend = new PeriodNumbers();

        integrals(data.assetFlowsAccumulators_kW, year.flows_MWh);
        integrals(data.assetFlowsWinterWeekAccumulators_kW, winter.flows_MWh);
        integrals(data.assetFlowsSummerWeekAccumulators_kW, summer.flows_MWh);
        integrals(data.assetFlowsDaytimeAccumulators_kW, daytime.flows_MWh);
        integrals(data.assetFlowsWeekendAccumulators_kW, weekend.flows_MWh);

        integrals(data.totalConsumptionForHeatingAccumulators_kW, year.consumptionForHeating_MWh);
        integrals(data.winterWeekConsumptionForHeatingAccumulators_kW, winter.consumptionForHeating_MWh);
        integrals(data.summerWeekConsumptionForHeatingAccumulators_kW, summer.consumptionForHeating_MWh);
        integrals(data.daytimeConsumptionForHeatingAccumulators_kW, daytime.consumptionForHeating_MWh);
        integrals(data.weekendConsumptionForHeatingAccumulators_kW, weekend.consumptionForHeating_MWh);

        integrals(data.totalHeatFromEnergyCarrierAccumulators_kW, year.heatFromCarrier_MWh);
        integrals(data.winterWeekHeatFromEnergyCarrierAccumulators_kW, winter.heatFromCarrier_MWh);
        integrals(data.summerWeekHeatFromEnergyCarrierAccumulators_kW, summer.heatFromCarrier_MWh);
        integrals(data.daytimeHeatFromEnergyCarrierAccumulators_kW, daytime.heatFromCarrier_MWh);
        integrals(data.weekendHeatFromEnergyCarrierAccumulators_kW, weekend.heatFromCarrier_MWh);

        balances(data.totalBalanceAccumulators_kW, year);
        balances(data.winterWeekBalanceAccumulators_kW, winter);
        balances(data.summerWeekBalanceAccumulators_kW, summer);
        integrals(data.daytimeImportsAccumulators_kW, daytime.imports_MWh);
        integrals(data.daytimeExportsAccumulators_kW, daytime.exports_MWh);
        integrals(data.weekendImportsAccumulators_kW, weekend.imports_MWh);
        integrals(data.weekendExportsAccumulators_kW, weekend.exports_MWh);

        year.ambientHeat_MWh = integral(data.totalPrimaryEnergyProductionHeatpumpsAccumulator_kW);
        winter.ambientHeat_MWh = integral(data.winterWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW);
        summer.ambientHeat_MWh = integral(data.summerWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW);
        daytime.ambientHeat_MWh = integral(data.daytimePrimaryEnergyProductionHeatpumpsAccumulator_kW);
        weekend.ambientHeat_MWh = integral(data.weekendPrimaryEnergyProductionHeatpumpsAccumulator_kW);

        if (data.activeEnergyCarriers.contains(OL_EnergyCarriers.ELECTRICITY)) {
            year.electricityConsumed_MWh = data.getTotalElectricityConsumed_MWh();
            winter.electricityConsumed_MWh = data.getWinterWeekElectricityConsumed_MWh();
            summer.electricityConsumed_MWh = data.getSummerWeekElectricityConsumed_MWh();
            daytime.electricityConsumed_MWh = data.getDaytimeElectricityConsumed_MWh();
            weekend.electricityConsumed_MWh = data.getWeekendElectricityConsumed_MWh();
        }

        Map<TotalsPeriod, PeriodNumbers> periods = new LinkedHashMap<>();
        periods.put(TotalsPeriod.YEAR, year);
        periods.put(TotalsPeriod.WINTER_WEEK, winter);
        periods.put(TotalsPeriod.SUMMER_WEEK, summer);
        periods.put(TotalsPeriod.DAYTIME, daytime);
        periods.put(TotalsPeriod.NIGHTTIME, year.minus(daytime));
        periods.put(TotalsPeriod.WEEKDAY, year.minus(weekend));
        periods.put(TotalsPeriod.WEEKEND, weekend);
        electricityFromYearSeries(data, timeParameters, periods);
        return periods;
    }

    /**
     * Electricity taken in and sent out per period, counted from the selection's own year balance per time step.
     * Each step is placed in its periods by the model's own clock, the same one the model counts its totals by.
     */
    private static void electricityFromYearSeries(
            RapidRunData data,
            TimeParameters timeParameters,
            Map<TotalsPeriod, PeriodNumbers> periods
    ) {
        Accumulator balance = data.totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY);
        if (balance == null || !balance.hasTimeSeries) {
            return;
        }
        double[] balance_kW = balance.getTimeSeries_kW();
        double step_h = balance.getSignalResolution_h();
        Map<TotalsPeriod, double[]> sums = new EnumMap<>(TotalsPeriod.class);
        for (TotalsPeriod period : periods.keySet()) {
            sums.put(period, new double[2]);
        }
        TimeVariables clock = new TimeVariables();
        for (int i = 0; i < balance_kW.length; i++) {
            clock.updateTimeVariables(i, timeParameters);
            double value_kW = balance_kW[i];
            add(sums.get(TotalsPeriod.YEAR), value_kW);
            add(sums.get(clock.isDaytime() ? TotalsPeriod.DAYTIME : TotalsPeriod.NIGHTTIME), value_kW);
            add(sums.get(clock.isWeekday() ? TotalsPeriod.WEEKDAY : TotalsPeriod.WEEKEND), value_kW);
            if (clock.isWinterWeek()) {
                add(sums.get(TotalsPeriod.WINTER_WEEK), value_kW);
            }
            if (clock.isSummerWeek()) {
                add(sums.get(TotalsPeriod.SUMMER_WEEK), value_kW);
            }
        }
        for (Map.Entry<TotalsPeriod, double[]> entry : sums.entrySet()) {
            PeriodNumbers numbers = periods.get(entry.getKey());
            numbers.imports_MWh.put(OL_EnergyCarriers.ELECTRICITY, entry.getValue()[0] * step_h / 1000);
            numbers.exports_MWh.put(OL_EnergyCarriers.ELECTRICITY, entry.getValue()[1] * step_h / 1000);
        }
    }

    private static void add(double[] importExport_kW, double value_kW) {
        if (value_kW > 0) {
            importExport_kW[0] += value_kW;
        } else {
            importExport_kW[1] -= value_kW;
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static <K extends Enum<K>> void integrals(AccumulatorMap map, Map<K, Double> into) {
        if (map == null) {
            return;
        }
        for (Object key : map.keySet()) {
            Accumulator accumulator = map.get((K) key);
            if (accumulator != null) {
                into.put((K) key, accumulator.getIntegral_MWh());
            }
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void balances(AccumulatorMap map, PeriodNumbers numbers) {
        if (map == null) {
            return;
        }
        for (Object key : map.keySet()) {
            Accumulator accumulator = map.get((Enum) key);
            if (accumulator != null) {
                numbers.imports_MWh.put((OL_EnergyCarriers) key, accumulator.getIntegralPositive_MWh());
                numbers.exports_MWh.put((OL_EnergyCarriers) key, -accumulator.getIntegralNegative_MWh());
            }
        }
    }

    private static double integral(Accumulator accumulator) {
        return accumulator == null ? 0.0 : accumulator.getIntegral_MWh();
    }
}
