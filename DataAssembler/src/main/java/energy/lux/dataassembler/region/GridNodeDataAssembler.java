package energy.lux.dataassembler.region;

import energy.lux.dataassembler.CsvSource;
import energy.lux.dataassembler.CsvTarget;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * transformers.csv -> gridnodes_{jaar}.csv, holding only the nodes the selected buurten actually hang off.
 *
 * transformers.csv carries no buurtcode, so the selection cannot be applied while reading. The buurten file
 * is read first for the voedingsgebied_id of every selected buurt, then every row of the target year is held
 * long enough to climb primary_parent_id up to the TenneT station that no buurt references directly. That
 * narrowing is the whole reason this belongs in a creator: it is one-off work the model would otherwise
 * repeat on every load.
 *
 * The header is exactly the field names of the loader's GridNodeData, lowercased, except profile_data_kWh:
 * it is an array, and transformers.csv carries no profile.
 */
public class GridNodeDataAssembler {

	public static final List<String> COLUMNS = List.of(
		"gridnode_id", "fid", "status", "type", "description", "latitude", "longitude", "parent_node_id",
		"is_capacity_available", "capacity_kw", "subscope", "service_area_polygon",
		"gridnodeprofileloadertype", "gridnode_profile_timestep_hr",
		"name", "operator", "province", "forecast_year", "voltage_kv",
		"capacity_feed_in_kw", "required_capacity_delivery_kw", "required_capacity_feed_in_kw",
		"unique_requests_delivery", "unique_requests_feed_in", "queue_delivery_kw", "queue_feed_in_kw",
		"forecast_capacity_delivery_kw", "forecast_capacity_feed_in_kw",
		"resolved_year_delivery", "resolved_year_feed_in",
		"congestion_area_delivery", "congestion_area_feed_in", "color_code_delivery", "color_code_feed_in");

	//transformers.csv draagt geen jaar in zijn naam; het jaar binnen het bestand is de forecastYear van assembleData().
	protected final String sourceFileName;
	protected final String targetFileFormat;

	public GridNodeDataAssembler() { this("transformers.csv", "GridNodes_%s.csv"); }

	public GridNodeDataAssembler(String sourceFileName, String targetFileFormat) { this.sourceFileName = sourceFileName; this.targetFileFormat = targetFileFormat; }

	public Path sourceFile(Path sourceDir) { return sourceDir.resolve(sourceFileName); }

	public Path targetFile(Path targetDir, String projectName) { return targetDir.resolve(String.format(targetFileFormat, projectName)); }

	public void assembleData(Path neighbourhoodsFile, Path sourceDir, Path targetDir, String projectName, Set<String> nbhCodes, int forecastYear) throws IOException {
		Path transformersFile = sourceFile(sourceDir), targetFile = targetFile(targetDir, projectName);
		if (!RegionDataAssembler.present(transformersFile) || !RegionDataAssembler.present(neighbourhoodsFile)) return;
		Set<String> referenced = referencedGridnodeIds(neighbourhoodsFile, nbhCodes);

		Map<String, Map<String, String>> byId = new LinkedHashMap<>();
		Map<String, String> parentOf = new LinkedHashMap<>();
		try (CsvSource r = CsvSource.open(transformersFile)) {
			while (r.next()) {
				Double jaar = r.number("jaar");
				if (jaar == null || (int) (double) jaar != forecastYear) continue;
				String type = mapType(r.raw("type"));
				if (type == null) continue;

				//Zonder plek of afnamecapaciteit is een voedingsgebied niet te plaatsen en niet te beoordelen.
				Double queueDelivery = r.number("wachtrij_afname"), latitude = r.number("latitude");
				Double longitude = r.number("longitude"), capacityDelivery = r.number("aanwezige_transportcapaciteit_afname");
				if (queueDelivery == null || latitude == null || longitude == null || capacityDelivery == null) continue;

				String gridnodeId = r.raw("transformer_id");
				byId.put(gridnodeId, row(r, gridnodeId, type, jaar, queueDelivery, latitude, longitude, capacityDelivery));
				parentOf.put(gridnodeId, r.raw("primary_parent_id"));
			}
		}

		Set<String> kept = new LinkedHashSet<>();
		for (String id : referenced) {
			String current = id;
			while (current != null && !current.isEmpty() && byId.containsKey(current) && kept.add(current)) current = parentOf.get(current);
		}

		try (CsvTarget w = CsvTarget.open(targetFile, COLUMNS)) {
			for (String id : kept) w.write(byId.get(id));
			System.out.println("[RegionDataAssembler] " + targetFile.getFileName() + ": " + w.rowsWritten() + " gridnodes (" + referenced.size() + " referenced by the selection, rest is their parent chain)");
		}
	}

	protected Set<String> referencedGridnodeIds(Path neighbourhoodsFile, Set<String> nbhCodes) throws IOException {
		Set<String> ids = new LinkedHashSet<>();
		try (CsvSource r = CsvSource.open(neighbourhoodsFile)) {
			while (r.next()) {
				if (!RegionDataAssembler.inSelection(nbhCodes, r.raw("codering"))) continue;
				String id = r.raw("voedingsgebied_id");
				if (id != null && !id.isEmpty()) ids.add(id);
			}
		}
		return ids;
	}

	private static Map<String, String> row(CsvSource r, String gridnodeId, String type, Double jaar, Double queueDelivery, Double latitude, Double longitude, Double capacityDelivery) {
		Map<String, String> row = CsvTarget.row();
		row.put("gridnode_id", gridnodeId);
		row.put("fid", gridnodeId);
		row.put("status", "true");
		row.put("type", type);
		row.put("description", r.raw("info"));
		row.put("latitude", CsvSource.format(latitude));
		row.put("longitude", CsvSource.format(longitude));
		row.put("parent_node_id", r.raw("primary_parent_id"));
		row.put("is_capacity_available", String.valueOf(queueDelivery <= 0.0));
		row.put("capacity_kw", CsvSource.format(capacityDelivery * 1000.0)); //brondata in MW
		row.put("subscope", "");
		row.put("service_area_polygon", r.raw("service_area_polygon"));
		row.put("gridnodeprofileloadertype", "");
		row.put("gridnode_profile_timestep_hr", "");
		row.put("name", r.raw("naam"));
		row.put("operator", r.raw("operator"));
		row.put("province", r.raw("provincie"));
		row.put("forecast_year", CsvSource.format(jaar));
		row.put("voltage_kv", CsvSource.format(r.number("voltage_kv")));
		row.put("capacity_feed_in_kw", CsvSource.format(toKw(r.number("aanwezige_transportcapaciteit_invoeding"))));
		row.put("required_capacity_delivery_kw", CsvSource.format(toKw(r.number("benodigde_transportcapaciteit_afname"))));
		row.put("required_capacity_feed_in_kw", CsvSource.format(toKw(r.number("benodigde_transportcapaciteit_invoeding"))));
		row.put("unique_requests_delivery", CsvSource.format(r.number("unieke_verzoeken_afname")));
		row.put("unique_requests_feed_in", CsvSource.format(r.number("unieke_verzoeken_invoeding")));
		row.put("queue_delivery_kw", CsvSource.format(queueDelivery * 1000.0));
		row.put("queue_feed_in_kw", CsvSource.format(toKw(r.number("wachtrij_invoeding"))));
		row.put("forecast_capacity_delivery_kw", CsvSource.format(toKw(r.number("voorspelde_capaciteit_afname"))));
		row.put("forecast_capacity_feed_in_kw", CsvSource.format(toKw(r.number("voorspelde_capaciteit_invoeding"))));
		row.put("resolved_year_delivery", CsvSource.format(r.number("jaartal_opgelost_afname")));
		row.put("resolved_year_feed_in", CsvSource.format(r.number("jaartal_opgelost_invoeding")));
		row.put("congestion_area_delivery", r.raw("congestiegebied_afname"));
		row.put("congestion_area_feed_in", r.raw("congestiegebied_opwek"));
		row.put("color_code_delivery", CsvSource.format(r.number("afname_kleurcode")));
		row.put("color_code_feed_in", CsvSource.format(r.number("opwek_kleurcode")));
		return row;
	}

	private static Double toKw(Double megawatt) { return megawatt == null ? null : megawatt * 1000.0; }

	private static String mapType(String csvType) {
		if ("RNB".equals(csvType)) return "HVMV";
		if ("TenneT".equals(csvType)) return "HVHV";
		return null;
	}
}
