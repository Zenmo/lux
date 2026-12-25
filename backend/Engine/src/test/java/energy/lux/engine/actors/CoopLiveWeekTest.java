package energy.lux.engine.actors;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.anylogic.engine.analysis.DataSet;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.dataclasses.TimeVariables;
import energy.lux.engine.datastructures.FlowsMap;
import energy.lux.engine.datastructures.ValueMap;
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
    private final TimeParameters timeParameters = new TimeParameters(0.25, 2023, 0.0, 8760.0, 18, 49);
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
        energyModel.timeParameters = timeParameters;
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
        EnergyCoop coop = energyModel.addEnergyCoop(new ArrayList<>(List.of(bakery, battery)), timeParameters, "group");
        coop.addMemberGCs(new ArrayList<>(List.of(garage)), timeParameters);

        // The bakery plus the garage at every moment, each moment once. The switched-off battery does not count.
        List<Double> times = List.of(0.0, 0.25, 0.5, 0.75, 1.0);
        List<Double> sums = List.of(10.0, 11.0, 12.0, 18.0, 20.0);
        List<Double> nothing = List.of(0.0, 0.0, 0.0, 0.0, 0.0);
        assertPoints(times, sums, coop.liveData.totalDemand_kW);
        assertPoints(times, nothing, coop.liveData.totalSupply_kW);
        assertPoints(times, sums, coop.liveData.liveDemandDataSetMap_kW.get(OL_EnergyCarriers.ELECTRICITY));
        assertPoints(times, sums, coop.liveData.liveElectricityBalance_kW);
        assertPoints(times, nothing, coop.liveData.batteryStateOfCharge_fr);
    }

    @Test
    void theGroupListsItsSwitchedOnConnectionsInOrder() {
        EnergyCoop coop = energyModel.addEnergyCoop(new ArrayList<>(List.of(bakery, battery)), timeParameters, "group");
        coop.addMemberGCs(new ArrayList<>(List.of(garage)), timeParameters);

        assertEquals(List.of(bakery, garage), coop.getAllActiveChildMemberGridConnections());
    }

    @Test
    void aGroupMadeRightAfterAYearRunEndsItsWeekAtTheSameMoment() {
        // A year run leaves the time variables at the next step; the step counter stays where it was.
        energyModel.timeVariables = new TimeVariables(energyModel.timeStepsElapsed, timeParameters);

        EnergyCoop coop = energyModel.addEnergyCoop(
                new ArrayList<>(List.of(bakery, battery, garage)), timeParameters, "group");

        List<Double> times = List.of(0.0, 0.25, 0.5, 0.75, 1.0);
        List<Double> sums = List.of(10.0, 11.0, 12.0, 18.0, 20.0);
        assertPoints(times, sums, coop.liveData.totalDemand_kW);
    }

    /** The clock as a step leaves it: the time variables describe that step, the step counter points at the next. */
    private void moveClockTo(int step) {
        energyModel.timeVariables = new TimeVariables(step, timeParameters);
        energyModel.timeStepsElapsed = step + 1;
    }

    /** A connection made at the current moment, the way the engine makes one, with its week filled up to now. */
    private GridConnection connection(String id) {
        GCUtility connection = new GCUtility();
        connection.energyModel = energyModel;
        connection.gridConnectionID = id;
        connection.onCreate();
        connection.liveData.createNewLiveDataSets(timeParameters, energyModel.timeVariables);
        return connection;
    }

    /** What a connection writes down at the current moment: it uses this much electricity and produces nothing. */
    private void log(GridConnection connection, double demand_kW) {
        FlowsMap demand = new FlowsMap();
        demand.addFlow(OL_EnergyCarriers.ELECTRICITY, demand_kW);
        connection.liveData.addTimeStep(
                energyModel.timeVariables.getSimulationTime_h(),
                demand,
                demand,
                new FlowsMap(),
                new ValueMap<>(OL_AssetFlowCategories.class),
                0,
                demand_kW,
                0,
                0,
                0,
                0
        );
    }

    private void switchOff(GridConnection connection) {
        connection.isActive = false;
        energyModel.gridConnections.remove(connection);
        energyModel.pausedGridConnections.add(connection);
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
