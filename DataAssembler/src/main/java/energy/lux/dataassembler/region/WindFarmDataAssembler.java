package energy.lux.dataassembler.region;

import energy.lux.dataassembler.CsvSource;
import energy.lux.dataassembler.CsvTarget;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * windturbines_{jaar}.csv -> windfarms_{jaar}.csv, one row per turbine in a selected buurt.
 *
 * The header is exactly the field names of the loader's WindfarmData, lowercased. The turbine's own
 * buurtcode is written alongside them as neighbourhoodcode, because WindfarmData has no field for it and
 * without it the grouping per buurt cannot be rebuilt on the reading side.
 */
public class WindFarmDataAssembler {

	public static final List<String> COLUMNS = List.of(
		"neighbourhoodcode",
		"gc_id", "gc_name", "owner_id", "streetname", "house_number", "house_letter", "house_addition",
		"postalcode", "city", "gridnode_id", "initially_active",
		"capacity_electric_kw", "connection_capacity_kw", "contracted_delivery_capacity_kw", "contracted_feed_in_capacity_kw",
		"latitude", "longitude", "polygon");

	//Niet het jaar van assembleData(): wind en zon joinen op buurtcode_2023, welk jaar de buurten ook hebben.
	protected final String sourceFileName;
	protected final String targetFileFormat;

	public WindFarmDataAssembler() { this("windturbines_2023.csv", "Windfarms_%s.csv"); }

	public WindFarmDataAssembler(String sourceFileName, String targetFileFormat) { this.sourceFileName = sourceFileName; this.targetFileFormat = targetFileFormat; }

	public Path sourceFile(Path sourceDir) { return sourceDir.resolve(sourceFileName); }

	public Path targetFile(Path targetDir, String projectName) { return targetDir.resolve(String.format(targetFileFormat, projectName)); }

	public void assembleData(Path sourceDir, Path targetDir, int year, String projectName, Set<String> nbhCodes) throws IOException {
		Path sourceFile = sourceFile(sourceDir), targetFile = targetFile(targetDir, projectName);
		if (!RegionDataAssembler.present(sourceFile)) return;
		int nextId = 1;
		try (CsvSource r = CsvSource.open(sourceFile); CsvTarget w = CsvTarget.open(targetFile, COLUMNS)) {
			while (r.next()) {
				String buurtcode = r.raw("buurtcode_2023"); // matches the buurtcode the neighbourhoods file is keyed on
				if (!RegionDataAssembler.inSelection(nbhCodes, buurtcode)) continue;
				Double ratedPower_kW = r.number("kw");
				if (ratedPower_kW == null) continue;

				Map<String, String> row = CsvTarget.row();
				row.put("neighbourhoodcode", buurtcode); //zoals de bron hem spelt, zodat de buurt hem exact terugvindt
				row.put("gc_id", "WT_" + nextId++);
				row.put("gc_name", r.raw("naam"));
				row.put("owner_id", r.raw("eigenaar"));
				row.put("streetname", "");
				row.put("house_number", "");
				row.put("house_letter", "");
				row.put("house_addition", "");
				row.put("postalcode", "");
				row.put("city", "");
				row.put("gridnode_id", "");
				row.put("initially_active", "true");
				row.put("capacity_electric_kw", CsvSource.format(ratedPower_kW));
				row.put("connection_capacity_kw", CsvSource.format(ratedPower_kW));
				row.put("contracted_delivery_capacity_kw", "");
				row.put("contracted_feed_in_capacity_kw", "");
				row.put("latitude", CsvSource.format(r.number("lat")));
				row.put("longitude", CsvSource.format(r.number("lon")));
				row.put("polygon", "");
				w.write(row);
			}
			System.out.println("[RegionDataAssembler] " + targetFile.getFileName() + ": " + w.rowsWritten() + " turbines");
		}
	}
}
