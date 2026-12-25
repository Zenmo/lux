package energy.lux.engine.managementclasses.assetmanagements.heatingmanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.*;
import java.util.*;

/**
 * HeatingManagementNeighborhood
 */
public class HeatingManagementNeighborhood implements I_HeatingManagement {

    private boolean isInitialized = false;
    private GridConnection gc;
    private TimeParameters timeParameters;
    private List<OL_GridConnectionHeatingType> validHeatingTypes = Arrays.asList(
            OL_GridConnectionHeatingType.CUSTOM
    );
    private OL_GridConnectionHeatingType currentHeatingType;

    private EAConversionGasBurner gasBurner;
    private EAConversionHeatPump heatPump;
    private EAConversionHeatDeliverySet heatDeliverySet;
    private EAConversionHydrogenBurner hydrogenBurner;
    private EAConversionHeatPump lowTemperatureHeatGridHeatPump;

    private HeatingPreferences heatingPreferences = null; // Not needed for neighbourhoods

    private Map<OL_Sectors, Map<OL_GridConnectionHeatingType, I_ProfileAsset>> heatDemandProfiles = Map.of(
            OL_Sectors.HOUSEHOLDS, new HashMap<>(),
            OL_Sectors.SERVICES, new HashMap<>(),
            OL_Sectors.INDUSTRY, new HashMap<>(),
            OL_Sectors.AGRICULTURE, new HashMap<>()
    );
    private double thresholdCoefficientOfPerformanceHybridHeatpump = 3.5;

    private Map<OL_Sectors, Double> heatSavings_fr = new HashMap<>(Map.of(
            OL_Sectors.HOUSEHOLDS,  0.0,
            OL_Sectors.SERVICES,    0.0,
            OL_Sectors.INDUSTRY,    0.0,
            OL_Sectors.AGRICULTURE, 0.0
    ));

    private static final Map<OL_Sectors, List<OL_GridConnectionHeatingType>> SPACE_HEATING_TYPES = Map.of(
            OL_Sectors.HOUSEHOLDS, List.of(
                    OL_GridConnectionHeatingType.GAS_BURNER,
                    OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP,
                    OL_GridConnectionHeatingType.HYBRID_HEATPUMP,
                    OL_GridConnectionHeatingType.DISTRICTHEAT,
                    OL_GridConnectionHeatingType.LT_DISTRICTHEAT),
            OL_Sectors.SERVICES, List.of(
                    OL_GridConnectionHeatingType.GAS_BURNER,
                    OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP,
                    OL_GridConnectionHeatingType.HYBRID_HEATPUMP,
                    OL_GridConnectionHeatingType.DISTRICTHEAT,
                    OL_GridConnectionHeatingType.LT_DISTRICTHEAT),
            OL_Sectors.INDUSTRY, List.of(
                    OL_GridConnectionHeatingType.GAS_BURNER,
                    OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP,
                    OL_GridConnectionHeatingType.HYBRID_HEATPUMP,
                    OL_GridConnectionHeatingType.DISTRICTHEAT,
                    OL_GridConnectionHeatingType.HYDROGENBURNER),
            OL_Sectors.AGRICULTURE, List.of(
                    OL_GridConnectionHeatingType.GAS_BURNER,
                    OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP,
                    OL_GridConnectionHeatingType.HYBRID_HEATPUMP,
                    OL_GridConnectionHeatingType.DISTRICTHEAT)
    );

    //Specific Rapid run KPI's
    double totalHouseholdElectricityForHeatingConsumption_kWh = 0;
    double totalHouseholdMethaneForHeatingConsumption_kWh = 0;
    double totalHouseholdDistrictHeatingImport_kWh = 0;
    double totalAgricultureEnergyForHeating_kWh = 0;
    double totalIndustryEnergyForHeating_kWh = 0;
    double totalServicesEnergyForHeating_kWh = 0;

    /**
     * Default constructor
     */
    public HeatingManagementNeighborhood() {

    }

    public HeatingManagementNeighborhood( GridConnection gc, TimeParameters timeParameters, OL_GridConnectionHeatingType heatingType ) {
        this.gc = gc;
        this.timeParameters = timeParameters;
        this.currentHeatingType = heatingType;
    }

    public void manageHeating(TimeVariables timeVariables) {
        if (!isInitialized) {
            initializeAssets();
        }

        //Division of the power demand //{Gasburner power request, HP power request, DH power request, Hydrogenburner power request}
        double powerDemandDivision_kW[] = this.dividePowerDemandHeatingAssets();

        //Split the power fractions (powerDemandDivision[] = {Gasburner power request, HP power request, DH power request}
        if(gasBurner.getOutputCapacity_kW() != 0){
            double powerFractionGasBurner = powerDemandDivision_kW[0] / gasBurner.getOutputCapacity_kW();
            //Gas burner control (always assigned to primary heating asset)
            gc.updateFlexAssetFlows(gasBurner, powerFractionGasBurner, timeVariables);
        }
        if(heatPump.getOutputCapacity_kW() != 0){
            double powerFractionHeatpump  = powerDemandDivision_kW[1] / heatPump.getOutputCapacity_kW();
            //Heatpump control (always assigned to secondary heating asset)
            gc.updateFlexAssetFlows(heatPump, powerFractionHeatpump, timeVariables);

        }
        if(heatDeliverySet.getOutputCapacity_kW() != 0){
            double powerFractionHeatDeliverySet = powerDemandDivision_kW[2] / heatDeliverySet.getOutputCapacity_kW();
            //Heat delivery set control (always assigned to tertiary heating asset)
            gc.updateFlexAssetFlows(heatDeliverySet, powerFractionHeatDeliverySet, timeVariables);
        }
        if(hydrogenBurner.getOutputCapacity_kW() != 0){
            double powerFractionHydrogenBurner = powerDemandDivision_kW[3] / hydrogenBurner.getOutputCapacity_kW();
            //Hydrogen burner(always assigned to quaternary heating asset)
            gc.updateFlexAssetFlows(hydrogenBurner, powerFractionHydrogenBurner, timeVariables);
        }
        if(lowTemperatureHeatGridHeatPump.getOutputCapacity_kW() != 0){
            double powerFractionLowTemperatureHeatGrid = powerDemandDivision_kW[4] / lowTemperatureHeatGridHeatPump.getOutputCapacity_kW();
            //Hydrogen burner(always assigned to quaternary heating asset)
            gc.updateFlexAssetFlows(lowTemperatureHeatGridHeatPump, powerFractionLowTemperatureHeatGrid, timeVariables);
        }
    }

    private double[] dividePowerDemandHeatingAssets() {

        //Gasburners
        double gasBurnerPowerDemandHouses_kW      = getCurrentHeatDemand_kW(OL_Sectors.HOUSEHOLDS,  OL_GridConnectionHeatingType.GAS_BURNER);
        double gasBurnerPowerDemandAgriculture_kW = getCurrentHeatDemand_kW(OL_Sectors.AGRICULTURE, OL_GridConnectionHeatingType.GAS_BURNER);
        double gasBurnerPowerDemandIndustry_kW    = getCurrentHeatDemand_kW(OL_Sectors.INDUSTRY,    OL_GridConnectionHeatingType.GAS_BURNER);
        double gasBurnerPowerDemandServices_kW    = getCurrentHeatDemand_kW(OL_Sectors.SERVICES,    OL_GridConnectionHeatingType.GAS_BURNER);

        double gasBurnerPowerDemand_kW 		= gasBurnerPowerDemandHouses_kW +
                gasBurnerPowerDemandAgriculture_kW +
                gasBurnerPowerDemandIndustry_kW +
                gasBurnerPowerDemandServices_kW;

        //Electric heat pumps
        double electricHeatpumpPowerDemandHouses_kW      = getCurrentHeatDemand_kW(OL_Sectors.HOUSEHOLDS,  OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP);
        double electricHeatpumpPowerDemandAgriculture_kW = getCurrentHeatDemand_kW(OL_Sectors.AGRICULTURE, OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP);
        double electricHeatpumpPowerDemandIndustry_kW    = getCurrentHeatDemand_kW(OL_Sectors.INDUSTRY,    OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP);
        double electricHeatpumpPowerDemandServices_kW    = getCurrentHeatDemand_kW(OL_Sectors.SERVICES,    OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP);

        double electricHeatpumpPowerDemand_kW      = electricHeatpumpPowerDemandHouses_kW +
                electricHeatpumpPowerDemandAgriculture_kW +
                electricHeatpumpPowerDemandIndustry_kW +
                electricHeatpumpPowerDemandServices_kW;

        //Hybrid heat pumps
        double hybridHeatpumpPowerDemandHouses_kW      = getCurrentHeatDemand_kW(OL_Sectors.HOUSEHOLDS,  OL_GridConnectionHeatingType.HYBRID_HEATPUMP);
        double hybridHeatpumpPowerDemandAgriculture_kW = getCurrentHeatDemand_kW(OL_Sectors.AGRICULTURE, OL_GridConnectionHeatingType.HYBRID_HEATPUMP);
        double hybridHeatpumpPowerDemandIndustry_kW    = getCurrentHeatDemand_kW(OL_Sectors.INDUSTRY,    OL_GridConnectionHeatingType.HYBRID_HEATPUMP);
        double hybridHeatpumpPowerDemandServices_kW    = getCurrentHeatDemand_kW(OL_Sectors.SERVICES,    OL_GridConnectionHeatingType.HYBRID_HEATPUMP);

        double hybridHeatpumpPowerDemand_kW      = hybridHeatpumpPowerDemandHouses_kW +
                hybridHeatpumpPowerDemandAgriculture_kW +
                hybridHeatpumpPowerDemandIndustry_kW +
                hybridHeatpumpPowerDemandServices_kW;


        //District heating
        double districtHeatingPowerDemandHouses_kW      = getCurrentHeatDemand_kW(OL_Sectors.HOUSEHOLDS,  OL_GridConnectionHeatingType.DISTRICTHEAT);
        double districtHeatingPowerDemandAgriculture_kW = getCurrentHeatDemand_kW(OL_Sectors.AGRICULTURE, OL_GridConnectionHeatingType.DISTRICTHEAT);
        double districtHeatingPowerDemandIndustry_kW    = getCurrentHeatDemand_kW(OL_Sectors.INDUSTRY,    OL_GridConnectionHeatingType.DISTRICTHEAT);
        double districtHeatingPowerDemandServices_kW    = getCurrentHeatDemand_kW(OL_Sectors.SERVICES,    OL_GridConnectionHeatingType.DISTRICTHEAT);

        double districtHeatingPowerDemand_kW      = districtHeatingPowerDemandHouses_kW +
                districtHeatingPowerDemandAgriculture_kW +
                districtHeatingPowerDemandIndustry_kW +
                districtHeatingPowerDemandServices_kW;

        //Hydrogen burner
        double hydrogenBurnerPowerDemand_kW	= getCurrentHeatDemand_kW(OL_Sectors.INDUSTRY, OL_GridConnectionHeatingType.HYDROGENBURNER);

        //Low temp heat grid
        double lowTemperatureHeatgridPowerDemandHouses_kW   = getCurrentHeatDemand_kW(OL_Sectors.HOUSEHOLDS, OL_GridConnectionHeatingType.LT_DISTRICTHEAT);
        double lowTemperatureHeatgridPowerDemandServices_kW = getCurrentHeatDemand_kW(OL_Sectors.SERVICES,   OL_GridConnectionHeatingType.LT_DISTRICTHEAT);

        double lowTemperatureHeatgridPowerDemand_kW      = lowTemperatureHeatgridPowerDemandHouses_kW +
                lowTemperatureHeatgridPowerDemandServices_kW;



        ////Create asset power demand division array based on COP
        //Initialize power demand division array
        double powerDemandDivision_kW[] = {0, 0, 0, 0, 0}; // {Gasburner power request, HP power request, DH power request, Hydrogenburner power request, lowTemperatureHeatgridPowerDemand}

        //Get the current Heatpump COP
        double heatpumpCoefficientOfPerformance = heatPump.getCoefficientOfPerformance();
        boolean hybridHeatpumpInGasBurnerMode = heatpumpCoefficientOfPerformance < thresholdCoefficientOfPerformanceHybridHeatpump;

        //Assign power demand division to right indexes
        powerDemandDivision_kW[0] = gasBurnerPowerDemand_kW  + (hybridHeatpumpInGasBurnerMode ? hybridHeatpumpPowerDemand_kW : 0); //Gasburner
        powerDemandDivision_kW[1] = electricHeatpumpPowerDemand_kW + (hybridHeatpumpInGasBurnerMode ? 0 : hybridHeatpumpPowerDemand_kW); //Heatpump
        powerDemandDivision_kW[2] = districtHeatingPowerDemand_kW; //Districtheating
        powerDemandDivision_kW[3] = hydrogenBurnerPowerDemand_kW;  //Hydrogenburner
        powerDemandDivision_kW[4] = lowTemperatureHeatgridPowerDemand_kW; //lowTemperatureHeatgrid


        ////Rapid run KPI storing
        if(gc.energyModel.isRapidRun) {

            //Gas burner and heatpump energy consumption
            if ( hybridHeatpumpInGasBurnerMode ) { // switch to gasburner when HP COP is below treshold
                totalHouseholdElectricityForHeatingConsumption_kWh += (electricHeatpumpPowerDemandHouses_kW/heatpumpCoefficientOfPerformance) * timeParameters.getTimeStep_h();
                totalHouseholdMethaneForHeatingConsumption_kWh += ((gasBurnerPowerDemandHouses_kW + hybridHeatpumpPowerDemandHouses_kW) / gasBurner.getEta_r()) * timeParameters.getTimeStep_h();

                totalAgricultureEnergyForHeating_kWh += ((electricHeatpumpPowerDemandAgriculture_kW/heatpumpCoefficientOfPerformance) + ((gasBurnerPowerDemandAgriculture_kW + hybridHeatpumpPowerDemandAgriculture_kW) / gasBurner.getEta_r())) * timeParameters.getTimeStep_h();
                totalIndustryEnergyForHeating_kWh += ((electricHeatpumpPowerDemandIndustry_kW/heatpumpCoefficientOfPerformance) + ((gasBurnerPowerDemandIndustry_kW + hybridHeatpumpPowerDemandIndustry_kW) / gasBurner.getEta_r())) * timeParameters.getTimeStep_h();
                totalServicesEnergyForHeating_kWh += ((electricHeatpumpPowerDemandServices_kW/heatpumpCoefficientOfPerformance) + ((gasBurnerPowerDemandServices_kW + hybridHeatpumpPowerDemandServices_kW) / gasBurner.getEta_r())) * timeParameters.getTimeStep_h();
            }
            else{
                totalHouseholdElectricityForHeatingConsumption_kWh += ((electricHeatpumpPowerDemandHouses_kW + hybridHeatpumpPowerDemandHouses_kW)/heatpumpCoefficientOfPerformance) * timeParameters.getTimeStep_h();
                totalHouseholdMethaneForHeatingConsumption_kWh += (gasBurnerPowerDemandHouses_kW / gasBurner.getEta_r()) * timeParameters.getTimeStep_h();

                totalAgricultureEnergyForHeating_kWh += (((electricHeatpumpPowerDemandAgriculture_kW + hybridHeatpumpPowerDemandAgriculture_kW)/heatpumpCoefficientOfPerformance) + (gasBurnerPowerDemandAgriculture_kW / gasBurner.getEta_r())) * timeParameters.getTimeStep_h();
                totalIndustryEnergyForHeating_kWh += (((electricHeatpumpPowerDemandIndustry_kW + hybridHeatpumpPowerDemandIndustry_kW)/heatpumpCoefficientOfPerformance) + (gasBurnerPowerDemandIndustry_kW / gasBurner.getEta_r())) * timeParameters.getTimeStep_h();
                totalServicesEnergyForHeating_kWh += (((electricHeatpumpPowerDemandServices_kW + hybridHeatpumpPowerDemandServices_kW)/heatpumpCoefficientOfPerformance) + (gasBurnerPowerDemandServices_kW / gasBurner.getEta_r())) * timeParameters.getTimeStep_h();
            }

            //District heating
            totalHouseholdDistrictHeatingImport_kWh += (districtHeatingPowerDemandHouses_kW/heatDeliverySet.getEta_r()) * timeParameters.getTimeStep_h();
            totalAgricultureEnergyForHeating_kWh += (districtHeatingPowerDemandAgriculture_kW/heatDeliverySet.getEta_r()) * timeParameters.getTimeStep_h();
            totalIndustryEnergyForHeating_kWh += (districtHeatingPowerDemandIndustry_kW/heatDeliverySet.getEta_r()) * timeParameters.getTimeStep_h();
            totalServicesEnergyForHeating_kWh += (districtHeatingPowerDemandServices_kW/heatDeliverySet.getEta_r()) * timeParameters.getTimeStep_h();

            //Hydrogen
            totalIndustryEnergyForHeating_kWh += (hydrogenBurnerPowerDemand_kW/hydrogenBurner.getEta_r()) * timeParameters.getTimeStep_h();

            //Low temp heatgrid
            double householdLowTemperatureHeatpumpElectricityPower_kW = lowTemperatureHeatgridPowerDemandHouses_kW/lowTemperatureHeatGridHeatPump.getCoefficientOfPerformance();
            totalHouseholdElectricityForHeatingConsumption_kWh += householdLowTemperatureHeatpumpElectricityPower_kW * timeParameters.getTimeStep_h();
            totalServicesEnergyForHeating_kWh += lowTemperatureHeatgridPowerDemandServices_kW * timeParameters.getTimeStep_h();
            totalHouseholdDistrictHeatingImport_kWh += (lowTemperatureHeatgridPowerDemandHouses_kW - householdLowTemperatureHeatpumpElectricityPower_kW) * timeParameters.getTimeStep_h();
        }

        return powerDemandDivision_kW; //{Gasburner power request, HP power request, DH power request, Hydrogenburner power request, lowTemperatureHeatgridPowerDemand};
    }

    private double getCurrentHeatDemand_kW(OL_Sectors sector, OL_GridConnectionHeatingType type) {
        return max(0, heatDemandProfiles.get(sector).get(type).getLastFlows().get(OL_EnergyCarriers.HEAT));
    }

    public void initializeAssets() {
        if (!validHeatingTypes.contains(this.currentHeatingType)) {
            throw new RuntimeException(this.getClass() + " does not support heating type: " + this.currentHeatingType);
        }
        if (gc.heatBuffer != null) {
            throw new RuntimeException(this.getClass() + " does not support heat buffers.");
        }
        if (gc.buildingThermalAsset != null) {
            throw new RuntimeException(this.getClass() + " does not support a building asset.");
        }
        if (gc.heatingAssets.size() != 5) {
            throw new RuntimeException(this.getClass() + " requires exactly 5 heating assets");
        }
        if (heatDemandProfiles.size() != 4) {
            throw new RuntimeException(this.getClass() + " requires exactly 4 heating profiles");
        }

        gasBurner = null;
        heatPump = null;
        lowTemperatureHeatGridHeatPump = null;
        heatDeliverySet = null;
        hydrogenBurner = null;

        for (EA heatingAsset : gc.heatingAssets) {
            if (heatingAsset instanceof EAConversionGasBurner) {
                if (gasBurner != null) {
                    throw new RuntimeException(this.getClass() + " does not support two gasburners");
                }
                gasBurner = (EAConversionGasBurner)heatingAsset;
            }
            else if (heatingAsset instanceof EAConversionHeatPump) {
                if (((EAConversionHeatPump)heatingAsset).getAmbientTemperatureType() == OL_AmbientTempType.AMBIENT_AIR) {
                    if (heatPump != null) {
                        throw new RuntimeException(this.getClass() + " does not support two ambient air heatpumps");
                    }
                    heatPump = (EAConversionHeatPump)heatingAsset;
                }
                else if (((EAConversionHeatPump)heatingAsset).getAmbientTemperatureType() == OL_AmbientTempType.HEAT_GRID) {
                    if (lowTemperatureHeatGridHeatPump != null) {
                        throw new RuntimeException(this.getClass() + " does not support two heat grid heatpumps");
                    }
                    lowTemperatureHeatGridHeatPump = (EAConversionHeatPump)heatingAsset;
                }
                else {
                    throw new RuntimeException(this.getClass() + " does not support heatpumps with ambient type: " + ((EAConversionHeatPump)heatingAsset).getAmbientTemperatureType());
                }
            }
            else if (heatingAsset instanceof EAConversionHeatDeliverySet) {
                if (heatDeliverySet != null) {
                    throw new RuntimeException(this.getClass() + " does not support two heat delivery sets");
                }
                heatDeliverySet = (EAConversionHeatDeliverySet)heatingAsset;
            }
            else if (heatingAsset instanceof EAConversionHydrogenBurner) {
                if (hydrogenBurner != null) {
                    throw new RuntimeException(this.getClass() + " does not support two hydrogenburners");
                }
                hydrogenBurner = (EAConversionHydrogenBurner)heatingAsset;
            }
            else {
                throw new RuntimeException(this.getClass() + " does not support heating assets of type: " + heatingAsset.getClass());
            }
        }
        isInitialized = true;
    }

    public void notInitialized() {
        this.isInitialized = false;
    }

    public List<OL_GridConnectionHeatingType> getValidHeatingTypes() {
        return this.validHeatingTypes;
    }

    public OL_GridConnectionHeatingType getCurrentHeatingType() {
        return this.currentHeatingType;
    }

    public List<OL_GridConnectionHeatingType> getHeatAssetTypes(OL_Sectors sector) {
        return new ArrayList<>(SPACE_HEATING_TYPES.get(sector));
    }

    public double getHybridHeatpumpCoefficientOfPerformanceThreshold() {
        return this.thresholdCoefficientOfPerformanceHybridHeatpump;
    }

    public void setHybridHeatpumpCoefficientOfPerformanceThreshold(double coefficientOfPerformanceThreshold) {
        this.thresholdCoefficientOfPerformanceHybridHeatpump = coefficientOfPerformanceThreshold;
    }

    // =========================================================
    // Helpers — raw values as stored in heatDemandProfiles
    // =========================================================
    private double getProfileScaling_fr(OL_Sectors sector, OL_GridConnectionHeatingType type) {
        Map<OL_GridConnectionHeatingType, I_ProfileAsset> sectorMap = heatDemandProfiles.get(sector);
        if (sectorMap == null) {
            throw new IllegalStateException("No heat demand profiles found for sector: " + sector);
        }
        I_ProfileAsset asset = sectorMap.get(type);
        if (asset == null) {
            throw new IllegalStateException("No heat demand profile found for sector " + sector + ", type " + type);
        }
        return asset.getProfileScaling_fr();
    }

    private void setProfileScaling_fr(OL_Sectors sector, OL_GridConnectionHeatingType type, double value) {
        Map<OL_GridConnectionHeatingType, I_ProfileAsset> sectorMap = heatDemandProfiles.get(sector);
        if (sectorMap == null) {
            throw new IllegalStateException("No heat demand profiles found for sector: " + sector);
        }
        I_ProfileAsset asset = sectorMap.get(type);
        if (asset == null) {
            throw new IllegalStateException("No heat demand profile found for sector " + sector + ", type " + type);
        }
        asset.setProfileScaling_fr(value);
    }

    //The demand pool over which the space-heating technologies are split.
    private double getSpaceHeatingPool(OL_Sectors sector) {
        return 1 - getHeatSavings_fr(sector);
    }

    //Current space-heating shares of a sector, expressed as percentages of its pool.
    private Map<OL_GridConnectionHeatingType, Double> captureHeatingMethodPercentage(OL_Sectors sector) {
        Map<OL_GridConnectionHeatingType, Double> percentageMap = new HashMap<>();
        for (OL_GridConnectionHeatingType type : getHeatAssetTypes(sector)) {
            percentageMap.put(type, getHeatingMethodShare_fr(sector, type) * 100);
        }
        return percentageMap;
    }


    // ---------------------------------------------------------
    // Generic sector accessors
    // ---------------------------------------------------------
    public double getHeatSavings_fr(OL_Sectors sector) {
        Double savings = heatSavings_fr.get(sector);
        if (savings == null) {
            throw new IllegalStateException("Unknown sector: " + sector);
        }
        return savings;
    }

    public double getHeatingMethodShare_fr(OL_Sectors sector, OL_GridConnectionHeatingType type) {
        double spaceHeatingPool = getSpaceHeatingPool(sector);
        return spaceHeatingPool > 0 ? getProfileScaling_fr(sector, type) / spaceHeatingPool : 0;
    }

    public void setHeatingMethodPercentage(OL_Sectors sector, Map<OL_GridConnectionHeatingType, Double> percentageMap) {
        double spaceHeatingPool = getSpaceHeatingPool(sector);
        for (OL_GridConnectionHeatingType type : getHeatAssetTypes(sector)) {
            Double percentage = percentageMap.get(type);
            if (percentage == null) {
                throw new IllegalArgumentException("Missing percentage for sector " + sector + ", type " + type);
            }
            setProfileScaling_fr(sector, type, spaceHeatingPool * percentage / 100);
        }
    }

    public void setHeatSavings_fr(OL_Sectors sector, double newSavings_fr) {
        if (newSavings_fr >= 1) {
            throw new RuntimeException("Can not save (over) 100%!!");
        }

        // Capture the shares of the OLD pool before anything moves
        Map<OL_GridConnectionHeatingType, Double> percentageMap = captureHeatingMethodPercentage(sector);

        heatSavings_fr.put(sector, newSavings_fr);

        setHeatingMethodPercentage(sector, percentageMap);
    }


    //Get/add profiles
    public void addHeatDemandProfile(OL_Sectors sector, OL_GridConnectionHeatingType heatingType, I_ProfileAsset profile) {
        heatDemandProfiles.get(sector).put(heatingType, profile);
    }

    public void setHeatingPreferences(HeatingPreferences heatingPreferences) {
        this.heatingPreferences = heatingPreferences;
    }

    //Heating preferences
    public HeatingPreferences getHeatingPreferences() {
        return this.heatingPreferences;
    }

    public I_ProfileAsset getHeatDemandProfile(OL_Sectors sector, OL_GridConnectionHeatingType heatingType) {
        return heatDemandProfiles.get(sector).get(heatingType);
    }


    //Get parentagent
    public Agent getParentAgent() {
        return this.gc;
    }

    //Specific KPI getters
    public double getTotalHouseholdElectricityForHeatingConsumption_kWh() {
        return totalHouseholdElectricityForHeatingConsumption_kWh;
    }
    public double getTotalHouseholdMethaneForHeatingConsumption_kWh() {
        return totalHouseholdMethaneForHeatingConsumption_kWh;
    }
    public double getTotalHouseholdDistrictHeatingImport_kWh() {
        return totalHouseholdDistrictHeatingImport_kWh;
    }
    public double getTotalAgricultureEnergyForHeating_kWh() {
        return totalAgricultureEnergyForHeating_kWh;
    }
    public double getTotalIndustryEnergyForHeating_kWh() {
        return totalIndustryEnergyForHeating_kWh;
    }
    public double getTotalServicesEnergyForHeating_kWh() {
        return totalServicesEnergyForHeating_kWh;
    }


    //Store and reset states
    public void storeStatesAndReset() {
        totalHouseholdElectricityForHeatingConsumption_kWh = 0;
        totalHouseholdMethaneForHeatingConsumption_kWh = 0;
        totalHouseholdDistrictHeatingImport_kWh = 0;
        totalAgricultureEnergyForHeating_kWh = 0;
        totalIndustryEnergyForHeating_kWh = 0;
        totalServicesEnergyForHeating_kWh = 0;
    }
    public void restoreStates() {
        //Nothing to restore
    }

    @Override
    public String toString() {
        return super.toString();
    }
}
