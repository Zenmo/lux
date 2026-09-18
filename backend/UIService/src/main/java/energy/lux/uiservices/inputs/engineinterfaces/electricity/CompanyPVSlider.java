package energy.lux.uiservices.inputs.engineinterfaces.electricity;

import com.anylogic.engine.Pair;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.J_ProfilePointer;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_PVOrientation;
import java.util.ArrayList;
import java.util.List;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static java.lang.Math.max;
import static java.lang.Math.min;

public class CompanyPVSlider {
    // Reader
    public static double companyPV_pct(EnergyModel em, List<? extends GridConnection> companies) {
        Pair<Double, Double> pair = getPVSystemPercentage(em, companies);
        return pair.getSecond() > 0 ? 100.0 * pair.getFirst() / pair.getSecond() : 0;
    }

    private static Pair<Double, Double> getPVSystemPercentage(EnergyModel em, List<? extends GridConnection> gcList) {
        double installedPV_kWp = 0.0;
        double PVPotential_kWp = 0.0;
        double averageEffectivePV_kWppm2 = em.avgc_data.avgRatioRoofPotentialPV() * em.avgc_data.avgPVPower_kWpm2();
        for (GridConnection gc : gcList) {
            double gcInstalledPV_kWp = 0.0;
            if (gc.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW)) {
                for (J_EAProduction j_ea : gc.c_productionAssets) {
                    if (j_ea.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC) {
                        gcInstalledPV_kWp += j_ea.getCapacityElectric_kW();
                    }
                }
            }
            installedPV_kWp += gcInstalledPV_kWp;
            PVPotential_kWp += max(gcInstalledPV_kWp, max(0.1, gc.p_roofSurfaceArea_m2 * averageEffectivePV_kWppm2));
        }
        return new Pair<Double, Double>(installedPV_kWp, PVPotential_kWp);
    }

    // Effect
    public static void setPVSystemCompanies(
            EnergyModel em,
            double target_pct,
            List<? extends GridConnection> gcList,
            List<GCUtility> orderedPVSystemsCompanies
    ) {
        List<GCUtility> activeGCs = new ArrayList<>(orderedPVSystemsCompanies
            .stream()
            .filter(x -> x.v_isActive)
            .filter(gcList::contains)
            .toList()
        );
        Pair<Double, Double> pair = getPVSystemPercentage(em, new ArrayList<GridConnection>(activeGCs));
        double remaining_kWp = target_pct / 100 * pair.getSecond() - pair.getFirst();
        double averageEffectivePV_kWppm2 = em.avgc_data.avgRatioRoofPotentialPV() * em.avgc_data.avgPVPower_kWpm2();
        if (remaining_kWp > 0) {
            // add more PV
            for (GridConnection company : new ArrayList<>(activeGCs)) {
                double remainingPotential_kWp = min(
                        remaining_kWp,
                        company.p_roofSurfaceArea_m2 * averageEffectivePV_kWppm2 - company.v_liveAssetsMetaData.totalInstalledPVPower_kW
                );
                if (remainingPotential_kWp > 0) {
                    remaining_kWp -= remainingPotential_kWp;
                    addPVSystem(em, company, remainingPotential_kWp, orderedPVSystemsCompanies);
                }
                if (remaining_kWp <= 0) {
                    return;
                }
            }
        } else {
            // remove pv
            for (GCUtility company : new ArrayList<>(activeGCs)) {
                if (company.v_liveAssetsMetaData.activeAssetFlows.contains(
                        OL_AssetFlowCategories.pvProductionElectric_kW
                )) {
                    remaining_kWp += company.v_liveAssetsMetaData.totalInstalledPVPower_kW;
                    removePVSystem(em, company, orderedPVSystemsCompanies);
                    double PVAtStartup_kWp = em.c_scenarioMap_Current.get(company.p_uid).getCurrentPV_kW();
                    if (PVAtStartup_kWp != 0) {
                        addPVSystem(em, company, PVAtStartup_kWp, orderedPVSystemsCompanies);
                        remaining_kWp -= PVAtStartup_kWp;
                    }
                }
                if (remaining_kWp >= 0) {
                    // removed slightly too much pv
                    addPVSystem(em, company, remaining_kWp, orderedPVSystemsCompanies);
                    return;
                }
            }
        }
    }

    private static void addPVSystem(
            EnergyModel em,
            GridConnection gc,
            double capacity_kWp,
            List<GCUtility> orderedPVSystemsCompanies
    ) {
        J_EAProduction pvAsset = findFirst(gc.c_productionAssets, p -> p.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC);
        if (pvAsset != null) {
            capacity_kWp += pvAsset.getCapacityElectric_kW();
            pvAsset.setCapacityElectric_kW(capacity_kWp, gc);
        } else {
            J_ProfilePointer profilePointer =
                    getPVTProfilePointer(em, gc.v_liveAssetsMetaData.PVOrientation, gc.p_gridConnectionID);
            new J_EAProduction(
                    gc,
                    OL_EnergyAssetType.PHOTOVOLTAIC,
                    "Rooftop PV",
                    OL_EnergyCarriers.ELECTRICITY,
                    capacity_kWp,
                    em.p_timeParameters,
                    profilePointer
            );
        }
        if (gc instanceof GCUtility) {
            orderedPVSystemsCompanies.remove(gc);
            orderedPVSystemsCompanies.add(0, (GCUtility) gc);
        } else {
            throw new RuntimeException("Unknown GridConnection type passed to addPVSystem.");
        }
    }

    private static void removePVSystem(EnergyModel em, GridConnection gc, List<GCUtility> orderedPVSystemsCompanies) {
        J_EAProduction pvAsset = findFirst(gc.c_productionAssets, p -> p.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC);
        if (pvAsset != null) {
            pvAsset.removeEnergyAsset();
            if (gc instanceof GCUtility) {
                orderedPVSystemsCompanies.remove(gc);
                orderedPVSystemsCompanies.add(0, (GCUtility) gc);
            }
        }
    }

    static J_ProfilePointer getPVTProfilePointer(
            EnergyModel em,
            OL_PVOrientation pvtOrientation,
            String gridConnectionID
    ) {
        J_ProfilePointer profilePointer = null;

        switch (pvtOrientation) {
            case EASTWEST:
                profilePointer = em.pp_PVProduction15DegEastWest_fr;
                break;
            case SOUTH:
                profilePointer = em.pp_PVProduction35DegSouth_fr;
                break;
            case CUSTOM:
                profilePointer = em.f_findProfile("GC: " + gridConnectionID + " custom pv profile");
                if (profilePointer == null) {
                    throw new RuntimeException("Can't find custom profile pointer for GC with custom orientation.");
                }
                break;
        }

        return profilePointer;
    }
}
