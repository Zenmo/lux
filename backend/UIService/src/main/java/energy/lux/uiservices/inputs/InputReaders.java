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

    /// Electricity
    private static double productionCapacity_kW(GCEnergyProduction gc, OL_EnergyAssetType type) {
        double sum = 0;
        for (J_EAProduction ea : gc.c_productionAssets) {
            if (ea.getEAType() == type) {
                sum += ea.getCapacityElectric_kW();
            }
        }
        return sum;
    }
    private static double curtailmentActive(List<? extends GridConnection> gcs) {
        for (GridConnection gc : gcs) {
            if (!gc.f_isAssetManagementActive(I_CurtailManagement.class)) return 0.0;
        }
        return 1.0;
    }
    private static double demandSavings_pct(List<? extends GridConnection> gcs) {
        double totalBase_kWh = 0, totalSaved_kWh = 0;
        for (GridConnection gc : gcs) {
            if (!gc.v_isActive) continue;
            for (J_EAProfile p : gc.c_profileAssets) {
                if (p.getAssetFlowCategory() == OL_AssetFlowCategories.fixedConsumptionElectric_kW) {
                    double base = p.getBaseConsumption_kWh();
                    totalBase_kWh += base;
                    totalSaved_kWh += (1 - p.getProfileScaling_fr()) * base;
                }
            }
        }
        return totalBase_kWh > 0 ? totalSaved_kWh / totalBase_kWh * 100 : 0;
    }
    // Household
    private static double housePV_pct(List<GCHouse> houses) {
        int nb = houses.size();
        if (nb == 0) return 0;
        int withPV = (int) houses.stream()
                .filter(x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW)).count();
        return 100.0 * withPV / nb;
    }
    private static double houseBattery_pct(List<GCHouse> houses) {
        int withPV = (int) houses.stream()
                .filter(x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW)).count();
        if (withPV == 0) return 0;
        int withBattery = (int) houses.stream()
                .filter(x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW) && x.p_batteryAsset != null).count();
        return 100.0 * withBattery / withPV;
    }
    private static double houseCooking_pct(List<GCHouse> houses) {
        int nb = houses.size();
        if (nb == 0) return 0;
        long electric = houses.stream().filter(h -> h.p_cookingMethod == OL_HouseholdCookingMethod.ELECTRIC).count();
        return 100.0 * electric / nb;
    }
    private static double houseAircoPct(List<GCHouse> houses) {
        int nb = houses.size();
        if (nb == 0) return 0;
        long withAirco = houses.stream().filter(x -> x.p_airco != null).count();
        return 100.0 * withAirco / nb;
    }
    // Company
    private static double companyPV_pct(EnergyModel em, List<GCUtility> companies) {
        Pair<Double, Double> pair = SliderEffects.getPVSystemPercentage(em, new ArrayList<GridConnection>(companies));
        return pair.getSecond() > 0 ? 100.0 * pair.getFirst() / pair.getSecond() : 0;
    }

    /// Heat
    private static double heatSavingsPct(List<? extends GridConnection> gcs) {
        double totalBase_kWh = 0, totalSaved_kWh = 0;
        for (GridConnection gc : gcs) {
            if (!gc.v_isActive) continue;
            for (J_EAProfile p : gc.c_profileAssets) {
                if (p.getEnergyCarrier() == OL_EnergyCarriers.HEAT && !(p instanceof J_EAProduction)) {
                    double base = p.getBaseConsumption_kWh();
                    totalBase_kWh += base;
                    totalSaved_kWh += (1 - p.getProfileScaling_fr()) * base;
                }
            }
        }
        return totalBase_kWh > 0 ? totalSaved_kWh / totalBase_kWh * 100 : 0;
    }
    // Household
    private static double houseHeatingType_pct(List<GCHouse> houses, OL_GridConnectionHeatingType type) {
        int totalHeating = 0, ofType = 0;
        for (GCHouse h : houses) {
            if (h.v_isActive && h.f_getCurrentHeatingType() != OL_GridConnectionHeatingType.NONE) {
                totalHeating++;
                if (h.f_getCurrentHeatingType() == type) ofType++;
            }
        }
        return totalHeating == 0 ? 0 : 100.0 * ofType / totalHeating;
    }
    private static double houseInsulation_pct(List<GCHouse> houses) {
        long nbNonA = houses.stream().filter(x -> x.p_insulationLabel != OL_GridConnectionInsulationLabel.A).count();
        if (nbNonA == 0) return 0;
        long improved = houses.stream().filter(x -> x.p_insulationLabel != OL_GridConnectionInsulationLabel.A
                && x.p_BuildingThermalAsset.getLossScalingFactor_fr() < 1).count();
        return 100.0 * improved / nbNonA;
    }
    private static double housePtPct(List<GCHouse> houses) {
        int nb = houses.size();
        if (nb == 0) return 0;
        long withPT = houses.stream()
                .filter(x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.ptProductionHeat_kW)).count();
        return 100.0 * withPT / nb;
    }
    // Company
    private static double companyHeatingTypePct(List<GCUtility> companies, OL_GridConnectionHeatingType type) {
        int totalHeating = 0, ofType = 0;
        for (GCUtility c : companies) {
            if (c.v_isActive && c.f_getCurrentHeatingType() != OL_GridConnectionHeatingType.NONE) {
                totalHeating++;
                if (c.f_getCurrentHeatingType() == type) ofType++;
            }
        }
        return totalHeating == 0 ? 0 : 100.0 * ofType / totalHeating;
    }

    /// Mobility
    private static double transportSavings_pct(List<? extends GridConnection> gcs) {
        double sum = 0;
        int n = 0;
        for (GridConnection gc : gcs) {
            if (!gc.v_isActive) continue;
            for (var tt : gc.c_tripTrackers) {
                sum += (1 - tt.getDistanceScaling_fr()) * 100;
                n++;
            }
        }
        return n > 0 ? sum / n : 0;
    }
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
