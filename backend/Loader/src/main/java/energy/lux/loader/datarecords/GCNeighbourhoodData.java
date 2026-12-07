package energy.lux.loader.datarecords;

import java.util.List;

import energy.lux.engine.dataclasses.RegionScenarioData;
import energy.lux.engine.dataclasses.VehicleFleetData;

@lombok.experimental.SuperBuilder
@lombok.Getter
@lombok.EqualsAndHashCode(callSuper = true)
@lombok.experimental.FieldDefaults(makeFinal = true, level = lombok.AccessLevel.PRIVATE)
@lombok.experimental.Accessors(fluent = true)
public final class GCNeighbourhoodData extends NeighbourhoodData {

	//Identity & geometry
	double surfaceAreaTotal_ha;
	double surfaceAreaLand_ha;
	double surfaceAreaWater_ha;
	String municipalityName;
	String municipalityCode;
	Boolean isBusinessPark;

	//Population & housing detail
	int nbOfHouseholds;
	int population;
	int housingStock;

	//Heating shares - household
	Double householdNaturalGasBurner_fr;
	Double householdHybridHeatPump_fr;
	Double householdElectricHeatPump_fr;
	Double householdDistrictHeating_fr;
	Double householdLowTempDistrictHeating_fr;

	//Heating shares - services
	Double servicesNaturalGasBurner_fr;
	Double servicesHybridHeatPump_fr;
	Double servicesElectricHeatPump_fr;
	Double servicesDistrictHeating_fr;
	Double servicesLowTempDistrictHeating_fr;

	//Heating shares - industry
	Double industryNaturalGasBurner_fr;
	Double industryHybridHeatPump_fr;
	Double industryElectricHeatPump_fr;
	Double industryDistrictHeating_fr;
	Double industryLowTempDistrictHeating_fr;

	//Heating shares - agriculture
	Double agricultureNaturalGasBurner_fr;
	Double agricultureHybridHeatPump_fr;
	Double agricultureElectricHeatPump_fr;
	Double agricultureDistrictHeating_fr;
	Double agricultureLowTempDistrictHeating_fr;

	//Grid & renewable capacity
	double gridCapacityDelivery_kW;
	double gridCapacityFeedIn_kW;

	//Rooftop solar
	Double rooftopSolarInstalledCapacityCompanies_kW;
	Double rooftopSolarInstalledCapacityHouses_kW;
	Double rooftopSolarPotentialCompanies_kW;
	Double rooftopSolarPotentialHouses_kW;

	//Production
	List<WindfarmData> windfarms;
	List<SolarfarmData> solarfarms;

	//Vehicles
	VehicleFleetData companyCars;
	VehicleFleetData personalCars;
	VehicleFleetData vans;
	VehicleFleetData trucks;
	int nbOfMotorcycles;
	Integer nbOfPublicChargingPoints;

	//GridNode
	String gridnode_id;

	//Company locations
	int nbOfCompanyLocationsTotal;
	int nbOfCompanyLocationsA;
	int nbOfCompanyLocationsBF;
	int nbOfCompanyLocationsGI;
	int nbOfCompanyLocationsHJ;
	int nbOfCompanyLocationsKL;
	int nbOfCompanyLocationsMN;
	int nbOfCompanyLocationsOQ;
	int nbOfCompanyLocationsRU;

	//Sector electricity demand
	double electricityDemandSectorA_kWh;
	double electricityDemandSectorBF_kWh;
	double electricityDemandSectorGI_kWh;
	double electricityDemandSectorH_kWh;
	double electricityDemandSectorJ_kWh;
	double electricityDemandSectorKL_kWh;
	double electricityDemandSectorMN_kWh;
	double electricityDemandSectorOQ_kWh;
	double electricityDemandSectorRU_kWh;
	// Part of the households' and services' (GI+H+KL+MN+OQ+RU) electricity that is cooling
	double electricityDemandCoolingHouseholds_kWh;
	double electricityDemandCoolingServices_kWh;

	//Sector gas demand
	double gasDemandSectorA_m3;
	double gasDemandSectorBF_m3;
	double gasDemandSectorGI_m3;
	double gasDemandSectorH_m3;
	double gasDemandSectorJ_m3;
	double gasDemandSectorKL_m3;
	double gasDemandSectorMN_m3;
	double gasDemandSectorOQ_m3;
	double gasDemandSectorRU_m3;

	//Scenario settings
	RegionScenarioData regionScenarioData;

}
