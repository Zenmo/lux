package energy.lux.uiservices.scenarios;
import static com.anylogic.engine.UtilitiesCollection.findAll;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

import com.anylogic.engine.Utilities;
import energy.lux.engine.*;
import energy.lux.engine.activitytrackers.ActivityTrackerTrips;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.*;

import java.util.ArrayList;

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
 * (:669-760) is FULLY DETERMINISTIC — charge power comes from {@code getCurrentElectric*ChargePower_kW()} or the
 * {@code averageGCData} defaults, storage/consumption from {@code averageGCData}; it draws NO random numbers. (The
 * {@code randomTrue(0.6)?...} / {@code uniformDiscr(65,90)} / {@code uniform(0.7,1.3)} draws the blueprint
 * attributed to it actually live in {@code tabMobility/Functions.java:1701} (residential) and
 * {@code Zero_Loader/Functions.java:1361} (the already-ported CURRENT-vehicle builders) — NOT in this scenario
 * path.) The ONLY RNG reached by a Future apply is {@code uniform_discr(1,7)} inside
 * {@code GridConnection.getNewTripTracker} (:992), and ONLY for a BRAND-NEW additional vehicle whose tripTracker
 * is null — a CONVERSION reuses the existing vehicle's tracker (no draw). So {@code applyCurrent} (Huidige) draws
 * NO RNG at all (delta zero -> no creation), keeping the BP-Huidige golden byte-identical; only net-additional
 * EVs/H2 in the Future scenarios draw, making mobility aggregate-faithful (accepted, cooking precedent). The
 * threaded {@code LoaderRandom} is therefore NOT needed by this layer.
 *
 * <p><b>Null-trip-tracker (blueprint risk #2, RESOLVED here).</b> A brand-new additional vehicle is created with
 * {@code tripTracker=null}, but {@code GridConnection.connectTripTracker} (:1214, invoked from the vehicle
 * constructor via {@code registerEnergyAsset}) IMMEDIATELY assigns a DEFAULT tracker (from the vehicle's default
 * trip CSV) when null. So {@code getTripTracker()} is non-null when {@code f_createVehicle} reads it (line 703 does
 * NOT NPE) and additional vehicles carry a real default trip profile -> NON-zero mobility, not zero.
 *
 * <p><b>Bug-compat quirks preserved:</b> #7 H2-BEFORE-EV per class ("VOLGORDE BELANGRIJK") and the
 * {@code orderedCollections.orderedVehicles.add(0,..)} PREPEND + {@code findFirst} list-order removal (config-load-bearing);
 * #3 {@code plannedTransportSavings_pct}/mobility reduction always 0 -> additional-vehicle distanceScaling = 1.0.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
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
        /** G5-B4: set when any replacement loop of this per-GC apply hit its bound or a missing vehicle. */
        boolean guardTripped;
    }

    // ================================================================ Public per-company entry points

    /**
     * The Future-scenario vehicle block of {@code f_setScenarioFuture} (UI_company Functions.java:72-91): reset the
     * per-GC counters to the CURRENT baseline (as {@code f_setCompanyUI} does before the scenario radio fires), then
     * apply the ABSOLUTE planned targets in the fixed H2-then-EV order per class (cars, vans, trucks). The trip-
     * tracker reset ({@code f_resetAllVehiclesToOriginalTripTracker}) is fired by the caller AFTER {@code setActive}.
     */
    public static void applyFutureVehicles(EnergyModel em, GridConnection GC, CompanyScenarioFuture s) {
        CompanyScenarioCurrent cur = em.scenarioMapCurrent.get(GC.uid);
        Counters c = new Counters();
        f_setVehicleSliderPresets(c, cur);

        // plannedTransportSavings_pct is always 0 (quirk 3): sl_mobilityDemandCompanyReduction reads 0 in
        // f_createVehicle -> additional-vehicle distanceScaling = 1 - 0/100 = 1.0.
        final int mobilityReduction_pct = 0;

        // Cars (VOLGORDE BELANGRIJK) -> Vans -> Trucks
        f_setHydrogenVehicleSliders(em, GC, c, cur, OL_VehicleType.CAR, s.getPlannedHydrogenCars(), mobilityReduction_pct);
        f_setElectricVehicleSliders(em, GC, c, cur, OL_VehicleType.CAR, s.getPlannedElectricCars(), mobilityReduction_pct);
        f_setHydrogenVehicleSliders(em, GC, c, cur, OL_VehicleType.VAN, s.getPlannedHydrogenVans(), mobilityReduction_pct);
        f_setElectricVehicleSliders(em, GC, c, cur, OL_VehicleType.VAN, s.getPlannedElectricVans(), mobilityReduction_pct);
        f_setHydrogenVehicleSliders(em, GC, c, cur, OL_VehicleType.TRUCK, s.getPlannedHydrogenTrucks(), mobilityReduction_pct);
        f_setElectricVehicleSliders(em, GC, c, cur, OL_VehicleType.TRUCK, s.getPlannedElectricTrucks(), mobilityReduction_pct);
    }

    /**
     * The Current-scenario vehicle block of {@code f_setScenarioCurrent} (UI_company Functions.java:208-227): reset
     * the counters to CURRENT and re-apply the CURRENT counts. target==current for every class -> neither the
     * increase nor decrease branch of any setter fires -> ZERO vehicle creation/removal, ZERO collection mutation,
     * ZERO RNG. This is the idempotence that keeps BP-Huidige byte-identical.
     */
    public static void applyCurrentVehicles(EnergyModel em, GridConnection GC, CompanyScenarioCurrent s) {
        Counters c = new Counters();
        f_setVehicleSliderPresets(c, s);

        final int mobilityReduction_pct = 0;

        f_setHydrogenVehicleSliders(em, GC, c, s, OL_VehicleType.CAR, s.getCurrentHydrogenCars(), mobilityReduction_pct);
        f_setElectricVehicleSliders(em, GC, c, s, OL_VehicleType.CAR, s.getCurrentElectricCars(), mobilityReduction_pct);
        f_setHydrogenVehicleSliders(em, GC, c, s, OL_VehicleType.VAN, s.getCurrentHydrogenVans(), mobilityReduction_pct);
        f_setElectricVehicleSliders(em, GC, c, s, OL_VehicleType.VAN, s.getCurrentElectricVans(), mobilityReduction_pct);
        f_setHydrogenVehicleSliders(em, GC, c, s, OL_VehicleType.TRUCK, s.getCurrentHydrogenTrucks(), mobilityReduction_pct);
        f_setElectricVehicleSliders(em, GC, c, s, OL_VehicleType.TRUCK, s.getCurrentElectricTrucks(), mobilityReduction_pct);
    }

    /**
     * f_resetAllVehiclesToOriginalTripTracker (UI_company Functions.java:2004-2022). {@code map_customTripTracker
     * ToOriginal} is populated ONLY alongside a user-built custom weekly trip config (UI-only); it is NEVER
     * populated headless, so the source guard {@code (map != null && !map.isEmpty())} is always false and the body
     * is skipped. Faithful headless behaviour = no-op. Kept as an explicit call site so the {@code f_setScenario*}
     * order (vehicles -> setActive -> reset) is reproduced.
     */
    public static void f_resetAllVehiclesToOriginalTripTracker(EnergyModel em, GridConnection GC) {
        // G5-B5 UPDATE: this used to be a documented no-op, on the true observation that
        // map_customTripTrackerToOriginal was never populated headless. Since the trip configurator is ported
        // (TripConfiguration), it CAN be populated — a user who painted a week grid and then applies a scenario
        // must get the source's behaviour, which is that the scenario apply puts the original trackers back.
        // With no custom configuration on the connection this still returns immediately, so the guaranteed no-op
        // for every un-configured connection (and therefore for every golden) is unchanged.
        TripConfiguration.resetToOriginal(em, GC);
    }

    /**
     * The Waterstof EV-truck &rarr; H2 conversion for ONE company GC — the loop body of {@code f_setScenario_Hydrogen}
     * (LUX_Demo_Bedrijventerrein.alp:1427-1433). Called by {@code BusinessparkScenario} AFTER the whole company
     * Future apply ({@code f_setCompaniesScenario(scenarioMapFuture)}) + Electrolyser1 activation, so the GC's
     * vehicle assets already hold the FUTURE set (e.g. ex-petroleum trucks converted to EV).
     *
     * <p><b>Quirk 8 (reset-then-convert — reset to the ACTUAL asset counts, NOT the DTO current baseline, NOT a
     * naive delta).</b> The source calls {@code uI_Company.f_setCompanyUI(GC)} first, which runs
     * {@code f_setSliderPresets -> f_setTruckSliderPresets} (sets the {@code v_min*}/{@code v_max*} bounds AND
     * {@code v_nb*} to the DTO CURRENT baseline) and THEN {@code f_setSelectedGCSliders} (UI_company Functions.java:
     * 1521-1523, 1530, 1593-1595) which OVERWRITES {@code v_nbEVTrucks}/{@code v_nbHydrogenTrucks}/
     * {@code v_nbPetroleumFuelTrucks} with the ACTUAL current vehicle-asset counts on the GC
     * ({@code count(electricVehicles, ELECTRIC_TRUCK)} etc.; {@code += v_minEVTruckSlider} when the GC has
     * quarter-hourly values, since those EVs are baked into the profile and never built as assets). AFTER the Future
     * apply those actual counts ARE the FUTURE composition — so the counters reflect e.g. "2 EV trucks, 0 petroleum",
     * while the {@code v_min*}/{@code v_max*} bounds stay at the DTO current baseline.
     *
     * <p>{@code sl_hydrogenTrucksCompany.setValue(nrToConvert, true)} then fires
     * {@code f_setHydrogenVehicleSliders(GC, TRUCK, nrToConvert)} — an ABSOLUTE H2-truck target. With the counters at
     * the actual FUTURE composition ({@code local_Petrol=0} once converted), its "convert ordered petroleum" loop
     * finds nothing to convert and does NOT run (avoiding a phantom-counter NPE); it converts the ordered EV trucks
     * down to {@code min_amount_EV = v_minEVTruckSlider = DTO currentElectricTrucks} instead, reusing each removed EV's trip
     * tracker (no RNG). This yields exactly {@code nrToConvert} H2 trucks for the fixture (1/5/15 for planned 2/10/30).
     *
     * <p>Only trucks are re-synced (cars/vans are irrelevant — {@code f_setHydrogenVehicleSliders(TRUCK, ...)} reads
     * only the truck counters). {@code mobilityReduction_pct = 0} (quirk 3), matching {@link #applyFutureVehicles}.
     */
    public static void convertTrucksToHydrogen(EnergyModel em, GridConnection GC, CompanyScenarioCurrent cur, int nrToConvert) {
        Counters c = new Counters();
        // f_setCompanyUI -> f_setSliderPresets -> f_setTruckSliderPresets: v_min*/v_max* bounds + v_nb* = DTO current.
        f_setVehicleSliderPresets(c, cur);

        // f_setCompanyUI -> f_setSelectedGCSliders (UI_company Functions.java:1521-1523,1530,1593-1595): OVERWRITE the
        // truck nb counters with the ACTUAL current vehicle-asset counts on the GC (post-Future composition here).
        int nbEVTrucksCurrent = findAll(GC.electricVehicles, p -> p.getEAType() == OL_EnergyAssetType.ELECTRIC_TRUCK).size();
        int nbHydrogenTrucksCurrent = findAll(GC.hydrogenVehicles, p -> p.getEAType() == OL_EnergyAssetType.HYDROGEN_TRUCK).size();
        int nbPetroleumFuelTrucksCurrent = findAll(GC.petroleumFuelVehicles, p -> p.getEAType() == OL_EnergyAssetType.PETROLEUM_FUEL_TRUCK).size();
        if (GC.hasQuarterHourlyValues) {
            nbEVTrucksCurrent += c.minEVTruckSlider; // v_minEVTruckSlider = DTO currentElectricTrucks (quarter-hourly EVs not built as assets)
        }
        c.nbEVTrucks = nbEVTrucksCurrent;
        c.nbHydrogenTrucks = nbHydrogenTrucksCurrent;
        c.nbPetroleumFuelTrucks = nbPetroleumFuelTrucksCurrent;

        f_setHydrogenVehicleSliders(em, GC, c, cur, OL_VehicleType.TRUCK, nrToConvert, 0);
    }

    // ================================================================ G5-B4 — the per-company slider API

    /** One of the nine per-company vehicle sliders: its live count and the source's own bounds. */
    public record VehicleSlider(String id, OL_VehicleType type, OL_EnergyCarriers fuel,
                                int value, int min, int max, String boundsSource) {}

    /** The nine control ids of the {@code UI_company} mobility group, in the screen's own order. */
    private static final String[][] SLIDER_IDS = {
        {"sl_electricCarsCompany", "CAR", "ELECTRICITY"},
        {"sl_hydrogenCarsCompany", "CAR", "HYDROGEN"},
        {"sl_petroleumFuelCarsCompany", "CAR", "PETROLEUM_FUEL"},
        {"sl_electricVansCompany", "VAN", "ELECTRICITY"},
        {"sl_hydrogenVansCompany", "VAN", "HYDROGEN"},
        {"sl_petroleumFuelVansCompany", "VAN", "PETROLEUM_FUEL"},
        {"sl_electricTrucksCompany", "TRUCK", "ELECTRICITY"},
        {"sl_hydrogenTrucksCompany", "TRUCK", "HYDROGEN"},
        {"sl_petroleumFuelTrucksCompany", "TRUCK", "PETROLEUM_FUEL"},
    };

    /**
     * G5-B4 — the nine sliders as the source's own {@code f_setCompanyUI} leaves them: bounds from
     * {@code f_setCar/Van/TruckSliderPresets} and VALUES from {@code f_setSelectedGCSliders}, which overwrites
     * the preset counters with the ACTUAL vehicle-asset counts on the connection (UI_company Functions.java:
     * 1521-1523, 1530, 1593-1595). That is exactly the two-step {@link #convertTrucksToHydrogen} already
     * reproduces at :161-173; this is the same two steps for all three classes.
     *
     * <p><b>Where the bounds come from, stated per row.</b> {@code boundsSource = "scenario-record"} when the
     * connection has a {@link CompanyScenarioCurrent} (then the bounds are the source's, to the number).
     * {@code "live-fleet"} when it has none: the SAME three formulas, fed the live fleet instead of the scenario
     * record, because a connection the project file gave no scenario record has no other baseline. Declared on
     * the row rather than hidden — nothing is invented, and the old hardcoded {@code 0..500} range is gone.
     */
    public static java.util.List<VehicleSlider> companySliders(EnergyModel em, GridConnection GC) {
        Counters c = sliderPresets(em, GC);
        String boundsSource = companySliderBoundsSource(em, GC);
        java.util.List<VehicleSlider> out = new ArrayList<>(SLIDER_IDS.length);
        for (String[] row : SLIDER_IDS) {
            out.add(slider(row, c, GC, boundsSource));
        }
        return out;
    }

    /** One row of {@link #companySliders}, for a caller that needs a single slider. */
    public static VehicleSlider companySlider(EnergyModel em, GridConnection GC, String controlId) {
        return slider(sliderRow(controlId), sliderPresets(em, GC), GC, companySliderBoundsSource(em, GC));
    }

    /** The nine slider ids, in the screen's own order. */
    public static java.util.List<String> companySliderIds() {
        java.util.List<String> ids = new ArrayList<>(SLIDER_IDS.length);
        for (String[] row : SLIDER_IDS) {
            ids.add(row[0]);
        }
        return ids;
    }

    /** Where this connection's slider bounds come from — see {@link #companySliders}. */
    public static String companySliderBoundsSource(EnergyModel em, GridConnection GC) {
        return em.scenarioMapCurrent.get(GC.uid) != null ? "scenario-record" : "live-fleet";
    }

    private static Counters sliderPresets(EnergyModel em, GridConnection GC) {
        CompanyScenarioCurrent cur = em.scenarioMapCurrent.get(GC.uid);
        Counters c = new Counters();
        if (cur != null) {
            f_setVehicleSliderPresets(c, cur);
        } else {
            presetsFromLiveFleet(c, GC);
        }
        return c;
    }

    private static VehicleSlider slider(String[] row, Counters c, GridConnection GC, String boundsSource) {
        OL_VehicleType type = OL_VehicleType.valueOf(row[1]);
        OL_EnergyCarriers fuel = OL_EnergyCarriers.valueOf(row[2]);
        return new VehicleSlider(row[0], type, fuel, sliderCount(c, GC, type, fuel),
                sliderMin(c, type, fuel), sliderMax(c, type, fuel), boundsSource);
    }

    private static String[] sliderRow(String controlId) {
        for (String[] row : SLIDER_IDS) {
            if (row[0].equals(controlId)) {
                return row;
            }
        }
        throw new IllegalArgumentException("unknown vehicle slider: " + controlId);
    }

    /**
     * G5-B4 — drive ONE of the nine sliders to an absolute target, through the source's own setter for that
     * fuel. Returns {@code false} when the guard tripped, i.e. when the apply could not be completed — the API
     * layer reports that instead of claiming success.
     *
     * <p>The counters are re-derived from the live fleet on every call (the source does the same via
     * {@code f_setCompanyUI} before every slider action), so two edits in one batch cannot desynchronise.
     *
     * @throws IllegalArgumentException for an unknown control id, or a target outside that slider's own bounds —
     *         the same bound the source's slider widget enforces, applied before any mutation
     */
    public static boolean applyCompanySlider(EnergyModel em, GridConnection GC, String controlId, int target) {
        String[] row = sliderRow(controlId);
        OL_VehicleType type = OL_VehicleType.valueOf(row[1]);
        OL_EnergyCarriers fuel = OL_EnergyCarriers.valueOf(row[2]);

        CompanyScenarioCurrent cur = em.scenarioMapCurrent.get(GC.uid);
        Counters c = new Counters();
        if (cur != null) f_setVehicleSliderPresets(c, cur); else presetsFromLiveFleet(c, GC);
        int min = sliderMin(c, type, fuel), max = sliderMax(c, type, fuel);
        if (target < min || target > max) {
            throw new IllegalArgumentException(controlId + " = " + target + " is outside [" + min + ", " + max
                    + "] — the range f_set" + row[1] + "SliderPresets computes for this connection");
        }
        // f_setSelectedGCSliders: the counters the setter reads are the LIVE asset counts, not the presets.
        overwriteCountersFromLiveFleet(c, GC);

        // A connection without a scenario record still needs a CompanyScenarioCurrent for f_createVehicle's
        // per-class charge-power/consumption lookups; the source has one for every UI_company connection.
        // Without one there is nothing to build a new vehicle from, so such a connection can only convert
        // between the vehicles it already has — enforced here rather than NPE-ing inside f_createVehicle.
        if (cur == null && target > sliderCount(c, GC, type, fuel)) {
            throw new IllegalArgumentException(controlId + ": deze aansluiting heeft geen scenario-record in het "
                    + "projectbestand, dus er zijn geen voertuiggegevens om een NIEUW voertuig mee te bouwen. "
                    + "Omzetten tussen de bestaande voertuigen kan wel (kies een lagere waarde).");
        }

        final int mobilityReduction_pct = 0; // quirk 3, as everywhere else in this file
        switch (fuel) {
            case ELECTRICITY -> f_setElectricVehicleSliders(em, GC, c, cur, type, target, mobilityReduction_pct);
            case HYDROGEN -> f_setHydrogenVehicleSliders(em, GC, c, cur, type, target, mobilityReduction_pct);
            case PETROLEUM_FUEL -> f_setPetroleumFuelVehicleSliders(em, GC, c, cur, type, target, mobilityReduction_pct);
            default -> throw new IllegalArgumentException("not a vehicle fuel: " + fuel);
        }
        return !c.guardTripped;
    }

    /**
     * G5-B4 — the number {@code f_setSelectedGCSliders} puts on a vehicle slider (UI_company Functions.java:
     * 1521-1523, 1530, 1593-1595): the ACTUAL asset count, PLUS the preset EV minimum when the connection has
     * quarter-hourly values. That clause is not an adjustment: an EV that is baked into a measured
     * quarter-hourly profile is never built as an asset, so counting assets alone would report fewer EVs than
     * the connection has and would let the slider sit below its own minimum. {@link #convertTrucksToHydrogen}
     * already reproduces exactly this at :168-170; this is the same rule for all three classes.
     */
    private static int sliderCount(Counters c, GridConnection GC, OL_VehicleType type, OL_EnergyCarriers fuel) {
        int n = liveCount(GC, type, fuel);
        if (fuel == OL_EnergyCarriers.ELECTRICITY && GC.hasQuarterHourlyValues) n += sliderMin(c, type, fuel);
        return n;
    }

    /** How many vehicles of this class and fuel the connection actually carries right now. */
    private static int liveCount(GridConnection GC, OL_VehicleType type, OL_EnergyCarriers fuel) {
        int n = 0;
        for (I_Vehicle v : GC.vehicleAssets) {
            if (v.getVehicleType() == type && v.getFuelType() == fuel) n++;
        }
        return n;
    }

    /**
     * {@code f_setSelectedGCSliders} — the counters the setters read are the live asset counts, with the
     * quarter-hourly EV clause of {@link #sliderCount}. Same numbers the sliders display, so a target the user
     * can see is a target the setters can reach.
     */
    private static void overwriteCountersFromLiveFleet(Counters c, GridConnection GC) {
        c.nbEVCars = sliderCount(c, GC, OL_VehicleType.CAR, OL_EnergyCarriers.ELECTRICITY);
        c.nbHydrogenCars = liveCount(GC, OL_VehicleType.CAR, OL_EnergyCarriers.HYDROGEN);
        c.nbPetroleumFuelCars = liveCount(GC, OL_VehicleType.CAR, OL_EnergyCarriers.PETROLEUM_FUEL);
        c.nbEVVans = sliderCount(c, GC, OL_VehicleType.VAN, OL_EnergyCarriers.ELECTRICITY);
        c.nbHydrogenVans = liveCount(GC, OL_VehicleType.VAN, OL_EnergyCarriers.HYDROGEN);
        c.nbPetroleumFuelVans = liveCount(GC, OL_VehicleType.VAN, OL_EnergyCarriers.PETROLEUM_FUEL);
        c.nbEVTrucks = sliderCount(c, GC, OL_VehicleType.TRUCK, OL_EnergyCarriers.ELECTRICITY);
        c.nbHydrogenTrucks = liveCount(GC, OL_VehicleType.TRUCK, OL_EnergyCarriers.HYDROGEN);
        c.nbPetroleumFuelTrucks = liveCount(GC, OL_VehicleType.TRUCK, OL_EnergyCarriers.PETROLEUM_FUEL);
    }

    /**
     * The three preset formulas of {@code f_setCar/Van/TruckSliderPresets}, fed the LIVE fleet — used only for a
     * connection the project file gave no scenario record. Same arithmetic, stated source of inputs.
     */
    private static void presetsFromLiveFleet(Counters c, GridConnection GC) {
        overwriteCountersFromLiveFleet(c, GC);
        c.minEVCarSlider = c.nbEVCars;
        c.maxEVCarSlider = c.nbEVCars + c.nbPetroleumFuelCars + c.nbHydrogenCars + P_MAX_ADDED_VEHICLES;
        c.maxPetroleumFuelCarSlider = c.nbPetroleumFuelCars + c.nbHydrogenCars + P_MAX_ADDED_VEHICLES;
        c.minEVVanSlider = c.nbEVVans;
        c.maxEVVanSlider = c.nbEVVans + c.nbPetroleumFuelVans + c.nbHydrogenVans + P_MAX_ADDED_VEHICLES;
        c.maxPetroleumFuelVanSlider = c.nbPetroleumFuelVans + c.nbHydrogenVans + P_MAX_ADDED_VEHICLES;
        c.minEVTruckSlider = c.nbEVTrucks;
        c.maxEVTruckSlider = c.nbEVTrucks + c.nbPetroleumFuelTrucks + c.nbHydrogenTrucks + P_MAX_ADDED_VEHICLES;
        c.maxPetroleumFuelTruckSlider = c.nbPetroleumFuelTrucks + c.nbHydrogenTrucks + P_MAX_ADDED_VEHICLES;
    }

    /**
     * The lower bound of one slider. Only the EV rows have a non-zero one in the source
     * ({@code v_minEVSlider = current EVs} — an EV that is baked into a quarter-hourly profile cannot be
     * converted away); the H2 and petroleum rows have {@code v_min* = 0}.
     */
    private static int sliderMin(Counters c, OL_VehicleType type, OL_EnergyCarriers fuel) {
        if (fuel != OL_EnergyCarriers.ELECTRICITY) return 0;
        return switch (type) {
            case CAR -> c.minEVCarSlider;
            case VAN -> c.minEVVanSlider;
            case TRUCK -> c.minEVTruckSlider;
            default -> 0;
        };
    }

    /**
     * The upper bound of one slider. EV and petroleum have their own preset maxima; the source computes no
     * {@code v_maxHydrogen*} (no setter reads one), so the H2 row takes the same envelope as the EV row — the
     * whole class plus {@code p_maxAddedVehicles}, which is the largest fleet the setters can build.
     */
    private static int sliderMax(Counters c, OL_VehicleType type, OL_EnergyCarriers fuel) {
        return switch (fuel) {
            case PETROLEUM_FUEL -> switch (type) {
                case CAR -> c.maxPetroleumFuelCarSlider;
                case VAN -> c.maxPetroleumFuelVanSlider;
                case TRUCK -> c.maxPetroleumFuelTruckSlider;
                default -> 0;
            };
            default -> switch (type) {
                case CAR -> c.maxEVCarSlider;
                case VAN -> c.maxEVVanSlider;
                case TRUCK -> c.maxEVTruckSlider;
                default -> 0;
            };
        };
    }

    // ================================================================ G5-B4 — the replacement-loop guard

    /**
     * G5-B4 — the ONE declared behaviour deviation of this file, and the reason the nine per-company vehicle
     * sliders could be switched on.
     *
     * <p><b>What the standing do-not-expose decision was about.</b> The three slider setters below drive their
     * fleet to an absolute target through eighteen {@code while} loops that convert, remove and create vehicles.
     * Every loop's exit test reads a LOCAL counter that the loop body maintains, while the vehicle it acts on is
     * looked up with {@code findFirst} over the model's collections. Counters and collections are two sources of
     * truth. When they disagree — which they can, because the counters come from the per-company scenario record
     * and the collections from the live model — {@code findFirst} returns {@code null} and the body either
     * throws a {@link NullPointerException} halfway through a conversion (leaving the connection with a removed
     * vehicle and no replacement) or spins without ever satisfying its exit test. That is why the sliders were
     * rendered but never wired.
     *
     * <p><b>The bound.</b> One guard per setter call, shared by that call's six loops, with a budget of
     * {@code target + currentFleetOfThisClass + p_maxAddedVehicles + 8}. Every loop iteration moves its own
     * counter exactly one step toward the target, so a legitimate call cannot exceed
     * {@code max(target, currentFleet)} iterations in total — the budget is strictly above any lawful run, and
     * therefore <b>cannot fire on a correct call</b>. It fires only where the old code would have hung.
     *
     * <p><b>The null break.</b> Twelve dereferences of an unchecked {@code findFirst} result now break their loop
     * with a trace instead of throwing. Same argument: on a consistent model the lookup never returns
     * {@code null}, so the branch is unreachable; on an inconsistent one it turns a corrupting crash into a
     * stated, visible stop.
     *
     * <p><b>Revert.</b> Both are one-word revertible: {@code tick()} returning a constant {@code true} restores
     * the original unbounded behaviour exactly, and the null branches then become dead code again.
     *
     * <p><b>Not a repair of the underlying quirk.</b> The counter/collection split is preserved verbatim; this
     * only stops it taking the process down. {@link #tripped()} is exposed so the API layer can report an
     * unfinished apply instead of pretending it succeeded.
     */
    static final class VehicleLoopGuard {
        private final String where;
        private int budget;
        private boolean tripped;

        private VehicleLoopGuard(String where, int budget) {
            this.where = where;
            this.budget = budget;
        }

        /** Budget for one setter call: strictly above the largest lawful iteration count of that call. */
        static VehicleLoopGuard forCall(String where, int target, int currentFleet) {
            return new VehicleLoopGuard(where, Math.abs(target) + Math.max(0, currentFleet) + P_MAX_ADDED_VEHICLES + 8);
        }

        /** One iteration. Returns false — ending the loop — once the budget is spent. */
        boolean tick() {
            if (budget-- > 0) return true;
            if (!tripped) {
                tripped = true;
                Utilities.traceln("VEHICLE SLIDER GUARD: " + where + " exceeded its iteration budget and was stopped."
                        + " The per-company counters and the model's vehicle collections disagree; the apply is"
                        + " incomplete. (G5-B4)");
            }
            return false;
        }

        /** A {@code findFirst} the counters promised but the collections do not have. */
        void missing(String what) {
            if (!tripped) {
                tripped = true;
                Utilities.traceln("VEHICLE SLIDER GUARD: " + where + " expected a vehicle (" + what + ") that is not"
                        + " in the model's collections; the apply is incomplete. (G5-B4)");
            }
        }

        /** True when this call did NOT complete its target — the API layer reports it instead of hiding it. */
        boolean tripped() {
            return tripped;
        }
    }

    // ================================================================ Slider presets (per-GC counter reset)

    /**
     * f_setCarSliderPresets / f_setVanSliderPresets / f_setTruckSliderPresets (UI_company Functions.java:557-667) —
     * VERBATIM. Resets the per-GC counters to the CURRENT fleet and computes the EV min / EV max / petroleum max
     * bounds the setters clamp against. {@code max = current(EV+petroleum+hydrogen) + p_maxAddedVehicles}.
     */
    static void f_setVehicleSliderPresets(Counters c, CompanyScenarioCurrent s) {
        // --- Cars (f_setCarSliderPresets :557-593) ---
        int default_nbEVCars = s.getCurrentElectricCars();
        int default_nbPetroleumFuelCars = s.getCurrentPetroleumFuelCars();
        int default_nbHydrogenCars = s.getCurrentHydrogenCars();
        c.minEVCarSlider = default_nbEVCars;
        c.maxEVCarSlider = default_nbEVCars + default_nbPetroleumFuelCars + default_nbHydrogenCars + P_MAX_ADDED_VEHICLES;
        c.maxPetroleumFuelCarSlider = default_nbPetroleumFuelCars + default_nbHydrogenCars + P_MAX_ADDED_VEHICLES;
        c.nbEVCars = default_nbEVCars;
        c.nbPetroleumFuelCars = default_nbPetroleumFuelCars;
        c.nbHydrogenCars = default_nbHydrogenCars;

        // --- Vans (f_setVanSliderPresets :595-630) ---
        int default_nbEVVans = s.getCurrentElectricVans();
        int default_nbPetroleumFuelVans = s.getCurrentPetroleumFuelVans();
        int default_nbHydrogenVans = s.getCurrentHydrogenVans();
        c.minEVVanSlider = default_nbEVVans;
        c.maxEVVanSlider = default_nbEVVans + default_nbPetroleumFuelVans + default_nbHydrogenVans + P_MAX_ADDED_VEHICLES;
        c.maxPetroleumFuelVanSlider = default_nbPetroleumFuelVans + default_nbHydrogenVans + P_MAX_ADDED_VEHICLES;
        c.nbEVVans = default_nbEVVans;
        c.nbPetroleumFuelVans = default_nbPetroleumFuelVans;
        c.nbHydrogenVans = default_nbHydrogenVans;

        // --- Trucks (f_setTruckSliderPresets :632-667) ---
        int default_nbEVTrucks = s.getCurrentElectricTrucks();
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
    static void f_setElectricVehicleSliders(EnergyModel em, GridConnection GC, Counters c, CompanyScenarioCurrent cur,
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

        // G5-B4: one guard for this call's six replacement loops (see VehicleLoopGuard).
        VehicleLoopGuard g = VehicleLoopGuard.forCall("f_setElectricVehicleSliders(" + vehicleType + ")", setAmountOfVehicles,
                local_EV_nb + local_PetroleumFuelV_nb + local_HydrogenV_nb);

        if (setAmountOfVehicles > local_EV_nb) { // Slider has increased the amount of selected vehicles

            //First convert all other existing additional vehicles
            int nbOfOtherAdditionalVehiclesOfThisClass = findAll(em.orderedCollections.additionalVehicles.get(GC.uid), vehicle -> vehicle.getVehicleType() == vehicleType && (vehicle.getFuelType() == OL_EnergyCarriers.PETROLEUM_FUEL || vehicle.getFuelType() == OL_EnergyCarriers.HYDROGEN)).size();
            while (setAmountOfVehicles > local_EV_nb && nbOfOtherAdditionalVehiclesOfThisClass > 0 && g.tick()) {
                // Find an additional PetroleumFuel vehicle
                EAFuelVehicle petroleumFuelVehicle = (EAFuelVehicle) findFirst(em.orderedCollections.additionalVehicles.get(GC.uid), vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.PETROLEUM_FUEL);

                if (petroleumFuelVehicle != null) {
                    ActivityTrackerTrips tripTracker = petroleumFuelVehicle.getTripTracker();

                    // Remove PetroleumFuel vehicle
                    boolean available = petroleumFuelVehicle.getAvailability();
                    petroleumFuelVehicle.removeEnergyAsset();
                    em.orderedCollections.additionalVehicles.get(GC.uid).remove(petroleumFuelVehicle);
                    em.orderedCollections.orderedVehicles.remove(petroleumFuelVehicle);

                    //Create new additional EV
                    f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.ELECTRICITY, tripTracker, available, true, mobilityReduction_pct);

                    //Update local variables
                    local_EV_nb++;
                    local_PetroleumFuelV_nb--;
                    nbOfOtherAdditionalVehiclesOfThisClass--;
                } else {
                    // Find an additional Hydrogen vehicle
                    EAFuelVehicle hydrogenVehicle = (EAFuelVehicle) findFirst(em.orderedCollections.additionalVehicles.get(GC.uid), vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.HYDROGEN);
                    if (hydrogenVehicle == null) { g.missing("hydrogenVehicle"); break; } // G5-B4 guard: see VehicleLoopGuard
                    ActivityTrackerTrips tripTracker = hydrogenVehicle.getTripTracker();

                    // Remove Hydrogen vehicle
                    boolean available = hydrogenVehicle.getAvailability();
                    hydrogenVehicle.removeEnergyAsset();
                    em.orderedCollections.additionalVehicles.get(GC.uid).remove(hydrogenVehicle);
                    em.orderedCollections.orderedVehicles.remove(hydrogenVehicle);

                    //Create new additional EV
                    f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.ELECTRICITY, tripTracker, available, true, mobilityReduction_pct);

                    //Update local variables
                    local_EV_nb++;
                    local_HydrogenV_nb--;
                    nbOfOtherAdditionalVehiclesOfThisClass--;
                }
            }

            while (setAmountOfVehicles > local_EV_nb && local_PetroleumFuelV_nb > 0 && g.tick()) {
                // Find a PetroleumFuel vehicle
                EAFuelVehicle petroleumFuelVehicle = (EAFuelVehicle) findFirst(em.orderedCollections.orderedVehicles, vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.PETROLEUM_FUEL && vehicle.getOwner() == GC);
                if (petroleumFuelVehicle == null) { g.missing("petroleumFuelVehicle"); break; } // G5-B4 guard: see VehicleLoopGuard
                ActivityTrackerTrips tripTracker = petroleumFuelVehicle.getTripTracker();

                // Remove PetroleumFuel vehicle
                boolean available = petroleumFuelVehicle.getAvailability();
                em.orderedCollections.orderedVehicles.remove(petroleumFuelVehicle);
                petroleumFuelVehicle.removeEnergyAsset();

                //Create new EV
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.ELECTRICITY, tripTracker, available, false, mobilityReduction_pct);

                //Update variables
                local_EV_nb++;
                local_PetroleumFuelV_nb--;
            }
            while (setAmountOfVehicles > local_EV_nb && local_HydrogenV_nb > 0 && g.tick()) {
                // Find a Hydrogen vehicle
                EAFuelVehicle hydrogenVehicle = (EAFuelVehicle) findFirst(em.orderedCollections.orderedVehicles, vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.HYDROGEN && vehicle.getOwner() == GC);
                if (hydrogenVehicle == null) { g.missing("hydrogenVehicle"); break; } // G5-B4 guard: see VehicleLoopGuard
                ActivityTrackerTrips tripTracker = hydrogenVehicle.getTripTracker();

                // Remove Hydrogen vehicle
                boolean available = hydrogenVehicle.getAvailability();
                em.orderedCollections.orderedVehicles.remove(hydrogenVehicle);
                hydrogenVehicle.removeEnergyAsset();

                //Create new EV
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.ELECTRICITY, tripTracker, available, false, mobilityReduction_pct);

                //Update variables
                local_EV_nb++;
                local_HydrogenV_nb--;
            }
            while (setAmountOfVehicles > local_EV_nb && g.tick()) { //If still not enough EV:
                // Create additional vehicles
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.ELECTRICITY, null, true, true, mobilityReduction_pct);

                //Update variables
                local_EV_nb++;
            }
        } else if (setAmountOfVehicles < local_EV_nb) { // Slider has decreased the amount of selected vehicles

            ArrayList<I_Vehicle> additionalVehicles = new ArrayList<>(findAll(em.orderedCollections.additionalVehicles.get(GC.uid), vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.ELECTRICITY));
            while (setAmountOfVehicles < local_EV_nb && additionalVehicles.size() > 0 && g.tick()) { //If there are additional EV, remove them first
                //Find additional created vehicle
                EAElectricVehicle ev = (EAElectricVehicle) additionalVehicles.get(additionalVehicles.size() - 1); // Get latest added

                // Remove electric vehicle
                additionalVehicles.remove(ev);
                em.orderedCollections.additionalVehicles.get(GC.uid).remove(ev);
                em.orderedCollections.orderedVehicles.remove(ev);
                ev.removeEnergyAsset();

                //Update variable
                local_EV_nb--;
            }
            while (setAmountOfVehicles < local_EV_nb && local_PetroleumFuelV_nb < max_amount_petroleumFuel_vehicles && g.tick()) {
                //Find a to be removed EV
                EAElectricVehicle ev = (EAElectricVehicle) findFirst(em.orderedCollections.orderedVehicles, vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.ELECTRICITY && !em.orderedCollections.additionalVehicles.get(GC.uid).contains(vehicle) && vehicle.getOwner() == GC);
                if (ev == null) { g.missing("ev"); break; } // G5-B4 guard: see VehicleLoopGuard
                ActivityTrackerTrips tripTracker = ev.getTripTracker();

                //Remove EV
                boolean available = ev.getAvailability();
                em.orderedCollections.orderedVehicles.remove(ev);
                ev.removeEnergyAsset();

                // Create petroleumFuel vehicle
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.PETROLEUM_FUEL, tripTracker, available, false, mobilityReduction_pct);

                local_EV_nb--;
                local_PetroleumFuelV_nb++;
            }
        }

        c.guardTripped |= g.tripped(); // G5-B4: an incomplete apply is reported, never hidden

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
    static void f_setPetroleumFuelVehicleSliders(EnergyModel em, GridConnection GC, Counters c, CompanyScenarioCurrent cur,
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

        // G5-B4: one guard for this call's six replacement loops (see VehicleLoopGuard).
        VehicleLoopGuard g = VehicleLoopGuard.forCall("f_setPetroleumFuelVehicleSliders(" + vehicleType + ")", setAmountOfVehicles,
                local_EV_nb + local_PetroleumFuelV_nb + local_HydrogenV_nb);

        if (setAmountOfVehicles > local_PetroleumFuelV_nb) { // Slider has increased the amount of selected vehicles
            //First convert all other existing additional vehicles
            int nbOfOtherAdditionalVehiclesOfThisClass = findAll(em.orderedCollections.additionalVehicles.get(GC.uid), vehicle -> vehicle.getVehicleType() == vehicleType && (vehicle.getFuelType() == OL_EnergyCarriers.HYDROGEN || vehicle.getFuelType() == OL_EnergyCarriers.ELECTRICITY)).size();
            while (setAmountOfVehicles > local_PetroleumFuelV_nb && nbOfOtherAdditionalVehiclesOfThisClass > 0 && g.tick()) {
                // Find an additional EV vehicle
                EAElectricVehicle ev = (EAElectricVehicle) findFirst(em.orderedCollections.additionalVehicles.get(GC.uid), vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.ELECTRICITY);

                if (ev != null) {
                    ActivityTrackerTrips tripTracker = ev.getTripTracker();

                    // Remove EV
                    boolean available = ev.getAvailability();
                    ev.removeEnergyAsset();
                    em.orderedCollections.additionalVehicles.get(GC.uid).remove(ev);
                    em.orderedCollections.orderedVehicles.remove(ev);

                    //Create new additional PetroleumFuel vehicle
                    f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.PETROLEUM_FUEL, tripTracker, available, true, mobilityReduction_pct);

                    //Update local variables
                    local_PetroleumFuelV_nb++;
                    local_EV_nb--;
                    nbOfOtherAdditionalVehiclesOfThisClass--;
                } else {
                    // Find an additional Hydrogen vehicle
                    EAFuelVehicle hydrogenVehicle = (EAFuelVehicle) findFirst(em.orderedCollections.additionalVehicles.get(GC.uid), vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.HYDROGEN);
                    if (hydrogenVehicle == null) { g.missing("hydrogenVehicle"); break; } // G5-B4 guard: see VehicleLoopGuard
                    ActivityTrackerTrips tripTracker = hydrogenVehicle.getTripTracker();

                    // Remove Hydrogen vehicle
                    boolean available = hydrogenVehicle.getAvailability();
                    hydrogenVehicle.removeEnergyAsset();
                    em.orderedCollections.additionalVehicles.get(GC.uid).remove(hydrogenVehicle);
                    em.orderedCollections.orderedVehicles.remove(hydrogenVehicle);

                    //Create new additional PetroleumFuel vehicle
                    f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.PETROLEUM_FUEL, tripTracker, available, true, mobilityReduction_pct);

                    //Update local variables
                    local_PetroleumFuelV_nb++;
                    local_HydrogenV_nb--;
                    nbOfOtherAdditionalVehiclesOfThisClass--;
                }
            }
            while (setAmountOfVehicles > local_PetroleumFuelV_nb && local_EV_nb > min_amount_EV && g.tick()) {
                // Find an EV
                EAElectricVehicle ev = (EAElectricVehicle) findFirst(em.orderedCollections.orderedVehicles, vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.ELECTRICITY && vehicle.getOwner() == GC);
                if (ev == null) { g.missing("ev"); break; } // G5-B4 guard: see VehicleLoopGuard
                ActivityTrackerTrips tripTracker = ev.getTripTracker();

                //Remove one EV
                boolean available = ev.getAvailability();
                em.orderedCollections.orderedVehicles.remove(ev);
                ev.removeEnergyAsset();

                //Create new PetroleumFuel vehicle
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.PETROLEUM_FUEL, tripTracker, available, false, mobilityReduction_pct);

                //Update variables
                local_PetroleumFuelV_nb++;
                local_EV_nb--;
            }
            while (setAmountOfVehicles > local_PetroleumFuelV_nb && local_HydrogenV_nb > 0 && g.tick()) {
                // Find a Hydrogen vehicle
                EAFuelVehicle hydrogenVehicle = (EAFuelVehicle) findFirst(em.orderedCollections.orderedVehicles, vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.HYDROGEN && vehicle.getOwner() == GC);
                if (hydrogenVehicle == null) { g.missing("hydrogenVehicle"); break; } // G5-B4 guard: see VehicleLoopGuard
                ActivityTrackerTrips tripTracker = hydrogenVehicle.getTripTracker();

                // Remove hydrogen vehicle
                boolean available = hydrogenVehicle.getAvailability();
                em.orderedCollections.orderedVehicles.remove(hydrogenVehicle);
                hydrogenVehicle.removeEnergyAsset();

                //Create new PetroleumFuel vehicle
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.PETROLEUM_FUEL, tripTracker, available, false, mobilityReduction_pct);

                //Update variables
                local_PetroleumFuelV_nb++;
                local_HydrogenV_nb--;
            }
            while (setAmountOfVehicles > local_PetroleumFuelV_nb && g.tick()) { // Create additional vehicles
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.PETROLEUM_FUEL, null, true, true, mobilityReduction_pct);
                local_PetroleumFuelV_nb++;
            }
        } else if (setAmountOfVehicles < local_PetroleumFuelV_nb) { // Slider has decreased the amount of selected vehicles

            ArrayList<I_Vehicle> additionalVehicles = new ArrayList<>(findAll(em.orderedCollections.additionalVehicles.get(GC.uid), vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.PETROLEUM_FUEL));
            while (setAmountOfVehicles < local_PetroleumFuelV_nb && additionalVehicles.size() > 0 && g.tick()) { //Remove additional PetroleumFuel vehicles first
                //Find additional created vehicle
                EAFuelVehicle petroleumFuelVehicle = (EAFuelVehicle) additionalVehicles.get(additionalVehicles.size() - 1); // Get latest added

                // Remove petroleumFuel vehicle
                additionalVehicles.remove(petroleumFuelVehicle);
                em.orderedCollections.additionalVehicles.get(GC.uid).remove(petroleumFuelVehicle);
                petroleumFuelVehicle.removeEnergyAsset();
                em.orderedCollections.orderedVehicles.remove(petroleumFuelVehicle);

                //Update variable
                local_PetroleumFuelV_nb--;
            }
            while (setAmountOfVehicles < local_PetroleumFuelV_nb && local_EV_nb < max_amount_EV && g.tick()) {
                // Find a to be removed PetroleumFuel vehicle
                EAFuelVehicle petroleumFuelVehicle = (EAFuelVehicle) findFirst(em.orderedCollections.orderedVehicles, vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.PETROLEUM_FUEL && !em.orderedCollections.additionalVehicles.get(GC.uid).contains(vehicle) && vehicle.getOwner() == GC);
                if (petroleumFuelVehicle == null) { g.missing("petroleumFuelVehicle"); break; } // G5-B4 guard: see VehicleLoopGuard
                ActivityTrackerTrips tripTracker = petroleumFuelVehicle.getTripTracker();

                // Remove petroleumFuel vehicle
                boolean available = petroleumFuelVehicle.getAvailability();
                em.orderedCollections.orderedVehicles.remove(petroleumFuelVehicle);
                petroleumFuelVehicle.removeEnergyAsset();

                //Create new EV
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.ELECTRICITY, tripTracker, available, false, mobilityReduction_pct);

                //Update variables
                local_PetroleumFuelV_nb--;
                local_EV_nb++;
            }
        }

        c.guardTripped |= g.tripped(); // G5-B4: an incomplete apply is reported, never hidden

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
    static void f_setHydrogenVehicleSliders(EnergyModel em, GridConnection GC, Counters c, CompanyScenarioCurrent cur,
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

        // G5-B4: one guard for this call's six replacement loops (see VehicleLoopGuard).
        VehicleLoopGuard g = VehicleLoopGuard.forCall("f_setHydrogenVehicleSliders(" + vehicleType + ")", setAmountOfVehicles,
                local_EV_nb + local_PetroleumFuelV_nb + local_HydrogenV_nb);

        if (setAmountOfVehicles > local_HydrogenV_nb) { // Slider has increased the amount of selected vehicles

            //First convert all other existing additional vehicles
            int nbOfOtherAdditionalVehiclesOfThisClass = findAll(em.orderedCollections.additionalVehicles.get(GC.uid), vehicle -> vehicle.getVehicleType() == vehicleType && (vehicle.getFuelType() == OL_EnergyCarriers.PETROLEUM_FUEL || vehicle.getFuelType() == OL_EnergyCarriers.ELECTRICITY)).size();
            while (setAmountOfVehicles > local_HydrogenV_nb && nbOfOtherAdditionalVehiclesOfThisClass > 0 && g.tick()) {
                // Find an additional PetroleumFuel vehicle
                EAFuelVehicle petroleumFuelVehicle = (EAFuelVehicle) findFirst(em.orderedCollections.additionalVehicles.get(GC.uid), vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.PETROLEUM_FUEL);

                if (petroleumFuelVehicle != null) {
                    ActivityTrackerTrips tripTracker = petroleumFuelVehicle.getTripTracker();

                    // Remove PetroleumFuel vehicle
                    boolean available = petroleumFuelVehicle.getAvailability();
                    petroleumFuelVehicle.removeEnergyAsset();
                    em.orderedCollections.additionalVehicles.get(GC.uid).remove(petroleumFuelVehicle);
                    em.orderedCollections.orderedVehicles.remove(petroleumFuelVehicle);

                    //Create new additional Hydrogen vehicle
                    f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.HYDROGEN, tripTracker, available, true, mobilityReduction_pct);

                    //Update local variables
                    local_HydrogenV_nb++;
                    local_PetroleumFuelV_nb--;
                    nbOfOtherAdditionalVehiclesOfThisClass--;
                } else {
                    // Find an additional EV vehicle
                    EAElectricVehicle ev = (EAElectricVehicle) findFirst(em.orderedCollections.additionalVehicles.get(GC.uid), vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.ELECTRICITY);
                    if (ev == null) { g.missing("ev"); break; } // G5-B4 guard: see VehicleLoopGuard
                    ActivityTrackerTrips tripTracker = ev.getTripTracker();

                    // Remove EV
                    boolean available = ev.getAvailability();
                    ev.removeEnergyAsset();
                    em.orderedCollections.additionalVehicles.get(GC.uid).remove(ev);
                    em.orderedCollections.orderedVehicles.remove(ev);

                    //Create new additional Hydrogen vehicle
                    f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.HYDROGEN, tripTracker, available, true, mobilityReduction_pct);

                    //Update local variables
                    local_HydrogenV_nb++;
                    local_EV_nb--;
                    nbOfOtherAdditionalVehiclesOfThisClass--;
                }
            }
            while (setAmountOfVehicles > local_HydrogenV_nb && local_PetroleumFuelV_nb > 0 && g.tick()) {
                // Find a to be removed PetroleumFuel vehicle
                EAFuelVehicle petroleumFuelVehicle = (EAFuelVehicle) findFirst(em.orderedCollections.orderedVehicles, vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.PETROLEUM_FUEL && vehicle.getOwner() == GC);
                if (petroleumFuelVehicle == null) { g.missing("petroleumFuelVehicle"); break; } // G5-B4 guard: see VehicleLoopGuard
                ActivityTrackerTrips tripTracker = petroleumFuelVehicle.getTripTracker();

                //Remove petroleumFuel vehicle
                boolean available = petroleumFuelVehicle.getAvailability();
                em.orderedCollections.orderedVehicles.remove(petroleumFuelVehicle);
                petroleumFuelVehicle.removeEnergyAsset();

                //Create new Hydrogen vehicle
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.HYDROGEN, tripTracker, available, false, mobilityReduction_pct);

                //Update variables
                local_HydrogenV_nb++;
                local_PetroleumFuelV_nb--;

            }
            while (setAmountOfVehicles > local_HydrogenV_nb && local_EV_nb > min_amount_EV && g.tick()) {
                // Find a to be removed EV
                EAElectricVehicle ev = (EAElectricVehicle) findFirst(em.orderedCollections.orderedVehicles, vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.ELECTRICITY && vehicle.getOwner() == GC);
                if (ev == null) { g.missing("ev"); break; } // G5-B4 guard: see VehicleLoopGuard
                ActivityTrackerTrips tripTracker = ev.getTripTracker();

                // Remove EV
                boolean available = ev.getAvailability();
                em.orderedCollections.orderedVehicles.remove(ev);
                ev.removeEnergyAsset();

                //Create new Hydrogen vehicle
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.HYDROGEN, tripTracker, available, false, mobilityReduction_pct);

                //Update variables
                local_HydrogenV_nb++;
                local_EV_nb--;
            }
            while (setAmountOfVehicles > local_HydrogenV_nb && g.tick()) { // Create additional vehicles
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.HYDROGEN, null, true, true, mobilityReduction_pct);
                local_HydrogenV_nb++;
            }
        } else if (setAmountOfVehicles < local_HydrogenV_nb) { // Slider has decreased the amount of selected vehicles

            ArrayList<I_Vehicle> additionalVehicles = new ArrayList<>(findAll(em.orderedCollections.additionalVehicles.get(GC.uid), vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.HYDROGEN));
            while (setAmountOfVehicles < local_HydrogenV_nb && additionalVehicles.size() > 0 && g.tick()) { //Remove additional Hydrogen vehicles first
                //Find additional created vehicle
                EAFuelVehicle hydrogenVehicle = (EAFuelVehicle) additionalVehicles.get(additionalVehicles.size() - 1); // Get latest added

                // Remove hydrogen vehicle
                additionalVehicles.remove(hydrogenVehicle);
                em.orderedCollections.additionalVehicles.get(GC.uid).remove(hydrogenVehicle);
                hydrogenVehicle.removeEnergyAsset();
                em.orderedCollections.orderedVehicles.remove(hydrogenVehicle);

                //Update variable
                local_HydrogenV_nb--;
            }
            while (setAmountOfVehicles < local_HydrogenV_nb && local_EV_nb < max_amount_EV && g.tick()) {
                // Find a to be removed Hydrogen vehicle
                EAFuelVehicle hydrogenVehicle = (EAFuelVehicle) findFirst(em.orderedCollections.orderedVehicles, vehicle -> vehicle.getVehicleType() == vehicleType && vehicle.getFuelType() == OL_EnergyCarriers.HYDROGEN && !em.orderedCollections.additionalVehicles.get(GC.uid).contains(vehicle) && vehicle.getOwner() == GC);
                if (hydrogenVehicle == null) { g.missing("hydrogenVehicle"); break; } // G5-B4 guard: see VehicleLoopGuard
                ActivityTrackerTrips tripTracker = hydrogenVehicle.getTripTracker();

                // Remove hydrogen vehicle
                boolean available = hydrogenVehicle.getAvailability();
                em.orderedCollections.orderedVehicles.remove(hydrogenVehicle);
                hydrogenVehicle.removeEnergyAsset();

                //Create new EV vehicle
                f_createVehicle(em, GC, cur, vehicleType, OL_EnergyCarriers.ELECTRICITY, tripTracker, available, false, mobilityReduction_pct);

                //Update variables
                local_HydrogenV_nb--;
                local_EV_nb++;
            }
        }

        c.guardTripped |= g.tripped(); // G5-B4: an incomplete apply is reported, never hidden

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
     * f_createVehicle (UI_company Functions.java:669-760) — VERBATIM. Builds a new {@link EAElectricVehicle} (EV) or
     * {@link EAFuelVehicle} (petroleum/hydrogen) on {@code GC}, reusing the passed trip tracker (a conversion) or
     * null (a brand-new additional vehicle — the constructor's {@code registerEnergyAsset -> connectTripTracker}
     * then assigns a DEFAULT tracker). Additional vehicles are appended to {@code orderedCollections.additionalVehicles[uid]} and
     * get {@code distanceScaling = 1 - mobilityReduction/100}; non-additional vehicles are PREPENDED to
     * {@code orderedCollections.orderedVehicles} (quirk 7 {@code add(0,..)}). EV charge power comes from the CURRENT DTO or the avgc
     * default; DETERMINISTIC (no RNG here). Adds SIMPLE charging management to an EV's GC if none present.
     */
    static void f_createVehicle(EnergyModel em, GridConnection GC, CompanyScenarioCurrent cur, OL_VehicleType vehicleType,
                                OL_EnergyCarriers fuelType, ActivityTrackerTrips tripTracker, boolean available,
                                boolean isAdditionalVehicle, int mobilityReduction_pct) {
        double energyConsumption_kWhpkm = 0;
        double vehicleScaling = 1.0;
        TimeParameters timeParameters = em.timeParameters;

        if (fuelType == OL_EnergyCarriers.ELECTRICITY) { // Create EVS
            double storageCapacity_kWh = 0;
            double capacityElectricity_kW = 0;
            double stateOfCharge_fr = 1; // Initial state of charge

            switch (vehicleType) {
                case CAR:
                    capacityElectricity_kW = (cur.getCurrentElectricCarChargePower_kW() > 0) ? cur.getCurrentElectricCarChargePower_kW() : em.averageGCData.averageElectricVehicleMaximumChargePowerCar_kW();
                    storageCapacity_kWh = em.averageGCData.averageElectricVehicleStorageCar_kWh();
                    energyConsumption_kWhpkm = em.averageGCData.averageElectricVehicleEnergyConsumptionCar_kWhpkm();
                    break;
                case VAN:
                    capacityElectricity_kW = (cur.getCurrentElectricVanChargePower_kW() > 0) ? cur.getCurrentElectricVanChargePower_kW() : em.averageGCData.averageElectricVehicleMaximumChargePowerVan_kW();
                    storageCapacity_kWh = em.averageGCData.averageElectricVehicleStorageVan_kWh();
                    energyConsumption_kWhpkm = em.averageGCData.averageElectricVehicleEnergyConsumptionVan_kWhpkm();
                    break;
                case TRUCK:
                    capacityElectricity_kW = (cur.getCurrentElectricTruckChargePower_kW() > 0) ? cur.getCurrentElectricTruckChargePower_kW() : em.averageGCData.averageElectricVehicleMaximumChargePowerTruck_kW();
                    storageCapacity_kWh = em.averageGCData.averageElectricVehicleStorageTruck_kWh();
                    energyConsumption_kWhpkm = em.averageGCData.averageElectricVehicleEnergyConsumptionTruck_kWhpkm();
                    break;
                default:
                    break;
            }

            //Create EV and connect to GC and selected trip tracker
            EAElectricVehicle electricVehicle = new EAElectricVehicle(GC, capacityElectricity_kW, storageCapacity_kWh, stateOfCharge_fr, timeParameters, energyConsumption_kWhpkm, vehicleScaling, vehicleType, tripTracker, available);

            if (isAdditionalVehicle) {
                electricVehicle.getTripTracker().setDistanceScaling_fr(1 - mobilityReduction_pct / 100.0);
                em.orderedCollections.additionalVehicles.get(GC.uid).add(electricVehicle);
                if (tripTracker == null) {
                    f_addNewInstanceOfCustomTripTrackerToAdditionalVehicle(em, GC, electricVehicle);
                }
            } else {
                em.orderedCollections.orderedVehicles.add(0, electricVehicle);
            }

            //Check if charging management is present if not: add default management
            if (GC.getCurrentChargingType() == OL_ChargingAttitude.NONE) {
                GC.addChargingManagement(OL_ChargingAttitude.SIMPLE);
            }
        } else {
            if (fuelType == OL_EnergyCarriers.PETROLEUM_FUEL) { // Create petroleumFuel vehicles
                switch (vehicleType) {
                    case CAR:
                        energyConsumption_kWhpkm = em.averageGCData.averageGasolineConsumptionCar_kWhpkm();
                        break;
                    case VAN:
                        energyConsumption_kWhpkm = em.averageGCData.averageDieselConsumptionVan_kWhpkm();
                        break;
                    case TRUCK:
                        energyConsumption_kWhpkm = em.averageGCData.averageDieselConsumptionTruck_kWhpkm();
                        break;
                    default:
                        break;
                }
            } else if (fuelType == OL_EnergyCarriers.HYDROGEN) { // Create hydrogen vehicles
                switch (vehicleType) {
                    case CAR:
                        energyConsumption_kWhpkm = em.averageGCData.averageHydrogenConsumptionCar_kWhpkm();
                        break;
                    case VAN:
                        energyConsumption_kWhpkm = em.averageGCData.averageHydrogenConsumptionVan_kWhpkm();
                        break;
                    case TRUCK:
                        energyConsumption_kWhpkm = em.averageGCData.averageHydrogenConsumptionTruck_kWhpkm();
                        break;
                    default:
                        break;
                }
            }

            // Create fuel vehicle and connect to GC and selected trip tracker
            EAFuelVehicle fuelVehicle = new EAFuelVehicle(GC, energyConsumption_kWhpkm, timeParameters, vehicleScaling, vehicleType, tripTracker, fuelType, available);

            if (isAdditionalVehicle) {
                fuelVehicle.getTripTracker().setDistanceScaling_fr(1 - mobilityReduction_pct / 100.0);
                em.orderedCollections.additionalVehicles.get(GC.uid).add(fuelVehicle);
                if (tripTracker == null) {
                    f_addNewInstanceOfCustomTripTrackerToAdditionalVehicle(em, GC, fuelVehicle);
                }
            } else {
                em.orderedCollections.orderedVehicles.add(0, fuelVehicle);
            }
        }
    }

    /**
     * f_addNewInstanceOfCustomTripTrackerToAdditionalVehicle (UI_company Functions.java:1978-2002).
     * {@code map_createdCustomTripWeeklyConfiguration} is populated ONLY when a user builds a custom weekly trip
     * config in the company dashboard (UI-only); it is NEVER populated headless, so the source guard
     * {@code (map.get(uid) != null && map.get(uid).get(vehicle) != null)} is always false and the body is
     * skipped. Faithful headless behaviour = no-op: the additional vehicle keeps the DEFAULT tracker that
     * {@code GridConnection.connectTripTracker} already assigned at construction.
     */
    static void f_addNewInstanceOfCustomTripTrackerToAdditionalVehicle(EnergyModel em, GridConnection GC, I_Vehicle vehicle) {
        // map_createdCustomTripWeeklyConfiguration.get(GC.uid) == null headless -> no-op.
    }
}
