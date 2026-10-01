package energy.lux.uiservices.engineinterfaces.electricity;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.J_ProfilePointer;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_PVOrientation;
import java.util.List;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

public class CompanyPVUtil {
    // Reader
    public static double companyPV_kWp(GridConnection gc) {
        return gc.v_liveAssetsMetaData.totalInstalledPVPower_kW != null ? gc.v_liveAssetsMetaData.totalInstalledPVPower_kW : 0.0;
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
    public static List<GCUtility> getOrderedCollection(EnergyModel em) {
        return em.orderedCollections.orderedPVCompanies;
    }

    public static double pvAtStartup_kWp(GridConnection gc) {
        return gc.v_liveAssetsMetaData.initialPV_kW;
    }

    private static void updateOrdering(EnergyModel em, GridConnection gc) {
        List<GCUtility> orderedPVSystemsCompanies = getOrderedCollection(em);
        orderedPVSystemsCompanies.remove(gc);
        orderedPVSystemsCompanies.add(0, (GCUtility) gc);
    }

    private static J_EAProduction pvAsset(GridConnection gc) {
        return findFirst(gc.c_productionAssets, p -> p.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC);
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
}
