package energy.lux.engine.energyassets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import energy.lux.engine.I_AssetOwner;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips.TripRecord;
import energy.lux.engine.dataclasses.J_FlowPacket;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.energyassets.J_EAEV.EVTrip;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargePointRegistration;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargingRequest;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_VehicleType;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The trips of an EV as it drives them: the trips come from its trip tracker, the energy they need from the EV. The
 * EV charges 11 kW into 60 kWh and uses 0.2 kWh/km.
 */
public class J_EAEVTest {
    private static final double timeStep_h = 0.25;

    // 1 January 2023 is a Sunday, so the run starts six days into the week.
    private static final J_TimeParameters timeParameters = new J_TimeParameters(timeStep_h, 2023, 0, 3 * 168, 26, 2);

    private static final List<TripRecord> trips = List.of(new TripRecord(10.0, 11.0, 30), new TripRecord(12.0, 13.0, 100));

    // The 30 km trip needs 6 kWh, plus the 9 kWh of the 100 km trip that the hour in between cannot charge, plus the
    // 10 kWh buffer. The 100 km trip needs 20 kWh plus the buffer.
    @Test
    void evTripsCarryTheEnergyNeedTheEVGetsWhenItLeaves() {
        J_ActivityTrackerTrips tracker = new J_ActivityTrackerTrips(timeParameters, trips);
        J_EAEV ev = createEV(tracker);
        tracker.setStartIndex(ev, new J_TimeVariables(0, timeParameters), noChargePoint);

        List<EVTrip> evTrips = ev.getEVTripsStartingBetween(0, 24);

        assertEquals(List.of(new EVTrip(10.0, 11.0, 30, 25.0), new EVTrip(12.0, 13.0, 100, 30.0)), evTrips);
        assertEquals(ev.getEnergyNeedForNextTrip_kWh(), evTrips.get(0).energyNeedAtDeparture_kWh());
    }

    @Test
    void evTripsReportTheDrivenDistance() {
        J_ActivityTrackerTrips tracker = new J_ActivityTrackerTrips(timeParameters, trips);
        J_EAEV ev = createEV(tracker);
        tracker.setDistanceScaling_fr(0.5);

        // 15 km is 3 kWh; the 50 km trip after it fits in the hour between.
        assertEquals(
                List.of(new EVTrip(10.0, 11.0, 15, 13.0), new EVTrip(12.0, 13.0, 50, 20.0)),
                ev.getEVTripsStartingBetween(0, 24)
        );
    }

    // The trip after the last one asked for still counts: the hour after the 30 km trip cannot charge the 100 km one.
    @Test
    void theTripAfterTheLastOneAskedForCounts() {
        J_EAEV ev = createEV(new J_ActivityTrackerTrips(timeParameters, trips));

        assertEquals(List.of(new EVTrip(10.0, 11.0, 30, 25.0)), ev.getEVTripsStartingBetween(0, 12));
    }

    // The run starts on Sunday 1 January, so the first trip after it is Monday 08:00, hour 32. The Monday evening
    // trip after it fits in the 8.5 hours between, so only the buffer is added.
    @Test
    void aRepeatedWeekDepartsOnTheTimeline() {
        List<TripRecord> week = List.of(new TripRecord(8.0, 8.5, 20), new TripRecord(17.0, 17.75, 20));
        J_ActivityTrackerTrips tracker =
                new J_ActivityTrackerTrips(week, timeParameters, new J_TimeVariables(0, timeParameters));
        J_EAEV ev = createEV(tracker);

        assertEquals(List.of(new EVTrip(32.0, 32.5, 20, 14.0)), ev.getEVTripsStartingBetween(0, 33));
    }

    @Test
    void anEVWithoutATripTrackerHasNoTrips() {
        J_EAEV ev = createEV(null);

        assertThrows(IllegalStateException.class, () -> ev.getEVTripsStartingBetween(0, 24));
    }

    // V2G: 11 kW for a quarter hour reaches the grid, so 2.75 kWh; at a charge efficiency of 90% the battery gives 2.75 / 0.9.
    @Test
    void v2gTakesTheDischargeLossFromTheBattery() {
        J_EAEV ev = new J_EAEV(new StubOwner(), 11, 60, 0.5, 0.9, timeParameters, 0.2, 1, OL_VehicleType.CAR, null);
        ev.setV2GActive(true);

        J_FlowPacket flows = ev.f_updateAllFlows(-1, new J_TimeVariables(0, timeParameters));

        assertEquals(-11.0, flows.flowsMap.get(OL_EnergyCarriers.ELECTRICITY), 1e-9);
        assertEquals(30.0 - 2.75 / 0.9, ev.getCurrentSOC_kWh(), 1e-9);
        assertEquals(11.0 / 0.9 - 11.0, flows.energyLost_kW, 1e-9);
        assertEquals(11.0 / 0.9 - 11.0, flows.energyUse_kW, 1e-9);
    }

    @Test
    void aChargeEfficiencyAboveOneIsRefused() {
        assertThrows(IllegalArgumentException.class,
                () -> new J_EAEV(new StubOwner(), 11, 60, 0.5, 1.1, timeParameters, 0.2, 1, OL_VehicleType.CAR, null));
    }

    private static J_EAEV createEV(J_ActivityTrackerTrips tracker) {
        return new J_EAEV(new StubOwner(), 11, 60, 0.5, 0.9, timeParameters, 0.2, 1, OL_VehicleType.CAR, tracker);
    }

    private static final I_ChargePointRegistration noChargePoint = new I_ChargePointRegistration() {
        public void registerChargingRequest(I_ChargingRequest chargingRequest) {}

        public void deregisterChargingRequest(I_ChargingRequest chargingRequest) {}

        public boolean isRegistered(I_ChargingRequest chargingRequest) {
            return false;
        }
    };

    private static final class StubOwner implements I_AssetOwner {
        public void f_connectToJ_EA(J_EA ea, J_TimeParameters timeParameters) {}

        public void f_removeTheJ_EA(J_EA ea) {}

        public boolean f_isActive() {
            return true;
        }
    }
}
