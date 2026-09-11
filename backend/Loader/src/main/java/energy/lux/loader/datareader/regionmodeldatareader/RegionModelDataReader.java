package energy.lux.loader.datareader.regionmodeldatareader;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import energy.lux.loader.LoaderProjectSettings;
import energy.lux.loader.User;
import energy.lux.loader.datarecords.GCNeighbourhoodData;
import energy.lux.loader.datarecords.GridNodeData;

/**
 * Reads the region-model CSV set (data_loader pipeline output, one row per buurt /
 * voedingsgebied / turbine / SDE-installatie) into the loader's own data records.
 *
 * Load order is fixed and not incidental: transformers, wind and solar all feed
 * NeighborhoodRowParser's constructor, which resolves a buurt's gridnode_id and
 * fills its windfarms/solarfarms lists while parsing that buurt's row, instead of
 * a separate linking pass afterwards.
 *
 * Wind and solar deliberately get no collection of their own here: a turbine or SDE
 * installation exists only inside the GCNeighbourhoodData it belongs to. The parsed
 * records are held just long enough to group them per buurt, so one that matches no
 * loaded neighbourhood is dropped rather than kept loose — see the linkage report.
 *
 * Every file is optional: an absent one leaves its collection empty rather than
 * failing the load, the same way DataReader treats its own inputs.
 */
public class RegionModelDataReader {

	private static final String TRANSFORMERS_FILE = "transformers.csv";
	private static final String WINDTURBINES_FILE = "windturbines_2023.csv";
	private static final String SOLAR_FILE        = "SDE_elektra_2023.csv";
	private static final String NEIGHBOURHOODS_FILE = "kerncijfers_buurten_2023_met_geometrie.csv";

	private static final int TRANSFORMER_FORECAST_YEAR = 2026;
	private static final String EV_SCENARIO = "midden";
	private static final int EV_YEAR = 2030;

	public final List<GridNodeData> c_gridNode_data = new ArrayList<>();
	public final List<GCNeighbourhoodData> c_neighbourhood_data = new ArrayList<>();

	public void readRegionModelData(LoaderProjectSettings project, User user) {
		Path dataDir = project.dataPath().getParent().resolve("data_Generic");
		try {
			TransformerRowParser transformers = new TransformerRowParser(TRANSFORMER_FORECAST_YEAR);
			c_gridNode_data.addAll(loadEntities(dataDir.resolve(TRANSFORMERS_FILE), transformers, null));

			WindTurbineRowParser windTurbines = new WindTurbineRowParser();
			int windfarmsRead = loadEntities(dataDir.resolve(WINDTURBINES_FILE), windTurbines, null).size();

			SolarPowerPlantRowParser solarPlants = new SolarPowerPlantRowParser();
			int solarfarmsRead = loadEntities(dataDir.resolve(SOLAR_FILE), solarPlants, null).size();

			Map<String, GridNodeData> gridnodesById = new LinkedHashMap<>();
			for (GridNodeData node : c_gridNode_data) gridnodesById.put(node.gridnode_id(), node);

			NeighborhoodRowParser neighbourhoods = new NeighborhoodRowParser(gridnodesById, windTurbines.getByBuurtcode(), solarPlants.getByBuurtcode(), EV_SCENARIO, EV_YEAR);
			c_neighbourhood_data.addAll(loadEntities(dataDir.resolve(NEIGHBOURHOODS_FILE), neighbourhoods, null));

			reportProductionLinkage(windfarmsRead, solarfarmsRead);
		} catch (IOException e) {
			throw new RuntimeException("readRegionModelData() failed reading from " + dataDir, e);
		}
	}

	/**
	 * Says how many of the loaded turbines/installations actually landed on a neighbourhood.
	 * A buurtcode that matches nothing is not an error on its own (the wind/solar sources are
	 * national, the neighbourhood file is not), but 0 linked out of thousands loaded means the
	 * join key itself is wrong -- the one failure mode that otherwise just looks like empty lists.
	 */
	private void reportProductionLinkage(int windfarmsRead, int solarfarmsRead) {
		int linkedWindfarms = 0, linkedSolarfarms = 0, neighbourhoodsWithProduction = 0;
		for (GCNeighbourhoodData nbh : c_neighbourhood_data) {
			int wind = nbh.windfarms() == null ? 0 : nbh.windfarms().size();
			int solar = nbh.solarfarms() == null ? 0 : nbh.solarfarms().size();
			linkedWindfarms += wind;
			linkedSolarfarms += solar;
			if (wind + solar > 0) neighbourhoodsWithProduction++;
		}
		System.out.println("Region model: " + linkedWindfarms + "/" + windfarmsRead + " windfarms and " + linkedSolarfarms + "/" + solarfarmsRead + " solarfarms kept on " + neighbourhoodsWithProduction + " of " + c_neighbourhood_data.size() + " neighbourhoods; the rest belonged to no loaded buurt and was dropped");
		if (!c_neighbourhood_data.isEmpty() && linkedWindfarms == 0 && linkedSolarfarms == 0 && (windfarmsRead > 0 || solarfarmsRead > 0)) System.err.println("WARNING: production was read but nothing landed on a neighbourhood — check that buurtcode_2023 and codering identify the same buurten");
	}

	/**
	 * Reads one ";"-separated region-model CSV. A column the parser declares as required but
	 * that the header does not have is reported once, before any row is parsed -- without it
	 * every cell in that column silently parses as 0/"" for the whole file.
	 */
	static <T> List<T> loadEntities(Path file, CsvRowParser<T> parser, Set<String> gmFilter) throws IOException {
		List<T> entities = new ArrayList<>();
		if (!Files.exists(file)) return entities;

		try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			String headerLine = reader.readLine();
			if (headerLine == null) return entities;

			String[] header = CsvUtils.splitLine(headerLine);
			parser.initColumns(header);
			reportMissingColumns(file, header, parser);

			String line;
			while ((line = reader.readLine()) != null) {
				if (line.isBlank()) continue;
				String[] row = CsvUtils.splitLine(line);
				if (!parser.passesGmFilter(row, gmFilter)) continue;
				T entity = parser.parseRow(row);
				if (entity != null) entities.add(entity);
			}
		}
		return entities;
	}

	private static void reportMissingColumns(Path file, String[] header, CsvRowParser<?> parser) {
		List<String> missing = new ArrayList<>();
		for (String column : parser.requiredColumns()) {
			if (CsvUtils.col(header, column) < 0) missing.add(column);
		}
		if (!missing.isEmpty()) System.err.println("WARNING: " + file.getFileName() + " is missing " + missing.size() + " expected column(s), which will read as 0/\"\": " + missing);
	}
}
