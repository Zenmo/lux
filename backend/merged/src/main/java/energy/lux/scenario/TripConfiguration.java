package energy.lux.scenario;

import energy.lux.Engine.EnergyModel;
import energy.lux.Engine.GridConnection;
import energy.lux.Engine.EnergyAssets.I_Vehicle;
import energy.lux.Engine.J_ActivityTrackerTrips;
import energy.lux.Engine.ManagementClasses.ChargingManagements.J_ChargePoint;
import energy.lux.Engine.EnergyAssets.J_EAEV;
import energy.lux.Engine.DataClasses.J_TimeParameters;
import energy.lux.Engine.DataClasses.J_TimeVariables;
import energy.lux.Engine.OptionLists.OL_Days;
import energy.lux.Engine.OptionLists.OL_VehicleType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * G5-B5 — the per-company TRIP CONFIGURATOR ("Rijtijden configureren"), ported from AnyLogic
 * {@code UI_company/Code/Functions.java} and {@code Classes/Class.J_CustomTripTrackerGenerator.java}.
 *
 * <p><b>What it is.</b> The company screen lets a user paint a 7&times;24 week grid — for each day and hour,
 * "is this vehicle class on the road?" — plus a weekly distance in km. Confirming it turns that grid into a list
 * of {@link J_ActivityTrackerTrips.TripRecord}s and hangs a new trip tracker on every vehicle of that class on
 * the connection, replacing the CSV-derived default one. That is what makes an EV charge at different hours,
 * which is the whole point of the screen.
 *
 * <p><b>Which functions are ported here, verbatim:</b>
 * <ul>
 *   <li>{@code J_CustomTripTrackerGenerator.getCustomTripTrackerRecords} and
 *       {@code checkIfCustomTripInputsAreValid} — the grid &rarr; trip-record conversion and its validation,
 *       including the "distance is split evenly over every driving hour" rule and the walk of the week as one
 *       continuous 168-hour timeline (so a trip that runs across midnight stays ONE trip).</li>
 *   <li>{@code f_createCustomTripConfiguration} (:1858) — validate, store the button state, build the records.</li>
 *   <li>{@code f_replaceAllCurrentTripTrackersWithCustom} (:1893) — per vehicle of the class: deregister an EV
 *       from its charge point BEFORE building the new tracker (the constructor re-registers), swap the tracker,
 *       remember the original.</li>
 *   <li>{@code f_replaceTripTrackerWithOtherTripTracker} (:2024) — the swap itself, distance-scaling carried
 *       over, availability set true, start index recomputed.</li>
 *   <li>{@code f_storeOriginalTripTracker} (:1913) — the custom&rarr;original link, including the re-link when a
 *       tracker that is ALREADY a custom one is replaced again (so "reset" always returns to the CSV original,
 *       never to a previous custom).</li>
 *   <li>{@code f_resetAllVehiclesToOriginalTripTracker} (:2004) — the reverse, now genuinely reachable.</li>
 *   <li>{@code f_initializeVehicleTripsConfigurationMenuButtons} (:1945) — reading the stored configuration back
 *       so reopening the menu shows what was set, rather than a blank grid.</li>
 * </ul>
 *
 * <p><b>What is deliberately NOT ported:</b> the AnyLogic drawing code — {@code f_openVehicleTripsConfiguration
 * Menu} / {@code f_closeVehicleTripsConfigurationMenu} / {@code f_activateDailyDifferenceButtons} /
 * {@code f_enableSingleDay} only set the visibility, enabled-state and captions of shapes on the AnyLogic canvas.
 * The web screen owns its own dialog; what the engine needs from those functions is only the RESULT — which days
 * are active and whether per-day distinction is on — and that rides in with the confirm call and back out with
 * {@link Stored}.
 *
 * <p><b>Where the state lives.</b> The source keeps three maps on the single shared {@code UI_company} agent,
 * keyed by {@code GC.p_uid}. Headless there is no such agent, so the maps hang off the MODEL, in a weak map, so
 * a model that is swapped out (a Bedrijventerrein scenario reload does exactly that) takes its trip
 * configurations with it instead of leaking them onto the next one.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class TripConfiguration {

    private TripConfiguration() {}

    /** Days &times; hours of the configuration grid — the shape {@code checkIfCustomTripInputsAreValid} demands. */
    public static final int DAYS = 7;
    public static final int HOURS = 24;

    /**
     * {@code J_CustomTripTrackerGenerator.StoredTripConfiguration} — what the menu shows when it is reopened for
     * the same connection and vehicle class.
     */
    public record Stored(boolean[][] matrix, double weeklyTravelDistance_km, boolean dailyDistinctionEnabled,
                         Set<OL_Days> activeDays) {}

    /** The three per-model maps of the source's shared UI_company agent. */
    private static final class Store {
        final Map<String, Map<OL_VehicleType, Stored>> buttons = new HashMap<>();
        final Map<String, Map<OL_VehicleType, List<J_ActivityTrackerTrips.TripRecord>>> records = new HashMap<>();
        final Map<String, Map<J_ActivityTrackerTrips, J_ActivityTrackerTrips>> customToOriginal = new HashMap<>();
    }

    private static final Map<EnergyModel, Store> STORES = Collections.synchronizedMap(new WeakHashMap<>());

    private static Store store(EnergyModel em) {
        synchronized (STORES) {
            return STORES.computeIfAbsent(em, k -> new Store());
        }
    }

    // ---------------------------------------------------------------- the generator (verbatim)

    /**
     * {@code J_CustomTripTrackerGenerator.checkIfCustomTripInputsAreValid} — VERBATIM. A non-positive weekly
     * distance or a grid that is not 7&times;24 is invalid. NOTE, faithfully kept: an all-false grid passes this
     * check and produces zero trip records, i.e. a vehicle that never drives. That is the source's own behaviour.
     */
    public static boolean isValid(boolean[][] weeklyTravelMatrix, double weeklyTravelDistance_km) {
        if (weeklyTravelDistance_km <= 0) return false;
        if (weeklyTravelMatrix == null || weeklyTravelMatrix.length != DAYS) return false;
        return weeklyTravelMatrix[0] != null && weeklyTravelMatrix[0].length == HOURS;
    }

    /**
     * {@code J_CustomTripTrackerGenerator.getCustomTripTrackerRecords} — VERBATIM. Total driving hours are
     * counted over the whole grid, the weekly distance is divided evenly over them, and the week is then walked
     * as ONE continuous 168-hour line so contiguous driving hours become a single trip (including one that runs
     * to the very end of the week).
     */
    public static List<J_ActivityTrackerTrips.TripRecord> tripRecords(boolean[][] weeklyTravelMatrix,
                                                                     double weeklyTravelDistance_km) {
        if (!isValid(weeklyTravelMatrix, weeklyTravelDistance_km)) {
            throw new IllegalArgumentException("Invalid trip inputs.");
        }
        List<J_ActivityTrackerTrips.TripRecord> out = new ArrayList<>();

        int totalHoursTraveled = 0;
        for (int day = 0; day < weeklyTravelMatrix.length; day++) {
            for (int hour = 0; hour < weeklyTravelMatrix[day].length; hour++) {
                if (weeklyTravelMatrix[day][hour]) totalHoursTraveled++;
            }
        }
        double distancePerHour_km = (totalHoursTraveled == 0) ? 0.0 : weeklyTravelDistance_km / totalHoursTraveled;

        boolean inTrip = false;
        double tripStart_h = 0.0;
        for (int absoluteHour = 0; absoluteHour < DAYS * HOURS; absoluteHour++) {
            boolean driving = weeklyTravelMatrix[absoluteHour / HOURS][absoluteHour % HOURS];
            if (driving && !inTrip) {
                inTrip = true;
                tripStart_h = absoluteHour;
            } else if (!driving && inTrip) {
                inTrip = false;
                double tripEnd_h = absoluteHour;
                out.add(new J_ActivityTrackerTrips.TripRecord(tripStart_h, tripEnd_h,
                        (tripEnd_h - tripStart_h) * distancePerHour_km));
            }
        }
        if (inTrip) {
            double tripEnd_h = DAYS * HOURS;
            out.add(new J_ActivityTrackerTrips.TripRecord(tripStart_h, tripEnd_h,
                    (tripEnd_h - tripStart_h) * distancePerHour_km));
        }
        return out;
    }

    // ---------------------------------------------------------------- confirm / reset / read back

    /**
     * {@code f_confirmVehicleTripsConfiguration} (:1829) — the button. Builds the configuration and, only when it
     * validates, replaces every trip tracker of that vehicle class on this connection.
     *
     * @return how many vehicles got the new tracker
     * @throws IllegalArgumentException when the grid or the distance is invalid — the source shows its error
     *         banner here ({@code f_setErrorScreen}, "de custom rijtijden configuratie is niet doorgevoerd"); the
     *         API layer turns this into that same refusal on screen
     */
    public static int confirm(EnergyModel em, GridConnection gc, OL_VehicleType vehicleType, boolean[][] matrix,
                              double weeklyTravelDistance_km, boolean dailyDistinctionEnabled,
                              Set<OL_Days> activeDays) {
        if (!isValid(matrix, weeklyTravelDistance_km)) {
            throw new IllegalArgumentException("De custom rijtijden configuratie is niet doorgevoerd: het "
                    + "weekrooster moet 7 x 24 zijn en de weekafstand groter dan 0 km.");
        }
        Store s = store(em);
        boolean[][] copy = copyOf(matrix);
        s.buttons.computeIfAbsent(gc.p_uid, k -> new HashMap<>())
                .put(vehicleType, new Stored(copy, weeklyTravelDistance_km, dailyDistinctionEnabled,
                        new LinkedHashSet<>(activeDays)));
        List<J_ActivityTrackerTrips.TripRecord> records = tripRecords(copy, weeklyTravelDistance_km);
        s.records.computeIfAbsent(gc.p_uid, k -> new HashMap<>()).put(vehicleType, records);
        return replaceAllCurrentTripTrackersWithCustom(em, gc, vehicleType, records);
    }

    /**
     * {@code f_replaceAllCurrentTripTrackersWithCustom} (:1893) — VERBATIM, per vehicle of the class: deregister
     * an EV from the charge point FIRST (the tracker constructor re-registers it), build the new tracker, swap
     * it in, and keep the link back to the original.
     */
    private static int replaceAllCurrentTripTrackersWithCustom(EnergyModel em, GridConnection gc,
                                                               OL_VehicleType vehicleType,
                                                               List<J_ActivityTrackerTrips.TripRecord> records) {
        J_TimeVariables timeVariables = em.p_timeVariables;
        J_TimeParameters timeParameters = em.p_timeParameters;
        J_ChargePoint chargePoint = gc.f_getChargePoint();
        int n = 0;
        for (I_Vehicle vehicle : new ArrayList<>(gc.c_vehicleAssets)) {
            if (vehicle.getVehicleType() != vehicleType) continue;
            J_ActivityTrackerTrips currentTripTracker = vehicle.getTripTracker();
            if (currentTripTracker == null) continue;
            if (vehicle instanceof J_EAEV ev && chargePoint != null && chargePoint.isRegistered(ev)) {
                chargePoint.deregisterChargingRequest(ev);
            }
            J_ActivityTrackerTrips newCustomTripTracker =
                    new J_ActivityTrackerTrips(records, vehicle, chargePoint, timeParameters, timeVariables);
            replaceTripTracker(em, gc, currentTripTracker, newCustomTripTracker);
            storeOriginalTripTracker(em, gc, currentTripTracker, newCustomTripTracker);
            n++;
        }
        return n;
    }

    /** {@code f_replaceTripTrackerWithOtherTripTracker} (:2024) — VERBATIM. */
    private static void replaceTripTracker(EnergyModel em, GridConnection gc,
                                           J_ActivityTrackerTrips currentTripTracker,
                                           J_ActivityTrackerTrips newTripTracker) {
        I_Vehicle vehicle = currentTripTracker.getVehicle();
        J_ChargePoint chargePoint = gc.f_getChargePoint();

        gc.c_tripTrackers.remove(currentTripTracker);
        currentTripTracker.setVehicle(null);

        if (vehicle instanceof J_EAEV ev && chargePoint != null && chargePoint.isRegistered(ev)) {
            chargePoint.deregisterChargingRequest(ev);
        }

        newTripTracker.setDistanceScaling_fr(currentTripTracker.getDistanceScaling_fr());
        gc.c_tripTrackers.add(newTripTracker);
        if (vehicle != null) {
            vehicle.setTripTracker(newTripTracker);
            vehicle.setAvailability(true);
        }
        newTripTracker.setStartIndex(em.p_timeVariables, chargePoint);
    }

    /** {@code f_storeOriginalTripTracker} (:1913) — VERBATIM, re-link included. */
    private static void storeOriginalTripTracker(EnergyModel em, GridConnection gc,
                                                 J_ActivityTrackerTrips oldTripTracker,
                                                 J_ActivityTrackerTrips newTripTracker) {
        Map<J_ActivityTrackerTrips, J_ActivityTrackerTrips> map =
                store(em).customToOriginal.computeIfAbsent(gc.p_uid, k -> new HashMap<>());
        J_ActivityTrackerTrips originalOfOld = map.get(oldTripTracker);
        if (originalOfOld != null) {
            map.put(newTripTracker, originalOfOld);
            map.remove(oldTripTracker);
        } else {
            map.put(newTripTracker, oldTripTracker);
        }
    }

    /**
     * {@code f_resetAllVehiclesToOriginalTripTracker} (:2004) — put every vehicle of this connection back on the
     * trip tracker it had before any custom configuration. Also the "reset values" button of the dialog.
     *
     * @return how many vehicles were put back
     */
    public static int resetToOriginal(EnergyModel em, GridConnection gc) {
        Store s = store(em);
        Map<J_ActivityTrackerTrips, J_ActivityTrackerTrips> map = s.customToOriginal.get(gc.p_uid);
        if (map == null || map.isEmpty()) return 0;
        int n = 0;
        for (I_Vehicle vehicle : new ArrayList<>(gc.c_vehicleAssets)) {
            J_ActivityTrackerTrips custom = vehicle.getTripTracker();
            J_ActivityTrackerTrips original = custom != null ? map.get(custom) : null;
            if (original == null) continue;
            original.setVehicle(vehicle); // the vehicle asset may have been replaced since (source's own comment)
            replaceTripTracker(em, gc, custom, original);
            map.remove(custom);
            n++;
        }
        if (map.isEmpty()) s.customToOriginal.remove(gc.p_uid);
        s.buttons.remove(gc.p_uid);
        s.records.remove(gc.p_uid);
        return n;
    }

    /**
     * {@code f_initializeVehicleTripsConfigurationMenuButtons} (:1945) — the stored grid for this connection and
     * vehicle class, or {@code null} when there is none (the source then shows its default grid).
     */
    public static Stored stored(EnergyModel em, GridConnection gc, OL_VehicleType vehicleType) {
        Map<OL_VehicleType, Stored> perType = store(em).buttons.get(gc.p_uid);
        return perType == null ? null : perType.get(vehicleType);
    }

    /** Does this connection carry any custom trip configuration at all? Drives the dialog's "reset" affordance. */
    public static boolean hasCustom(EnergyModel em, GridConnection gc) {
        Map<OL_VehicleType, Stored> perType = store(em).buttons.get(gc.p_uid);
        return perType != null && !perType.isEmpty();
    }

    private static boolean[][] copyOf(boolean[][] m) {
        boolean[][] out = new boolean[DAYS][HOURS];
        for (int d = 0; d < DAYS; d++) {
            System.arraycopy(m[d], 0, out[d], 0, HOURS);
        }
        return out;
    }
}
