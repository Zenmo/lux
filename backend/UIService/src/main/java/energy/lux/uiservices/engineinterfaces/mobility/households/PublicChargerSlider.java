package energy.lux.uiservices.engineinterfaces.mobility.households;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips;
import energy.lux.engine.energyassets.J_EAFuelVehicle;
import energy.lux.engine.gridconnections.GCPublicCharger;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.J_ChargePoint;
import energy.lux.inputs.MobilitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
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
                + "Door meer publieke laadpalen toe te voegen verdwijnen er auto's die op fossiele brandstoffen rijden. "
                + "Laadpleinen tellen mee als hun aantal laadpalen en bepalen de minimumwaarde van de schuif.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set how many public charging points are in the model. "
                + "Adding more public charging points removes cars that run on fossil fuels. "
                + "Charging hubs count as their number of charging points and set the minimum value of the slider.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                MobilitySliderIds.HOUSEHOLD_NR_OF_PUBLIC_CHARGERS,
                "Actieve laadpalen in gebied",
                "Active charging points in area",
                "mob_households2",
                0,
                0,
                1,
                0,
                "laadpalen",
                InputType.SLIDER,
                (m, gcs) -> nrOfActivePublicChargers(m, getPublicChargers(gcs)),
                (m, v, gcs) -> setNrOfPublicChargers(
                        m,
                        v,
                        getPublicChargers(gcs),
                        m.orderedCollections.orderedPublicChargers
                ),
                (m, gcs) -> nrOfPublicChargersRange(m, getPublicChargers(gcs))
        );
    }

    public static boolean isChargingCentre(EnergyModel em, GCPublicCharger charger) {
        J_ChargePoint chargePoint = charger.f_getChargePoint();
        return chargePoint != null && chargePoint.getNbSockets() != null && chargePoint.getNbSockets() > em.avgc_data.defaultNrOfSocketsPerCharger();
    }

    public static int nrOfChargersAtStation(EnergyModel em, GCPublicCharger charger) {
        if (!isChargingCentre(em, charger)) {
            return 1;
        }
        return (int) Math.ceil((double) charger.f_getChargePoint().getNbSockets() / em.avgc_data.defaultNrOfSocketsPerCharger());
    }

    public static int nrOfActiveChargingCentreChargers(EnergyModel em, List<GCPublicCharger> chargers) {
        int nr = 0;
        for (GCPublicCharger c : chargers) {
            if (c.v_isActive && isChargingCentre(em, c)) {
                nr += nrOfChargersAtStation(em, c);
            }
        }
        return nr;
    }

    public static List<GCPublicCharger> sliderChargers(EnergyModel em, List<GCPublicCharger> chargers) {
        List<GCPublicCharger> out = new ArrayList<>();
        for (GCPublicCharger c : chargers) {
            if (!isChargingCentre(em, c)) {
                out.add(c);
            }
        }
        return out;
    }

    // Reader
    public static double nrOfActivePublicChargers(EnergyModel em, List<GCPublicCharger> chargers) {
        long activeSliderChargers = sliderChargers(em, chargers).stream().filter(c -> c.v_isActive).count();
        return nrOfActiveChargingCentreChargers(em, chargers) + activeSliderChargers;
    }

    // Range Reader
    public static double[] nrOfPublicChargersRange(EnergyModel em, List<GCPublicCharger> chargers) {
        int min = nrOfActiveChargingCentreChargers(em, chargers);
        return new double[] {min, min + sliderChargers(em, chargers).size()};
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
     * @param orderedPublicChargers the caller's MRU order, mutated in place (toggled charger moves to index 0).
     */
    public static void setNrOfPublicChargers(
            EnergyModel em,
            double nrOfPublicChargers,
            List<GCPublicCharger> gcListChargers,
            List<GCPublicCharger> orderedPublicChargers
    ) {
        List<GCPublicCharger> sliderChargers = sliderChargers(em, gcListChargers);
        int currentNbChargers = (int) sliderChargers.stream().filter(x -> x.v_isActive).count();
        int nbChargersGoal = Math.max(0, Math.min(sliderChargers.size(), roundToInt(nrOfPublicChargers) - nrOfActiveChargingCentreChargers(em, gcListChargers)));

        while (currentNbChargers > nbChargersGoal) {
            GCPublicCharger gc = findFirst(orderedPublicChargers, x -> x.v_isActive && !isChargingCentre(em, x));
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
            GCPublicCharger gc = findFirst(orderedPublicChargers, x -> !x.v_isActive && !isChargingCentre(em, x));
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
