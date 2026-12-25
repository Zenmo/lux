package energy.lux.loader;
import static com.anylogic.engine.UtilitiesCollection.findAll;
import energy.lux.engine.*;
import energy.lux.engine.activitytrackers.ActivityTrackerTrips;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.optionlists.*;
import energy.lux.loader.temporary.LoaderRandom;
import java.util.*;
import java.util.stream.Collectors;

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
 * ({@code EnergyModel.orderedCollections.mappingOfVehiclesPerCharger}) is the only thing this class still leaves on the model:
 * it cannot be rebuilt later, because the cars it names are gone from their houses by then.
 *
 * <p>The MRU ORDERINGS the source also builds here live as the {@code c_ordered...} fields on
 * {@link EnergyModel}, built once on demand. What stays here is their RNG cost:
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

    private static final long PRIVATE_PARKING_RNG_SEED = 20240701L;
    private static final long CHARGER_ORDER_RNG_SEED = 20240701L;

    private InterfaceStartup() {}

    /**
     * f_initialAssetOrdering (Zero_Interface Functions.java:550-563), the state-mutating subset in SOURCE order:
     * f_initialElectricVehiclesOrder (:552, BEFORE the removal — orderedCollections.orderedVehicles keeps stale refs to removed
     * petrol cars, exactly like AnyLogic) → charger order (:557) → parking-cars order + removal (:558) →
     * f_initializeAdditionalVehicles (:559, AFTER the removal). The input orderings (:553-556 PV/PT/heating,
     * plus the charger and private-parking MRU lists) are built by {@link #f_initialInputOrdering} in that same
     * source position; they draw from their own seeded streams, so they move the model's shared cursor by 0
     * draws. f_initialParkingSpacesOrder and the :560 project hook remain unported.
     */
    public static void initialAssetOrdering(EnergyModel energyModel) {
        f_initialElectricVehiclesOrder(energyModel);
        f_initialInputOrdering(energyModel);
        List<GCPublicCharger> orderedPublicChargers = f_initialChargerOrder(energyModel);
        f_initializePrivateAndPublicParkingCarsOrder(energyModel, orderedPublicChargers);
        f_initializeAdditionalVehicles(energyModel);
    }

    /**
     * f_initialElectricVehiclesOrder (Zero_Interface Functions.java:503-524) — VERBATIM. Orders the vehicle
     * energy assets for the slider setters: all fuel (petroleum/hydrogen) vehicles FIRST (in energy-asset
     * order), then every EV NOT owned by a company (GCUtility) appended — company EVs are DELIBERATELY excluded
     * ("Companies can not get lower EV then current situation"). Public-charger-owned vehicles are excluded
     * entirely. Runs BEFORE the parking-cars removal below, so the list keeps stale references to the removed
     * petrol cars, exactly like AnyLogic.
     */
    static void f_initialElectricVehiclesOrder(EnergyModel energyModel) {
        // First we make a copy of all the vehicle energy assets
        List<EA> EAs = new ArrayList<>(findAll(energyModel.f_getEnergyAssets(), ea -> !(ea.getOwner() instanceof GCPublicCharger)));
        EAs = EAs.stream().filter(ea -> ea instanceof I_Vehicle).collect(Collectors.toList());
        // Find all the EVs at the start of the simulation
        ArrayList<EA> otherEAs = EAs.stream().filter(ea -> !(ea instanceof EAElectricVehicle)).collect(Collectors.toCollection(ArrayList::new));
        // We make sure that the EVs at the start of the simulation are the last in the list
        for (EA vehicle : EAs) {
            if (vehicle instanceof EAElectricVehicle && !(vehicle.getOwner() instanceof GCUtility)) {
                // Companies can not get lower EV then current situation
                otherEAs.add((EAElectricVehicle) vehicle);
            }
        }
        ArrayList<I_Vehicle> orderedVehicleList = new ArrayList<>();
        for (EA vehicle : otherEAs) {
            orderedVehicleList.add((I_Vehicle) vehicle);
        }
        energyModel.orderedCollections.orderedVehicles = orderedVehicleList;
    }

    /**
     * f_initializeAdditionalVehicles (Zero_Interface Functions.java:3044-3049) — VERBATIM. One empty additional-
     * vehicle list per company GC, keyed by {@code p_uid}. Runs AFTER the parking-cars removal.
     */
    static void f_initializeAdditionalVehicles(EnergyModel energyModel) {
        for (GridConnection GC : energyModel.UtilityConnections) {
            energyModel.orderedCollections.additionalVehicles.put(GC.p_uid, new ArrayList<I_Vehicle>());
        }
    }

    /**
     * f_initialAssetOrdering :553-556 — the orderings the input sliders walk, built onto the model
     * ({@code EnergyModel.c_ordered...}) once per load and idempotent, so a caller that runs without this
     * startup (a bare model in a test) can ask for them and a second ask costs nothing.
     *
     * <p>The two shuffled ones draw from their own seeded {@link LoaderRandom} streams rather than the model's
     * shared one: deterministic per load, not AnyLogic-bit-equal, and 0 draws on the shared cursor so nothing
     * downstream of here moves.
     */
    static void f_initialInputOrdering(EnergyModel energyModel) {
        if (!energyModel.Houses.isEmpty()) {
            energyModel.orderedCollections.orderedPVHouses = f_initialPVHousesOrder(energyModel);
            energyModel.orderedCollections.orderedHeatingHouses = f_initialHeatingHousesOrder(energyModel);
            energyModel.orderedCollections.orderedPTHouses = f_initialPTHousesOrder(energyModel);
            energyModel.orderedCollections.orderedVehiclesPrivateParking = f_initialPrivateParkingVehicleOrder(energyModel);
        }
        if (!energyModel.UtilityConnections.isEmpty()) {
            energyModel.orderedCollections.orderedPVCompanies = f_initialPVCompaniesOrder(energyModel);
            energyModel.orderedCollections.orderedHeatingCompanies = f_initialHeatingCompaniesOrder(energyModel);
        }
        if (!energyModel.PublicChargers.isEmpty()) {
            energyModel.orderedCollections.orderedPublicChargers = f_initialPublicChargerOrder(energyModel);
            energyModel.orderedCollections.orderedV1GChargers = f_initialCapabilityChargerOrder(energyModel, true);
            energyModel.orderedCollections.orderedV2GChargers = f_initialCapabilityChargerOrder(energyModel, false);
        }
    }

    /** Houses without PV first, then houses with PV. */
    private static List<GCHouse> f_initialPVHousesOrder(EnergyModel energyModel) {
        List<GCHouse> houses = new ArrayList<>(energyModel.Houses);
        List<GCHouse> housesWithoutPV = houses.stream().filter(gc -> !gc.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW)).toList();
        List<GCHouse> housesWithPV = new ArrayList<>(houses);
        housesWithPV.removeAll(housesWithoutPV);
        List<GCHouse> ordered = new ArrayList<>(housesWithoutPV);
        ordered.addAll(housesWithPV);
        return ordered;
    }

    /** Companies without PV first, then the generic ones with PV, then the detailed ones with PV. */
    private static List<GCUtility> f_initialPVCompaniesOrder(EnergyModel energyModel) {
        List<GCUtility> companies = new ArrayList<>(energyModel.UtilityConnections);
        List<GCUtility> without = companies.stream().filter(gc -> !gc.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW)).toList();
        List<GCUtility> withPV = companies.stream().filter(gc -> gc.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW)).toList();
        List<GCUtility> detailed = withPV.stream().filter(gc -> gc.p_owner != null && gc.p_owner.p_detailedCompany).toList();
        List<GCUtility> generic = new ArrayList<>(withPV);
        generic.removeAll(detailed);
        List<GCUtility> ordered = new ArrayList<>(without);
        ordered.addAll(generic);
        ordered.addAll(detailed);
        return ordered;
    }

    /** Houses without a heat pump first, then houses with one. */
    private static List<GridConnection> f_initialHeatingHousesOrder(EnergyModel energyModel) {
        List<GCHouse> houses = new ArrayList<>(energyModel.Houses);
        List<GCHouse> housesWithoutHP = houses.stream().filter(gc -> gc.f_getCurrentHeatingType() != OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP).toList();
        List<GridConnection> ordered = new ArrayList<>(housesWithoutHP);
        List<GCHouse> housesWithHP = new ArrayList<>(houses);
        housesWithHP.removeAll(housesWithoutHP);
        ordered.addAll(housesWithHP);
        return ordered;
    }

    /** Houses without a photothermal panel first, then houses with one. */
    private static List<GCHouse> f_initialPTHousesOrder(EnergyModel energyModel) {
        List<GCHouse> houses = new ArrayList<>(energyModel.Houses);
        List<GCHouse> housesWithoutPT = houses.stream().filter(gc -> !gc.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.ptProductionHeat_kW)).toList();
        List<GCHouse> housesWithPT = new ArrayList<>(houses);
        housesWithPT.removeAll(housesWithoutPT);
        List<GCHouse> ordered = new ArrayList<>(housesWithoutPT);
        ordered.addAll(housesWithPT);
        return ordered;
    }

    /** Companies without a heat pump first, then companies with one. */
    private static List<GridConnection> f_initialHeatingCompaniesOrder(EnergyModel energyModel) {
        List<GridConnection> ordered = new ArrayList<>();
        List<GCUtility> withHP = new ArrayList<>();
        for (GCUtility gc : energyModel.UtilityConnections) {
            if (gc.f_getCurrentHeatingType() == OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP) {
                withHP.add(gc);
            } else {
                ordered.add(gc);
            }
        }
        ordered.addAll(withHP);
        return ordered;
    }

    /**
     * f_initializePrivateAndPublicParkingCarsOrder (Zero_Interface:2798), private-parking part: every vehicle of
     * a driveway ({@code p_eigenOprit}) house, shuffled. Mutated in place by the private-EV effect across POSTs.
     * (The public-charger assignment branch is the physics above, not this one.)
     */
    private static List<I_Vehicle> f_initialPrivateParkingVehicleOrder(EnergyModel energyModel) {
        List<I_Vehicle> ordered = new ArrayList<>();
        for (GCHouse house : energyModel.Houses) {
            if (house.p_eigenOprit) {
                ordered.addAll(house.c_vehicleAssets);
            }
        }
        f_shuffleListWithSeededRng(ordered, new LoaderRandom.Seeded(PRIVATE_PARKING_RNG_SEED));
        return ordered;
    }

    /**
     * f_initialChargerOrder (Zero_Interface:1942), public-charger part: every public charger, shuffled. This is
     * the MRU list the "actieve laadpalen" slider walks — a toggled charger moves to index 0 — so it is mutated
     * in place by the effect.
     *
     * <p>The physics above shuffles its own copy from the model's shared stream to decide which cars are parked
     * at which charger. This one only decides which charger the slider reaches for next, so it draws from a
     * dedicated seeded stream: deterministic per load, not AnyLogic-bit-equal.
     */
    private static List<GCPublicCharger> f_initialPublicChargerOrder(EnergyModel energyModel) {
        List<GCPublicCharger> ordered = new ArrayList<>(energyModel.PublicChargers);
        f_shuffleListWithSeededRng(ordered, new LoaderRandom.Seeded(CHARGER_ORDER_RNG_SEED));
        return ordered;
    }

    /**
     * f_initialChargerOrder (Zero_Interface:1942), capability part: chargers that ALREADY have the capability go
     * in front (they are the ones to take it away from first), the rest behind, and every INACTIVE charger after
     * both — the slider only counts over the active ones, so an inactive charger must never be the first thing
     * it grabs. Deterministic, no draws.
     *
     * @param v1g true for the V1G order, false for the V2G one.
     */
    private static List<GCPublicCharger> f_initialCapabilityChargerOrder(EnergyModel energyModel, boolean v1g) {
        List<GCPublicCharger> ordered = new ArrayList<>();
        List<GCPublicCharger> inactive = new ArrayList<>();
        for (GCPublicCharger gc : energyModel.PublicChargers) {
            List<GCPublicCharger> target = gc.v_isActive ? ordered : inactive;
            boolean capable = v1g ? gc.f_getChargePoint().getV1GCapable() : gc.f_getChargePoint().getV2GCapable();
            if (capable) {
                target.add(0, gc);
            } else {
                target.add(gc);
            }
        }
        ordered.addAll(inactive);
        return ordered;
    }

    /**
     * f_shuffleListWithFixedSeed (Zero_Interface:3759) driven by a caller-owned seeded stream instead of the
     * model's shared generator — same running-selection algorithm as {@link #f_shuffleListWithFixedSeed}.
     */
    static void f_shuffleListWithSeededRng(List<?> list, LoaderRandom rng) {
        for (int i = list.size() - 1; i > 0; i--) {
            int j = 0;
            for (int k = 0; k <= i; k++) {
                if (rng.randomTrue(1.0 / (i - k + 1))) {
                    j = k;
                    break;
                }
            }
            Collections.swap(list, i, j);
        }
    }

    /**
     * Verbatim f_initialChargerOrder (Zero_Interface Functions.java:1942-1989), reduced to the part that has
     * an effect outside this class: the charging-management check and the SHUFFLED public-charger order that
     * decides which charger gets which cars below.
     *
     * <p>The source also derives the V1G/V2G MRU orders here. Those are pure derived state — capability-based
     * insertion, inactive chargers appended, ZERO random draws — and they are built once on demand into
     * {@code EnergyModel.orderedCollections.orderedV1GChargers} / {@code orderedCollections.orderedV2GChargers} instead. Dropping them here does
     * not move the RNG cursor by a single draw.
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
        // NOTE: orderedVehiclesPrivateParking is consumed by NOBODY after this method — the model owns the
        // private-parking order (orderedCollections.orderedVehiclesPrivateParking). It is still built and shuffled here because the
        // shuffle CONSUMES DRAWS from the model's shared stream, in this position, and every draw after it
        // (including the public-parked-car shuffle on the next line) depends on that cursor. Deleting it
        // would silently move both demos off their anchors. Do not "clean it up".
        List<I_Vehicle> orderedVehiclesPrivateParking = new ArrayList<>();
        List<EAFuelVehicle> allPublicParkedCars = new ArrayList<>();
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
            energyModel.orderedCollections.mappingOfVehiclesPerCharger.clear();
            int index = 0;
            for (int i = 0; i < totalChargers; i++) {
                GCPublicCharger charger = orderedPublicChargers.get(i);
                int numberOfCars = numberOfCarsPerCharger.get(i);

                List<EAFuelVehicle> assignedCars = new ArrayList<>(allPublicParkedCars.subList(index, index + numberOfCars));
                energyModel.orderedCollections.mappingOfVehiclesPerCharger.put(charger.p_uid, assignedCars);

                // Place vehicles depending on whether the charger is active
                if (charger.v_isActive) {
                    for (EAFuelVehicle car : assignedCars) {
                        ActivityTrackerTrips tripTracker = car.getTripTracker(); //Needed, as triptracker is removed when removeEnergyAsset is called.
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
