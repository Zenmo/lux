package energy.lux.engine.dataclasses;

import java.util.Map;

import energy.lux.engine.optionlists.OL_VehicleType;

@lombok.Builder
@lombok.AllArgsConstructor(access = lombok.AccessLevel.PRIVATE)
@lombok.NoArgsConstructor(access = lombok.AccessLevel.PRIVATE, force = true)
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class RegionScenarioData {

	//Vehicle fleet projection, keyed by scenario, year and vehicle type
	Map<String, Map<Integer, Map<OL_VehicleType, VehicleFleetData>>> vehicleFleetProjection;

	//CBS woningvoorraad
	Double percentageSingleFamilyHomes_pct;
	Double percentageRowHomes_pct;
	Double percentageCornerHomes_pct;
	Double percentageSemiDetachedHomes_pct;
	Double percentageDetachedHomes_pct;
	Double percentageMultiFamilyHomes_pct;
	Double percentageOwnerOccupied_pct;
	Double percentageRental_pct;
	Double percentageOwnedByHousingCorporation_pct;
	Double percentageOwnedByOtherLandlords_pct;
	Double percentageOwnershipUnknown_pct;
	Double percentageBuiltBefore2000_pct;
	Double percentageBuiltFrom2000_pct;
	Double percentageDistrictHeatingCBS_pct;

	//CBS gebied & adressen
	String mostCommonPostcode;
	Double coveragePercentageOfMostCommonPostcode;
	Double addressDensity;
	Integer urbanityDegree;

	//Energy averages
	Double averageElectricityFeedInHouseholds_kWhpHousehold;

	//Rooftop solar
	Double rooftopSolarRemainingPotentialCompanies_kW;
	Double rooftopSolarRemainingPotentialHouses_kW;
	Integer numberOfSolarInstallations;

	//District heating scenarios
	Double districtHeatingPrivate_h35;
	Double districtHeatingSocialHousing_h35;
	Double districtHeatingVve_h35;
	Double districtHeatingUtility_h35;
	Double districtHeatingTotal_h35;
	Double districtHeatingPrivate_h50;
	Double districtHeatingSocialHousing_h50;
	Double districtHeatingVve_h50;
	Double districtHeatingUtility_h50;
	Double districtHeatingTotal_h50;
	Double districtHeatingPrivate_totalWEQ;
	Double districtHeatingSocialHousing_totalWEQ;
	Double districtHeatingVve_totalWEQ;
	Double districtHeatingUtility_totalWEQ;
	Double districtHeatingTotal_totalWEQ;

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
	Boolean heatStrategyRealized;

	//WEQ & RES planning
	Double districtHeatingPlanned_utility_WEQ;
	Double districtHeatingPlanned_households_WEQ;
	Double total_utility_WEQ;
	Double total_households_WEQ;
	Double RESPVPlanned_kW;
	Double RESWindPlanned_kW;

	//Housing stock per dwelling type and construction period
	double[][] dwellingsPerTypeAndPeriod;
	double[][] floorArea_m2PerTypeAndPeriod;

}
