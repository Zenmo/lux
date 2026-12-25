package energy.lux.uiservices.scenarios.regionscenarioutil;

import static com.anylogic.engine.Utilities.roundToInt;
import static com.anylogic.engine.Utilities.traceln;

import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.energyassets.EAProduction;
import energy.lux.engine.dataclasses.AverageGCData;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.optionlists.OL_BatteryOperationMode;
import energy.lux.engine.optionlists.OL_ChargingAttitude;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.utils.NullUtil;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

public final class ETMScenarioSettingsBuilder {

	private static final double DEFAULT_NEW_DWELLING_M2 = 100;

	private ETMScenarioSettingsBuilder() {
	}

	public static Map<String, GCNBHScenarioSettings> build(ETMScenarioData etm, Collection<GCNeighborhood> neighborhoods, AverageGCData avgc_data) {
		Map<String, GCNBHScenarioSettings> settings = new LinkedHashMap<>();
		for (GCNeighborhood nbh : neighborhoods) {
			settings.put(nbh.gridConnectionID, build(nbh, neighborhoods, etm, avgc_data));
		}
		return settings;
	}

	public static GCNBHScenarioSettings build(GCNeighborhood nbh, Collection<GCNeighborhood> scope, ETMScenarioData etm, AverageGCData avgc_data) {
		double scenarioPeriod = etm.endYear() - etm.startYear();

		//Generation
		double householdsPV_share = shareOf(nbh, scope, x -> x.rooftopPVPotentialHouseholds_kW);
		double buildingsPV_share = shareOf(nbh, scope, x -> x.rooftopPVPotentialCompanies_kW);
		double solarFieldTarget_kW = (etm.capacity_of_energy_power_solar_pv_solar_radiation() + etm.capacity_of_energy_battery_solar_pv_solar_radiation()) * 1000;
		double windTarget_kW = (etm.capacity_of_energy_power_wind_turbine_inland() + etm.capacity_of_energy_battery_wind_turbine_inland()) * 1000;
		double solarOnLandPower_kW = extraForTarget(nbh, scope, solarFieldTarget_kW, ETMScenarioSettingsBuilder::existingSolarField_kW, ETMScenarioSettingsBuilder::plannedSolarField_kW);
		double windPower_kW = extraForTarget(nbh, scope, windTarget_kW, ETMScenarioSettingsBuilder::existingWind_kW, ETMScenarioSettingsBuilder::plannedWind_kW);
		double rooftopPV_households_kW = 0;
		if (householdsPV_share > 0) {
			rooftopPV_households_kW = etm.capacity_of_households_solar_pv_solar_radiation() * 1000 * householdsPV_share;
		}
		double rooftopPV_companies_kW = 0;
		if (buildingsPV_share > 0) {
			rooftopPV_companies_kW = etm.capacity_of_buildings_solar_pv_solar_radiation() * 1000 * buildingsPV_share;
		}

		//Agriculture
		double electricitySavings_agriculture_fr = 1 - Math.pow(1 + etm.agriculture_useful_demand_electricity_percPerYear() / 100, scenarioPeriod);
		double heatSavings_agriculture_fr = clampSavings(1 - Math.pow(1 + etm.agriculture_useful_demand_useable_heat_percPerYear() / 100, scenarioPeriod), "heatSavings_agriculture_fr", nbh);
		double districtHeating_agriculture_fr = (etm.agriculture_final_demand_ht_central_steam_hot_water_share() + etm.agriculture_final_demand_mt_central_steam_hot_water_share()) / 100;
		double naturalGasBurner_agriculture_fr = (etm.agriculture_burner_network_gas_share() + etm.agriculture_burner_hydrogen_share() + etm.agriculture_burner_wood_pellets_share() + etm.agriculture_burner_crude_oil_share() + etm.agriculture_final_demand_local_steam_hot_water_share()) / 100;
		double hybridHeatPump_agriculture_fr = 0;
		double electricHeatPump_agriculture_fr = (etm.agriculture_heatpump_water_water_electricity_share() + etm.agriculture_heatpump_water_water_ts_electricity_share() + etm.agriculture_geothermal_share()) / 100;
		checkFractionsSumTo100("heating methods for agriculture from ETM", naturalGasBurner_agriculture_fr, hybridHeatPump_agriculture_fr, electricHeatPump_agriculture_fr, districtHeating_agriculture_fr);

		//Industry savings
		double wElecFert = etm.getPresentDemand_TJ("industry_final_demand_for_chemical_fertilizers_electricity");
		double wElecChem = etm.getPresentDemand_TJ("industry_final_demand_for_chemical_other_electricity");
		double wElecFood = etm.getPresentDemand_TJ("industry_final_demand_for_other_food_electricity");
		double wElecPaper = etm.getPresentDemand_TJ("industry_final_demand_for_other_paper_electricity");
		double wElecOther = etm.getPresentDemand_TJ("industry_final_demand_for_other_non_specified_electricity");
		double wHeatFert = etm.getPresentDemand_TJ("industry_useful_demand_for_chemical_fertilizers_useable_heat");
		double wHeatChem = etm.getPresentDemand_TJ("industry_useful_demand_for_chemical_other_useable_heat");
		double wHeatFood = etm.getPresentDemand_TJ("industry_useful_demand_for_other_food_useable_heat");
		double wHeatPaper = etm.getPresentDemand_TJ("industry_useful_demand_for_other_paper_useable_heat");
		double wHeatOther = etm.getPresentDemand_TJ("industry_useful_demand_for_other_non_specified_useable_heat");
		double fFert = etm.industry_useful_demand_for_chemical_fertilizers() / 100;
		double fChem = etm.industry_useful_demand_for_chemical_other() / 100;
		double fFood = etm.industry_useful_demand_for_other_food() / 100;
		double fPaper = etm.industry_useful_demand_for_other_paper() / 100;
		double fOther = etm.industry_useful_demand_for_aggregated_other_energetic() / 100;
		double industryElectricityRemaining_fr = (wElecFert * fFert + wElecChem * fChem + wElecFood * fFood + wElecPaper * fPaper + wElecOther * fOther) / (wElecFert + wElecChem + wElecFood + wElecPaper + wElecOther);
		double industryHeatRemaining_fr = (wHeatFert * fFert + wHeatChem * fChem + wHeatFood * fFood + wHeatPaper * fPaper + wHeatOther * fOther) / (wHeatFert + wHeatChem + wHeatFood + wHeatPaper + wHeatOther);
		double electricitySavings_industry_fr = 1 - industryElectricityRemaining_fr;
		double heatDemandGrowth_industry_fr = Math.max(1.0, industryHeatRemaining_fr);
		double heatSavings_industry_fr = clampSavings(1 - industryHeatRemaining_fr / heatDemandGrowth_industry_fr, "heatSavings_industry_fr", nbh);

		//Industry heating
		double fertilizersGasBurner_fr = (etm.industry_chemicals_fertilizers_burner_coal_share() + etm.industry_chemicals_fertilizers_burner_crude_oil_share() + etm.industry_chemicals_fertilizers_burner_network_gas_share() + etm.industry_chemicals_fertilizers_burner_wood_pellets_share()) / 100;
		double fertilizersHydrogen_fr = etm.industry_chemicals_fertilizers_burner_hydrogen_share() / 100;
		double fertilizersElectric_fr = 0;
		double fertilizersDistrictHeating_fr = etm.industry_final_demand_for_chemical_fertilizers_steam_hot_water_share() / 100;

		double chemOtherGasBurner_fr = (etm.industry_chemicals_other_burner_bionaphtha_share() + etm.industry_chemicals_other_burner_coal_share() + etm.industry_chemicals_other_burner_crude_oil_share() + etm.industry_chemicals_other_burner_naphtha_share() + etm.industry_chemicals_other_burner_network_gas_share() + etm.industry_chemicals_other_burner_wood_pellets_share()) / 100;
		double chemOtherHydrogen_fr = etm.industry_chemicals_other_burner_hydrogen_share() / 100;
		double chemOtherElectric_fr = (etm.industry_chemicals_other_heater_electricity_share() + etm.industry_chemicals_other_heatpump_water_water_electricity_share() + etm.industry_chemicals_other_steam_recompression_electricity_share()) / 100;
		double chemOtherDistrictHeating_fr = etm.industry_final_demand_for_chemical_other_steam_hot_water_share() / 100;

		double otherFoodGasBurner_fr = (etm.industry_other_food_burner_coal_share() + etm.industry_other_food_burner_crude_oil_share() + etm.industry_other_food_burner_network_gas_share() + etm.industry_other_food_burner_wood_pellets_share()) / 100;
		double otherFoodHydrogen_fr = etm.industry_other_food_burner_hydrogen_share() / 100;
		double otherFoodElectric_fr = etm.industry_other_food_heater_electricity_share() / 100;
		double otherFoodDistrictHeating_fr = etm.industry_final_demand_for_other_food_steam_hot_water_share() / 100;

		double otherPaperGasBurner_fr = (etm.industry_other_paper_burner_coal_share() + etm.industry_other_paper_burner_crude_oil_share() + etm.industry_other_paper_burner_network_gas_share() + etm.industry_other_paper_burner_wood_pellets_share()) / 100;
		double otherPaperHydrogen_fr = etm.industry_other_paper_burner_hydrogen_share() / 100;
		double otherPaperElectric_fr = etm.industry_other_paper_heater_electricity_share() / 100;
		double otherPaperDistrictHeating_fr = etm.industry_final_demand_for_other_paper_steam_hot_water_share() / 100;

		double aggregatedOtherGasBurner_fr = (etm.industry_aggregated_other_industry_coal_share_energetic() + etm.industry_aggregated_other_industry_crude_oil_share_energetic() + etm.industry_aggregated_other_industry_network_gas_share_energetic() + etm.industry_aggregated_other_industry_wood_pellets_share_energetic() + etm.industry_aggregated_other_industry_cokes_share_energetic()) / 100;
		double aggregatedOtherHydrogen_fr = etm.industry_aggregated_other_industry_hydrogen_share_energetic() / 100;
		double aggregatedOtherElectric_fr = etm.industry_aggregated_other_industry_electricity_share() / 100;
		double aggregatedOtherDistrictHeating_fr = etm.industry_aggregated_other_industry_useable_heat_share() / 100;

		double refineriesGasBurner_fr = (etm.industry_chemicals_refineries_burner_coal_share() + etm.industry_chemicals_refineries_burner_crude_oil_share() + etm.industry_chemicals_refineries_burner_network_gas_share() + etm.industry_chemicals_refineries_burner_wood_pellets_share()) / 100;
		double refineriesHydrogen_fr = etm.industry_chemicals_refineries_burner_hydrogen_share() / 100;
		double refineriesElectric_fr = 0;
		double refineriesDistrictHeating_fr = etm.industry_final_demand_for_chemical_refineries_steam_hot_water_share() / 100;

		double naturalGasBurner_industry_fr = (fertilizersGasBurner_fr + chemOtherGasBurner_fr + otherFoodGasBurner_fr + otherPaperGasBurner_fr + aggregatedOtherGasBurner_fr + refineriesGasBurner_fr) / 6;
		double hybridHeatPump_industry_fr = 0;
		double hydrogenConsumptionFractionOfHeatConsumption_industry_fr = (fertilizersHydrogen_fr + chemOtherHydrogen_fr + otherFoodHydrogen_fr + otherPaperHydrogen_fr + aggregatedOtherHydrogen_fr + refineriesHydrogen_fr) / 6;
		double electricHeatPump_industry_fr = (fertilizersElectric_fr + chemOtherElectric_fr + otherFoodElectric_fr + otherPaperElectric_fr + aggregatedOtherElectric_fr + refineriesElectric_fr) / 6;
		double districtHeating_industry_fr = (fertilizersDistrictHeating_fr + chemOtherDistrictHeating_fr + otherFoodDistrictHeating_fr + otherPaperDistrictHeating_fr + aggregatedOtherDistrictHeating_fr + refineriesDistrictHeating_fr) / 6;
		checkFractionsSumTo100("heating methods for industry from ETM", naturalGasBurner_industry_fr, hybridHeatPump_industry_fr, electricHeatPump_industry_fr, districtHeating_industry_fr, hydrogenConsumptionFractionOfHeatConsumption_industry_fr);

		//Area stock
		double popFactor = etm.getPopulationGrowthFactor(etm.getAreaTotal("number_of_inhabitants"));
		double buildingsPresent = etm.getAreaTotal("present_number_of_buildings");
		double buildingsStockFactor = etm.getBuildingsStockFactor(buildingsPresent);

		//Services
		double servicesElecRemaining_fr = etm.getGqueryRatioWithout("buildings_final_demand_for_electricity_excluding_space_heating", "electricity_used_for_cooling_in_buildings");
		if (Double.isNaN(servicesElecRemaining_fr)) {
			servicesElecRemaining_fr = Math.pow(1 + (etm.buildings_useful_demand_appliances() + etm.buildings_useful_demand_lighting()) / 2 / 100, scenarioPeriod);
		}
		double electricitySavings_services_fr = 1 - servicesElecRemaining_fr;
		double servicesCoolingRemaining_fr = etm.getGqueryRatio("electricity_used_for_cooling_in_buildings");
		if (Double.isNaN(servicesCoolingRemaining_fr)) {
			servicesCoolingRemaining_fr = Math.pow(1 + etm.buildings_useful_demand_cooling() / 100, scenarioPeriod);
		}
		double buildingsHeatFactor = etm.getBuildingsSpaceHeatFactor(buildingsPresent, etm.getAreaTotal("typical_useful_demand_for_space_heating_buildings_present"), etm.getAreaTotal("typical_useful_demand_for_space_heating_buildings_future"), etm.getGqueryPresent("buildings_useful_demand_for_space_heating") / 3.6, etm.getAreaTotal("area_per_building_residence_equivalent"));
		double heatDemandGrowth_services_fr = buildingsStockFactor;
		double heatSavings_services_fr = clampSavings(buildingsStockFactor > 0 ? 1 - buildingsHeatFactor / buildingsStockFactor : 0, "heatSavings_services_fr", nbh);
		double electricitySavings_ict_fr = 1 - etm.industry_useful_demand_for_other_ict() / 100;

		double districtHeating_services_fr = (etm.buildings_space_heater_district_heating_mt_steam_hot_water_share() + etm.buildings_space_heater_district_heating_ht_steam_hot_water_share() + etm.buildings_space_heater_district_heating_lt_steam_hot_water_share()) / 100;
		double naturalGasBurner_services_fr = (etm.buildings_space_heater_network_gas_share() + etm.buildings_space_heater_combined_hydrogen_share() + etm.buildings_space_heater_wood_pellets_share() + etm.buildings_space_heater_coal_share() + etm.buildings_space_heater_crude_oil_share() + etm.buildings_space_heater_heatpump_air_water_network_gas_share()) / 100;
		double hybridHeatPump_services_fr = (etm.buildings_space_heater_hybrid_heatpump_air_water_electricity_share() + etm.buildings_space_heater_hybrid_hydrogen_heatpump_air_water_electricity_share() + etm.buildings_space_heater_hybrid_crude_oil_heatpump_air_water_electricity_share()) / 100;
		double electricHeatPump_services_fr = (etm.buildings_space_heater_heatpump_air_water_electricity_share() + etm.buildings_space_heater_collective_heatpump_water_water_ts_electricity_share() + etm.buildings_space_heater_heatpump_surface_water_water_ts_electricity_share() + etm.buildings_space_heater_electricity_share()) / 100;
		checkFractionsSumTo100("heating methods for services from ETM", naturalGasBurner_services_fr, hybridHeatPump_services_fr, electricHeatPump_services_fr, districtHeating_services_fr);

		//Company vehicles
		double vanCount = vehicleCount(nbh, OL_EnergyAssetType.ELECTRIC_VAN, OL_EnergyAssetType.HYDROGEN_VAN, OL_EnergyAssetType.PETROLEUM_FUEL_VAN);
		double truckCount = vehicleCount(nbh, OL_EnergyAssetType.ELECTRIC_TRUCK, OL_EnergyAssetType.HYDROGEN_TRUCK, OL_EnergyAssetType.PETROLEUM_FUEL_TRUCK);
		double totalCompanyVehicles = vanCount + truckCount;
		double truckKmRemaining_fr = Math.pow(1 + etm.transport_useful_demand_freight_tonne_kms() / 100, scenarioPeriod);
		double vanKmRemaining_fr = Math.pow(1 + etm.transport_useful_demand_passenger_kms() / 100, scenarioPeriod);
		double mobilitySavings_companies_fr = totalCompanyVehicles > 0 ? 1 - (truckKmRemaining_fr * truckCount + vanKmRemaining_fr * vanCount) / totalCompanyVehicles : 0;

		double electricVans_companies_pct = etm.transport_van_using_electricity_share();
		double hydrogenVans_companies_pct = etm.transport_van_using_hydrogen_share();
		double dieselVans_companies_pct = etm.transport_van_using_diesel_mix_share() + etm.transport_van_using_gasoline_mix_share() + etm.transport_van_using_compressed_natural_gas_share() + etm.transport_van_using_lpg_share();
		checkPercentagesSumTo100("vans for companies from ETM", electricVans_companies_pct, hydrogenVans_companies_pct, dieselVans_companies_pct);

		double electricTrucks_companies_pct = etm.transport_truck_using_electricity_share();
		double hydrogenTrucks_companies_pct = etm.transport_truck_using_hydrogen_share();
		double dieselTrucks_companies_pct = etm.transport_truck_using_diesel_mix_share() + etm.transport_truck_using_gasoline_mix_share() + etm.transport_truck_using_compressed_natural_gas_share() + etm.transport_truck_using_lng_mix_share();
		checkPercentagesSumTo100("trucks for companies from ETM", electricTrucks_companies_pct, hydrogenTrucks_companies_pct, dieselTrucks_companies_pct);

		//Households
		double mobilitySavings_households_fr = 1 - Math.pow(1 + etm.transport_useful_demand_passenger_kms() / 100, scenarioPeriod);

		double householdElecRemaining_fr = etm.getGqueryRatioWithout("households_final_demand_for_electricity_excluding_space_heating_and_hot_water", "electricity_used_for_cooling_in_households");
		if (Double.isNaN(householdElecRemaining_fr)) {
			double wAppliances = etm.getPresentDemand_TJ("households_final_demand_for_appliances_electricity");
			double wLighting = etm.getPresentDemand_TJ("households_final_demand_for_lighting_electricity");
			double wCooking = etm.getPresentDemand_TJ("households_final_demand_for_cooking_electricity");
			double wTotal = wAppliances + wLighting + wCooking;
			householdElecRemaining_fr = popFactor * (wAppliances * Math.pow(1 + etm.households_useful_demand_electric_appliances() / 100, scenarioPeriod) + wLighting * Math.pow(1 + etm.households_useful_demand_lighting() / 100, scenarioPeriod) + wCooking * Math.pow(1 + etm.households_useful_demand_cooking_per_person() / 100, scenarioPeriod)) / wTotal;
		}
		double householdCoolingRemaining_fr = etm.getGqueryRatio("electricity_used_for_cooling_in_households");
		if (Double.isNaN(householdCoolingRemaining_fr)) {
			householdCoolingRemaining_fr = popFactor * Math.pow(1 + etm.households_useful_demand_for_cooling() / 100, scenarioPeriod);
		}

		double gasSpaceHeating = etm.getPresentDemand_TJ("households_final_demand_for_space_heating_network_gas");
		double gasHotWater = etm.getPresentDemand_TJ("households_final_demand_for_hot_water_network_gas");
		double gasCooking = etm.getPresentDemand_TJ("households_final_demand_for_cooking_network_gas");
		double gasTotal = gasSpaceHeating + gasHotWater + gasCooking;
		double sh = gasSpaceHeating / gasTotal;
		double ck = gasCooking / gasTotal;
		double hw = 1 - sh - ck;
		double hotWaterTrend = Math.pow(1 + etm.households_useful_demand_hot_water_share() / 100, scenarioPeriod);
		double cookingTrend = Math.pow(1 + etm.households_useful_demand_cooking_per_person() / 100, scenarioPeriod);
		double[][] areaDwellings = etm.getAreaDwellings();
		double[][] areaIntensity = etm.getAreaIntensity();
		double[][] remaining = etm.getHouseholdRemainingFraction(areaDwellings);
		double[] newPerExisting = etm.getNewDwellingsPerExistingDwelling(areaDwellings);
		double[][] dwellings = nbh.regionScenarioData.dwellingsPerTypeAndPeriod();
		double[][] floorArea_m2 = nbh.regionScenarioData.floorArea_m2PerTypeAndPeriod();
		if (dwellings == null || floorArea_m2 == null) {
			dwellings = areaDwellings;
			floorArea_m2 = areaDwellings;
		}
		double dwellingFactor = projectedDwellingFactor(dwellings, remaining, newPerExisting);
		double spaceHeatFactor = projectedSpaceHeatFactor(dwellings, floorArea_m2, areaIntensity, etm.getHouseholdSpaceHeatRelativeChange(), remaining, newPerExisting);
		double spaceHeatFactorNoInsulation = projectedSpaceHeatFactor(dwellings, floorArea_m2, areaIntensity, unitMatrix(), remaining, newPerExisting);
		double heatDemandGrowth_households_fr = sh * spaceHeatFactorNoInsulation + (hw + ck) * popFactor;
		double totalHeat_fr = sh * spaceHeatFactor + hw * popFactor * hotWaterTrend + ck * popFactor * cookingTrend;
		double heatSavings_households_fr = clampSavings(heatDemandGrowth_households_fr > 0 ? 1 - totalHeat_fr / heatDemandGrowth_households_fr : 0, "heatSavings_households_fr", nbh);
		double areaDwellingFactor = etm.getAreaDwellingFactor(areaDwellings);
		if (areaDwellingFactor > 0) {
			householdElecRemaining_fr *= dwellingFactor / areaDwellingFactor;
			householdCoolingRemaining_fr *= dwellingFactor / areaDwellingFactor;
		}
		double electricitySavings_households_fr = 1 - householdElecRemaining_fr;

		double districtHeating_households_fr = (etm.households_heater_district_heating_mt_steam_hot_water_share() + etm.households_heater_district_heating_ht_steam_hot_water_share() + etm.households_heater_district_heating_lt_steam_hot_water_share()) / 100;
		double naturalGasBurner_households_fr = (etm.households_heater_network_gas_share() + etm.households_heater_combined_hydrogen_share() + etm.households_heater_combined_network_gas_share() + etm.households_heater_wood_pellets_share() + etm.households_heater_coal_share() + etm.households_heater_crude_oil_share()) / 100;
		double hybridHeatPump_households_fr = (etm.households_heater_hybrid_heatpump_air_water_electricity_share() + etm.households_heater_hybrid_hydrogen_heatpump_air_water_electricity_share() + etm.households_heater_hybrid_crude_oil_heatpump_air_water_electricity_share()) / 100;
		double electricHeatPump_households_fr = (etm.households_heater_heatpump_air_water_electricity_share() + etm.households_heater_heatpump_ground_water_electricity_share() + etm.households_heater_heatpump_pvt_electricity_share() + etm.households_heater_heatpump_surface_water_water_ts_electricity_share() + etm.households_heater_electricity_share()) / 100;
		checkFractionsSumTo100("heating methods for households from ETM", naturalGasBurner_households_fr, hybridHeatPump_households_fr, electricHeatPump_households_fr, districtHeating_households_fr);

		double electricCars_households_pct = etm.transport_car_using_electricity_share();
		double dieselCars_households_pct = etm.transport_car_using_diesel_mix_share() + etm.transport_car_using_gasoline_mix_share() + etm.transport_car_using_compressed_natural_gas_share();
		checkPercentagesSumTo100("passenger cars fuel source from ETM", electricCars_households_pct, dieselCars_households_pct, etm.transport_car_using_hydrogen_share());

		//Flexibility
		boolean curtailment = etm.curtailment_of_households_solar_pv_solar_radiation() + etm.curtailment_of_buildings_solar_pv_solar_radiation() + etm.curtailment_of_energy_power_solar_pv_solar_radiation() > 0;
		OL_ChargingAttitude chargingAttitude = OL_ChargingAttitude.SIMPLE;
		boolean V2GActive = false;
		if (etm.transport_car_using_electricity_availability() > 0) {
			chargingAttitude = OL_ChargingAttitude.BALANCE_LOCAL;
			V2GActive = true;
		} else if (etm.transport_car_using_electricity_custom_profile_charging_share() > 0) {
			chargingAttitude = OL_ChargingAttitude.BALANCE_LOCAL;
		}
		double householdBatteries = nbh.numberOfHouseholds * dwellingFactor * etm.households_flexibility_p2p_electricity_market_penetration() / 100;
		double totalHouseholdBatteryCapacity_kWh = householdBatteries * etm.getHouseholdBatteryStorage_kWh();
		//MV and flow batteries of the ETM, divided over the neighbourhoods by share of households (as in the AnyLogic model).
		double households_share = shareOf(nbh, scope, x -> x.numberOfHouseholds);
		double gridBatteryCapacity_kWh = households_share * etm.getMVBatteryStorage_kWh();
		double gridBatteryPower_kW = households_share * etm.getMVBatteryPower_kW();
		double gridBatteryRoundTripEfficiency_fr = etm.getMVBatteryRoundTripEfficiency_fr();
		//The neighbourhood battery holds the MV batteries and the home batteries, and follows the ETM's steering of the MV batteries.
		//Also without MV batteries, when it holds only home batteries: their own ETM steering is not mapped yet.
		OL_BatteryOperationMode gridBatteryOperationMode = operationMode(etm.mvBatteriesUseForecast());
		double flowBatteryCapacity_kWh = households_share * etm.getFlowBatteryStorage_kWh();
		double flowBatteryPower_kW = households_share * etm.getFlowBatteryPower_kW();
		double flowBatteryRoundTripEfficiency_fr = etm.getFlowBatteryRoundTripEfficiency_fr();
		OL_BatteryOperationMode flowBatteryOperationMode = operationMode(etm.flowBatteriesUseForecast());
		//COP threshold of ETM is too low -> Hardcoded override for now
		//double hybridHeatPumpCOPThreshold = etm.getHybridHeatPumpCOPCutoff();
		double hybridHeatPumpCOPThreshold = 2.74;

		//Grid capacity
		double minConnectionCapacityDelivery_kW = 1000000;
		double baseLoad_kW = baseLoad_kW(nbh, dwellingFactor);
		double gridCapacityDelivery_kW = Math.max(minConnectionCapacityDelivery_kW, baseLoad_kW);
		double gridCapacityFeedIn_kW = gridCapacityFeedIn_kW(nbh, baseLoad_kW, rooftopPV_households_kW, rooftopPV_companies_kW, solarOnLandPower_kW, windPower_kW);

		return GCNBHScenarioSettings.builder().scenario(etm.scenarioVariant()).hasValuesSet(true).gridCapacityDelivery_kW(gridCapacityDelivery_kW).gridCapacityFeedIn_kW(gridCapacityFeedIn_kW).gridCapacityDelivery_kW_visual(gridCapacityDelivery_kW).heatSavings_households_fr(heatSavings_households_fr).heatDemandGrowth_households_fr(heatDemandGrowth_households_fr).electricitySavings_households_fr(electricitySavings_households_fr).coolingDemandGrowth_households_fr(householdCoolingRemaining_fr).mobilitySavings_households_fr(mobilitySavings_households_fr).naturalGasBurner_households_fr(naturalGasBurner_households_fr).electricHeatPump_households_fr(electricHeatPump_households_fr).hybridHeatPump_households_fr(hybridHeatPump_households_fr).districtHeating_households_fr(districtHeating_households_fr).electricCars_households_pct(electricCars_households_pct).dieselCars_households_pct(dieselCars_households_pct).rooftopPV_households_kW(rooftopPV_households_kW).heatSavings_agriculture_fr(heatSavings_agriculture_fr).electricitySavings_agriculture_fr(electricitySavings_agriculture_fr).naturalGasBurner_agriculture_fr(naturalGasBurner_agriculture_fr).electricHeatPump_agriculture_fr(electricHeatPump_agriculture_fr).hybridHeatPump_agriculture_fr(hybridHeatPump_agriculture_fr).districtHeating_agriculture_fr(districtHeating_agriculture_fr).heatSavings_industry_fr(heatSavings_industry_fr).heatDemandGrowth_industry_fr(heatDemandGrowth_industry_fr).electricitySavings_industry_fr(electricitySavings_industry_fr).naturalGasBurner_industry_fr(naturalGasBurner_industry_fr).electricHeatPump_industry_fr(electricHeatPump_industry_fr).hybridHeatPump_industry_fr(hybridHeatPump_industry_fr).districtHeating_industry_fr(districtHeating_industry_fr).hydrogenConsumptionFractionOfHeatConsumption_industry_fr(hydrogenConsumptionFractionOfHeatConsumption_industry_fr).heatSavings_services_fr(heatSavings_services_fr).heatDemandGrowth_services_fr(heatDemandGrowth_services_fr).electricitySavings_services_fr(electricitySavings_services_fr).coolingDemandGrowth_services_fr(servicesCoolingRemaining_fr).electricitySavings_ict_fr(electricitySavings_ict_fr).naturalGasBurner_services_fr(naturalGasBurner_services_fr).electricHeatPump_services_fr(electricHeatPump_services_fr).hybridHeatPump_services_fr(hybridHeatPump_services_fr).districtHeating_services_fr(districtHeating_services_fr).mobilitySavings_companies_fr(mobilitySavings_companies_fr).electricVans_companies_pct(electricVans_companies_pct).dieselVans_companies_pct(dieselVans_companies_pct).hydrogenVans_companies_pct(hydrogenVans_companies_pct).electricTrucks_companies_pct(electricTrucks_companies_pct).dieselTrucks_companies_pct(dieselTrucks_companies_pct).hydrogenTrucks_companies_pct(hydrogenTrucks_companies_pct).rooftopPV_companies_kW(rooftopPV_companies_kW).solarOnLandPower_kW(solarOnLandPower_kW).windPower_kW(windPower_kW).curtailment(curtailment).chargingAttitude(chargingAttitude).V2GActive(V2GActive).avgCarsAvailableForV2G_fr(etm.transport_car_using_electricity_availability() / 100.0).avgV2GBatteryCapacityAvailable_fr(1).totalHouseholdBatteryCapacity_kWh(totalHouseholdBatteryCapacity_kWh).batteryStoragePerHousehold_kWh(etm.getHouseholdBatteryStorage_kWh()).batteryPowerPerHousehold_kW(etm.getHouseholdBatteryPower_kW()).householdBatteryRoundTripEfficiency_fr(etm.getHouseholdBatteryRoundTripEfficiency_fr()).gridBatteryCapacity_kWh(gridBatteryCapacity_kWh).gridBatteryPower_kW(gridBatteryPower_kW).gridBatteryRoundTripEfficiency_fr(gridBatteryRoundTripEfficiency_fr).gridBatteryOperationMode(gridBatteryOperationMode).flowBatteryCapacity_kWh(flowBatteryCapacity_kWh).flowBatteryPower_kW(flowBatteryPower_kW).flowBatteryRoundTripEfficiency_fr(flowBatteryRoundTripEfficiency_fr).flowBatteryOperationMode(flowBatteryOperationMode).hybridHeatPumpCOPThreshold(hybridHeatPumpCOPThreshold).build();
	}

	/** The growth in dwellings of the neighbourhood over the scenario period, as build computes it. */
	static double dwellingFactor(GCNeighborhood nbh, ETMScenarioData etm) {
		double[][] areaDwellings = etm.getAreaDwellings();
		double[][] dwellings = nbh.regionScenarioData.dwellingsPerTypeAndPeriod();
		if (dwellings == null || nbh.regionScenarioData.floorArea_m2PerTypeAndPeriod() == null) {
			dwellings = areaDwellings;
		}
		return projectedDwellingFactor(dwellings, etm.getHouseholdRemainingFraction(areaDwellings), etm.getNewDwellingsPerExistingDwelling(areaDwellings));
	}

	/** The load the grid capacity is sized on: the households, grown by dwellingFactor, and the companies. */
	static double baseLoad_kW(GCNeighborhood nbh, double dwellingFactor) {
		double avgCompanyBaseLoad_kW = 1;
		double avgHouseholdBaseLoad_kW = 0.5;
		return nbh.numberOfHouseholds * dwellingFactor * avgHouseholdBaseLoad_kW + nbh.numberOfCompaniesTotal * avgCompanyBaseLoad_kW;
	}

	/** The feed-in capacity for this production: the larger of the wind and 34% of the solar, minus the base load, at least 100 kW. */
	static double gridCapacityFeedIn_kW(GCNeighborhood nbh, double baseLoad_kW, double rooftopPV_households_kW, double rooftopPV_companies_kW, double solarOnLandPower_kW, double windPower_kW) {
		double pvInfluenceFactor = 0.34;
		double windInfluenceFactor = 1.0;
		double minConnectionCapacityFeedIn_kW = 100;
		double totalWindPower_kW = windPower_kW + existingWind_kW(nbh);
		double totalSolarPower_kW = rooftopPV_households_kW + rooftopPV_companies_kW + solarOnLandPower_kW + existingSolarField_kW(nbh);
		return Math.max(minConnectionCapacityFeedIn_kW, Math.max(totalWindPower_kW * windInfluenceFactor, totalSolarPower_kW * pvInfluenceFactor) - baseLoad_kW);
	}

	/** ETM steering on a forecast flattens the residual load: LOCAL_BALANCING. ETM steering on price (merit order): PRICE. */
	private static OL_BatteryOperationMode operationMode(boolean etmUsesForecast) {
		return etmUsesForecast ? OL_BatteryOperationMode.LOCAL_BALANCING : OL_BatteryOperationMode.PRICE;
	}

	private static double extraForTarget(GCNeighborhood nbh, Collection<GCNeighborhood> scope, double targetTotal_kW, ToDoubleFunction<GCNeighborhood> existing, ToDoubleFunction<GCNeighborhood> planned) {
		double extraScope_kW = targetTotal_kW - sumOver(scope, existing);
		if (extraScope_kW <= 0) {
			return 0;
		}
		double plannedScope_kW = sumOver(scope, planned);
		if (extraScope_kW <= plannedScope_kW) {
			return planned.applyAsDouble(nbh) * extraScope_kW / plannedScope_kW;
		}
		return planned.applyAsDouble(nbh) + shareOf(nbh, scope, x -> x.surfaceAreaLand_ha) * (extraScope_kW - plannedScope_kW);
	}

	private static double shareOf(GCNeighborhood nbh, Collection<GCNeighborhood> scope, ToDoubleFunction<GCNeighborhood> metric) {
		double total = sumOver(scope, metric);
		return total > 0 ? metric.applyAsDouble(nbh) / total : 0;
	}

	private static double sumOver(Collection<GCNeighborhood> scope, ToDoubleFunction<GCNeighborhood> metric) {
		double total = 0;
		for (GCNeighborhood nbh : scope) {
			total += metric.applyAsDouble(nbh);
		}
		return total;
	}

	static double existingSolarField_kW(GCNeighborhood nbh) {
		double total = 0;
		for (EAProduction solarfarm : nbh.existingSolarfarms) {
			total += solarfarm.getCapacityElectric_kW();
		}
		return total;
	}

	static double existingWind_kW(GCNeighborhood nbh) {
		double total = 0;
		for (EAProduction windfarm : nbh.existingWindfarms) {
			total += windfarm.getCapacityElectric_kW();
		}
		return total;
	}

	static double plannedSolarField_kW(GCNeighborhood nbh) {
		Double planned_kW = nbh.regionScenarioData.RESPVPlanned_kW();
		return NullUtil.zeroIfNull(planned_kW);
	}

	static double plannedWind_kW(GCNeighborhood nbh) {
		Double planned_kW = nbh.regionScenarioData.RESWindPlanned_kW();
		return NullUtil.zeroIfNull(planned_kW);
	}

	private static double vehicleCount(GCNeighborhood nbh, OL_EnergyAssetType... vehicleTypes) {
		List<OL_EnergyAssetType> types = Arrays.asList(vehicleTypes);
		double count = 0;
		for (I_Vehicle vehicle : nbh.vehicleAssets) {
			if (types.contains(vehicle.getEAType())) {
				count += vehicle.getVehicleScaling_fr();
			}
		}
		return count;
	}

	private static double projectedDwellingFactor(double[][] dwellings, double[][] remaining, double[] newPerExisting) {
		double present = 0;
		double future = 0;
		for (int t = 0; t < ETMScenarioData.NT; t++) {
			double existing = 0;
			for (int p = 0; p < ETMScenarioData.FUT; p++) {
				existing += dwellings[t][p];
				future += dwellings[t][p] * remaining[t][p];
			}
			double alreadyBuilt = dwellings[t][ETMScenarioData.FUT];
			present += existing + alreadyBuilt;
			future += alreadyBuilt + Math.max(0, newPerExisting[t] * existing - alreadyBuilt);
		}
		return present > 0 ? future / present : 1.0;
	}

	private static double projectedSpaceHeatFactor(double[][] dwellings, double[][] floorArea_m2, double[][] intensity, double[][] relativeChange, double[][] remaining, double[] newPerExisting) {
		double present = 0;
		double future = 0;
		for (int t = 0; t < ETMScenarioData.NT; t++) {
			double existing = 0;
			for (int p = 0; p < ETMScenarioData.FUT; p++) {
				existing += dwellings[t][p];
				present += floorArea_m2[t][p] * intensity[t][p];
				future += floorArea_m2[t][p] * intensity[t][p] * relativeChange[t][p] * remaining[t][p];
			}
			int fut = ETMScenarioData.FUT;
			present += floorArea_m2[t][fut] * intensity[t][fut];
			future += floorArea_m2[t][fut] * intensity[t][fut] * relativeChange[t][fut];
			double extraDwellings = Math.max(0, newPerExisting[t] * existing - dwellings[t][fut]);
			future += extraDwellings * newDwellingFloorArea_m2(dwellings, floorArea_m2, t) * intensity[t][ETMScenarioData.P2005] * relativeChange[t][fut];
		}
		return present > 0 ? future / present : 1.0;
	}

	private static double newDwellingFloorArea_m2(double[][] dwellings, double[][] floorArea_m2, int t) {
		if (dwellings[t][ETMScenarioData.P2005] > 0) {
			return floorArea_m2[t][ETMScenarioData.P2005] / dwellings[t][ETMScenarioData.P2005];
		}
		double totalDwellings = 0;
		double totalFloorArea_m2 = 0;
		for (int p = 0; p < ETMScenarioData.NP; p++) {
			totalDwellings += dwellings[t][p];
			totalFloorArea_m2 += floorArea_m2[t][p];
		}
		return totalDwellings > 0 ? totalFloorArea_m2 / totalDwellings : DEFAULT_NEW_DWELLING_M2;
	}

	private static double[][] unitMatrix() {
		double[][] matrix = new double[ETMScenarioData.NT][ETMScenarioData.NP];
		for (double[] row : matrix) {
			Arrays.fill(row, 1.0);
		}
		return matrix;
	}

	static void checkFractionsSumTo100(String label, double... fractions_0to1) {
		double sum = 0;
		for (double f : fractions_0to1) {
			sum += f;
		}
		double sum_pct = sum * 100;
		if (roundToInt(sum_pct) != 100) {
			traceln("Error - share of " + label + " is not 100% but " + sum_pct + "%");
		}
	}

	static void checkPercentagesSumTo100(String label, double... percentages_0to100) {
		double sum = 0;
		for (double p : percentages_0to100) {
			sum += p;
		}
		if (roundToInt(sum) != 100) {
			traceln("Error - share of " + label + " is not 100% but " + sum + "%");
		}
	}

	private static double clampSavings(double savings_fr, String fieldName, GCNeighborhood nbh) {
		if (savings_fr < 0 || savings_fr > 1) {
			traceln("ERROR- " + fieldName + " for " + nbh.gridConnectionID + " out of [0,1] range: " + savings_fr + " -- clamping");
			return Math.max(0, Math.min(1, savings_fr));
		}
		return savings_fr;
	}
}
