package energy.lux.loader;
import energy.lux.engine.*;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.optionlists.*;
import java.util.*;

/**
 * Zero_Interface {@code f_UIStartup} asset-ordering equivalent — the interface-agent startup that AnyLogic
 * ALWAYS runs after the loader and before any run (so the goldens carry its state). Verbatim ports of
 * {@code f_initialChargerOrder} (Zero_Interface Functions.java:1942-1989),
 * {@code f_initializePrivateAndPublicParkingCarsOrder} (:2798-2846), {@code f_getNumberOfCarsPerCharger}
 * (:2964-2983) and {@code f_shuffleListWithFixedSeed} (:3759-3773).
 *
 * <p>The ONE physics side-effect (the reason this must run for golden parity): petrol cars of houses WITHOUT
 * eigen oprit are distributed over the public chargers, and the cars mapped to ACTIVE chargers are
 * {@code removeEnergyAsset}'d (they "become" the charger's default EVs) — source :2834-2839. That distribution
 * ({@code EnergyModel.c_mappingOfVehiclesPerCharger}) is the only thing this class still leaves on the model:
 * it cannot be rebuilt later, because the cars it names are gone from their houses by then.
 *
 * <p>The MRU ORDERINGS the source also builds here are interface state, not model state, and now live as fields
 * on {@code uiservices.inputs.MobilityInputs}, which derives them on demand. What stays here is their RNG cost:
 * the shuffles below sit at a fixed position in the model's shared draw stream and every later draw depends on
 * it, so they run whether or not anyone reads the result.
 *
 * <p><b>RNG:</b> {@code f_shuffleListWithFixedSeed} draws {@code randomTrue} from the shared compat-Agent
 * stream (same stream as the trip-tracker {@code uniform_discr} draws), in load order AFTER all loader draws —
 * mechanism-faithful and self-consistent, but NOT AnyLogic-bit-equal (declared LoaderRandom line). Despite the
 * source function's name there is NO own fixed seed: it uses the model's shared default generator.
 *
 * <p><b>f_initialParkingSpacesOrder</b> (part of the source's f_initialAssetOrdering) is a documented no-op
 * headless: parking-space agents are not ported and Woonwijk has none (0 draws in AnyLogic too).
 *
 * <p>BUSINESSPARK safety: CS1 is the only charger (shuffle of size 1 = 0 draws), there are no houses (both
 * parking lists stay empty, 0 draws), and no car is ever mapped/removed — the BP anchors stay bit-identical.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class InterfaceStartup {

    private InterfaceStartup() {}

    /**
     * f_initialAssetOrdering (Zero_Interface Functions.java:550-563), the state-mutating subset in SOURCE order:
     * f_initialElectricVehiclesOrder (:552, BEFORE the removal — c_orderedVehicles keeps stale refs to removed
     * petrol cars, exactly like AnyLogic) → charger order (:557) → parking-cars order + removal (:558) →
     * f_initializeAdditionalVehicles (:559, AFTER the removal). The skipped members (:553-556 PV/PT/heating/
     * parking-space orders, :560 project hook) do 0 RNG draws on both demos (verified) and live elsewhere
     * headless (ParityHarness and the uiservices.inputs classes build ordered PV/heating lists on demand).
     */
    public static void initialAssetOrdering(EnergyModel energyModel) {
        energyModel.f_initialVehicleOrdering_preRemoval();
        List<GCPublicCharger> orderedPublicChargers = f_initialChargerOrder(energyModel);
        f_initializePrivateAndPublicParkingCarsOrder(energyModel, orderedPublicChargers);
        energyModel.f_initialVehicleOrdering_postRemoval();
    }

    /**
     * Verbatim f_initialChargerOrder (Zero_Interface Functions.java:1942-1989), reduced to the part that has
     * an effect outside this class: the charging-management check and the SHUFFLED public-charger order that
     * decides which charger gets which cars below.
     *
     * <p>The source also derives the V1G/V2G MRU orders here. Those are pure derived state — capability-based
     * insertion, inactive chargers appended, ZERO random draws — and they are interface state, not model
     * state, so they are rebuilt on demand by {@code uiservices.inputs.MobilityInputs} instead of being parked
     * on the model. Dropping them here does not move the RNG cursor by a single draw.
     *
     * @return the shuffled public-charger order, for the car distribution below.
     */
    static List<GCPublicCharger> f_initialChargerOrder(EnergyModel energyModel) {
        List<GCPublicCharger> orderedPublicChargers = new ArrayList<>();

        for (GCPublicCharger gc : energyModel.PublicChargers) {
            if (gc.f_getChargingManagement() == null) {
                throw new RuntimeException("Public charger found without chargingmanagement!");
            }
            //Add to total public charger collection
            orderedPublicChargers.add(gc);
        }

        f_shuffleListWithFixedSeed(energyModel, orderedPublicChargers);
        return orderedPublicChargers;
    }

    /** Verbatim f_initializePrivateAndPublicParkingCarsOrder (Zero_Interface Functions.java:2798-2846). */
    static void f_initializePrivateAndPublicParkingCarsOrder(EnergyModel energyModel, List<GCPublicCharger> orderedPublicChargers) {
        //Get all public and private parked cars
        // NOTE: orderedVehiclesPrivateParking is consumed by NOBODY after this method — MobilityInputs owns
        // and rebuilds the private-parking order itself. It is still built and shuffled here because the
        // shuffle CONSUMES DRAWS from the model's shared stream, in this position, and every draw after it
        // (including the public-parked-car shuffle on the next line) depends on that cursor. Deleting it
        // would silently move both demos off their anchors. Do not "clean it up".
        List<I_Vehicle> orderedVehiclesPrivateParking = new ArrayList<>();
        List<J_EAFuelVehicle> allPublicParkedCars = new ArrayList<>();
        for (GCHouse house : energyModel.Houses) {
            if (house.p_eigenOprit) {
                orderedVehiclesPrivateParking.addAll(house.c_vehicleAssets);
            } else {
                allPublicParkedCars.addAll(house.c_petroleumFuelVehicles);
            }
        }

        //Shuffle the collections to not have skewed initialization
        f_shuffleListWithFixedSeed(energyModel, orderedVehiclesPrivateParking);
        f_shuffleListWithFixedSeed(energyModel, allPublicParkedCars);

        //Get the total amount of public chargers
        int totalChargers = orderedPublicChargers.size();

        if (totalChargers > 0) {
            // Fair distribution of vehicles across chargers
            List<Integer> numberOfCarsPerCharger = f_getNumberOfCarsPerCharger(allPublicParkedCars.size(), totalChargers);

            // Assign vehicles to chargers
            energyModel.c_mappingOfVehiclesPerCharger.clear();
            int index = 0;
            for (int i = 0; i < totalChargers; i++) {
                GCPublicCharger charger = orderedPublicChargers.get(i);
                int numberOfCars = numberOfCarsPerCharger.get(i);

                List<J_EAFuelVehicle> assignedCars = new ArrayList<>(allPublicParkedCars.subList(index, index + numberOfCars));
                energyModel.c_mappingOfVehiclesPerCharger.put(charger.p_uid, assignedCars);

                // Place vehicles depending on whether the charger is active
                if (charger.v_isActive) {
                    for (J_EAFuelVehicle car : assignedCars) {
                        J_ActivityTrackerTrips tripTracker = car.getTripTracker(); //Needed, as triptracker is removed when removeEnergyAsset is called.
                        car.removeEnergyAsset();
                        car.setTripTracker(tripTracker);//Re-set the triptracker again, for storing.
                    }
                }

                index += numberOfCars;
            }
        }
    }

    /** Verbatim f_getNumberOfCarsPerCharger (Zero_Interface Functions.java:2964-2983). No RNG. */
    static List<Integer> f_getNumberOfCarsPerCharger(int totalPublicParkedCars, int totalPublicChargers) {
        List<Integer> numberOfCarsPerCharger = new ArrayList<>();
        if (totalPublicChargers > 0) {

            int baseNumberOfCars = (int) Math.floor(totalPublicParkedCars / totalPublicChargers); //Could also simply be totalPublicParkedCars / totalPublicChargers, as int/int is already floored, but just to make sure what should happen here it is written in full
            int remainingCars = totalPublicParkedCars % totalPublicChargers;  // extra vehicles that can be distributed

            for (int i = 0; i < totalPublicChargers; i++) {
                if (i < remainingCars) {
                    numberOfCarsPerCharger.add(baseNumberOfCars + 1); // some chargers get one extra
                } else {
                    numberOfCarsPerCharger.add(baseNumberOfCars);
                }
            }
        }

        return numberOfCarsPerCharger;
    }

    /**
     * Verbatim f_shuffleListWithFixedSeed (Zero_Interface Functions.java:3759-3773). NOT Fisher-Yates-standard
     * and — despite the name — NO own seed: a VARIABLE number of {@code randomTrue} draws per step (1..i+1),
     * where the last candidate {@code k == i} is {@code randomTrue(1.0)} and still consumes a draw. Do not
     * replace with {@code Collections.shuffle}.
     */
    static void f_shuffleListWithFixedSeed(EnergyModel energyModel, List<?> list) {
        for (int i = list.size() - 1; i > 0; i--) {
            int j = 0;
            // Go through all possible positions 0..i
            for (int k = 0; k <= i; k++) {
                // With probability 1/(remaining slots), pick this position
                if (energyModel.randomTrue(1.0 / (i - k + 1))) {
                    j = k;
                    break; // stop after choosing
                }
            }
            Collections.swap(list, i, j);
        }
    }
}
