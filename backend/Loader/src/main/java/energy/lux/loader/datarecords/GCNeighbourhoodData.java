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

	//Status & flags
	boolean isBusinessPark;


	//Population & housing detail
	int nbOfHouseholds;
	int population;
	int housingStock;

	//Energy averages

	//Heating shares - household
	double householdNaturalGasBurner_fr;
	double householdHybridHeatPump_fr;
	Double householdElectricHeatPump_fr;
	double householdDistrictHeating_fr;
	double householdLowTempDistrictHeating_fr;

	//Heating shares - services
	double servicesNaturalGasBurner_fr;
	double servicesHybridHeatPump_fr;
	double servicesElectricHeatPump_fr;
	double servicesDistrictHeating_fr;
	double servicesLowTempDistrictHeating_fr;

	//Heating shares - industry
	double industryNaturalGasBurner_fr;
	double industryHybridHeatPump_fr;
	double industryElectricHeatPump_fr;
	double industryDistrictHeating_fr;
	double industryLowTempDistrictHeating_fr;

	//Heating shares - agriculture
	double agricultureNaturalGasBurner_fr;
	double agricultureHybridHeatPump_fr;
	double agricultureElectricHeatPump_fr;
	double agricultureDistrictHeating_fr;
	double agricultureLowTempDistrictHeating_fr;

	//Grid & renewable capacity
	double gridCapacityDelivery_kW;
	double gridCapacityFeedIn_kW;

	//Rooftop solar
	double rooftopSolarInstalledCapacityCompanies_kW;
	Double rooftopSolarInstalledCapacityHouses_kW;
	double rooftopSolarPotentialCompanies_kW;
	double rooftopSolarPotentialHouses_kW;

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
	double electricityDemandSectorHJ_kWh;
	double electricityDemandSectorKL_kWh;
	double electricityDemandSectorMN_kWh;
	double electricityDemandSectorOQ_kWh;
	double electricityDemandSectorRU_kWh;

	//Sector gas demand
	double gasDemandSectorA_m3;
	double gasDemandSectorBF_m3;
	double gasDemandSectorGI_m3;
	double gasDemandSectorHJ_m3;
	double gasDemandSectorKL_m3;
	double gasDemandSectorMN_m3;
	double gasDemandSectorOQ_m3;
	double gasDemandSectorRU_m3;

	//Scenario settings
	RegionScenarioData regionScenarioData;

}
