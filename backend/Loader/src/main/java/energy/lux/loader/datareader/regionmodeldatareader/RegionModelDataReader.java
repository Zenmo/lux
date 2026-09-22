package energy.lux.loader.datareader.regionmodeldatareader;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import energy.lux.loader.LoaderProjectSettings;
import energy.lux.loader.User;
import energy.lux.loader.datareader.DataReader;
import energy.lux.loader.datarecords.GCNeighbourhoodData;
import energy.lux.loader.datarecords.GridNodeData;
import energy.lux.loader.optionlists.OL_UserNBHAccessType;

/**
 * Reads the region-model CSV set (data_loader pipeline output, one row per buurt /
 * voedingsgebied / turbine / SDE-installatie) into the loader's own data records.
 *
 * Built through its Lombok builder, so a project changes what it needs and inherits the
 * rest: RegionModelDataReader.builder().evYear(2040).build(), or swap in its own reader
 * with .windFarmReader(new MyWindFarmReader()). Every reader has a no-argument constructor
 * and takes what it needs as read() arguments, and every step here is protected, so
 * subclassing works too — the builder is @SuperBuilder for exactly that reason.
 *
 * Load order is fixed and not incidental: wind and solar are read first because the
 * neighbourhood read fills each buurt's windfarms/solarfarms lists from their grouping
 * while parsing that buurt's row, instead of in a separate linking pass afterwards.
 * Transformers come last, because which voedingsgebieden are worth keeping follows from
 * the buurten.
 *
 * Wind and solar deliberately get no collection of their own here: a turbine or SDE
 * installation exists only inside the GCNeighbourhoodData it belongs to. The records are
 * held just long enough to group them per buurt, so one that matches no loaded
 * neighbourhood is dropped rather than kept loose — see the linkage report.
 *
 * These CSVs cover all of NL, so which buurten to load comes from the User: NBH access
 * FULL loads everything, SPECIFIED loads exactly user.accessibleNBH() — the same rule
 * DataReader.NBHIsActive applies to a project's own Neighbourhoods file. The selection is
 * applied while reading (neighbourhoods, wind and solar alike), so a buurt outside it is
 * never parsed at all.
 *
 * Transformers are the one source that cannot be filtered while reading — transformers.csv
 * has no buurtcode. They are read in full after the buurten, then narrowed: gridNode_data
 * ends up holding just the nodes the loaded neighbourhoods hang off, plus their parent
 * chain. A buurt's gridnode_id is never checked against them: it is the voedingsgebied_id
 * as published, and the engine decides whether such a node exists when it resolves
 * p_parentNodeElectricID against pop_gridNodes.
 *
 * Every file is optional: an absent one leaves its collection empty rather than failing
 * the load, the same way DataReader treats its own inputs.
 */
@lombok.experimental.SuperBuilder
@lombok.Getter
@lombok.experimental.Accessors(fluent = true)
public class RegionModelDataReader {

	//Source files
	@lombok.Builder.Default protected String gridnodesFile = "transformers.csv";
	@lombok.Builder.Default protected String windturbinesFile = "windturbines_2023.csv";
	@lombok.Builder.Default protected String solarFile = "SDE_elektra_2023.csv";
	@lombok.Builder.Default protected String neighbourhoodsFile = "kerncijfers_buurten_2024_met_geometrie.csv";
	@lombok.Builder.Default protected String municipalitiesFile = "kerncijfers_gemeenten_2024.csv";

	//Which slice of the source to read
	@lombok.Builder.Default protected int gridnodeForecastYear = 2026;
	@lombok.Builder.Default protected String evScenario = "midden";
	@lombok.Builder.Default protected int evYear = 2030;

	//Swap one of these for a project-specific subclass instead of overriding this whole class
	@lombok.Builder.Default protected RegionModelGridNodeDataReader gridNodeReader = new RegionModelGridNodeDataReader();
	@lombok.Builder.Default protected RegionModelWindFarmDataReader windFarmReader = new RegionModelWindFarmDataReader();
	@lombok.Builder.Default protected RegionModelSolarFarmDataReader solarFarmReader = new RegionModelSolarFarmDataReader();
	@lombok.Builder.Default protected GCNeighbourhoodDataReader neighbourhoodReader = new GCNeighbourhoodDataReader();
	@lombok.Builder.Default protected RegionModelMunicipalityDataReader municipalityReader = new RegionModelMunicipalityDataReader();

	//Result
	@lombok.Builder.Default private final List<GridNodeData> gridNode_data = new ArrayList<>();
	@lombok.Builder.Default private final List<GCNeighbourhoodData> neighbourhood_data = new ArrayList<>();
	@lombok.Builder.Default private final List<MunicipalityData> municipality_data = new ArrayList<>();

	public void readRegionModelData(LoaderProjectSettings project, User user, DataReader db) {
		Path dataDir = project.dataPath().getParent().resolve("data_Generic").resolve("Regions");
		Set<String> nbhFilter = buildNbhFilter(user);
		try {
			int windfarmsRead = windFarmReader.read(dataDir.resolve(windturbinesFile), nbhFilter).size();
			int solarfarmsRead = solarFarmReader.read(dataDir.resolve(solarFile), nbhFilter).size();

			neighbourhood_data.addAll(neighbourhoodReader.read(dataDir.resolve(neighbourhoodsFile), nbhFilter, windFarmReader.byBuurtcode(), solarFarmReader.byBuurtcode(), evScenario, evYear));

			// Only the gemeenten the loaded buurten belong to, same narrowing idea as the gridnodes.
			Set<String> gmFilter = (nbhFilter == null) ? null : municipalityCodesOfLoadedNeighbourhoods();
			municipality_data.addAll(municipalityReader.read(dataDir.resolve(municipalitiesFile), gmFilter));

			keepConnectedGridNodes(gridNodeReader.read(dataDir.resolve(gridnodesFile), gridnodeForecastYear));

			reportSelection(nbhFilter);
			reportProductionLinkage(windfarmsRead, solarfarmsRead);
		} catch (IOException e) {
			throw new RuntimeException("readRegionModelData() failed reading from " + dataDir, e);
		}

		publishTo(db);
	}

	/**
	 * Hands the read results to the project's own DataReader, which is what the Loader's builders read from.
	 */
	protected void publishTo(DataReader db) {
		if (db == null) return;
		db.c_GCNeighbourhood_data.addAll(neighbourhood_data);
		db.c_gridNode_data.addAll(gridNode_data);
	}

	//Selection keys -- a buurt and a gemeente are related by a shared code, not by a reference, so
	//every comparison goes through one canonical spelling.

	/** Canonical join key for a buurtcode: "BU05050101", "05050101" and "bu 0505 0101" all become "BU05050101". */
	public static String normalizeBuurtcode(String buurtcode) {
		if (buurtcode == null) return "";
		String digits = buurtcode.replaceAll("[^0-9]", "");
		return digits.isEmpty() ? "" : "BU" + digits;
	}

	/** Canonical join key for a gemeentecode: "GM0505", "0505" and a buurtcode's leading digits all become "GM0505". */
	public static String normalizeGemeentecode(String gemeentecode) {
		String digits = (gemeentecode == null) ? "" : gemeentecode.replaceAll("[^0-9]", "");
		return digits.length() < 4 ? "" : "GM" + digits.substring(0, 4);
	}

	/** Whether a row belongs to the selection: everything when nbhFilter is null, otherwise only the listed buurten. */
	public static boolean inSelection(Set<String> nbhFilter, String buurtcode) {
		return nbhFilter == null || nbhFilter.contains(normalizeBuurtcode(buurtcode));
	}

	/** Whether a gemeente belongs to the selection: everything when gmFilter is null, otherwise only the listed gemeenten. */
	public static boolean inGemeenteSelection(Set<String> gmFilter, String gemeentecode) {
		return gmFilter == null || gmFilter.contains(normalizeGemeentecode(gemeentecode));
	}

	/**
	 * The buurtcodes to load, or null for "load everything" -- same rule DataReader.NBHIsActive
	 * applies to a project's own Neighbourhoods file: FULL means no restriction, SPECIFIED means
	 * exactly user.accessibleNBH() and nothing else. Codes are normalised, so the caller's list may
	 * spell them "BU05050101" or "05050101".
	 */
	protected Set<String> buildNbhFilter(User user) {
		if (user == null || user.NBHAccessType() == OL_UserNBHAccessType.FULL) return null;
		Set<String> selected = new LinkedHashSet<>();
		if (user.accessibleNBH() != null) {
			for (String code : user.accessibleNBH()) {
				String key = normalizeBuurtcode(code);
				if (!key.isEmpty()) selected.add(key);
			}
		}
		return selected;
	}

	protected Set<String> municipalityCodesOfLoadedNeighbourhoods() {
		Set<String> codes = new LinkedHashSet<>();
		for (GCNeighbourhoodData nbh : neighbourhood_data) {
			if (nbh.municipalityCode() != null && !nbh.municipalityCode().isEmpty()) codes.add(nbh.municipalityCode());
		}
		return codes;
	}

	/**
	 * Fills gridNode_data with only the nodes the loaded neighbourhoods actually hang off:
	 * each buurt's own voedingsgebied, plus that node's parent chain up to the TenneT station,
	 * which no buurt references directly but every kept RNB node's parent_node_id points at.
	 * Everything else read from transformers.csv belongs to buurten outside the selection and
	 * is dropped here. Climbing stops as soon as an id is already kept, so the shared TenneT
	 * parents are visited once and a cyclic primary_parent_id could not loop.
	 */
	protected void keepConnectedGridNodes(List<GridNodeData> gridNodes) {
		Map<String, GridNodeData> gridnodesById = new LinkedHashMap<>();
		for (GridNodeData node : gridNodes) gridnodesById.put(node.gridnode_id(), node);

		Set<String> connectedIds = new LinkedHashSet<>();
		Set<String> danglingIds = new LinkedHashSet<>();
		int withoutVoedingsgebied = 0;
		for (GCNeighbourhoodData nbh : neighbourhood_data) {
			String id = nbh.gridnode_id();
			if (id == null) withoutVoedingsgebied++;
			else if (!gridnodesById.containsKey(id)) danglingIds.add(id);
			while (id != null && !id.isEmpty() && connectedIds.add(id)) {
				GridNodeData node = gridnodesById.get(id);
				id = (node == null) ? null : node.parent_node_id();
			}
		}
		for (Map.Entry<String, GridNodeData> entry : gridnodesById.entrySet()) {
			if (connectedIds.contains(entry.getKey())) gridNode_data.add(entry.getValue());
		}
		System.out.println("Region model: " + gridNode_data.size() + " of " + gridnodesById.size() + " transformers kept (voedingsgebieden of the loaded buurten plus their TenneT parents)");
		if (withoutVoedingsgebied > 0) System.out.println("Region model: " + withoutVoedingsgebied + " neighbourhood(s) have no voedingsgebied_id — the engine will attach them to the nearest grid node");
		// Not repaired here on purpose: a buurt keeps the voedingsgebied_id its source published, and
		// GridConnection.f_connectToParents() is what decides an id is unusable. Said out loud anyway,
		// because there it surfaces as a RuntimeException with no mention of transformers.csv.
		if (!danglingIds.isEmpty()) System.err.println("WARNING: " + danglingIds.size() + " voedingsgebied_id(s) referenced by a loaded buurt are not in " + gridnodesFile + " for " + gridnodeForecastYear + " and will fail to resolve in the engine: " + danglingIds);
	}

	protected void reportSelection(Set<String> nbhFilter) {
		if (nbhFilter == null) {
			System.out.println("Region model: no neighbourhood selection (user NBH access is FULL) — " + neighbourhood_data.size() + " neighbourhoods loaded");
			return;
		}
		System.out.println("Region model: " + neighbourhood_data.size() + " of " + nbhFilter.size() + " selected neighbourhoods loaded");
		if (neighbourhood_data.size() < nbhFilter.size()) System.err.println("WARNING: " + (nbhFilter.size() - neighbourhood_data.size()) + " selected buurtcode(s) had no row in " + neighbourhoodsFile + " and were skipped");
	}

	/**
	 * Says how many of the read turbines/installations actually landed on a neighbourhood.
	 * A buurtcode that matches nothing is not an error on its own (the wind/solar sources are
	 * national, the neighbourhood file is not), but 0 linked out of thousands read means the
	 * join key itself is wrong -- the one failure mode that otherwise just looks like empty lists.
	 */
	protected void reportProductionLinkage(int windfarmsRead, int solarfarmsRead) {
		int linkedWindfarms = 0, linkedSolarfarms = 0, neighbourhoodsWithProduction = 0;
		for (GCNeighbourhoodData nbh : neighbourhood_data) {
			int wind = nbh.windfarms() == null ? 0 : nbh.windfarms().size();
			int solar = nbh.solarfarms() == null ? 0 : nbh.solarfarms().size();
			linkedWindfarms += wind;
			linkedSolarfarms += solar;
			if (wind + solar > 0) neighbourhoodsWithProduction++;
		}
		System.out.println("Region model: " + linkedWindfarms + "/" + windfarmsRead + " windfarms and " + linkedSolarfarms + "/" + solarfarmsRead + " solarfarms kept on " + neighbourhoodsWithProduction + " of " + neighbourhood_data.size() + " neighbourhoods; the rest belonged to no loaded buurt and was dropped");
		if (!neighbourhood_data.isEmpty() && linkedWindfarms == 0 && linkedSolarfarms == 0 && (windfarmsRead > 0 || solarfarmsRead > 0)) System.err.println("WARNING: production was read but nothing landed on a neighbourhood — check that buurtcode_2023 and codering identify the same buurten");
	}
}
