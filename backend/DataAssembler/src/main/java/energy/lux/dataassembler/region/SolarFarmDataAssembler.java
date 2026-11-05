package energy.lux.dataassembler.region;

import energy.lux.dataassembler.CsvSource;
import energy.lux.dataassembler.CsvTarget;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * SDE_elektra_{year}.csv -> solarfarms_{year}.csv, one row per SDE field system in a selected neighbourhood.
 *
 * The header is exactly the field names of the loader's SolarfarmData, lowercased, plus the installation's
 * own neighbourhood code as neighbourhoodcode for the same reason as in WindFarmDataAssembler.
 *
 * Only realised field solar counts: the SDE file also carries rooftop solar, wind, biomass and geothermal, and projects that
 * were awarded but never built.
 */
public class SolarFarmDataAssembler {

	public static final List<String> COLUMNS = List.of(
		"neighbourhoodcode",
		"gc_id", "gc_name", "owner_id", "streetname", "house_number", "house_letter", "house_addition",
		"postalcode", "city", "gridnode_id", "initially_active", "orientation",
		"capacity_electric_kw", "connection_capacity_kw", "contracted_delivery_capacity_kw", "contracted_feed_in_capacity_kw",
		"latitude", "longitude", "polygon");

	public static final String SDE_FILE_NAME = "SDE_elektra_2023.csv";

	//Not assembleData()'s year: wind and solar join on buurtcode_2023 whatever year the neighbourhoods come from.
	protected final String sourceFileName;
	protected final String targetFileFormat;

	public SolarFarmDataAssembler() { this(SDE_FILE_NAME, "Solarfarms_%s.csv"); }

	public SolarFarmDataAssembler(String sourceFileName, String targetFileFormat) { this.sourceFileName = sourceFileName; this.targetFileFormat = targetFileFormat; }

	public Path sourceFile(Path sourceDir) { return sourceDir.resolve(sourceFileName); }

	public Path targetFile(Path targetDir, String projectName) { return targetDir.resolve(String.format(targetFileFormat, projectName)); }

	public void assembleData(Path sourceDir, Path targetDir, int year, String projectName, Set<String> nbhCodes) throws IOException {
		Path sourceFile = sourceFile(sourceDir), targetFile = targetFile(targetDir, projectName);
		if (!RegionDataAssembler.present(sourceFile)) return;
		try (CsvSource r = CsvSource.open(sourceFile); CsvTarget w = CsvTarget.open(targetFile, COLUMNS)) {
			while (r.next()) {
				String neighbourhoodCode = r.raw("buurtcode_2023");
				if (!RegionDataAssembler.inSelection(nbhCodes, neighbourhoodCode)) continue;
				if (!isRealisedSolar(r) || !isFieldSystem(r)) continue;
				Double ratedPower_MW = r.number("V_MW");
				if (ratedPower_MW == null) continue;
				String place = r.raw("Plaats");

				Map<String, String> row = CsvTarget.row();
				row.put("neighbourhoodcode", neighbourhoodCode); //as the source spells it, so the neighbourhood finds it back exactly
				row.put("gc_id", r.raw("Referentie"));
				row.put("gc_name", place);
				row.put("owner_id", "");
				row.put("streetname", "");
				row.put("house_number", "");
				row.put("house_letter", "");
				row.put("house_addition", "");
				row.put("postalcode", "");
				row.put("city", place);
				row.put("gridnode_id", "");
				row.put("initially_active", "true");
				row.put("orientation", "");
				row.put("capacity_electric_kw", CsvSource.format(ratedPower_MW * 1000.0));
				row.put("connection_capacity_kw", CsvSource.format(ratedPower_MW * 1000.0));
				row.put("contracted_delivery_capacity_kw", "");
				row.put("contracted_feed_in_capacity_kw", "");
				row.put("latitude", CsvSource.format(r.number("lat")));
				row.put("longitude", CsvSource.format(r.number("lon")));
				row.put("polygon", "");
				w.write(row);
			}
			System.out.println("[RegionDataAssembler] " + targetFile.getFileName() + ": " + w.rowsWritten() + " installations");
		}
	}

	public static boolean isRealisedSolar(CsvSource r) {
		return "Gerealiseerd".equals(r.raw("Status")) && "Zon".equals(r.raw("Categorie"));
	}

	public static boolean isFieldSystem(CsvSource r) {
		String installation = r.raw("Zon_PV");
		if (installation == null) {
			return false;
		}
		String installationType = installation.toLowerCase(Locale.ROOT);
		return !installationType.contains("dak") && (installationType.contains("veld") || installationType.contains("water") || installationType.contains("drijvende"));
	}
}
