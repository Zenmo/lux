package energy.lux.dataassembler.region;

import energy.lux.dataassembler.CsvSource;
import energy.lux.dataassembler.CsvTarget;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * kerncijfers_buurten_{year}_met_geometrie.csv -> GCNeighbourhoods_{project}.csv, one row per selected neighbourhood.
 *
 * The header is exactly the field names of the loader's GCNeighbourhoodData and the NeighbourhoodData it
 * extends, lowercased. The nested fields are handled like this: companyCars/personalCars/vans/trucks are
 * flattened to fleet_fueltype, windfarms/solarfarms get their own file from the other creators, and
 * regionScenarioData is not written yet.
 *
 * A column the source has no value for is written empty, never as a zero or a false. The loader reads an
 * empty cell as null and means "unknown" by it, and that distinction is worth keeping: a neighbourhood with no
 * measured EV count is not a neighbourhood without EVs. Only a value the source states, or one derived from values
 * it states, is written.
 */
public class GCNeighbourhoodDataAssembler {

	private static final String[] SECTOR_CODES = {"a", "bf", "gi", "h", "j", "kl", "mn", "oq", "ru"};
	// CBS counts company locations for H and J together.
	private static final String[] COMPANY_LOCATION_CODES = {"a", "bf", "gi", "hj", "kl", "mn", "oq", "ru"};
	private static final String[] FUEL_TYPES = {"nbofelectric", "nbofhydrogen", "nbofgasoline", "nbofdiesel", "nbofhybrid"};
	private static final String[] FLEETS = {"companycars", "personalcars", "vans", "trucks"};
	private static final String[] HEATING_SECTORS = {"household", "services", "industry", "agriculture"};
	// The services sectors whose base load includes cooling; A, BF (industry) and J (ICT) do not.
	private static final String[] SERVICES_CODES = {"gi", "h", "kl", "mn", "oq", "ru"};

	public static final List<String> COLUMNS = columns();

	protected final String sourceFileFormat;
	protected final String targetFileFormat;
	protected final Map<String, Double> sdeRooftopPV_kW = new HashMap<>();

	// Cooling as a share of the base-load electricity, from the ETM nl2023 present values (every municipality dataset
	// has the same split): electricity_used_for_cooling_in_households / households_final_demand_for_electricity_excluding_
	// space_heating_and_hot_water, and electricity_used_for_cooling_in_buildings / buildings_final_demand_for_electricity_
	// excluding_space_heating. CBS measures no cooling, so this is the one estimate in the file.
	protected double coolingShareOfBaseloadHouseholds_fr = 0.0224;
	protected double coolingShareOfBaseloadServices_fr = 0.1844;

	public GCNeighbourhoodDataAssembler() { this("kerncijfers_buurten_%d_met_geometrie.csv", "GCNeighbourhoods_%s.csv"); }

	public GCNeighbourhoodDataAssembler(String sourceFileFormat, String targetFileFormat) { this.sourceFileFormat = sourceFileFormat; this.targetFileFormat = targetFileFormat; }

	public Path sourceFile(Path sourceDir, int year) { return sourceDir.resolve(String.format(sourceFileFormat, year)); }

	public Path targetFile(Path targetDir, String projectName) { return targetDir.resolve(String.format(targetFileFormat, projectName)); }

	private static List<String> columns() {
		List<String> c = new ArrayList<>();
		c.add("neighbourhoodcode"); c.add("neighbourhoodname"); c.add("districtcode"); c.add("neighbourhoodtype");
		c.add("latitude"); c.add("longitude"); c.add("polygon");
		c.add("avg_house_elec_delivery_kwh_p_yr"); c.add("avg_house_gas_delivery_m3_p_yr"); c.add("avg_number_of_cars_per_house");
		c.add("total_comp_elec_delivery_kwh_p_yr"); c.add("total_comp_gas_delivery_m3_p_yr");
		c.add("total_nr_comp_cars"); c.add("total_nr_comp_vans"); c.add("total_nr_comp_trucks");
		c.add("surfaceareatotal_ha"); c.add("surfacearealand_ha"); c.add("surfaceareawater_ha");
		c.add("municipalityname"); c.add("municipalitycode"); c.add("isbusinesspark");
		c.add("nbofhouseholds"); c.add("population"); c.add("housingstock");
		for (String sector : HEATING_SECTORS) {
			c.add(sector + "naturalgasburner_fr"); c.add(sector + "hybridheatpump_fr"); c.add(sector + "electricheatpump_fr");
			c.add(sector + "districtheating_fr"); c.add(sector + "lowtempdistrictheating_fr");
		}
		c.add("gridcapacitydelivery_kw"); c.add("gridcapacityfeedin_kw");
		c.add("rooftopsolarinstalledcapacitycompanies_kw"); c.add("rooftopsolarinstalledcapacityhouses_kw");
		c.add("rooftopsolarpotentialcompanies_kw"); c.add("rooftopsolarpotentialhouses_kw");
		for (String fleet : FLEETS) for (String fuel : FUEL_TYPES) c.add(fleet + "_" + fuel);
		c.add("nbofmotorcycles"); c.add("nbofpublicchargingpoints"); c.add("gridnode_id");
		c.add("nbofcompanylocationstotal");
		for (String s : COMPANY_LOCATION_CODES) c.add("nbofcompanylocations" + s);
		for (String s : SECTOR_CODES) c.add("electricitydemandsector" + s + "_kwh");
		c.add("electricitydemandcoolinghouseholds_kwh"); c.add("electricitydemandcoolingservices_kwh");
		for (String s : SECTOR_CODES) c.add("gasdemandsector" + s + "_m3");
		return List.copyOf(c);
	}

	public void assembleData(Path sourceDir, Path targetDir, int year, String projectName, Set<String> nbhCodes) throws IOException {
		Path sourceFile = sourceFile(sourceDir, year), targetFile = targetFile(targetDir, projectName);
		if (!RegionDataAssembler.present(sourceFile)) return;
		readSdeRooftopPV(sourceDir);
		try (CsvSource r = CsvSource.open(sourceFile); CsvTarget w = CsvTarget.open(targetFile, COLUMNS)) {
			while (r.next()) {
				String neighbourhoodCode = r.raw("codering");
				if (!RegionDataAssembler.inSelection(nbhCodes, neighbourhoodCode)) continue;
				w.write(row(r, neighbourhoodCode));
			}
			System.out.println("[RegionDataAssembler] " + targetFile.getFileName() + ": " + w.rowsWritten() + " neighbourhoods");
		}
	}

	protected void readSdeRooftopPV(Path sourceDir) throws IOException {
		sdeRooftopPV_kW.clear();
		Path sdeFile = sourceDir.resolve(SolarFarmDataAssembler.SDE_FILE_NAME);
		if (!RegionDataAssembler.present(sdeFile)) {
			return;
		}
		try (CsvSource r = CsvSource.open(sdeFile)) {
			while (r.next()) {
				Double ratedPower_MW = r.number("V_MW");
				if (ratedPower_MW != null && SolarFarmDataAssembler.isRealisedSolar(r) && !SolarFarmDataAssembler.isFieldSystem(r)) {
					sdeRooftopPV_kW.merge(CsvSource.normalizeNeighbourhoodCode(r.raw("buurtcode_2023")), ratedPower_MW * 1000.0, Double::sum);
				}
			}
		}
	}

	protected Map<String, String> row(CsvSource r, String neighbourhoodCode) {
		Double households = r.number("huishoudens_totaal");
		Double totalCars = r.number("personenautos_totaal");
		Double totalVans = r.number("bestelautos_totaal"), totalTrucks = r.number("vrachtautos_totaal");
		Double bevCars = r.number("ev_car_bev_realization_2025");
		Double gasolineCars = r.number("personenautos_brandstof_benzine");

		Map<String, String> row = CsvTarget.row();
		row.put("neighbourhoodcode", neighbourhoodCode);
		row.put("neighbourhoodname", r.raw("wijken_en_buurten"));
		row.put("districtcode", "");
		//Not from the source but from the file itself: every row in here is a neighbourhood.
		row.put("neighbourhoodtype", "NEIGHBOURHOOD");
		row.put("latitude", CsvSource.format(r.number("latitude")));
		row.put("longitude", CsvSource.format(r.number("longitude")));
		row.put("polygon", r.raw("wkt_geometry"));
		row.put("avg_house_elec_delivery_kwh_p_yr", CsvSource.format(r.number("gemiddelde_elektriciteitslevering")));
		row.put("avg_house_gas_delivery_m3_p_yr", CsvSource.format(r.number("gemiddeld_aardgasverbruik")));
		row.put("avg_number_of_cars_per_house", CsvSource.format(perHousehold(totalCars, households)));
		row.put("total_comp_elec_delivery_kwh_p_yr", CsvSource.format(sumOfSectors(r, "elec_verbruik_", "_kwh")));
		row.put("total_comp_gas_delivery_m3_p_yr", CsvSource.format(sumOfSectors(r, "gas_verbruik_", "_m3")));
		row.put("total_nr_comp_cars", "");
		row.put("total_nr_comp_vans", CsvSource.format(totalVans));
		row.put("total_nr_comp_trucks", CsvSource.format(totalTrucks));

		row.put("surfaceareatotal_ha", CsvSource.format(r.number("oppervlakte_totaal")));
		row.put("surfacearealand_ha", CsvSource.format(r.number("oppervlakte_land")));
		row.put("surfaceareawater_ha", CsvSource.format(r.number("oppervlakte_water")));
		row.put("municipalityname", r.raw("gemeentenaam"));
		row.put("municipalitycode", CsvSource.normalizeMunicipalityCode(neighbourhoodCode));
		row.put("isbusinesspark", "");
		row.put("nbofhouseholds", CsvSource.format(households));
		row.put("population", CsvSource.format(r.number("aantal_inwoners")));
		row.put("housingstock", CsvSource.format(r.number("woningvoorraad_woningvoorraad")));

		//Heating: the source is in percentages, these columns in fractions. elektrisch_hoog_gas is hybrid, not fully electric.
		//Only the known non-gas shares are written; the gas burner is the remainder the loader derives from them. individuele_cv
		//and blokverwarming are a different statistic from the stadsverwarming columns and already count the same homes, so
		//adding all of them put 2039 of the 14574 neighbourhoods over 100%.
		row.put("householdnaturalgasburner_fr", "");
		row.put("householdhybridheatpump_fr", CsvSource.format(fractionOfSum(r.number("elektrisch_hoog_gas"))));
		//Fully electric = low gas use + no gas use at all. elektrisch_zonder_gas is the purely electric home (mostly an
		//all-electric heat pump); older kerncijfers exports lack the column, so it only counts when the source has it.
		row.put("householdelectricheatpump_fr", CsvSource.format(r.has("elektrisch_zonder_gas")
				? fractionOfSum(r.number("elektrisch_laag_gas"), r.number("elektrisch_zonder_gas"))
				: fractionOfSum(r.number("elektrisch_laag_gas"))));
		row.put("householddistrictheating_fr", CsvSource.format(fractionOfSum(r.number("stadsverwarming_zonder_gas"), r.number("stadsverwarming_laag_gas"), r.number("stadsverwarming_hoog_gas"))));
		//CBS Hoofdverwarmingsinstallaties does not split out low temperature, and covers households only.
		row.put("householdlowtempdistrictheating_fr", "");
		for (String sector : new String[]{"services", "industry", "agriculture"}) {
			row.put(sector + "naturalgasburner_fr", ""); row.put(sector + "hybridheatpump_fr", ""); row.put(sector + "electricheatpump_fr", "");
			row.put(sector + "districtheating_fr", ""); row.put(sector + "lowtempdistrictheating_fr", "");
		}

		row.put("gridcapacitydelivery_kw", "");
		row.put("gridcapacityfeedin_kw", "");
		row.put("rooftopsolarinstalledcapacitycompanies_kw", CsvSource.format(companyPV(r)));
		row.put("rooftopsolarinstalledcapacityhouses_kw", CsvSource.format(householdPV(r)));
		row.put("rooftopsolarpotentialcompanies_kw", "");
		row.put("rooftopsolarpotentialhouses_kw", "");

		//No source for company cars. ev_car_bev_realization_2025 is the only measured EV count, and CBS splits cars
		//into petrol and other only, so diesel is whatever is left of that other.
		putFleet(row, "companycars", null, null, null, null, null);
		putFleet(row, "personalcars", bevCars, null, gasolineCars, remainder(totalCars, bevCars, gasolineCars), null);
		putFleet(row, "vans", null, null, null, totalVans, null);
		putFleet(row, "trucks", null, null, null, totalTrucks, null);

		row.put("nbofmotorcycles", CsvSource.format(r.number("motorfietsen")));
		row.put("nbofpublicchargingpoints", CsvSource.format(r.number("aantal_publieke_laadpalen")));
		row.put("gridnode_id", r.text("voedingsgebied_id"));

		row.put("nbofcompanylocationstotal", CsvSource.format(r.number("bedrijfsvestigingen_totaal")));
		row.put("nbofcompanylocationsa", CsvSource.format(r.number("a_landbouw_bosbouw_en_visserij")));
		row.put("nbofcompanylocationsbf", CsvSource.format(r.number("bf_nijverheid_en_energie")));
		row.put("nbofcompanylocationsgi", CsvSource.format(r.number("gi_handel_en_horeca")));
		row.put("nbofcompanylocationshj", CsvSource.format(r.number("hj_vervoer_informatie_en_communicatie")));
		row.put("nbofcompanylocationskl", CsvSource.format(r.number("kl_financiele_diensten_onroerend_goed")));
		row.put("nbofcompanylocationsmn", CsvSource.format(r.number("mn_zakelijke_dienstverlening")));
		row.put("nbofcompanylocationsoq", CsvSource.format(r.number("oq_overheid_onderwijs_en_zorg")));
		row.put("nbofcompanylocationsru", CsvSource.format(r.number("ru_cultuur_recreatie_overige_diensten")));

		for (String s : SECTOR_CODES) row.put("electricitydemandsector" + s + "_kwh", CsvSource.format(r.number("elec_verbruik_" + s + "_kwh")));
		//Part of the base load above that is cooling; the loader gives it its own asset with the cooling profile.
		row.put("electricitydemandcoolinghouseholds_kwh", CsvSource.format(share(product(r.number("gemiddelde_elektriciteitslevering"), households), coolingShareOfBaseloadHouseholds_fr)));
		row.put("electricitydemandcoolingservices_kwh", CsvSource.format(share(sumOf(r, "elec_verbruik_", "_kwh", SERVICES_CODES), coolingShareOfBaseloadServices_fr)));
		for (String s : SECTOR_CODES) row.put("gasdemandsector" + s + "_m3", CsvSource.format(r.number("gas_verbruik_" + s + "_m3")));

		return row;
	}

	private static void putFleet(Map<String, String> row, String fleet, Double electric, Double hydrogen, Double gasoline, Double diesel, Double hybrid) {
		row.put(fleet + "_nbofelectric", CsvSource.format(electric));
		row.put(fleet + "_nbofhydrogen", CsvSource.format(hydrogen));
		row.put(fleet + "_nbofgasoline", CsvSource.format(gasoline));
		row.put(fleet + "_nbofdiesel", CsvSource.format(diesel));
		row.put(fleet + "_nbofhybrid", CsvSource.format(hybrid));
	}

	/** installed_small_scale_kw is not in the neighbourhoods CSV yet, so today solar_woningen_kwp always fills this. */
	protected Double householdPV(CsvSource r) {
		Double smallScale = r.number("installed_small_scale_kw");
		return smallScale != null ? smallScale : r.number("solar_woningen_kwp");
	}

	//installed_large_scale_kw if the source has it, otherwise the SDE rooftop systems
	protected Double companyPV(CsvSource r) {
		Double largeScale = r.number("installed_large_scale_kw");
		return largeScale != null ? largeScale : sdeRooftopPV_kW.get(CsvSource.normalizeNeighbourhoodCode(r.raw("codering")));
	}

	/** Empty when the source says nothing; only "true" or "false" when there is a value. */
	private static String bool(String raw) { return raw == null ? "" : String.valueOf("true".equalsIgnoreCase(raw)); }

	/** Unknown does not count as zero: if one of the parts is missing, the whole fraction is unknown. */
	private static Double fractionOfSum(Double... percentages) {
		double total = 0.0;
		for (Double p : percentages) { if (p == null) return null; total += p; }
		return total / 100.0;
	}

	/** Unknown does not count as zero: if a sector is missing, the total across sectors is unknown. */
	private static Double sumOfSectors(CsvSource r, String prefix, String suffix) {
		return sumOf(r, prefix, suffix, SECTOR_CODES);
	}

	private static Double sumOf(CsvSource r, String prefix, String suffix, String[] sectorCodes) {
		double total = 0.0;
		for (String s : sectorCodes) { Double v = r.number(prefix + s + suffix); if (v == null) return null; total += v; }
		return total;
	}

	private static Double product(Double a, Double b) { return (a == null || b == null) ? null : a * b; }

	private static Double share(Double total, double share_fr) { return total == null ? null : total * share_fr; }

	private static Double perHousehold(Double value, Double households) {
		return (value == null || households == null || households == 0.0) ? null : value / households;
	}

	/**
	 * Whatever is left of the measured total. Only the total has to be known: an unknown sub-fleet counts as zero
	 * in this subtraction, as it does in the loader, or a neighbourhood with no measured EV count would end up
	 * with no diesel cars either.
	 */
	private static Double remainder(Double total, Double... parts) {
		if (total == null) return null;
		double rest = total;
		for (Double p : parts) rest -= (p == null ? 0.0 : p);
		return Math.max(0.0, rest);
	}
}
