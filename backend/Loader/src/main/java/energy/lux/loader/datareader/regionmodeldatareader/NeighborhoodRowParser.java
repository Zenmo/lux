package energy.lux.loader.datareader.regionmodeldatareader;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.loader.datarecords.GCNeighbourhoodData;
import energy.lux.loader.datarecords.GridNodeData;
import energy.lux.loader.datarecords.SolarfarmData;
import energy.lux.loader.datarecords.WindfarmData;

import static energy.lux.loader.datareader.regionmodeldatareader.CsvUtils.asBoolean;
import static energy.lux.loader.datareader.regionmodeldatareader.CsvUtils.asDouble;
import static energy.lux.loader.datareader.regionmodeldatareader.CsvUtils.asInt;
import static energy.lux.loader.datareader.regionmodeldatareader.CsvUtils.col;
import static energy.lux.loader.datareader.regionmodeldatareader.CsvUtils.colPrefix;
import static energy.lux.loader.datareader.regionmodeldatareader.CsvUtils.getString;

/**
 * Parses the CBS kerncijfers_buurten_{jaar} CSV (plus everything the data_loader
 * pipeline joins onto it) into GCNeighbourhoodData.
 *
 * Three sources have to be loaded BEFORE this one, because their results are
 * constructor arguments and are resolved while parsing each row rather than in a
 * separate linking step afterwards:
 *   - transformers.csv  -> gridnodesByGridnodeId, so a buurt's voedingsgebied_id
 *                          only becomes its gridnode_id when that node exists
 *   - windturbines.csv  -> windfarmsByBuurtcode, filling GCNeighbourhoodData.windfarms
 *   - SDE_elektra.csv   -> solarfarmsByBuurtcode, filling GCNeighbourhoodData.solarfarms
 *
 * The source carries an ElaadNL EV projection per scenario per year
 * (ev_car_bev_{scenario}_{year} and friends, for 2025/2030/2040/2050).
 * GCNeighbourhoodData holds one fleet, not a scenario/year axis, so the scenario
 * and year to load are constructor arguments — the same shape as
 * TransformerRowParser's targetYear. ev_car_bev_realization_2025 is the only
 * measured (non-projected) EV count in this data and lands on numberOfEVCars,
 * separate from the projection on nbOfElectricCars.
 */
public class NeighborhoodRowParser implements CsvRowParser<GCNeighbourhoodData> {

	private static final String[] SECTOR_CODES = {"a", "bf", "gi", "hj", "kl", "mn", "oq", "ru"};

	private final Map<String, GridNodeData> gridnodesByGridnodeId;
	private final Map<String, List<WindfarmData>> windfarmsByBuurtcode;
	private final Map<String, List<SolarfarmData>> solarfarmsByBuurtcode;
	private final String evScenario;
	private final int evYear;

	private final Map<String, FieldProvenance> provenanceByBuurtcode = new LinkedHashMap<>();

	private int iName, iCode, iWKT, iLat, iLon, iSAL, iSAW;
	private int iHH, iGasFree, iGasH, iSolar, iElecH, iChargeP;
	private int iElek, iElekFb, iGas;
	private int iSecA, iSecBF, iSecGI, iSecHJ, iSecKL, iSecMN, iSecOQ, iSecRU;
	private int iAutoT, iVanT, iTruckT;
	private int iCV, iBlok, iStHG, iStLG, iStZG, iElHG, iElLG, iElZG;

	private int iGmNaam;
	private int iPop, iHStock, iPctSFH, iPctRow, iPctCorner, iPctSemiDet, iPctDet, iPctMFH, iPctOwn, iPctRent, iPctCorp, iPctOthL, iPctUnkO, iPctPre00, iPctPost00, iPctDHCbs;
	private int iBedrTot; // individuele sub-sectoren (iSecGI/iSecHJ/iSecKL/iSecMN/iSecOQ/iSecRU) hergebruiken de bestaande velden hierboven
	private int iAutoOther, iMotor;
	private int iBevRealization2025;
	private int iVoedingsgebiedId;
	private int iSAT, iStedelijkheid;
	private int iSolarCount;
	private int iSolarKwp;
	private int iMunAvg;
	//WarmteTransitie (RVO): alleen de 6 velden met daadwerkelijk signaal voor
	//toekomstige warmtestrategie (heat pump / warmtenet / aardgasvrij), de rest
	//van de RVO-attributen is bij bron al weggefilterd (make_warmtetransitie_csv.py _KEEP).
	private int iWtpActiedoel, iWtpEnergiedr, iWtpEnBrZOmz;
	private int iWtpWngCheck, iWtpWngTypeW, iWtpUtilCheck;
	private int[] iElecSector = new int[SECTOR_CODES.length];
	private int[] iGasSector  = new int[SECTOR_CODES.length];
	private int iSectorEqual;
	private int iCarBev, iCarPhev, iVanEv, iTruckEv;

	public NeighborhoodRowParser(Map<String, GridNodeData> gridnodesByGridnodeId, Map<String, List<WindfarmData>> windfarmsByBuurtcode, Map<String, List<SolarfarmData>> solarfarmsByBuurtcode, String evScenario, int evYear) {
		this.gridnodesByGridnodeId = gridnodesByGridnodeId;
		this.windfarmsByBuurtcode = windfarmsByBuurtcode;
		this.solarfarmsByBuurtcode = solarfarmsByBuurtcode;
		this.evScenario = evScenario;
		this.evYear = evYear;
	}

	/** buurtcode -> which of its fields were never populated from source data. */
	public Map<String, FieldProvenance> getProvenanceByBuurtcode() {
		return provenanceByBuurtcode;
	}

	@Override
	public void initColumns(String[] h) {
		iName    = col(h, "wijken_en_buurten");
		iCode    = col(h, "codering");
		iWKT     = col(h, "wkt_geometry");
		iLat     = col(h, "latitude");
		iLon     = col(h, "longitude");
		iSAL     = col(h, "oppervlakte_land");
		iSAW     = col(h, "oppervlakte_water");

		iHH      = col(h, "huishoudens_totaal");
		iGasFree = col(h, "aardgasvrije_woningen");
		iGasH    = col(h, "aardgaswoningen");
		iSolar   = col(h, "woningen_met_zonnestroom");
		iElecH   = col(h, "woningen_hoofdzakelijk_elektrisch_verwarmd");
		iChargeP = col(h, "aantal_publieke_laadpalen");

		iElek    = col(h, "gemiddelde_elektriciteitslevering");
		iElekFb  = col(h, "gemiddelde_elektriciteitsteruglevering");
		iGas     = col(h, "gemiddeld_aardgasverbruik");

		iSecA    = col(h, "a_landbouw_bosbouw_en_visserij");
		iSecBF   = col(h, "bf_nijverheid_en_energie");
		iSecGI   = col(h, "gi_handel_en_horeca");
		iSecHJ   = col(h, "hj_vervoer_informatie_en_communicatie");
		iSecKL   = col(h, "kl_financiele_diensten_onroerend_goed");
		iSecMN   = col(h, "mn_zakelijke_dienstverlening");
		iSecOQ   = col(h, "oq_overheid_onderwijs_en_zorg");
		iSecRU   = col(h, "ru_cultuur_recreatie_overige_diensten");

		iAutoT   = col(h, "personenautos_totaal");
		// bestelautos_totaal / vrachtautos_totaal are not a CBS field — CBS only publishes
		// personenauto's per buurt. These columns are a modelled estimate produced by
		// make_bedrijfswagens_csv.py (dasymetric PC4->buurt distribution of RDW's current
		// combined "Bedrijfsauto" count, split via the CBS 85236NED bestelauto/vrachtauto
		// ratio) — see data_loader/README.md ("Bedrijfswagens-schatting") for the full
		// methodology and caveats. col() returns -1 (so totalVans/totalTrucks parse as 0)
		// until that pipeline phase (--bedrijfswagens) has been run at least once.
		iVanT    = col(h, "bestelautos_totaal");
		iTruckT  = col(h, "vrachtautos_totaal");

		iCV      = col(h, "individuele_cv");
		iBlok    = col(h, "blokverwarming");
		iStHG    = col(h, "stadsverwarming_hoog_gas");
		iStLG    = col(h, "stadsverwarming_laag_gas");
		iStZG    = col(h, "stadsverwarming_zonder_gas");
		iElHG    = col(h, "elektrisch_hoog_gas");
		iElLG    = col(h, "elektrisch_laag_gas");
		iElZG    = col(h, "elektrisch_zonder_gas");

		iGmNaam  = col(h, "gemeentenaam");

		iPop      = col(h, "aantal_inwoners");
		iHStock   = col(h, "woningvoorraad_woningvoorraad");
		iPctSFH   = col(h, "percentage_eengezinswoning");
		iPctRow     = col(h, "percentage_tussenwoning_eengezings");
		iPctCorner  = col(h, "percentage_hoekwoning_eengezings");
		iPctSemiDet = col(h, "percentage_twee_onder_een_kap_eengezings");
		iPctDet     = col(h, "percentage_vrijstaande_woning_eengezings");
		iPctMFH   = col(h, "percentage_meergezinswoning");
		iPctOwn   = col(h, "koopwoningen_koopwoningen");
		iPctRent  = col(h, "huurwoningen_totaal");
		iPctCorp  = col(h, "in_bezit_woningcorporatie");
		iPctOthL  = col(h, "in_bezit_overige_verhuurders");
		iPctUnkO  = col(h, "eigendom_onbekend");
		iPctPre00 = col(h, "bouwjaar_voor_2000");
		iPctPost00 = col(h, "bouwjaar_vanaf_2000");
		iPctDHCbs  = col(h, "percentage_woningen_met_stadsverwarming");

		iBedrTot = col(h, "bedrijfsvestigingen_totaal");
		// iSecGI/iSecHJ/iSecKL/iSecMN/iSecOQ/iSecRU zijn al hierboven ingelezen (voor de GU-som)

		iAutoOther  = col(h, "personenautos_overige_brandstof");
		iMotor      = col(h, "motorfietsen");
		iBevRealization2025 = col(h, "ev_car_bev_realization_2025");

		// Capaciteitskaart-koppeling (make_capaciteitskaart_csv.py) — dominant voedingsgebied_id
		// (RNB) voor deze buurt, via PC6-overlap. Wordt gridnode_id zodra het voedingsgebied ook
		// echt als GridNodeData geladen is, zie TransformerRowParser.
		iVoedingsgebiedId = col(h, "voedingsgebied_id");

		iSAT           = col(h, "oppervlakte_totaal");
		iStedelijkheid = col(h, "mate_van_stedelijkheid");

		iSolarCount = col(h, "solar_woningen_count");
		iSolarKwp   = col(h, "solar_woningen_kwp");
		iMunAvg     = col(h, "data_from_mun_average");

		// WarmteTransitie-plan (RVO) — alleen de 6 velden met strategiesignaal;
		// rest is bij bron al weggefilterd (make_warmtetransitie_csv.py _KEEP).
		iWtpActiedoel = col(h, "wtp_actiedoelen");
		iWtpEnergiedr = col(h, "wtp_energiedragers");
		iWtpEnBrZOmz  = col(h, "wtp_energiebronnen_z_omz");
		iWtpWngCheck  = col(h, "wtp_wng_check");
		iWtpWngTypeW  = col(h, "wtp_wng_type_wnet");
		iWtpUtilCheck = col(h, "wtp_util_check");

		// Sectorale elektriciteit/aardgas (energie_bron / energie_bron_url bewust niet
		// gelezen). Kolomnamen dragen een eenheid-suffix die per run kan verschillen
		// (CBS vs. Klimaatmonitor), dus deze worden op prefix gezocht, niet exacte naam.
		for (int i = 0; i < SECTOR_CODES.length; i++) {
			iElecSector[i] = colPrefix(h, "elec_verbruik_" + SECTOR_CODES[i] + "_");
			iGasSector[i]  = colPrefix(h, "gas_verbruik_"  + SECTOR_CODES[i] + "_");
		}
		iSectorEqual = col(h, "energieverbruik_sector_gelijk_verdeeld");

		String sy = evScenario + "_" + evYear;
		iCarBev  = col(h, "ev_car_bev_"  + sy);
		iCarPhev = col(h, "ev_car_phev_" + sy);
		iVanEv   = col(h, "ev_van_"      + sy);
		iTruckEv = col(h, "ev_truck_"    + sy);
	}

	@Override
	public String extractBuurtcode(String[] c) {
		if (c.length <= iCode) return null;
		return c[iCode].trim();
	}

	// Every column read via a literal col(h, "...") call above, i.e. always expected to
	// exist regardless of which optional pipeline phases have run. Deliberately excludes:
	//   - the colPrefix()-based sector elec_verbruik_*/gas_verbruik_* columns (unit suffix
	//     varies by source, so there's no one fixed literal name to check)
	//   - the scenario-dependent ev_car_bev_*/ev_car_phev_*/ev_van_*/ev_truck_* columns --
	//     their absence is data-dependent (e.g. "realization" only ever exists for car_bev,
	//     ElaadNL only covers a subset of buurten) not a schema bug, so listing them here
	//     would just produce constant, expected "missing column" noise
	private static final String[] REQUIRED_COLUMNS = {
		"wijken_en_buurten", "codering", "wkt_geometry", "latitude", "longitude",
		"oppervlakte_land", "oppervlakte_water",
		"huishoudens_totaal", "aardgasvrije_woningen", "aardgaswoningen",
		"woningen_met_zonnestroom", "woningen_hoofdzakelijk_elektrisch_verwarmd",
		"aantal_publieke_laadpalen",
		"gemiddelde_elektriciteitslevering", "gemiddelde_elektriciteitsteruglevering",
		"gemiddeld_aardgasverbruik",
		"a_landbouw_bosbouw_en_visserij", "bf_nijverheid_en_energie", "gi_handel_en_horeca",
		"hj_vervoer_informatie_en_communicatie", "kl_financiele_diensten_onroerend_goed",
		"mn_zakelijke_dienstverlening", "oq_overheid_onderwijs_en_zorg",
		"ru_cultuur_recreatie_overige_diensten",
		"personenautos_totaal", "bestelautos_totaal", "vrachtautos_totaal",
		"individuele_cv", "blokverwarming", "stadsverwarming_hoog_gas",
		"stadsverwarming_laag_gas", "stadsverwarming_zonder_gas",
		"elektrisch_hoog_gas", "elektrisch_laag_gas", "elektrisch_zonder_gas",
		"gemeentenaam",
		"aantal_inwoners", "woningvoorraad_woningvoorraad", "percentage_eengezinswoning",
		"percentage_tussenwoning_eengezings", "percentage_hoekwoning_eengezings",
		"percentage_twee_onder_een_kap_eengezings", "percentage_vrijstaande_woning_eengezings",
		"percentage_meergezinswoning", "koopwoningen_koopwoningen", "huurwoningen_totaal",
		"in_bezit_woningcorporatie", "in_bezit_overige_verhuurders", "eigendom_onbekend",
		"bouwjaar_voor_2000", "bouwjaar_vanaf_2000", "percentage_woningen_met_stadsverwarming",
		"bedrijfsvestigingen_totaal", "personenautos_overige_brandstof", "motorfietsen",
		"ev_car_bev_realization_2025",
		"voedingsgebied_id",
		"oppervlakte_totaal", "mate_van_stedelijkheid",
		"solar_woningen_count", "solar_woningen_kwp", "data_from_mun_average",
		"wtp_actiedoelen", "wtp_energiedragers", "wtp_energiebronnen_z_omz",
		"wtp_wng_check", "wtp_wng_type_wnet", "wtp_util_check",
		"energieverbruik_sector_gelijk_verdeeld",
	};

	@Override
	public String[] requiredColumns() {
		return REQUIRED_COLUMNS;
	}

	@Override
	public GCNeighbourhoodData parseRow(String[] c) {
		String buurtcode = c[iCode].trim();
		// Canonical key, because the wind/solar sources spell the same buurt as "BU05050101" or "05050101"
		// depending on which pipeline phase wrote them; a raw-string join silently yields empty lists.
		String joinKey = CsvUtils.normalizeBuurtcode(buurtcode);
		int households = asInt(c, iHH);

		int totalCars   = asInt(c, iAutoT);
		int totalVans   = asInt(c, iVanT);
		int totalTrucks = asInt(c, iTruckT);

		int evCars   = asInt(c, iCarBev);
		int phevCars = asInt(c, iCarPhev);
		int evVans   = asInt(c, iVanEv);
		int evTrucks = asInt(c, iTruckEv);

		double[] elecSector = new double[SECTOR_CODES.length];
		double[] gasSector  = new double[SECTOR_CODES.length];
		double elecSectorTotal = 0.0, gasSectorTotal = 0.0;
		for (int i = 0; i < SECTOR_CODES.length; i++) {
			elecSector[i] = asDouble(c, iElecSector[i]);
			gasSector[i]  = asDouble(c, iGasSector[i]);
			elecSectorTotal += elecSector[i];
			gasSectorTotal  += gasSector[i];
		}

		String voedingsgebiedId = getString(c, iVoedingsgebiedId);
		String gridnodeId = (gridnodesByGridnodeId != null && gridnodesByGridnodeId.containsKey(voedingsgebiedId)) ? voedingsgebiedId : "";

		GCNeighbourhoodData nbh = GCNeighbourhoodData.builder()
			.neighbourhoodcode(buurtcode)
			.neighbourhoodname(getString(c, iName))
			.neighbourhoodtype(OL_GISObjectType.NEIGHBOURHOOD)
			.latitude(asDouble(c, iLat))
			.longitude(asDouble(c, iLon))
			.polygon(getString(c, iWKT))
			.avg_house_elec_delivery_kwh_p_yr(asDouble(c, iElek))
			.avg_house_gas_delivery_m3_p_yr(asDouble(c, iGas))
			.avg_number_of_cars_per_house(households > 0 ? (double) totalCars / households : 0.0)
			.total_comp_elec_delivery_kwh_p_yr(elecSectorTotal)
			.total_comp_gas_delivery_m3_p_yr(gasSectorTotal)
			.total_nr_comp_vans(totalVans)
			.total_nr_comp_trucks(totalTrucks)

			.surfaceAreaTotal_ha(asDouble(c, iSAT))
			.surfaceAreaLand_ha(asDouble(c, iSAL))
			.surfaceAreaWater_ha(asDouble(c, iSAW))
			.municipalityName(getString(c, iGmNaam))
			.municipalityCode(municipalityCodeOf(buurtcode))
			.urbanityDegree(asInt(c, iStedelijkheid))

			.nbOfHouseholds(households)
			.nbOfGasFreeHomes(asInt(c, iGasFree))
			.nbOfGasHomes(asInt(c, iGasH))
			.nbOfSolarHomes(asInt(c, iSolar))
			.nbOfElectricHeatingHomes(asInt(c, iElecH))
			.nbOfPublicChargingPoints(asInt(c, iChargeP))

			.population(asInt(c, iPop))
			.housingStock(asInt(c, iHStock))
			.percentageSingleFamilyHomes_pct(asDouble(c, iPctSFH))
			.percentageRowHomes_pct(asDouble(c, iPctRow))
			.percentageCornerHomes_pct(asDouble(c, iPctCorner))
			.percentageSemiDetachedHomes_pct(asDouble(c, iPctSemiDet))
			.percentageDetachedHomes_pct(asDouble(c, iPctDet))
			.percentageMultiFamilyHomes_pct(asDouble(c, iPctMFH))
			.percentageOwnerOccupied_pct(asDouble(c, iPctOwn))
			.percentageRental_pct(asDouble(c, iPctRent))
			.percentageOwnedByHousingCorporation_pct(asDouble(c, iPctCorp))
			.percentageOwnedByOtherLandlords_pct(asDouble(c, iPctOthL))
			.percentageOwnershipUnknown_pct(asDouble(c, iPctUnkO))
			.percentageBuiltBefore2000_pct(asDouble(c, iPctPre00))
			.percentageBuiltFrom2000_pct(asDouble(c, iPctPost00))
			.percentageDistrictHeatingCBS_pct(asDouble(c, iPctDHCbs))

			.avgElectricitFeedInHouseholds_kWhpHousehold(asDouble(c, iElekFb))

			// Hoofdverwarmingsinstallaties: elektrisch_hoog_gas = elektrisch verwarmd MET
			// substantieel gasverbruik = hybride; elektrisch_laag_gas + _zonder_gas = volledig
			// elektrisch; de drie stadsverwarming-kolommen samen = warmtenet; individuele_cv +
			// blokverwarming = gasketel. Bron is procenten, deze velden zijn fracties.
			.householdNaturalGasBurner((asDouble(c, iCV) + asDouble(c, iBlok)) / 100.0)
			.householdHybridHeatPump(asDouble(c, iElHG) / 100.0)
			.householdElectricHeatPump((asDouble(c, iElLG) + asDouble(c, iElZG)) / 100.0)
			.householdDistrictHeating((asDouble(c, iStZG) + asDouble(c, iStLG) + asDouble(c, iStHG)) / 100.0)
			.householdLowTempDistrictHeating(0.0)

			.nbOfSolarInstallations(asInt(c, iSolarCount))
			.solarWoningen_kWp(asDouble(c, iSolarKwp))
			.windfarms(windfarmsByBuurtcode == null ? List.of() : windfarmsByBuurtcode.getOrDefault(joinKey, List.of()))
			.solarfarms(solarfarmsByBuurtcode == null ? List.of() : solarfarmsByBuurtcode.getOrDefault(joinKey, List.of()))

			.numberOfEVCars(asInt(c, iBevRealization2025))
			.numberOfEVVans(0)
			.numberOfEVTrucks(0)
			.nbOfOtherFuelCars(asInt(c, iAutoOther))
			.nbOfMotorcycles(asInt(c, iMotor))
			.nbOfElectricCars(evCars)
			.nbOfElectricVans(evVans)
			.nbOfElectricTrucks(evTrucks)
			.nbOfHydrogenCars(0)
			.nbOfHydrogenVans(0)
			.nbOfHydrogenTrucks(0)
			.nbOfHybridCars(phevCars)
			.nbOfHybridVans(0)
			.nbOfHybridTrucks(0)
			.nbOfDieselCars(Math.max(0, totalCars - evCars - phevCars))
			.nbOfDieselVans(Math.max(0, totalVans - evVans))
			.nbOfDieselTrucks(Math.max(0, totalTrucks - evTrucks))

			.dataFilledFromMunicipalityAverage(asBoolean(c, iMunAvg))
			.gridnode_id(gridnodeId)

			.nbOfCompanyLocationsTotal(asInt(c, iBedrTot))
			.nbOfCompanyLocationsA(asInt(c, iSecA))
			.nbOfCompanyLocationsBF(asInt(c, iSecBF))
			.nbOfCompanyLocationsGI(asInt(c, iSecGI))
			.nbOfCompanyLocationsHJ(asInt(c, iSecHJ))
			.nbOfCompanyLocationsKL(asInt(c, iSecKL))
			.nbOfCompanyLocationsMN(asInt(c, iSecMN))
			.nbOfCompanyLocationsOQ(asInt(c, iSecOQ))
			.nbOfCompanyLocationsRU(asInt(c, iSecRU))

			.electricityDemandSectorA_kWh(elecSector[0])
			.electricityDemandSectorBF_kWh(elecSector[1])
			.electricityDemandSectorGI_kWh(elecSector[2])
			.electricityDemandSectorHJ_kWh(elecSector[3])
			.electricityDemandSectorKL_kWh(elecSector[4])
			.electricityDemandSectorMN_kWh(elecSector[5])
			.electricityDemandSectorOQ_kWh(elecSector[6])
			.electricityDemandSectorRU_kWh(elecSector[7])
			.gasDemandSectorA_m3(gasSector[0])
			.gasDemandSectorBF_m3(gasSector[1])
			.gasDemandSectorGI_m3(gasSector[2])
			.gasDemandSectorHJ_m3(gasSector[3])
			.gasDemandSectorKL_m3(gasSector[4])
			.gasDemandSectorMN_m3(gasSector[5])
			.gasDemandSectorOQ_m3(gasSector[6])
			.gasDemandSectorRU_m3(gasSector[7])
			.energyDemandSectorEquallyDistributed(asBoolean(c, iSectorEqual))

			.wtpActiedoelen(getString(c, iWtpActiedoel))
			.wtpEnergiedragers(getString(c, iWtpEnergiedr))
			.wtpEnergiebronnenZOmz(getString(c, iWtpEnBrZOmz))
			.wtpWngCheck(getString(c, iWtpWngCheck))
			.wtpWngTypeWnet(getString(c, iWtpWngTypeW))
			.wtpUtilCheck(getString(c, iWtpUtilCheck))
			.build();

		provenanceByBuurtcode.put(buurtcode, buildProvenance(c, gridnodeId));
		return nbh;
	}

	/** "BU05050101" -> "GM0505", same convention as CsvRowParser.passesGmFilter. */
	private static String municipalityCodeOf(String buurtcode) {
		String digits = buurtcode.replaceAll("[^0-9]", "");
		return digits.length() < 4 ? "" : "GM" + digits.substring(0, 4);
	}

	/**
	 * Markeert elk veld waarvan de brondata-cel ontbrak/leeg/"n.a." was als "unknown",
	 * zodat een placeholder-0 niet stilzwijgend voor een echte waarde wordt aangezien.
	 * GCNeighbourhoodData gebruikt primitieve velden, dus 0 is daar niet te onderscheiden
	 * van een echte 0 — vandaar dat de provenance naast het record wordt bijgehouden en
	 * niet erin.
	 *
	 * Bewust uitgesloten: identity/geometrie-velden (altijd aanwezig voor een echte
	 * buurtrij) en dataFilledFromMunicipalityAverage/energyDemandSectorEquallyDistributed
	 * (zijn zelf al een datakwaliteit-signaal, geen ambigue placeholder).
	 */
	private FieldProvenance buildProvenance(String[] c, String gridnodeId) {
		FieldProvenance fp = new FieldProvenance();
		if (CsvUtils.isMissing(c, iHH))       fp.markUnknown("nbOfHouseholds");
		if (CsvUtils.isMissing(c, iGasFree))  fp.markUnknown("nbOfGasFreeHomes");
		if (CsvUtils.isMissing(c, iGasH))     fp.markUnknown("nbOfGasHomes");
		if (CsvUtils.isMissing(c, iSolar))    fp.markUnknown("nbOfSolarHomes");
		if (CsvUtils.isMissing(c, iElecH))    fp.markUnknown("nbOfElectricHeatingHomes");
		if (CsvUtils.isMissing(c, iChargeP))  fp.markUnknown("nbOfPublicChargingPoints");
		if (CsvUtils.isMissing(c, iElek))     fp.markUnknown("avg_house_elec_delivery_kwh_p_yr");
		if (CsvUtils.isMissing(c, iElekFb))   fp.markUnknown("avgElectricitFeedInHouseholds_kWhpHousehold");
		if (CsvUtils.isMissing(c, iGas))      fp.markUnknown("avg_house_gas_delivery_m3_p_yr");
		if (CsvUtils.isMissing(c, iGmNaam))   fp.markUnknown("municipalityName");
		if (CsvUtils.isMissing(c, iPop))      fp.markUnknown("population");
		if (CsvUtils.isMissing(c, iHStock))   fp.markUnknown("housingStock");
		if (CsvUtils.isMissing(c, iPctSFH))   fp.markUnknown("percentageSingleFamilyHomes_pct");
		if (CsvUtils.isMissing(c, iPctRow))   fp.markUnknown("percentageRowHomes_pct");
		if (CsvUtils.isMissing(c, iPctCorner)) fp.markUnknown("percentageCornerHomes_pct");
		if (CsvUtils.isMissing(c, iPctSemiDet)) fp.markUnknown("percentageSemiDetachedHomes_pct");
		if (CsvUtils.isMissing(c, iPctDet))   fp.markUnknown("percentageDetachedHomes_pct");
		if (CsvUtils.isMissing(c, iPctMFH))   fp.markUnknown("percentageMultiFamilyHomes_pct");
		if (CsvUtils.isMissing(c, iPctOwn))   fp.markUnknown("percentageOwnerOccupied_pct");
		if (CsvUtils.isMissing(c, iPctRent))  fp.markUnknown("percentageRental_pct");
		if (CsvUtils.isMissing(c, iPctCorp))  fp.markUnknown("percentageOwnedByHousingCorporation_pct");
		if (CsvUtils.isMissing(c, iPctOthL))  fp.markUnknown("percentageOwnedByOtherLandlords_pct");
		if (CsvUtils.isMissing(c, iPctUnkO))  fp.markUnknown("percentageOwnershipUnknown_pct");
		if (CsvUtils.isMissing(c, iPctPre00)) fp.markUnknown("percentageBuiltBefore2000_pct");
		if (CsvUtils.isMissing(c, iPctPost00)) fp.markUnknown("percentageBuiltFrom2000_pct");
		if (CsvUtils.isMissing(c, iPctDHCbs)) fp.markUnknown("percentageDistrictHeatingCBS_pct");
		if (CsvUtils.isMissing(c, iBedrTot))  fp.markUnknown("nbOfCompanyLocationsTotal");
		if (CsvUtils.isMissing(c, iSecA))     fp.markUnknown("nbOfCompanyLocationsA");
		if (CsvUtils.isMissing(c, iSecBF))    fp.markUnknown("nbOfCompanyLocationsBF");
		if (CsvUtils.isMissing(c, iSecGI))    fp.markUnknown("nbOfCompanyLocationsGI");
		if (CsvUtils.isMissing(c, iSecHJ))    fp.markUnknown("nbOfCompanyLocationsHJ");
		if (CsvUtils.isMissing(c, iSecKL))    fp.markUnknown("nbOfCompanyLocationsKL");
		if (CsvUtils.isMissing(c, iSecMN))    fp.markUnknown("nbOfCompanyLocationsMN");
		if (CsvUtils.isMissing(c, iSecOQ))    fp.markUnknown("nbOfCompanyLocationsOQ");
		if (CsvUtils.isMissing(c, iSecRU))    fp.markUnknown("nbOfCompanyLocationsRU");
		if (CsvUtils.isMissing(c, iAutoT))    fp.markUnknown("avg_number_of_cars_per_house");
		if (CsvUtils.isMissing(c, iVanT))     fp.markUnknown("total_nr_comp_vans");
		if (CsvUtils.isMissing(c, iTruckT))   fp.markUnknown("total_nr_comp_trucks");
		if (CsvUtils.isMissing(c, iAutoOther)) fp.markUnknown("nbOfOtherFuelCars");
		if (CsvUtils.isMissing(c, iMotor))    fp.markUnknown("nbOfMotorcycles");
		if (CsvUtils.isMissing(c, iBevRealization2025)) fp.markUnknown("numberOfEVCars");
		if (CsvUtils.isMissing(c, iCarBev))   fp.markUnknown("nbOfElectricCars");
		if (CsvUtils.isMissing(c, iCarPhev))  fp.markUnknown("nbOfHybridCars");
		if (CsvUtils.isMissing(c, iVanEv))    fp.markUnknown("nbOfElectricVans");
		if (CsvUtils.isMissing(c, iTruckEv))  fp.markUnknown("nbOfElectricTrucks");
		if (gridnodeId.isEmpty())             fp.markUnknown("gridnode_id");
		if (CsvUtils.isMissing(c, iSAT))      fp.markUnknown("surfaceAreaTotal_ha");
		if (CsvUtils.isMissing(c, iStedelijkheid)) fp.markUnknown("urbanityDegree");
		if (CsvUtils.isMissing(c, iSolarCount)) fp.markUnknown("nbOfSolarInstallations");
		if (CsvUtils.isMissing(c, iSolarKwp)) fp.markUnknown("solarWoningen_kWp");
		if (CsvUtils.isMissing(c, iWtpActiedoel)) fp.markUnknown("wtpActiedoelen");
		if (CsvUtils.isMissing(c, iWtpEnergiedr)) fp.markUnknown("wtpEnergiedragers");
		if (CsvUtils.isMissing(c, iWtpEnBrZOmz))  fp.markUnknown("wtpEnergiebronnenZOmz");
		if (CsvUtils.isMissing(c, iWtpWngCheck))  fp.markUnknown("wtpWngCheck");
		if (CsvUtils.isMissing(c, iWtpWngTypeW))  fp.markUnknown("wtpWngTypeWnet");
		if (CsvUtils.isMissing(c, iWtpUtilCheck)) fp.markUnknown("wtpUtilCheck");
		for (int i = 0; i < SECTOR_CODES.length; i++) {
			String code = SECTOR_CODES[i].toUpperCase();
			if (CsvUtils.isMissing(c, iElecSector[i])) fp.markUnknown("electricityDemandSector" + code + "_kWh");
			if (CsvUtils.isMissing(c, iGasSector[i]))  fp.markUnknown("gasDemandSector" + code + "_m3");
		}
		return fp;
	}
}
