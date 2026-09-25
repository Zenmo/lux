package energy.lux.uiservices.inputs.engineinterfaces.electricity;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAConsumption;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.optionlists.OL_Sectors;
import java.util.List;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

public class RegionElectricitySavingsSlider {
    public static double electricitySavings_pct(OL_Sectors sector, List<GCNeighborhood> neighborhoods) {
        String profileName = electricityDemandProfileName(sector);
        double totalBaseElec_kWh = 0;
        double totalSavedElec_kWh = 0;
        for (GCNeighborhood NBH : neighborhoods) {
            J_EAConsumption elecConsumptionEA = findFirst(NBH.c_consumptionAssets, EA -> EA.getAssetName().equals(profileName));
            if (elecConsumptionEA != null) {
                double base_kWh = elecConsumptionEA.getBaseConsumption_kWh();
                totalBaseElec_kWh += base_kWh;
                totalSavedElec_kWh += base_kWh * (1 - elecConsumptionEA.getProfileScaling_fr());
            }
        }
        return totalBaseElec_kWh > 0 ? totalSavedElec_kWh / totalBaseElec_kWh * 100.0 : 0;
    }

    public static void setElectricitySavings_pct(EnergyModel em, OL_Sectors sector, double sliderValue_pct, List<GCNeighborhood> neighborhoods) {
        String profileName = electricityDemandProfileName(sector);
        for (GCNeighborhood NBH : neighborhoods) {
            J_EAConsumption elecConsumptionEA = findFirst(NBH.c_consumptionAssets, EA -> EA.getAssetName().equals(profileName));
            if (elecConsumptionEA != null) {
                elecConsumptionEA.setProfileScaling_fr(1 - sliderValue_pct / 100.0);
            }
        }
    }

    private static String electricityDemandProfileName(OL_Sectors sector) {
        return switch (sector) {
            case HOUSEHOLDS -> "default_house_electricity_demand_fr";
            case SERVICES -> "default_office_electricity_demand_fr";
            case INDUSTRY -> "default_industry_other_electricity_demand_fr";
            case AGRICULTURE -> "default_agriculture_electricity_demand_fr";
            default -> throw new IllegalArgumentException("No electricity demand profile for sector: " + sector);
        };
    }
}
