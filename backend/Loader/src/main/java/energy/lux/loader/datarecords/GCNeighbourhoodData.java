package energy.lux.loader.datarecords;

import java.util.List;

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

	//Area & address
	//String mostCommonPostcode;
	//double coveragePercentage;
	int urbanityDegree; //( ????)
	//double addressDensity;

	//Status & flags
	//String subModelStatus; // ???
	boolean isBusinessPark;
	//String heatStrategyChangeHistory;  // ???
	//boolean heatStrategyRealized;  // ???
	//OL_HeatStrategy heatStrategy // ???
	
	//Population & housing
	int nbOfHouseholds;
	int nbOfGasFreeHomes;
	int nbOfGasHomes;
	int nbOfSolarHomes;
	int nbOfElectricHeatingHomes;
	Integer nbOfPublicChargingPoints;

	//Population & housing detail
	int population;
	int housingStock; // ??? Double no?
	double percentageSingleFamilyHomes_pct;
	double percentageRowHomes_pct;
	double percentageCornerHomes_pct;
	double percentageSemiDetachedHomes_pct;
	double percentageDetachedHomes_pct;
	double percentageMultiFamilyHomes_pct;
	double percentageOwnerOccupied_pct;
	double percentageRental_pct;
	double percentageOwnedByHousingCorporation_pct;
	double percentageOwnedByOtherLandlords_pct;
	Double percentageOwnershipUnknown_pct;
	double percentageBuiltBefore2000_pct;
	double percentageBuiltFrom2000_pct;
	double percentageDistrictHeatingCBS_pct;

	//Energy averages
	double avgElectricitFeedInHouseholds_kWhpHousehold; // ?? Wat doen we hier mee?

	//Heating shares - household
	double householdNaturalGasBurner;
	double householdHybridHeatPump;
	Double householdElectricHeatPump;
	double householdDistrictHeating;
	double householdLowTempDistrictHeating;

	//Heating shares - services
	double servicesNaturalGasBurner;
	double servicesHybridHeatPump;
	double servicesElectricHeatPump;
	double servicesDistrictHeating;
	double servicesLowTempDistrictHeating;

	//Heating shares - industry
	double industryNaturalGasBurner;
	double industryHybridHeatPump;
	double industryElectricHeatPump;
	double industryDistrictHeating;
	double industryLowTempDistrictHeating;

	//Heating shares - agriculture
	double agricultureNaturalGasBurner;
	double agricultureHybridHeatPump;
	double agricultureElectricHeatPump;
	double agricultureDistrictHeating;
	double agricultureLowTempDistrictHeating;

	//Grid & renewable capacity
	double gridCapacityDelivery_kW;
	double gridCapacityFeedIn_kW;

	//Rooftop solar
	double rooftopSolarInstalledCapacityLargeScale_kW;
	Double rooftopSolarInstalledCapacitySmallScale_kW;
	double rooftopSolarPotentialLargeScale_kW;
	double rooftopSolarPotentialSmallScale_kW;
	//double rooftopSolarRemainingPotentialLargeScale_kW; // Kan met hier boven berekend worden toch?
	//double rooftopSolarRemainingPotentialSmallScale_kW; // Kan met hier boven berekend worden toch?
	Integer nbOfSolarInstallations;//??
	double solarWoningen_kWp;//??

	//Production
	List<WindfarmData> windfarms;
	List<SolarfarmData> solarfarms;

	//Vehicles detail
	Integer numberOfEVCars;
	Integer numberOfEVVans;
	Integer numberOfEVTrucks;
	int nbOfGasolineCars;
	int nbOfOtherFuelCars; //??
	int nbOfMotorcycles; // ??

	//Vehicles - electric
	Integer nbOfElectricCars;
	Integer nbOfElectricVans;
	Integer nbOfElectricTrucks;

	//Vehicles - hydrogen
	int nbOfHydrogenCars;
	int nbOfHydrogenVans;
	int nbOfHydrogenTrucks;

	//Vehicles - diesel
	int nbOfDieselCars;
	int nbOfDieselVans;
	int nbOfDieselTrucks;

	//Vehicles - hybrid
	Integer nbOfHybridCars;
	int nbOfHybridVans;
	int nbOfHybridTrucks;

	//Bedrijfswagens uncertainty range ( ????)
	//int bestelautosOndergrens;
	//int bestelautosBovengrens;
	//int vrachtautosOndergrens;
	//int vrachtautosBovengrens;

	//Data quality
	boolean dataFilledFromMunicipalityAverage;

	//GridNode
	String gridnode_id;
	//String voedingsgebiedId;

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

	//????
	boolean energyDemandSectorEquallyDistributed;

	////Scenario settings?? -> I prefer scenarios to be in project specific things.
	//District heating scenarios (???) -> I prefer scenarios to be in project specific things.
	double districtHeatingPrivate_h35;
	double districtHeatingSocialHousing_h35;
	double districtHeatingVve_h35;
	double districtHeatingUtility_h35;
	double districtHeatingTotal_h35;
	double districtHeatingPrivate_h50;
	double districtHeatingSocialHousing_h50;
	double districtHeatingVve_h50;
	double districtHeatingUtility_h50;
	double districtHeatingTotal_h50;
	double districtHeatingPrivate_totWEQ;
	double districtHeatingSocialHousing_totWEQ;
	double districtHeatingVve_totWEQ;
	double districtHeatingUtility_totWEQ;
	double districtHeatingTotal_totWEQ;

	//WarmteTransitie plan (???) -> I prefer scenarios to be in project specific things.
	String wtpActiedoelen;
	String wtpEnergiedragers;
	String wtpEnergiebronnenZOmz;
	String wtpWngCheck;
	String wtpWngTypeWnet;
	String wtpUtilCheck;

	//WEQ & RES planning (???) -> I prefer scenarios to be in project specific things.
	double districtHeatingPlanned_utility_WEQ;
	double districtHeatingPlanned_households_WEQ;
	double total_utility_WEQ;
	double total_households_WEQ;
	double RESPVPlanned_kW;
	double RESWindPlanned_kW;

}
