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
    /// Give every company the same share of [fuel] within its own fleet of [type].
    ///
    /// There is no area-wide setter in the engine. Each company is changed through the same per-company
    /// vehicle sliders its dashboard uses ([VehicleScenario#applyCompanySlider]), which take a vehicle count.
    public static void setVehicleMix_pct(
            EnergyModel em,
            double share_pct,
            List<? extends GridConnection> gcList,
            OL_VehicleType type,
            OL_EnergyCarriers fuel
    ) {
        double share = max(0, min(100, share_pct)) / 100;
        for (GridConnection gc : gcList) {
            setShare(em, gc, type, fuel, share);
        }
        // (stripped: f_setScenarioToCustom + f_resetSettings)
    }

    private static void setShare(
            EnergyModel em,
            GridConnection gc,
            OL_VehicleType type,
            OL_EnergyCarriers fuel,
            double share
    ) {
        List<VehicleScenario.VehicleSlider> sliders = VehicleScenario.companySliders(em, gc).stream()
                .filter(s -> s.type() == type)
                .toList();
        int fleet = sliders.stream().mapToInt(VehicleScenario.VehicleSlider::value).sum();
        if (fleet == 0) {
            return;
        }
        VehicleScenario.VehicleSlider fuelSlider = sliderFor(sliders, fuel);
        int current = fuelSlider.value();
        int wanted = min(fuelSlider.max(), max(fuelSlider.min(), roundToInt(share * fleet)));

        // Without a scenario record the engine has no data to build a new vehicle from, and the company has no
        // added vehicles. It can only convert the vehicles it has, which lowering a count already does.
        boolean hasScenarioRecord = "scenario-record".equals(fuelSlider.boundsSource());

        if (wanted > current && hasScenarioRecord) {
            apply(em, gc, fuelSlider.id(), wanted);
        } else if (wanted < current && !hasScenarioRecord) {
            apply(em, gc, fuelSlider.id(), wanted);
        } else if (wanted < current) {
            // Lowering this fuel's count would first delete the vehicles added on the company dashboard (#382).
            // Raising the fuel they convert to keeps them, and the fleet keeps its size.
            VehicleScenario.VehicleSlider convertTo = sliderFor(sliders, convertTarget(fuel));
            apply(em, gc, convertTo.id(), min(convertTo.max(), convertTo.value() + current - wanted));
        }
    }

    /// The fuel a vehicle of [fuel] becomes when converted: the same choice the company sliders make.
    private static OL_EnergyCarriers convertTarget(OL_EnergyCarriers fuel) {
        return fuel == OL_EnergyCarriers.ELECTRICITY ? OL_EnergyCarriers.PETROLEUM_FUEL : OL_EnergyCarriers.ELECTRICITY;
    }

    private static VehicleScenario.VehicleSlider sliderFor(
            List<VehicleScenario.VehicleSlider> sliders,
            OL_EnergyCarriers fuel
    ) {
        return sliders.stream().filter(s -> s.fuel() == fuel).findFirst().orElseThrow();
    }

    private static void apply(EnergyModel em, GridConnection gc, String sliderId, int count) {
        if (!VehicleScenario.applyCompanySlider(em, gc, sliderId, count)) {
            com.anylogic.engine.Utilities.traceln(
                    "VEHICLE MIX: "
                    + sliderId
                    + " op "
                    + gc.p_gridConnectionID
                    + " is niet afgemaakt; de guard van G5-B4 stopte de vervangingslus."
            );
        }
    }
}