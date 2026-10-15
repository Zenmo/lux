package energy.lux.uiservices.charts;

import energy.lux.dto.ConnectionCostBasis;
import energy.lux.dto.ConnectionCostBilling;
import energy.lux.dto.ConnectionCostPart;
import energy.lux.dto.ConnectionCostPartAmounts;
import energy.lux.dto.ConnectionCosts;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.EnergyCoop;
import energy.lux.engine.dataclasses.I_GridOperatorTariffs;
import energy.lux.engine.dataclasses.J_ConnectionMetaData;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.datastructures.ZeroAccumulator;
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
 * in a year, split in four cost parts, per month, with the amounts and prices behind them. For a group of
 * connections it gives the costs with a group contract. Next to them stand the year amounts of the current
 * situation. The shared type adds up the months. Worked out on every request, nothing is kept.
 */
public final class ConnectionCostsChart {
    private static final int MONTHS_PER_YEAR = 12;

    private ConnectionCostsChart() {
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
    public static ConnectionCosts of(EnergyModel energyModel, J_RapidRunData scenario, J_RapidRunData currentSituation) {
        I_GridOperatorTariffs tariffs = energyModel.avgc_data.economicAVGC().getGridOperatorTariffs();
        if (tariffs == null || electricityBalanceOf(scenario) == null) {
            return null;
        }
        Bill bill = billOf(energyModel, tariffs, scenario);
        Map<ConnectionCostPart, Double> currentAmounts = null;
        if (currentSituation != null && electricityBalanceOf(currentSituation) != null) {
            currentAmounts = billOf(energyModel, tariffs, currentSituation).yearAmounts();
        }
        return chartOf(bill, currentAmounts, null);
    }

    /**
     * The chart of a group of connections with a group contract. Null when the area has no tariff sheet or
     * the group has no large connection: a group contract is for large connections only.
     *
     * <p>With a group contract every member keeps paying for its own physical connection. The group pays the
     * fixed amount once per member, and for the capacity it contracts together and its joint peak of each
     * month. Transport is counted on what every member takes from the grid itself. All prices are those of
     * one tariff group: that of the member with the largest contracted capacity.
     *
     * <p>The current situation is every member charged on its own, as they are without a group contract.
     */
    public static ConnectionCosts ofGroup(
            EnergyModel energyModel,
            EnergyCoop group,
            List<GridConnection> members,
            boolean withCurrentSituation
    ) {
        I_GridOperatorTariffs tariffs = energyModel.avgc_data.economicAVGC().getGridOperatorTariffs();
        J_RapidRunData groupResults = group.v_rapidRunData;
        if (tariffs == null || groupResults == null || electricityBalanceOf(groupResults) == null) {
            return null;
        }
        List<J_RapidRunData> memberResults = resultsOf(members, member -> member.v_rapidRunData);
        J_ConnectionMetaData tariffGroup = tariffGroupOf(tariffs, memberResults);
        if (tariffGroup == null) {
            return null;
        }
        List<Bill> memberBills = billsOf(energyModel, tariffs, memberResults);
        Bill bill = groupBillOf(energyModel, tariffs, tariffGroup, group, groupResults, memberBills);
        Map<ConnectionCostPart, Double> currentAmounts = null;
        if (withCurrentSituation) {
            currentAmounts = addedUp(billsOf(energyModel, tariffs, resultsOf(members, member -> member.v_originalRapidRunData)));
        }
        return chartOf(bill, currentAmounts, totalOf(addedUp(memberBills)));
    }

    private static ConnectionCosts chartOf(Bill bill, Map<ConnectionCostPart, Double> currentAmounts, Double withoutGroupContract_eur) {
        List<ConnectionCostPartAmounts> parts = new ArrayList<>();
        for (ConnectionCostPart part : ConnectionCostPart.values()) {
            parts.add(
                    new ConnectionCostPartAmounts(
                            part,
                            Arrays.stream(bill.monthly_eur().get(part)).boxed().toArray(Double[]::new),
                            currentAmounts == null ? null : CostChartUtil.finiteOrNull(currentAmounts.get(part))
                    )
            );
        }
        return new ConnectionCosts(
                bill.billing(),
                parts.toArray(new ConnectionCostPartAmounts[0]),
                bill.basis(),
                withoutGroupContract_eur == null ? null : CostChartUtil.finiteOrNull(withoutGroupContract_eur)
        );
    }

    /**
     * What one connection is charged on its own.
     */
    private static Bill billOf(EnergyModel energyModel, I_GridOperatorTariffs tariffs, J_RapidRunData rapidRunData) {
        J_ConnectionMetaData connection = rapidRunData.connectionMetaData;
        double[] balance_kW = electricityBalanceOf(rapidRunData).getTimeSeries_kW();
        double[] monthlyOfftake_kWh = monthlyOfftake_kWh(energyModel, balance_kW);
        double[] monthlyPeak_kW = monthlyPeak_kW(energyModel, balance_kW);
        double offtake_kWh = LUXMath.sumArray(monthlyOfftake_kWh);
        double summedPeaks_kW = LUXMath.sumArray(monthlyPeak_kW);
        Map<ConnectionCostPart, double[]> monthly_eur = new EnumMap<>(ConnectionCostPart.class);

        monthly_eur.put(ConnectionCostPart.PHYSICAL_CONNECTION, spreadOverMonths(tariffs.getPhysicalCapacityCost_eurpyr(connection)));
        monthly_eur.put(ConnectionCostPart.FIXED_CONTRACT, spreadOverMonths(tariffs.getContractCapacityCost_eurpyr(connection)));

        // A small connection pays a fixed amount for transport, whatever it takes from the grid. That amount
        // is spread over the months.
        double transportFixed_eur = tariffs.getTransportCost_eur(connection, 0.0);
        double transportPrice_eurpkWh = tariffs.getTransportPrice_eurpkWh(connection);
        double[] monthlyTransport_eur = new double[MONTHS_PER_YEAR];
        for (int month = 0; month < MONTHS_PER_YEAR; month++) {
            monthlyTransport_eur[month] = transportFixed_eur / MONTHS_PER_YEAR + monthlyOfftake_kWh[month] * transportPrice_eurpkWh;
        }
        monthly_eur.put(ConnectionCostPart.TRANSPORT, monthlyTransport_eur);

        double[] monthlyPeak_eur = new double[MONTHS_PER_YEAR];
        for (int month = 0; month < MONTHS_PER_YEAR; month++) {
            monthlyPeak_eur[month] = tariffs.getMonthlyPeakCost_eur(connection, monthlyPeak_kW[month]);
        }
        monthly_eur.put(ConnectionCostPart.MONTHLY_PEAKS, monthlyPeak_eur);

        double contractFixed_eurpyr = tariffs.getContractCapacityFixedCost_eurpyr(connection);
        if (connection.getConnectionSizeType() == OL_ConnectionSizeType.SMALL_CONNECTION) {
            // A small connection pays fixed amounts only: there is no capacity, offtake or peak to show.
            return new Bill(
                    ConnectionCostBilling.SMALL_CONNECTION,
                    monthly_eur,
                    new ConnectionCostBasis(
                            null,
                            CostChartUtil.finiteOrNull(connection.getPhysicalCapacity_kW()),
                            CostChartUtil.finiteOrNull(contractFixed_eurpyr),
                            null,
                            null,
                            null,
                            null,
                            null,
                            null
                    ),
                    monthlyOfftake_kWh
            );
        }
        return new Bill(
                ConnectionCostBilling.LARGE_CONNECTION,
                monthly_eur,
                new ConnectionCostBasis(
                        null,
                        CostChartUtil.finiteOrNull(connection.getPhysicalCapacity_kW()),
                        CostChartUtil.finiteOrNull(contractFixed_eurpyr),
                        CostChartUtil.finiteOrNull(tariffs.getContractCapacityCharged_kW(connection)),
                        CostChartUtil.finiteOrNull(tariffs.getContractCapacityPrice_eurpkWpyr(connection)),
                        CostChartUtil.finiteOrNull(offtake_kWh),
                        CostChartUtil.finiteOrNull(transportPrice_eurpkWh),
                        CostChartUtil.finiteOrNull(summedPeaks_kW),
                        CostChartUtil.finiteOrNull(tariffs.getMonthlyPeakPrice_eurpkWpmonth(connection))
                ),
                monthlyOfftake_kWh
        );
    }

    /**
     * What a group is charged with a group contract, at the prices of one tariff group.
     */
    private static Bill groupBillOf(
            EnergyModel energyModel,
            I_GridOperatorTariffs tariffs,
            J_ConnectionMetaData tariffGroup,
            EnergyCoop group,
            J_RapidRunData groupResults,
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

        // The fixed amount once per member, and the capacity the group contracts together.
        double fixedPerMember_eurpyr = tariffs.getContractCapacityFixedCost_eurpyr(tariffGroup);
        double contractPrice_eurpkWpyr = tariffs.getContractCapacityPrice_eurpkWpyr(tariffGroup);
        double groupContract_kW = group.f_getGroupContractDeliveryCapacity_kW(groupResults, energyModel.p_timeParameters);
        double contract_eur = memberBills.size() * fixedPerMember_eurpyr + groupContract_kW * contractPrice_eurpkWpyr;
        monthly_eur.put(ConnectionCostPart.FIXED_CONTRACT, spreadOverMonths(contract_eur));

        double transportPrice_eurpkWh = tariffs.getTransportPrice_eurpkWh(tariffGroup);
        double[] monthlyTransport_eur = new double[MONTHS_PER_YEAR];
        for (int month = 0; month < MONTHS_PER_YEAR; month++) {
            monthlyTransport_eur[month] = monthlyOfftake_kWh[month] * transportPrice_eurpkWh;
        }
        monthly_eur.put(ConnectionCostPart.TRANSPORT, monthlyTransport_eur);

        // The joint peak of each month: the members' offtake and feed-in set off against each other.
        double peakPrice_eurpkWpmonth = tariffs.getMonthlyPeakPrice_eurpkWpmonth(tariffGroup);
        double[] monthlyPeak_kW = monthlyPeak_kW(energyModel, electricityBalanceOf(groupResults).getTimeSeries_kW());
        double[] monthlyPeak_eur = new double[MONTHS_PER_YEAR];
        for (int month = 0; month < MONTHS_PER_YEAR; month++) {
            monthlyPeak_eur[month] = monthlyPeak_kW[month] * peakPrice_eurpkWpmonth;
        }
        monthly_eur.put(ConnectionCostPart.MONTHLY_PEAKS, monthlyPeak_eur);

        return new Bill(
                ConnectionCostBilling.GROUP_CONTRACT,
                monthly_eur,
                new ConnectionCostBasis(
                        memberBills.size(),
                        null,
                        CostChartUtil.finiteOrNull(fixedPerMember_eurpyr),
                        CostChartUtil.finiteOrNull(groupContract_kW),
                        CostChartUtil.finiteOrNull(contractPrice_eurpkWpyr),
                        CostChartUtil.finiteOrNull(LUXMath.sumArray(monthlyOfftake_kWh)),
                        CostChartUtil.finiteOrNull(transportPrice_eurpkWh),
                        CostChartUtil.finiteOrNull(LUXMath.sumArray(monthlyPeak_kW)),
                        CostChartUtil.finiteOrNull(peakPrice_eurpkWpmonth)
                ),
                monthlyOfftake_kWh
        );
    }

    /**
     * The connection whose tariff group counts for the whole group: the large connection with the largest
     * contracted capacity. Null when the group has no large connection.
     */
    private static J_ConnectionMetaData tariffGroupOf(I_GridOperatorTariffs tariffs, List<J_RapidRunData> memberResults) {
        J_ConnectionMetaData largest = null;
        for (J_RapidRunData member : memberResults) {
            J_ConnectionMetaData connection = member.connectionMetaData;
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
    private static List<Bill> billsOf(EnergyModel energyModel, I_GridOperatorTariffs tariffs, List<J_RapidRunData> results) {
        List<Bill> bills = new ArrayList<>();
        for (J_RapidRunData connectionResults : results) {
            bills.add(billOf(energyModel, tariffs, connectionResults));
        }
        return bills;
    }

    /**
     * The year amounts of several bills, added up per cost part.
     */
    private static Map<ConnectionCostPart, Double> addedUp(List<Bill> bills) {
        Map<ConnectionCostPart, Double> sum = new EnumMap<>(ConnectionCostPart.class);
        for (ConnectionCostPart part : ConnectionCostPart.values()) {
            sum.put(part, 0.0);
        }
        for (Bill bill : bills) {
            bill.yearAmounts().forEach((part, amount_eur) -> sum.merge(part, amount_eur, Double::sum));
        }
        return sum;
    }

    /**
     * The results of the active connections that have electricity results.
     */
    private static List<J_RapidRunData> resultsOf(List<GridConnection> connections, Function<GridConnection, J_RapidRunData> resultsOf) {
        List<J_RapidRunData> results = new ArrayList<>();
        for (GridConnection connection : connections) {
            J_RapidRunData connectionResults = connection.v_isActive ? resultsOf.apply(connection) : null;
            if (connectionResults != null && electricityBalanceOf(connectionResults) != null) {
                results.add(connectionResults);
            }
        }
        return results;
    }

    private static ZeroAccumulator electricityBalanceOf(J_RapidRunData rapidRunData) {
        return rapidRunData.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY);
    }

    /**
     * The electricity taken from the grid in each month. The months are counted from the start of the run.
     */
    private static double[] monthlyOfftake_kWh(EnergyModel energyModel, double[] balance_kW) {
        double[] monthStartHours = energyModel.p_timeParameters.getMonthStartHours();
        double timeStep_h = energyModel.p_timeParameters.getTimeStep_h();
        double[] monthlyOfftake_kWh = new double[MONTHS_PER_YEAR];
        int month = 0;
        for (int step = 0; step < balance_kW.length; step++) {
            if (month != MONTHS_PER_YEAR - 1 && monthStartHours[month + 1] < step * timeStep_h) {
                month += 1;
            }
            monthlyOfftake_kWh[month] += Math.max(0.0, balance_kW[step]) * timeStep_h;
        }
        return monthlyOfftake_kWh;
    }

    /**
     * The highest offtake from the grid in each month. The months are counted from the start of the run.
     */
    private static double[] monthlyPeak_kW(EnergyModel energyModel, double[] balance_kW) {
        double[] monthStartHours = energyModel.p_timeParameters.getMonthStartHours();
        double timeStep_h = energyModel.p_timeParameters.getTimeStep_h();
        double[] monthlyPeak_kW = new double[MONTHS_PER_YEAR];
        int month = 0;
        for (int step = 0; step < balance_kW.length; step++) {
            if (month != MONTHS_PER_YEAR - 1 && monthStartHours[month + 1] < step * timeStep_h) {
                month += 1;
            }
            monthlyPeak_kW[month] = Math.max(monthlyPeak_kW[month], balance_kW[step]);
        }
        return monthlyPeak_kW;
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
