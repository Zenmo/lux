package energy.lux.uiservices.charts;

import energy.lux.dto.AssetFlowCategory;
import energy.lux.dto.AssetFlowSide;
import energy.lux.dto.CarrierBalance;
import energy.lux.dto.CarrierSelection;
import energy.lux.dto.EnergyCarrier;
import energy.lux.dto.EnergyTotal;
import energy.lux.dto.Profiles;
import energy.lux.dto.ProfilesConnection;
import energy.lux.dto.ProfilesMember;
import energy.lux.dto.ProfilesPeriod;
import energy.lux.dto.ProfilesReading;
import energy.lux.dto.ProfilesSeries;
import energy.lux.dto.ProfilesSide;
import energy.lux.dto.ProfilesStack;
import energy.lux.dto.ProfilesWindow;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.datastructures.ZeroAccumulator;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.utils.LUXMath;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The numbers of the profile charts: what is used and what is produced over time, per device or per carrier,
 * for the year and for the weeks and days around the highest offtake and the highest feed-in.
 *
 * A peak week or peak day is cut out of the same year data the year chart draws, so zooming in on the year
 * shows the same picture. Without a full year of data per quarter hour the model only keeps its fixed summer
 * and winter week, and those are served instead.
 *
 * For every period there are electricity per device, heat use, and two stacks of every carrier together: the
 * final energy used and the primary energy produced, and what is imported and exported per carrier (see
 * [importExportStack]). Other carriers than electricity, and the final and primary energy, are only kept per day
 * over the year, so in those stacks they are daily averages. Each side of a stack comes with its total.
 *
 * A small group of connections also gets each connection's own part of every Consumptie/Productie stack: the
 * same stack read from that connection's own results, each side summed (see [memberParts]). Worked out on every
 * request, nothing is kept.
 */
public final class ProfilesChart {
    private static final double HOURS_PER_DAY = 24.0;
    private static final double HOURS_PER_WEEK = 7 * HOURS_PER_DAY;
    /**
     * The most connections a group is shown apart for: the interface offers its switch for the same number. With
     * more the bands get too thin to read, and every connection adds series of its own to the answer.
     */
    public static final int MAX_CONNECTIONS_APART = 6;

    private ProfilesChart() {
    }

    /**
     * The profiles of the area, a connection or a group. [members] is empty unless this is a group, and holds
     * the connections that take part in the run.
     */
    public static Profiles of(J_RapidRunData data, J_TimeParameters timeParameters, List<GridConnection> members) {
        ProfilesConnection[] connections = connectionsOf(members);
        ZeroAccumulator balance = data.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY);
        if (balance == null || !balance.hasTimeSeries) {
            return new Profiles(new ProfilesWindow[0], new CarrierBalance[0], connections);
        }
        double timeStep_h = timeParameters.getTimeStep_h();
        // A run shorter than a week or a day gives one window over the whole run.
        double week_h = Math.min(HOURS_PER_WEEK, balance.getDuration());
        double day_h = Math.min(HOURS_PER_DAY, balance.getDuration());
        List<Member> apart = membersApart(members);
        List<ProfilesWindow> windows = new ArrayList<>();
        windows.add(yearWindow(data, apart));
        if (data.getStoreTotalAssetFlows()) {
            double highestOfftake_h = data.getHighestBalanceTime_h(OL_EnergyCarriers.ELECTRICITY);
            double highestFeedin_h = data.getLowestBalanceTime_h(OL_EnergyCarriers.ELECTRICITY);
            windows.add(yearCut(ProfilesPeriod.PEAK_WEEK_DELIVERY, data.getPeakWeekStart_h(highestOfftake_h), week_h, data, timeStep_h, apart));
            windows.add(yearCut(ProfilesPeriod.PEAK_WEEK_FEEDIN, data.getPeakWeekStart_h(highestFeedin_h), week_h, data, timeStep_h, apart));
            windows.add(yearCut(ProfilesPeriod.PEAK_DAY_DELIVERY, data.getPeakDayStart_h(highestOfftake_h), day_h, data, timeStep_h, apart));
            windows.add(yearCut(ProfilesPeriod.PEAK_DAY_FEEDIN, data.getPeakDayStart_h(highestFeedin_h), day_h, data, timeStep_h, apart));
        } else {
            windows.addAll(fixedWeeks(data, timeParameters, apart));
        }
        return new Profiles(windows.toArray(new ProfilesWindow[0]), carrierBalances(data, timeParameters), connections);
    }

    /**
     * The profiles of a grid node: only its net balance, around its own highest offtake and highest feed-in.
     * Null balance (no year run yet) gives no periods.
     */
    public static Profiles ofGridNode(ZeroAccumulator balance, J_TimeParameters timeParameters) {
        if (balance == null || !balance.hasTimeSeries) {
            return new Profiles(new ProfilesWindow[0], new CarrierBalance[0], new ProfilesConnection[0]);
        }
        double timeStep_h = timeParameters.getTimeStep_h();
        double[] balance_kW = balance.getTimeSeries_kW();
        double duration_h = balance.getDuration();
        double week_h = Math.min(HOURS_PER_WEEK, duration_h);
        double day_h = Math.min(HOURS_PER_DAY, duration_h);
        double highestOfftake_h = LUXMath.indexOfMax(balance_kW) * timeStep_h;
        double highestFeedin_h = LUXMath.indexOfMin(balance_kW) * timeStep_h;
        List<ProfilesWindow> windows = new ArrayList<>();
        windows.add(new ProfilesWindow(ProfilesPeriod.YEAR, 0.0, duration_h, new ProfilesStack[0], new Double[0]));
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
        return new Profiles(windows.toArray(new ProfilesWindow[0]), new CarrierBalance[0], new ProfilesConnection[0]);
    }

    // ---- the year ---------------------------------------------------------------------------------------------
    /**
     * The whole year. Electricity and heat are served per time step and as daily averages, for the switch
     * between the two; every carrier together is daily averages only, and so is each connection's own part. The
     * net line of the year is the results' own year balance, so it is not repeated here.
     */
    private static ProfilesWindow yearWindow(J_RapidRunData data, List<Member> apart) {
        double duration_h = data.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getDuration();
        int days = (int) Math.ceil(duration_h / HOURS_PER_DAY - 1e-9);
        List<MemberSource> members = new ArrayList<>();
        for (Member member : apart) {
            members.add(new MemberSource(member, member.data() == null ? null : yearDailySource(member.data())));
        }
        List<ProfilesStack> stacks = new ArrayList<>();
        for (CarrierSelection carrier : List.of(CarrierSelection.ELECTRICITY, CarrierSelection.HEAT)) {
            ProfilesStack stack = yearStack(carrier, data, memberParts(carrier, members, days, HOURS_PER_DAY));
            if (stack != null) {
                stacks.add(stack);
            }
        }
        ProfilesStack allEnergy = consumptionProduction(CarrierSelection.ALL, data, yearDailySource(data), HOURS_PER_DAY, members, days);
        if (allEnergy != null) {
            stacks.add(allEnergy);
        }
        // Electricity's balance is kept per time step and the other carriers' per day, so each is averaged per
        // day on its own: the import of a day is the average of what came in, not what is left after netting.
        ProfilesStack allCarriers = importExportStack(data, HOURS_PER_DAY, carrier -> {
            ZeroAccumulator balance = data.am_totalBalanceAccumulators_kW.get(carrier);
            if (balance == null || !balance.hasTimeSeries) {
                return null;
            }
            int stepsPerDay = (int) Math.max(1, Math.round(HOURS_PER_DAY / balance.getSignalResolution_h()));
            return ImportExport.of(balance.getTimeSeries_kW(), stepsPerDay);
        });
        if (allCarriers != null) {
            stacks.add(allCarriers);
        }
        return new ProfilesWindow(ProfilesPeriod.YEAR, 0.0, duration_h, stacks.toArray(new ProfilesStack[0]), new Double[0]);
    }

    /**
     * One stack over the year: the devices of [carrier], per time step and as daily averages.
     */
    private static ProfilesStack yearStack(CarrierSelection carrier, J_RapidRunData data, ProfilesMember[] members) {
        List<ProfilesSeries> consumption = new ArrayList<>();
        List<ProfilesSeries> production = new ArrayList<>();
        double resolution_h = HOURS_PER_DAY;
        for (OL_AssetFlowCategories category : data.assetsMetaData.activeAssetFlows) {
            AssetFlowCategory device = ResultsEnums.deviceOf(category);
            ZeroAccumulator accumulator = data.am_assetFlowsAccumulators_kW.get(category);
            if (!inStack(carrier, device) || accumulator == null || !accumulator.hasTimeSeries) {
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
        return new ProfilesStack(
                carrier,
                resolution_h,
                sideOf(consumption, withDaily),
                sideOf(production, withDaily),
                ProfilesReading.CONSUMPTION_PRODUCTION,
                members
        );
    }

    /**
     * The year as daily averages, which is what a connection's own part of a year stack is drawn from. It has no
     * balances: those are not split per connection.
     */
    private static WindowSource yearDailySource(J_RapidRunData data) {
        return new WindowSource() {
            @Override
            public double[] device(OL_AssetFlowCategories category) {
                return dailyAveragesOf(data.am_assetFlowsAccumulators_kW.get(category));
            }

            @Override
            public double[] energy(EnergyTotal energy) {
                return series(yearEnergyOf(data, energy));
            }

            @Override
            public double[] carrierBalance(OL_EnergyCarriers carrier) {
                return null;
            }

            @Override
            public double[] balance() {
                return new double[0];
            }
        };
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
            List<Member> apart
    ) {
        Cut cut = Cut.of(start_h, hours, timeStep_h);
        List<MemberSource> members = new ArrayList<>();
        for (Member member : apart) {
            members.add(new MemberSource(member, member.data() == null ? null : yearCutSource(member.data(), cut)));
        }
        return window(period, start_h, hours, timeStep_h, cut.steps(), data, yearCutSource(data, cut), members);
    }

    /**
     * The series of [data] over [cut] of the year.
     */
    private static WindowSource yearCutSource(J_RapidRunData data, Cut cut) {
        return new WindowSource() {
            @Override
            public double[] device(OL_AssetFlowCategories category) {
                double[] year_kW = series(data.am_assetFlowsAccumulators_kW.get(category));
                return year_kW == null ? null : cut.of(year_kW);
            }

            @Override
            public double[] energy(EnergyTotal energy) {
                double[] daily_kW = series(yearEnergyOf(data, energy));
                return daily_kW == null ? null : cut.ofDaily(daily_kW);
            }

            @Override
            public double[] carrierBalance(OL_EnergyCarriers carrier) {
                ZeroAccumulator balance = data.am_totalBalanceAccumulators_kW.get(carrier);
                if (balance == null || !balance.hasTimeSeries) {
                    return null;
                }
                // Electricity is kept per time step, the other carriers per day.
                return balance.getSignalResolution_h() >= HOURS_PER_DAY
                        ? cut.ofDaily(balance.getTimeSeries_kW())
                        : cut.of(balance.getTimeSeries_kW());
            }

            @Override
            public double[] balance() {
                return cut.of(data.am_totalBalanceAccumulators_kW
                    .get(OL_EnergyCarriers.ELECTRICITY)
                    .getTimeSeries_kW());
            }
        };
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
        return new ProfilesWindow(period, start_h, hours, new ProfilesStack[0], boxed(cut.of(balance_kW)));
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
            List<Member> apart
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
                fixedWeek(ProfilesPeriod.SUMMER_WEEK, summerStart_h, HOURS_PER_WEEK, 0, true, data, timeStep_h, apart),
                fixedWeek(ProfilesPeriod.WINTER_WEEK, winterStart_h, HOURS_PER_WEEK, 0, false, data, timeStep_h, apart),
                fixedWeek(
                        ProfilesPeriod.SUMMER_DAY,
                        summerStart_h + summerDay * HOURS_PER_DAY,
                        HOURS_PER_DAY,
                        summerDay * HOURS_PER_DAY,
                        true,
                        data,
                        timeStep_h,
                        apart
                ),
                fixedWeek(
                        ProfilesPeriod.WINTER_DAY,
                        winterStart_h + winterDay * HOURS_PER_DAY,
                        HOURS_PER_DAY,
                        winterDay * HOURS_PER_DAY,
                        false,
                        data,
                        timeStep_h,
                        apart
                )
        );
    }

    /**
     * A fixed week, or a day of it [offset_h] into the week, from the model's own week records.
     */
    private static ProfilesWindow fixedWeek(
            ProfilesPeriod period,
            double start_h,
            double hours,
            double offset_h,
            boolean summer,
            J_RapidRunData data,
            double timeStep_h,
            List<Member> apart
    ) {
        Cut cut = Cut.of(offset_h, hours, timeStep_h);
        List<MemberSource> members = new ArrayList<>();
        for (Member member : apart) {
            members.add(new MemberSource(member, member.data() == null ? null : fixedWeekSource(member.data(), cut, summer)));
        }
        return window(period, start_h, hours, timeStep_h, cut.steps(), data, fixedWeekSource(data, cut, summer), members);
    }

    /**
     * The series of [data] over [cut] of its own summer or winter week record.
     */
    @SuppressWarnings("unchecked")
    private static WindowSource fixedWeekSource(J_RapidRunData data, Cut cut, boolean summer) {
        return new WindowSource() {
            @Override
            public double[] device(OL_AssetFlowCategories category) {
                double[] week_kW =
                        series((summer ? data.am_assetFlowsSummerWeek_kW : data.am_assetFlowsWinterWeek_kW)
                    .get(category)
                );
                return week_kW == null ? null : cut.of(week_kW);
            }

            @Override
            public double[] energy(EnergyTotal energy) {
                ZeroAccumulator week = switch (energy) {
                    case FINAL_ENERGY_CONSUMPTION -> summer
                            ? data.acc_summerWeekFinalEnergyConsumption_kW
                            : data.acc_winterWeekFinalEnergyConsumption_kW;
                    case PRIMARY_ENERGY_PRODUCTION -> summer
                            ? data.acc_summerWeekEnergyProduction_kW
                            : data.acc_winterWeekEnergyProduction_kW;
                };
                double[] week_kW = series(week);
                return week_kW == null ? null : cut.of(week_kW);
            }

            @Override
            public double[] carrierBalance(OL_EnergyCarriers carrier) {
                double[] week_kW = series((summer
                        ? data.am_summerWeekBalanceAccumulators_kW
                        : data.am_winterWeekBalanceAccumulators_kW)
                    .get(carrier)
                );
                return week_kW == null ? null : cut.of(week_kW);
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
     * What a window reads its series from: a stretch of the year, the year as daily averages, or one of the
     * model's fixed weeks.
     */
    private interface WindowSource {
        /**
         * A device's flow over the window, or null when the model keeps none.
         */
        double[] device(OL_AssetFlowCategories category);

        /**
         * The final energy consumption or primary energy production over the window, or null when the model keeps
         * none.
         */
        double[] energy(EnergyTotal energy);

        /**
         * A carrier's balance over the window, per time step (+ = imported, − = exported), or null when the model
         * keeps none.
         */
        double[] carrierBalance(OL_EnergyCarriers carrier);

        /**
         * The electricity balance over the window: the net line.
         */
        double[] balance();
    }

    /**
     * The stacks of a week or a day, with each connection's own parts, and the net line.
     */
    private static ProfilesWindow window(
            ProfilesPeriod period,
            double start_h,
            double hours,
            double timeStep_h,
            int steps,
            J_RapidRunData data,
            WindowSource source,
            List<MemberSource> members
    ) {
        List<ProfilesStack> stacks = new ArrayList<>();
        for (CarrierSelection carrier : List.of(CarrierSelection.ELECTRICITY, CarrierSelection.HEAT, CarrierSelection.ALL)) {
            ProfilesStack stack = consumptionProduction(carrier, data, source, timeStep_h, members, steps);
            if (stack != null) {
                stacks.add(stack);
            }
        }
        ProfilesStack allCarriers = importExportStack(data, timeStep_h, carrier -> {
            double[] balance_kW = source.carrierBalance(carrier);
            return balance_kW == null ? null : ImportExport.of(balance_kW, 1);
        });
        if (allCarriers != null) {
            stacks.add(allCarriers);
        }
        return new ProfilesWindow(period, start_h, hours, stacks.toArray(new ProfilesStack[0]), boxed(source.balance()));
    }

    // ---- Consumptie/Productie ------------------------------------------------------------------------------------
    /**
     * The series on the two sides of one stack.
     */
    private record Sides(List<ProfilesSeries> consumption, List<ProfilesSeries> production) {
        boolean isEmpty() {
            return consumption.isEmpty() && production.isEmpty();
        }
    }

    /**
     * The Consumptie/Productie stack of [carrier] read from [source], with each connection's own part; null when
     * the stack has no series at all.
     */
    private static ProfilesStack consumptionProduction(
            CarrierSelection carrier,
            J_RapidRunData data,
            WindowSource source,
            double resolution_h,
            List<MemberSource> members,
            int points
    ) {
        Sides sides = sidesOf(carrier, data, source);
        if (sides.isEmpty()) {
            return null;
        }
        return new ProfilesStack(
                carrier,
                resolution_h,
                sideOf(sides.consumption(), false),
                sideOf(sides.production(), false),
                ProfilesReading.CONSUMPTION_PRODUCTION,
                memberParts(carrier, members, points, resolution_h)
        );
    }

    /**
     * What the stack of [carrier] holds, read from [source]: electricity per device, heat use per kind of use, or
     * for every carrier together one series on each side, the final energy the assets use on top and the primary
     * energy produced below. Adding up each carrier's use and production there would count energy twice where one
     * carrier is made from another. A final or primary series that is zero throughout is left out.
     */
    private static Sides sidesOf(CarrierSelection carrier, J_RapidRunData data, WindowSource source) {
        List<ProfilesSeries> consumption = new ArrayList<>();
        List<ProfilesSeries> production = new ArrayList<>();
        if (carrier == CarrierSelection.ALL) {
            for (EnergyTotal energy : EnergyTotal.values()) {
                double[] values_kW = source.energy(energy);
                if (values_kW == null) {
                    continue;
                }
                Double[] rounded_kW = rounded(values_kW);
                if (!crosses(rounded_kW)) {
                    continue;
                }
                (energy.getSide() == AssetFlowSide.CONSUMPTION ? consumption : production)
                    .add(new ProfilesSeries.Energy(energy, rounded_kW, new Double[0]));
            }
            return new Sides(consumption, production);
        }
        for (OL_AssetFlowCategories category : data.assetsMetaData.activeAssetFlows) {
            AssetFlowCategory device = ResultsEnums.deviceOf(category);
            if (!inStack(carrier, device)) {
                continue;
            }
            double[] values_kW = source.device(category);
            if (values_kW == null) {
                continue;
            }
            (device.getSide() == AssetFlowSide.CONSUMPTION ? consumption : production)
                .add(new ProfilesSeries.Device(device, rounded(values_kW), new Double[0]));
        }
        return new Sides(consumption, production);
    }

    /**
     * The devices in the stack of [carrier]: electricity's devices, or for heat what heat is used for and the ATES.
     */
    private static boolean inStack(CarrierSelection carrier, AssetFlowCategory device) {
        return carrier == CarrierSelection.ELECTRICITY
                ? device.getCarrier() == EnergyCarrier.ELECTRICITY
                : isInHeatStack(device);
    }

    /**
     * The year's final energy consumption or primary energy production, which the model keeps per day.
     */
    private static ZeroAccumulator yearEnergyOf(J_RapidRunData data, EnergyTotal energy) {
        return switch (energy) {
            case FINAL_ENERGY_CONSUMPTION -> data.acc_dailyAverageFinalEnergyConsumption_kW;
            case PRIMARY_ENERGY_PRODUCTION -> data.acc_dailyAverageEnergyProduction_kW;
        };
    }

    // ---- every carrier together: what is imported and exported ------------------------------------------------
    /**
     * One carrier's import and export over a window: the positive and the negative part of its balance.
     */
    private record ImportExport(double[] import_kW, double[] export_kW) {
        /**
         * Both parts of [balance_kW], each averaged over every [stepsPerPoint] steps. Split before averaging, so a
         * day with both import and export keeps both.
         */
        static ImportExport of(double[] balance_kW, int stepsPerPoint) {
            int points = (balance_kW.length + stepsPerPoint - 1) / stepsPerPoint;
            double[] import_kW = new double[points];
            double[] export_kW = new double[points];
            for (int point = 0; point < points; point++) {
                int from = point * stepsPerPoint;
                int to = Math.min(balance_kW.length, from + stepsPerPoint);
                for (int i = from; i < to; i++) {
                    import_kW[point] += Math.max(0.0, balance_kW[i]);
                    export_kW[point] += Math.max(0.0, -balance_kW[i]);
                }
                import_kW[point] /= to - from;
                export_kW[point] /= to - from;
            }
            return new ImportExport(import_kW, export_kW);
        }
    }

    /**
     * The stack of every carrier together: per carrier what crosses the edge of the selection, with the import
     * as its upper side and the export as its lower side. It comes from each carrier's own balance, so energy
     * converted inside the selection (gas or electricity into heat, electricity into hydrogen) counts once, as the
     * carrier it came in as. Adding up what is used and produced would count it twice.
     *
     * A carrier stands on a side the way the totals of every carrier count it (TotalsChart): what the selection
     * consumes can be imported, what it produces can be exported. A side leaves out a carrier of which nothing
     * crosses; no stack when nothing crosses at all. Not split per connection.
     */
    private static ProfilesStack importExportStack(
            J_RapidRunData data,
            double resolution_h,
            Function<OL_EnergyCarriers, ImportExport> importExportOf
    ) {
        List<ProfilesSeries> imports = new ArrayList<>();
        List<ProfilesSeries> exports = new ArrayList<>();
        for (EnergyCarrier carrier : EnergyCarrier.values()) {
            OL_EnergyCarriers engineCarrier = ResultsEnums.engineCarrierOf(carrier);
            boolean consumed = data.activeConsumptionEnergyCarriers.contains(engineCarrier);
            boolean produced = data.activeProductionEnergyCarriers.contains(engineCarrier);
            if (!consumed && !produced) {
                continue;
            }
            ImportExport flows = importExportOf.apply(engineCarrier);
            if (flows == null) {
                continue;
            }
            Double[] import_kW = rounded(flows.import_kW());
            Double[] export_kW = rounded(flows.export_kW());
            boolean imported = consumed && crosses(import_kW);
            boolean exported = produced && crosses(export_kW);
            if (imported) {
                imports.add(new ProfilesSeries.Carrier(carrier, import_kW, new Double[0]));
            }
            if (exported) {
                exports.add(new ProfilesSeries.Carrier(carrier, export_kW, new Double[0]));
            }
        }
        if (imports.isEmpty() && exports.isEmpty()) {
            return null;
        }
        return new ProfilesStack(
                CarrierSelection.ALL,
                resolution_h,
                sideOf(imports, false),
                sideOf(exports, false),
                ProfilesReading.IMPORT_EXPORT,
                new ProfilesMember[0]
        );
    }

    /**
     * Whether anything flows: a value of at least the one watt the series are rounded to.
     */
    private static boolean crosses(Double[] values_kW) {
        for (Double value_kW : values_kW) {
            if (value_kW > 0.0) {
                return true;
            }
        }
        return false;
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
        return rounded(sumOf(series, length, daily));
    }

    /**
     * The series added up per point, over [points] points.
     */
    private static double[] sumOf(List<ProfilesSeries> series, int points, boolean daily) {
        double[] total_kW = new double[points];
        for (ProfilesSeries one : series) {
            Double[] values_kW = daily ? one.getDaily_kW() : one.getKW();
            for (int i = 0; i < points && i < values_kW.length; i++) {
                total_kW[i] += values_kW[i];
            }
        }
        return total_kW;
    }

    // ---- members of a group -----------------------------------------------------------------------------------
    /**
     * One connection of a group shown apart: its id, its name in the legend and its own results (null when it
     * has none).
     */
    private record Member(String id, String label, J_RapidRunData data) {
    }

    /**
     * A connection with the source its series are read from over the window at hand (null when it has none).
     */
    private record MemberSource(Member member, WindowSource source) {
    }

    /**
     * Every connection of a group with its name, however many there are: the export writes a sheet for each.
     */
    private static ProfilesConnection[] connectionsOf(List<GridConnection> members) {
        Map<String, String> labels = memberLabels(members);
        ProfilesConnection[] connections = new ProfilesConnection[members.size()];
        for (int i = 0; i < connections.length; i++) {
            String id = members.get(i).p_gridConnectionID;
            connections[i] = new ProfilesConnection(id, labels.get(id));
        }
        return connections;
    }

    /**
     * The connections of a group to show apart, in the group's order; none for a group of more than
     * [MAX_CONNECTIONS_APART] connections, or for anything that is not a group.
     */
    private static List<Member> membersApart(List<GridConnection> members) {
        if (members.size() < 2 || members.size() > MAX_CONNECTIONS_APART) {
            return List.of();
        }
        Map<String, String> labels = memberLabels(members);
        List<Member> apart = new ArrayList<>();
        for (GridConnection member : members) {
            apart.add(new Member(member.p_gridConnectionID, labels.get(member.p_gridConnectionID), member.getRapidRunData()));
        }
        return apart;
    }

    /**
     * Each connection's own part of the stack of [carrier]: the same stack read from the connection's own
     * results, each side summed, over [points] values of [resolution_h] hours. The parts add up to the group's
     * stack, because the group's results are the sum of its connections'.
     */
    private static ProfilesMember[] memberParts(
            CarrierSelection carrier,
            List<MemberSource> members,
            int points,
            double resolution_h
    ) {
        ProfilesMember[] parts = new ProfilesMember[members.size()];
        for (int i = 0; i < parts.length; i++) {
            MemberSource member = members.get(i);
            double[] consumption_kW = new double[points];
            double[] production_kW = new double[points];
            if (member.source() != null) {
                Sides sides = sidesOf(carrier, member.member().data(), member.source());
                consumption_kW = sumOf(sides.consumption(), points, false);
                production_kW = sumOf(sides.production(), points, false);
            }
            parts[i] = new ProfilesMember(
                    member.member().id(),
                    member.member().label(),
                    rounded(consumption_kW),
                    rounded(production_kW),
                    resolution_h
            );
        }
        return parts;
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
        boolean heatNetwork =
                data.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.districtHeatDelivery_kW);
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
     * The heat stack: space heating and hot water, and the heat an ATES takes in and gives out.
     */
    private static boolean isInHeatStack(AssetFlowCategory device) {
        return device == AssetFlowCategory.spaceHeating_kW
                || device == AssetFlowCategory.hotWaterConsumption_kW
                // || device == AssetFlowCategory.heatIntoATES_kW // is for now always zero. Enable when fixed.
                || device == AssetFlowCategory.heatOutOfATES_kW;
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
