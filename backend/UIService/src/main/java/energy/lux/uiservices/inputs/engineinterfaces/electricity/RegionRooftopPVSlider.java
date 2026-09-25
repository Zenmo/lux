package energy.lux.uiservices.inputs.engineinterfaces.electricity;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gridconnections.GCNeighborhood;
import java.util.List;
import java.util.function.ToDoubleFunction;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

public class RegionRooftopPVSlider {
    public static final String HOUSEHOLD_PV_NAME = "Household PV";
    public static final String COMPANY_PV_NAME = "large scale rooftop PV";

    public static double householdRooftopPV_pct(List<GCNeighborhood> neighborhoods) {
        return rooftopPV_pct(neighborhoods, HOUSEHOLD_PV_NAME, nbh -> nbh.rooftopPVPotentialHouseholds_kW);
    }

    public static double companyRooftopPV_pct(List<GCNeighborhood> neighborhoods) {
        return rooftopPV_pct(neighborhoods, COMPANY_PV_NAME, nbh -> nbh.rooftopPVPotentialCompanies_kW);
    }

    public static void setHouseholdRooftopPV_pct(EnergyModel em, double sliderValue_pct, List<GCNeighborhood> neighborhoods) {
        setRooftopPV_pct(sliderValue_pct, neighborhoods, HOUSEHOLD_PV_NAME, nbh -> nbh.rooftopPVPotentialHouseholds_kW);
    }

    public static void setCompanyRooftopPV_pct(EnergyModel em, double sliderValue_pct, List<GCNeighborhood> neighborhoods) {
        setRooftopPV_pct(sliderValue_pct, neighborhoods, COMPANY_PV_NAME, nbh -> nbh.rooftopPVPotentialCompanies_kW);
    }

    private static double rooftopPV_pct(List<GCNeighborhood> neighborhoods, String assetName, ToDoubleFunction<GCNeighborhood> potential_kW) {
        double totalPotential_kW = 0;
        double totalInstalled_kW = 0;
        for (GCNeighborhood NBH : neighborhoods) {
            totalPotential_kW += potential_kW.applyAsDouble(NBH);
            totalInstalled_kW += findRooftopPV(NBH, assetName).getCapacityElectric_kW();
        }
        return totalInstalled_kW / totalPotential_kW * 100.0;
    }

    private static void setRooftopPV_pct(double sliderValue_pct, List<GCNeighborhood> neighborhoods, String assetName, ToDoubleFunction<GCNeighborhood> potential_kW) {
        for (GCNeighborhood NBH : neighborhoods) {
            J_EAProduction PV_EA = findRooftopPV(NBH, assetName);
            PV_EA.setCapacityElectric_kW(potential_kW.applyAsDouble(NBH) * sliderValue_pct / 100.0, NBH);
        }
    }

    private static J_EAProduction findRooftopPV(GCNeighborhood NBH, String assetName) {
        J_EAProduction PV_EA = findFirst(NBH.c_productionAssets, EA -> EA.getName().equals(assetName));
        if (PV_EA == null) {
            throw new IllegalStateException("No production asset '" + assetName + "' in neighborhood " + NBH.p_gridConnectionID);
        }
        return PV_EA;
    }
}
