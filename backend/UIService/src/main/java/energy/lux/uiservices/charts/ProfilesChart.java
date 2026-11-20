package energy.lux.uiservices.charts;

import energy.lux.dto.AssetFlowCategory;
import energy.lux.dto.AssetFlowSide;
import energy.lux.dto.CarrierBalance;
import energy.lux.dto.CarrierSelection;
import energy.lux.dto.EnergyCarrier;
import energy.lux.dto.Profiles;
import energy.lux.dto.ProfilesMember;
import energy.lux.dto.ProfilesPeriod;
import energy.lux.dto.ProfilesSeries;
import energy.lux.dto.ProfilesSide;
import energy.lux.dto.ProfilesStack;
import energy.lux.dto.ProfilesWindow;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.datastructures.J_AccumulatorMap;
import energy.lux.engine.datastructures.ZeroAccumulator;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.utils.LUXMath;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The numbers of the profile charts: what is used and what is produced over time, per device or per carrier,
 * for the year and for the weeks and days around the highest offtake and the highest feed-in.
 *
 * A peak week or peak day is cut out of the same year data the year chart draws, so zooming in on the year
 * shows the same picture. Without a full year of data per quarter hour the model only keeps its fixed summer
 * and winter week, and those are served instead.
 *
 * For every period there are three stacks: electricity per device, heat use, and every carrier together.
 * Other carriers than electricity are only kept per day, so in that last stack they are daily averages. Each
 * side of a stack comes with its total, and a group of connections also gets each connection's own part of the
 * electricity. Worked out on every request, nothing is kept.
 */
public final class ProfilesChart {
    private static final double HOURS_PER_DAY = 24.0;
    private static final double HOURS_PER_WEEK = 7 * HOURS_PER_DAY;
    private static final double HEAT_POWER_EPSILON_KW = 1e-4;

    private ProfilesChart() {
    }

    /**
     * The profiles of the area, a connection or a group. [members] is empty unless this is a group.
     */
    public static Profiles of(J_RapidRunData data, J_TimeParameters timeParameters, List<GridConnection> members) {
        ZeroAccumulator balance = data.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY);
        if (balance == null || !balance.hasTimeSeries) {
            return new Profiles(new ProfilesWindow[0], new CarrierBalance[0]);
        }
        double timeStep_h = timeParameters.getTimeStep_h();
        // A run shorter than a week or a day gives one window over the whole run.
        double week_h = Math.min(HOURS_PER_WEEK, balance.getDuration());
        double day_h = Math.min(HOURS_PER_DAY, balance.getDuration());
        List<ProfilesWindow> windows = new ArrayList<>();
        windows.add(yearWindow(data));
        Map<String, String> labels = memberLabels(members);
        if (data.getStoreTotalAssetFlows()) {
            double highestOfftake_h = data.getHighestBalanceTime_h(OL_EnergyCarriers.ELECTRICITY);
            double highestFeedin_h = data.getLowestBalanceTime_h(OL_EnergyCarriers.ELECTRICITY);
            windows.add(
                    yearCut(
                            ProfilesPeriod.PEAK_WEEK_DELIVERY,
                            data.getPeakWeekStart_h(highestOfftake_h),
                            week_h,
                            data,
                            timeStep_h,
                            members,
                            labels
                    )
            );
            windows.add(
                    yearCut(
                            ProfilesPeriod.PEAK_WEEK_FEEDIN,
                            data.getPeakWeekStart_h(highestFeedin_h),
                            week_h,
                            data,
                            timeStep_h,
                            members,
                            labels
                    )
            );
            windows.add(
                    yearCut(
                            ProfilesPeriod.PEAK_DAY_DELIVERY,
                            data.getPeakDayStart_h(highestOfftake_h),
                            day_h,
                            data,
                            timeStep_h,
                            members,
                            labels
                    )
            );
            windows.add(
                    yearCut(
                            ProfilesPeriod.PEAK_DAY_FEEDIN,
                            data.getPeakDayStart_h(highestFeedin_h),
                            day_h,
                            data,
                            timeStep_h,
                            members,
                            labels
                    )
            );
        } else {
            windows.addAll(fixedWeeks(data, timeParameters, members, labels));
        }
        return new Profiles(windows.toArray(new ProfilesWindow[0]), carrierBalances(data, timeParameters));
    }

    /**
     * The profiles of a grid node: only its net balance, around its own highest offtake and highest feed-in.
     * Null balance (no year run yet) gives no periods.
     */
    public static Profiles ofGridNode(ZeroAccumulator balance, J_TimeParameters timeParameters) {
        if (balance == null || !balance.hasTimeSeries) {
            return new Profiles(new ProfilesWindow[0], new CarrierBalance[0]);
        }
        double timeStep_h = timeParameters.getTimeStep_h();
        double[] balance_kW = balance.getTimeSeries_kW();
        double duration_h = balance.getDuration();
        double week_h = Math.min(HOURS_PER_WEEK, duration_h);
        double day_h = Math.min(HOURS_PER_DAY, duration_h);
        double highestOfftake_h = LUXMath.indexOfMax(balance_kW) * timeStep_h;
        double highestFeedin_h = LUXMath.indexOfMin(balance_kW) * timeStep_h;
        List<ProfilesWindow> windows = new ArrayList<>();
        windows.add(
                new ProfilesWindow(
                        ProfilesPeriod.YEAR,
                        0.0,
                        duration_h,
                        new ProfilesStack[0],
                        new Double[0],
                        new ProfilesMember[0]
                )
        );
        windows.add(
                balanceWindow(
                        ProfilesPeriod.PEAK_WEEK_DELIVERY,
                        J_RapidRunData.getPeakWindowStart_h(highestOfftake_h, week_h, duration_h),
                        week_h,
                        balance_kW,
                        timeStep_h
                )
        );
        windows.add(
                balanceWindow(
                        ProfilesPeriod.PEAK_WEEK_FEEDIN,
                        J_RapidRunData.getPeakWindowStart_h(highestFeedin_h, week_h, duration_h),
                        week_h,
                        balance_kW,
                        timeStep_h
                )
        );
        windows.add(
                balanceWindow(
                        ProfilesPeriod.PEAK_DAY_DELIVERY,
                        J_RapidRunData.getPeakWindowStart_h(highestOfftake_h, day_h, duration_h),
                        day_h,
                        balance_kW,
                        timeStep_h
                )
        );
        windows.add(
                balanceWindow(
                        ProfilesPeriod.PEAK_DAY_FEEDIN,
                        J_RapidRunData.getPeakWindowStart_h(highestFeedin_h, day_h, duration_h),
                        day_h,
                        balance_kW,
                        timeStep_h
                )
        );
        return new Profiles(windows.toArray(new ProfilesWindow[0]), new CarrierBalance[0]);
    }

    // ---- the year ---------------------------------------------------------------------------------------------
    /**
     * The whole year. Electricity and heat are served per time step and as daily averages, for the switch
     * between the two; every carrier together is daily averages only. The net line of the year is the results'
     * own year balance, so it is not repeated here.
     */
    private static ProfilesWindow yearWindow(J_RapidRunData data) {
        J_AccumulatorMap<OL_AssetFlowCategories> flows = data.am_assetFlowsAccumulators_kW;
        double duration_h = data.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getDuration();
        List<ProfilesStack> stacks = new ArrayList<>();

        ProfilesStack electricity = yearStack(CarrierSelection.ELECTRICITY, data, category -> category.getCarrier() == EnergyCarrier.ELECTRICITY);
        if (electricity != null) {
            stacks.add(electricity);
        }
        ProfilesStack heat = yearStack(CarrierSelection.HEAT, data, ProfilesChart::isHeatUse);
        if (heat != null) {
            stacks.add(heat);
        }

        List<ProfilesSeries> consumption = new ArrayList<>();
        List<ProfilesSeries> production = new ArrayList<>();
        boolean otherThanElectricity = false;
        for (OL_AssetFlowCategories category : data.assetsMetaData.activeAssetFlows) {
            AssetFlowCategory device = ResultsEnums.deviceOf(category);
            if (!inAllCarriers(device)) {
                continue;
            }
            double[] daily_kW = dailyAveragesOf(flows.get(category));
            if (daily_kW == null) {
                continue;
            }
            otherThanElectricity |= device.getCarrier() != EnergyCarrier.ELECTRICITY;
            (device.getSide() == AssetFlowSide.CONSUMPTION ? consumption : production)
                .add(new ProfilesSeries.Device(device, rounded(daily_kW), new Double[0]));
        }
        for (EnergyCarrier carrier : EnergyCarrier.values()) {
            OL_EnergyCarriers engineCarrier = ResultsEnums.engineCarrierOf(carrier);
            if (carrier == EnergyCarrier.ELECTRICITY || carrier == EnergyCarrier.HEAT) {
                continue;
            }
            if (data.activeConsumptionEnergyCarriers.contains(engineCarrier)) {
                ZeroAccumulator daily_kW = data.am_dailyAverageConsumptionAccumulators_kW.get(engineCarrier);
                if (daily_kW != null && daily_kW.hasTimeSeries) {
                    consumption.add(
                            new ProfilesSeries.Carrier(carrier, rounded(daily_kW.getTimeSeries_kW()), new Double[0])
                    );
                    otherThanElectricity = true;
                }
            }
            if (data.activeProductionEnergyCarriers.contains(engineCarrier)) {
                ZeroAccumulator daily_kW = data.am_dailyAverageProductionAccumulators_kW.get(engineCarrier);
                if (daily_kW != null && daily_kW.hasTimeSeries) {
                    production.add(
                            new ProfilesSeries.Carrier(carrier, rounded(daily_kW.getTimeSeries_kW()), new Double[0])
                    );
                    otherThanElectricity = true;
                }
            }
        }
        otherThanElectricity |= addExternalHeatSeries(
                consumption,
                production,
                externalHeatYearSides(data, flows)
        );
        if (otherThanElectricity) {
            stacks.add(
                    new ProfilesStack(
                            CarrierSelection.ALL,
                            HOURS_PER_DAY,
                            sideOf(consumption, false),
                            sideOf(production, false)
                    )
            );
        }
        return new ProfilesWindow(
                ProfilesPeriod.YEAR,
                0.0,
                duration_h,
                stacks.toArray(new ProfilesStack[0]),
                new Double[0],
                new ProfilesMember[0]
        );
    }

    /**
     * One stack over the year: the devices [included] picks, per time step and as daily averages.
     */
    private static ProfilesStack yearStack(
            CarrierSelection carrier,
            J_RapidRunData data,
            java.util.function.Predicate<AssetFlowCategory> included
    ) {
        List<ProfilesSeries> consumption = new ArrayList<>();
        List<ProfilesSeries> production = new ArrayList<>();
        double resolution_h = HOURS_PER_DAY;
        for (OL_AssetFlowCategories category : data.assetsMetaData.activeAssetFlows) {
            AssetFlowCategory device = ResultsEnums.deviceOf(category);
            ZeroAccumulator accumulator = data.am_assetFlowsAccumulators_kW.get(category);
            if (!included.test(device) || accumulator == null || !accumulator.hasTimeSeries) {
                continue;
            }
            resolution_h = accumulator.getSignalResolution_h();
            boolean perTimeStep = resolution_h < HOURS_PER_DAY;
            double[] daily_kW = perTimeStep ? dailyAveragesOf(accumulator) : null;
            ProfilesSeries series = new ProfilesSeries.Device(
                    device,
                    rounded(accumulator.getTimeSeries_kW()),
                    daily_kW == null ? new Double[0] : rounded(daily_kW)
            );
            (device.getSide() == AssetFlowSide.CONSUMPTION ? consumption : production).add(series);
        }
        if (consumption.isEmpty() && production.isEmpty()) {
            return null;
        }
        boolean withDaily = resolution_h < HOURS_PER_DAY;
        return new ProfilesStack(carrier, resolution_h, sideOf(consumption, withDaily), sideOf(production, withDaily));
    }

    // ---- a window cut out of the year -------------------------------------------------------------------------
    /**
     * Where in a series a window of the year starts, and how many steps it holds.
     */
    private record Cut(int from, int steps, double timeStep_h) {
        static Cut of(double start_h, double hours, double timeStep_h) {
            return new Cut((int) Math.round(start_h / timeStep_h), (int) Math.round(hours / timeStep_h), timeStep_h);
        }

        double[] of(double[] series) {
            double[] window = new double[steps];
            for (int i = 0; i < steps && from + i < series.length; i++) {
                window[i] = series[from + i];
            }
            return window;
        }

        /**
         * A series kept per day, repeated over the time steps of each day.
         */
        double[] ofDaily(double[] daily_kW) {
            double[] window = new double[steps];
            for (int i = 0; i < steps; i++) {
                int day = (int) Math.floor((from + i) * timeStep_h / HOURS_PER_DAY);
                window[i] = day < daily_kW.length ? daily_kW[day] : 0.0;
            }
            return window;
        }
    }

    /**
     * A peak week or peak day cut out of the year data, at [start_h].
     */
    private static ProfilesWindow yearCut(
            ProfilesPeriod period,
            double start_h,
            double hours,
            J_RapidRunData data,
            double timeStep_h,
            List<GridConnection> members,
            Map<String, String> labels
    ) {
        Cut cut = Cut.of(start_h, hours, timeStep_h);
        double[][] externalHeatYear = externalHeatYearSides(data, data.am_assetFlowsAccumulators_kW);
        WindowSource source = new WindowSource() {
            @Override
            public double[] device(OL_AssetFlowCategories category) {
                ZeroAccumulator accumulator = data.am_assetFlowsAccumulators_kW.get(category);
                return accumulator == null || !accumulator.hasTimeSeries ? null : cut.of(accumulator.getTimeSeries_kW());
            }

            @Override
            public double[] carrier(OL_EnergyCarriers carrier, AssetFlowSide side) {
                ZeroAccumulator daily_kW = (side == AssetFlowSide.CONSUMPTION
                        ? data.am_dailyAverageConsumptionAccumulators_kW
                        : data.am_dailyAverageProductionAccumulators_kW)
                    .get(carrier);
                return daily_kW == null || !daily_kW.hasTimeSeries ? null : cut.ofDaily(daily_kW.getTimeSeries_kW());
            }

            @Override
            public double[][] externalHeat() {
                if (externalHeatYear == null) {
                    return null;
                }
                return new double[][] {
                    externalHeatYear[0] == null ? null : cut.ofDaily(externalHeatYear[0]),
                    externalHeatYear[1] == null ? null : cut.ofDaily(externalHeatYear[1])
                };
            }

            @Override
            public double[] balance() {
                return cut.of(data.am_totalBalanceAccumulators_kW
                    .get(OL_EnergyCarriers.ELECTRICITY)
                    .getTimeSeries_kW());
            }
        };
        List<ProfilesMember> memberParts = new ArrayList<>();
        for (GridConnection member : members) {
            J_RapidRunData memberData = member.getRapidRunData();
            memberParts.add(
                    memberPart(member, labels, cut.steps(), memberData == null ? null : category -> {
                        ZeroAccumulator accumulator = memberData.am_assetFlowsAccumulators_kW.get(category);
                        return accumulator == null || !accumulator.hasTimeSeries
                        ? null
                        : cut.of(accumulator.getTimeSeries_kW());
                    }, memberData)
            );
        }
        return window(period, start_h, hours, timeStep_h, data, source, memberParts);
    }

    /**
     * A window of a grid node: only its net line.
     */
    private static ProfilesWindow balanceWindow(
            ProfilesPeriod period,
            double start_h,
            double hours,
            double[] balance_kW,
            double timeStep_h
    ) {
        Cut cut = Cut.of(start_h, hours, timeStep_h);
        return new ProfilesWindow(
                period,
                start_h,
                hours,
                new ProfilesStack[0],
                boxed(cut.of(balance_kW)),
                new ProfilesMember[0]
        );
    }

    // ---- the fixed weeks --------------------------------------------------------------------------------------
    /**
     * The model's fixed summer and winter week, and in each the day of the highest feed-in and the highest
     * offtake. Only for a run that kept no full year per time step; the model then records these two weeks per
     * time step on their own.
     */
    private static List<ProfilesWindow> fixedWeeks(
            J_RapidRunData data,
            J_TimeParameters timeParameters,
            List<GridConnection> members,
            Map<String, String> labels
    ) {
        double timeStep_h = timeParameters.getTimeStep_h();
        int stepsPerDay = (int) Math.round(HOURS_PER_DAY / timeStep_h);
        double summerStart_h = weekStart_h(timeParameters.getStartOfSummerWeek_h(), timeParameters);
        double winterStart_h = weekStart_h(timeParameters.getStartOfWinterWeek_h(), timeParameters);
        double[] summerBalance_kW = series(data.am_summerWeekBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY));
        double[] winterBalance_kW = series(data.am_winterWeekBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY));
        int summerDay = summerBalance_kW == null ? 0 : LUXMath.indexOfMin(summerBalance_kW) / stepsPerDay;
        int winterDay = winterBalance_kW == null ? 0 : LUXMath.indexOfMax(winterBalance_kW) / stepsPerDay;
        return List.of(
                fixedWeek(
                        ProfilesPeriod.SUMMER_WEEK,
                        summerStart_h,
                        HOURS_PER_WEEK,
                        0,
                        true,
                        data,
                        timeStep_h,
                        members,
                        labels
                ),
                fixedWeek(
                        ProfilesPeriod.WINTER_WEEK,
                        winterStart_h,
                        HOURS_PER_WEEK,
                        0,
                        false,
                        data,
                        timeStep_h,
                        members,
                        labels
                ),
                fixedWeek(
                        ProfilesPeriod.SUMMER_DAY,
                        summerStart_h + summerDay * HOURS_PER_DAY,
                        HOURS_PER_DAY,
                        summerDay * HOURS_PER_DAY,
                        true,
                        data,
                        timeStep_h,
                        members,
                        labels
                ),
                fixedWeek(
                        ProfilesPeriod.WINTER_DAY,
                        winterStart_h + winterDay * HOURS_PER_DAY,
                        HOURS_PER_DAY,
                        winterDay * HOURS_PER_DAY,
                        false,
                        data,
                        timeStep_h,
                        members,
                        labels
                )
        );
    }

    /**
     * A fixed week, or a day of it [offset_h] into the week, from the model's own week records.
     */
    @SuppressWarnings("unchecked")
    private static ProfilesWindow fixedWeek(
            ProfilesPeriod period,
            double start_h,
            double hours,
            double offset_h,
            boolean summer,
            J_RapidRunData data,
            double timeStep_h,
            List<GridConnection> members,
            Map<String, String> labels
    ) {
        Cut cut = Cut.of(offset_h, hours, timeStep_h);
        WindowSource source = new WindowSource() {
            @Override
            public double[] device(OL_AssetFlowCategories category) {
                double[] week_kW =
                        series((summer ? data.am_assetFlowsSummerWeek_kW : data.am_assetFlowsWinterWeek_kW)
                    .get(category)
                );
                return week_kW == null ? null : cut.of(week_kW);
            }

            @Override
            public double[] carrier(OL_EnergyCarriers carrier, AssetFlowSide side) {
                J_AccumulatorMap<OL_EnergyCarriers> weekRecords = side == AssetFlowSide.CONSUMPTION
                        ? (summer
                        ? data.am_summerWeekConsumptionAccumulators_kW
                        : data.am_winterWeekConsumptionAccumulators_kW)
                        : (summer
                        ? data.am_summerWeekProductionAccumulators_kW
                        : data.am_winterWeekProductionAccumulators_kW);
                double[] week_kW = series(weekRecords.get(carrier));
                return week_kW == null ? null : cut.of(week_kW);
            }

            @Override
            public double[][] externalHeat() {
                if (!ChartUtil.hasHeatNetwork(data)) {
                    return null;
                }
                double[] heatWeek = series((summer
                        ? data.am_summerWeekBalanceAccumulators_kW
                        : data.am_winterWeekBalanceAccumulators_kW)
                    .get(OL_EnergyCarriers.HEAT)
                );
                if (heatWeek == null) {
                    return null;
                }
                double[] dhWeek = device(OL_AssetFlowCategories.districtHeatDelivery_kW);
                return splitResidualHeat(cut.of(heatWeek), dhWeek);
            }

            @Override
            public double[] balance() {
                double[] week_kW = series((summer
                        ? data.am_summerWeekBalanceAccumulators_kW
                        : data.am_winterWeekBalanceAccumulators_kW)
                    .get(OL_EnergyCarriers.ELECTRICITY)
                );
                return week_kW == null ? new double[cut.steps()] : cut.of(week_kW);
            }
        };
        List<ProfilesMember> memberParts = new ArrayList<>();
        for (GridConnection member : members) {
            J_RapidRunData memberData = member.getRapidRunData();
            memberParts.add(
                    memberPart(member, labels, cut.steps(), memberData == null ? null : category -> {
                        double[] week_kW = series((summer
                        ? memberData.am_assetFlowsSummerWeek_kW
                        : memberData.am_assetFlowsWinterWeek_kW)
                            .get(category)
                        );
                        return week_kW == null ? null : cut.of(week_kW);
                    }, memberData)
            );
        }
        return window(period, start_h, hours, timeStep_h, data, source, memberParts);
    }

    /**
     * Where a fixed week starts, counted from the start of the run.
     */
    private static double weekStart_h(double startOfWeek_h, J_TimeParameters timeParameters) {
        double start_h = startOfWeek_h - timeParameters.getRunStartTime_h();
        return start_h < 0 ? start_h + 8760 : start_h;
    }

    // ---- one window ---------------------------------------------------------------------------------------------
    /**
     * What a window reads its series from: a stretch of the year, or one of the model's fixed weeks.
     */
    private interface WindowSource {
        double[] device(OL_AssetFlowCategories category);

        double[] carrier(OL_EnergyCarriers carrier, AssetFlowSide side);

        double[][] externalHeat();

        double[] balance();
    }

    /**
     * The three stacks of a week or a day, the net line and the members' parts.
     */
    private static ProfilesWindow window(
            ProfilesPeriod period,
            double start_h,
            double hours,
            double timeStep_h,
            J_RapidRunData data,
            WindowSource source,
            List<ProfilesMember> members
    ) {
        List<ProfilesStack> stacks = new ArrayList<>();
        List<ProfilesSeries> electricityConsumption = new ArrayList<>();
        List<ProfilesSeries> electricityProduction = new ArrayList<>();
        List<ProfilesSeries> heatUse = new ArrayList<>();
        List<ProfilesSeries> allConsumption = new ArrayList<>();
        List<ProfilesSeries> allProduction = new ArrayList<>();
        boolean otherThanElectricity = false;
        for (OL_AssetFlowCategories category : data.assetsMetaData.activeAssetFlows) {
            AssetFlowCategory device = ResultsEnums.deviceOf(category);
            double[] values_kW = source.device(category);
            if (values_kW == null) {
                continue;
            }
            ProfilesSeries series = new ProfilesSeries.Device(device, rounded(values_kW), new Double[0]);
            boolean consumption = device.getSide() == AssetFlowSide.CONSUMPTION;
            if (device.getCarrier() == EnergyCarrier.ELECTRICITY) {
                (consumption ? electricityConsumption : electricityProduction).add(series);
            }
            if (isHeatUse(device)) {
                heatUse.add(series);
            }
            if (inAllCarriers(device)) {
                (consumption ? allConsumption : allProduction).add(series);
                otherThanElectricity |= device.getCarrier() != EnergyCarrier.ELECTRICITY;
            }
        }
        for (EnergyCarrier carrier : EnergyCarrier.values()) {
            if (carrier == EnergyCarrier.ELECTRICITY || carrier == EnergyCarrier.HEAT) {
                continue;
            }
            OL_EnergyCarriers engineCarrier = ResultsEnums.engineCarrierOf(carrier);
            if (data.activeConsumptionEnergyCarriers.contains(engineCarrier)) {
                double[] values_kW = source.carrier(engineCarrier, AssetFlowSide.CONSUMPTION);
                if (values_kW != null) {
                    allConsumption.add(new ProfilesSeries.Carrier(carrier, rounded(values_kW), new Double[0]));
                    otherThanElectricity = true;
                }
            }
            if (data.activeProductionEnergyCarriers.contains(engineCarrier)) {
                double[] values_kW = source.carrier(engineCarrier, AssetFlowSide.PRODUCTION);
                if (values_kW != null) {
                    allProduction.add(new ProfilesSeries.Carrier(carrier, rounded(values_kW), new Double[0]));
                    otherThanElectricity = true;
                }
            }
        }
        otherThanElectricity |= addExternalHeatSeries(allConsumption, allProduction, source.externalHeat());
        if (!electricityConsumption.isEmpty() || !electricityProduction.isEmpty()) {
            stacks.add(
                    new ProfilesStack(
                            CarrierSelection.ELECTRICITY,
                            timeStep_h,
                            sideOf(electricityConsumption, false),
                            sideOf(electricityProduction, false)
                    )
            );
        }
        if (!heatUse.isEmpty()) {
            stacks.add(
                    new ProfilesStack(
                            CarrierSelection.HEAT,
                            timeStep_h,
                            sideOf(heatUse, false),
                            sideOf(new ArrayList<>(), false)
                    )
            );
        }
        if (otherThanElectricity) {
            stacks.add(
                    new ProfilesStack(
                            CarrierSelection.ALL,
                            timeStep_h,
                            sideOf(allConsumption, false),
                            sideOf(allProduction, false)
                    )
            );
        }
        return new ProfilesWindow(
                period,
                start_h,
                hours,
                stacks.toArray(new ProfilesStack[0]),
                boxed(source.balance()),
                members.toArray(new ProfilesMember[0])
        );
    }

    /**
     * A side of a stack: its series and their total per time step (and per day, when there are daily values).
     */
    private static ProfilesSide sideOf(List<ProfilesSeries> series, boolean withDaily) {
        return new ProfilesSide(
                series.toArray(new ProfilesSeries[0]),
                totalOf(series, false),
                withDaily ? totalOf(series, true) : new Double[0]
        );
    }

    private static Double[] totalOf(List<ProfilesSeries> series, boolean daily) {
        int length = 0;
        for (ProfilesSeries one : series) {
            length = Math.max(length, (daily ? one.getDaily_kW() : one.getKW()).length);
        }
        double[] total_kW = new double[length];
        for (ProfilesSeries one : series) {
            Double[] values_kW = daily ? one.getDaily_kW() : one.getKW();
            for (int i = 0; i < values_kW.length; i++) {
                total_kW[i] += values_kW[i];
            }
        }
        return rounded(total_kW);
    }

    // ---- members of a group -----------------------------------------------------------------------------------
    /**
     * One member's electricity used and produced over the window, the sum of its own devices.
     */
    private static ProfilesMember memberPart(
            GridConnection member,
            Map<String, String> labels,
            int steps,
            java.util.function.Function<OL_AssetFlowCategories, double[]> deviceSeries,
            J_RapidRunData memberData
    ) {
        double[] consumption_kW = new double[steps];
        double[] production_kW = new double[steps];
        if (deviceSeries != null && memberData != null) {
            for (OL_AssetFlowCategories category : memberData.assetsMetaData.activeAssetFlows) {
                AssetFlowCategory device = ResultsEnums.deviceOf(category);
                if (device.getCarrier() != EnergyCarrier.ELECTRICITY) {
                    continue;
                }
                double[] values_kW = deviceSeries.apply(category);
                if (values_kW == null) {
                    continue;
                }
                if (device.getSide() == AssetFlowSide.CONSUMPTION) {
                    consumption_kW = plus(consumption_kW, values_kW);
                } else {
                    production_kW = plus(production_kW, values_kW);
                }
            }
        }
        return new ProfilesMember(
                member.p_gridConnectionID,
                labels.get(member.p_gridConnectionID),
                rounded(consumption_kW),
                rounded(production_kW)
        );
    }

    /**
     * What each member is called. Two members with the same name get their id after it.
     */
    private static Map<String, String> memberLabels(List<GridConnection> members) {
        Map<String, Integer> count = new HashMap<>();
        for (GridConnection member : members) {
            count.merge(member.getDisplayName(), 1, Integer::sum);
        }
        Map<String, String> labels = new HashMap<>();
        for (GridConnection member : members) {
            String name = member.getDisplayName();
            labels.put(
                    member.p_gridConnectionID,
                    count.get(name) > 1 ? name + " (" + member.p_gridConnectionID + ")" : name
            );
        }
        return labels;
    }

    // ---- the year balance per carrier, for the export ------------------------------------------------------------
    /**
     * Every carrier's year balance, in the carriers' own order. Heat counts only when it comes from a heat
     * network; a heat asset alone also keeps a heat balance, which is not a carrier taken from outside.
     */
    private static CarrierBalance[] carrierBalances(J_RapidRunData data, J_TimeParameters timeParameters) {
        double duration_h = timeParameters.getRunEndTime_h() - timeParameters.getRunStartTime_h();
        boolean heatNetwork = ChartUtil.hasHeatNetwork(data);
        List<CarrierBalance> balances = new ArrayList<>();
        for (EnergyCarrier carrier : EnergyCarrier.values()) {
            OL_EnergyCarriers engineCarrier = ResultsEnums.engineCarrierOf(carrier);
            if (!data.activeEnergyCarriers.contains(engineCarrier)
                    || (carrier == EnergyCarrier.HEAT && !heatNetwork)) {
                continue;
            }
            double[] balance_kW = series(data.am_totalBalanceAccumulators_kW.get(engineCarrier));
            if (balance_kW == null || balance_kW.length == 0) {
                continue;
            }
            balances.add(new CarrierBalance(carrier, rounded(balance_kW), ChartUtil.finiteOrNull(duration_h / balance_kW.length)));
        }
        return balances.toArray(new CarrierBalance[0]);
    }

    // ---- small helpers ------------------------------------------------------------------------------------------
    /**
     * Heat use: space heating and hot water.
     */
    private static boolean isHeatUse(AssetFlowCategory device) {
        return device == AssetFlowCategory.spaceHeating_kW || device == AssetFlowCategory.hotWaterConsumption_kW;
    }

    /**
     * The devices that stand in the stack of every carrier together: the electric ones, heat delivered by a
     * heat network and solar heat. Heat use itself is left out there, because the fuel it is made from already
     * counts as a carrier.
     */
    private static boolean inAllCarriers(AssetFlowCategory device) {
        return device.getCarrier() == EnergyCarrier.ELECTRICITY
                || device == AssetFlowCategory.districtHeatDelivery_kW
                || device == AssetFlowCategory.ptProductionHeat_kW;
    }

    private static double[][] externalHeatYearSides(
            J_RapidRunData data,
            J_AccumulatorMap<OL_AssetFlowCategories> flows
    ) {
        if (!ChartUtil.hasHeatNetwork(data)) {
            return null;
        }
        double[] heatBalanceDaily_kW = dailyAveragesOf(data.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.HEAT));
        if (heatBalanceDaily_kW == null) {
            return null;
        }
        double[] dhDaily_kW = data.assetsMetaData != null
                && data.assetsMetaData.activeAssetFlows != null
                && data.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.districtHeatDelivery_kW)
                ? dailyAveragesOf(flows.get(OL_AssetFlowCategories.districtHeatDelivery_kW))
                : null;
        return splitResidualHeat(heatBalanceDaily_kW, dhDaily_kW);
    }

    private static double[][] splitResidualHeat(double[] heatBalance_kW, double[] coveredByDeliverySets_kW) {
        double[] cons = new double[heatBalance_kW.length];
        double[] prod = new double[heatBalance_kW.length];
        boolean hasCons = false;
        boolean hasProd = false;
        for (int i = 0; i < heatBalance_kW.length; i++) {
            double dh = coveredByDeliverySets_kW != null && i < coveredByDeliverySets_kW.length
                    ? coveredByDeliverySets_kW[i]
                    : 0.0;
            double remainingImport = Math.max(0.0, heatBalance_kW[i] - dh);
            double netExport = Math.max(0.0, -heatBalance_kW[i]);
            cons[i] = remainingImport;
            prod[i] = netExport;
            hasCons |= remainingImport > HEAT_POWER_EPSILON_KW;
            hasProd |= netExport > HEAT_POWER_EPSILON_KW;
        }
        if (!hasCons && !hasProd) {
            return null;
        }
        return new double[][] {hasCons ? cons : null, hasProd ? prod : null};
    }

    private static boolean addExternalHeatSeries(
            List<ProfilesSeries> consumption,
            List<ProfilesSeries> production,
            double[][] sides
    ) {
        if (sides == null) {
            return false;
        }
        boolean added = false;
        if (sides[0] != null && hasFlowAbove(sides[0], HEAT_POWER_EPSILON_KW)) {
            consumption.add(new ProfilesSeries.Carrier(EnergyCarrier.HEAT, rounded(sides[0]), new Double[0]));
            added = true;
        }
        if (sides[1] != null && hasFlowAbove(sides[1], HEAT_POWER_EPSILON_KW)) {
            production.add(new ProfilesSeries.Carrier(EnergyCarrier.HEAT, rounded(sides[1]), new Double[0]));
            added = true;
        }
        return added;
    }

    private static boolean hasFlowAbove(double[] values_kW, double threshold_kW) {
        for (double v : values_kW) {
            if (v > threshold_kW) {
                return true;
            }
        }
        return false;
    }

    private static double[] series(ZeroAccumulator accumulator) {
        return accumulator == null || !accumulator.hasTimeSeries ? null : accumulator.getTimeSeries_kW();
    }

    private static double[] dailyAveragesOf(ZeroAccumulator accumulator) {
        if (accumulator == null || !accumulator.hasTimeSeries) {
            return null;
        }
        if (accumulator.getSignalResolution_h() >= HOURS_PER_DAY) {
            return accumulator.getTimeSeries_kW();
        }
        var dataSet = accumulator.getDataSet(0.0, HOURS_PER_DAY);
        double[] daily_kW = new double[dataSet.size()];
        for (int i = 0; i < daily_kW.length; i++) {
            daily_kW[i] = dataSet.getY(i);
        }
        return daily_kW;
    }

    private static double[] plus(double[] sum, double[] values) {
        double[] out = new double[Math.max(sum.length, values.length)];
        for (int i = 0; i < out.length; i++) {
            out[i] = (i < sum.length ? sum[i] : 0.0) + (i < values.length ? values[i] : 0.0);
        }
        return out;
    }

    /**
     * A copy rounded to one watt. The year per time step is the largest part of the answer, and nothing a
     * chart can draw is finer than that. A copy, because the engine's own series must stay as they are.
     */
    private static Double[] rounded(double[] values) {
        Double[] out = new Double[values.length];
        for (int i = 0; i < values.length; i++) {
            out[i] = Double.isFinite(values[i]) ? Math.round(values[i] * 1000.0) / 1000.0 : values[i];
        }
        return out;
    }

    private static Double[] boxed(double[] values) {
        Double[] out = new Double[values.length];
        for (int i = 0; i < values.length; i++) {
            out[i] = values[i];
        }
        return out;
    }
}
