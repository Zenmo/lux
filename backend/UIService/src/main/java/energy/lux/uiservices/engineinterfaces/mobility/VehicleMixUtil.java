package energy.lux.uiservices.engineinterfaces.mobility;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_VehicleType;
import energy.lux.uiservices.scenarios.VehicleScenario;
import java.util.List;
import static com.anylogic.engine.Utilities.roundToInt;
import static java.lang.Math.max;
import static java.lang.Math.min;

public class VehicleMixUtil {
    // Reader
    public static double vehicleMix_pct(
            EnergyModel em,
            List<GCUtility> gcs,
            OL_VehicleType type,
            OL_EnergyCarriers fuel
    ) {
        // Teller en noemer komen allebei uit companySliders, dus de aflezing gebruikt exact hetzelfde getal per
        // aansluiting als de schuif zelf zet - inclusief de kwartierwaarde-EV's die f_setSelectedGCSliders bij de
        // asset-telling optelt en die dus nergens als voertuig-asset bestaan.
        int inFuel = 0, inClass = 0;
        for (GCUtility gc : gcs) {
            for (VehicleScenario.VehicleSlider r : VehicleScenario.companySliders(em, gc)) {
                if (r.type() != type) {
                    continue;
                }
                inClass += r.value();
                if (r.fuel() == fuel) {
                    inFuel += r.value();
                }
            }
        }
        return inClass > 0 ? 100.0 * inFuel / inClass : 0;
    }

    /// How many vehicles of [type] these companies hold, counted like [#vehicleMix_pct] counts them.
    /// Null [type] counts every class.
    public static int fleetSize(EnergyModel em, List<GCUtility> gcs, OL_VehicleType type) {
        int fleet = 0;
        for (GCUtility gc : gcs) {
            for (VehicleScenario.VehicleSlider r : VehicleScenario.companySliders(em, gc)) {
                if (type == null || r.type() == type) {
                    fleet += r.value();
                }
            }
        }
        return fleet;
    }

    // Range Reader
    // TODO: Needed because of ghost vehicles
    // Effect
    public static void setVehicleMix_pct(
            EnergyModel em,
            double share_pct,
            List<? extends GridConnection> gcList,
            OL_VehicleType type,
            OL_EnergyCarriers fuel
    ) {
        // De gebiedsbrede "Verhouding - Auto's / VrachtWagens / Busjes" schuif van tabMobility. De bron heeft
        // GEEN eigen gebiedsbrede setter: elke schuif zet per aansluiting hetzelfde f_set*VehicleSliders dat het
        // bedrijfsscherm al gebruikt (VehicleScenario.applyCompanySlider). Het percentage wordt daarom PER
        // AANSLUITING omgerekend naar een absoluut aantal over het wagenpark van DIE klasse op DIE aansluiting,
        // met de bron zijn eigen roundToInt en de bron zijn eigen [min, max] uit f_set*SliderPresets.
        double share = max(0, min(100, share_pct)) / 100;
        for (GridConnection gc : gcList) {
            int fleet = 0;
            VehicleScenario.VehicleSlider row = null;
            for (VehicleScenario.VehicleSlider r : VehicleScenario.companySliders(em, gc)) {
                if (r.type() != type) {
                    continue;
                }
                fleet += r.value();
                if (r.fuel() == fuel) {
                    row = r;
                }
            }
            if (row == null || fleet == 0) {
                continue;
            }
            int target = min(row.max(), max(row.min(), roundToInt(share * fleet)));
            // zonder scenario-record heeft f_createVehicle geen voertuiggegevens om een NIEUW voertuig mee te bouwen; omzetten naar beneden kan wel
            if ("live-fleet".equals(row.boundsSource())) {
                target = min(target, row.value());
            }
            if (target == row.value()) {
                continue;
            }
            if (!VehicleScenario.applyCompanySlider(em, gc, row.id(), target)) {
                com.anylogic.engine.Utilities.traceln(
                        "VEHICLE MIX: "
                        + row.id()
                        + " op "
                        + gc.p_gridConnectionID
                        + " is niet afgemaakt; de guard van G5-B4 stopte de vervangingslus."
                );
            }
        }
        // (stripped: f_setScenarioToCustom + f_resetSettings)
    }
}
