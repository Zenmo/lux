package energy.lux.uiservices.scenarios.regionscenarioutil;

import static com.anylogic.engine.UtilitiesCollection.findAll;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static com.anylogic.engine.Utilities.traceln;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.energyassets.J_EA;
import energy.lux.engine.energyassets.J_EAConsumption;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.energyassets.J_EAStorageElectric;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementLocalBalancing;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementOff;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementPeakShaving;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementPrice;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.I_CurtailManagement;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.J_CurtailManagementContractCapacity;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementNeighborhood;
import energy.lux.engine.optionlists.OL_ChargingAttitude;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_Sectors;
import energy.lux.uiservices.engineinterfaces.electricity.region.RegionCompanyRooftopPVSlider;
import energy.lux.uiservices.engineinterfaces.electricity.region.RegionHouseholdBatteriesSlider;
import energy.lux.uiservices.engineinterfaces.electricity.region.RegionHouseholdRooftopPVSlider;
import energy.lux.uiservices.engineinterfaces.electricity.region.RegionSolarfarmSlider;
import energy.lux.uiservices.engineinterfaces.flex.RegionEMSRadioButton;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class GCNBHScenarioSetter {

    public static void setGCNBHScenario(GCNeighborhood NBH, GCNBHScenarioSettings scenarioSettings, EnergyModel energyModel) {
        //Remove additional solar fields
        List<J_EAProduction> additionalSolarFields = findAll(NBH.c_productionAssets, x -> x.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC && x.getName().equals(RegionSolarfarmSlider.ADDITIONAL_SOLARFIELD_NAME) && !NBH.existingSolarfarms.contains(x));
        for (J_EAProduction additionalSolarField : additionalSolarFields) {
            additionalSolarField.removeEnergyAsset();
        }

        //Remove additional turbines
        List<J_EA> additionalTurbines = findAll(NBH.c_energyAssets, x -> x.getEAType() == OL_EnergyAssetType.WINDMILL && !NBH.existingWindfarms.contains(x));
        for (J_EA additionalTurbine : additionalTurbines) {
            additionalTurbine.removeEnergyAsset();
        }

        //Companies and households
        //Savings
        f_setSavingsScenario(NBH, scenarioSettings);

        //Heating
        f_setHeatingScenario(NBH, scenarioSettings);

        //Vehicles
        f_setVehiclesCompaniesScenario(NBH, scenarioSettings);
        f_setVehiclesHouseholdsScenario(NBH, scenarioSettings);

        //Rooftop PV
        f_setRooftopSolarScenario(NBH, scenarioSettings);

        //Large scale production
        f_setLargeScaleProductionScenario(NBH, scenarioSettings, energyModel);

        //Flex
        f_setFlexScenario(NBH, scenarioSettings, energyModel);

        //GC capacity
        f_setGridCapacity(NBH, scenarioSettings);
    }

    private static void f_setSavingsScenario(GCNeighborhood NBH, GCNBHScenarioSettings scenarioSettings) {
        if (NBH.f_getHeatingManagement() instanceof J_HeatingManagementNeighborhood heatingManagement) {
            heatingManagement.setHeatSavings_fr(OL_Sectors.SERVICES, combinedHeatSavings_fr(scenarioSettings.heatSavings_services_fr(), scenarioSettings.heatDemandGrowth_services_fr()));
            heatingManagement.setHeatSavings_fr(OL_Sectors.INDUSTRY, combinedHeatSavings_fr(scenarioSettings.heatSavings_industry_fr(), scenarioSettings.heatDemandGrowth_industry_fr()));
            heatingManagement.setHeatSavings_fr(OL_Sectors.AGRICULTURE, scenarioSettings.heatSavings_agriculture_fr());
            heatingManagement.setHeatSavings_fr(OL_Sectors.HOUSEHOLDS, combinedHeatSavings_fr(scenarioSettings.heatSavings_households_fr(), scenarioSettings.heatDemandGrowth_households_fr()));
            heatingManagement.setHybridHeatpumpCOPThreshold(scenarioSettings.hybridHeatPumpCOPThreshold());
        }

        //Elec savings Companies
        J_EAConsumption elecConsumptionCompanyEA = findFirst(NBH.c_consumptionAssets, EA -> EA.getAssetName().equals("default_office_electricity_demand_fr"));
        J_EAConsumption elecConsumptionCompanyCoolingEA = findFirst(NBH.c_consumptionAssets, EA -> EA.getAssetName().equals("default_office_cooling_electricity_demand_fr"));
        setBaseLoadWithCooling(elecConsumptionCompanyEA, elecConsumptionCompanyCoolingEA, 1 - scenarioSettings.electricitySavings_services_fr(), scenarioSettings.electricityCoolingRemaining_services_fr());

        //Elec savings ICT / datacenters
        J_EAConsumption elecConsumptionIctEA = findFirst(NBH.c_consumptionAssets, EA -> EA.getAssetName().equals("default_ict_electricity_demand_fr"));
        if (elecConsumptionIctEA != null) {
            elecConsumptionIctEA.setProfileScaling_fr(1 - scenarioSettings.electricitySavings_ict_fr());
        }

        //Elec savings Industry
        J_EAConsumption elecConsumptionIndustryEA = findFirst(NBH.c_consumptionAssets, EA -> EA.getAssetName().equals("default_industry_other_electricity_demand_fr"));
        if (elecConsumptionIndustryEA != null) {
            elecConsumptionIndustryEA.setProfileScaling_fr(1 - scenarioSettings.electricitySavings_industry_fr());
        }

        //Elec savings Agriculture
        J_EAConsumption elecConsumptionAgricultureEA = findFirst(NBH.c_consumptionAssets, EA -> EA.getAssetName().equals("default_agriculture_electricity_demand_fr"));
        if (elecConsumptionAgricultureEA != null) {
            elecConsumptionAgricultureEA.setProfileScaling_fr(1 - scenarioSettings.electricitySavings_agriculture_fr());
        }

        //Elec savings Houses
        J_EAConsumption elecConsumptionHouseEA = findFirst(NBH.c_consumptionAssets, EA -> EA.getAssetName().equals("default_house_electricity_demand_fr"));
        J_EAConsumption elecConsumptionHouseCoolingEA = findFirst(NBH.c_consumptionAssets, EA -> EA.getAssetName().equals("default_house_cooling_electricity_demand_fr"));
        setBaseLoadWithCooling(elecConsumptionHouseEA, elecConsumptionHouseCoolingEA, 1 - scenarioSettings.electricitySavings_households_fr(), scenarioSettings.electricityCoolingRemaining_households_fr());

        //Mobility savings all Companies
        List<I_Vehicle> all_CompanyVehicles = findAll(NBH.c_vehicleAssets, vehicle -> vehicle.getEAType() == OL_EnergyAssetType.ELECTRIC_VAN || vehicle.getEAType() == OL_EnergyAssetType.PETROLEUM_FUEL_VAN || vehicle.getEAType() == OL_EnergyAssetType.ELECTRIC_TRUCK || vehicle.getEAType() == OL_EnergyAssetType.PETROLEUM_FUEL_TRUCK);
        all_CompanyVehicles.forEach(vehicle -> vehicle.getTripTracker().setDistanceScaling_fr(1 - scenarioSettings.mobilitySavings_companies_fr()));

        //Mobility savings Houses
        List<I_Vehicle> all_Cars = findAll(NBH.c_vehicleAssets, vehicle -> vehicle.getEAType() == OL_EnergyAssetType.ELECTRIC_VEHICLE || vehicle.getEAType() == OL_EnergyAssetType.PETROLEUM_FUEL_VEHICLE);
        all_Cars.forEach(car -> car.getTripTracker().setDistanceScaling_fr(1 - scenarioSettings.mobilitySavings_households_fr()));
    }

    private static double combinedHeatSavings_fr(double heatSavings_fr, double heatDemandGrowth_fr) {
        return 1 - heatDemandGrowth_fr * (1 - heatSavings_fr);
    }

    private static void f_setHeatingScenario(GCNeighborhood NBH, GCNBHScenarioSettings scenarioSettings) {
        if (NBH.f_getHeatingManagement() != null) {
            J_HeatingManagementNeighborhood heatingManagement = (J_HeatingManagementNeighborhood) NBH.f_getHeatingManagement();

            Map<OL_GridConnectionHeatingType, Double> pctMap_households = new HashMap<>();
            pctMap_households.put(OL_GridConnectionHeatingType.GAS_BURNER, scenarioSettings.naturalGasBurner_households_fr() * 100.0);
            pctMap_households.put(OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, scenarioSettings.electricHeatPump_households_fr() * 100.0);
            pctMap_households.put(OL_GridConnectionHeatingType.HYBRID_HEATPUMP, scenarioSettings.hybridHeatPump_households_fr() * 100.0);
            pctMap_households.put(OL_GridConnectionHeatingType.DISTRICTHEAT, scenarioSettings.districtHeating_households_fr() * 100.0);
            pctMap_households.put(OL_GridConnectionHeatingType.LT_DISTRICTHEAT, scenarioSettings.lowTempHeatgrid_households_fr() * 100.0);

            heatingManagement.setHeatingMethodPct(OL_Sectors.HOUSEHOLDS, pctMap_households);

            Map<OL_GridConnectionHeatingType, Double> pctMap_agriculture = new HashMap<>();
            pctMap_agriculture.put(OL_GridConnectionHeatingType.GAS_BURNER, scenarioSettings.naturalGasBurner_agriculture_fr() * 100.0);
            pctMap_agriculture.put(OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, scenarioSettings.electricHeatPump_agriculture_fr() * 100.0);
            pctMap_agriculture.put(OL_GridConnectionHeatingType.HYBRID_HEATPUMP, scenarioSettings.hybridHeatPump_agriculture_fr() * 100.0);
            pctMap_agriculture.put(OL_GridConnectionHeatingType.DISTRICTHEAT, scenarioSettings.districtHeating_agriculture_fr() * 100.0);

            heatingManagement.setHeatingMethodPct(OL_Sectors.AGRICULTURE, pctMap_agriculture);

            Map<OL_GridConnectionHeatingType, Double> pctMap_industry = new HashMap<>();
            pctMap_industry.put(OL_GridConnectionHeatingType.GAS_BURNER, scenarioSettings.naturalGasBurner_industry_fr() * 100.0);
            pctMap_industry.put(OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, scenarioSettings.electricHeatPump_industry_fr() * 100.0);
            pctMap_industry.put(OL_GridConnectionHeatingType.HYBRID_HEATPUMP, scenarioSettings.hybridHeatPump_industry_fr() * 100.0);
            pctMap_industry.put(OL_GridConnectionHeatingType.DISTRICTHEAT, scenarioSettings.districtHeating_industry_fr() * 100.0);
            pctMap_industry.put(OL_GridConnectionHeatingType.HYDROGENBURNER, scenarioSettings.hydrogenConsumptionFractionOfHeatConsumption_industry_fr() * 100.0);

            heatingManagement.setHeatingMethodPct(OL_Sectors.INDUSTRY, pctMap_industry);

            Map<OL_GridConnectionHeatingType, Double> pctMap_services = new HashMap<>();
            pctMap_services.put(OL_GridConnectionHeatingType.GAS_BURNER, scenarioSettings.naturalGasBurner_services_fr() * 100.0);
            pctMap_services.put(OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, scenarioSettings.electricHeatPump_services_fr() * 100.0);
            pctMap_services.put(OL_GridConnectionHeatingType.HYBRID_HEATPUMP, scenarioSettings.hybridHeatPump_services_fr() * 100.0);
            pctMap_services.put(OL_GridConnectionHeatingType.DISTRICTHEAT, scenarioSettings.districtHeating_services_fr() * 100.0);
            pctMap_services.put(OL_GridConnectionHeatingType.LT_DISTRICTHEAT, scenarioSettings.lowTempHeatgrid_services_fr() * 100.0);

            heatingManagement.setHeatingMethodPct(OL_Sectors.SERVICES, pctMap_services);
        }
    }

    private static void f_setVehiclesCompaniesScenario(GCNeighborhood NBH, GCNBHScenarioSettings scenarioSettings) {
        //Get values of scenario
        double pct_electric_van = scenarioSettings.electricVans_companies_pct();
        double pct_hydrogen_van = scenarioSettings.hydrogenVans_companies_pct();
        double pct_fossilFuel_van = scenarioSettings.dieselVans_companies_pct();

        double pct_electric_truck = scenarioSettings.electricTrucks_companies_pct();
        double pct_hydrogen_truck = scenarioSettings.hydrogenTrucks_companies_pct();
        double pct_fossilFuel_truck = scenarioSettings.dieselTrucks_companies_pct();

        List<I_Vehicle> all_EVVans = findAll(NBH.c_vehicleAssets, vehicle -> vehicle.getEAType() == OL_EnergyAssetType.ELECTRIC_VAN);
        List<I_Vehicle> all_HydrogenVans = findAll(NBH.c_vehicleAssets, vehicle -> vehicle.getEAType() == OL_EnergyAssetType.HYDROGEN_VAN);
        List<I_Vehicle> all_DieselVans = findAll(NBH.c_vehicleAssets, vehicle -> vehicle.getEAType() == OL_EnergyAssetType.PETROLEUM_FUEL_VAN);

        List<I_Vehicle> all_EVTrucks = findAll(NBH.c_vehicleAssets, vehicle -> vehicle.getEAType() == OL_EnergyAssetType.ELECTRIC_TRUCK);
        List<I_Vehicle> all_HydrogenTrucks = findAll(NBH.c_vehicleAssets, vehicle -> vehicle.getEAType() == OL_EnergyAssetType.HYDROGEN_TRUCK);
        List<I_Vehicle> all_DieselTrucks = findAll(NBH.c_vehicleAssets, vehicle -> vehicle.getEAType() == OL_EnergyAssetType.PETROLEUM_FUEL_TRUCK);

        double totalNbVans = 0;
        double totalNbTrucks = 0;

        for (I_Vehicle EVVan : all_EVVans) {
            totalNbVans += EVVan.getVehicleScaling_fr();
        }
        for (I_Vehicle HydrogenVan : all_HydrogenVans) {
            totalNbVans += HydrogenVan.getVehicleScaling_fr();
        }
        for (I_Vehicle DieselVan : all_DieselVans) {
            totalNbVans += DieselVan.getVehicleScaling_fr();
        }

        for (I_Vehicle EVTruck : all_EVTrucks) {
            totalNbTrucks += EVTruck.getVehicleScaling_fr();
        }
        for (I_Vehicle HydrogenTruck : all_HydrogenTrucks) {
            totalNbTrucks += HydrogenTruck.getVehicleScaling_fr();
        }
        for (I_Vehicle DieselTruck : all_DieselTrucks) {
            totalNbTrucks += DieselTruck.getVehicleScaling_fr();
        }

        final double finalTotalNbVans = totalNbVans;
        final double finalTotalNbTrucks = totalNbTrucks;
        if (totalNbVans < 0 || totalNbTrucks < 0) {
            traceln("totalNbVans %s", totalNbVans);
            traceln("totalNbTrucks %s", totalNbTrucks);
        }

        //Adjust the vehicle scaling accordingly
        all_EVVans.forEach(van -> van.setVehicleScaling((finalTotalNbVans * pct_electric_van / 100.0) / all_EVVans.size()));
        all_HydrogenVans.forEach(van -> van.setVehicleScaling((finalTotalNbVans * pct_hydrogen_van / 100.0) / all_HydrogenVans.size()));
        all_DieselVans.forEach(van -> van.setVehicleScaling((finalTotalNbVans * pct_fossilFuel_van / 100.0) / all_DieselVans.size()));

        all_EVTrucks.forEach(truck -> truck.setVehicleScaling((finalTotalNbTrucks * pct_electric_truck / 100.0) / all_EVTrucks.size()));
        all_HydrogenTrucks.forEach(truck -> truck.setVehicleScaling((finalTotalNbTrucks * pct_hydrogen_truck / 100.0) / all_HydrogenTrucks.size()));
        all_DieselTrucks.forEach(truck -> truck.setVehicleScaling((finalTotalNbTrucks * pct_fossilFuel_truck / 100.0) / all_DieselTrucks.size()));
    }

    private static void f_setVehiclesHouseholdsScenario(GCNeighborhood NBH, GCNBHScenarioSettings scenarioSettings) {
        //Get value of scenario
        double pct_electric = scenarioSettings.electricCars_households_pct();
        double pct_fossilFuel = 100 - scenarioSettings.electricCars_households_pct();

        //f_removeV2GStorageCapacity(NBH);

        List<I_Vehicle> all_EVCars = findAll(NBH.c_vehicleAssets, vehicle -> vehicle.getEAType() == OL_EnergyAssetType.ELECTRIC_VEHICLE);
        List<I_Vehicle> all_DieselCars = findAll(NBH.c_vehicleAssets, vehicle -> vehicle.getEAType() == OL_EnergyAssetType.PETROLEUM_FUEL_VEHICLE);

        double totalNbCars = 0;

        for (int i = 0; i < all_EVCars.size(); i++) {
            totalNbCars += all_EVCars.get(i).getVehicleScaling_fr();
            totalNbCars += all_DieselCars.get(i).getVehicleScaling_fr();
        }
        final double finalTotalNbCars = totalNbCars;

        all_EVCars.forEach(car -> car.setVehicleScaling((finalTotalNbCars * pct_electric / 100.0) / all_EVCars.size()));
        all_DieselCars.forEach(car -> car.setVehicleScaling((finalTotalNbCars * pct_fossilFuel / 100.0) / all_DieselCars.size()));

        //f_addV2GStorageCapacity(NBH);
    }

    private static void f_setRooftopSolarScenario(GCNeighborhood NBH, GCNBHScenarioSettings scenarioSettings) {
        //Find the correct production asset (houses)
        J_EAProduction PV_EA_households = findFirst(NBH.c_productionAssets, EA -> EA.getName().equals(RegionHouseholdRooftopPVSlider.HOUSEHOLD_PV_NAME));

        //Set the capacity of the asset (houses)
        PV_EA_households.setCapacityElectric_kW(scenarioSettings.rooftopPV_households_kW(), NBH);

        //Find the correct production asset (companies)
        J_EAProduction PV_EA_companies = findFirst(NBH.c_productionAssets, EA -> EA.getName().equals(RegionCompanyRooftopPVSlider.COMPANY_PV_NAME));

        //Set the capacity of the asset (companies)
        PV_EA_companies.setCapacityElectric_kW(scenarioSettings.rooftopPV_companies_kW(), NBH);
    }

    private static void f_setLargeScaleProductionScenario(GCNeighborhood NBH, GCNBHScenarioSettings scenarioSettings, EnergyModel energyModel) {
        //Create additional solar field if required by scenario
        if (scenarioSettings.solarOnLandPower_kW() > 0) {
            J_EAProduction additionalSolarField = new J_EAProduction(NBH, OL_EnergyAssetType.PHOTOVOLTAIC, RegionSolarfarmSlider.ADDITIONAL_SOLARFIELD_NAME, OL_EnergyCarriers.ELECTRICITY, scenarioSettings.solarOnLandPower_kW(), energyModel.p_timeParameters, energyModel.pp_PVProduction35DegSouth_fr);
        }

        //Create additional windmill with power required by scenario
        if (scenarioSettings.windPower_kW() > 0) {
            J_EAProduction windturbine = new J_EAProduction(NBH, OL_EnergyAssetType.WINDMILL, "Windmill onshore", OL_EnergyCarriers.ELECTRICITY, scenarioSettings.windPower_kW(), energyModel.p_timeParameters, energyModel.pp_windProduction_fr);
        }
    }

    private static void f_setFlexScenario(GCNeighborhood NBH, GCNBHScenarioSettings scenarioSettings, EnergyModel energyModel) {
        RegionEMSRadioButton.f_setDefaultEMS(energyModel, NBH);

        //Curtailment
        if (scenarioSettings.curtailment()) {
            NBH.f_setExternalAssetManagement(new J_CurtailManagementContractCapacity(NBH, energyModel.p_timeParameters));
        } else {
            NBH.f_removeExternalAssetManagement(I_CurtailManagement.class);
        }

        //Grid battery
        J_EAStorageElectric GridBattery = (J_EAStorageElectric) findFirst(NBH.c_storageAssets, EA -> EA instanceof J_EAStorageElectric);

        //Set storage capacity
        double storageCapacity_kWh = scenarioSettings.gridBatteryCapacity_kWh() + scenarioSettings.totalHouseholdBatteryCapacity_kWh();
        GridBattery.setStorageCapacity_kWh(storageCapacity_kWh, NBH);

        //Calculate capacity electric based on storage capacity and avg ratio
        double capacityElectric_kW = storageCapacity_kWh / energyModel.avgc_data.avgRatioBatteryCapacity_v_Power();
        GridBattery.setCapacityElectric_kW(capacityElectric_kW);

        //Set households with battery
        NBH.householdsWithBattery_pct = RegionHouseholdBatteriesSlider.householdsWithBattery_pct(energyModel, NBH, scenarioSettings.totalHouseholdBatteryCapacity_kWh());

        //Set battery management mode
        switch (scenarioSettings.gridBatteryOperationMode()) {
            case OFF:
                NBH.f_setExternalAssetManagement(new J_BatteryManagementOff(NBH, energyModel.p_timeParameters));
                break;
            case PEAK_SHAVING:
                NBH.f_setExternalAssetManagement(new J_BatteryManagementPeakShaving(NBH, energyModel.p_timeParameters));
                break;
            case PRICE:
                NBH.f_setExternalAssetManagement(new J_BatteryManagementPrice(NBH, energyModel.p_timeParameters));
                break;
            case LOCAL_BALANCING:
                NBH.f_setExternalAssetManagement(new J_BatteryManagementLocalBalancing(NBH, energyModel.p_timeParameters));
                break;
            default:
                throw new RuntimeException("Not yet able to choose battery algorithm: " + scenarioSettings.gridBatteryOperationMode());
        }

        //Charging
        OL_ChargingAttitude vehicleChargeMode = scenarioSettings.chargingAttitude();
        //boolean V2GActive = scenarioSettings.V2GActive();
        //c_currentChargeMode.put(NBH, new Pair<>(vehicleChargeMode, V2GActive));
        //AVGC_data.p_avgCarsAvailableV2G_fr = scenarioSettings.avgCarsAvailableForV2G_fr();
        //AVGC_data.p_avgV2GBatteryAvailability_fr = scenarioSettings.avgV2GBatteryCapacityAvailable_fr();

        NBH.f_addChargingManagement(vehicleChargeMode);

        //if (V2GActive && vehicleChargeMode != OL_ChargingAttitude.SIMPLE) {
        //    f_addV2GStorageCapacity(NBH);
        //}

        if (scenarioSettings.hasLocalBalanceEMS()) {
            RegionEMSRadioButton.f_setLocalBalanceEMS(energyModel, NBH);
        }
    }

    private static void f_setGridCapacity(GCNeighborhood NBH, GCNBHScenarioSettings scenarioSettings) {
        //Delivery
        double contractedDeliveryCapacity_kW = scenarioSettings.gridCapacityDelivery_kW();

        //Feedin
        double contractedFeedinCapacity_kW = scenarioSettings.gridCapacityFeedIn_kW();

        //Physical
        double physicalCapacity_kW = Math.max(contractedFeedinCapacity_kW, contractedDeliveryCapacity_kW);

        NBH.v_liveConnectionMetaData.setCapacities_kW(contractedDeliveryCapacity_kW, contractedFeedinCapacity_kW, physicalCapacity_kW);

        //Visual delivery
        //J_Neighborhood nbh = findFirst(c_neighborhoods.values(), gznbh -> gznbh.getGCNeighborhood() == NBH);
        //nbh.setGridCapacityDelivery_kW_visual(scenarioSettings.gridCapacityDelivery_kW_visual());
    }

    /**
     * A sector's base load next to its cooling asset (AnyLogic Drechtsteden_RES, J_CoolingDemand.splitGrowth). The
     * sector total follows the ETM ({@code totalRemaining_fr}); cooling follows the ETM cooling growth, and the rest
     * takes what is left: share x cooling + (1 - share) x rest = total, with share the cooling share of today's demand.
     * Without a cooling asset, or without a cooling growth (NaN), the whole sector scales with the total.
     */
    private static void setBaseLoadWithCooling(J_EAConsumption baseLoad, J_EAConsumption cooling, double totalRemaining_fr, double coolingRemaining_fr) {
        if (baseLoad == null) {
            return;
        }
        double base_kWh = baseLoad.getBaseConsumption_kWh();
        double cooling_kWh = cooling != null ? cooling.getBaseConsumption_kWh() : 0.0;
        if (cooling_kWh <= 0 || base_kWh <= 0 || Double.isNaN(coolingRemaining_fr)) {
            baseLoad.setProfileScaling_fr(totalRemaining_fr);
            if (cooling != null) {
                cooling.setProfileScaling_fr(totalRemaining_fr);
            }
            return;
        }
        double coolingShare_fr = cooling_kWh / (cooling_kWh + base_kWh);
        double restRemaining_fr = Math.max(0.0, (totalRemaining_fr - coolingShare_fr * coolingRemaining_fr) / (1 - coolingShare_fr));
        baseLoad.setProfileScaling_fr(restRemaining_fr);
        cooling.setProfileScaling_fr(coolingRemaining_fr);
    }

    //V2G
    //private static void f_removeV2GStorageCapacity(GCNeighborhood NBH) {
    //}

    //private static void f_addV2GStorageCapacity(GCNeighborhood NBH) {
    //}
}
