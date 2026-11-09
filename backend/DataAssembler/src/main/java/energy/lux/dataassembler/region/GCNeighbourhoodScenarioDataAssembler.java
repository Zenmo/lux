package energy.lux.dataassembler.region;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import energy.lux.dataassembler.CsvSource;
import energy.lux.dataassembler.CsvTarget;

/**
 * kerncijfers_buurten_{year}_met_geometrie.csv -> GCNeighbourhoodScenarios_{project}.csv, one row per neighbourhood.
 *
 * The header is nbhcode plus every field of the loader's RegionScenarioData, lowercased. vehicleFleetProjection
 * is a map rather than a value, so it is flattened one column per leaf:
 * vehiclefleetprojection_{scenario}_{year}_{vehicletype}_{fueltype}, 3 x 4 x 3 x 5 = 180 of them.
 *
 * nbhcode is how the reader finds a neighbourhood's row, and is the only column here that is not a field of the record.
 *
 * Most of what this record can hold has no source in this CSV: the district heating scenarios and the WEQ/RES
 * planning come from data_Drechtsteden, the heat strategy from neighborhoods_heatVision, and the remaining
 * rooftop potential from neighborhood_rooftop_solar_zonnedakje. Those columns are written empty rather than
 * zero, so the loader reads them back as null and "no source yet" stays distinguishable from "measured zero".
 */
public class GCNeighbourhoodScenarioDataAssembler {

	private static final String[] EV_PROJECTION_SCENARIOS = {"LOW", "MIDDLE", "HIGH"};
	private static final int[] EV_PROJECTION_YEARS = {2025, 2030, 2040, 2050};
	private static final String[] VEHICLE_TYPES = {"CAR", "VAN", "TRUCK"};
	private static final String[] FUEL_TYPES = {"nbofelectric", "nbofhydrogen", "nbofgasoline", "nbofdiesel", "nbofhybrid"};
	private static final String[] DWELLING_TYPES = {"apartments", "terraced_houses", "semi_detached_houses", "detached_houses"};
	private static final String[] CONSTRUCTION_PERIODS = {"before_1945", "1945_1964", "1965_1984", "1985_2004", "2005_present", "future"};

	//Field name -> source column, for everything this CSV can actually answer.
	private static final String[][] SOURCED = {
		{"percentagesinglefamilyhomes_pct", "percentage_eengezinswoning"},
		{"percentagerowhomes_pct", "percentage_tussenwoning_eengezings"},
		{"percentagecornerhomes_pct", "percentage_hoekwoning_eengezings"},
		{"percentagesemidetachedhomes_pct", "percentage_twee_onder_een_kap_eengezings"},
		{"percentagedetachedhomes_pct", "percentage_vrijstaande_woning_eengezings"},
		{"percentagemultifamilyhomes_pct", "percentage_meergezinswoning"},
		{"percentageowneroccupied_pct", "koopwoningen_koopwoningen"},
		{"percentagerental_pct", "huurwoningen_totaal"},
		{"percentageownedbyhousingcorporation_pct", "in_bezit_woningcorporatie"},
		{"percentageownedbyotherlandlords_pct", "in_bezit_overige_verhuurders"},
		{"percentageownershipunknown_pct", "eigendom_onbekend"},
		{"percentagebuiltbefore2000_pct", "bouwjaar_voor_2000"},
		{"percentagebuiltfrom2000_pct", "bouwjaar_vanaf_2000"},
		{"percentagedistrictheatingcbs_pct", "percentage_woningen_met_stadsverwarming"},
		{"coveragepercentageofmostcommonpostcode", "dekkingspercentage"},
		{"addressdensity", "omgevingsadressendichtheid"},
		{"urbanitydegree", "mate_van_stedelijkheid"},
		{"avgelectricitfeedinhouseholds_kwhphousehold", "gemiddelde_elektriciteitsteruglevering"},
		{"nbofsolarinstallations", "solar_woningen_count"},
	};

	//Field name -> source column, for the text ones.
	private static final String[][] SOURCED_TEXT = {
		{"mostcommonpostcode", "meest_voorkomende_postcode"},
		{"wtpactiedoelen", "wtp_actiedoelen"},
		{"wtpenergiedragers", "wtp_energiedragers"},
		{"wtpenergiebronnenzomz", "wtp_energiebronnen_z_omz"},
		{"wtpwngcheck", "wtp_wng_check"},
		{"wtpwngtypewnet", "wtp_wng_type_wnet"},
		{"wtputilcheck", "wtp_util_check"},
	};

	//No source in this CSV; written empty so the loader reads null.
	private static final String[] UNSOURCED = {
		"rooftopsolarremainingpotentialcompanies_kw", "rooftopsolarremainingpotentialhouses_kw",
		"districtheatingprivate_h35", "districtheatingsocialhousing_h35", "districtheatingvve_h35",
		"districtheatingutility_h35", "districtheatingtotal_h35",
		"districtheatingprivate_h50", "districtheatingsocialhousing_h50", "districtheatingvve_h50",
		"districtheatingutility_h50", "districtheatingtotal_h50",
		"districtheatingprivate_totweq", "districtheatingsocialhousing_totweq", "districtheatingvve_totweq",
		"districtheatingutility_totweq", "districtheatingtotal_totweq",
		"heatstrategy", "heatstrategychangehistory", "heatstrategyrealized",
		"districtheatingplanned_utility_weq", "districtheatingplanned_households_weq",
		"total_utility_weq", "total_households_weq", "respvplanned_kw", "reswindplanned_kw",
	};

	public static final List<String> COLUMNS = columns();

	protected final String sourceFileFormat;
	protected final String targetFileFormat;

	public GCNeighbourhoodScenarioDataAssembler() { this("kerncijfers_buurten_%d_met_geometrie.csv", "GCNeighbourhoodScenarios_%s.csv"); }

	public GCNeighbourhoodScenarioDataAssembler(String sourceFileFormat, String targetFileFormat) { this.sourceFileFormat = sourceFileFormat; this.targetFileFormat = targetFileFormat; }

	public Path sourceFile(Path sourceDir, int year) { return sourceDir.resolve(String.format(sourceFileFormat, year)); }

	public Path targetFile(Path targetDir, String projectName) { return targetDir.resolve(String.format(targetFileFormat, projectName)); }

	private static List<String> columns() {
		List<String> c = new ArrayList<>();
		c.add("nbhcode");
		for (String scenario : EV_PROJECTION_SCENARIOS)
			for (int year : EV_PROJECTION_YEARS)
				for (String vehicleType : VEHICLE_TYPES)
					for (String fuel : FUEL_TYPES)
						c.add(fleetColumn(scenario, year, vehicleType, fuel));
		for (String[] m : SOURCED) c.add(m[0]);
		for (String[] m : SOURCED_TEXT) c.add(m[0]);
		c.addAll(List.of(UNSOURCED));
		for (String type : DWELLING_TYPES) {
			for (String period : CONSTRUCTION_PERIODS) {
				c.add("dwellings_" + type + "_" + period);
				c.add("floorarea_m2_" + type + "_" + period);
			}
		}
		return List.copyOf(c);
	}

	protected static String fleetColumn(String scenario, int year, String vehicleType, String fuel) {
		return "vehiclefleetprojection_" + scenario.toLowerCase(Locale.ROOT) + "_" + year + "_" + vehicleType.toLowerCase(Locale.ROOT) + "_" + fuel;
	}

	public void assembleData(Path sourceDir, Path targetDir, int year, String projectName, Set<String> nbhCodes) throws IOException {
		Path sourceFile = sourceFile(sourceDir, year), targetFile = targetFile(targetDir, projectName);
		if (!RegionDataAssembler.present(sourceFile)) return;
		try (CsvSource r = CsvSource.open(sourceFile); CsvTarget w = CsvTarget.open(targetFile, COLUMNS)) {
			while (r.next()) {
				String neighbourhoodCode = r.raw("codering");
				if (!RegionDataAssembler.inSelection(nbhCodes, neighbourhoodCode)) continue;
				w.write(row(r, neighbourhoodCode));
			}
			System.out.println("[RegionDataAssembler] " + targetFile.getFileName() + ": " + w.rowsWritten() + " neighbourhoods");
		}
	}

	protected Map<String, String> row(CsvSource r, String neighbourhoodCode) {
		Double totalCars = r.number("personenautos_totaal");
		Double totalVans = r.number("bestelautos_totaal"), totalTrucks = r.number("vrachtautos_totaal");
		//The lower/upper bound is an uncertainty band on the current count, not published per year, so it holds for every projected year.
		Double vansLower = r.number("bestelautos_ondergrens"), vansUpper = r.number("bestelautos_bovengrens");
		Double trucksLower = r.number("vrachtautos_ondergrens"), trucksUpper = r.number("vrachtautos_bovengrens");

		Map<String, String> row = CsvTarget.row();
		row.put("nbhcode", neighbourhoodCode);

		for (String scenario : EV_PROJECTION_SCENARIOS) {
			Double scenarioVans = scenarioTotal(scenario, vansLower, totalVans, vansUpper);
			Double scenarioTrucks = scenarioTotal(scenario, trucksLower, totalTrucks, trucksUpper);
			for (int year : EV_PROJECTION_YEARS) putFleet(row, r, scenario, year, totalCars, scenarioVans, scenarioTrucks);
		}

		for (String[] m : SOURCED) row.put(m[0], CsvSource.format(r.number(m[1])));
		for (String[] m : SOURCED_TEXT) row.put(m[0], r.raw(m[1]));
		for (String column : UNSOURCED) row.put(column, "");
		for (String type : DWELLING_TYPES) {
			for (String period : CONSTRUCTION_PERIODS) {
				row.put("dwellings_" + type + "_" + period, CsvSource.format(r.number("woningen_" + type + "_" + period)));
				row.put("floorarea_m2_" + type + "_" + period, CsvSource.format(r.number("m2_" + type + "_" + period)));
			}
		}
		return row;
	}

	/**
	 * Only the electric cars, vans, trucks and PHEV cars have a source; hydrogen does not exist in this data,
	 * petrol is not known per year, and diesel is whatever is left of that scenario's total.
	 */
	protected void putFleet(Map<String, String> row, CsvSource r, String scenario, int year, Double totalCars, Double totalVans, Double totalTrucks) {
		String scenarioYear = "_" + scenario.toLowerCase(Locale.ROOT) + "_" + year;
		//ElaadNL covers only part of the neighbourhoods, so empty is not an error here
		Double evCars = r.number("ev_car_bev" + scenarioYear);
		Double phevCars = r.number("ev_car_phev" + scenarioYear);
		Double evVans = r.number("ev_van" + scenarioYear);
		Double evTrucks = r.number("ev_truck" + scenarioYear);

		putVehicle(row, scenario, year, "CAR", evCars, 0.0, null, remainder(totalCars, evCars, phevCars), phevCars);
		putVehicle(row, scenario, year, "VAN", evVans, 0.0, null, remainder(totalVans, evVans), 0.0);
		putVehicle(row, scenario, year, "TRUCK", evTrucks, 0.0, null, remainder(totalTrucks, evTrucks), 0.0);
	}

	private static void putVehicle(Map<String, String> row, String scenario, int year, String vehicleType, Double electric, Double hydrogen, Double gasoline, Double diesel, Double hybrid) {
		row.put(fleetColumn(scenario, year, vehicleType, "nbofelectric"), CsvSource.format(electric));
		row.put(fleetColumn(scenario, year, vehicleType, "nbofhydrogen"), CsvSource.format(hydrogen));
		row.put(fleetColumn(scenario, year, vehicleType, "nbofgasoline"), CsvSource.format(gasoline));
		row.put(fleetColumn(scenario, year, vehicleType, "nbofdiesel"), CsvSource.format(diesel));
		row.put(fleetColumn(scenario, year, vehicleType, "nbofhybrid"), CsvSource.format(hybrid));
	}

	/** When a bound is missing, the point estimate is all we have. */
	protected static Double scenarioTotal(String scenario, Double lower, Double middle, Double upper) {
		if ("LOW".equals(scenario)) return lower == null ? middle : lower;
		if ("HIGH".equals(scenario)) return upper == null ? middle : upper;
		return middle;
	}

	/** Whatever is left of the measured total; an unknown sub-fleet counts as zero in this subtraction. */
	private static Double remainder(Double total, Double... parts) {
		if (total == null) return null;
		double rest = total;
		for (Double p : parts) rest -= (p == null ? 0.0 : p);
		return Math.max(0.0, rest);
	}
}
