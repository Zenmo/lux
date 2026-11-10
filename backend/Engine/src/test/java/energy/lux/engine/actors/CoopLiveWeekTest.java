package energy.lux.engine.actors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.anylogic.engine.analysis.DataSet;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.datastructures.J_FlowsMap;
import energy.lux.engine.datastructures.J_ValueMap;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * A group made while the simulation runs starts with the past week of its connections that are switched on, added up
 * per moment. So its own live data can be shown at once, also for a group made a minute ago.
 */
class CoopLiveWeekTest {
    /** The five moments, and the bakery plus the garage at each of them. */
    private static final List<Double> FIVE_MOMENTS = List.of(0.0, 0.25, 0.5, 0.75, 1.0);
    private static final List<Double> BAKERY_PLUS_GARAGE = List.of(10.0, 11.0, 12.0, 18.0, 20.0);

    private final J_TimeParameters timeParameters = new J_TimeParameters(0.25, 2023, 0.0, 8760.0, 18, 49);
    private final EnergyModel energyModel = new EnergyModel();
    private GridConnection bakery;
    private GridConnection battery;
    private GridConnection garage;

    /**
     * Five quarter hours with three connections. The bakery runs from the start. The battery runs for two quarter
     * hours and is then switched off, like an energy hub's battery set back to zero. The garage is switched on
     * halfway, so its week up to that moment is filled with zeros.
     */
    @BeforeEach
    void fiveQuarterHours() {
        energyModel.p_timeParameters = timeParameters;
        moveClockTo(0);
        bakery = connection("bakery");
        battery = connection("battery");
        for (int step = 0; step <= 4; step++) {
            moveClockTo(step);
            log(bakery, 10 + step);
            if (step <= 1) {
                log(battery, 7);
            }
            if (step >= 3) {
                log(garage, step + 2);
            }
            if (step == 1) {
                switchOff(battery);
            }
            if (step == 2) {
                garage = connection("garage");
            }
        }
    }

    @Test
    void aNewGroupStartsWithThePastWeekOfItsSwitchedOnConnectionsAddedUpPerMoment() {
        // Made in two steps, like an energy hub: first the chosen connections, then one more.
        EnergyCoop coop = energyModel.f_addEnergyCoop(new ArrayList<>(List.of(bakery, battery)), timeParameters, "group");
        coop.f_addMemberGCs(new ArrayList<>(List.of(garage)), timeParameters);

        // The bakery plus the garage at every moment, each moment once. The switched-off battery does not count.
        List<Double> nothing = List.of(0.0, 0.0, 0.0, 0.0, 0.0);
        assertPoints(FIVE_MOMENTS, BAKERY_PLUS_GARAGE, coop.v_liveData.data_totalDemand_kW);
        assertPoints(FIVE_MOMENTS, nothing, coop.v_liveData.data_totalSupply_kW);
        assertPoints(FIVE_MOMENTS, BAKERY_PLUS_GARAGE, coop.v_liveData.dsm_liveDemand_kW.get(OL_EnergyCarriers.ELECTRICITY));
        assertPoints(FIVE_MOMENTS, BAKERY_PLUS_GARAGE, coop.v_liveData.data_liveElectricityBalance_kW);
        assertPoints(FIVE_MOMENTS, nothing, coop.v_liveData.data_batterySOC_fr);
    }

    @Test
    void theGroupListsItsSwitchedOnConnectionsInOrder() {
        EnergyCoop coop = energyModel.f_addEnergyCoop(new ArrayList<>(List.of(bakery, battery)), timeParameters, "group");
        coop.f_addMemberGCs(new ArrayList<>(List.of(garage)), timeParameters);

        assertEquals(List.of(bakery, garage), coop.f_getAllActiveChildMemberGridConnections());
    }

    @Test
    void aCoopMadeToReadOnceHasTheSameWeekAndLeavesTheModelAsItWas() {
        List<EnergyCoop> coops = new ArrayList<>(energyModel.pop_energyCoops);
        int actors = energyModel.c_actors.size();

        EnergyCoop coop = energyModel.f_createReadOnlyEnergyCoop(
                new ArrayList<>(List.of(bakery, battery, garage)), timeParameters);

        // The week a group in the model starts with: the switched-on connections, added up per moment.
        assertPoints(FIVE_MOMENTS, BAKERY_PLUS_GARAGE, coop.v_liveData.data_totalDemand_kW);
        assertPoints(FIVE_MOMENTS, BAKERY_PLUS_GARAGE, coop.v_liveData.dsm_liveDemand_kW.get(OL_EnergyCarriers.ELECTRICITY));
        assertEquals(List.of(bakery, garage), coop.f_getAllActiveChildMemberGridConnections());
        // But the model holds no new group, and no connection belongs to one.
        assertEquals(coops, energyModel.pop_energyCoops);
        assertEquals(actors, energyModel.c_actors.size());
        for (GridConnection connection : List.of(bakery, battery, garage)) {
            assertTrue(connection.c_parentCoops.isEmpty(), connection.p_gridConnectionID);
        }
    }

    private void moveClockTo(int step) {
        energyModel.p_timeVariables = new J_TimeVariables(step, timeParameters);
    }

    /** A connection made at the current moment, the way the engine makes one, with its week filled up to now. */
    private GridConnection connection(String id) {
        GCUtility connection = new GCUtility();
        connection.energyModel = energyModel;
        connection.p_gridConnectionID = id;
        connection.onCreate();
        connection.v_liveData.createNewLiveDataSets(timeParameters, energyModel.p_timeVariables);
        return connection;
    }

    /** What a connection writes down at the current moment: it uses this much electricity and produces nothing. */
    private void log(GridConnection connection, double demand_kW) {
        J_FlowsMap demand = new J_FlowsMap();
        demand.addFlow(OL_EnergyCarriers.ELECTRICITY, demand_kW);
        connection.v_liveData.addTimeStep(
                energyModel.p_timeVariables.getAnyLogicTime_h(),
                demand,
                demand,
                new J_FlowsMap(),
                new J_ValueMap<>(OL_AssetFlowCategories.class),
                0,
                demand_kW,
                0,
                0,
                0
        );
    }

    private void switchOff(GridConnection connection) {
        connection.v_isActive = false;
        energyModel.c_gridConnections.remove(connection);
        energyModel.c_pausedGridConnections.add(connection);
    }

    private static void assertPoints(List<Double> times, List<Double> values, DataSet dataSet) {
        List<Double> actualTimes = new ArrayList<>();
        List<Double> actualValues = new ArrayList<>();
        for (int i = 0; i < dataSet.size(); i++) {
            actualTimes.add(dataSet.getX(i));
            actualValues.add(dataSet.getY(i));
        }
        assertEquals(times, actualTimes);
        assertEquals(values, actualValues);
    }
}
