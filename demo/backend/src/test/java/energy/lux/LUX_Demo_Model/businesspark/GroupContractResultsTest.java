package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.GroupContract;
import energy.lux.dto.GroupContractValues;
import energy.lux.dto.ResultsData;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.EnergyCoop;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.service.ResultsScopeRequest;
import energy.lux.service.SimulationSession;
import energy.lux.uiservices.engineinterfaces.electricity.CompanyPVUtil;
import energy.lux.uiservices.inputs.CompanyInputsFactory;
import energy.lux.uiservices.inputs.InputCatalog;
import energy.lux.uiservices.inputs.InputCatalogFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The group contract numbers of a group of connections, on a real model.
 *
 * <p>The year runs twice. The first run is the current situation. Then one company gets more solar panels
 * and the year runs again, so the scenario differs from the current situation and a mix-up of the two shows.
 */
public class GroupContractResultsTest {

    private static EnergyModel em;
    private static SimulationSession session;
    /** Companies that delivered their own data. The model keeps a current situation for these only. */
    private static List<GridConnection> withOwnData;
    private static GridConnection withoutOwnData;

    @BeforeAll
    static void loadBusinessparkAndRunTheYearTwice() {
        SurveyProvider.assertFixture();
        em = Loader.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .user(User.builder().build())
                .db(new DataReaderBusinesspark())
                .zormCompanyBuilder(new ZormCompanyBuilderBusinesspark())
                .build()
                .loadAndBuild();
        InputCatalog catalog = InputCatalogFactory.builder()
                .project(ProjectSettingsBuilder.getProjectSettings()).build().createInputCatalog(em);
        em.f_runRapidSimulation();
        session = new SimulationSession(em, catalog, "businesspark", "Bedrijventerrein");

        GCUtility withRoof = null;
        withOwnData = new ArrayList<>();
        for (GCUtility gc : em.UtilityConnections) {
            if (!gc.v_isActive || gc.p_owner == null) {
                continue;
            }
            if (!gc.p_owner.p_detailedCompany) {
                if (withoutOwnData == null) {
                    withoutOwnData = gc;
                }
            } else if (withRoof == null && gc.p_roofSurfaceArea_m2 > 0) {
                withRoof = gc;
                withOwnData.add(0, gc);
            } else if (withOwnData.size() < 3) {
                withOwnData.add(gc);
            }
        }
        assertNotNull(withRoof, "the demo needs a company with own data and a roof");
        assertTrue(withOwnData.size() >= 2, "the demo needs two companies with own data");
        assertNotNull(withoutOwnData, "the demo needs a company without own data");

        double installed_kWp = CompanyPVUtil.companyPV_kWp(withRoof);
        assertTrue(new CompanyInputsFactory().create().applyValue(em, "sl_rooftopPVCompany", installed_kWp + 500, withRoof));
        em.f_runRapidSimulation();
    }

    @Test
    void aGroupIsServedTheNumbersTheEngineHoldsForIt() {
        GroupContract served = groupContractOf(withOwnData);

        EnergyCoop group = em.f_addEnergyCoop(new ArrayList<>(withOwnData), em.p_timeParameters, "test group");
        try {
            J_RapidRunData scenario = group.v_rapidRunData;
            J_RapidRunData currentSituation = group.v_originalRapidRunData;
            assertNotNull(currentSituation, "every member delivered own data, so there is a current situation");

            assertValues(served.getDelivery().getScenario(),
                    group.f_getGroupContractDeliveryCapacity_kW(scenario, em.p_timeParameters),
                    group.v_cumulativeIndividualPeakDelivery_kW,
                    scenario.getPeakDelivery_kW(),
                    scenario.connectionMetaData.getContractedDeliveryCapacity_kW());
            assertValues(served.getDelivery().getCurrentSituation(),
                    group.f_getGroupContractDeliveryCapacity_kW(currentSituation, em.p_timeParameters),
                    group.v_cumulativeIndividualPeakDeliveryOriginal_kW,
                    currentSituation.getPeakDelivery_kW(),
                    currentSituation.connectionMetaData.getContractedDeliveryCapacity_kW());
            assertValues(served.getFeedin().getScenario(),
                    group.f_getGroupContractFeedinCapacity_kW(scenario, em.p_timeParameters),
                    group.v_cumulativeIndividualPeakFeedin_kW,
                    scenario.getPeakFeedin_kW(),
                    scenario.connectionMetaData.getContractedFeedinCapacity_kW());
            assertValues(served.getFeedin().getCurrentSituation(),
                    group.f_getGroupContractFeedinCapacity_kW(currentSituation, em.p_timeParameters),
                    group.v_cumulativeIndividualPeakFeedinOriginal_kW,
                    currentSituation.getPeakFeedin_kW(),
                    currentSituation.connectionMetaData.getContractedFeedinCapacity_kW());
        } finally {
            em.f_removeEnergyCoop(group, em.p_timeParameters, em.p_timeVariables);
            em.c_actors.remove(group);
        }
    }

    /** A joint contract is the point of a group: together the members need no more than added up. */
    @Test
    void aGroupTogetherNeedsNoMoreThanItsMembersAddedUp() {
        GroupContractValues delivery = groupContractOf(withOwnData).getDelivery().getScenario();

        assertTrue(delivery.getCollectivePeak_kW() > 0, "the group takes power from the grid");
        assertTrue(delivery.getCollectivePeak_kW() <= delivery.getCumulativeIndividualPeak_kW() + 1e-6,
                "the peak of the group is at most the members' own peaks added up");
        assertTrue(delivery.getGroupContractCapacity_kW() <= delivery.getCollectivePeak_kW() + 1e-6,
                "the group contract capacity is at most the peak of the group");
    }

    @Test
    void moreSolarPanelsMoveTheScenarioAndNotTheCurrentSituation() {
        GroupContract served = groupContractOf(withOwnData);

        assertTrue(served.getFeedin().getScenario().getCumulativeIndividualPeak_kW()
                        > served.getFeedin().getCurrentSituation().getCumulativeIndividualPeak_kW() + 1e-6,
                "the member with more solar panels feeds in more at its peak");
    }

    @Test
    void aGroupWithAMemberWithoutOwnDataHasNoCurrentSituation() {
        GroupContract served = groupContractOf(List.of(withOwnData.get(0), withoutOwnData));

        assertNull(served.getDelivery().getCurrentSituation());
        assertNull(served.getFeedin().getCurrentSituation());
        assertNotNull(served.getDelivery().getScenario().getCollectivePeak_kW(), "the scenario is still served");
    }

    @Test
    void anEnergyHubIsServedItsGroupContract() {
        String hubId = session.configureEnergyHub(ids(withOwnData)).getCoopId();
        try {
            ResultsData results = session.getResultsData(new ResultsScopeRequest.Coop(hubId));

            assertNotNull(results.getGroupContract());
            assertNotNull(results.getGroupContract().getDelivery().getScenario().getGroupContractCapacity_kW());
        } finally {
            session.clearEnergyHub();
        }
    }

    @Test
    void theAreaAndOneConnectionCarryNoGroupContract() {
        ResultsData area = session.getResultsData(ResultsScopeRequest.Model.INSTANCE);
        ResultsData connection = session.getResultsData(
                new ResultsScopeRequest.Connection(withOwnData.get(0).p_gridConnectionID));

        for (ResultsData results : List.of(area, connection)) {
            assertNull(results.getGroupContract());
            assertTrue(Arrays.asList(results.getScope().getNotApplicable()).contains("groupContract"));
        }
    }

    // ------------------------------------------------------------------ helpers

    private static GroupContract groupContractOf(List<GridConnection> members) {
        String coopId = session.configureCustomCoop(ids(members));
        try {
            ResultsData results = session.getResultsData(new ResultsScopeRequest.Coop(coopId));
            assertNotNull(results.getGroupContract(), "a group carries its group contract");
            return results.getGroupContract();
        } finally {
            session.removeCustomCoop();
        }
    }

    private static List<String> ids(List<GridConnection> connections) {
        return connections.stream().map(gc -> gc.p_gridConnectionID).toList();
    }

    private static void assertValues(
            GroupContractValues served,
            double groupContractCapacity_kW,
            double cumulativeIndividualPeak_kW,
            double collectivePeak_kW,
            double cumulativeContractedCapacity_kW
    ) {
        assertNotNull(served);
        assertEquals(groupContractCapacity_kW, served.getGroupContractCapacity_kW(), 1e-9);
        assertEquals(cumulativeIndividualPeak_kW, served.getCumulativeIndividualPeak_kW(), 1e-9);
        assertEquals(collectivePeak_kW, served.getCollectivePeak_kW(), 1e-9);
        assertEquals(cumulativeContractedCapacity_kW, served.getCumulativeContractedCapacity_kW(), 1e-9);
    }
}
