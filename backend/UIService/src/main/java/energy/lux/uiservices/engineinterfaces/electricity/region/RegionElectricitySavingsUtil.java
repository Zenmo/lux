package energy.lux.uiservices.engineinterfaces.electricity.region;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAConsumption;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.optionlists.OL_Sectors;
import java.util.List;
import java.util.Set;

public class RegionElectricitySavingsUtil {
    public static double electricitySavings_pct(OL_Sectors sector, List<GCNeighborhood> neighborhoods) {
        Set<String> assetNames = electricityDemandAssetNames(sector);
        double totalBaseElec_kWh = 0;
        double totalSavedElec_kWh = 0;
        for (GCNeighborhood NBH : neighborhoods) {
            for (J_EAConsumption elecConsumptionEA : NBH.c_consumptionAssets) {
                if (assetNames.contains(elecConsumptionEA.getAssetName())) {
                    double base_kWh = elecConsumptionEA.getBaseConsumption_kWh();
                    totalBaseElec_kWh += base_kWh;
                    totalSavedElec_kWh += base_kWh * (1 - elecConsumptionEA.getProfileScaling_fr());
                }
            }
        }
        return totalBaseElec_kWh > 0 ? totalSavedElec_kWh / totalBaseElec_kWh * 100.0 : 0;
    }

    public static void setElectricitySavings_pct(EnergyModel em, OL_Sectors sector, double sliderValue_pct, List<GCNeighborhood> neighborhoods) {
        Set<String> assetNames = electricityDemandAssetNames(sector);
        for (GCNeighborhood NBH : neighborhoods) {
            for (J_EAConsumption elecConsumptionEA : NBH.c_consumptionAssets) {
                if (assetNames.contains(elecConsumptionEA.getAssetName())) {
                    elecConsumptionEA.setProfileScaling_fr(1 - sliderValue_pct / 100.0);
                }
            }
        }
    }

    /** The sector's base-load assets; households and services include their cooling asset. */
    private static Set<String> electricityDemandAssetNames(OL_Sectors sector) {
        return switch (sector) {
            case HOUSEHOLDS -> Set.of("default_house_electricity_demand_fr", "default_house_cooling_electricity_demand_fr");
            case SERVICES -> Set.of("default_office_electricity_demand_fr", "default_office_cooling_electricity_demand_fr");
            case INDUSTRY -> Set.of("default_industry_other_electricity_demand_fr");
            case AGRICULTURE -> Set.of("default_agriculture_electricity_demand_fr");
            default -> throw new IllegalArgumentException("No electricity demand profile for sector: " + sector);
        };
    }
}
