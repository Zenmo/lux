package energy.lux.engine.dataclasses;

import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;
import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.energyassets.J_EAFuelVehicle;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GCPublicCharger;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The orders the interface works through: which connection or vehicle a slider takes next, and which vehicles
 * belong to which company or charger. Built once per load by {@code energy.lux.loader.InterfaceStartup} and
 * mutated in place by the input effects.
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class OrderedCollections {

    //Houses
    // Without PV first, then with PV.
    public List<GCHouse> orderedPVHouses = new ArrayList<>();
    // Without heat pump first, then with one.
    public List<GridConnection> orderedHeatingHouses = new ArrayList<>();
    // Without photothermal panel first, then with one.
    public List<GCHouse> orderedPTHouses = new ArrayList<>();

    //Companies
    // Without PV first, then generic with PV, then detailed with PV.
    public List<GCUtility> orderedPVCompanies = new ArrayList<>();
    // Without heat pump first, then with one.
    public List<GridConnection> orderedHeatingCompanies = new ArrayList<>();

    //Chargers
    // Shuffled; a toggled charger moves to index 0.
    public List<GCPublicCharger> orderedPublicChargers = new ArrayList<>();
    // Capable chargers first, inactive ones last.
    public List<GCPublicCharger> orderedV1GChargers = new ArrayList<>();
    public List<GCPublicCharger> orderedV2GChargers = new ArrayList<>();

    //Vehicles
    // Fuel vehicles first, then the EVs that no company owns.
    public List<I_Vehicle> orderedVehicles = new ArrayList<>();
    // Every vehicle of a driveway house, shuffled.
    public List<I_Vehicle> orderedVehiclesPrivateParking = new ArrayList<>();
    // Company p_uid -> the vehicles added on top of its current fleet.
    public Map<String, List<I_Vehicle>> additionalVehicles = new LinkedHashMap<>();
    // Charger p_uid -> the petrol cars parked there at load, which an active charger then removed.
    public Map<String, List<J_EAFuelVehicle>> mappingOfVehiclesPerCharger = new LinkedHashMap<>();
}
