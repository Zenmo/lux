package energy.lux.engine.energyassets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import energy.lux.engine.I_AssetOwner;
import energy.lux.engine.activitytrackers.ActivityTrackerTrips;
import energy.lux.engine.activitytrackers.ActivityTrackerTrips.TripRecord;
import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.dataclasses.TimeVariables;
import energy.lux.engine.energyassets.EAElectricVehicle.ElectricVehicleTrip;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargePointRegistration;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargingRequest;
import energy.lux.engine.optionlists.OL_VehicleType;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The trips of an EV as it drives them: the trips come from its trip tracker, the energy they need from the EV. The
 * EV charges 11 kW into 60 kWh and uses 0.2 kWh/km.
 */
public class EAElectricVehicleTest {
    private static final double timeStep_h = 0.25;

    // 1 January 2023 is a Sunday, so the run starts six days into the week.
    private static final TimeParameters timeParameters = new TimeParameters(timeStep_h, 2023, 0, 3 * 168, 26, 2);

    private static final List<TripRecord> trips = List.of(new TripRecord(10.0, 11.0, 30), new TripRecord(12.0, 13.0, 100));

    // The 30 km trip needs 6 kWh, plus the 9 kWh of the 100 km trip that the hour in between cannot charge, plus the
    // 10 kWh buffer. The 100 km trip needs 20 kWh plus the buffer.
    @Test
    void electricVehicleTripsCarryTheEnergyNeedTheElectricVehicleGetsWhenItLeaves() {
        ActivityTrackerTrips tracker = new ActivityTrackerTrips(timeParameters, trips);
        EAElectricVehicle electricVehicle = createElectricVehicle(tracker);
        tracker.setStartIndex(electricVehicle, new TimeVariables(0, timeParameters), noChargePoint);

        List<ElectricVehicleTrip> electricVehicleTrips = electricVehicle.getElectricVehicleTripsStartingBetween(0, 24);

        assertEquals(List.of(new ElectricVehicleTrip(10.0, 11.0, 30, 25.0), new ElectricVehicleTrip(12.0, 13.0, 100, 30.0)), electricVehicleTrips);
        assertEquals(electricVehicle.getEnergyNeedForNextTrip_kWh(), electricVehicleTrips.get(0).energyNeedAtDeparture_kWh());
    }

    @Test
    void electricVehicleTripsReportTheDrivenDistance() {
        ActivityTrackerTrips tracker = new ActivityTrackerTrips(timeParameters, trips);
        EAElectricVehicle electricVehicle = createElectricVehicle(tracker);
        tracker.setDistanceScaling_fr(0.5);

        // 15 km is 3 kWh; the 50 km trip after it fits in the hour between.
        assertEquals(
                List.of(new ElectricVehicleTrip(10.0, 11.0, 15, 13.0), new ElectricVehicleTrip(12.0, 13.0, 50, 20.0)),
                electricVehicle.getElectricVehicleTripsStartingBetween(0, 24)
        );
    }

    // The trip after the last one asked for still counts: the hour after the 30 km trip cannot charge the 100 km one.
    @Test
    void theTripAfterTheLastOneAskedForCounts() {
        EAElectricVehicle electricVehicle = createElectricVehicle(new ActivityTrackerTrips(timeParameters, trips));

        assertEquals(List.of(new ElectricVehicleTrip(10.0, 11.0, 30, 25.0)), electricVehicle.getElectricVehicleTripsStartingBetween(0, 12));
    }

    // The run starts on Sunday 1 January, so the first trip after it is Monday 08:00, hour 32. The Monday evening
    // trip after it fits in the 8.5 hours between, so only the buffer is added.
    @Test
    void aRepeatedWeekDepartsOnTheTimeline() {
        List<TripRecord> week = List.of(new TripRecord(8.0, 8.5, 20), new TripRecord(17.0, 17.75, 20));
        ActivityTrackerTrips tracker =
                new ActivityTrackerTrips(week, timeParameters, new TimeVariables(0, timeParameters));
        EAElectricVehicle electricVehicle = createElectricVehicle(tracker);

        assertEquals(List.of(new ElectricVehicleTrip(32.0, 32.5, 20, 14.0)), electricVehicle.getElectricVehicleTripsStartingBetween(0, 33));
    }

    @Test
    void anElectricVehicleWithoutATripTrackerHasNoTrips() {
        EAElectricVehicle electricVehicle = createElectricVehicle(null);

        assertThrows(IllegalStateException.class, () -> electricVehicle.getElectricVehicleTripsStartingBetween(0, 24));
    }

    private static EAElectricVehicle createElectricVehicle(ActivityTrackerTrips tracker) {
        return new EAElectricVehicle(new StubOwner(), 11, 60, 0.5, timeParameters, 0.2, 1, OL_VehicleType.CAR, tracker);
    }

    private static final I_ChargePointRegistration noChargePoint = new I_ChargePointRegistration() {
        public void registerChargingRequest(I_ChargingRequest chargingRequest) {}

        public void deregisterChargingRequest(I_ChargingRequest chargingRequest) {}

        public boolean isRegistered(I_ChargingRequest chargingRequest) {
            return false;
        }
    };

    private static final class StubOwner implements I_AssetOwner {
        public void connectToEA(EA ea, TimeParameters timeParameters) {}

        public void removeTheEA(EA ea) {}

        public boolean isActive() {
            return true;
        }
    }
}
