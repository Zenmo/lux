package energy.lux.uiservices.engineinterfaces.mobility.households;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips;
import energy.lux.engine.energyassets.J_EAFuelVehicle;
import energy.lux.engine.gridconnections.GCPublicCharger;
import energy.lux.inputs.MobilitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDef;
import energy.lux.uiservices.inputs.InputType;
import java.util.ArrayList;
import java.util.List;
import static com.anylogic.engine.Utilities.roundToInt;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getPublicChargers;

/**
 * "Actieve laadpalen in gebied" (sl_householdPublicChargers_pct, tabMobility). Turns public chargers on and
 * off; every other charger input reads its result back, so {@link #activeChargers} lives here too.
 */
public class PublicChargerSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen hoeveel publieke laadpalen er in het model zitten. "
                + "Door meer publieke laadpalen toe te voegen verdwijnen er auto's die op fossiele brandstoffen rijden.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set how many public charging points are in the model. "
                + "Adding more public charging points removes cars that run on fossil fuels.";
    }

    @Override
    public InputDef getInputDef() {
        return new InputDef(
                MobilitySliderIds.HOUSEHOLD_PUBLIC_CHARGERS_PCT,
                "Actieve laadpalen in gebied",
                "Active charging points in area",
                "mob_households2",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> publicChargerActive_pct(getPublicChargers(gcs)),
                (m, v, gcs) -> setPublicChargers_pct(
                        m,
                        v,
                        getPublicChargers(gcs),
                        m.orderedCollections.orderedPublicChargers
                ),
                null
        );
    }

    // Reader
    /**
     * f_updateMobilitySliders_households: {@code 100 * nbActive / nbChargers}. The denominator is ALL chargers,
     * active and paused — this slider is the one that decides which of them are active.
     */
    public static double publicChargerActive_pct(List<GCPublicCharger> chargers) {
        int nb = chargers.size();
        if (nb == 0) {
            return 0;
        }
        long active = chargers.stream().filter(c -> c.v_isActive).count();
        return 100.0 * active / nb;
    }

    /**
     * The ACTIVE public chargers — headless stand-in for uI_Tabs.f_getActiveSliderGridConnections_chargers.
     * The V1G/V2G capability rows count over this subset, so they call it per read and per effect instead of
     * capturing it: this slider can change the answer between two POSTs.
     */
    public static List<GCPublicCharger> activeChargers(List<GCPublicCharger> chargers) {
        List<GCPublicCharger> out = new ArrayList<>();
        for (GCPublicCharger c : chargers) {
            if (c.v_isActive) {
                out.add(c);
            }
        }
        return out;
    }

    // Effect
    /**
     * f_setPublicChargingStations (tabMobility/Functions.java:1532-1600) — VERBATIM. The ordered charger list is
     * MRU (a toggled charger moves to index 0); deactivating a charger re-registers its mapped petrol cars (they
     * park without a charger again), activating removes them (they "become" the charger's default EVs — the 4
     * default EVs per charger already exist from the loader, also on inactive chargers). The charger default-EV
     * LOAD follows {@code v_isActive} through the normal pause mechanism. 0 RNG draws.
     *
     * <p>DROPPED (display-only): the V1G/V2G ShapeSlider.setValue tail (:1573-1590 — pure UI slider positions)
     * and the f_setScenarioToCustom/f_resetSettings UI bookkeeping (:1593-1598). Both RuntimeExceptions kept.
     *
     * @param orderedPublicChargers the caller's MRU order, mutated in place (toggled charger moves to index 0).
     */
    public static void setPublicChargers_pct(
            EnergyModel em,
            double publicChargers_pct,
            List<GCPublicCharger> gcListChargers,
            List<GCPublicCharger> orderedPublicChargers
    ) {
        int totalNbChargers = gcListChargers.size();
        int currentNbChargers = (int) gcListChargers.stream().filter(x -> x.v_isActive).count();
        int nbChargersGoal = roundToInt(publicChargers_pct / 100 * totalNbChargers);

        while (currentNbChargers > nbChargersGoal) {
            GCPublicCharger gc = findFirst(orderedPublicChargers, x -> x.v_isActive);
            if (gc != null) {
                gc.f_setActive(false, em.p_timeParameters, em.p_timeVariables);
                orderedPublicChargers.remove(gc);
                orderedPublicChargers.add(0, gc);
                currentNbChargers--;

                for (J_EAFuelVehicle car : em.orderedCollections.mappingOfVehiclesPerCharger.get(gc.p_uid)) {
                    car.reRegisterEnergyAsset(em.p_timeParameters);
                }
            } else {
                throw new RuntimeException("Charger slider error: there are not sufficient chargers to remove");
            }
        }
        while (currentNbChargers < nbChargersGoal) {
            GCPublicCharger gc = findFirst(orderedPublicChargers, x -> !x.v_isActive);
            if (gc != null) {
                gc.f_setActive(true, em.p_timeParameters, em.p_timeVariables);
                orderedPublicChargers.remove(gc);
                orderedPublicChargers.add(0, gc);
                currentNbChargers++;

                for (J_EAFuelVehicle car : em.orderedCollections.mappingOfVehiclesPerCharger.get(gc.p_uid)) {
                    //Needed, as triptracker is removed when removeEnergyAsset is called.
                    J_ActivityTrackerTrips tripTracker = car.getTripTracker();
                    car.removeEnergyAsset();
                    //Re-set the triptracker again, for storing.
                    car.setTripTracker(tripTracker);
                }
            } else {
                throw new RuntimeException("Charger slider error: there are no more chargers to add");
            }
        }
    }
}
