package energy.lux.uiservices.engineinterfaces.mobility;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_ChargingAttitude;
import java.util.List;

public class SmartChargingUtil {
    public static final List<String> CHARGING_OPTIONS = List.of(
            "Niet slim laden",
            "Slim laden: Prijs gestuurd",
            "Slim laden: Prijs marktfeedback",
            "Slim laden: Netbewust"
    );

    public static double chargingAttitudeToIndex(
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

    public static OL_ChargingAttitude attitudeForIndex(int idx, boolean isPublic) {
        switch (idx) {
            case 0:
                return OL_ChargingAttitude.SIMPLE;
            case 1:
                return OL_ChargingAttitude.PRICE;
            case 2:
                return OL_ChargingAttitude.PRICE_MARKET_FEEDBACK;
            case 3:
                return isPublic ? OL_ChargingAttitude.BALANCE_GRID : OL_ChargingAttitude.BALANCE_LOCAL;
            default:
                return null;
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
