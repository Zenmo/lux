package energy.lux.engine.energyassets;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.*;
import energy.lux.engine.*;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.optionlists.*;

@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")

@JsonTypeInfo(
        use = JsonTypeInfo.Id.CLASS,
        include = JsonTypeInfo.As.PROPERTY,
        // 👈 this will be the field name in your JSON
property = "type"
        )
public interface I_Vehicle {
    // These methods can't have default implementations because they use the Object States.
    I_AssetOwner getOwner();

    boolean startTrip(J_TimeVariables timeVariables);

    boolean endTrip(double tripDist_km);

    void setVehicleScaling(double vehicleScaling);

    void setTripTracker(J_ActivityTrackerTrips tracker);

    void setAvailability(boolean available);

    J_ActivityTrackerTrips getTripTracker();

    boolean getAvailability();

    double getVehicleScaling_fr();

    double getEnergyConsumption_kWhpkm();

    OL_VehicleType getVehicleType();

    OL_EnergyCarriers getFuelType();

    // Temporary, till fully replaced with getVehicleType() (Car, Van, Truck, Tractor) and
    // getFuelType() (ELE, Petrol, h2)
    OL_EnergyAssetType getEAType();
}
