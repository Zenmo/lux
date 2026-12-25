package energy.lux.uiservices.engineinterfaces.heat.region.heatingtype;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.HeatingManagementNeighborhood;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_Sectors;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import static com.anylogic.engine.Utilities.traceln;
import static java.lang.Math.max;

public class RegionHeatingTypeUtil {
    private static final List<OL_GridConnectionHeatingType> HEATING_TYPES_BUILDINGS = List.of(OL_GridConnectionHeatingType.GAS_BURNER, OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, OL_GridConnectionHeatingType.HYBRID_HEATPUMP, OL_GridConnectionHeatingType.DISTRICTHEAT, OL_GridConnectionHeatingType.LT_DISTRICTHEAT);
    private static final List<OL_GridConnectionHeatingType> HEATING_TYPES_INDUSTRY = List.of(OL_GridConnectionHeatingType.GAS_BURNER, OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, OL_GridConnectionHeatingType.HYBRID_HEATPUMP, OL_GridConnectionHeatingType.DISTRICTHEAT, OL_GridConnectionHeatingType.HYDROGENBURNER);
    private static final List<OL_GridConnectionHeatingType> HEATING_TYPES_AGRICULTURE = List.of(OL_GridConnectionHeatingType.GAS_BURNER, OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, OL_GridConnectionHeatingType.HYBRID_HEATPUMP, OL_GridConnectionHeatingType.DISTRICTHEAT);

    public static List<OL_GridConnectionHeatingType> heatingTypes(OL_Sectors sector) {
        return switch (sector) {
            case HOUSEHOLDS, SERVICES -> HEATING_TYPES_BUILDINGS;
            case INDUSTRY -> HEATING_TYPES_INDUSTRY;
            case AGRICULTURE -> HEATING_TYPES_AGRICULTURE;
            default -> throw new IllegalArgumentException("No heating type sliders for sector: " + sector);
        };
    }

    public static double heatingType_pct(OL_Sectors sector, OL_GridConnectionHeatingType heatingType, List<GCNeighborhood> neighborhoods) {
        double totalShare = 0;
        int totalConnections = 0;
        for (GCNeighborhood NBH : neighborhoods) {
            if (NBH.getHeatingManagement() instanceof HeatingManagementNeighborhood heatingManagement) {
                int nbConnections = nbConnections(NBH, sector);
                totalShare += heatingManagement.getHeatingMethodShare_fr(sector, heatingType) * nbConnections;
                totalConnections += nbConnections;
            }
        }
        return totalShare / totalConnections * 100.0;
    }

    public static void setHeatingType_pct(EnergyModel em, OL_Sectors sector, OL_GridConnectionHeatingType heatingType, double sliderValue_pct, List<GCNeighborhood> neighborhoods) {
        List<OL_GridConnectionHeatingType> heatingTypes = heatingTypes(sector);
        int sliderIndex = heatingTypes.indexOf(heatingType);

        double[] pctArray = new double[heatingTypes.size()];
        for (int i = 0; i < pctArray.length; i++) {
            pctArray[i] = i == sliderIndex ? sliderValue_pct : heatingType_pct(sector, heatingTypes.get(i), neighborhoods);
        }
        double pctExcess = Arrays.stream(pctArray).sum() - 100;
        for (int i = 0; i < pctArray.length; i++) {
            if (i != sliderIndex) {
                pctArray[i] = max(0, pctArray[i] - pctExcess);
                pctExcess = Arrays.stream(pctArray).sum() - 100;
            }
        }
        if (pctExcess != 0) {
            traceln("Sliders don't add up to 100%!");
        }

        Map<OL_GridConnectionHeatingType, Double> pctMap = new HashMap<>();
        for (int i = 0; i < pctArray.length; i++) {
            pctMap.put(heatingTypes.get(i), pctArray[i]);
        }

        for (GCNeighborhood NBH : neighborhoods) {
            if (NBH.getHeatingManagement() instanceof HeatingManagementNeighborhood heatingManagement) {
                heatingManagement.setHeatingMethodPercentage(sector, pctMap);
            }
        }
    }

    private static int nbConnections(GCNeighborhood NBH, OL_Sectors sector) {
        return switch (sector) {
            case HOUSEHOLDS -> NBH.numberOfHouseholds;
            case SERVICES -> NBH.numberOfServices;
            case INDUSTRY -> NBH.numberOfIndustry;
            case AGRICULTURE -> NBH.numberOfAgriculture;
            default -> throw new IllegalArgumentException("No number of connections for sector: " + sector);
        };
    }
}
