package energy.lux.loader.gridconnectionbuilders;

import java.util.*;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.dataclasses.J_AVGC_data;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementSelfConsumption;
import energy.lux.engine.managementclasses.assetmanagements.flexprofilemanagements.J_FlexProfileManagementDefault;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementNeighborhood;
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.DoubleCompare;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips;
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

	// Share of cooling in the base electricity demand per sector (project settings); 0: no cooling demand.
	private double coolingShareHouseholds_fr = 0.0;
	private double coolingShareServices_fr = 0.0;

	public GCNeighbourhoodBuilder() {
	}

	public void setCoolingShares(double households_fr, double services_fr) {
		this.coolingShareHouseholds_fr = households_fr;
		this.coolingShareServices_fr = services_fr;
	}

	public void f_createGCNeighbourhoods(List<GCNeighbourhoodData> gcNeighbourhoodDataList, EnergyAssetCreator energyAssetCreator, GISBuilder gisBuilder, J_AVGC_data avgcData, EnergyModel energyModel) {
		//Check if there are gcnbh, else there might be a heatnode created for nothing.
		if (gcNeighbourhoodDataList.isEmpty()) {
			return;
		}
		//All GCNBH should get a parentnode heat. Get it, if it does not exist yet, create a default one.
		String parentNodeHeatID = getDefaultHeatGridNodeID(energyAssetCreator, energyModel);

		for (GCNeighbourhoodData nbhData : gcNeighbourhoodDataList) {

			//Create GCNBH
			GCNeighborhood GCNBH = energyModel.add_Neighborhoods();
			GCNBH.energyModel = energyModel;
			GCNBH.onCreate();

			GCNBH.p_gridConnectionID = nbhData.neighbourhoodcode();
			GCNBH.p_annotation = nbhData.neighbourhoodname();
			GCNBH.p_nbHouseholds =nbhData.nbOfHouseholds();
			GCNBH.p_nbAgriculture = nbhData.nbOfCompanyLocationsA();
			GCNBH.p_nbIndustry = nbhData.nbOfCompanyLocationsBF();
			GCNBH.p_nbServices = nbhData.nbOfCompanyLocationsGI() + nbhData.nbOfCompanyLocationsHJ() + nbhData.nbOfCompanyLocationsKL() + nbhData.nbOfCompanyLocationsMN() + nbhData.nbOfCompanyLocationsOQ() + nbhData.nbOfCompanyLocationsRU();
			GCNBH.p_nbCompaniesTotal = GCNBH.p_nbAgriculture + GCNBH.p_nbIndustry + GCNBH.p_nbServices;
			GCNBH.p_municipalityCode = nbhData.municipalityCode();
			GCNBH.surfaceAreaLand_ha = nbhData.surfaceAreaLand_ha();
			GCNBH.regionScenarioData = nbhData.regionScenarioData();


			if (nbhData.polygon() != null) {
				//Create gis object for the battery
				GIS_Object gisObject =  gisBuilder.f_createGISObject( nbhData.neighbourhoodname(), nbhData.latitude(), nbhData.longitude(), nbhData.polygon(), OL_GISObjectType.NEIGHBOURHOOD, energyModel);

				//Add to collections
				GCNBH.c_connectedGISObjects.add(gisObject);
				gisObject.c_containedGridConnections.add(GCNBH);
			}


			//Grid capacity
			GCNBH.v_liveConnectionMetaData.setCapacities_kW(nbhData.gridCapacityDelivery_kW(), nbhData.gridCapacityFeedIn_kW(),  Math.max(nbhData.gridCapacityDelivery_kW(),  nbhData.gridCapacityFeedIn_kW()));
			GCNBH.v_liveConnectionMetaData.setCapacitiesKnown(false, false, false);

			//Parent nodes
			if (nbhData.gridnode_id() != null) {
				GCNBH.p_parentNodeElectricID = nbhData.gridnode_id();
			} else {
				System.out.println("Warning - no 50kV/13kV transformer link for neighborhood " + nbhData.neighbourhoodcode() + ", p_parentNodeElectricID left unset");
			}
			GCNBH.p_parentNodeHeatID = parentNodeHeatID;

			//Add energy assets
			f_addEnergyAssetsToGCNBH(GCNBH, nbhData, energyAssetCreator, avgcData, energyModel);
		}
	}


	protected String getDefaultHeatGridNodeID(EnergyAssetCreator energyAssetCreator, EnergyModel energyModel) {
		GridNode heatGridNode = findFirst(
				energyModel.pop_gridNodes,
				node -> node.p_energyCarrier == OL_EnergyCarriers.HEAT
						&& !SliderGCBuilder.SLIDER_HEAT_GRID_ID.equals(node.p_gridNodeID)
		);
		if (heatGridNode == null) {
			heatGridNode = energyAssetCreator.f_createDefaultHeatGridNode(energyModel);
		}
		return heatGridNode.p_gridNodeID;
	}

	protected void f_addEnergyAssetsToGCNBH(GCNeighborhood GCNBH, GCNeighbourhoodData nbhData, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgcData, EnergyModel energyModel){
		//ELECTRICITY BASE LOAD
		createElectricityProfiles(GCNBH, nbhData, energyAssetCreator, avgcData, energyModel);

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
	// the base load per sector. The cooling share of households and services gets its own asset with the cooling
	// profile, in the same category (AnyLogic Drechtsteden_RES); the sector totals stay the measured totals.
	protected void createElectricityProfiles(GCNeighborhood GCNBH, GCNeighbourhoodData nbhData, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgcData, EnergyModel energyModel){
		//HOUSEHOLDS
		double yearlyDemandElectricity_houses_kWh = nbhData.avg_house_elec_delivery_kwh_p_yr() * nbhData.nbOfHouseholds(); // ?? Delivery or consumption (was delivery, what is the actual source data ?)
		double yearlyDemandCooling_houses_kWh = yearlyDemandElectricity_houses_kWh * coolingShareHouseholds_fr;
		new J_EAConsumption(GCNBH, OL_EnergyAssetType.ELECTRICITY_DEMAND, "default_house_electricity_demand_fr", yearlyDemandElectricity_houses_kWh - yearlyDemandCooling_houses_kWh, OL_EnergyCarriers.ELECTRICITY, energyModel.p_timeParameters, energyModel.f_findProfile("default_house_electricity_demand_fr"), OL_AssetFlowCategories.baseloadHouseholds_kW);
		new J_EAConsumption(GCNBH, OL_EnergyAssetType.ELECTRICITY_DEMAND, "default_house_cooling_electricity_demand_fr", yearlyDemandCooling_houses_kWh, OL_EnergyCarriers.ELECTRICITY, energyModel.p_timeParameters, energyModel.f_findProfile("default_house_cooling_electricity_demand_fr"), OL_AssetFlowCategories.baseloadHouseholds_kW);

		//SERVICES
		double yearlyDemandElectricity_services_kWh = nbhData.electricityDemandSectorGI_kWh() + nbhData.electricityDemandSectorH_kWh() + nbhData.electricityDemandSectorKL_kWh()
													 + nbhData.electricityDemandSectorMN_kWh() + nbhData.electricityDemandSectorOQ_kWh() + nbhData.electricityDemandSectorRU_kWh();
		double yearlyDemandCooling_services_kWh = yearlyDemandElectricity_services_kWh * coolingShareServices_fr;
		new J_EAConsumption(GCNBH, OL_EnergyAssetType.ELECTRICITY_DEMAND, "default_office_electricity_demand_fr", yearlyDemandElectricity_services_kWh - yearlyDemandCooling_services_kWh, OL_EnergyCarriers.ELECTRICITY, energyModel.p_timeParameters, energyModel.f_findProfile("default_office_electricity_demand_fr"), OL_AssetFlowCategories.baseloadUtility_kW);
		new J_EAConsumption(GCNBH, OL_EnergyAssetType.ELECTRICITY_DEMAND, "default_office_cooling_electricity_demand_fr", yearlyDemandCooling_services_kWh, OL_EnergyCarriers.ELECTRICITY, energyModel.p_timeParameters, energyModel.f_findProfile("default_office_cooling_electricity_demand_fr"), OL_AssetFlowCategories.baseloadUtility_kW);

		//INDUSTRY
		double yearlyDemandElectricity_industry_kWh = nbhData.electricityDemandSectorBF_kWh();
		new J_EAConsumption(GCNBH, OL_EnergyAssetType.ELECTRICITY_DEMAND, "default_industry_other_electricity_demand_fr", yearlyDemandElectricity_industry_kWh, OL_EnergyCarriers.ELECTRICITY, energyModel.p_timeParameters, energyModel.f_findProfile("default_industry_other_electricity_demand_fr"), OL_AssetFlowCategories.baseloadIndustry_kW);

		//ICT
		double yearlyDemandElectricity_ict_kWh = nbhData.electricityDemandSectorJ_kWh();
		new J_EAConsumption(GCNBH, OL_EnergyAssetType.ELECTRICITY_DEMAND, "default_ict_electricity_demand_fr", yearlyDemandElectricity_ict_kWh, OL_EnergyCarriers.ELECTRICITY, energyModel.p_timeParameters, energyModel.f_findProfile("default_ict_electricity_demand_fr"), OL_AssetFlowCategories.baseloadICT_kW);

		//AGRICULTURE
		double yearlyDemandElectricity_agriculture_kWh = nbhData.electricityDemandSectorA_kWh();
		new J_EAConsumption(GCNBH, OL_EnergyAssetType.ELECTRICITY_DEMAND, "default_agriculture_electricity_demand_fr", yearlyDemandElectricity_agriculture_kWh, OL_EnergyCarriers.ELECTRICITY, energyModel.p_timeParameters, energyModel.f_findProfile("default_agriculture_electricity_demand_fr"), OL_AssetFlowCategories.baseloadAgriculture_kW);
	}

	protected void createVehicles(GCNeighborhood GC_NBH, GCNeighbourhoodData nbhData, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgcData, EnergyModel energyModel){

		//How many energy assets one vehicle type is spread over: each carries an Xth of the fleet and its own trip tracker
		final int numberOfEAPerCarType = 20;
		final int numberOfEAPerVanOrTruckType = 8;

		//Get Vehicle fleet data
		VehicleFleetData companyCars = nbhData.companyCars();
		VehicleFleetData personalCars = nbhData.personalCars();

		//Time classes
		J_TimeParameters timeParameters = energyModel.p_timeParameters;
		J_TimeVariables timeVariables = energyModel.p_timeVariables;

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
		J_ActivityTrackerTrips[] tripTrackersVehiclesEV = new J_ActivityTrackerTrips[numberOfEAPerCarType];
		//J_ActivityTrackerTrips[] tripTrackersVehiclesHydrogen = new J_ActivityTrackerTrips[numberOfEAPerVehicleType];
		J_ActivityTrackerTrips[] tripTrackersVehiclesDiesel = new J_ActivityTrackerTrips[numberOfEAPerCarType];

		J_ActivityTrackerTrips[] tripTrackersVansEV = new J_ActivityTrackerTrips[numberOfEAPerVanOrTruckType];
		J_ActivityTrackerTrips[] tripTrackersVansHydrogen = new J_ActivityTrackerTrips[numberOfEAPerVanOrTruckType];
		J_ActivityTrackerTrips[] tripTrackersVansDiesel = new J_ActivityTrackerTrips[numberOfEAPerVanOrTruckType];

		J_ActivityTrackerTrips[] tripTrackersTrucksEV = new J_ActivityTrackerTrips[numberOfEAPerVanOrTruckType];
		J_ActivityTrackerTrips[] tripTrackersTrucksHydrogen = new J_ActivityTrackerTrips[numberOfEAPerVanOrTruckType];
		J_ActivityTrackerTrips[] tripTrackersTrucksDiesel = new J_ActivityTrackerTrips[numberOfEAPerVanOrTruckType];

		//Avg distance per year per vehicle type
		double averageKMperYearCars = avgcData.avgAnnualTravelDistancePrivateCar_km(); // Or companyCar?
		double averageKMperYearVans =  avgcData.avgAnnualTravelDistanceVan_km();
		double averageKMperYearTrucks = avgcData.avgAnnualTravelDistanceTruck_km();

		for (int i = 0; i < numberOfEAPerCarType; i++){

			//Create car triptrackers
			tripTrackersVehiclesEV[i] = new J_ActivityTrackerTrips(energyModel.p_householdTripsCsv, vehicleTripsIndexNrs[i], timeParameters, timeVariables);
			//tripTrackersVehiclesHydrogen[i] = new J_ActivityTrackerTrips(energyModel.p_householdTripsCsv, vehicleTripsIndexNrs[i], timeParameters, timeVariables);
			tripTrackersVehiclesDiesel[i] = new J_ActivityTrackerTrips(energyModel.p_householdTripsCsv, vehicleTripsIndexNrs[i], timeParameters, timeVariables);

			tripTrackersVehiclesEV[i].setAnnualDistance_km(averageKMperYearCars);
			//tripTrackersVehiclesHydrogen[i].setAnnualDistance_km(averageKMperYearCars);
			tripTrackersVehiclesDiesel[i].setAnnualDistance_km(averageKMperYearCars);
		}

		for (int i = 0; i < numberOfEAPerVanOrTruckType; i++){

			//Create van triptrackers
			tripTrackersVansEV[i] = new J_ActivityTrackerTrips(energyModel.p_truckTripsCsv, i+1, timeParameters, timeVariables);
			tripTrackersVansHydrogen[i] = new J_ActivityTrackerTrips(energyModel.p_truckTripsCsv, i+1, timeParameters, timeVariables);
			tripTrackersVansDiesel[i] = new J_ActivityTrackerTrips(energyModel.p_truckTripsCsv, i+1, timeParameters, timeVariables);


			//Create truck triptrackers
			tripTrackersTrucksEV[i] = new J_ActivityTrackerTrips(energyModel.p_truckTripsCsv, i+1, timeParameters, timeVariables);
			tripTrackersTrucksHydrogen[i] = new J_ActivityTrackerTrips(energyModel.p_truckTripsCsv, i+1, timeParameters, timeVariables);
			tripTrackersTrucksDiesel[i] = new J_ActivityTrackerTrips(energyModel.p_truckTripsCsv, i+1, timeParameters, timeVariables);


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
		J_ActivityTrackerTrips[] tripTrackers = new J_ActivityTrackerTrips[numberOfEAPerCarType]; // If null: the vehicle will create a new one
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
					vehicleScaling = (orZero(companyCars.nbOfElectric()) + orZero(personalCars.nbOfElectric())) / (double) numberOfEAPerCarType;
					if (vehicleScaling < 0) {
						System.out.println("companyCars+personalCars nbOfElectric()/" + numberOfEAPerCarType + " gives negative value! " + vehicleScaling);
						vehicleScaling = 0.0;
					}

					energyConsumption_kWhpkm = avgcData.avgEVEnergyConsumptionCar_kWhpkm();
					capacityElectricity_kW = avgcData.avgEVMaxChargePowerCar_kW();
					storageCapacity_kWh = avgcData.avgEVStorageCar_kWh();
					break;

				case 1:
					//E van settings
					vehicleType = OL_VehicleType.VAN;
					tripTrackers = tripTrackersVansEV;
					vehicleScaling = orZero(nbhData.vans().nbOfElectric()) / (double) numberOfEAPerVanOrTruckType;
					if (vehicleScaling < 0) {
						System.out.println("vans().nbOfElectric()/" + numberOfEAPerVanOrTruckType + " gives negative value! " + vehicleScaling);
						vehicleScaling = 0.0;
					}

					energyConsumption_kWhpkm = avgcData.avgEVEnergyConsumptionVan_kWhpkm();
					capacityElectricity_kW = avgcData.avgEVMaxChargePowerVan_kW();
					storageCapacity_kWh = avgcData.avgEVStorageVan_kWh();
					break;

				case 2:
					//E truck settings
					vehicleType = OL_VehicleType.TRUCK;
					tripTrackers = tripTrackersTrucksEV;
					vehicleScaling = orZero(nbhData.trucks().nbOfElectric()) / (double) numberOfEAPerVanOrTruckType;
					if (vehicleScaling < 0) {
						System.out.println("trucks().nbOfElectric()/" + numberOfEAPerVanOrTruckType + " gives negative value! " + vehicleScaling);
						vehicleScaling = 0.0;
					}

					energyConsumption_kWhpkm = avgcData.avgEVEnergyConsumptionTruck_kWhpkm();
					capacityElectricity_kW = avgcData.avgEVMaxChargePowerTruck_kW();
					storageCapacity_kWh = avgcData.avgEVStorageTruck_kWh();
					break;
			}

			for (int k = 0; k < tripTrackers.length; k++) {
				//Create the vehicles
				J_EAEV EV = new J_EAEV(GC_NBH, capacityElectricity_kW, storageCapacity_kWh, stateOfCharge_r, timeParameters, energyConsumption_kWhpkm, vehicleScaling, vehicleType, tripTrackers[k]);

			}
		}

		//Een GC met EV's moet een laadmanagement hebben, anders weigert I_EnergyManagement.checkConfiguration het model.
		if (GC_NBH.f_getCurrentChargingType() == OL_ChargingAttitude.NONE) { GC_NBH.f_addChargingManagement(OL_ChargingAttitude.SIMPLE); }

		////Create the hydrogen vehicles
		for (int j = 0; j < 3; j++) {
			switch(j){
				case 0:
					//H2 car settings
					vehicleType = OL_VehicleType.CAR;
					//tripTrackers = tripTrackersVehiclesHydrogen;
					vehicleScaling = (orZero(companyCars.nbOfHydrogen()) + orZero(personalCars.nbOfHydrogen())) / (double) numberOfEAPerCarType;
					energyConsumption_kWhpkm = avgcData.avgHydrogenConsumptionCar_kWhpkm();
					//break;
					continue; // --> So no h2 cars in the model (not needed for now)

				case 1:
					//H2 van settings
					vehicleType = OL_VehicleType.VAN;
					tripTrackers = tripTrackersVansHydrogen;
					vehicleScaling = orZero(nbhData.vans().nbOfHydrogen()) / (double) numberOfEAPerVanOrTruckType;
					energyConsumption_kWhpkm = avgcData.avgHydrogenConsumptionVan_kWhpkm();
					break;

				case 2:
					//H2 truck settings
					vehicleType = OL_VehicleType.TRUCK;
					tripTrackers = tripTrackersTrucksHydrogen;
					vehicleScaling = orZero(nbhData.trucks().nbOfHydrogen()) / (double) numberOfEAPerVanOrTruckType;
					energyConsumption_kWhpkm = avgcData.avgHydrogenConsumptionTruck_kWhpkm();
					break;
			}

			for (int k = 0; k < tripTrackers.length; k++) {
				//Create the vehicles
				J_EAFuelVehicle hydrogenVehicle = new J_EAFuelVehicle(GC_NBH, energyConsumption_kWhpkm, timeParameters, vehicleScaling, vehicleType, tripTrackers[k], OL_EnergyCarriers.HYDROGEN, OL_AssetFlowCategories.hydrogenForTransport_kW);

			}
		}

		////Create the diesel vehicles
		for (int j = 0; j < 3; j++) {
			switch(j){
				case 0:
					//Diesel car settings
					vehicleType = OL_VehicleType.CAR;
					tripTrackers = tripTrackersVehiclesDiesel;
					vehicleScaling = (orZero(companyCars.nbOfDiesel()) + orZero(personalCars.nbOfDiesel()) + orZero(companyCars.nbOfGasoline()) + orZero(personalCars.nbOfGasoline()) + orZero(companyCars.nbOfHybrid()) + orZero(personalCars.nbOfHybrid())) / (double) numberOfEAPerCarType;
					energyConsumption_kWhpkm = avgcData.avgDieselConsumptionCar_kWhpkm();
					break;

				case 1:
					//Diesel van settings
					vehicleType = OL_VehicleType.VAN;
					tripTrackers = tripTrackersVansDiesel;
					vehicleScaling = (orZero(nbhData.vans().nbOfDiesel()) + orZero(nbhData.vans().nbOfGasoline()) + orZero(nbhData.vans().nbOfHybrid())) / (double) numberOfEAPerVanOrTruckType;
					energyConsumption_kWhpkm = avgcData.avgDieselConsumptionVan_kWhpkm();
					break;

				case 2:
					//Diesel truck settings
					vehicleType = OL_VehicleType.TRUCK;
					tripTrackers = tripTrackersTrucksDiesel;
					vehicleScaling = (orZero(nbhData.trucks().nbOfDiesel()) + orZero(nbhData.trucks().nbOfGasoline()) + orZero(nbhData.trucks().nbOfHybrid())) / (double) numberOfEAPerVanOrTruckType;
					energyConsumption_kWhpkm = avgcData.avgDieselConsumptionTruck_kWhpkm();
					break;
			}

			for (int k = 0; k < tripTrackers.length; k++) {
				//Create the vehicles
				J_EAFuelVehicle DieselVehicle = new J_EAFuelVehicle(GC_NBH, energyConsumption_kWhpkm, timeParameters, vehicleScaling, vehicleType, tripTrackers[k], OL_EnergyCarriers.PETROLEUM_FUEL, OL_AssetFlowCategories.petroleumFuelForTransport_kW);

			}
		}
	}
	protected void createHeatingAssets(GCNeighborhood GCNBH, GCNeighbourhoodData nbhData, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgcData, EnergyModel energyModel){
		double gasToHeat_kWhpm3 = avgcData.gas_kWhpm3() * avgcData.avgEfficiencyGasBurner_fr();

		Map<OL_Sectors, Double> heatDemandMap_kWh = new HashMap<>(Map.of(
				OL_Sectors.HOUSEHOLDS, 	nbhData.avg_house_gas_delivery_m3_p_yr() * nbhData.nbOfHouseholds() * gasToHeat_kWhpm3,
				OL_Sectors.SERVICES,    (nbhData.gasDemandSectorGI_m3() + nbhData.gasDemandSectorH_m3() + nbhData.gasDemandSectorJ_m3() + nbhData.gasDemandSectorKL_m3() + nbhData.gasDemandSectorMN_m3() + nbhData.gasDemandSectorOQ_m3() + nbhData.gasDemandSectorRU_m3()) * gasToHeat_kWhpm3,
				OL_Sectors.INDUSTRY,    nbhData.gasDemandSectorBF_m3() * gasToHeat_kWhpm3,
				OL_Sectors.AGRICULTURE, nbhData.gasDemandSectorA_m3() * gasToHeat_kWhpm3
		));

		if(sum(heatDemandMap_kWh.values(), d -> d.doubleValue()) == 0 ) {
			if(GCNBH.p_nbHouseholds != 0 && GCNBH.p_nbCompaniesTotal != 0){
				traceln("No heatdemand found for NBH ( " + GCNBH.p_gridConnectionID + " ), while there are consumers.");
			}
		}
		else {
			//Create heating management
			J_HeatingManagementNeighborhood heatingManagement = new J_HeatingManagementNeighborhood(GCNBH, energyModel.p_timeParameters, OL_GridConnectionHeatingType.CUSTOM);
			GCNBH.f_setHeatingManagement(heatingManagement);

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
			List<J_EAConsumption> gasBurnerProfiles = new ArrayList<>();

			for (OL_Sectors sector : List.of(OL_Sectors.HOUSEHOLDS, OL_Sectors.SERVICES, OL_Sectors.INDUSTRY, OL_Sectors.AGRICULTURE)) {
				String profileName = heatProfilePointerName.get(sector);
				double totalHeatDemand_kWh = heatDemandMap_kWh.get(sector);

				for (OL_GridConnectionHeatingType type : heatingManagement.getHeatAssetTypes(sector)) {

					if (type == OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP && flexElectricHeatpumpSectors.contains(sector)) {
						J_EAFlexProfile flexProfile = energyAssetCreator.f_createFlexProfileHeat(GCNBH, totalHeatDemand_kWh, profileName, energyModel);
						heatingManagement.addHeatDemandProfile(sector, type, flexProfile);
						flexProfile.setProfileScaling_fr(0);
						//Initialize scaling factor with 0; -> All heating will come from gas burner at initializiation;
					}
					else {
						J_EAConsumption profile = new J_EAConsumption(GCNBH, OL_EnergyAssetType.HEAT_DEMAND, profileName, totalHeatDemand_kWh, OL_EnergyCarriers.HEAT, energyModel.p_timeParameters, energyModel.f_findProfile(profileName));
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
			GCNBH.f_setExternalAssetManagement(new J_FlexProfileManagementDefault(GCNBH, energyModel.p_timeParameters));

			//Determine capacity thermal (2* so it will always be large enough, even with consumption - savings)
			double capacityThermal_kW = 2 * sum(gasBurnerProfiles, profile -> profile.getPeakConsumptionPower_kW());

			//Create heating assets
			new J_EAConversionGasBurner(GCNBH, capacityThermal_kW, avgcData.avgEfficiencyGasBurner_fr(), energyModel.p_timeParameters, avgcData.avgOutputTemperatureGasBurner_degC());
			new J_EAConversionHeatPump(GCNBH, capacityThermal_kW/3, avgcData.avgEfficiencyHeatpump_fr(), energyModel.p_timeParameters, avgcData.avgOutputTemperatureElectricHeatpump_degC(), energyModel.pp_ambientTemperature_degC.getCurrentValue(), 0, 1, OL_AmbientTempType.AMBIENT_AIR );
			new J_EAConversionHeatDeliverySet(GCNBH, capacityThermal_kW, avgcData.avgEfficiencyDistrictHeatingDeliverySet_fr(), energyModel.p_timeParameters, avgcData.avgOutputTemperatureDistrictHeatingDeliverySet_degC());
			new J_EAConversionHydrogenBurner(GCNBH, capacityThermal_kW, avgcData.avgEfficiencyHydrogenBurner_fr(), energyModel.p_timeParameters, avgcData.avgOutputTemperatureHydrogenBurner_degC());
			J_EAConversionHeatPump LTHeatPump = new J_EAConversionHeatPump(GCNBH, capacityThermal_kW/3, avgcData.avgEfficiencyHeatpump_fr(), energyModel.p_timeParameters, avgcData.avgOutputTemperatureElectricHeatpump_degC(), energyModel.pp_ambientTemperature_degC.getCurrentValue(), 0, 1, OL_AmbientTempType.HEAT_GRID );
			LTHeatPump.setCOP(avgcData.avgLowTempHeatGridHPCOP());

			//After the capacity sizing, so the gas burner is still sized on the full heat demand
			applyHeatingFractions(GCNBH, nbhData, heatingManagement);
		}
	}

	protected void applyHeatingFractions(GCNeighborhood GCNBH, GCNeighbourhoodData nbhData, J_HeatingManagementNeighborhood heatingManagement) {
		for (OL_Sectors sector : List.of(OL_Sectors.HOUSEHOLDS, OL_Sectors.SERVICES, OL_Sectors.INDUSTRY, OL_Sectors.AGRICULTURE)) {
			Map<OL_GridConnectionHeatingType, Double> fractions = heatingFractions(nbhData, sector);
			List<OL_GridConnectionHeatingType> supportedTypes = heatingManagement.getHeatAssetTypes(sector);

			double total = 0;
			for (Map.Entry<OL_GridConnectionHeatingType, Double> fraction : fractions.entrySet()) {
				if (fraction.getValue() != 0 && !supportedTypes.contains(fraction.getKey())) throw new RuntimeException("Heating fraction " + fraction.getKey() + " is " + fraction.getValue() + " for sector " + sector + " in NBH ( " + GCNBH.p_gridConnectionID + " ), but the heating management has no such asset for that sector.");
				total += fraction.getValue();
			}
			if (DoubleCompare.greaterThanZero(total - 1)) throw new RuntimeException("Heating fractions for sector " + sector + " in NBH ( " + GCNBH.p_gridConnectionID + " ) add up to " + total + ", which is more than 1.");

			double remainder_fr = DoubleCompare.greaterThanZero(1 - total) ? 1 - total : 0;
			Map<OL_GridConnectionHeatingType, Double> heatingMethodPct = new HashMap<>();
			for (OL_GridConnectionHeatingType type : supportedTypes){
				heatingMethodPct.put(type, orZero(fractions.get(type)) * 100);
			}
			heatingMethodPct.merge(OL_GridConnectionHeatingType.GAS_BURNER, remainder_fr * 100, Double::sum);
			heatingManagement.setHeatingMethodPct(sector, heatingMethodPct);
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
				OL_GridConnectionHeatingType.GAS_BURNER,        orZero(gasBurner_fr),
				OL_GridConnectionHeatingType.HYBRID_HEATPUMP,   orZero(hybridHeatPump_fr),
				OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, orZero(electricHeatPump_fr),
				OL_GridConnectionHeatingType.DISTRICTHEAT,      orZero(districtHeating_fr),
				OL_GridConnectionHeatingType.LT_DISTRICTHEAT,   orZero(lowTempDistrictHeating_fr)
		));
	}

	protected void addRooftopPV(GCNeighborhood GCNBH, GCNeighbourhoodData nbhData, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgcData, EnergyModel energyModel){
		//Households
		energyAssetCreator.f_addPVProductionAsset(GCNBH, "Household PV", orZero(nbhData.rooftopSolarInstalledCapacityHouses_kW()), avgcData.defaultPVOrientation(), energyModel);
		GCNBH.rooftopPVPotentialHouseholds_kW = nbhData.rooftopSolarPotentialHouses_kW() != null ? nbhData.rooftopSolarPotentialHouses_kW() :
											    Math.max(estimateRooftopPVPotentialHouseholds_kW(nbhData.nbOfHouseholds(), avgcData), orZero(nbhData.rooftopSolarInstalledCapacityHouses_kW()));

		//Companies
		energyAssetCreator.f_addPVProductionAsset(GCNBH, "large scale rooftop PV", orZero(nbhData.rooftopSolarInstalledCapacityCompanies_kW()), avgcData.defaultPVOrientation(), energyModel);
		GCNBH.rooftopPVPotentialCompanies_kW = nbhData.rooftopSolarPotentialCompanies_kW() != null ? nbhData.rooftopSolarPotentialCompanies_kW() :
											   Math.max(estimateRooftopPVPotentialCompanies_kW(nbhData.nbOfCompanyLocationsTotal(), avgcData), orZero(nbhData.rooftopSolarInstalledCapacityCompanies_kW()));
	}

	protected double estimateRooftopPVPotentialHouseholds_kW(int nbOfHouseholds, J_AVGC_data avgcData) {
		return nbOfHouseholds * avgcData.avgHousePVInstallationPower_kWp();
	}

	protected double estimateRooftopPVPotentialCompanies_kW(int nbOfCompanyLocations, J_AVGC_data avgcData) {
		return nbOfCompanyLocations * avgcData.avgUtilityPVPower_kWp();
	}


	protected void createSolarfarms(GCNeighborhood GCNBH, List<SolarfarmData> solarfarms, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgcData, EnergyModel energyModel){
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

	protected void createNBHGridBattery(GCNeighborhood GCNBH, GCNeighbourhoodData nbhData, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgcData, EnergyModel energyModel){
		//Create a battery storage that represents all the individual household batteries in a NBH
		double battery_initial_storage_capacity_kWh = 0;
		double battery_initial_power_capacity_kW = 0;
		energyAssetCreator.f_addStorage(GCNBH, battery_initial_power_capacity_kW, battery_initial_storage_capacity_kWh, OL_EnergyAssetType.STORAGE_ELECTRIC, energyModel);
		GCNBH.f_setBatteryManagement(new J_BatteryManagementSelfConsumption(GCNBH, energyModel.p_timeParameters));
	}

	protected void createCHPPlants(GCNeighborhood GCNBH, GCNeighbourhoodData nbhData, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgcData, EnergyModel energyModel){
		//Not functional yet.
	}

	private static int orZero(Integer v) { return v == null ? 0 : v; }

	private static double orZero(Double v) { return v == null ? 0.0 : v; }
}
