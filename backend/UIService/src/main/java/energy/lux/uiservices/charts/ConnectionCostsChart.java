package energy.lux.uiservices.charts;

import energy.lux.dto.ConnectionCostBasis;
import energy.lux.dto.ConnectionCostBilling;
import energy.lux.dto.ConnectionCostPart;
import energy.lux.dto.ConnectionCostPartAmounts;
import energy.lux.dto.ConnectionCosts;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.LoadDurationCurves;
import energy.lux.engine.actors.EnergyCoop;
import energy.lux.engine.dataclasses.I_GridOperatorTariffs;
import energy.lux.engine.dataclasses.ConnectionMetaData;
import energy.lux.engine.dataclasses.RapidRunData;
import energy.lux.engine.datastructures.Accumulator;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_ConnectionSizeType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.utils.LUXMath;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The numbers of the connection costs chart: what the grid operator charges for the electricity connection
 * in a year, split in four cost parts, per month, with the amounts and prices behind them. For several
 * connections it gives their own bills added up, or the costs with a group contract (GTO). Next to them stand
 * the year amounts of the current situation. The shared type adds up the months. Worked out on every request,
 * nothing is kept.
 */
public final class ConnectionCostsChart {
    private static final int MONTHS_PER_YEAR = 12;
    private static final int HOURS_PER_YEAR = 8760;

    private ConnectionCostsChart() {
    }

    private record MonthlyOfftake(double[] offtake_kWh, double[] peak_kW) {
    }

    /**
     * What is charged in a year: the months of the four cost parts, the amounts and prices they follow from,
     * and the electricity taken from the grid in each month.
     */
    private record Bill(
            ConnectionCostBilling billing,
            Map<ConnectionCostPart, double[]> monthly_eur,
            ConnectionCostBasis basis,
            double[] monthlyOfftake_kWh
    ) {
        /** The amount of each cost part in the year: its months added up. */
        Map<ConnectionCostPart, Double> yearAmounts() {
            Map<ConnectionCostPart, Double> amounts = new EnumMap<>(ConnectionCostPart.class);
            monthly_eur.forEach((part, months_eur) -> amounts.put(part, LUXMath.sumArray(months_eur)));
            return amounts;
        }
    }

    /**
     * The chart of one connection. Null when the area has no tariff sheet or the connection no electricity
     * results. The current situation is left out when there is none to compare with.
     */
    public static ConnectionCosts of(EnergyModel energyModel, RapidRunData scenario, RapidRunData currentSituation) {
        I_GridOperatorTariffs tariffs = energyModel.averageGCData.economicAverageGC().getGridOperatorTariffs();
        if (tariffs == null || electricityBalanceOf(scenario) == null) {
            return null;
        }
        Bill bill = billOf(energyModel, tariffs, scenario);
        Map<ConnectionCostPart, Double> currentAmounts = null;
        if (currentSituation != null && electricityBalanceOf(currentSituation) != null) {
            currentAmounts = billOf(energyModel, tariffs, currentSituation).yearAmounts();
        }
        return chartOf(bill, currentAmounts, null, null, energyModel.averageGCData.economicAverageGC().getValueAddedTaxConnectionCosts_fr());
    }

    /**
     * The chart of a group of connections with a group contract (GTO). Null when the area has no tariff sheet
     * or the group has no large connection. A group contract is for large connections only, so small members
     * stay out of it; only their own total is carried along.
     *
     * <p>With a group contract every member keeps paying for its own physical connection and its own fixed
     * amount, at its own tariff group. The group pays for the capacity it contracts together and for its joint
     * peak of each month. Transport is counted on what every member takes from the grid itself. These prices
     * are those of the member with the largest contracted capacity.
     */
    public static ConnectionCosts ofGroup(EnergyModel energyModel, List<GridConnection> members) {
        I_GridOperatorTariffs tariffs = energyModel.averageGCData.economicAverageGC().getGridOperatorTariffs();
        if (tariffs == null) {
            return null;
        }
        List<RapidRunData> memberResults = resultsOf(largeConnectionsOf(members), member -> member.rapidRunData);
        ConnectionMetaData tariffGroup = tariffGroupOf(tariffs, memberResults);
        if (tariffGroup == null) {
            return null;
        }
        List<Bill> memberBills = billsOf(energyModel, tariffs, memberResults);
        Bill bill = groupBillOf(energyModel, tariffs, tariffGroup, memberResults, memberBills);
        List<RapidRunData> smallMemberResults = smallMemberResultsOf(members);
        if (smallMemberResults.isEmpty()) {
            return chartOf(bill, null, null, null, energyModel.averageGCData.economicAverageGC().getValueAddedTaxConnectionCosts_fr());
        }
        return chartOf(bill, null, smallMemberResults.size(), totalOf(addedUp(billsOf(energyModel, tariffs, smallMemberResults))), energyModel.averageGCData.economicAverageGC().getValueAddedTaxConnectionCosts_fr());
    }

    public static ConnectionCosts ofConnections(EnergyModel energyModel, List<GridConnection> connections, boolean withCurrentSituation) {
        I_GridOperatorTariffs tariffs = energyModel.averageGCData.economicAverageGC().getGridOperatorTariffs();
        if (tariffs == null) {
            return null;
        }
        List<Bill> bills = billsOf(energyModel, tariffs, resultsOf(connections, connection -> connection.rapidRunData));
        if (bills.isEmpty()) {
            return null;
        }
        Map<ConnectionCostPart, Double> currentAmounts = null;
        if (withCurrentSituation) {
            currentAmounts = addedUp(billsOf(energyModel, tariffs, resultsOf(connections, connection -> connection.originalRapidRunData)));
        }
        return chartOf(cumulativeBillOf(bills), currentAmounts, null, null, energyModel.averageGCData.economicAverageGC().getValueAddedTaxConnectionCosts_fr());
    }

    public static ConnectionCosts ofConnections(EnergyModel energyModel, List<GridConnection> connections, Function<GridConnection, RapidRunData> resultsOf) {
        I_GridOperatorTariffs tariffs = energyModel.averageGCData.economicAverageGC().getGridOperatorTariffs();
        if (tariffs == null) {
            return null;
        }
        List<Bill> bills = billsOf(energyModel, tariffs, resultsOf(connections, resultsOf));
        if (bills.isEmpty()) {
            return null;
        }
        return chartOf(cumulativeBillOf(bills), null, null, null, energyModel.averageGCData.economicAverageGC().getValueAddedTaxConnectionCosts_fr());
    }

    private static Bill cumulativeBillOf(List<Bill> bills) {
        Map<ConnectionCostPart, double[]> monthly_eur = new EnumMap<>(ConnectionCostPart.class);
        for (ConnectionCostPart part : ConnectionCostPart.values()) {
            monthly_eur.put(part, new double[MONTHS_PER_YEAR]);
        }
        double[] monthlyOfftake_kWh = new double[MONTHS_PER_YEAR];
        for (Bill bill : bills) {
            for (ConnectionCostPart part : ConnectionCostPart.values()) {
                double[] sum_eur = monthly_eur.get(part);
                double[] own_eur = bill.monthly_eur().get(part);
                for (int month = 0; month < MONTHS_PER_YEAR; month++) {
                    sum_eur[month] += own_eur[month];
                }
            }
            for (int month = 0; month < MONTHS_PER_YEAR; month++) {
                monthlyOfftake_kWh[month] += bill.monthlyOfftake_kWh()[month];
            }
        }
        return new Bill(
                ConnectionCostBilling.CUMULATIVE,
                monthly_eur,
                new ConnectionCostBasis(bills.size(), null, null, null, null, null, null, null, null),
                monthlyOfftake_kWh
        );
    }

    private static List<RapidRunData> smallMemberResultsOf(List<GridConnection> members) {
        List<GridConnection> smallMembers = new ArrayList<>(members);
        smallMembers.removeAll(largeConnectionsOf(members));
        return resultsOf(smallMembers, member -> member.rapidRunData);
    }

    private static ConnectionCosts chartOf(Bill bill, Map<ConnectionCostPart, Double> currentAmounts, Integer smallConnectionCount, Double smallConnections_eur, double vat_fr) {
        List<ConnectionCostPartAmounts> parts = new ArrayList<>();
        for (ConnectionCostPart part : ConnectionCostPart.values()) {
            parts.add(
                    new ConnectionCostPartAmounts(
                            part,
                            Arrays.stream(bill.monthly_eur().get(part)).boxed().toArray(Double[]::new),
                            currentAmounts == null ? null : ChartUtil.finiteOrNull(currentAmounts.get(part))
                    )
            );
        }
        return new ConnectionCosts(
                bill.billing(),
                parts.toArray(new ConnectionCostPartAmounts[0]),
                bill.basis(),
                smallConnectionCount,
                smallConnections_eur == null ? null : ChartUtil.finiteOrNull(smallConnections_eur),
                vat_fr
        );
    }

    /**
     * What one connection is charged on its own.
     */
    private static Bill billOf(EnergyModel energyModel, I_GridOperatorTariffs tariffs, RapidRunData rapidRunData) {
        ConnectionMetaData connection = rapidRunData.connectionMetaData;
        MonthlyOfftake monthlyOfftake = monthlyOfftakeOf(energyModel, electricityBalanceOf(rapidRunData));
        double[] monthlyOfftake_kWh = monthlyOfftake.offtake_kWh();
        double[] monthlyPeak_kW = monthlyOfftake.peak_kW();
        double offtake_kWh = LUXMath.sumArray(monthlyOfftake_kWh);
        double summedPeaks_kW = LUXMath.sumArray(monthlyPeak_kW);
        Map<ConnectionCostPart, double[]> monthly_eur = new EnumMap<>(ConnectionCostPart.class);

        double contractFixed_eurpyr = tariffs.getContractCapacityFixedCost_eurpyr(connection);
        double contractCharged_kW = tariffs.getContractCapacityCharged_kW(connection);
        double contractPrice_eurpkWpyr = tariffs.getContractCapacityPrice_eurpkWpyr(connection);
        monthly_eur.put(ConnectionCostPart.PHYSICAL_CONNECTION, spreadOverMonths(tariffs.getPhysicalCapacityCost_eurpyr(connection)));
        monthly_eur.put(ConnectionCostPart.FIXED_CONTRACT, spreadOverMonths(contractFixed_eurpyr + contractCharged_kW * contractPrice_eurpkWpyr));

        // A small connection pays a fixed amount for transport, whatever it takes from the grid. That amount
        // is spread over the months.
        double transportFixed_eur = tariffs.getTransportFixedCost_eurpyr(connection);
        double transportPrice_eurpkWh = tariffs.getTransportPrice_eurpkWh(connection);
        double peakPrice_eurpkWpmonth = tariffs.getMonthlyPeakPrice_eurpkWpmonth(connection);
        double[] monthlyTransport_eur = new double[MONTHS_PER_YEAR];
        double[] monthlyPeak_eur = new double[MONTHS_PER_YEAR];
        for (int month = 0; month < MONTHS_PER_YEAR; month++) {
            monthlyTransport_eur[month] = transportFixed_eur / MONTHS_PER_YEAR + monthlyOfftake_kWh[month] * transportPrice_eurpkWh;
            monthlyPeak_eur[month] = monthlyPeak_kW[month] * peakPrice_eurpkWpmonth;
        }
        monthly_eur.put(ConnectionCostPart.TRANSPORT, monthlyTransport_eur);
        monthly_eur.put(ConnectionCostPart.MONTHLY_PEAKS, monthlyPeak_eur);

        // A small connection pays fixed amounts only: there is no capacity, offtake or peak to show.
        boolean small = connection.getConnectionSizeType() == OL_ConnectionSizeType.SMALL_CONNECTION;
        ConnectionCostBilling billing = small ? ConnectionCostBilling.SMALL_CONNECTION : ConnectionCostBilling.LARGE_CONNECTION;
        ConnectionCostBasis basis = new ConnectionCostBasis(null, ChartUtil.finiteOrNull(connection.getPhysicalCapacity_kW()), ChartUtil.finiteOrNull(contractFixed_eurpyr), small ? null : ChartUtil.finiteOrNull(contractCharged_kW), small ? null : ChartUtil.finiteOrNull(contractPrice_eurpkWpyr), small ? null : ChartUtil.finiteOrNull(offtake_kWh), small ? null : ChartUtil.finiteOrNull(transportPrice_eurpkWh), small ? null : ChartUtil.finiteOrNull(summedPeaks_kW), small ? null : ChartUtil.finiteOrNull(peakPrice_eurpkWpmonth));
        return new Bill(billing, monthly_eur, basis, monthlyOfftake_kWh);
    }

    /**
     * What a group is charged with a group contract. The fixed amounts are each member's own; the other prices
     * are those of one tariff group.
     */
    private static Bill groupBillOf(
            EnergyModel energyModel,
            I_GridOperatorTariffs tariffs,
            ConnectionMetaData tariffGroup,
            List<RapidRunData> memberResults,
            List<Bill> memberBills
    ) {
        Map<ConnectionCostPart, double[]> monthly_eur = new EnumMap<>(ConnectionCostPart.class);

        // Every member its own physical connection, and what it takes from the grid itself.
        double physical_eur = 0.0;
        double[] monthlyOfftake_kWh = new double[MONTHS_PER_YEAR];
        for (Bill member : memberBills) {
            physical_eur += member.yearAmounts().get(ConnectionCostPart.PHYSICAL_CONNECTION);
            for (int month = 0; month < MONTHS_PER_YEAR; month++) {
                monthlyOfftake_kWh[month] += member.monthlyOfftake_kWh()[month];
            }
        }
        monthly_eur.put(ConnectionCostPart.PHYSICAL_CONNECTION, spreadOverMonths(physical_eur));

        // Each member's own fixed amount, and the capacity the group contracts together.
        double membersFixed_eurpyr = 0.0;
        for (RapidRunData member : memberResults) {
            membersFixed_eurpyr += tariffs.getContractCapacityFixedCost_eurpyr(member.connectionMetaData);
        }
        double contractPrice_eurpkWpyr = tariffs.getContractCapacityPrice_eurpkWpyr(tariffGroup);
        double[] jointBalance_kW = jointBalanceOf(memberResults);
        double groupContract_kW = EnergyCoop.getGroupContractDeliveryCapacity_kW(new LoadDurationCurves(jointBalance_kW, energyModel.timeParameters), energyModel.timeParameters);
        double contract_eur = membersFixed_eurpyr + groupContract_kW * contractPrice_eurpkWpyr;
        monthly_eur.put(ConnectionCostPart.FIXED_CONTRACT, spreadOverMonths(contract_eur));

        double transportPrice_eurpkWh = tariffs.getTransportPrice_eurpkWh(tariffGroup);

        // The joint peak of each month: the members' offtake and feed-in set off against each other.
        double peakPrice_eurpkWpmonth = tariffs.getMonthlyPeakPrice_eurpkWpmonth(tariffGroup);
        double[] monthlyPeak_kW = monthlyOfftakeOf(energyModel, jointBalance_kW, electricityBalanceOf(memberResults.get(0)).getSignalResolution_h()).peak_kW();
        double[] monthlyTransport_eur = new double[MONTHS_PER_YEAR];
        double[] monthlyPeak_eur = new double[MONTHS_PER_YEAR];
        for (int month = 0; month < MONTHS_PER_YEAR; month++) {
            monthlyTransport_eur[month] = monthlyOfftake_kWh[month] * transportPrice_eurpkWh;
            monthlyPeak_eur[month] = monthlyPeak_kW[month] * peakPrice_eurpkWpmonth;
        }
        monthly_eur.put(ConnectionCostPart.TRANSPORT, monthlyTransport_eur);
        monthly_eur.put(ConnectionCostPart.MONTHLY_PEAKS, monthlyPeak_eur);

        return new Bill(
                ConnectionCostBilling.GROUP_CONTRACT,
                monthly_eur,
                new ConnectionCostBasis(
                        memberBills.size(),
                        null,
                        ChartUtil.finiteOrNull(membersFixed_eurpyr),
                        ChartUtil.finiteOrNull(groupContract_kW),
                        ChartUtil.finiteOrNull(contractPrice_eurpkWpyr),
                        ChartUtil.finiteOrNull(LUXMath.sumArray(monthlyOfftake_kWh)),
                        ChartUtil.finiteOrNull(transportPrice_eurpkWh),
                        ChartUtil.finiteOrNull(LUXMath.sumArray(monthlyPeak_kW)),
                        ChartUtil.finiteOrNull(peakPrice_eurpkWpmonth)
                ),
                monthlyOfftake_kWh
        );
    }

    /**
     * The connection whose tariff group counts for the whole group: the large connection with the largest
     * contracted capacity. Null when the group has no large connection.
     */
    private static ConnectionMetaData tariffGroupOf(I_GridOperatorTariffs tariffs, List<RapidRunData> memberResults) {
        ConnectionMetaData largest = null;
        for (RapidRunData member : memberResults) {
            ConnectionMetaData connection = member.connectionMetaData;
            if (connection.getConnectionSizeType() != OL_ConnectionSizeType.LARGE_CONNECTION) {
                continue;
            }
            if (largest == null || tariffs.getContractCapacityCharged_kW(connection) > tariffs.getContractCapacityCharged_kW(largest)) {
                largest = connection;
            }
        }
        return largest;
    }

    /**
     * What each of these connections is charged on its own.
     */
    private static List<Bill> billsOf(EnergyModel energyModel, I_GridOperatorTariffs tariffs, List<RapidRunData> results) {
        List<Bill> bills = new ArrayList<>();
        for (RapidRunData connectionResults : results) {
            bills.add(billOf(energyModel, tariffs, connectionResults));
        }
        return bills;
    }

    /**
     * The year amounts of several bills, added up per cost part.
     */
    private static Map<ConnectionCostPart, Double> addedUp(List<Bill> bills) {
        return cumulativeBillOf(bills).yearAmounts();
    }

    /**
     * The results of the active connections that have electricity results.
     */
    private static List<RapidRunData> resultsOf(List<GridConnection> connections, Function<GridConnection, RapidRunData> resultsOf) {
        List<RapidRunData> results = new ArrayList<>();
        for (GridConnection connection : connections) {
            RapidRunData connectionResults = connection.isActive ? resultsOf.apply(connection) : null;
            if (connectionResults != null && electricityBalanceOf(connectionResults) != null) {
                results.add(connectionResults);
            }
        }
        return results;
    }

    private static List<GridConnection> largeConnectionsOf(List<GridConnection> connections) {
        List<GridConnection> large = new ArrayList<>();
        for (GridConnection connection : connections) {
            RapidRunData connectionResults = connection.rapidRunData;
            if (connectionResults != null && connectionResults.connectionMetaData.getConnectionSizeType() == OL_ConnectionSizeType.LARGE_CONNECTION) {
                large.add(connection);
            }
        }
        return large;
    }

    private static double[] jointBalanceOf(List<RapidRunData> members) {
        double[] joint_kW = new double[electricityBalanceOf(members.get(0)).getTimeSeries_kW().length];
        for (RapidRunData member : members) {
            double[] balance_kW = electricityBalanceOf(member).getTimeSeries_kW();
            for (int step = 0; step < joint_kW.length; step++) {
                joint_kW[step] += balance_kW[step];
            }
        }
        return joint_kW;
    }

    private static Accumulator electricityBalanceOf(RapidRunData rapidRunData) {
        return rapidRunData.totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY);
    }

    private static MonthlyOfftake monthlyOfftakeOf(EnergyModel energyModel, Accumulator balance) {
        return monthlyOfftakeOf(energyModel, balance.getTimeSeries_kW(), balance.getSignalResolution_h());
    }

    private static MonthlyOfftake monthlyOfftakeOf(EnergyModel energyModel, double[] balance_kW, double timeStep_h) {
        double[] monthStartHours = energyModel.timeParameters.getMonthStartHours();
        double runStartTime_h = energyModel.timeParameters.getRunStartTime_h();
        double[] offtake_kWh = new double[MONTHS_PER_YEAR];
        double[] peak_kW = new double[MONTHS_PER_YEAR];

        int month = MONTHS_PER_YEAR - 1;
        for (int candidate = 0; candidate < MONTHS_PER_YEAR - 1; candidate++) {
            if (monthStartHours[candidate + 1] >= runStartTime_h) {
                month = candidate;
                break;
            }
        }
        for (int step = 0; step < balance_kW.length; step++) {
            double time_h = step * timeStep_h + runStartTime_h;
            if (month == MONTHS_PER_YEAR - 1) {
                if (time_h > HOURS_PER_YEAR) {
                    month = 0;
                }
            } else if (monthStartHours[month + 1] < time_h % HOURS_PER_YEAR) {
                month += 1;
            }
            offtake_kWh[month] += Math.max(0.0, balance_kW[step]) * timeStep_h;
            peak_kW[month] = Math.max(peak_kW[month], balance_kW[step]);
        }
        return new MonthlyOfftake(offtake_kWh, peak_kW);
    }

    private static double[] spreadOverMonths(double year_eur) {
        double[] monthly_eur = new double[MONTHS_PER_YEAR];
        Arrays.fill(monthly_eur, year_eur / MONTHS_PER_YEAR);
        return monthly_eur;
    }

    private static double totalOf(Map<ConnectionCostPart, Double> yearAmounts) {
        double total_eur = 0.0;
        for (ConnectionCostPart part : ConnectionCostPart.values()) {
            total_eur += yearAmounts.get(part);
        }
        return total_eur;
    }
}
