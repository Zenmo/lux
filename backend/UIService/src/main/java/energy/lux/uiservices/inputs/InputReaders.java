package energy.lux.uiservices.inputs;

import com.anylogic.engine.Pair;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.energyassets.J_EAEV;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.energyassets.J_EAProfile;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.I_CurtailManagement;
import energy.lux.engine.optionlists.*;
import energy.lux.uiservices.catalog.SliderEffects;
import energy.lux.uiservices.scenario.VehicleScenario;

import java.util.ArrayList;
import java.util.List;

public class InputReaders {



    /// Mobility
    private static List<GCPublicCharger> activeChargers(List<GCPublicCharger> chargers) {
        List<GCPublicCharger> out = new ArrayList<>();
        for (GCPublicCharger c : chargers) if (c.v_isActive) out.add(c);
        return out;
    }
    private static double chargerV1GCapable_pct(List<GCPublicCharger> chargers) {
        List<GCPublicCharger> active = activeChargers(chargers);
        if (active.isEmpty()) return 0;
        long n = active.stream().filter(c -> c.f_getChargePoint().getV1GCapable()).count();
        return 100.0 * n / active.size();
    }
    private static double chargerV2GCapable_pct(List<GCPublicCharger> chargers) {
        List<GCPublicCharger> active = activeChargers(chargers);
        if (active.isEmpty()) return 0;
        long n = active.stream().filter(c -> c.f_getChargePoint().getV2GCapable()).count();
        return 100.0 * n / active.size();
    }
    private static double evV2GCapable_pct(EnergyModel em) {
        List<J_EAEV> evs = new ArrayList<>();
        for (GCHouse h : em.Houses) {
            if (h.v_isActive && h.p_eigenOprit) {
                for (I_Vehicle v : h.c_vehicleAssets) if (v instanceof J_EAEV ev) evs.add(ev);
            }
        }
        if (evs.isEmpty()) return 0;
        long n = evs.stream().filter(J_EAEV::getV2GCapable).count();
        return 100.0 * n / evs.size();
    }
    private static double v2gPrivateActive(EnergyModel em) {
        boolean anyEv = false;
        for (GCHouse h : em.Houses) {
            if (h.v_isActive && h.p_eigenOprit) {
                boolean hasEv = false;
                for (I_Vehicle v : h.c_vehicleAssets) if (v instanceof J_EAEV) { hasEv = true; break; }
                if (hasEv) {
                    anyEv = true;
                    if (!h.f_getV2GActive()) return 0.0;
                }
            }
        }
        return anyEv ? 1.0 : 0.0;
    }
    private static double v2gPublicActive(List<GCPublicCharger> chargers) {
        List<GCPublicCharger> active = activeChargers(chargers);
        if (active.isEmpty()) return 0;
        for (GCPublicCharger c : active) {
            if (c.f_getChargingManagement() == null || !c.f_getChargingManagement().getV2GActive()) return 0.0;
        }
        return 1.0;
    }
    private static double publicChargerActive_pct(List<GCPublicCharger> chargers) {
        int nb = chargers.size();
        if (nb == 0) return 0;
        long active = chargers.stream().filter(c -> c.v_isActive).count();
        return 100.0 * active / nb;
    }
    private static double housePrivateEv_pct(EnergyModel em) {
        List<I_Vehicle> privateParkedCars = new ArrayList<>();
        for (GCHouse h : em.Houses) {
            if (h.v_isActive && h.p_eigenOprit) privateParkedCars.addAll(h.c_vehicleAssets);
        }
        if (privateParkedCars.isEmpty()) return 0;
        long nbPrivateEVs = privateParkedCars.stream().filter(x -> x instanceof J_EAEV).count();
        return 100.0 * nbPrivateEVs / privateParkedCars.size();
    }
    private static double companyVehicleMix_pct(EnergyModel em, OL_VehicleType type, OL_EnergyCarriers fuel) {
        int inFuel = 0, inClass = 0;
        for (GCUtility gc : activeUtilities(em)) {
            for (VehicleScenario.VehicleSlider r : VehicleScenario.companySliders(em, gc)) {
                if (r.type() != type) continue;
                inClass += r.value();
                if (r.fuel() == fuel) inFuel += r.value();
            }
        }
        return inClass > 0 ? 100.0 * inFuel / inClass : 0;
    }
    private static boolean companySmartChargingOn(List<GCUtility> companies) {
        for (GCUtility gc : companies) {
            if (!gc.c_electricVehicles.isEmpty() && gc.f_getCurrentChargingType() != OL_ChargingAttitude.SIMPLE) {
                return true;
            }
        }
        return false;
    }
}
