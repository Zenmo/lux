package energy.lux.loader.gridconnectionbuilders;

import java.util.*;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.dataclasses.AverageGCData;
import energy.lux.engine.gis.GISObject;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.BatteryManagementSelfConsumption;
import energy.lux.engine.managementclasses.assetmanagements.flexprofilemanagements.FlexProfileManagementDefault;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.HeatingManagementNeighborhood;
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.DoubleCompare;
import energy.lux.engine.utils.NullUtil;
import energy.lux.engine.activitytrackers.ActivityTrackerTrips;
import energy.lux.loader.EnergyAssetCreator;
import energy.lux.loader.GISBuilder;
import energy.lux.loader.SliderGCBuilder;
import energy.lux.loader.datarecords.GCNeighbourhoodData;
import energy.lux.loader.datarecords.SolarfarmData;
import energy.lux.loader.datarecords.WindfarmData;

import static com.anylogic.engine.Utilities.traceln;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static com.anylogic.engine.UtilitiesCollection.sum;

public class GCNeighbourhoodBuilder {

	public GCNeighbourhoodBuilder() {
	}

	public void f_createGCNeighbourhoods(List<GCNeighbourhoodData> gcNeighbourhoodDataList, EnergyAssetCreator energyAssetCreator, GISBuilder gisBuilder, AverageGCData avgcData, EnergyModel energyModel) {
		//Check if there are gcnbh, else there might be a heatnode created for nothing.
		if (gcNeighbourhoodDataList.isEmpty()) {
			return;
		}
		//All GCNBH should get a parentnode heat. Get it, if it does not exist yet, create a default one.
		String parentNodeHeatID = getDefaultHeatGridNodeID(energyAssetCreator, energyModel);

		for (GCNeighbourhoodData nbhData : gcNeighbourhoodDataList) {

			//Create GCNBH
			GCNeighborhood GCNBH = energyModel.addNeighborhood();
			GCNBH.energyModel = energyModel;
			GCNBH.onCreate();

			GCNBH.gridConnectionID = nbhData.neighbourhoodcode();
			GCNBH.annotation = nbhData.neighbourhoodname();
			GCNBH.numberOfHouseholds =nbhData.nbOfHouseholds();
			GCNBH.numberOfAgriculture = nbhData.nbOfCompanyLocationsA();
			GCNBH.numberOfIndustry = nbhData.nbOfCompanyLocationsBF();
			GCNBH.numberOfServices = nbhData.nbOfCompanyLocationsGI() + nbhData.nbOfCompanyLocationsHJ() + nbhData.nbOfCompanyLocationsKL() + nbhData.nbOfCompanyLocationsMN() + nbhData.nbOfCompanyLocationsOQ() + nbhData.nbOfCompanyLocationsRU();
			GCNBH.numberOfCompaniesTotal = GCNBH.numberOfAgriculture + GCNBH.numberOfIndustry + GCNBH.numberOfServices;
			GCNBH.municipalityCode = nbhData.municipalityCode();
			GCNBH.surfaceAreaLand_ha = nbhData.surfaceAreaLand_ha();
			GCNBH.regionScenarioData = nbhData.regionScenarioData();


			if (nbhData.polygon() != null) {
				//Create gis object for the battery
				GISObject gisObject =  gisBuilder.f_createGISObject( nbhData.neighbourhoodname(), nbhData.latitude(), nbhData.longitude(), nbhData.polygon(), OL_GISObjectType.NEIGHBOURHOOD, energyModel);

				//Add to collections
				GCNBH.connectedGISObjects.add(gisObject);
				gisObject.containedGridConnections.add(GCNBH);
			}


			//Grid capacity
			GCNBH.liveConnectionMetaData.setCapacities_kW(nbhData.gridCapacityDelivery_kW(), nbhData.gridCapacityFeedIn_kW(),  Math.max(nbhData.gridCapacityDelivery_kW(),  nbhData.gridCapacityFeedIn_kW()));
			GCNBH.liveConnectionMetaData.setCapacitiesKnown(false, false, false);

			//Parent nodes
			if (nbhData.gridnode_id() != null) {
				GCNBH.parentNodeElectricID = nbhData.gridnode_id();
			} else {
				System.out.println("Warning - no 50kV/13kV transformer link for neighborhood " + nbhData.neighbourhoodcode() + ", parentNodeElectricID left unset");
			}
			GCNBH.parentNodeHeatID = parentNodeHeatID;

			//Add energy assets
			f_addEnergyAssetsToGCNBH(GCNBH, nbhData, energyAssetCreator, avgcData, energyModel);
		}
	}


	protected String getDefaultHeatGridNodeID(EnergyAssetCreator energyAssetCreator, EnergyModel energyModel) {
		GridNode heatGridNode = findFirst(
				energyModel.gridNodes,
				node -> node.energyCarrier == OL_EnergyCarriers.HEAT
						&& !SliderGCBuilder.SLIDER_HEAT_GRID_ID.equals(node.gridNodeID)
		);
		if (heatGridNode == null) {
			heatGridNode = energyAssetCreator.f_createDefaultHeatGridNode(energyModel);
		}
		return heatGridNode.gridNodeID;
	}

	protected void f_addEnergyAssetsToGCNBH(GCNeighborhood GCNBH, GCNeighbourhoodData nbhData, EnergyAssetCreator energyAssetCreator, AverageGCData avgcData, EnergyModel energyModel){
		//ELECTRICITY BASE LOAD
		createBaseloadElectricityProfiles(GCNBH, nbhData, energyModel);
		createCoolingElectricityProfiles(GCNBH, nbhData, energyModel);

		//VEHICLES
		createVehicles(GCNBH, nbhData, energyAssetCreator, avgcData, energyModel);

		//HEATING
		createHeatingAssets(GCNBH, nbhData, energyAssetCreator, avgcData, energyModel);

		//ROOFTOP PV
		addRooftopPV(GCNBH, nbhData, energyAssetCreator, avgcData, energyModel);

		//Solarfarms
		createSolarfarms(GCNBH, nbhData.solarfarms(), energyAssetCreator, avgcData, energyModel);

		//Windfarms
		createWindfarms(GCNBH, nbhData.windfarms(), energyAssetCreator, energyModel);

		//BATTERIES
		createNBHGridBattery(GCNBH, nbhData, energyAssetCreator, avgcData, energyModel);

		//CHP
		createCHPPlants(GCNBH, nbhData, energyAssetCreator, avgcData, energyModel);
	}

	// Each sector's base load gets its own asset-flow category (baseloadHouseholds_kW etc.), so the results show
	// the base load per sector. The measured electricity of households and services includes their cooling, which
	// createCoolingElectricityProfiles gives its own asset; the base load is the measured total minus that cooling.
	protected void createBaseloadElectricityProfiles(GCNeighborhood GCNBH, GCNeighbourhoodData nbhData, EnergyModel energyModel){
		//HOUSEHOLDS
		double yearlyDemandElectricity_houses_kWh = nbhData.avg_house_elec_delivery_kwh_p_yr() * nbhData.nbOfHouseholds(); // ?? Delivery or consumption (was delivery, what is the actual source data ?)
		createConsumption(GCNBH, "default_house_electricity_demand_fr", yearlyDemandElectricity_houses_kWh - nbhData.electricityDemandCoolingHouseholds_kWh(), OL_AssetFlowCategories.baseloadHouseholds_kW, energyModel);

		//SERVICES
		double yearlyDemandElectricity_services_kWh = nbhData.electricityDemandSectorGI_kWh() + nbhData.electricityDemandSectorH_kWh() + nbhData.electricityDemandSectorKL_kWh()
													 + nbhData.electricityDemandSectorMN_kWh() + nbhData.electricityDemandSectorOQ_kWh() + nbhData.electricityDemandSectorRU_kWh();
		createConsumption(GCNBH, "default_office_electricity_demand_fr", yearlyDemandElectricity_services_kWh - nbhData.electricityDemandCoolingServices_kWh(), OL_AssetFlowCategories.baseloadUtility_kW, energyModel);

		//INDUSTRY
		createConsumption(GCNBH, "default_industry_other_electricity_demand_fr", nbhData.electricityDemandSectorBF_kWh(), OL_AssetFlowCategories.baseloadIndustry_kW, energyModel);

		//ICT
		createConsumption(GCNBH, "default_ict_electricity_demand_fr", nbhData.electricityDemandSectorJ_kWh(), OL_AssetFlowCategories.baseloadICT_kW, energyModel);

		//AGRICULTURE
		createConsumption(GCNBH, "default_agriculture_electricity_demand_fr", nbhData.electricityDemandSectorA_kWh(), OL_AssetFlowCategories.baseloadAgriculture_kW, energyModel);
	}

	// Electricity for cooling of households and services, from the neighbourhood data, with the cooling profiles and
	// flow categories of their own.
	protected void createCoolingElectricityProfiles(GCNeighborhood GCNBH, GCNeighbourhoodData nbhData, EnergyModel energyModel){
		createConsumption(GCNBH, "default_house_cooling_electricity_demand_fr", nbhData.electricityDemandCoolingHouseholds_kWh(), OL_AssetFlowCategories.coolingHouseholds_kW, energyModel);
		createConsumption(GCNBH, "default_office_cooling_electricity_demand_fr", nbhData.electricityDemandCoolingServices_kWh(), OL_AssetFlowCategories.coolingUtility_kW, energyModel);
	}

	private void createConsumption(GCNeighborhood GCNBH, String profileName, double yearlyDemand_kWh, OL_AssetFlowCategories category, EnergyModel energyModel) {
		new EAConsumption(GCNBH, OL_EnergyAssetType.ELECTRICITY_DEMAND, profileName, yearlyDemand_kWh, OL_EnergyCarriers.ELECTRICITY, energyModel.timeParameters, energyModel.findProfile(profileName), category);
	}

	protected void createVehicles(GCNeighborhood GC_NBH, GCNeighbourhoodData nbhData, EnergyAssetCreator energyAssetCreator, AverageGCData avgcData, EnergyModel energyModel){

		//How many energy assets one vehicle type is spread over: each carries an Xth of the fleet and its own trip tracker
		final int numberOfEAPerCarType = 20;
		final int numberOfEAPerVanOrTruckType = 8;

		//Get Vehicle fleet data
		VehicleFleetData companyCars = nbhData.companyCars();
		VehicleFleetData personalCars = nbhData.personalCars();

		//Time classes
		TimeParameters timeParameters = energyModel.timeParameters;
		TimeVariables timeVariables = energyModel.timeVariables;

		////Create triptrackers
		//Get random seed based on nbh code
		Random tripProfileRandom = new Random(nbhData.neighbourhoodcode().trim().hashCode());

		//Temporary: Get infeasable car trips:
		List<Integer> infeasibleCarTripRows = List.of(28, 42, 150, 445, 457, 483, 540, 563);

		//Get trips with less than 2 trips per week
		List<Integer> carTripRowsWithLessThanTwoTrips = List.of(10, 42, 72, 94, 123, 137, 139, 150, 151, 156, 158, 166, 177, 200, 235, 242, 272, 284, 290, 310, 313, 321, 366, 371, 416, 450, 453, 474, 526, 560, 563, 577);

		//Get the vehicle trip index nrs for this nbh for cars
		int[] vehicleTripsIndexNrs = tripProfileRandom.ints(0, 583)
				.distinct()
				.filter(row -> !infeasibleCarTripRows.contains(row) && !carTripRowsWithLessThanTwoTrips.contains(row))
				.limit(numberOfEAPerCarType)
				.toArray();

		//Initialize triptracker arrays
		ActivityTrackerTrips[] tripTrackersVehiclesEV = new ActivityTrackerTrips[numberOfEAPerCarType];
		//ActivityTrackerTrips[] tripTrackersVehiclesHydrogen = new ActivityTrackerTrips[numberOfEAPerVehicleType];
		ActivityTrackerTrips[] tripTrackersVehiclesDiesel = new ActivityTrackerTrips[numberOfEAPerCarType];

		ActivityTrackerTrips[] tripTrackersVansEV = new ActivityTrackerTrips[numberOfEAPerVanOrTruckType];
		ActivityTrackerTrips[] tripTrackersVansHydrogen = new ActivityTrackerTrips[numberOfEAPerVanOrTruckType];
		ActivityTrackerTrips[] tripTrackersVansDiesel = new ActivityTrackerTrips[numberOfEAPerVanOrTruckType];

		ActivityTrackerTrips[] tripTrackersTrucksEV = new ActivityTrackerTrips[numberOfEAPerVanOrTruckType];
		ActivityTrackerTrips[] tripTrackersTrucksHydrogen = new ActivityTrackerTrips[numberOfEAPerVanOrTruckType];
		ActivityTrackerTrips[] tripTrackersTrucksDiesel = new ActivityTrackerTrips[numberOfEAPerVanOrTruckType];

		//Avg distance per year per vehicle type
		double averageKMperYearCars = avgcData.averageAnnualTravelDistancePrivateCar_km(); // Or companyCar?
		double averageKMperYearVans =  avgcData.averageAnnualTravelDistanceVan_km();
		double averageKMperYearTrucks = avgcData.averageAnnualTravelDistanceTruck_km();

		for (int i = 0; i < numberOfEAPerCarType; i++){

			//Create car triptrackers
			tripTrackersVehiclesEV[i] = new ActivityTrackerTrips(energyModel.householdTripsCsv, vehicleTripsIndexNrs[i], timeParameters, timeVariables);
			//tripTrackersVehiclesHydrogen[i] = new ActivityTrackerTrips(energyModel.householdTripsCsv, vehicleTripsIndexNrs[i], timeParameters, timeVariables);
			tripTrackersVehiclesDiesel[i] = new ActivityTrackerTrips(energyModel.householdTripsCsv, vehicleTripsIndexNrs[i], timeParameters, timeVariables);

			tripTrackersVehiclesEV[i].setAnnualDistance_km(averageKMperYearCars);
			//tripTrackersVehiclesHydrogen[i].setAnnualDistance_km(averageKMperYearCars);
			tripTrackersVehiclesDiesel[i].setAnnualDistance_km(averageKMperYearCars);
		}

		for (int i = 0; i < numberOfEAPerVanOrTruckType; i++){

			//Create van triptrackers
			tripTrackersVansEV[i] = new ActivityTrackerTrips(energyModel.truckTripsCsv, i+1, timeParameters, timeVariables);
			tripTrackersVansHydrogen[i] = new ActivityTrackerTrips(energyModel.truckTripsCsv, i+1, timeParameters, timeVariables);
			tripTrackersVansDiesel[i] = new ActivityTrackerTrips(energyModel.truckTripsCsv, i+1, timeParameters, timeVariables);


			//Create truck triptrackers
			tripTrackersTrucksEV[i] = new ActivityTrackerTrips(energyModel.truckTripsCsv, i+1, timeParameters, timeVariables);
			tripTrackersTrucksHydrogen[i] = new ActivityTrackerTrips(energyModel.truckTripsCsv, i+1, timeParameters, timeVariables);
			tripTrackersTrucksDiesel[i] = new ActivityTrackerTrips(energyModel.truckTripsCsv, i+1, timeParameters, timeVariables);


			tripTrackersVansEV[i].setAnnualDistance_km(averageKMperYearVans);
			tripTrackersVansHydrogen[i].setAnnualDistance_km(averageKMperYearVans);
			tripTrackersVansDiesel[i].setAnnualDistance_km(averageKMperYearVans);

			tripTrackersTrucksEV[i].setAnnualDistance_km(averageKMperYearTrucks);
			tripTrackersTrucksHydrogen[i].setAnnualDistance_km(averageKMperYearTrucks);
			tripTrackersTrucksDiesel[i].setAnnualDistance_km(averageKMperYearTrucks);
		}

		//Basic parameters
		double timestep_h = timeParameters.getTimeStep_h();
		double energyConsumption_kWhpkm = 0;
		OL_VehicleType vehicleType = null;
		ActivityTrackerTrips[] tripTrackers = new ActivityTrackerTrips[numberOfEAPerCarType]; // If null: the vehicle will create a new one
		double vehicleScaling = 0;

		////Create the electric vehicles
		//Additional Electric vehicle parameters
		double capacityElectricity_kW = 0;
		double storageCapacity_kWh = 0;
		double stateOfCharge_r = 1; //Should never be less than 1, to prevent massive peak at start of year.

		for (int j = 0; j < 3; j++) {
			switch(j){
				case 0:
					//E car settings
					vehicleType = OL_VehicleType.CAR;
					tripTrackers = tripTrackersVehiclesEV;
					vehicleScaling = (NullUtil.zeroIfNull(companyCars.numberOfElectric()) + NullUtil.zeroIfNull(personalCars.numberOfElectric())) / (double) numberOfEAPerCarType;
					if (vehicleScaling < 0) {
						System.out.println("companyCars+personalCars numberOfElectric()/" + numberOfEAPerCarType + " gives negative value! " + vehicleScaling);
						vehicleScaling = 0.0;
					}

					energyConsumption_kWhpkm = avgcData.averageElectricVehicleEnergyConsumptionCar_kWhpkm();
					capacityElectricity_kW = avgcData.averageElectricVehicleMaximumChargePowerCar_kW();
					storageCapacity_kWh = avgcData.averageElectricVehicleStorageCar_kWh();
					break;

				case 1:
					//E van settings
					vehicleType = OL_VehicleType.VAN;
					tripTrackers = tripTrackersVansEV;
					vehicleScaling = NullUtil.zeroIfNull(nbhData.vans().numberOfElectric()) / (double) numberOfEAPerVanOrTruckType;
					if (vehicleScaling < 0) {
						System.out.println("vans().numberOfElectric()/" + numberOfEAPerVanOrTruckType + " gives negative value! " + vehicleScaling);
						vehicleScaling = 0.0;
					}

					energyConsumption_kWhpkm = avgcData.averageElectricVehicleEnergyConsumptionVan_kWhpkm();
					capacityElectricity_kW = avgcData.averageElectricVehicleMaximumChargePowerVan_kW();
					storageCapacity_kWh = avgcData.averageElectricVehicleStorageVan_kWh();
					break;

				case 2:
					//E truck settings
					vehicleType = OL_VehicleType.TRUCK;
					tripTrackers = tripTrackersTrucksEV;
					vehicleScaling = NullUtil.zeroIfNull(nbhData.trucks().numberOfElectric()) / (double) numberOfEAPerVanOrTruckType;
					if (vehicleScaling < 0) {
						System.out.println("trucks().numberOfElectric()/" + numberOfEAPerVanOrTruckType + " gives negative value! " + vehicleScaling);
						vehicleScaling = 0.0;
					}

					energyConsumption_kWhpkm = avgcData.averageElectricVehicleEnergyConsumptionTruck_kWhpkm();
					capacityElectricity_kW = avgcData.averageElectricVehicleMaximumChargePowerTruck_kW();
					storageCapacity_kWh = avgcData.averageElectricVehicleStorageTruck_kWh();
					break;
			}

			for (int k = 0; k < tripTrackers.length; k++) {
				//Create the vehicles
				EAElectricVehicle EV = new EAElectricVehicle(GC_NBH, capacityElectricity_kW, storageCapacity_kWh, stateOfCharge_r, timeParameters, energyConsumption_kWhpkm, vehicleScaling, vehicleType, tripTrackers[k]);

			}
		}

		//Een GC met EV's moet een laadmanagement hebben, anders weigert I_EnergyManagement.checkConfiguration het model.
		if (GC_NBH.getCurrentChargingType() == OL_ChargingAttitude.NONE) { GC_NBH.addChargingManagement(OL_ChargingAttitude.SIMPLE); }

		////Create the hydrogen vehicles
		for (int j = 0; j < 3; j++) {
			switch(j){
				case 0:
					//H2 car settings
					vehicleType = OL_VehicleType.CAR;
					//tripTrackers = tripTrackersVehiclesHydrogen;
					vehicleScaling = (NullUtil.zeroIfNull(companyCars.numberOfHydrogen()) + NullUtil.zeroIfNull(personalCars.numberOfHydrogen())) / (double) numberOfEAPerCarType;
					energyConsumption_kWhpkm = avgcData.averageHydrogenConsumptionCar_kWhpkm();
					//break;
					continue; // --> So no h2 cars in the model (not needed for now)

				case 1:
					//H2 van settings
					vehicleType = OL_VehicleType.VAN;
					tripTrackers = tripTrackersVansHydrogen;
					vehicleScaling = NullUtil.zeroIfNull(nbhData.vans().numberOfHydrogen()) / (double) numberOfEAPerVanOrTruckType;
					energyConsumption_kWhpkm = avgcData.averageHydrogenConsumptionVan_kWhpkm();
					break;

				case 2:
					//H2 truck settings
					vehicleType = OL_VehicleType.TRUCK;
					tripTrackers = tripTrackersTrucksHydrogen;
					vehicleScaling = NullUtil.zeroIfNull(nbhData.trucks().numberOfHydrogen()) / (double) numberOfEAPerVanOrTruckType;
					energyConsumption_kWhpkm = avgcData.averageHydrogenConsumptionTruck_kWhpkm();
					break;
			}

			for (int k = 0; k < tripTrackers.length; k++) {
				//Create the vehicles
				EAFuelVehicle hydrogenVehicle = new EAFuelVehicle(GC_NBH, energyConsumption_kWhpkm, timeParameters, vehicleScaling, vehicleType, tripTrackers[k], OL_EnergyCarriers.HYDROGEN, OL_AssetFlowCategories.hydrogenForTransport_kW);

			}
		}

		////Create the diesel vehicles
		for (int j = 0; j < 3; j++) {
			switch(j){
				case 0:
					//Diesel car settings
					vehicleType = OL_VehicleType.CAR;
					tripTrackers = tripTrackersVehiclesDiesel;
					vehicleScaling = (NullUtil.zeroIfNull(companyCars.numberOfDiesel()) + NullUtil.zeroIfNull(personalCars.numberOfDiesel()) + NullUtil.zeroIfNull(companyCars.numberOfGasoline()) + NullUtil.zeroIfNull(personalCars.numberOfGasoline()) + NullUtil.zeroIfNull(companyCars.numberOfHybrid()) + NullUtil.zeroIfNull(personalCars.numberOfHybrid())) / (double) numberOfEAPerCarType;
					energyConsumption_kWhpkm = avgcData.averageDieselConsumptionCar_kWhpkm();
					break;

				case 1:
					//Diesel van settings
					vehicleType = OL_VehicleType.VAN;
					tripTrackers = tripTrackersVansDiesel;
					vehicleScaling = (NullUtil.zeroIfNull(nbhData.vans().numberOfDiesel()) + NullUtil.zeroIfNull(nbhData.vans().numberOfGasoline()) + NullUtil.zeroIfNull(nbhData.vans().numberOfHybrid())) / (double) numberOfEAPerVanOrTruckType;
					energyConsumption_kWhpkm = avgcData.averageDieselConsumptionVan_kWhpkm();
					break;

				case 2:
					//Diesel truck settings
					vehicleType = OL_VehicleType.TRUCK;
					tripTrackers = tripTrackersTrucksDiesel;
					vehicleScaling = (NullUtil.zeroIfNull(nbhData.trucks().numberOfDiesel()) + NullUtil.zeroIfNull(nbhData.trucks().numberOfGasoline()) + NullUtil.zeroIfNull(nbhData.trucks().numberOfHybrid())) / (double) numberOfEAPerVanOrTruckType;
					energyConsumption_kWhpkm = avgcData.averageDieselConsumptionTruck_kWhpkm();
					break;
			}

			for (int k = 0; k < tripTrackers.length; k++) {
				//Create the vehicles
				EAFuelVehicle DieselVehicle = new EAFuelVehicle(GC_NBH, energyConsumption_kWhpkm, timeParameters, vehicleScaling, vehicleType, tripTrackers[k], OL_EnergyCarriers.PETROLEUM_FUEL, OL_AssetFlowCategories.petroleumFuelForTransport_kW);

			}
		}
	}
	protected void createHeatingAssets(GCNeighborhood GCNBH, GCNeighbourhoodData nbhData, EnergyAssetCreator energyAssetCreator, AverageGCData avgcData, EnergyModel energyModel){
		double gasToHeat_kWhpm3 = avgcData.gas_kWhpm3() * avgcData.averageEfficiencyGasBurner_fr();

		Map<OL_Sectors, Double> heatDemandMap_kWh = new HashMap<>(Map.of(
				OL_Sectors.HOUSEHOLDS, 	nbhData.avg_house_gas_delivery_m3_p_yr() * nbhData.nbOfHouseholds() * gasToHeat_kWhpm3,
				OL_Sectors.SERVICES,    (nbhData.gasDemandSectorGI_m3() + nbhData.gasDemandSectorH_m3() + nbhData.gasDemandSectorJ_m3() + nbhData.gasDemandSectorKL_m3() + nbhData.gasDemandSectorMN_m3() + nbhData.gasDemandSectorOQ_m3() + nbhData.gasDemandSectorRU_m3()) * gasToHeat_kWhpm3,
				OL_Sectors.INDUSTRY,    nbhData.gasDemandSectorBF_m3() * gasToHeat_kWhpm3,
				OL_Sectors.AGRICULTURE, nbhData.gasDemandSectorA_m3() * gasToHeat_kWhpm3
		));

		if(sum(heatDemandMap_kWh.values(), d -> d.doubleValue()) == 0 ) {
			if(GCNBH.numberOfHouseholds != 0 && GCNBH.numberOfCompaniesTotal != 0){
				traceln("No heatdemand found for NBH ( " + GCNBH.gridConnectionID + " ), while there are consumers.");
			}
		}
		else {
			//Create heating management
			HeatingManagementNeighborhood heatingManagement = new HeatingManagementNeighborhood(GCNBH, energyModel.timeParameters, OL_GridConnectionHeatingType.CUSTOM);
			GCNBH.setHeatingManagement(heatingManagement);

			//Create household profiles
			Map<OL_Sectors, String> heatProfilePointerName = new HashMap<>(Map.of(
					OL_Sectors.HOUSEHOLDS,  "default_building_heat_demand_fr",
					OL_Sectors.SERVICES,    "default_building_heat_demand_fr",
					OL_Sectors.INDUSTRY,    "default_industry_other_heat_demand_fr",
					OL_Sectors.AGRICULTURE, "default_agriculture_heat_demand_fr"
			));

			//Which sectors should get a flex profile for profile shifting of HP
			Set<OL_Sectors> flexElectricHeatpumpSectors = EnumSet.of(OL_Sectors.HOUSEHOLDS, OL_Sectors.SERVICES);

			//Store gas
			List<EAConsumption> gasBurnerProfiles = new ArrayList<>();

			for (OL_Sectors sector : List.of(OL_Sectors.HOUSEHOLDS, OL_Sectors.SERVICES, OL_Sectors.INDUSTRY, OL_Sectors.AGRICULTURE)) {
				String profileName = heatProfilePointerName.get(sector);
				double totalHeatDemand_kWh = heatDemandMap_kWh.get(sector);

				for (OL_GridConnectionHeatingType type : heatingManagement.getHeatAssetTypes(sector)) {

					if (type == OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP && flexElectricHeatpumpSectors.contains(sector)) {
						EAFlexProfile flexProfile = energyAssetCreator.f_createFlexProfileHeat(GCNBH, totalHeatDemand_kWh, profileName, energyModel);
						heatingManagement.addHeatDemandProfile(sector, type, flexProfile);
						flexProfile.setProfileScaling_fr(0);
						//Initialize scaling factor with 0; -> All heating will come from gas burner at initializiation;
					}
					else {
						EAConsumption profile = new EAConsumption(GCNBH, OL_EnergyAssetType.HEAT_DEMAND, profileName, totalHeatDemand_kWh, OL_EnergyCarriers.HEAT, energyModel.timeParameters, energyModel.findProfile(profileName));
						heatingManagement.addHeatDemandProfile(sector, type, profile);

						if (type == OL_GridConnectionHeatingType.GAS_BURNER) {
							gasBurnerProfiles.add(profile);
						}
						else{//Initialize scaling factor with 0; -> All heating will come from gas burner at initializiation;
							profile.setProfileScaling_fr(0);
						}
					}
				}
			}

			//Default flex profile management
			GCNBH.setExternalAssetManagement(new FlexProfileManagementDefault(GCNBH, energyModel.timeParameters));

			//Determine capacity thermal (2* so it will always be large enough, even with consumption - savings)
			double capacityThermal_kW = 2 * sum(gasBurnerProfiles, profile -> profile.getPeakConsumptionPower_kW());

			//Create heating assets
			new EAConversionGasBurner(GCNBH, capacityThermal_kW, avgcData.averageEfficiencyGasBurner_fr(), energyModel.timeParameters, avgcData.averageOutputTemperatureGasBurner_degC());
			new EAConversionHeatPump(GCNBH, capacityThermal_kW/3, avgcData.averageEfficiencyHeatpump_fr(), energyModel.timeParameters, avgcData.averageOutputTemperatureElectricHeatpump_degC(), energyModel.ambientTemperatureProfilePointer_degC.getCurrentValue(), 0, 1, OL_AmbientTempType.AMBIENT_AIR );
			new EAConversionHeatDeliverySet(GCNBH, capacityThermal_kW, avgcData.averageEfficiencyDistrictHeatingDeliverySet_fr(), energyModel.timeParameters, avgcData.averageOutputTemperatureDistrictHeatingDeliverySet_degC());
			new EAConversionHydrogenBurner(GCNBH, capacityThermal_kW, avgcData.averageEfficiencyHydrogenBurner_fr(), energyModel.timeParameters, avgcData.averageOutputTemperatureHydrogenBurner_degC());
			EAConversionHeatPump LTHeatPump = new EAConversionHeatPump(GCNBH, capacityThermal_kW/3, avgcData.averageEfficiencyHeatpump_fr(), energyModel.timeParameters, avgcData.averageOutputTemperatureElectricHeatpump_degC(), energyModel.ambientTemperatureProfilePointer_degC.getCurrentValue(), 0, 1, OL_AmbientTempType.HEAT_GRID );
			LTHeatPump.setCoefficientOfPerformance(avgcData.averageLowTemperatureHeatGridHeatpumpCoefficientOfPerformance());

			//After the capacity sizing, so the gas burner is still sized on the full heat demand
			applyHeatingFractions(GCNBH, nbhData, heatingManagement);
		}
	}

	protected void applyHeatingFractions(GCNeighborhood GCNBH, GCNeighbourhoodData nbhData, HeatingManagementNeighborhood heatingManagement) {
		for (OL_Sectors sector : List.of(OL_Sectors.HOUSEHOLDS, OL_Sectors.SERVICES, OL_Sectors.INDUSTRY, OL_Sectors.AGRICULTURE)) {
			Map<OL_GridConnectionHeatingType, Double> fractions = heatingFractions(nbhData, sector);
			List<OL_GridConnectionHeatingType> supportedTypes = heatingManagement.getHeatAssetTypes(sector);

			double total = 0;
			for (Map.Entry<OL_GridConnectionHeatingType, Double> fraction : fractions.entrySet()) {
				if (fraction.getValue() != 0 && !supportedTypes.contains(fraction.getKey())) throw new RuntimeException("Heating fraction " + fraction.getKey() + " is " + fraction.getValue() + " for sector " + sector + " in NBH ( " + GCNBH.gridConnectionID + " ), but the heating management has no such asset for that sector.");
				total += fraction.getValue();
			}
			if (DoubleCompare.greaterThanZero(total - 1)) throw new RuntimeException("Heating fractions for sector " + sector + " in NBH ( " + GCNBH.gridConnectionID + " ) add up to " + total + ", which is more than 1.");

			double remainder_fr = DoubleCompare.greaterThanZero(1 - total) ? 1 - total : 0;
			Map<OL_GridConnectionHeatingType, Double> heatingMethodPct = new HashMap<>();
			for (OL_GridConnectionHeatingType type : supportedTypes){
				heatingMethodPct.put(type, NullUtil.zeroIfNull(fractions.get(type)) * 100);
			}
			heatingMethodPct.merge(OL_GridConnectionHeatingType.GAS_BURNER, remainder_fr * 100, Double::sum);
			heatingManagement.setHeatingMethodPercentage(sector, heatingMethodPct);
		}
	}

	protected Map<OL_GridConnectionHeatingType, Double> heatingFractions(GCNeighbourhoodData nbhData, OL_Sectors sector) {
		if (sector == OL_Sectors.HOUSEHOLDS) return heatingFractionMap(nbhData.householdNaturalGasBurner_fr(), nbhData.householdHybridHeatPump_fr(), nbhData.householdElectricHeatPump_fr(), nbhData.householdDistrictHeating_fr(), nbhData.householdLowTempDistrictHeating_fr());
		if (sector == OL_Sectors.SERVICES) return heatingFractionMap(nbhData.servicesNaturalGasBurner_fr(), nbhData.servicesHybridHeatPump_fr(), nbhData.servicesElectricHeatPump_fr(), nbhData.servicesDistrictHeating_fr(), nbhData.servicesLowTempDistrictHeating_fr());
		if (sector == OL_Sectors.INDUSTRY) return heatingFractionMap(nbhData.industryNaturalGasBurner_fr(), nbhData.industryHybridHeatPump_fr(), nbhData.industryElectricHeatPump_fr(), nbhData.industryDistrictHeating_fr(), nbhData.industryLowTempDistrictHeating_fr());
		if (sector == OL_Sectors.AGRICULTURE) return heatingFractionMap(nbhData.agricultureNaturalGasBurner_fr(), nbhData.agricultureHybridHeatPump_fr(), nbhData.agricultureElectricHeatPump_fr(), nbhData.agricultureDistrictHeating_fr(), nbhData.agricultureLowTempDistrictHeating_fr());
		throw new RuntimeException("No heating fractions known for sector: " + sector);
	}

	private static Map<OL_GridConnectionHeatingType, Double> heatingFractionMap(Double gasBurner_fr, Double hybridHeatPump_fr, Double electricHeatPump_fr, Double districtHeating_fr, Double lowTempDistrictHeating_fr) {
		return new HashMap<>(Map.of(
				OL_GridConnectionHeatingType.GAS_BURNER,        NullUtil.zeroIfNull(gasBurner_fr),
				OL_GridConnectionHeatingType.HYBRID_HEATPUMP,   NullUtil.zeroIfNull(hybridHeatPump_fr),
				OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, NullUtil.zeroIfNull(electricHeatPump_fr),
				OL_GridConnectionHeatingType.DISTRICTHEAT,      NullUtil.zeroIfNull(districtHeating_fr),
				OL_GridConnectionHeatingType.LT_DISTRICTHEAT,   NullUtil.zeroIfNull(lowTempDistrictHeating_fr)
		));
	}

	protected void addRooftopPV(GCNeighborhood GCNBH, GCNeighbourhoodData nbhData, EnergyAssetCreator energyAssetCreator, AverageGCData avgcData, EnergyModel energyModel){
		//Households
		energyAssetCreator.f_addPVProductionAsset(GCNBH, "Household PV", NullUtil.zeroIfNull(nbhData.rooftopSolarInstalledCapacityHouses_kW()), avgcData.defaultPVOrientation(), energyModel);
		GCNBH.rooftopPVPotentialHouseholds_kW = nbhData.rooftopSolarPotentialHouses_kW() != null ? nbhData.rooftopSolarPotentialHouses_kW() :
											    Math.max(estimateRooftopPVPotentialHouseholds_kW(nbhData.nbOfHouseholds(), avgcData), NullUtil.zeroIfNull(nbhData.rooftopSolarInstalledCapacityHouses_kW()));

		//Companies
		energyAssetCreator.f_addPVProductionAsset(GCNBH, "large scale rooftop PV", NullUtil.zeroIfNull(nbhData.rooftopSolarInstalledCapacityCompanies_kW()), avgcData.defaultPVOrientation(), energyModel);
		GCNBH.rooftopPVPotentialCompanies_kW = nbhData.rooftopSolarPotentialCompanies_kW() != null ? nbhData.rooftopSolarPotentialCompanies_kW() :
											   Math.max(estimateRooftopPVPotentialCompanies_kW(nbhData.nbOfCompanyLocationsTotal(), avgcData), NullUtil.zeroIfNull(nbhData.rooftopSolarInstalledCapacityCompanies_kW()));
	}

	protected double estimateRooftopPVPotentialHouseholds_kW(int nbOfHouseholds, AverageGCData avgcData) {
		return nbOfHouseholds * avgcData.averageHousePVInstallationPower_kWp();
	}

	protected double estimateRooftopPVPotentialCompanies_kW(int nbOfCompanyLocations, AverageGCData avgcData) {
		return nbOfCompanyLocations * avgcData.averageUtilityPVPower_kWp();
	}


	protected void createSolarfarms(GCNeighborhood GCNBH, List<SolarfarmData> solarfarms, EnergyAssetCreator energyAssetCreator, AverageGCData avgcData, EnergyModel energyModel){
		for (SolarfarmData solarfarmData : solarfarms) {
			OL_PVOrientation pvOrientation = solarfarmData.orientation() != null ? solarfarmData.orientation() : avgcData.defaultPVOrientation();
			GCNBH.existingSolarfarms.add(energyAssetCreator.f_addPVProductionAsset(GCNBH, "PV park", solarfarmData.capacity_electric_kw(), pvOrientation, energyModel));
		}
	}

	protected void createWindfarms(GCNeighborhood GCNBH, List<WindfarmData> windfarms, EnergyAssetCreator energyAssetCreator, EnergyModel energyModel){
		for (WindfarmData windfarmData : windfarms) {
			GCNBH.existingWindfarms.add(energyAssetCreator.f_addWindProductionAsset(GCNBH,"Windmill onshore", windfarmData.capacity_electric_kw(), energyModel));
		}
	}

	protected void createNBHGridBattery(GCNeighborhood GCNBH, GCNeighbourhoodData nbhData, EnergyAssetCreator energyAssetCreator, AverageGCData avgcData, EnergyModel energyModel){
		//Create a battery storage that represents all the individual household batteries in a NBH
		double battery_initial_storage_capacity_kWh = 0;
		double battery_initial_power_capacity_kW = 0;
		energyAssetCreator.f_addStorage(GCNBH, battery_initial_power_capacity_kW, battery_initial_storage_capacity_kWh, OL_EnergyAssetType.STORAGE_ELECTRIC, energyModel);
		GCNBH.batteryStoragePerHousehold_kWh = avgcData.averageHouseholdBatteryStorageCapacity_kWh();
		GCNBH.batteryPowerPerHousehold_kW = avgcData.averageHouseholdBatteryStorageCapacity_kWh() / avgcData.averageRatioBatteryCapacityVersusPower();
		GCNBH.setBatteryManagement(new BatteryManagementSelfConsumption(GCNBH, energyModel.timeParameters));
	}

	protected void createCHPPlants(GCNeighborhood GCNBH, GCNeighbourhoodData nbhData, EnergyAssetCreator energyAssetCreator, AverageGCData avgcData, EnergyModel energyModel){
		//Not functional yet.
	}
}
