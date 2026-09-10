package energy.lux.uiservices.inputs.engineinterfaces.mobility;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GCPublicCharger;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_ChargingAttitude;
import java.util.ArrayList;
import java.util.List;

public class SmartChargingInput {
    // Reader
    public static double companySmartChargingOn(List<? extends GridConnection> companies) {
        for (GridConnection gc : companies) {
            if (!gc.c_electricVehicles.isEmpty() && gc.f_getCurrentChargingType() != OL_ChargingAttitude.SIMPLE) {
                return 1;
            }
        }
        return 0;
    }

    public static double chargingStrategyIndexHouseholdPrivateParking(
            List<GCHouse> houses,
            List<String> CHARGING_OPTIONS
    ) {
        List<GCHouse> housesWithPrivateParking = new ArrayList<>();
        for (GCHouse h : houses) {
            if (h.v_isActive && h.p_eigenOprit) {
                housesWithPrivateParking.add(h);
            }
        }
        OL_ChargingAttitude cur = null;
        for (GCHouse h : housesWithPrivateParking) {
            if (!h.c_electricVehicles.isEmpty()) {
                cur = h.f_getCurrentChargingType();
                break;
            }
        }
        if (cur == null) {
            cur = OL_ChargingAttitude.SIMPLE;
        }
        for (GCHouse h : housesWithPrivateParking) {
            if (!h.c_electricVehicles.isEmpty()
                    && cur != OL_ChargingAttitude.CUSTOM
                    && h.f_getCurrentChargingType() != cur) {
                cur = OL_ChargingAttitude.CUSTOM;
            }
        }
        return chargingAttitudeToIndex(cur, false, CHARGING_OPTIONS);
    }

    /**
     * Current charging-strategy index of the public chargers (f_updateMobilitySliders_households:1485): the
     * first ACTIVE charger sets the attitude; any active charger that differs makes it CUSTOM (Gevarieerd).
     */
    public static double chargingStrategyIndexPublicChargers(
            List<GCPublicCharger> chargers,
            List<String> CHARGING_OPTIONS
    ) {
        List<GCPublicCharger> active = PublicChargerSlider.activeChargers(chargers);
        OL_ChargingAttitude cur =
                active.isEmpty() ? OL_ChargingAttitude.SIMPLE : active.get(0).f_getCurrentChargingType();
        for (GCPublicCharger c : active) {
            if (cur != OL_ChargingAttitude.CUSTOM && c.f_getCurrentChargingType() != cur) {
                cur = OL_ChargingAttitude.CUSTOM;
            }
        }
        return chargingAttitudeToIndex(cur, true, CHARGING_OPTIONS);
    }

    private static double chargingAttitudeToIndex(
            OL_ChargingAttitude att,
            boolean isPublic,
            List<String> CHARGING_OPTIONS
    ) {
        int sentinel = CHARGING_OPTIONS.size();
        if (att == null) {
            return sentinel;
        }
        switch (att) {
            case SIMPLE:
                return 0;
            case PRICE:
                return 1;
            case PRICE_MARKET_FEEDBACK:
                return 2;
            case BALANCE_LOCAL:
                return isPublic ? sentinel : 3;
            case BALANCE_GRID:
                return isPublic ? 3 : sentinel;
            // CUSTOM / NONE / overig
            default:
                return sentinel;
        }
    }

    // Effect
    /**
     * f_setChargingAttitude (tabMobility/Functions.java:1376) — VERBATIM (UI-staart vervangen). Zet de
     * laadstrategie op elke GC in {@code gcList} via de al-geporte {@link GridConnection#f_addChargingManagement}
     * (attitude -> management-klasse-switch; maakt ook een {@code J_ChargePoint(true,true)} als er geen is).
     * Geen RNG, geen stubs — alle zes J_ChargingManagement*-klassen bestaan. Toegepast op ELKE GC in de lijst,
     * ook zonder EV's (attitude != null -> geen throw). CUSTOM zou in f_addChargingManagement gooien; de
     * catalog-laag stuurt CUSTOM nooit door (dat is de display-only 'Gevarieerd'-staat).
     */
    public static void setChargingAttitude(
            EnergyModel em,
            OL_ChargingAttitude attitude,
            List<? extends GridConnection> gcList
    ) {
        gcList.forEach(x -> x.f_addChargingManagement(attitude));
        // (stripped UI staart: f_setScenarioToCustom + f_resetSettings)
        em.f_updateActiveAssetsMetaData();
    }
}
