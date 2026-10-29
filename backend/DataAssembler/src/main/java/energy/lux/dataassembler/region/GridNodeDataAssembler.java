package energy.lux.dataassembler.region;

import energy.lux.dataassembler.CsvSource;
import energy.lux.dataassembler.CsvTarget;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * transformers.csv + transformer_capacity.csv -> GridNodes_{project}.csv, holding only the nodes the selected
 * neighbourhoods actually hang off; grid_projects.csv -> GridProjects_{project}.csv, the grid reinforcements in
 * the areas of those nodes.
 *
 * The three sources are data_Generic's capaciteitskaart tables (make_capaciteitskaart_csv.py):
 *  - transformers.csv: one row per RNB feeding area or TenneT station, everything that does not change by year,
 *    service_area_polygon included.
 *  - transformer_capacity.csv: one row per area and year, only the years the capaciteitskaart publishes. An RNB
 *    node reads the rows of its own transformer_id. A TenneT station reads offtake from its
 *    congestiegebied_afname and feed-in from its congestiegebied_opwek: TenneT publishes per congestion area, so
 *    every station in an area carries that whole area's capacity.
 *  - grid_projects.csv: grid reinforcements per feeding area or TenneT congestion area.
 *
 * transformers.csv carries no neighbourhood code, so the selection cannot be applied while reading. The
 * neighbourhoods file is read first for the voedingsgebied_id of every selected neighbourhood, then every row is
 * held long enough to climb primary_parent_id up to the TenneT station that no neighbourhood references
 * directly. A node without published delivery capacity, such as most TenneT stations, gets FALLBACK_CAPACITY_KW
 * with is_capacity_available false rather than being dropped -- dropping it broke the climb and left every
 * neighbourhood's parent dangling. That narrowing is the whole reason this belongs in a creator: it is one-off
 * work the model would otherwise repeat on every load.
 *
 * The GridNodes header is exactly the field names of the loader's GridNodeData, lowercased, except
 * profile_data_kWh: it is an array, and the capaciteitskaart carries no profile. Nothing reads GridProjects yet.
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

	public static final List<String> PROJECT_COLUMNS = List.of(
		"gebied_id", "projectnaam", "netbeheerder", "jaar", "kwartaal", "einddatum",
		"project_fase", "project_type", "beschrijving", "project_url");

	protected final String sourceFileName;
	protected final String capacityFileName;
	protected final String projectsFileName;
	protected final String targetFileFormat;
	protected final String projectsTargetFileFormat;

	public GridNodeDataAssembler() { this("transformers.csv", "transformer_capacity.csv", "grid_projects.csv", "GridNodes_%s.csv", "GridProjects_%s.csv"); }

	public GridNodeDataAssembler(String sourceFileName, String capacityFileName, String projectsFileName, String targetFileFormat, String projectsTargetFileFormat) {
		this.sourceFileName = sourceFileName;
		this.capacityFileName = capacityFileName;
		this.projectsFileName = projectsFileName;
		this.targetFileFormat = targetFileFormat;
		this.projectsTargetFileFormat = projectsTargetFileFormat;
	}

	public Path sourceFile(Path sourceDir) { return sourceDir.resolve(sourceFileName); }

	public Path targetFile(Path targetDir, String projectName) { return targetDir.resolve(String.format(targetFileFormat, projectName)); }

	public void assembleData(Path neighbourhoodsFile, Path sourceDir, Path targetDir, String projectName, Set<String> nbhCodes, int forecastYear) throws IOException {
		Path transformersFile = sourceFile(sourceDir), capacityFile = sourceDir.resolve(capacityFileName), targetFile = targetFile(targetDir, projectName);
		if (!RegionDataAssembler.present(transformersFile) || !RegionDataAssembler.present(capacityFile) || !RegionDataAssembler.present(neighbourhoodsFile)) return;
		Set<String> referenced = referencedGridnodeIds(neighbourhoodsFile, nbhCodes);
		Map<String, TreeMap<Integer, Map<String, String>>> capacity = readCapacity(capacityFile);

		Map<String, Map<String, String>> byId = new LinkedHashMap<>();
		Map<String, String> parentOf = new LinkedHashMap<>();
		try (CsvSource r = CsvSource.open(transformersFile)) {
			while (r.next()) {
				String sourceType = r.raw("type");
				String type = mapType(sourceType);
				if (type == null) continue;

				//Only a location is truly required: a node without coordinates cannot be placed.
				Double latitude = r.number("latitude"), longitude = r.number("longitude");
				if (latitude == null || longitude == null) continue;

				String gridnodeId = r.raw("transformer_id");
				boolean tennet = "TenneT".equals(sourceType);
				Map<String, String> delivery = capacityIn(capacity, sourceType, tennet ? r.text("congestiegebied_afname") : gridnodeId, forecastYear);
				Map<String, String> feedIn = capacityIn(capacity, sourceType, tennet ? r.text("congestiegebied_opwek") : gridnodeId, forecastYear);
				byId.put(gridnodeId, row(r, gridnodeId, type, tennet, latitude, longitude, delivery, feedIn, forecastYear));
				parentOf.put(gridnodeId, r.raw("primary_parent_id"));
			}
		}

		Set<String> kept = new LinkedHashSet<>();
		for (String id : referenced) {
			String current = id;
			while (current != null && !current.isEmpty() && byId.containsKey(current) && kept.add(current)) current = parentOf.get(current);
		}

		Set<String> areaIds = new LinkedHashSet<>();
		try (CsvTarget w = CsvTarget.open(targetFile, COLUMNS)) {
			w.write(topNode(kept.stream().map(byId::get).toList()));
			for (String id : kept) {
				Map<String, String> node = byId.get(id);
				w.write(node);
				areaIds.add(id);
				if (node.get("congestion_area_delivery") != null) areaIds.add(node.get("congestion_area_delivery"));
				if (node.get("congestion_area_feed_in") != null) areaIds.add(node.get("congestion_area_feed_in"));
			}
			System.out.println("[RegionDataAssembler] " + targetFile.getFileName() + ": " + w.rowsWritten() + " gridnodes (" + referenced.size() + " referenced by the selection, rest is their parent chain and " + TOP_NODE_ID + "), capacity of " + forecastYear + " or the latest year before it");
		}
		writeProjects(sourceDir.resolve(projectsFileName), targetDir.resolve(String.format(projectsTargetFileFormat, projectName)), areaIds);
	}

	protected Set<String> referencedGridnodeIds(Path neighbourhoodsFile, Set<String> nbhCodes) throws IOException {
		Set<String> ids = new LinkedHashSet<>();
		try (CsvSource r = CsvSource.open(neighbourhoodsFile)) {
			while (r.next()) {
				if (!RegionDataAssembler.inSelection(nbhCodes, r.raw("codering"))) continue;
				String id = r.text("voedingsgebied_id");
				if (id != null) ids.add(id);
			}
		}
		return ids;
	}

	/** Every row of transformer_capacity.csv, by gebied_type|gebied_id and then by year. */
	protected Map<String, TreeMap<Integer, Map<String, String>>> readCapacity(Path capacityFile) throws IOException {
		Map<String, TreeMap<Integer, Map<String, String>>> capacity = new HashMap<>();
		try (CsvSource r = CsvSource.open(capacityFile)) {
			while (r.next()) {
				Double year = r.number("jaar");
				String areaId = r.text("gebied_id");
				if (year == null || areaId == null) continue;
				Map<String, String> values = new HashMap<>();
				for (String column : CAPACITY_COLUMNS) values.put(column, r.text(column));
				capacity.computeIfAbsent(r.raw("gebied_type") + "|" + areaId, k -> new TreeMap<>()).put((int) (double) year, values);
			}
		}
		return capacity;
	}

	/**
	 * The capacity row of an area for forecastYear, or for the latest year before it. Not every area publishes
	 * every year -- most RNB areas stop after 2031 and TenneT publishes only the current year -- and a value
	 * stays what it was last published as until a later year says otherwise. Null when the area has no row up to
	 * forecastYear at all.
	 */
	protected static Map<String, String> capacityIn(Map<String, TreeMap<Integer, Map<String, String>>> capacity, String areaType, String areaId, int forecastYear) {
		if (areaId == null) return null;
		TreeMap<Integer, Map<String, String>> years = capacity.get(areaType + "|" + areaId);
		if (years == null) return null;
		Map.Entry<Integer, Map<String, String>> entry = years.floorEntry(forecastYear);
		if (entry == null) return null;
		Map<String, String> values = new HashMap<>(entry.getValue());
		values.put("jaar", String.valueOf(entry.getKey()));
		return values;
	}

	protected void writeProjects(Path projectsFile, Path targetFile, Set<String> areaIds) throws IOException {
		if (!RegionDataAssembler.present(projectsFile)) return;
		try (CsvSource r = CsvSource.open(projectsFile); CsvTarget w = CsvTarget.open(targetFile, PROJECT_COLUMNS)) {
			while (r.next()) {
				if (!areaIds.contains(r.text("gebied_id"))) continue;
				Map<String, String> row = CsvTarget.row();
				for (String column : PROJECT_COLUMNS) row.put(column, r.text(column));
				w.write(row);
			}
			System.out.println("[RegionDataAssembler] " + targetFile.getFileName() + ": " + w.rowsWritten() + " grid reinforcement projects in the areas of those gridnodes");
		}
	}

	/** What a node with no published delivery capacity is given, so that it still reaches the model. */
	protected static final double FALLBACK_CAPACITY_KW = 10000.0;

	/** The top node, as every project has one. Anything without a parent of its own hangs off this. */
	protected static final String TOP_NODE_ID = "T0";

	/** The columns of transformer_capacity.csv a grid node takes over. */
	protected static final List<String> CAPACITY_COLUMNS = List.of(
		"aanwezige_transportcapaciteit_afname", "aanwezige_transportcapaciteit_invoeding",
		"benodigde_transportcapaciteit_afname", "benodigde_transportcapaciteit_invoeding",
		"voorspelde_capaciteit_afname", "voorspelde_capaciteit_invoeding",
		"wachtrij_afname", "wachtrij_invoeding", "unieke_verzoeken_afname", "unieke_verzoeken_invoeding",
		"jaartal_opgelost_afname", "jaartal_opgelost_invoeding", "info");

	private static Map<String, String> row(CsvSource r, String gridnodeId, String type, boolean tennet, Double latitude, Double longitude,
										   Map<String, String> delivery, Map<String, String> feedIn, int forecastYear) {
		Double capacityDelivery = number(delivery, "aanwezige_transportcapaciteit_afname");
		Map<String, String> row = CsvTarget.row();
		row.put("gridnode_id", gridnodeId);
		row.put("fid", gridnodeId);
		row.put("status", "true");
		row.put("type", type);
		row.put("description", delivery == null ? null : delivery.get("info"));
		row.put("latitude", CsvSource.format(latitude));
		row.put("longitude", CsvSource.format(longitude));
		row.put("parent_node_id", parentOrTopNode(r.raw("primary_parent_id")));
		//is_capacity_available is the known-flag, not a queue judgement: it sets p_realCapacityAvailable, and through
		//that topLevelGridCapacitiesKnown in the engine. An invented capacity is therefore by definition not known.
		row.put("is_capacity_available", String.valueOf(capacityDelivery != null));
		row.put("capacity_kw", CsvSource.format(capacityDelivery != null ? capacityDelivery * 1000.0 : FALLBACK_CAPACITY_KW)); //the source data is in MW
		row.put("subscope", "");
		row.put("service_area_polygon", r.text("service_area_polygon"));
		row.put("gridnodeprofileloadertype", "");
		row.put("gridnode_profile_timestep_hr", "");
		row.put("name", r.text("naam"));
		row.put("operator", r.text("operator"));
		row.put("province", r.text("provincie"));
		//The year the delivery values are actually from, which is earlier than forecastYear when the area published nothing later.
		row.put("forecast_year", delivery != null ? delivery.get("jaar") : String.valueOf(forecastYear));
		row.put("voltage_kv", CsvSource.format(r.number("voltage_kv")));
		row.put("capacity_feed_in_kw", CsvSource.format(toKw(number(feedIn, "aanwezige_transportcapaciteit_invoeding"))));
		row.put("required_capacity_delivery_kw", CsvSource.format(toKw(number(delivery, "benodigde_transportcapaciteit_afname"))));
		row.put("required_capacity_feed_in_kw", CsvSource.format(toKw(number(feedIn, "benodigde_transportcapaciteit_invoeding"))));
		row.put("unique_requests_delivery", CsvSource.format(number(delivery, "unieke_verzoeken_afname")));
		row.put("unique_requests_feed_in", CsvSource.format(number(feedIn, "unieke_verzoeken_invoeding")));
		row.put("queue_delivery_kw", CsvSource.format(toKw(number(delivery, "wachtrij_afname"))));
		row.put("queue_feed_in_kw", CsvSource.format(toKw(number(feedIn, "wachtrij_invoeding"))));
		row.put("forecast_capacity_delivery_kw", CsvSource.format(toKw(number(delivery, "voorspelde_capaciteit_afname"))));
		row.put("forecast_capacity_feed_in_kw", CsvSource.format(toKw(number(feedIn, "voorspelde_capaciteit_invoeding"))));
		row.put("resolved_year_delivery", CsvSource.format(number(delivery, "jaartal_opgelost_afname")));
		row.put("resolved_year_feed_in", CsvSource.format(number(feedIn, "jaartal_opgelost_invoeding")));
		row.put("congestion_area_delivery", tennet ? r.text("congestiegebied_afname") : null);
		row.put("congestion_area_feed_in", tennet ? r.text("congestiegebied_opwek") : null);
		row.put("color_code_delivery", CsvSource.format(r.number("afname_kleurcode")));
		row.put("color_code_feed_in", CsvSource.format(r.number("opwek_kleurcode")));
		return row;
	}

	private static Double number(Map<String, String> values, String column) {
		String s = values == null ? null : values.get(column);
		if (s == null) return null;
		try { return Double.parseDouble(s); } catch (NumberFormatException e) { return null; }
	}

	/**
	 * The source says "n.a." where a node has no parent. That is not a name, so it becomes the top node here:
	 * that way the whole tree hangs off a root instead of off a sentinel that points at nothing.
	 */
	protected static String parentOrTopNode(String parent) {
		return (parent == null || parent.isEmpty() || "n.a.".equalsIgnoreCase(parent)) ? TOP_NODE_ID : parent;
	}

	/** Invented here, so without a parent and without a known capacity, at the centre of what hangs below it. */
	protected static Map<String, String> topNode(List<Map<String, String>> nodes) {
		Map<String, String> row = CsvTarget.row();
		for (String column : COLUMNS) row.put(column, "");
		row.put("gridnode_id", TOP_NODE_ID);
		row.put("fid", TOP_NODE_ID);
		row.put("status", "true");
		row.put("type", "HVHV");
		row.put("parent_node_id", "");
		row.put("is_capacity_available", "false");
		row.put("capacity_kw", CsvSource.format(FALLBACK_CAPACITY_KW));
		row.put("latitude", CsvSource.format(mean(nodes, "latitude")));
		row.put("longitude", CsvSource.format(mean(nodes, "longitude")));
		return row;
	}

	private static double mean(List<Map<String, String>> nodes, String column) {
		double total = 0.0;
		int counted = 0;
		for (Map<String, String> node : nodes) {
			String v = node.get(column);
			if (v == null || v.isEmpty()) continue;
			total += Double.parseDouble(v);
			counted++;
		}
		return counted == 0 ? 0.0 : total / counted;
	}

	private static Double toKw(Double megawatt) { return megawatt == null ? null : megawatt * 1000.0; }

	private static String mapType(String csvType) {
		if ("RNB".equals(csvType)) return "HVMV";
		if ("TenneT".equals(csvType)) return "HVHV";
		return null;
	}
}
