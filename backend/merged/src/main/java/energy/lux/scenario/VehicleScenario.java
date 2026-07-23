package energy.lux.scenario;

import energy.lux.model.*;

import java.util.ArrayList;

import com.anylogic.engine.Utilities;
import energy.lux.model.*;

import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static com.anylogic.engine.UtilitiesCollection.findAll;

/**
 * VehicleScenario — PHASE 3b of the BUSINESSPARK Current&harr;Future scenario port
 * (docs/handoffs/BP_FUTURE_MACHINERY_BLUEPRINT.md): the EV/petroleum/hydrogen vehicle-conversion layer, ported
 * VERBATIM from AnyLogic {@code UI_company/Code/Functions.java}. The single shared UI_company agent (with its
 * {@code v_nb*}/{@code v_min*}/{@code v_max*} instance counters and {@code p_gridConnection}) is rewritten as
 * static methods over a per-GC {@link Counters} object + the passed {@link EnergyModel} and {@link GridConnection}.
 * The slider {@code setValue(x, true)} calls in {@code f_setScenarioFuture}/{@code f_setScenarioCurrent} are folded
 * into direct setter calls (confirmed against {@code UI_company/Levels/Level.level.xml}: the electricCars slider
 * action is {@code f_setElectricVehicleSliders(p_gridConnection, CAR, (int)getValue())}, hydrogenCars is
 * {@code f_setHydrogenVehicleSliders(...)}; the "update the other two sliders" + {@code f_setScenario(2)} tails are
 * UI-only, no-op headless).
 *
 * <p><b>Determinism / RNG (blueprint RNG hazards, CORRECTED here).</b> The UI_company {@code f_createVehicle}
 * (:669-760) is FULLY DETERMINISTIC — charge power comes from {@code getCurrentEV*ChargePower_kW()} or the
 * {@code avgc_data} defaults, storage/consumption from {@code avgc_data}; it draws NO random numbers. (The
 * {@code randomTrue(0.6)?...} / {@code uniformDiscr(65,90)} / {@code uniform(0.7,1.3)} draws the blueprint
 * attributed to it actually live in {@code tabMobility/Functions.java:1701} (residential) and
 * {@code Zero_Loader/Functions.java:1361} (the already-ported CURRENT-vehicle builders) — NOT in this scenario
 * path.) The ONLY RNG reached by a Future apply is {@code uniform_discr(1,7)} inside
 * {@code GridConnection.f_getNewTripTracker} (:992), and ONLY for a BRAND-NEW additional vehicle whose tripTracker
 * is null — a CONVERSION reuses the existing vehicle's tracker (no draw). So {@code applyCurrent} (Huidige) draws
 * NO RNG at all (delta zero -> no creation), keeping the BP-Huidige golden byte-identical; only net-additional
 * EVs/H2 in the Future scenarios draw, making mobility aggregate-faithful (accepted, cooking precedent). The
 * threaded {@code LoaderRandom} is therefore NOT needed by this layer.
 *
 * <p><b>Null-trip-tracker (blueprint risk #2, RESOLVED here).</b> A brand-new additional vehicle is created with
 * {@code tripTracker=null}, but {@code GridConnection.f_connectTripTracker} (:1214, invoked from the vehicle
 * constructor via {@code registerEnergyAsset}) IMMEDIATELY assigns a DEFAULT tracker (from the vehicle's default
 * trip CSV) when null. So {@code getTripTracker()} is non-null when {@code f_createVehicle} reads it (line 703 does
 * NOT NPE) and additional vehicles carry a real default trip profile -> NON-zero mobility, not zero.
 *
 * <p><b>Bug-compat quirks preserved:</b> #7 H2-BEFORE-EV per class ("VOLGORDE BELANGRIJK") and the
 * {@code c_orderedVehicles.add(0,..)} PREPEND + {@code findFirst} list-order removal (config-load-bearing);
 * #3 {@code plannedTransportSavings_pct}/mobility reduction always 0 -> additional-vehicle distanceScaling = 1.0.
 */
public final class VehicleScenario {

    private VehicleScenario() {}

    /** UI_company parameter {@code p_maxAddedVehicles} (Variables.xml:1244, DefaultValue 20). */
    static final int P_MAX_ADDED_VEHICLES = 20;

    /**
     * Per-GC mutable counter state = the headless analogue of the UI_company instance fields the slider setters
     * read/write (v_nbEV, v_nbPetroleumFuel, v_nbHydrogen and the v_minEV / v_maxEV / v_maxPetroleumFuel slider
     * bounds). Reset per GC by {@link #f_setVehicleSliderPresets} (mirrors {@code f_setCompanyUI ->
     * f_setSliderPresets}), then mutated by the three setters. (The presets' inert bounds — v_minPetroleumFuel*=0,
     * v_minHydrogen*=0, v_maxHydrogen* — are omitted: no setter reads them.)
     */
    static final class Counters {
        int nbEVCars, nbEVVans, nbEVTrucks;
        int nbPetroleumFuelCars, nbPetroleumFuelVans, nbPetroleumFuelTrucks;
        int nbHydrogenCars, nbHydrogenVans, nbHydrogenTrucks;
        int minEVCarSlider, minEVVanSlider, minEVTruckSlider;
        int maxEVCarSlider, maxEVVanSlider, maxEVTruckSlider;
        int maxPetroleumFuelCarSlider, maxPetroleumFuelVanSlider, maxPetroleumFuelTruckSlider;
    }

    // ================================================================ Public per-company entry points

    /**
     * The Future-scenario vehicle block of {@code f_setScenarioFuture} (UI_company Functions.java:72-91): reset the
     * per-GC counters to the CURRENT baseline (as {@code f_setCompanyUI} does before the scenario radio fires), then
     * apply the ABSOLUTE planned targets in the fixed H2-then-EV order per class (cars, vans, trucks). The trip-
     * tracker reset ({@code f_resetAllVehiclesToOriginalTripTracker}) is fired by the caller AFTER {@code f_setActive}.
     */
    public static void applyFutureVehicles(EnergyModel em, GridConnection GC, J_scenario_Future s) {
        em.f_ensureVehicleCollectionsInitialized();
        J_scenario_Current cur = em.c_scenarioMap_Current.get(GC.p_uid);
        Counters c = new Counters();
        f_setVehicleSliderPresets(c, cur);

        // plannedTransportSavings_pct is always 0 (quirk 3): sl_mobilityDemandCompanyReduction reads 0 in
        // f_createVehicle -> additional-vehicle distanceScaling = 1 - 0/100 = 1.0.
        final int mobilityReduction_pct = 0;

        // Cars (VOLGORDE BELANGRIJK) -> Vans -> Trucks
        f_setHydrogenVehicleSliders(em, GC, c, cur, OL_VehicleType.CAR, s.getPlannedHydrogenCars(), mobilityReduction_pct);
        f_setElectricVehicleSliders(em, GC, c, cur, OL_VehicleType.CAR, s.getPlannedEVCars(), mobilityReduction_pct);
        f_setHydrogenVehicleSliders(em, GC, c, cur, OL_VehicleType.VAN, s.getPlannedHydrogenVans(), mobilityReduction_pct);
        f_setElectricVehicleSliders(em, GC, c, cur, OL_VehicleType.VAN, s.getPlannedEVVans(), mobilityReduction_pct);
        f_setHydrogenVehicleSliders(em, GC, c, cur, OL_VehicleType.TRUCK, s.getPlannedHydrogenTrucks(), mobilityReduction_pct);
        f_setElectricVehicleSliders(em, GC, c, cur, OL_VehicleType.TRUCK, s.getPlannedEVTrucks(), mobilityReduction_pct);
    }

    /**
     * The Current-scenario vehicle block of {@code f_setScenarioCurrent} (UI_company Functions.java:208-227): reset
     * the counters to CURRENT and re-apply the CURRENT counts. target==current for every class -> neither the
     * increase nor decrease branch of any setter fires -> ZERO vehicle creation/removal, ZERO collection mutation,
     * ZERO RNG. This is the idempotence that keeps BP-Huidige byte-identical.
     */
    public static void applyCurrentVehicles(EnergyModel em, GridConnection GC, J_scenario_Current s) {
        em.f_ensureVehicleCollectionsInitialized();
        Counters c = new Counters();
        f_setVehicleSliderPresets(c, s);

        final int mobilityReduction_pct = 0;

        f_setHydrogenVehicleSliders(em, GC, c, s, OL_VehicleType.CAR, s.getCurrentHydrogenCars(), mobilityReduction_pct);
        f_setElectricVehicleSliders(em, GC, c, s, OL_VehicleType.CAR, s.getCurrentEVCars(), mobilityReduction_pct);
        f_setHydrogenVehicleSliders(em, GC, c, s, OL_VehicleType.VAN, s.getCurrentHydrogenVans(), mobilityReduction_pct);
        f_setElectricVehicleSliders(em, GC, c, s, OL_VehicleType.VAN, s.getCurrentEVVans(), mobilityReduction_pct);
        f_setHydrogenVehicleSliders(em, GC, c, s, OL_VehicleType.TRUCK, s.getCurrentHydrogenTrucks(), mobilityReduction_pct);
        f_setElectricVehicleSliders(em, GC, c, s, OL_VehicleType.TRUCK, s.getCurrentEVTrucks(), mobilityReduction_pct);
    }

    /**
     * f_resetAllVehiclesToOriginalTripTracker (UI_company Functions.java:2004-2022). {@code map_customTripTracker
     * ToOriginal} is populated ONLY alongside a user-built custom weekly trip config (UI-only); it is NEVER
     * populated headless, so the source guard {@code (map != null && !map.isEmpty())} is always false and the body
     * is skipped. Faithful headless behaviour = no-op. Kept as an explicit call site so the {@code f_setScenario*}
     * order (vehicles -> f_setActive -> reset) is reproduced.
     */
    public static void f_resetAllVehiclesToOriginalTripTracker(EnergyModel em, GridConnection GC) {
        // map_customTripTrackerToOriginal.get(GC.p_uid) == null headless -> no-op.
    }

    /**
     * The Waterstof EV-truck &rarr; H2 conversion for ONE company GC — the loop body of {@code f_setScenario_Hydrogen}
     * (LUX_Demo_Bedrijventerrein.alp:1427-1433). Called by {@code BusinessparkScenario} AFTER the whole company
     * Future apply ({@code f_setCompaniesScenario(c_scenarioMap_Future)}) + Electrolyser1 activation, so the GC's
     * vehicle assets already hold the FUTURE set (e.g. ex-petroleum trucks converted to EV).
     *
     * <p><b>Quirk 8 (reset-then-convert — reset to the ACTUAL asset counts, NOT the DTO current baseline, NOT a
     * naive delta).</b> The source calls {@code uI_Company.f_setCompanyUI(GC)} first, which runs
     * {@code f_setSliderPresets -> f_setTruckSliderPresets} (sets the {@code v_min*}/{@code v_max*} bounds AND
     * {@code v_nb*} to the DTO CURRENT baseline) and THEN {@code f_setSelectedGCSliders} (UI_company Functions.java:
     * 1521-1523, 1530, 1593-1595) which OVERWRITES {@code v_nbEVTrucks}/{@code v_nbHydrogenTrucks}/
     * {@code v_nbPetroleumFuelTrucks} with the ACTUAL current vehicle-asset counts on the GC
     * ({@code count(c_electricVehicles, ELECTRIC_TRUCK)} etc.; {@code += v_minEVTruckSlider} when the GC has
     * quarter-hourly values, since those EVs are baked into the profile and never built as assets). AFTER the Future
     * apply those actual counts ARE the FUTURE composition — so the counters reflect e.g. "2 EV trucks, 0 petroleum",
     * while the {@code v_min*}/{@code v_max*} bounds stay at the DTO current baseline.
     *
     * <p>{@code sl_hydrogenTrucksCompany.setValue(nrToConvert, true)} then fires
     * {@code f_setHydrogenVehicleSliders(GC, TRUCK, nrToConvert)} — an ABSOLUTE H2-truck target. With the counters at
     * the actual FUTURE composition ({@code local_Petrol=0} once converted), its "convert ordered petroleum" loop
     * finds nothing to convert and does NOT run (avoiding a phantom-counter NPE); it converts the ordered EV trucks
     * down to {@code min_amount_EV = v_minEVTruckSlider = DTO currentEVTrucks} instead, reusing each removed EV's trip
     * tracker (no RNG). This yields exactly {@code nrToConvert} H2 trucks for the fixture (1/5/15 for planned 2/10/30).
     *
     * <p>Only trucks are re-synced (cars/vans are irrelevant — {@code f_setHydrogenVehicleSliders(TRUCK, ...)} reads
     * only the truck counters). {@code mobilityReduction_pct = 0} (quirk 3), matching {@link #applyFutureVehicles}.
     */
    public static void convertTrucksToHydrogen(EnergyModel em, GridConnection GC, J_scenario_Current cur, int nrToConvert) {
        em.f_ensureVehicleCollectionsInitialized();
        Counters c = new Counters();
        // f_setCompanyUI -> f_setSliderPresets -> f_setTruckSliderPresets: v_min*/v_max* bounds + v_nb* = DTO current.
        f_setVehicleSliderPresets(c, cur);

        // f_setCompanyUI -> f_setSelectedGCSliders (UI_company Functions.java:1521-1523,1530,1593-1595): OVERWRITE the
        // truck nb counters with the ACTUAL current vehicle-asset counts on the GC (post-Future composition here).
        int nbEVTrucksCurrent = findAll(GC.c_electricVehicles, p -> p.getEAType() == OL_EnergyAssetType.ELECTRIC_TRUCK).size();
        int nbHydrogenTrucksCurrent = findAll(GC.c_hydrogenVehicles, p -> p.getEAType() == OL_EnergyAssetType.HYDROGEN_TRUCK).size();
        int nbPetroleumFuelTrucksCurrent = findAll(GC.c_petroleumFuelVehicles, p -> p.getEAType() == OL_EnergyAssetType.PETROLEUM_FUEL_TRUCK).size();
        if (GC.v_hasQuarterHourlyValues) {
            nbEVTrucksCurrent += c.minEVTruckSlider; // v_minEVTruckSlider = DTO currentEVTrucks (quarter-hourly EVs not built as assets)
        }
        c.nbEVTrucks = nbEVTrucksCurrent;
        c.nbHydrogenTrucks = nbHydrogenTrucksCurrent;
        c.nbPetroleumFuelTrucks = nbPetroleumFuelTrucksCurrent;

        f_setHydrogenVehicleSliders(em, GC, c, cur, OL_VehicleType.TRUCK, nrToConvert, 0);
    }

    // ================================================================ Slider presets (per-GC counter reset)

    /**
     * f_setCarSliderPresets / f_setVanSliderPresets / f_setTruckSliderPresets (UI_company Functions.java:557-667) —
     * VERBATIM. Resets the per-GC counters to the CURRENT fleet and computes the EV min / EV max / petroleum max
     * bounds the setters clamp against. {@code max = current(EV+petroleum+hydrogen) + p_maxAddedVehicles}.
     */
    static void f_setVehicleSliderPresets(Counters c, J_scenario_Current s) {
        // --- Cars (f_setCarSliderPresets :557-593) ---
        int default_nbEVCars = s.getCurrentEVCars();
        int default_nbPetroleumFuelCars = s.getCurrentPetroleumFuelCars();
        int default_nbHydrogenCars = s.getCurrentHydrogenCars();
        c.minEVCarSlider = default_nbEVCars;
        c.maxEVCarSlider = default_nbEVCars + default_nbPetroleumFuelCars + default_nbHydrogenCars + P_MAX_ADDED_VEHICLES;
        c.maxPetroleumFuelCarSlider = default_nbPetroleumFuelCars + default_nbHydrogenCars + P_MAX_ADDED_VEHICLES;
        c.nbEVCars = default_nbEVCars;
        c.nbPetroleumFuelCars = default_nbPetroleumFuelCars;
        c.nbHydrogenCars = default_nbHydrogenCars;

        // --- Vans (f_setVanSliderPresets :595-630) ---
        int default_nbEVVans = s.getCurrentEVVans();
        int default_nbPetroleumFuelVans = s.getCurrentPetroleumFuelVans();
        int default_nbHydrogenVans = s.getCurrentHydrogenVans();
        c.minEVVanSlider = default_nbEVVans;
        c.maxEVVanSlider = default_nbEVVans + default_nbPetroleumFuelVans + default_nbHydrogenVans + P_MAX_ADDED_VEHICLES;
        c.maxPetroleumFuelVanSlider = default_nbPetroleumFuelVans + default_nbHydrogenVans + P_MAX_ADDED_VEHICLES;
        c.nbEVVans = default_nbEVVans;
        c.nbPetroleumFuelVans = default_nbPetroleumFuelVans;
        c.nbHydrogenVans = default_nbHydrogenVans;

        // --- Trucks (f_setTruckSliderPresets :632-667) ---
        int default_nbEVTrucks = s.getCurrentEVTrucks();
        int default_nbPetroleumFuelTrucks = s.getCurrentPetroleumFuelTrucks();
        int default_nbHydrogenTrucks = s.getCurrentHydrogenTrucks();
        c.minEVTruckSlider = default_nbEVTrucks;
        c.maxEVTruckSlider = default_nbEVTrucks + default_nbPetroleumFuelTrucks + default_nbHydrogenTrucks + P_MAX_ADDED_VEHICLES;
        c.maxPetroleumFuelTruckSlider = default_nbPetroleumFuelTrucks + default_nbHydrogenTrucks + P_MAX_ADDED_VEHICLES;
        c.nbEVTrucks = default_nbEVTrucks;
        c.nbPetroleumFuelTrucks = default_nbPetroleumFuelTrucks;
        c.nbHydrogenTrucks = default_nbHydrogenTrucks;
    }

    // ================================================================ The three slider setters (VERBATIM)

    /**
     * f_setElectricVehicleSliders (UI_company Functions.java:762-934) — VERBATIM. ABSOLUTE target: raises EVs by
     * converting (in order) additional petroleum/hydrogen, then ordered petroleum, then ordered hydrogen, then
     * creating brand-new additional EVs; or lowers EVs by removing additional EVs then converting ordered EVs back
     * to petroleum (up to the petroleum max). Conversions REUSE the removed vehicle's trip tracker; only brand-new
     * additional EVs get a fresh (default) tracker.
     */
    static void f_setElectricVehicleSliders(EnergyModel em, GridConnection GC, Counters c, J_scenario_Current cur,
                                            OL_VehicleType vehicleType, int setAmountOfVehicles, int mobilityReduction_pct) {
        int local_EV_nb;
        int local_PetroleumFuelV_nb;
        int local_HydrogenV_nb;
        int max_amount_petroleumFuel_vehicles;

        switch (vehicleType) {
            case CAR:
                local_EV_nb = c.nbEVCars;
                local_PetroleumFuelV_nb = c.nbPetroleumFuelCars;
                local_HydrogenV_nb = c.nbHydrogenCars;
                max_amount_petroleumFuel_vehicles = c.maxPetroleumFuelCarSlider;
                break;
            case VAN:
                local_EV_nb = c.nbEVVans;
                local_PetroleumFuelV_nb = c.nbPetroleumFuelVans;
                local_HydrogenV_nb = c.nbHydrogenVans;
                max_amount_petroleumFuel_vehicles = c.maxPetroleumFuelVanSlider;
                break;
            case TRUCK:
                local_EV_nb = c.nbEVTrucks;
                local_PetroleumFuelV_nb = c.nbPetroleumFuelTrucks;
                local_HydrogenV_nb = c.nbHydrogenTrucks;
                max_amount_petroleumFuel_vehicles = c.maxPetroleumFuelTruckSlider;
                break;
            default:
                Utilities.traceln("SLIDER SET TO WRONG VEHICLE TYPE, DO NOTHING");
                return;
        }

        if (setAmountOfVehicles > local_EV_nb) { // Slider has increased the amount of selected vehicles

            //First convert all other existing additional vehicles
            int nbOfOtherAdditionalVehiclesOfThisClass = findAll(em.c_additionalVehicles.get(GC.p_uid), vehicle -> vehicle.getVehicleType() == vehicleType && (vehicle.getFuelType() == OL_EnergyCarriers.PETROLEUM_FUEL || vehicle.getFuelType() == OL_EnergyCarriers.HYDROGEN)).size();
            while (setAmountOfVehicles > local_EV_nb && nbOfOtherAdditionalVehiclesOfThisClass > 0) {
                // Find an additional PetroleumFuel vehicle
                J_EAFuelVehicle petroleumFuelVehicle = (J_EAFuelVehicle) findFirst(em.c_additionalVehicles.get(GC.p_uid), vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.PETROLEUM_FUEL);

                if (petroleumFuelVehicle != null) {
                    J_ActivityTrackerTrips tripTracker = petroleumFuelVehicle.getTripTracker();

                    // Remove PetroleumFuel vehicle
                    boolean available = petroleumFuelVehicle.getAvailability();
                    petroleumFuelVehicle.removeEnergyAsset();
                    em.c_additionalVehicles.get(GC.p_uid).remove(petroleumFuelVehicle);
                    em.c_orderedVehicles.remove(petroleumFuelVehicle);

                    //Create new additional EV
                    f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.ELECTRICITY, tripTracker, available, true, mobilityReduction_pct);

                    //Update local variables
                    local_EV_nb++;
                    local_PetroleumFuelV_nb--;
                    nbOfOtherAdditionalVehiclesOfThisClass--;
                } else {
                    // Find an additional Hydrogen vehicle
                    J_EAFuelVehicle hydrogenVehicle = (J_EAFuelVehicle) findFirst(em.c_additionalVehicles.get(GC.p_uid), vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.HYDROGEN);
                    J_ActivityTrackerTrips tripTracker = hydrogenVehicle.getTripTracker();

                    // Remove Hydrogen vehicle
                    boolean available = hydrogenVehicle.getAvailability();
                    hydrogenVehicle.removeEnergyAsset();
                    em.c_additionalVehicles.get(GC.p_uid).remove(hydrogenVehicle);
                    em.c_orderedVehicles.remove(hydrogenVehicle);

                    //Create new additional EV
                    f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.ELECTRICITY, tripTracker, available, true, mobilityReduction_pct);

                    //Update local variables
                    local_EV_nb++;
                    local_HydrogenV_nb--;
                    nbOfOtherAdditionalVehiclesOfThisClass--;
                }
            }

            while (setAmountOfVehicles > local_EV_nb && local_PetroleumFuelV_nb > 0) {
                // Find a PetroleumFuel vehicle
                J_EAFuelVehicle petroleumFuelVehicle = (J_EAFuelVehicle) findFirst(em.c_orderedVehicles, vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.PETROLEUM_FUEL && vehicle.getOwner() == GC);
                J_ActivityTrackerTrips tripTracker = petroleumFuelVehicle.getTripTracker();

                // Remove PetroleumFuel vehicle
                boolean available = petroleumFuelVehicle.getAvailability();
                em.c_orderedVehicles.remove(petroleumFuelVehicle);
                petroleumFuelVehicle.removeEnergyAsset();

                //Create new EV
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.ELECTRICITY, tripTracker, available, false, mobilityReduction_pct);

                //Update variables
                local_EV_nb++;
                local_PetroleumFuelV_nb--;
            }
            while (setAmountOfVehicles > local_EV_nb && local_HydrogenV_nb > 0) {
                // Find a Hydrogen vehicle
                J_EAFuelVehicle hydrogenVehicle = (J_EAFuelVehicle) findFirst(em.c_orderedVehicles, vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.HYDROGEN && vehicle.getOwner() == GC);
                J_ActivityTrackerTrips tripTracker = hydrogenVehicle.getTripTracker();

                // Remove Hydrogen vehicle
                boolean available = hydrogenVehicle.getAvailability();
                em.c_orderedVehicles.remove(hydrogenVehicle);
                hydrogenVehicle.removeEnergyAsset();

                //Create new EV
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.ELECTRICITY, tripTracker, available, false, mobilityReduction_pct);

                //Update variables
                local_EV_nb++;
                local_HydrogenV_nb--;
            }
            while (setAmountOfVehicles > local_EV_nb) { //If still not enough EV:
                // Create additional vehicles
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.ELECTRICITY, null, true, true, mobilityReduction_pct);

                //Update variables
                local_EV_nb++;
            }
        } else if (setAmountOfVehicles < local_EV_nb) { // Slider has decreased the amount of selected vehicles

            ArrayList<I_Vehicle> additionalVehicles = new ArrayList<>(findAll(em.c_additionalVehicles.get(GC.p_uid), vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.ELECTRICITY));
            while (setAmountOfVehicles < local_EV_nb && additionalVehicles.size() > 0) { //If there are additional EV, remove them first
                //Find additional created vehicle
                J_EAEV ev = (J_EAEV) additionalVehicles.get(additionalVehicles.size() - 1); // Get latest added

                // Remove electric vehicle
                additionalVehicles.remove(ev);
                em.c_additionalVehicles.get(GC.p_uid).remove(ev);
                em.c_orderedVehicles.remove(ev);
                ev.removeEnergyAsset();

                //Update variable
                local_EV_nb--;
            }
            while (setAmountOfVehicles < local_EV_nb && local_PetroleumFuelV_nb < max_amount_petroleumFuel_vehicles) {
                //Find a to be removed EV
                J_EAEV ev = (J_EAEV) findFirst(em.c_orderedVehicles, vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.ELECTRICITY && !em.c_additionalVehicles.get(GC.p_uid).contains(vehicle) && vehicle.getOwner() == GC);
                J_ActivityTrackerTrips tripTracker = ev.getTripTracker();

                //Remove EV
                boolean available = ev.getAvailability();
                em.c_orderedVehicles.remove(ev);
                ev.removeEnergyAsset();

                // Create petroleumFuel vehicle
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.PETROLEUM_FUEL, tripTracker, available, false, mobilityReduction_pct);

                local_EV_nb--;
                local_PetroleumFuelV_nb++;
            }
        }

        //Update variables
        switch (vehicleType) {
            case CAR:
                c.nbEVCars = local_EV_nb;
                c.nbPetroleumFuelCars = local_PetroleumFuelV_nb;
                c.nbHydrogenCars = local_HydrogenV_nb;
                break;
            case VAN:
                c.nbEVVans = local_EV_nb;
                c.nbPetroleumFuelVans = local_PetroleumFuelV_nb;
                c.nbHydrogenVans = local_HydrogenV_nb;
                break;
            case TRUCK:
                c.nbEVTrucks = local_EV_nb;
                c.nbPetroleumFuelTrucks = local_PetroleumFuelV_nb;
                c.nbHydrogenTrucks = local_HydrogenV_nb;
                break;
        }
    }

    /**
     * f_setPetroleumFuelVehicleSliders (UI_company Functions.java:936-1109) — VERBATIM. ABSOLUTE petroleum target;
     * converts additional EV/H2 then ordered EV (down to the EV min) then ordered H2 into petroleum, or removes
     * additional petroleum / converts ordered petroleum back to EV (up to the EV max). Unused for the fixture
     * (planned petroleum sliders are commented out in {@code f_setScenarioFuture}) but ported for faithfulness and
     * because the EV/H2 setters share its inverse conversions.
     */
    static void f_setPetroleumFuelVehicleSliders(EnergyModel em, GridConnection GC, Counters c, J_scenario_Current cur,
                                                 OL_VehicleType vehicleType, int setAmountOfVehicles, int mobilityReduction_pct) {
        int local_EV_nb;
        int local_PetroleumFuelV_nb;
        int local_HydrogenV_nb;
        int min_amount_EV;
        int max_amount_EV;

        switch (vehicleType) {
            case CAR:
                local_EV_nb = c.nbEVCars;
                local_PetroleumFuelV_nb = c.nbPetroleumFuelCars;
                local_HydrogenV_nb = c.nbHydrogenCars;
                min_amount_EV = c.minEVCarSlider;
                max_amount_EV = c.maxEVCarSlider;
                break;
            case VAN:
                local_EV_nb = c.nbEVVans;
                local_PetroleumFuelV_nb = c.nbPetroleumFuelVans;
                local_HydrogenV_nb = c.nbHydrogenVans;
                min_amount_EV = c.minEVVanSlider;
                max_amount_EV = c.maxEVVanSlider;
                break;
            case TRUCK:
                local_EV_nb = c.nbEVTrucks;
                local_PetroleumFuelV_nb = c.nbPetroleumFuelTrucks;
                local_HydrogenV_nb = c.nbHydrogenTrucks;
                min_amount_EV = c.minEVTruckSlider;
                max_amount_EV = c.maxEVTruckSlider;
                break;
            default:
                Utilities.traceln("SLIDER SET TO WRONG VEHICLE TYPE, DO NOTHING");
                return;
        }

        if (setAmountOfVehicles > local_PetroleumFuelV_nb) { // Slider has increased the amount of selected vehicles
            //First convert all other existing additional vehicles
            int nbOfOtherAdditionalVehiclesOfThisClass = findAll(em.c_additionalVehicles.get(GC.p_uid), vehicle -> vehicle.getVehicleType() == vehicleType && (vehicle.getFuelType() == OL_EnergyCarriers.HYDROGEN || vehicle.getFuelType() == OL_EnergyCarriers.ELECTRICITY)).size();
            while (setAmountOfVehicles > local_PetroleumFuelV_nb && nbOfOtherAdditionalVehiclesOfThisClass > 0) {
                // Find an additional EV vehicle
                J_EAEV ev = (J_EAEV) findFirst(em.c_additionalVehicles.get(GC.p_uid), vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.ELECTRICITY);

                if (ev != null) {
                    J_ActivityTrackerTrips tripTracker = ev.getTripTracker();

                    // Remove EV
                    boolean available = ev.getAvailability();
                    ev.removeEnergyAsset();
                    em.c_additionalVehicles.get(GC.p_uid).remove(ev);
                    em.c_orderedVehicles.remove(ev);

                    //Create new additional PetroleumFuel vehicle
                    f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.PETROLEUM_FUEL, tripTracker, available, true, mobilityReduction_pct);

                    //Update local variables
                    local_PetroleumFuelV_nb++;
                    local_EV_nb--;
                    nbOfOtherAdditionalVehiclesOfThisClass--;
                } else {
                    // Find an additional Hydrogen vehicle
                    J_EAFuelVehicle hydrogenVehicle = (J_EAFuelVehicle) findFirst(em.c_additionalVehicles.get(GC.p_uid), vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.HYDROGEN);
                    J_ActivityTrackerTrips tripTracker = hydrogenVehicle.getTripTracker();

                    // Remove Hydrogen vehicle
                    boolean available = hydrogenVehicle.getAvailability();
                    hydrogenVehicle.removeEnergyAsset();
                    em.c_additionalVehicles.get(GC.p_uid).remove(hydrogenVehicle);
                    em.c_orderedVehicles.remove(hydrogenVehicle);

                    //Create new additional PetroleumFuel vehicle
                    f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.PETROLEUM_FUEL, tripTracker, available, true, mobilityReduction_pct);

                    //Update local variables
                    local_PetroleumFuelV_nb++;
                    local_HydrogenV_nb--;
                    nbOfOtherAdditionalVehiclesOfThisClass--;
                }
            }
            while (setAmountOfVehicles > local_PetroleumFuelV_nb && local_EV_nb > min_amount_EV) {
                // Find an EV
                J_EAEV ev = (J_EAEV) findFirst(em.c_orderedVehicles, vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.ELECTRICITY && vehicle.getOwner() == GC);
                J_ActivityTrackerTrips tripTracker = ev.getTripTracker();

                //Remove one EV
                boolean available = ev.getAvailability();
                em.c_orderedVehicles.remove(ev);
                ev.removeEnergyAsset();

                //Create new PetroleumFuel vehicle
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.PETROLEUM_FUEL, tripTracker, available, false, mobilityReduction_pct);

                //Update variables
                local_PetroleumFuelV_nb++;
                local_EV_nb--;
            }
            while (setAmountOfVehicles > local_PetroleumFuelV_nb && local_HydrogenV_nb > 0) {
                // Find a Hydrogen vehicle
                J_EAFuelVehicle hydrogenVehicle = (J_EAFuelVehicle) findFirst(em.c_orderedVehicles, vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.HYDROGEN && vehicle.getOwner() == GC);
                J_ActivityTrackerTrips tripTracker = hydrogenVehicle.getTripTracker();

                // Remove hydrogen vehicle
                boolean available = hydrogenVehicle.getAvailability();
                em.c_orderedVehicles.remove(hydrogenVehicle);
                hydrogenVehicle.removeEnergyAsset();

                //Create new PetroleumFuel vehicle
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.PETROLEUM_FUEL, tripTracker, available, false, mobilityReduction_pct);

                //Update variables
                local_PetroleumFuelV_nb++;
                local_HydrogenV_nb--;
            }
            while (setAmountOfVehicles > local_PetroleumFuelV_nb) { // Create additional vehicles
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.PETROLEUM_FUEL, null, true, true, mobilityReduction_pct);
                local_PetroleumFuelV_nb++;
            }
        } else if (setAmountOfVehicles < local_PetroleumFuelV_nb) { // Slider has decreased the amount of selected vehicles

            ArrayList<I_Vehicle> additionalVehicles = new ArrayList<>(findAll(em.c_additionalVehicles.get(GC.p_uid), vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.PETROLEUM_FUEL));
            while (setAmountOfVehicles < local_PetroleumFuelV_nb && additionalVehicles.size() > 0) { //Remove additional PetroleumFuel vehicles first
                //Find additional created vehicle
                J_EAFuelVehicle petroleumFuelVehicle = (J_EAFuelVehicle) additionalVehicles.get(additionalVehicles.size() - 1); // Get latest added

                // Remove petroleumFuel vehicle
                additionalVehicles.remove(petroleumFuelVehicle);
                em.c_additionalVehicles.get(GC.p_uid).remove(petroleumFuelVehicle);
                petroleumFuelVehicle.removeEnergyAsset();
                em.c_orderedVehicles.remove(petroleumFuelVehicle);

                //Update variable
                local_PetroleumFuelV_nb--;
            }
            while (setAmountOfVehicles < local_PetroleumFuelV_nb && local_EV_nb < max_amount_EV) {
                // Find a to be removed PetroleumFuel vehicle
                J_EAFuelVehicle petroleumFuelVehicle = (J_EAFuelVehicle) findFirst(em.c_orderedVehicles, vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.PETROLEUM_FUEL && !em.c_additionalVehicles.get(GC.p_uid).contains(vehicle) && vehicle.getOwner() == GC);
                J_ActivityTrackerTrips tripTracker = petroleumFuelVehicle.getTripTracker();

                // Remove petroleumFuel vehicle
                boolean available = petroleumFuelVehicle.getAvailability();
                em.c_orderedVehicles.remove(petroleumFuelVehicle);
                petroleumFuelVehicle.removeEnergyAsset();

                //Create new EV
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.ELECTRICITY, tripTracker, available, false, mobilityReduction_pct);

                //Update variables
                local_PetroleumFuelV_nb--;
                local_EV_nb++;
            }
        }

        //Update variables
        switch (vehicleType) {
            case CAR:
                c.nbEVCars = local_EV_nb;
                c.nbPetroleumFuelCars = local_PetroleumFuelV_nb;
                c.nbHydrogenCars = local_HydrogenV_nb;
                break;
            case VAN:
                c.nbEVVans = local_EV_nb;
                c.nbPetroleumFuelVans = local_PetroleumFuelV_nb;
                c.nbHydrogenVans = local_HydrogenV_nb;
                break;
            case TRUCK:
                c.nbEVTrucks = local_EV_nb;
                c.nbPetroleumFuelTrucks = local_PetroleumFuelV_nb;
                c.nbHydrogenTrucks = local_HydrogenV_nb;
                break;
        }
    }

    /**
     * f_setHydrogenVehicleSliders (UI_company Functions.java:1111-1285) — VERBATIM. ABSOLUTE H2 target; raises H2 by
     * converting (in order) additional petroleum/EV, then ordered petroleum, then ordered EV (down to the EV min),
     * then creating brand-new additional H2; or lowers H2 by removing additional H2 then converting ordered H2 back
     * to EV (up to the EV max). Called BEFORE the EV setter per class (quirk 7).
     */
    static void f_setHydrogenVehicleSliders(EnergyModel em, GridConnection GC, Counters c, J_scenario_Current cur,
                                            OL_VehicleType vehicleType, int setAmountOfVehicles, int mobilityReduction_pct) {
        int local_EV_nb;
        int local_PetroleumFuelV_nb;
        int local_HydrogenV_nb;
        int min_amount_EV;
        int max_amount_EV;

        switch (vehicleType) {
            case CAR:
                local_EV_nb = c.nbEVCars;
                local_PetroleumFuelV_nb = c.nbPetroleumFuelCars;
                local_HydrogenV_nb = c.nbHydrogenCars;
                min_amount_EV = c.minEVCarSlider;
                max_amount_EV = c.maxEVCarSlider;
                break;
            case VAN:
                local_EV_nb = c.nbEVVans;
                local_PetroleumFuelV_nb = c.nbPetroleumFuelVans;
                local_HydrogenV_nb = c.nbHydrogenVans;
                min_amount_EV = c.minEVVanSlider;
                max_amount_EV = c.maxEVVanSlider;
                break;
            case TRUCK:
                local_EV_nb = c.nbEVTrucks;
                local_PetroleumFuelV_nb = c.nbPetroleumFuelTrucks;
                local_HydrogenV_nb = c.nbHydrogenTrucks;
                min_amount_EV = c.minEVTruckSlider;
                max_amount_EV = c.maxEVTruckSlider;
                break;
            default:
                Utilities.traceln("SLIDER SET TO WRONG VEHICLE TYPE, DO NOTHING");
                return;
        }

        if (setAmountOfVehicles > local_HydrogenV_nb) { // Slider has increased the amount of selected vehicles

            //First convert all other existing additional vehicles
            int nbOfOtherAdditionalVehiclesOfThisClass = findAll(em.c_additionalVehicles.get(GC.p_uid), vehicle -> vehicle.getVehicleType() == vehicleType && (vehicle.getFuelType() == OL_EnergyCarriers.PETROLEUM_FUEL || vehicle.getFuelType() == OL_EnergyCarriers.ELECTRICITY)).size();
            while (setAmountOfVehicles > local_HydrogenV_nb && nbOfOtherAdditionalVehiclesOfThisClass > 0) {
                // Find an additional PetroleumFuel vehicle
                J_EAFuelVehicle petroleumFuelVehicle = (J_EAFuelVehicle) findFirst(em.c_additionalVehicles.get(GC.p_uid), vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.PETROLEUM_FUEL);

                if (petroleumFuelVehicle != null) {
                    J_ActivityTrackerTrips tripTracker = petroleumFuelVehicle.getTripTracker();

                    // Remove PetroleumFuel vehicle
                    boolean available = petroleumFuelVehicle.getAvailability();
                    petroleumFuelVehicle.removeEnergyAsset();
                    em.c_additionalVehicles.get(GC.p_uid).remove(petroleumFuelVehicle);
                    em.c_orderedVehicles.remove(petroleumFuelVehicle);

                    //Create new additional Hydrogen vehicle
                    f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.HYDROGEN, tripTracker, available, true, mobilityReduction_pct);

                    //Update local variables
                    local_HydrogenV_nb++;
                    local_PetroleumFuelV_nb--;
                    nbOfOtherAdditionalVehiclesOfThisClass--;
                } else {
                    // Find an additional EV vehicle
                    J_EAEV ev = (J_EAEV) findFirst(em.c_additionalVehicles.get(GC.p_uid), vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.ELECTRICITY);
                    J_ActivityTrackerTrips tripTracker = ev.getTripTracker();

                    // Remove EV
                    boolean available = ev.getAvailability();
                    ev.removeEnergyAsset();
                    em.c_additionalVehicles.get(GC.p_uid).remove(ev);
                    em.c_orderedVehicles.remove(ev);

                    //Create new additional Hydrogen vehicle
                    f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.HYDROGEN, tripTracker, available, true, mobilityReduction_pct);

                    //Update local variables
                    local_HydrogenV_nb++;
                    local_EV_nb--;
                    nbOfOtherAdditionalVehiclesOfThisClass--;
                }
            }
            while (setAmountOfVehicles > local_HydrogenV_nb && local_PetroleumFuelV_nb > 0) {
                // Find a to be removed PetroleumFuel vehicle
                J_EAFuelVehicle petroleumFuelVehicle = (J_EAFuelVehicle) findFirst(em.c_orderedVehicles, vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.PETROLEUM_FUEL && vehicle.getOwner() == GC);
                J_ActivityTrackerTrips tripTracker = petroleumFuelVehicle.getTripTracker();

                //Remove petroleumFuel vehicle
                boolean available = petroleumFuelVehicle.getAvailability();
                em.c_orderedVehicles.remove(petroleumFuelVehicle);
                petroleumFuelVehicle.removeEnergyAsset();

                //Create new Hydrogen vehicle
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.HYDROGEN, tripTracker, available, false, mobilityReduction_pct);

                //Update variables
                local_HydrogenV_nb++;
                local_PetroleumFuelV_nb--;

            }
            while (setAmountOfVehicles > local_HydrogenV_nb && local_EV_nb > min_amount_EV) {
                // Find a to be removed EV
                J_EAEV ev = (J_EAEV) findFirst(em.c_orderedVehicles, vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.ELECTRICITY && vehicle.getOwner() == GC);
                J_ActivityTrackerTrips tripTracker = ev.getTripTracker();

                // Remove EV
                boolean available = ev.getAvailability();
                em.c_orderedVehicles.remove(ev);
                ev.removeEnergyAsset();

                //Create new Hydrogen vehicle
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.HYDROGEN, tripTracker, available, false, mobilityReduction_pct);

                //Update variables
                local_HydrogenV_nb++;
                local_EV_nb--;
            }
            while (setAmountOfVehicles > local_HydrogenV_nb) { // Create additional vehicles
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.HYDROGEN, null, true, true, mobilityReduction_pct);
                local_HydrogenV_nb++;
            }
        } else if (setAmountOfVehicles < local_HydrogenV_nb) { // Slider has decreased the amount of selected vehicles

            ArrayList<I_Vehicle> additionalVehicles = new ArrayList<>(findAll(em.c_additionalVehicles.get(GC.p_uid), vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.HYDROGEN));
            while (setAmountOfVehicles < local_HydrogenV_nb && additionalVehicles.size() > 0) { //Remove additional Hydrogen vehicles first
                //Find additional created vehicle
                J_EAFuelVehicle hydrogenVehicle = (J_EAFuelVehicle) additionalVehicles.get(additionalVehicles.size() - 1); // Get latest added

                // Remove hydrogen vehicle
                additionalVehicles.remove(hydrogenVehicle);
                em.c_additionalVehicles.get(GC.p_uid).remove(hydrogenVehicle);
                hydrogenVehicle.removeEnergyAsset();
                em.c_orderedVehicles.remove(hydrogenVehicle);

                //Update variable
                local_HydrogenV_nb--;
            }
            while (setAmountOfVehicles < local_HydrogenV_nb && local_EV_nb < max_amount_EV) {
                // Find a to be removed Hydrogen vehicle
                J_EAFuelVehicle hydrogenVehicle = (J_EAFuelVehicle) findFirst(em.c_orderedVehicles, vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.HYDROGEN && !em.c_additionalVehicles.get(GC.p_uid).contains(vehicle) && vehicle.getOwner() == GC);
                J_ActivityTrackerTrips tripTracker = hydrogenVehicle.getTripTracker();

                // Remove hydrogen vehicle
                boolean available = hydrogenVehicle.getAvailability();
                em.c_orderedVehicles.remove(hydrogenVehicle);
                hydrogenVehicle.removeEnergyAsset();

                //Create new EV vehicle
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.ELECTRICITY, tripTracker, available, false, mobilityReduction_pct);

                //Update variables
                local_HydrogenV_nb--;
                local_EV_nb++;
            }
        }

        //Update variables
        switch (vehicleType) {
            case CAR:
                c.nbEVCars = local_EV_nb;
                c.nbPetroleumFuelCars = local_PetroleumFuelV_nb;
                c.nbHydrogenCars = local_HydrogenV_nb;
                break;
            case VAN:
                c.nbEVVans = local_EV_nb;
                c.nbPetroleumFuelVans = local_PetroleumFuelV_nb;
                c.nbHydrogenVans = local_HydrogenV_nb;
                break;
            case TRUCK:
                c.nbEVTrucks = local_EV_nb;
                c.nbPetroleumFuelTrucks = local_PetroleumFuelV_nb;
                c.nbHydrogenTrucks = local_HydrogenV_nb;
                break;
        }
    }

    // ================================================================ f_createVehicle + custom-tracker no-op

    /**
     * f_createVehicle (UI_company Functions.java:669-760) — VERBATIM. Builds a new {@link J_EAEV} (EV) or
     * {@link J_EAFuelVehicle} (petroleum/hydrogen) on {@code GC}, reusing the passed trip tracker (a conversion) or
     * null (a brand-new additional vehicle — the constructor's {@code registerEnergyAsset -> f_connectTripTracker}
     * then assigns a DEFAULT tracker). Additional vehicles are appended to {@code c_additionalVehicles[p_uid]} and
     * get {@code distanceScaling = 1 - mobilityReduction/100}; non-additional vehicles are PREPENDED to
     * {@code c_orderedVehicles} (quirk 7 {@code add(0,..)}). EV charge power comes from the CURRENT DTO or the avgc
     * default; DETERMINISTIC (no RNG here). Adds SIMPLE charging management to an EV's GC if none present.
     */
    static void f_createVehicle(EnergyModel em, GridConnection GC, J_scenario_Current cur, OL_VehicleType vehicleType,
                                OL_EnergyCarriers fuelType, J_ActivityTrackerTrips tripTracker, boolean available,
                                boolean isAdditionalVehicle, int mobilityReduction_pct) {
        double energyConsumption_kWhpkm = 0;
        double vehicleScaling = 1.0;
        J_TimeParameters timeParameters = em.p_timeParameters;

        if (fuelType == OL_EnergyCarriers.ELECTRICITY) { // Create EVS
            double storageCapacity_kWh = 0;
            double capacityElectricity_kW = 0;
            double stateOfCharge_fr = 1; // Initial state of charge

            switch (vehicleType) {
                case CAR:
                    capacityElectricity_kW = (cur.getCurrentEVCarChargePower_kW() > 0) ? cur.getCurrentEVCarChargePower_kW() : em.avgc_data.p_avgEVMaxChargePowerCar_kW;
                    storageCapacity_kWh = em.avgc_data.p_avgEVStorageCar_kWh;
                    energyConsumption_kWhpkm = em.avgc_data.p_avgEVEnergyConsumptionCar_kWhpkm;
                    break;
                case VAN:
                    capacityElectricity_kW = (cur.getCurrentEVVanChargePower_kW() > 0) ? cur.getCurrentEVVanChargePower_kW() : em.avgc_data.p_avgEVMaxChargePowerVan_kW;
                    storageCapacity_kWh = em.avgc_data.p_avgEVStorageVan_kWh;
                    energyConsumption_kWhpkm = em.avgc_data.p_avgEVEnergyConsumptionVan_kWhpkm;
                    break;
                case TRUCK:
                    capacityElectricity_kW = (cur.getCurrentEVTruckChargePower_kW() > 0) ? cur.getCurrentEVTruckChargePower_kW() : em.avgc_data.p_avgEVMaxChargePowerTruck_kW;
                    storageCapacity_kWh = em.avgc_data.p_avgEVStorageTruck_kWh;
                    energyConsumption_kWhpkm = em.avgc_data.p_avgEVEnergyConsumptionTruck_kWhpkm;
                    break;
                default:
                    break;
            }

            //Create EV and connect to GC and selected trip tracker
            J_EAEV electricVehicle = new J_EAEV(GC, capacityElectricity_kW, storageCapacity_kWh, stateOfCharge_fr, timeParameters, energyConsumption_kWhpkm, vehicleScaling, vehicleType, tripTracker, available);

            if (isAdditionalVehicle) {
                electricVehicle.getTripTracker().setDistanceScaling_fr(1 - mobilityReduction_pct / 100.0);
                em.c_additionalVehicles.get(GC.p_uid).add(electricVehicle);
                if (tripTracker == null) {
                    f_addNewInstanceOfCustomTripTrackerToAdditionalVehicle(em, GC, electricVehicle);
                }
            } else {
                em.c_orderedVehicles.add(0, electricVehicle);
            }

            //Check if charging management is present if not: add default management
            if (GC.f_getCurrentChargingType() == OL_ChargingAttitude.NONE) {
                GC.f_addChargingManagement(OL_ChargingAttitude.SIMPLE);
            }
        } else {
            if (fuelType == OL_EnergyCarriers.PETROLEUM_FUEL) { // Create petroleumFuel vehicles
                switch (vehicleType) {
                    case CAR:
                        energyConsumption_kWhpkm = em.avgc_data.p_avgGasolineConsumptionCar_kWhpkm;
                        break;
                    case VAN:
                        energyConsumption_kWhpkm = em.avgc_data.p_avgDieselConsumptionVan_kWhpkm;
                        break;
                    case TRUCK:
                        energyConsumption_kWhpkm = em.avgc_data.p_avgDieselConsumptionTruck_kWhpkm;
                        break;
                    default:
                        break;
                }
            } else if (fuelType == OL_EnergyCarriers.HYDROGEN) { // Create hydrogen vehicles
                switch (vehicleType) {
                    case CAR:
                        energyConsumption_kWhpkm = em.avgc_data.p_avgHydrogenConsumptionCar_kWhpkm;
                        break;
                    case VAN:
                        energyConsumption_kWhpkm = em.avgc_data.p_avgHydrogenConsumptionVan_kWhpkm;
                        break;
                    case TRUCK:
                        energyConsumption_kWhpkm = em.avgc_data.p_avgHydrogenConsumptionTruck_kWhpkm;
                        break;
                    default:
                        break;
                }
            }

            // Create fuel vehicle and connect to GC and selected trip tracker
            J_EAFuelVehicle fuelVehicle = new J_EAFuelVehicle(GC, energyConsumption_kWhpkm, timeParameters, vehicleScaling, vehicleType, tripTracker, fuelType, available);

            if (isAdditionalVehicle) {
                fuelVehicle.getTripTracker().setDistanceScaling_fr(1 - mobilityReduction_pct / 100.0);
                em.c_additionalVehicles.get(GC.p_uid).add(fuelVehicle);
                if (tripTracker == null) {
                    f_addNewInstanceOfCustomTripTrackerToAdditionalVehicle(em, GC, fuelVehicle);
                }
            } else {
                em.c_orderedVehicles.add(0, fuelVehicle);
            }
        }
    }

    /**
     * f_addNewInstanceOfCustomTripTrackerToAdditionalVehicle (UI_company Functions.java:1978-2002).
     * {@code map_createdCustomTripWeeklyConfiguration} is populated ONLY when a user builds a custom weekly trip
     * config in the company dashboard (UI-only); it is NEVER populated headless, so the source guard
     * {@code (map.get(p_uid) != null && map.get(p_uid).get(vehicle) != null)} is always false and the body is
     * skipped. Faithful headless behaviour = no-op: the additional vehicle keeps the DEFAULT tracker that
     * {@code GridConnection.f_connectTripTracker} already assigned at construction.
     */
    static void f_addNewInstanceOfCustomTripTrackerToAdditionalVehicle(EnergyModel em, GridConnection GC, I_Vehicle vehicle) {
        // map_createdCustomTripWeeklyConfiguration.get(GC.p_uid) == null headless -> no-op.
    }
}
