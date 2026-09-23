package energy.lux.dataassembler.region;

import energy.lux.dataassembler.CsvSource;
import energy.lux.dataassembler.CsvTarget;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * kerncijfers_buurten_{jaar}_met_geometrie.csv -> GCNeighbourhoods_{project}.csv, one row per selected buurt.
 *
 * The header is exactly the field names of the loader's GCNeighbourhoodData and the NeighbourhoodData it
 * extends, lowercased. The nested fields are handled like this: companyCars/personalCars/vans/trucks are
 * flattened to fleet_fueltype, windfarms/solarfarms get their own file from the other creators, and
 * regionScenarioData is not written yet.
 *
 * A column the source has no value for is written empty, never as a zero or a false. The loader reads an
 * empty cell as null and means "unknown" by it, and that distinction is worth keeping: a buurt with no
 * measured EV count is not a buurt without EVs. Only a value the source states, or one derived from values
 * it states, is written.
 */
public class GCNeighbourhoodDataAssembler {

	private static final String[] SECTOR_CODES = {"a", "bf", "gi", "hj", "kl", "mn", "oq", "ru"};
	private static final String[] FUEL_TYPES = {"nbofelectric", "nbofhydrogen", "nbofgasoline", "nbofdiesel", "nbofhybrid"};
	private static final String[] FLEETS = {"companycars", "personalcars", "vans", "trucks"};
	private static final String[] HEATING_SECTORS = {"household", "services", "industry", "agriculture"};

	public static final List<String> COLUMNS = columns();

	protected final String sourceFileFormat;
	protected final String targetFileFormat;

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
		c.add("municipalityname"); c.add("municipalitycode"); c.add("isbusinesspark"); c.add("urbanitydegree");
		c.add("nbofhouseholds"); c.add("population"); c.add("housingstock");
		c.add("avgelectricitfeedinhouseholds_kwhphousehold");
		for (String sector : HEATING_SECTORS) {
			c.add(sector + "naturalgasburner_fr"); c.add(sector + "hybridheatpump_fr"); c.add(sector + "electricheatpump_fr");
			c.add(sector + "districtheating_fr"); c.add(sector + "lowtempdistrictheating_fr");
		}
		c.add("gridcapacitydelivery_kw"); c.add("gridcapacityfeedin_kw");
		c.add("rooftopsolarinstalledcapacitycompanies_kw"); c.add("rooftopsolarinstalledcapacityhouses_kw");
		c.add("rooftopsolarpotentialcompanies_kw"); c.add("rooftopsolarpotentialhouses_kw");
		c.add("nbofsolarinstallations"); c.add("solarwoningen_kwp");
		for (String fleet : FLEETS) for (String fuel : FUEL_TYPES) c.add(fleet + "_" + fuel);
		c.add("nbofmotorcycles"); c.add("nbofpublicchargingpoints"); c.add("gridnode_id");
		c.add("nbofcompanylocationstotal");
		for (String s : SECTOR_CODES) c.add("nbofcompanylocations" + s);
		for (String s : SECTOR_CODES) c.add("electricitydemandsector" + s + "_kwh");
		for (String s : SECTOR_CODES) c.add("gasdemandsector" + s + "_m3");
		c.add("datafilledfrommunicipalityaverage"); c.add("energydemandsectorequallydistributed");
		return List.copyOf(c);
	}

	public void assembleData(Path sourceDir, Path targetDir, int year, String projectName, Set<String> nbhCodes) throws IOException {
		Path sourceFile = sourceFile(sourceDir, year), targetFile = targetFile(targetDir, projectName);
		if (!RegionDataAssembler.present(sourceFile)) return;
		try (CsvSource r = CsvSource.open(sourceFile); CsvTarget w = CsvTarget.open(targetFile, COLUMNS)) {
			while (r.next()) {
				String buurtcode = r.raw("codering");
				if (!RegionDataAssembler.inSelection(nbhCodes, buurtcode)) continue;
				w.write(row(r, buurtcode));
			}
			System.out.println("[RegionDataAssembler] " + targetFile.getFileName() + ": " + w.rowsWritten() + " buurten");
		}
	}

	protected Map<String, String> row(CsvSource r, String buurtcode) {
		Double households = r.number("huishoudens_totaal");
		Double totalCars = r.number("personenautos_totaal");
		Double totalVans = r.number("bestelautos_totaal"), totalTrucks = r.number("vrachtautos_totaal");
		Double bevCars = r.number("ev_car_bev_realization_2025");
		Double gasolineCars = r.number("personenautos_brandstof_benzine");

		Map<String, String> row = CsvTarget.row();
		row.put("neighbourhoodcode", buurtcode);
		row.put("neighbourhoodname", r.raw("wijken_en_buurten"));
		row.put("districtcode", "");
		//Niet uit de bron maar uit het bestand zelf: elke rij hierin is een buurt.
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
		row.put("municipalitycode", CsvSource.normalizeGemeentecode(buurtcode));
		row.put("isbusinesspark", "");
		row.put("urbanitydegree", CsvSource.format(r.number("mate_van_stedelijkheid")));
		row.put("nbofhouseholds", CsvSource.format(households));
		row.put("population", CsvSource.format(r.number("aantal_inwoners")));
		row.put("housingstock", CsvSource.format(r.number("woningvoorraad_woningvoorraad")));
		row.put("avgelectricitfeedinhouseholds_kwhphousehold", CsvSource.format(r.number("gemiddelde_elektriciteitsteruglevering")));

		//Verwarming: bron in procenten, deze kolommen in fracties. elektrisch_hoog_gas is hybride, niet volledig elektrisch.
		row.put("householdnaturalgasburner_fr", CsvSource.format(fractionOfSum(r.number("individuele_cv"), r.number("blokverwarming"))));
		row.put("householdhybridheatpump_fr", CsvSource.format(fractionOfSum(r.number("elektrisch_hoog_gas"))));
		row.put("householdelectricheatpump_fr", CsvSource.format(fractionOfSum(r.number("elektrisch_laag_gas"), r.number("elektrisch_zonder_gas"))));
		row.put("householddistrictheating_fr", CsvSource.format(fractionOfSum(r.number("stadsverwarming_zonder_gas"), r.number("stadsverwarming_laag_gas"), r.number("stadsverwarming_hoog_gas"))));
		//CBS Hoofdverwarmingsinstallaties splitst lage temperatuur niet af, en dekt alleen huishoudens.
		row.put("householdlowtempdistrictheating_fr", "");
		for (String sector : new String[]{"services", "industry", "agriculture"}) {
			row.put(sector + "naturalgasburner_fr", ""); row.put(sector + "hybridheatpump_fr", ""); row.put(sector + "electricheatpump_fr", "");
			row.put(sector + "districtheating_fr", ""); row.put(sector + "lowtempdistrictheating_fr", "");
		}

		row.put("gridcapacitydelivery_kw", "");
		row.put("gridcapacityfeedin_kw", "");
		row.put("rooftopsolarinstalledcapacitycompanies_kw", "");
		row.put("rooftopsolarinstalledcapacityhouses_kw", CsvSource.format(r.number("solar_woningen_kwp")));
		row.put("rooftopsolarpotentialcompanies_kw", "");
		row.put("rooftopsolarpotentialhouses_kw", "");
		row.put("nbofsolarinstallations", CsvSource.format(r.number("solar_woningen_count")));
		row.put("solarwoningen_kwp", CsvSource.format(r.number("solar_woningen_kwp")));

		//Geen bron voor zakelijke personenauto's. ev_car_bev_realization_2025 is de enige gemeten EV-telling, en
		//CBS splitst personenauto's alleen in benzine en overige, dus diesel is de rest van die overige.
		putFleet(row, "companycars", null, null, null, null, null);
		putFleet(row, "personalcars", bevCars, null, gasolineCars, remainder(totalCars, bevCars, gasolineCars), null);
		putFleet(row, "vans", null, null, null, totalVans, null);
		putFleet(row, "trucks", null, null, null, totalTrucks, null);

		row.put("nbofmotorcycles", CsvSource.format(r.number("motorfietsen")));
		row.put("nbofpublicchargingpoints", CsvSource.format(r.number("aantal_publieke_laadpalen")));
		row.put("gridnode_id", r.raw("voedingsgebied_id"));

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
		for (String s : SECTOR_CODES) row.put("gasdemandsector" + s + "_m3", CsvSource.format(r.number("gas_verbruik_" + s + "_m3")));

		row.put("datafilledfrommunicipalityaverage", bool(r.raw("data_from_mun_average")));
		row.put("energydemandsectorequallydistributed", bool(r.raw("energieverbruik_sector_gelijk_verdeeld")));
		return row;
	}

	private static void putFleet(Map<String, String> row, String fleet, Double electric, Double hydrogen, Double gasoline, Double diesel, Double hybrid) {
		row.put(fleet + "_nbofelectric", CsvSource.format(electric));
		row.put(fleet + "_nbofhydrogen", CsvSource.format(hydrogen));
		row.put(fleet + "_nbofgasoline", CsvSource.format(gasoline));
		row.put(fleet + "_nbofdiesel", CsvSource.format(diesel));
		row.put(fleet + "_nbofhybrid", CsvSource.format(hybrid));
	}

	/** Leeg als de bron niets zegt; alleen "true" of "false" als er wel een waarde staat. */
	private static String bool(String raw) { return raw == null ? "" : String.valueOf("true".equalsIgnoreCase(raw)); }

	/** Onbekend telt niet als nul: ontbreekt een van de delen, dan is de hele fractie onbekend. */
	private static Double fractionOfSum(Double... percentages) {
		double total = 0.0;
		for (Double p : percentages) { if (p == null) return null; total += p; }
		return total / 100.0;
	}

	/** Onbekend telt niet als nul: ontbreekt een sector, dan is het totaal over de sectoren onbekend. */
	private static Double sumOfSectors(CsvSource r, String prefix, String suffix) {
		double total = 0.0;
		for (String s : SECTOR_CODES) { Double v = r.number(prefix + s + suffix); if (v == null) return null; total += v; }
		return total;
	}

	private static Double perHousehold(Double value, Double households) {
		return (value == null || households == null || households == 0.0) ? null : value / households;
	}

	/**
	 * De rest van het gemeten totaal. Alleen het totaal hoeft bekend te zijn: een onbekende deelvloot telt in
	 * deze aftrekking als nul, net als in de loader, anders zou een buurt zonder gemeten EV-telling ook geen
	 * dieselauto's meer hebben.
	 */
	private static Double remainder(Double total, Double... parts) {
		if (total == null) return null;
		double rest = total;
		for (Double p : parts) rest -= (p == null ? 0.0 : p);
		return Math.max(0.0, rest);
	}
}
