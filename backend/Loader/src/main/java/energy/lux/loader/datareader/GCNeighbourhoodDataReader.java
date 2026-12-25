package energy.lux.loader.datareader;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import energy.lux.engine.dataclasses.RegionScenarioData;
import energy.lux.engine.dataclasses.VehicleFleetData;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.utils.NullUtil;
import energy.lux.loader.LoaderProjectSettings;
import energy.lux.loader.datarecords.GCNeighbourhoodData;
import energy.lux.loader.datarecords.SolarfarmData;
import energy.lux.loader.datarecords.WindfarmData;

/**
 * Reads GCNeighbourhoods_{project} into GCNeighbourhoodData, one row per buurt.
 *
 * The file is written by the DataAssembler module, whose columns are this record's field names
 * lowercased, so every cell is read by name and nothing is derived here. An empty cell is null: the creator
 * already resolved "n.a." and the -99999 marker its own sources use, so nothing of the sort is checked for
 * again on this side.
 *
 * The scenario half of a buurt lives in its own GCNeighbourhoodScenarios_ file, read here into a map keyed by
 * nbhcode and attached as regionScenarioData.
 *
 * Wind and solar are not read from this file. They arrive in the project's own Windfarms_/Solarfarms_ files
 * and are handed to read() as the lists DataReader loaded them into; a farm naming a buurt is claimed into
 * that buurt here and removed from the list, so what stays behind is exactly the farms that are a grid
 * connection of their own. That is what SolarParkBuilder and WindFarmBuilder go on to build, so a farm is
 * never both an asset of a neighbourhood and a park in its own right.
 */
public class GCNeighbourhoodDataReader {

	protected static final String GCNEIGHBOURHOODS_DATA_FILE_NAME_PREFIX = "GCNeighbourhoods_";

	//Swap for a project-specific subclass instead of overriding this whole class.
	protected GCNeighbourhoodScenarioDataReader scenarioDataReader = new GCNeighbourhoodScenarioDataReader();

	/**
	 * Claims the farms that name a buurt in this file out of the two lists, so what stays behind is what the
	 * model should still build as a grid connection of its own.
	 *
	 * Only the farms actually handed to a buurt are taken out. One that names a buurt this file does not
	 * carry stays in the list: it is a farm nobody claimed, and leaving it there keeps it in the model as a
	 * standalone connection instead of quietly losing it.
	 */
	public List<GCNeighbourhoodData> read(Path dataDir, LoaderProjectSettings project, List<SolarfarmData> solarfarms, List<WindfarmData> windfarms) throws IOException {
		//Read whole and indexed once: one lookup per buurt beats rescanning the file for each of them.
		Map<String, RegionScenarioData> scenarioByNeighbourhood = scenarioDataReader.read(dataDir, project);
		Map<String, List<SolarfarmData>> solarByNeighbourhood = groupByNeighbourhood(solarfarms, SolarfarmData::neighbourhoodcode);
		Map<String, List<WindfarmData>> windByNeighbourhood = groupByNeighbourhood(windfarms, WindfarmData::neighbourhoodcode);
		Set<SolarfarmData> claimedSolar = Collections.newSetFromMap(new IdentityHashMap<>());
		Set<WindfarmData> claimedWind = Collections.newSetFromMap(new IdentityHashMap<>());

		List<GCNeighbourhoodData> neighbourhoods = new ArrayList<>();
		try (RowReader r = DataReader.openRowFile(dataDir, GCNEIGHBOURHOODS_DATA_FILE_NAME_PREFIX + project.project_name())) {
			while (r.next()) {
				String code = r.getString("neighbourhoodcode");
				List<SolarfarmData> ownSolarfarms = solarByNeighbourhood.getOrDefault(code, List.of());
				List<WindfarmData> ownWindfarms = windByNeighbourhood.getOrDefault(code, List.of());
				claimedSolar.addAll(ownSolarfarms);
				claimedWind.addAll(ownWindfarms);
				neighbourhoods.add(parseRow(r, code, ownSolarfarms, ownWindfarms, scenarioByNeighbourhood.getOrDefault(code, EMPTY_SCENARIO)));
			}
		}

		solarfarms.removeIf(claimedSolar::contains);
		windfarms.removeIf(claimedWind::contains);
		return neighbourhoods;
	}

	/**
	 * A buurt with no row in the scenario file gets an empty RegionScenarioData rather than null, so reading a
	 * scenario value is always safe and an absent one reads as null like any other unknown. Null here would
	 * mean every caller has to guard before it can ask anything at all.
	 */
	protected static final RegionScenarioData EMPTY_SCENARIO = RegionScenarioData.builder().build();

	protected GCNeighbourhoodData parseRow(RowReader r, String code, List<SolarfarmData> solarfarms, List<WindfarmData> windfarms, RegionScenarioData scenarioData) {
		return GCNeighbourhoodData.builder()
				.neighbourhoodcode(code)
				.neighbourhoodname(r.getString("neighbourhoodname"))
				.districtcode(r.getString("districtcode"))
				.neighbourhoodtype(r.getEnum(OL_GISObjectType.class, "neighbourhoodtype"))
				.latitude(NullUtil.zeroIfNull(r.getDoubleN("latitude")))
				.longitude(NullUtil.zeroIfNull(r.getDoubleN("longitude")))
				.polygon(r.getString("polygon"))
				.avg_house_elec_delivery_kwh_p_yr(r.getDoubleN("avg_house_elec_delivery_kwh_p_yr"))
				.avg_house_gas_delivery_m3_p_yr(r.getDoubleN("avg_house_gas_delivery_m3_p_yr"))
				.avg_number_of_cars_per_house(r.getDoubleN("avg_number_of_cars_per_house"))
				.total_comp_elec_delivery_kwh_p_yr(r.getDoubleN("total_comp_elec_delivery_kwh_p_yr"))
				.total_comp_gas_delivery_m3_p_yr(r.getDoubleN("total_comp_gas_delivery_m3_p_yr"))
				.total_nr_comp_cars(r.getIntN("total_nr_comp_cars"))
				.total_nr_comp_vans(r.getIntN("total_nr_comp_vans"))
				.total_nr_comp_trucks(r.getIntN("total_nr_comp_trucks"))

				.surfaceAreaTotal_ha(NullUtil.zeroIfNull(r.getDoubleN("surfaceareatotal_ha")))
				.surfaceAreaLand_ha(NullUtil.zeroIfNull(r.getDoubleN("surfacearealand_ha")))
				.surfaceAreaWater_ha(NullUtil.zeroIfNull(r.getDoubleN("surfaceareawater_ha")))
				.municipalityName(r.getString("municipalityname"))
				.municipalityCode(r.getString("municipalitycode"))
				.isBusinessPark(r.getBooleanN("isbusinesspark"))
				.nbOfHouseholds(NullUtil.zeroIfNull(r.getIntN("nbofhouseholds")))
				.population(NullUtil.zeroIfNull(r.getIntN("population")))
				.housingStock(NullUtil.zeroIfNull(r.getIntN("housingstock")))

				.householdNaturalGasBurner_fr(r.getDoubleN("householdnaturalgasburner_fr"))
				.householdHybridHeatPump_fr(r.getDoubleN("householdhybridheatpump_fr"))
				.householdElectricHeatPump_fr(r.getDoubleN("householdelectricheatpump_fr"))
				.householdDistrictHeating_fr(r.getDoubleN("householddistrictheating_fr"))
				.householdLowTempDistrictHeating_fr(r.getDoubleN("householdlowtempdistrictheating_fr"))
				.servicesNaturalGasBurner_fr(r.getDoubleN("servicesnaturalgasburner_fr"))
				.servicesHybridHeatPump_fr(r.getDoubleN("serviceshybridheatpump_fr"))
				.servicesElectricHeatPump_fr(r.getDoubleN("serviceselectricheatpump_fr"))
				.servicesDistrictHeating_fr(r.getDoubleN("servicesdistrictheating_fr"))
				.servicesLowTempDistrictHeating_fr(r.getDoubleN("serviceslowtempdistrictheating_fr"))
				.industryNaturalGasBurner_fr(r.getDoubleN("industrynaturalgasburner_fr"))
				.industryHybridHeatPump_fr(r.getDoubleN("industryhybridheatpump_fr"))
				.industryElectricHeatPump_fr(r.getDoubleN("industryelectricheatpump_fr"))
				.industryDistrictHeating_fr(r.getDoubleN("industrydistrictheating_fr"))
				.industryLowTempDistrictHeating_fr(r.getDoubleN("industrylowtempdistrictheating_fr"))
				.agricultureNaturalGasBurner_fr(r.getDoubleN("agriculturenaturalgasburner_fr"))
				.agricultureHybridHeatPump_fr(r.getDoubleN("agriculturehybridheatpump_fr"))
				.agricultureElectricHeatPump_fr(r.getDoubleN("agricultureelectricheatpump_fr"))
				.agricultureDistrictHeating_fr(r.getDoubleN("agriculturedistrictheating_fr"))
				.agricultureLowTempDistrictHeating_fr(r.getDoubleN("agriculturelowtempdistrictheating_fr"))

				.gridCapacityDelivery_kW(NullUtil.zeroIfNull(r.getDoubleN("gridcapacitydelivery_kw")))
				.gridCapacityFeedIn_kW(NullUtil.zeroIfNull(r.getDoubleN("gridcapacityfeedin_kw")))
				.rooftopSolarInstalledCapacityCompanies_kW(r.getDoubleN("rooftopsolarinstalledcapacitycompanies_kw"))
				.rooftopSolarInstalledCapacityHouses_kW(r.getDoubleN("rooftopsolarinstalledcapacityhouses_kw"))
				.rooftopSolarPotentialCompanies_kW(r.getDoubleN("rooftopsolarpotentialcompanies_kw"))
				.rooftopSolarPotentialHouses_kW(r.getDoubleN("rooftopsolarpotentialhouses_kw"))

				.windfarms(windfarms)
				.solarfarms(solarfarms)

				.companyCars(fleet(r, "companycars"))
				.personalCars(fleet(r, "personalcars"))
				.vans(fleet(r, "vans"))
				.trucks(fleet(r, "trucks"))

				.regionScenarioData(scenarioData)

				.nbOfMotorcycles(NullUtil.zeroIfNull(r.getIntN("nbofmotorcycles")))
				.nbOfPublicChargingPoints(r.getIntN("nbofpublicchargingpoints"))
				.gridnode_id(r.getString("gridnode_id"))

				.nbOfCompanyLocationsTotal(NullUtil.zeroIfNull(r.getIntN("nbofcompanylocationstotal")))
				.nbOfCompanyLocationsA(NullUtil.zeroIfNull(r.getIntN("nbofcompanylocationsa")))
				.nbOfCompanyLocationsBF(NullUtil.zeroIfNull(r.getIntN("nbofcompanylocationsbf")))
				.nbOfCompanyLocationsGI(NullUtil.zeroIfNull(r.getIntN("nbofcompanylocationsgi")))
				.nbOfCompanyLocationsHJ(NullUtil.zeroIfNull(r.getIntN("nbofcompanylocationshj")))
				.nbOfCompanyLocationsKL(NullUtil.zeroIfNull(r.getIntN("nbofcompanylocationskl")))
				.nbOfCompanyLocationsMN(NullUtil.zeroIfNull(r.getIntN("nbofcompanylocationsmn")))
				.nbOfCompanyLocationsOQ(NullUtil.zeroIfNull(r.getIntN("nbofcompanylocationsoq")))
				.nbOfCompanyLocationsRU(NullUtil.zeroIfNull(r.getIntN("nbofcompanylocationsru")))

				.electricityDemandSectorA_kWh(NullUtil.zeroIfNull(r.getDoubleN("electricitydemandsectora_kwh")))
				.electricityDemandSectorBF_kWh(NullUtil.zeroIfNull(r.getDoubleN("electricitydemandsectorbf_kwh")))
				.electricityDemandSectorGI_kWh(NullUtil.zeroIfNull(r.getDoubleN("electricitydemandsectorgi_kwh")))
				.electricityDemandSectorH_kWh(NullUtil.zeroIfNull(r.getDoubleN("electricitydemandsectorh_kwh")))
				.electricityDemandSectorJ_kWh(NullUtil.zeroIfNull(r.getDoubleN("electricitydemandsectorj_kwh")))
				.electricityDemandSectorKL_kWh(NullUtil.zeroIfNull(r.getDoubleN("electricitydemandsectorkl_kwh")))
				.electricityDemandSectorMN_kWh(NullUtil.zeroIfNull(r.getDoubleN("electricitydemandsectormn_kwh")))
				.electricityDemandSectorOQ_kWh(NullUtil.zeroIfNull(r.getDoubleN("electricitydemandsectoroq_kwh")))
				.electricityDemandSectorRU_kWh(NullUtil.zeroIfNull(r.getDoubleN("electricitydemandsectorru_kwh")))
				.electricityDemandCoolingHouseholds_kWh(NullUtil.zeroIfNull(r.getDoubleN("electricitydemandcoolinghouseholds_kwh")))
				.electricityDemandCoolingServices_kWh(NullUtil.zeroIfNull(r.getDoubleN("electricitydemandcoolingservices_kwh")))
				.gasDemandSectorA_m3(NullUtil.zeroIfNull(r.getDoubleN("gasdemandsectora_m3")))
				.gasDemandSectorBF_m3(NullUtil.zeroIfNull(r.getDoubleN("gasdemandsectorbf_m3")))
				.gasDemandSectorGI_m3(NullUtil.zeroIfNull(r.getDoubleN("gasdemandsectorgi_m3")))
				.gasDemandSectorH_m3(NullUtil.zeroIfNull(r.getDoubleN("gasdemandsectorh_m3")))
				.gasDemandSectorJ_m3(NullUtil.zeroIfNull(r.getDoubleN("gasdemandsectorj_m3")))
				.gasDemandSectorKL_m3(NullUtil.zeroIfNull(r.getDoubleN("gasdemandsectorkl_m3")))
				.gasDemandSectorMN_m3(NullUtil.zeroIfNull(r.getDoubleN("gasdemandsectormn_m3")))
				.gasDemandSectorOQ_m3(NullUtil.zeroIfNull(r.getDoubleN("gasdemandsectoroq_m3")))
				.gasDemandSectorRU_m3(NullUtil.zeroIfNull(r.getDoubleN("gasdemandsectorru_m3")))

				.build();
	}

	protected static VehicleFleetData fleet(RowReader r, String fleet) {
		return VehicleFleetData.builder()
				.numberOfElectric(r.getIntN(fleet + "_nbofelectric"))
				.numberOfHydrogen(r.getIntN(fleet + "_nbofhydrogen"))
				.numberOfGasoline(r.getIntN(fleet + "_nbofgasoline"))
				.numberOfDiesel(r.getIntN(fleet + "_nbofdiesel"))
				.numberOfHybrid(r.getIntN(fleet + "_nbofhybrid"))
				.build();
	}

	protected static <T> Map<String, List<T>> groupByNeighbourhood(List<T> farms, Function<T, String> neighbourhoodcodeOf) {
		Map<String, List<T>> byNeighbourhood = new LinkedHashMap<>();
		for (T farm : farms) {
			String code = neighbourhoodcodeOf.apply(farm);
			if (hasNeighbourhood(code)) {
				byNeighbourhood.computeIfAbsent(code, k -> new ArrayList<>()).add(farm);
			}
		}
		return byNeighbourhood;
	}

	protected static boolean hasNeighbourhood(String code) { return code != null && !code.isEmpty(); }
}
