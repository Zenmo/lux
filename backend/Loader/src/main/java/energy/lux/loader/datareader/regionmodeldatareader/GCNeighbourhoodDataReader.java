package energy.lux.loader.datareader.regionmodeldatareader;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.loader.datareader.RowReader;
import energy.lux.loader.datarecords.GCNeighbourhoodData;
import energy.lux.loader.datarecords.SolarfarmData;
import energy.lux.loader.datarecords.WindfarmData;

/**
 * Parses the CBS kerncijfers_buurten_{jaar} CSV (plus everything the data_loader
 * pipeline joins onto it) into GCNeighbourhoodData.
 *
 * Two sources have to be loaded BEFORE this one, because their results are
 * constructor arguments and are resolved while parsing each row rather than in a
 * separate linking step afterwards:
 *   - windturbines.csv  -> windfarmsByBuurtcode, filling GCNeighbourhoodData.windfarms
 *   - SDE_elektra.csv   -> solarfarmsByBuurtcode, filling GCNeighbourhoodData.solarfarms
 *
 * transformers.csv is NOT one of them: gridnode_id is the buurt's own voedingsgebied_id,
 * copied across without checking that such a node exists. The engine settles that when it
 * resolves p_parentNodeElectricID, so transformers are read after this file, and only the
 * voedingsgebieden these buurten reference get kept at all.
 *
 * The source carries an ElaadNL EV projection per scenario per year
 * (ev_car_bev_{scenario}_{year} and friends, for 2025/2030/2040/2050).
 * GCNeighbourhoodData holds one fleet, not a scenario/year axis, so the scenario
 * and year to load are constructor arguments — the same shape as
 * RegionModelGridNodeDataReader's targetYear. ev_car_bev_realization_2025 is the only
 * measured (non-projected) EV count in this data and lands on numberOfEVCars,
 * separate from the projection on nbOfElectricCars.

 */
public class GCNeighbourhoodDataReader {

	private static final String[] SECTOR_CODES = {"a", "bf", "gi", "hj", "kl", "mn", "oq", "ru"};

	public List<GCNeighbourhoodData> read(Path file, Set<String> nbhFilter, Map<String, List<WindfarmData>> windfarmsByBuurtcode, Map<String, List<SolarfarmData>> solarfarmsByBuurtcode, String evScenario, int evYear) throws IOException {
		List<GCNeighbourhoodData> neighbourhoods = new ArrayList<>();
		try (RowReader r = RowReader.openIfPresent(file)) {
			while (r.next()) {
				if (!RegionModelDataReader.inSelection(nbhFilter, r.getString("codering"))) continue;
				neighbourhoods.add(parseRow(r, windfarmsByBuurtcode, solarfarmsByBuurtcode, evScenario, evYear));
			}
		}
		return neighbourhoods;
	}

	protected GCNeighbourhoodData parseRow(RowReader r, Map<String, List<WindfarmData>> windfarmsByBuurtcode, Map<String, List<SolarfarmData>> solarfarmsByBuurtcode, String evScenario, int evYear) {
		String buurtcode = r.getString("codering");
		String joinKey = RegionModelDataReader.normalizeBuurtcode(buurtcode);
		String scenarioYear = "_" + evScenario + "_" + evYear;

		int households = r.getInt("huishoudens_totaal");
		int totalCars = r.getInt("personenautos_totaal");
		//Pas aanwezig nadat de --bedrijfswagens fase een keer gedraaid heeft
		Integer totalVans = r.getIntN("bestelautos_totaal");
		Integer totalTrucks = r.getIntN("vrachtautos_totaal");
		//ElaadNL dekt maar een deel van de buurten, leeg is hier geen fout
		Integer evCars = r.getIntN("ev_car_bev" + scenarioYear);
		Integer phevCars = r.getIntN("ev_car_phev" + scenarioYear);
		Integer evVans = r.getIntN("ev_van" + scenarioYear);
		Integer evTrucks = r.getIntN("ev_truck" + scenarioYear);

		double[] elec = new double[SECTOR_CODES.length];
		double[] gas = new double[SECTOR_CODES.length];
		double companiesElectricityDemand_kWh = 0.0, companiesGasDemand_m3 = 0.0;
		for (int i = 0; i < SECTOR_CODES.length; i++) {
			elec[i] = r.getDouble("elec_verbruik_" + SECTOR_CODES[i] + "_kwh");
			gas[i] = r.getDouble("gas_verbruik_" + SECTOR_CODES[i] + "_m3");
			companiesElectricityDemand_kWh += elec[i];
			companiesGasDemand_m3 += gas[i];
		}

		return GCNeighbourhoodData.builder()
			.neighbourhoodcode(buurtcode)
			.neighbourhoodname(r.getString("wijken_en_buurten"))
			.neighbourhoodtype(OL_GISObjectType.NEIGHBOURHOOD)
			.latitude(r.getDouble("latitude"))
			.longitude(r.getDouble("longitude"))
			.polygon(r.getString("wkt_geometry"))
			.avg_house_elec_delivery_kwh_p_yr(r.getDouble("gemiddelde_elektriciteitslevering"))
			.avg_house_gas_delivery_m3_p_yr(r.getDouble("gemiddeld_aardgasverbruik"))
			.avg_number_of_cars_per_house(households > 0 ? (double) totalCars / households : 0.0)
			.total_comp_elec_delivery_kwh_p_yr(companiesElectricityDemand_kWh)
			.total_comp_gas_delivery_m3_p_yr(companiesGasDemand_m3)
			.total_nr_comp_vans(totalVans)
			.total_nr_comp_trucks(totalTrucks)

			.surfaceAreaTotal_ha(r.getDouble("oppervlakte_totaal"))
			.surfaceAreaLand_ha(r.getDouble("oppervlakte_land"))
			.surfaceAreaWater_ha(r.getDouble("oppervlakte_water"))
			.municipalityName(r.getString("gemeentenaam"))
			.municipalityCode(RegionModelDataReader.normalizeGemeentecode(buurtcode))
			.urbanityDegree(r.getInt("mate_van_stedelijkheid"))

			.nbOfHouseholds(households)
			.nbOfGasFreeHomes(r.getInt("aardgasvrije_woningen"))
			.nbOfGasHomes(r.getInt("aardgaswoningen"))
			.nbOfSolarHomes(r.getInt("woningen_met_zonnestroom"))
			.nbOfElectricHeatingHomes(r.getInt("woningen_hoofdzakelijk_elektrisch_verwarmd"))
			.nbOfPublicChargingPoints(r.getIntN("aantal_publieke_laadpalen"))

			.population(r.getInt("aantal_inwoners"))
			.housingStock(r.getInt("woningvoorraad_woningvoorraad"))
			.percentageSingleFamilyHomes_pct(r.getDouble("percentage_eengezinswoning"))
			.percentageRowHomes_pct(r.getDouble("percentage_tussenwoning_eengezings"))
			.percentageCornerHomes_pct(r.getDouble("percentage_hoekwoning_eengezings"))
			.percentageSemiDetachedHomes_pct(r.getDouble("percentage_twee_onder_een_kap_eengezings"))
			.percentageDetachedHomes_pct(r.getDouble("percentage_vrijstaande_woning_eengezings"))
			.percentageMultiFamilyHomes_pct(r.getDouble("percentage_meergezinswoning"))
			.percentageOwnerOccupied_pct(r.getDouble("koopwoningen_koopwoningen"))
			.percentageRental_pct(r.getDouble("huurwoningen_totaal"))
			.percentageOwnedByHousingCorporation_pct(r.getDouble("in_bezit_woningcorporatie"))
			.percentageOwnedByOtherLandlords_pct(r.getDouble("in_bezit_overige_verhuurders"))
			.percentageOwnershipUnknown_pct(r.getDoubleN("eigendom_onbekend"))
			.percentageBuiltBefore2000_pct(r.getDouble("bouwjaar_voor_2000"))
			.percentageBuiltFrom2000_pct(r.getDouble("bouwjaar_vanaf_2000"))
			.percentageDistrictHeatingCBS_pct(r.getDouble("percentage_woningen_met_stadsverwarming"))

			.avgElectricitFeedInHouseholds_kWhpHousehold(r.getDouble("gemiddelde_elektriciteitsteruglevering"))

			//Verwarming: bron in procenten, deze velden in fracties. elektrisch_hoog_gas = hybride, niet volledig elektrisch.
			.householdNaturalGasBurner((r.getDouble("individuele_cv") + r.getDouble("blokverwarming")) / 100.0)
			.householdHybridHeatPump(r.getDouble("elektrisch_hoog_gas") / 100.0)
			.householdElectricHeatPump(fractionOfSum(r.getDoubleN("elektrisch_laag_gas"), r.getDoubleN("elektrisch_zonder_gas")))
			.householdDistrictHeating((r.getDouble("stadsverwarming_zonder_gas") + r.getDouble("stadsverwarming_laag_gas") + r.getDouble("stadsverwarming_hoog_gas")) / 100.0)
			.householdLowTempDistrictHeating(0.0)

			.nbOfSolarInstallations(r.getIntN("solar_woningen_count"))
			//kWp is de nameplate van de installatie, hier gelezen als kW. Dit veld is wat GCNeighbourhoodBuilder.addRooftopPV() als "Household PV" opvoert; solarWoningen_kWp zou hetzelfde getal zijn en leest niemand.
			.rooftopSolarInstalledCapacitySmallScale_kW(r.getDoubleN("solar_woningen_kwp"))
			.windfarms(windfarmsByBuurtcode == null ? List.of() : windfarmsByBuurtcode.getOrDefault(joinKey, List.of()))
			.solarfarms(solarfarmsByBuurtcode == null ? List.of() : solarfarmsByBuurtcode.getOrDefault(joinKey, List.of()))

			.numberOfEVCars(r.getIntN("ev_car_bev_realization_2025"))
			.numberOfEVVans(null)
			.numberOfEVTrucks(null)
			.nbOfGasolineCars(r.getInt("personenautos_brandstof_benzine"))
			.nbOfOtherFuelCars(r.getInt("personenautos_overige_brandstof"))
			.nbOfMotorcycles(r.getInt("motorfietsen"))
			.nbOfElectricCars(evCars)
			.nbOfElectricVans(evVans)
			.nbOfElectricTrucks(evTrucks)
			.nbOfHydrogenCars(0)
			.nbOfHydrogenVans(0)
			.nbOfHydrogenTrucks(0)
			.nbOfHybridCars(phevCars)
			.nbOfHybridVans(0)
			.nbOfHybridTrucks(0)
			.nbOfDieselCars(Math.max(0, totalCars - orZero(evCars) - orZero(phevCars)))
			.nbOfDieselVans(Math.max(0, orZero(totalVans) - orZero(evVans)))
			.nbOfDieselTrucks(Math.max(0, orZero(totalTrucks) - orZero(evTrucks)))

			.dataFilledFromMunicipalityAverage(Boolean.TRUE.equals(r.getBooleanN("data_from_mun_average")))
			.gridnode_id(r.getString("voedingsgebied_id")) //null when unmatched; the engine resolves the id, this loader does not

			.nbOfCompanyLocationsTotal(r.getInt("bedrijfsvestigingen_totaal"))
			.nbOfCompanyLocationsA(r.getInt("a_landbouw_bosbouw_en_visserij"))
			.nbOfCompanyLocationsBF(r.getInt("bf_nijverheid_en_energie"))
			.nbOfCompanyLocationsGI(r.getInt("gi_handel_en_horeca"))
			.nbOfCompanyLocationsHJ(r.getInt("hj_vervoer_informatie_en_communicatie"))
			.nbOfCompanyLocationsKL(r.getInt("kl_financiele_diensten_onroerend_goed"))
			.nbOfCompanyLocationsMN(r.getInt("mn_zakelijke_dienstverlening"))
			.nbOfCompanyLocationsOQ(r.getInt("oq_overheid_onderwijs_en_zorg"))
			.nbOfCompanyLocationsRU(r.getInt("ru_cultuur_recreatie_overige_diensten"))

			.electricityDemandSectorA_kWh(elec[0])
			.electricityDemandSectorBF_kWh(elec[1])
			.electricityDemandSectorGI_kWh(elec[2])
			.electricityDemandSectorHJ_kWh(elec[3])
			.electricityDemandSectorKL_kWh(elec[4])
			.electricityDemandSectorMN_kWh(elec[5])
			.electricityDemandSectorOQ_kWh(elec[6])
			.electricityDemandSectorRU_kWh(elec[7])
			.gasDemandSectorA_m3(gas[0])
			.gasDemandSectorBF_m3(gas[1])
			.gasDemandSectorGI_m3(gas[2])
			.gasDemandSectorHJ_m3(gas[3])
			.gasDemandSectorKL_m3(gas[4])
			.gasDemandSectorMN_m3(gas[5])
			.gasDemandSectorOQ_m3(gas[6])
			.gasDemandSectorRU_m3(gas[7])
			.energyDemandSectorEquallyDistributed(Boolean.TRUE.equals(r.getBooleanN("energieverbruik_sector_gelijk_verdeeld")))

			.wtpActiedoelen(r.getString("wtp_actiedoelen"))
			.wtpEnergiedragers(r.getString("wtp_energiedragers"))
			.wtpEnergiebronnenZOmz(r.getString("wtp_energiebronnen_z_omz"))
			.wtpWngCheck(r.getString("wtp_wng_check"))
			.wtpWngTypeWnet(r.getString("wtp_wng_type_wnet"))
			.wtpUtilCheck(r.getString("wtp_util_check"))

			//Zelfde getal als rooftopSolarInstalledCapacitySmallScale_kW hierboven, dit is de bron-genaamde variant
			.solarWoningen_kWp(orZero(r.getDoubleN("solar_woningen_kwp")))

			//Vanaf hier: geen kolom in deze CSV. Expliciet op 0/""/false zodat elk veld van het record hier zichtbaar is.
			//Identity
			.districtcode("")
			.isBusinessPark(false)
			.total_nr_comp_cars(0)

			//Heating shares - services (CBS Hoofdverwarmingsinstallaties is alleen huishoudens)
			.servicesNaturalGasBurner(0.0)
			.servicesHybridHeatPump(0.0)
			.servicesElectricHeatPump(0.0)
			.servicesDistrictHeating(0.0)
			.servicesLowTempDistrictHeating(0.0)

			//Heating shares - industry
			.industryNaturalGasBurner(0.0)
			.industryHybridHeatPump(0.0)
			.industryElectricHeatPump(0.0)
			.industryDistrictHeating(0.0)
			.industryLowTempDistrictHeating(0.0)

			//Heating shares - agriculture
			.agricultureNaturalGasBurner(0.0)
			.agricultureHybridHeatPump(0.0)
			.agricultureElectricHeatPump(0.0)
			.agricultureDistrictHeating(0.0)
			.agricultureLowTempDistrictHeating(0.0)

			//Grid capacity (GCNeighbourhoodBuilder zet setCapacitiesKnown(false,false,false), dus 0 leest de engine als onbekend)
			.gridCapacityDelivery_kW(0.0)
			.gridCapacityFeedIn_kW(0.0)

			//Rooftop solar - alleen de kleinschalige installed heeft een bron (solar_woningen_kwp)
			.rooftopSolarInstalledCapacityLargeScale_kW(0.0)
			.rooftopSolarPotentialLargeScale_kW(0.0)
			.rooftopSolarPotentialSmallScale_kW(0.0)

			//District heating scenarios (bron: data_Drechtsteden, niet deze CSV)
			.districtHeatingPrivate_h35(0.0)
			.districtHeatingSocialHousing_h35(0.0)
			.districtHeatingVve_h35(0.0)
			.districtHeatingUtility_h35(0.0)
			.districtHeatingTotal_h35(0.0)
			.districtHeatingPrivate_h50(0.0)
			.districtHeatingSocialHousing_h50(0.0)
			.districtHeatingVve_h50(0.0)
			.districtHeatingUtility_h50(0.0)
			.districtHeatingTotal_h50(0.0)
			.districtHeatingPrivate_totWEQ(0.0)
			.districtHeatingSocialHousing_totWEQ(0.0)
			.districtHeatingVve_totWEQ(0.0)
			.districtHeatingUtility_totWEQ(0.0)
			.districtHeatingTotal_totWEQ(0.0)

			//WEQ & RES planning
			.districtHeatingPlanned_utility_WEQ(0.0)
			.districtHeatingPlanned_households_WEQ(0.0)
			.total_utility_WEQ(0.0)
			.total_households_WEQ(0.0)
			.RESPVPlanned_kW(0.0)
			.RESWindPlanned_kW(0.0)
			.build();
	}


	private static int orZero(Integer v) { return v == null ? 0 : v; }

	private static double orZero(Double v) { return v == null ? 0.0 : v; }

	/** Onbekend telt niet als nul: ontbreekt een van de delen, dan is de hele fractie onbekend. */
	private static Double fractionOfSum(Double... percentages) {
		double total = 0.0;
		for (Double percentage : percentages) { if (percentage == null) return null; total += percentage; }
		return total / 100.0;
	}
}
