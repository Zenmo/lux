package energy.lux.engine.dataclasses;

import java.util.Map;

import energy.lux.engine.optionlists.OL_VehicleType;

@lombok.Builder
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class RegionScenarioData {

	//Vehicle fleet projection, keyed by scenario, year and vehicle type
	Map<String, Map<Integer, Map<OL_VehicleType, VehicleFleetData>>> vehicleFleetProjection;

	//CBS woningvoorraad
	double percentageSingleFamilyHomes_pct;
	Double percentageRowHomes_pct;
	Double percentageCornerHomes_pct;
	Double percentageSemiDetachedHomes_pct;
	Double percentageDetachedHomes_pct;
	double percentageMultiFamilyHomes_pct;
	double percentageOwnerOccupied_pct;
	double percentageRental_pct;
	double percentageOwnedByHousingCorporation_pct;
	double percentageOwnedByOtherLandlords_pct;
	Double percentageOwnershipUnknown_pct;
	double percentageBuiltBefore2000_pct;
	double percentageBuiltFrom2000_pct;
	Double percentageDistrictHeatingCBS_pct;

	//CBS gebied & adressen
	String mostCommonPostcode;
	double coveragePercentageOfMostCommonPostcode;
	double addressDensity;
	Integer urbanityDegree;

	//Energy averages
	Double avgElectricitFeedInHouseholds_kWhpHousehold;

	//Rooftop solar
	double rooftopSolarRemainingPotentialCompanies_kW;
	double rooftopSolarRemainingPotentialHouses_kW;
	Integer nbOfSolarInstallations;

	//District heating scenarios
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

	//WarmteTransitie plan
	String wtpActiedoelen;
	String wtpEnergiedragers;
	String wtpEnergiebronnenZOmz;
	String wtpWngCheck;
	String wtpWngTypeWnet;
	String wtpUtilCheck;

	//WarmteTransitie strategie per buurt
	String heatStrategy;
	String heatStrategyChangeHistory;
	boolean heatStrategyRealized;

	//WEQ & RES planning
	double districtHeatingPlanned_utility_WEQ;
	double districtHeatingPlanned_households_WEQ;
	double total_utility_WEQ;
	double total_households_WEQ;
	double RESPVPlanned_kW;
	double RESWindPlanned_kW;

}
