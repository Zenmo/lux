package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.ComparedAmount;
import energy.lux.dto.ConnectionCostBasis;
import energy.lux.dto.ConnectionCostBilling;
import energy.lux.dto.ConnectionCostPart;
import energy.lux.dto.ConnectionCostPartAmounts;
import energy.lux.dto.ConnectionCosts;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.EnergyCoop;
import energy.lux.engine.dataclasses.I_GridOperatorTariffs;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_ConnectionSizeType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.uiservices.CustomCoop;
import energy.lux.uiservices.charts.ConnectionCostsChart;
import energy.lux.uiservices.engineinterfaces.electricity.CompanyPVUtil;
import energy.lux.uiservices.inputs.CompanyInputsFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The numbers of the connection costs chart, on the real business park.
 *
 * <p>The year runs twice. The first run is the current situation. Then one company gets more solar panels
 * and the year runs again, so its scenario differs from its current situation.
 */
public class ConnectionCostsChartTest {

    private static final double ROUNDING = 1e-9;

    private static EnergyModel energyModel;
    private static I_GridOperatorTariffs tariffs;
    /** A company that delivered its own data, so the model keeps its current situation. It got more solar panels. */
    private static GCUtility changedCompany;
    /** The companies that delivered their own data and have a large connection: the members of the group. */
    private static List<GridConnection> groupMembers;

    @BeforeAll
    static void loadBusinessparkAndRunTheYearTwice() {
        SurveyProvider.assertFixture();
        energyModel = Loader.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .user(User.builder().build())
                .db(new DataReaderBusinesspark())
                .zormCompanyBuilder(new ZormCompanyBuilderBusinesspark())
                .build()
                .loadAndBuild();
        tariffs = energyModel.avgc_data.economicAVGC().getGridOperatorTariffs();
        assertNotNull(tariffs, "the business park has a tariff sheet");
        energyModel.f_runRapidSimulation();

        groupMembers = new ArrayList<>();
        for (GCUtility company : energyModel.UtilityConnections) {
            if (!company.v_isActive || company.p_owner == null || !company.p_owner.p_detailedCompany) {
                continue;
            }
            if (changedCompany == null && company.p_roofSurfaceArea_m2 > 0 && isLarge(company)) {
                changedCompany = company;
            }
            if (isLarge(company)) {
                groupMembers.add(company);
            }
        }
        assertNotNull(changedCompany, "the demo needs a company with own data, a roof and a large connection");
        assertTrue(groupMembers.size() >= 2, "the demo needs two companies with own data and a large connection");
        double installed_kWp = CompanyPVUtil.companyPV_kWp(changedCompany);
        assertTrue(new CompanyInputsFactory().create().applyValue(energyModel, "sl_rooftopPVCompany", installed_kWp + 500, changedCompany));
        energyModel.f_runRapidSimulation();
    }

    @Test
    void thePartsAddUpToTheTotalAndTheMonthsToTheYearForEveryConnection() {
        int charts = 0;
        for (GridConnection gridConnection : energyModel.c_gridConnections) {
            J_RapidRunData results = gridConnection.getRapidRunData();
            if (results == null) continue;
            ConnectionCosts chart = ConnectionCostsChart.of(energyModel, results, gridConnection.v_originalRapidRunData);
            if (chart == null) continue;
            charts++;
            String where = gridConnection.p_gridConnectionID;
            assertEquals(List.of(ConnectionCostPart.values()), Arrays.stream(chart.getParts()).map(ConnectionCostPartAmounts::getPart).toList(), where);
            double total_eur = 0;
            for (ConnectionCostPartAmounts part : chart.getParts()) {
                double year_eur = part.getAmount().getScenario_eur();
                assertEquals(12, part.getMonthly_eur().length, where);
                double months_eur = Arrays.stream(part.getMonthly_eur()).mapToDouble(Double::doubleValue).sum();
                assertEquals(year_eur, months_eur, Math.abs(year_eur) * ROUNDING, where + " " + part.getPart() + ": the months add up to the year");
                total_eur += year_eur;
            }
            assertEquals(total_eur, chart.getTotal().getScenario_eur(), Math.abs(total_eur) * ROUNDING, where + ": the parts add up to the total");
        }
        assertTrue(charts > 10, "the business park has connections with a connection costs chart");
    }

    /** What stands behind the info icons: the amounts and prices give the year amounts. */
    @Test
    void theAmountsOfALargeConnectionFollowFromItsCapacityOfftakeAndPeaks() {
        ConnectionCosts chart = ConnectionCostsChart.of(energyModel, changedCompany.getRapidRunData(), null);
        ConnectionCostBasis basis = chart.getBasis();

        assertEquals(ConnectionCostBilling.LARGE_CONNECTION, chart.getBilling());
        assertNull(basis.getMemberCount());
        assertEquals(changedCompany.getRapidRunData().connectionMetaData.getPhysicalCapacity_kW(), basis.getPhysicalCapacity_kW(), 0.0);
        assertEquals(
                basis.getContractedCapacity_kW() * basis.getContractPrice_eurpkWpyr(),
                basis.getContractCapacityAmount_eurpyr(),
                basis.getContractCapacityAmount_eurpyr() * ROUNDING
        );
        assertAmount(chart, ConnectionCostPart.FIXED_CONTRACT, basis.getContractFixedAmount_eurpyr() + basis.getContractCapacityAmount_eurpyr());
        assertAmount(chart, ConnectionCostPart.TRANSPORT, basis.getOfftake_kWh() * basis.getTransportPrice_eurpkWh());
        assertAmount(chart, ConnectionCostPart.MONTHLY_PEAKS, basis.getSummedMonthlyPeaks_kW() * basis.getPeakPrice_eurpkWpmonth());
        assertEquals(offtake_kWh(changedCompany.getRapidRunData()), basis.getOfftake_kWh(), basis.getOfftake_kWh() * ROUNDING);
    }

    /** A small connection pays fixed amounts. Its transport amount is spread evenly over the months. */
    @Test
    void aSmallConnectionPaysFixedAmountsOnly() {
        GridConnection small = null;
        for (GridConnection gridConnection : energyModel.c_gridConnections) {
            J_RapidRunData results = gridConnection.getRapidRunData();
            if (results != null
                    && results.connectionMetaData.getConnectionSizeType() == OL_ConnectionSizeType.SMALL_CONNECTION
                    && ConnectionCostsChart.of(energyModel, results, null) != null) {
                small = gridConnection;
                break;
            }
        }
        assertNotNull(small, "the business park has a small connection");
        ConnectionCosts chart = ConnectionCostsChart.of(energyModel, small.getRapidRunData(), null);
        ConnectionCostBasis basis = chart.getBasis();

        assertEquals(ConnectionCostBilling.SMALL_CONNECTION, chart.getBilling());
        assertAmount(chart, ConnectionCostPart.FIXED_CONTRACT, basis.getContractFixedAmount_eurpyr());
        assertAmount(chart, ConnectionCostPart.MONTHLY_PEAKS, 0);
        assertNull(basis.getContractedCapacity_kW());
        assertNull(basis.getOfftake_kWh());
        assertNull(basis.getSummedMonthlyPeaks_kW());
        ConnectionCostPartAmounts transport = partOf(chart, ConnectionCostPart.TRANSPORT);
        assertTrue(transport.getAmount().getScenario_eur() > 0, "a small connection pays for transport");
        for (double month_eur : transport.getMonthly_eur()) {
            assertEquals(transport.getAmount().getScenario_eur() / 12.0, month_eur, month_eur * ROUNDING);
        }
    }

    @Test
    void withoutACurrentSituationOnlyTheScenarioIsGiven() {
        ConnectionCosts chart = ConnectionCostsChart.of(energyModel, changedCompany.getRapidRunData(), null);

        for (ComparedAmount amount : amountsOf(chart)) {
            assertNotNull(amount.getScenario_eur());
            assertNull(amount.getCurrentSituation_eur());
            assertNull(amount.getChange_eur());
            assertNull(amount.getChangeIsFavourable());
        }
        assertNull(chart.getSmallConnectionCount());
    }

    /** More solar panels: the company takes less from the grid, so it pays less for transport. */
    @Test
    void theCompanyWithMoreSolarPanelsIsComparedWithItsCurrentSituation() {
        J_RapidRunData scenario = changedCompany.getRapidRunData();
        J_RapidRunData currentSituation = changedCompany.v_originalRapidRunData;
        assertNotNull(currentSituation, "the company delivered own data, so there is a current situation");
        assertFalse(scenario == currentSituation, "the second run made new results");

        ConnectionCosts chart = ConnectionCostsChart.of(energyModel, scenario, currentSituation);
        ConnectionCosts ofCurrentSituation = ConnectionCostsChart.of(energyModel, currentSituation, null);

        for (ConnectionCostPart part : ConnectionCostPart.values()) {
            assertCompared(partOf(chart, part).getAmount(), partOf(ofCurrentSituation, part).getAmount().getScenario_eur());
        }
        assertCompared(chart.getTotal(), ofCurrentSituation.getTotal().getScenario_eur());

        ComparedAmount transport = partOf(chart, ConnectionCostPart.TRANSPORT).getAmount();
        assertTrue(transport.getChange_eur() < 0, "less is taken from the grid");
        assertEquals(Boolean.TRUE, transport.getChangeIsFavourable());
        assertEquals(Boolean.TRUE, chart.getTotal().getChangeIsFavourable());
        // The connection itself did not change.
        assertEquals(0.0, partOf(chart, ConnectionCostPart.PHYSICAL_CONNECTION).getAmount().getChange_eur(), 0.0);
        assertNull(partOf(chart, ConnectionCostPart.PHYSICAL_CONNECTION).getAmount().getChangeIsFavourable());
    }

    /**
     * A group contract: every member its own physical connection and its own fixed amount, the capacity and
     * the monthly peaks of the group together, and transport on every member's own offtake.
     */
    @Test
    void aGroupIsChargedAsOneWithAGroupContract() {
        EnergyCoop group = energyModel.f_addEnergyCoop(new ArrayList<>(groupMembers), energyModel.p_timeParameters, CustomCoop.ACTOR_ID);
        try {
            ConnectionCosts chart = ConnectionCostsChart.ofGroup(energyModel, group, groupMembers);
            ConnectionCostBasis basis = chart.getBasis();
            assertEquals(ConnectionCostBilling.GROUP_CONTRACT, chart.getBilling());
            assertEquals(groupMembers.size(), basis.getMemberCount());

            double ownPhysical_eur = 0;
            double ownFixed_eur = 0;
            double ownOfftake_kWh = 0;
            double apart_eur = 0;
            double largestContract_kW = 0;
            GridConnection largest = null;
            for (GridConnection member : groupMembers) {
                ConnectionCosts own = ConnectionCostsChart.of(energyModel, member.getRapidRunData(), member.v_originalRapidRunData);
                ownPhysical_eur += partOf(own, ConnectionCostPart.PHYSICAL_CONNECTION).getAmount().getScenario_eur();
                ownFixed_eur += tariffs.getContractCapacityFixedCost_eurpyr(member.getRapidRunData().connectionMetaData);
                ownOfftake_kWh += offtake_kWh(member.getRapidRunData());
                apart_eur += own.getTotal().getScenario_eur();
                double contract_kW = tariffs.getContractCapacityCharged_kW(member.getRapidRunData().connectionMetaData);
                if (largest == null || contract_kW > largestContract_kW) {
                    largest = member;
                    largestContract_kW = contract_kW;
                }
            }
            // All prices are those of the member with the largest contracted capacity.
            var tariffGroup = largest.getRapidRunData().connectionMetaData;
            assertEquals(ownFixed_eur, basis.getContractFixedAmount_eurpyr(), ownFixed_eur * ROUNDING);
            assertEquals(tariffs.getContractCapacityPrice_eurpkWpyr(tariffGroup), basis.getContractPrice_eurpkWpyr(), 0.0);
            assertEquals(tariffs.getTransportPrice_eurpkWh(tariffGroup), basis.getTransportPrice_eurpkWh(), 0.0);
            assertEquals(tariffs.getMonthlyPeakPrice_eurpkWpmonth(tariffGroup), basis.getPeakPrice_eurpkWpmonth(), 0.0);

            assertAmount(chart, ConnectionCostPart.PHYSICAL_CONNECTION, ownPhysical_eur);
            double groupContract_kW = group.f_getGroupContractDeliveryCapacity_kW(group.v_rapidRunData, energyModel.p_timeParameters);
            assertTrue(groupContract_kW > 0, "the group takes electricity from the grid");
            assertEquals(groupContract_kW, basis.getContractedCapacity_kW(), groupContract_kW * ROUNDING);
            assertAmount(
                    chart,
                    ConnectionCostPart.FIXED_CONTRACT,
                    ownFixed_eur + basis.getContractedCapacity_kW() * basis.getContractPrice_eurpkWpyr()
            );
            assertEquals(ownOfftake_kWh, basis.getOfftake_kWh(), ownOfftake_kWh * ROUNDING);
            assertAmount(chart, ConnectionCostPart.TRANSPORT, ownOfftake_kWh * basis.getTransportPrice_eurpkWh());
            assertAmount(chart, ConnectionCostPart.MONTHLY_PEAKS, basis.getSummedMonthlyPeaks_kW() * basis.getPeakPrice_eurpkWpmonth());

            assertNull(chart.getTotal().getCurrentSituation_eur());
            assertEquals(apart_eur, ConnectionCostsChart.ofConnections(energyModel, groupMembers, false).getTotal().getScenario_eur(), apart_eur * ROUNDING);
        } finally {
            energyModel.f_removeEnergyCoop(group, energyModel.p_timeParameters, energyModel.p_timeVariables);
            energyModel.c_actors.remove(group);
        }
    }

    /** The members' offtake and feed-in are set off against each other, so the joint peaks are lower than the peaks added up. */
    @Test
    void theJointPeaksOfAGroupAreNotHigherThanTheMembersPeaksAddedUp() {
        EnergyCoop group = energyModel.f_addEnergyCoop(new ArrayList<>(groupMembers), energyModel.p_timeParameters, CustomCoop.ACTOR_ID);
        try {
            double joint_kW = ConnectionCostsChart.ofGroup(energyModel, group, groupMembers).getBasis().getSummedMonthlyPeaks_kW();
            double addedUp_kW = 0;
            for (GridConnection member : groupMembers) {
                addedUp_kW += ConnectionCostsChart.of(energyModel, member.getRapidRunData(), null).getBasis().getSummedMonthlyPeaks_kW();
            }
            assertTrue(joint_kW > 0);
            assertTrue(joint_kW <= addedUp_kW * (1 + ROUNDING), "joint " + joint_kW + " kW, added up " + addedUp_kW + " kW");
        } finally {
            energyModel.f_removeEnergyCoop(group, energyModel.p_timeParameters, energyModel.p_timeVariables);
            energyModel.c_actors.remove(group);
        }
    }

    /** A group contract is for large connections only. */
    @Test
    void aGroupWithoutALargeConnectionHasNoGroupContract() {
        List<GridConnection> smallConnections = new ArrayList<>();
        for (GridConnection gridConnection : energyModel.c_gridConnections) {
            J_RapidRunData results = gridConnection.getRapidRunData();
            if (gridConnection.v_isActive
                    && results != null
                    && results.connectionMetaData.getConnectionSizeType() == OL_ConnectionSizeType.SMALL_CONNECTION
                    && ConnectionCostsChart.of(energyModel, results, null) != null) {
                smallConnections.add(gridConnection);
            }
            if (smallConnections.size() == 2) {
                break;
            }
        }
        assertEquals(2, smallConnections.size(), "the business park has two small connections");
        EnergyCoop group = energyModel.f_addEnergyCoop(new ArrayList<>(smallConnections), energyModel.p_timeParameters, CustomCoop.ACTOR_ID);
        try {
            assertNull(ConnectionCostsChart.ofGroup(energyModel, group, smallConnections));
        } finally {
            energyModel.f_removeEnergyCoop(group, energyModel.p_timeParameters, energyModel.p_timeVariables);
            energyModel.c_actors.remove(group);
        }
    }

    @Test
    void aSmallConnectionInTheGroupStaysOutOfTheGroupContract() {
        GridConnection small = null;
        for (GridConnection gridConnection : energyModel.c_gridConnections) {
            J_RapidRunData results = gridConnection.getRapidRunData();
            if (gridConnection.v_isActive && results != null && results.connectionMetaData.getConnectionSizeType() == OL_ConnectionSizeType.SMALL_CONNECTION && ConnectionCostsChart.of(energyModel, results, null) != null) {
                small = gridConnection;
                break;
            }
        }
        assertNotNull(small, "the business park has a small connection");
        List<GridConnection> withSmall = new ArrayList<>(groupMembers);
        withSmall.add(small);
        EnergyCoop group = energyModel.f_addEnergyCoop(new ArrayList<>(withSmall), energyModel.p_timeParameters, CustomCoop.ACTOR_ID);
        try {
            ConnectionCosts mixed = ConnectionCostsChart.ofGroup(energyModel, group, withSmall);
            ConnectionCosts largeOnly = ConnectionCostsChart.ofGroup(energyModel, group, groupMembers);
            assertEquals(groupMembers.size(), mixed.getBasis().getMemberCount());
            assertEquals(largeOnly.getBasis(), mixed.getBasis());
            assertEquals(largeOnly.getTotal().getScenario_eur(), mixed.getTotal().getScenario_eur(), 0.0);
            double ownSmall_eur = ConnectionCostsChart.of(energyModel, small.getRapidRunData(), null).getTotal().getScenario_eur();
            assertEquals(ownSmall_eur, ConnectionCostsChart.smallMembersTotal_eur(energyModel, withSmall), ownSmall_eur * ROUNDING);
            assertEquals(0.0, ConnectionCostsChart.smallMembersTotal_eur(energyModel, groupMembers), 0.0);
            assertEquals(1, mixed.getSmallConnectionCount());
            assertEquals(ownSmall_eur, mixed.getSmallConnections_eur(), ownSmall_eur * ROUNDING);
            assertNull(largeOnly.getSmallConnectionCount());
            assertNull(largeOnly.getSmallConnections_eur());
        } finally {
            energyModel.f_removeEnergyCoop(group, energyModel.p_timeParameters, energyModel.p_timeVariables);
            energyModel.c_actors.remove(group);
        }
    }

    @Test
    void theCumulativeChartIsEveryConnectionChargedOnItsOwnAddedUp() {
        double apart_eur = 0;
        int counted = 0;
        for (GridConnection gridConnection : energyModel.c_gridConnections) {
            J_RapidRunData results = gridConnection.getRapidRunData();
            if (!gridConnection.v_isActive || results == null) {
                continue;
            }
            ConnectionCosts own = ConnectionCostsChart.of(energyModel, results, null);
            if (own != null) {
                apart_eur += own.getTotal().getScenario_eur();
                counted++;
            }
        }
        ConnectionCosts cumulative = ConnectionCostsChart.ofConnections(energyModel, energyModel.c_gridConnections, false);
        assertEquals(ConnectionCostBilling.CUMULATIVE, cumulative.getBilling());
        assertEquals(counted, cumulative.getBasis().getMemberCount());
        assertEquals(apart_eur, cumulative.getTotal().getScenario_eur(), apart_eur * ROUNDING);
        assertNull(cumulative.getTotal().getCurrentSituation_eur());
    }

    private static boolean isLarge(GridConnection gridConnection) {
        J_RapidRunData results = gridConnection.getRapidRunData();
        return results != null && results.connectionMetaData.getConnectionSizeType() == OL_ConnectionSizeType.LARGE_CONNECTION;
    }

    private static double offtake_kWh(J_RapidRunData results) {
        double[] balance_kW = results.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getTimeSeries_kW();
        double offtake_kWh = 0;
        for (double balance : balance_kW) {
            offtake_kWh += Math.max(0, balance) * energyModel.p_timeParameters.getTimeStep_h();
        }
        return offtake_kWh;
    }

    private static void assertAmount(ConnectionCosts chart, ConnectionCostPart part, double expected_eur) {
        assertEquals(expected_eur, partOf(chart, part).getAmount().getScenario_eur(), Math.abs(expected_eur) * ROUNDING, part.toString());
    }

    /** Costs: lower is good. */
    private static void assertCompared(ComparedAmount amount, double currentSituation_eur) {
        assertEquals(currentSituation_eur, amount.getCurrentSituation_eur(), Math.abs(currentSituation_eur) * ROUNDING);
        double change_eur = amount.getScenario_eur() - currentSituation_eur;
        assertEquals(change_eur, amount.getChange_eur(), Math.abs(currentSituation_eur) * ROUNDING);
        if (change_eur != 0) {
            assertEquals(change_eur < 0, amount.getChangeIsFavourable());
        }
    }

    private static List<ComparedAmount> amountsOf(ConnectionCosts chart) {
        List<ComparedAmount> amounts = new ArrayList<>();
        for (ConnectionCostPartAmounts part : chart.getParts()) {
            amounts.add(part.getAmount());
        }
        amounts.add(chart.getTotal());
        return amounts;
    }

    private static ConnectionCostPartAmounts partOf(ConnectionCosts chart, ConnectionCostPart part) {
        return Arrays.stream(chart.getParts())
                .filter(candidate -> candidate.getPart() == part)
                .findFirst()
                .orElseThrow(() -> new AssertionError("the chart has no " + part));
    }
}
