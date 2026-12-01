package energy.lux.loader.datarecords;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import com.anylogic.engine.TextFile;

/**
 * DefaultProfilesData
 */
@lombok.Builder
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class DefaultProfilesData {
	//Arguments
	List<Double> arguments_hr;

	// Weather data
	List<Double> ambientTemperatureProfile_degC;
	List<Double> PVProductionProfile35DegSouth_fr;
	List<Double> PVProductionProfile15DegEastWest_fr;
	List<Double> windProductionProfile_fr;

	//Electricity price per scenario year, all for the weather year of the sheet; the model starts with currentScenarioYear
	int weatherYear;
	int currentScenarioYear;
	Map<Integer, List<Double>> electricityPricePerScenarioYear_eurpMWh;

	//CO2 emission factor data
	List<Double> CO2EmissionFactorElectricityImport_kgpkWh;

	// Various demand profiles
	List<Double> defaultHouseElectricityDemandProfile_fr;
	List<Double> defaultHouseCoolingDemandProfile_fr;
	List<Double> defaultHouseHotWaterDemandProfile_fr;
	List<Double> defaultHouseCookingDemandProfile_fr;
	List<Double> defaultOfficeElectricityDemandProfile_fr;
	List<Double> defaultOfficeCoolingDemandProfile_fr;
	List<Double> defaultBuildingHeatDemandProfile_fr;
	List<Double> defaultIndustryOtherElectricityDemandProfile_fr;
	List<Double> defaultIndustryOtherHeatDemandProfile_fr;
	List<Double> defaultIctElectricityDemandProfile_fr;

	//Default trips data
	TextFile truckTripsCSV;
    TextFile householdTripsCSV;
    TextFile cookingPatternCSV;


	//Maximum getters
	public double getDefaultOfficeElectricityDemandProfileMaximum_fr() {
		return Collections.max(defaultOfficeElectricityDemandProfile_fr);
	}
	public double getDefaultBuildingHeatDemandProfileMaximum_fr() {
		return Collections.max(defaultBuildingHeatDemandProfile_fr);
	}
}
