package energy.lux.uiservices.inputs.engineinterfaces.electricity;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.J_ProfilePointer;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_PVOrientation;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static java.lang.Math.max;
import static java.lang.Math.min;

public class CompanyPVSlider {

    private static final double MIN_INSTALLABLE_PV_kWp = 0.25; // About the size of a single panel

    // Reader
    /**
     The company PV percentage slider differs from the household PV slider. Different companies have different 'weights'
     The slider is the amount of installed kWp as a percentage of the 'potential'.
     */
    public static double companiesPV_pct(EnergyModel em, List<? extends GridConnection> companies) {
        PVCapacity pvCapacity = getCompanyPVCapacity(em, companies);
        return pvCapacity.PVPotential_kWp > 0 ? 100.0 * pvCapacity.installedPV_kWp / pvCapacity.PVPotential_kWp : 0;
    }

    // RangeReader
    public static double[] companiesPVRange_pct(EnergyModel em, List<? extends GridConnection> companies) {
        double initialInstalledPv_kWp = 0;
        for (GridConnection company : companies) {
            if (em.c_scenarioMap_Current.get(company.p_uid) != null) {
                initialInstalledPv_kWp += pvAtStartup_kWp(company);
            }
        }
        PVCapacity pvCapacity = getCompanyPVCapacity(em, companies);
        double min = 0;
        if (pvCapacity.PVPotential_kWp > 0) {
            min = initialInstalledPv_kWp / pvCapacity.PVPotential_kWp * 100;
        }
        double max = max(100, companiesPV_pct(em, companies));
        return new double[] {min, max};
    }

    // Effect
    public static void setCompaniesPV_pct(
            EnergyModel em,
            double target_pct,
            List<? extends GridConnection> gcList
    ) {
        List<GCUtility> activeGCs = new ArrayList<>(getOrderedCollection(em)
            .stream()
            .filter(x -> x.v_isActive)
            .filter(gcList::contains)
            .toList()
        );
        PVCapacity totalPvCapacity = getCompanyPVCapacity(em, new ArrayList<>(activeGCs));
        double remaining_kWp = target_pct / 100 * totalPvCapacity.PVPotential_kWp - totalPvCapacity.installedPV_kWp;
        if (remaining_kWp > 0) {
            // add more PV
            for (GridConnection company : new ArrayList<>(activeGCs)) {
                PVCapacity companyPvCapacity = getCompanyPVCapacity(em, Collections.singletonList(company));
                double remainingPotential_kWp = min(
                        remaining_kWp,
                        companyPvCapacity.PVPotential_kWp - companyPvCapacity.installedPV_kWp
                );
                if (remainingPotential_kWp > MIN_INSTALLABLE_PV_kWp) {
                    remaining_kWp -= remainingPotential_kWp;
                    setCompanyPV_kWp(em, companyPvCapacity.installedPV_kWp + remainingPotential_kWp, company);
                }
                if (remaining_kWp <= MIN_INSTALLABLE_PV_kWp) {
                    return;
                }
            }
            // Log a warning here?
        } else {
            double toRemove_kWp = -remaining_kWp;
            // remove pv
            for (GCUtility company : new ArrayList<>(activeGCs)) {
                double installedPv_kWp = companyPV_kWp(company);
                if (installedPv_kWp > 0) {
                    double removedPv_kWp = min(toRemove_kWp, max(0, installedPv_kWp - pvAtStartup_kWp(company)));
                    toRemove_kWp -= removedPv_kWp;
                    setCompanyPV_kWp(em,installedPv_kWp - removedPv_kWp, company);
                }
                if (toRemove_kWp <= MIN_INSTALLABLE_PV_kWp) {
                    return;
                }
            }
            // Log a warning here?
        }
    }

    // Reader
    public static double companyPV_kWp(GridConnection gc) {
        return gc.v_liveAssetsMetaData.totalInstalledPVPower_kW != null ? gc.v_liveAssetsMetaData.totalInstalledPVPower_kW : 0.0;
    }

    // RangeReader
    public static double[] companyPVRange_kWp(EnergyModel em, GridConnection gc) {
        double min = pvAtStartup_kWp(gc);
        double max = em.avgc_data.avgRatioRoofPotentialPV() * gc.p_roofSurfaceArea_m2 * em.avgc_data.avgPVPower_kWpm2();
        if (max <= min) {
            max = min + 1000;
        }
        return new double[] {min, max};
    }

    // Effect
    public static void setCompanyPV_kWp(EnergyModel em, double capacity_kWp, GridConnection gc) {
        if (capacity_kWp < 0) {
            throw new RuntimeException("Tried to assign negative PV capacity to grid connection: " + gc.p_gridConnectionID);
        }
        J_EAProduction ea = pvAsset(gc);
        if (ea == null && capacity_kWp == 0) {
            // nothing to do, return so ordering remains the same
            return;
        }
        else if (ea == null && capacity_kWp > 0) {
            // create a new asset
            J_ProfilePointer profilePointer = profilePointerFor(em, gc);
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
        else if (ea != null && capacity_kWp == 0) {
            // remove the asset
            ea.removeEnergyAsset();
        }
        else {
            // change the capacity of the existing asset
            ea.setCapacityElectric_kW(capacity_kWp, gc);
        }
        updateOrdering(em, gc);
    }

    // Helper methods
    private static List<GCUtility> getOrderedCollection(EnergyModel em) {
        return em.orderedCollections.orderedPVCompanies;
    }
    private static void updateOrdering(EnergyModel em, GridConnection gc) {
        List<GCUtility> orderedPVSystemsCompanies = getOrderedCollection(em);
        orderedPVSystemsCompanies.remove(gc);
        orderedPVSystemsCompanies.add(0, (GCUtility) gc);
    }

    private static J_EAProduction pvAsset(GridConnection gc) {
        return findFirst(gc.c_productionAssets, p -> p.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC);
    }

    private static double pvAtStartup_kWp(GridConnection gc) {
        return gc.v_liveAssetsMetaData.initialPV_kW;
    }

    private static J_ProfilePointer profilePointerFor(EnergyModel em, GridConnection gc) {
        return getPVProfilePointer(em, gc.v_liveAssetsMetaData.PVOrientation, gc.p_gridConnectionID);
    }

    static J_ProfilePointer getPVProfilePointer(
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

    /**
     * This helper method calculates the installed PV and the PV potential in kWp.
     */
    private static PVCapacity getCompanyPVCapacity(EnergyModel em, List<? extends GridConnection> gcList) {
        double installedPV_kWp = 0.0;
        double PVPotential_kWp = 0.0;
        double averageEffectivePV_kWppm2 = em.avgc_data.avgRatioRoofPotentialPV() * em.avgc_data.avgPVPower_kWpm2();
        for (GridConnection gc : gcList) {
            double gcInstalledPV_kWp = companyPV_kWp(gc);
            installedPV_kWp += gcInstalledPV_kWp;
            PVPotential_kWp += max(pvAtStartup_kWp(gc), gc.p_roofSurfaceArea_m2 * averageEffectivePV_kWppm2);
        }
        return new PVCapacity(installedPV_kWp, PVPotential_kWp);
    }

    private record PVCapacity(double installedPV_kWp, double PVPotential_kWp) { }
}
