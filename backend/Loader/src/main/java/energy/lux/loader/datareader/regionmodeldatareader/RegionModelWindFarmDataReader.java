package energy.lux.loader.datareader.regionmodeldatareader;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import energy.lux.loader.datareader.RowReader;
import energy.lux.loader.datarecords.WindfarmData;

/**
* Reads data_Generic/windturbines_{jaar}.csv (RIVM windturbine registry, matched
* to CBS buurten by the loader pipeline) into WindfarmData — one record per
* turbine, not per farm: the registry has no farm/cluster concept. Real headers
* (2023 and 2024 differ in a few descriptive columns, but the fields this reader
* needs are stable across both):
*   2023: diam;ash;kw;x;y;land;lat;lon;buurtcode_2023;gemeentecode_2023;buurtcode_2024;...
*   2024: diam;ash;kw;x;y;land;naam;regio;wt_type;eigenaar;lat;lon;buurtcode_2023;...
*
* An earlier version looked up "id", "vermogen_kw", "latitude", "longitude",
* "in_bedrijf" and "buurtcode" — none of which exist in either real file, so every
* turbine loaded with zero power, zero coordinates and no neighbourhood link.
*
* There is no id/reference column in this source at all, unlike SDE_elektra's
* Referentie, so gc_id is assigned sequentially per read.
*
* initially_active is hardcoded true — this is a registry of existing turbines,
* not a planning pipeline (no status/date-decommissioned column exists to check).
*
* connection_capacity_kw is set to the rated power: the registry publishes no
* separate grid connection capacity, and a turbine's connection is never sized
* below what it can produce.
*
* naam/eigenaar exist only in the 2024 file; on 2023 they read as "".
*
* byBuurtcode() groups what the last read() produced, for the neighbourhood reader
* to fill GCNeighbourhoodData.windfarms from — WindfarmData itself carries no
* buurtcode, so the grouping cannot be recovered from the returned list.
*/
public class RegionModelWindFarmDataReader {

	private final Map<String, List<WindfarmData>> byBuurtcode = new LinkedHashMap<>();

	/** buurtcode -> the turbines matched to it, in file order, from the last read(). */
	public Map<String, List<WindfarmData>> byBuurtcode() {
		return byBuurtcode;
	}

	public List<WindfarmData> read(Path file, Set<String> nbhFilter) throws IOException {
		List<WindfarmData> turbines = new ArrayList<>();
		int nextId = 1;

		try (RowReader r = RowReader.openIfPresent(file)) {
			while (r.next()) {
				String buurtcode = r.getString("buurtcode_2023"); // matches the 2023 kerncijfers_buurten CSV the neighbourhoods come from
				if (!RegionModelDataReader.inSelection(nbhFilter, buurtcode)) continue;

				double ratedPower_kW = r.getDouble("kw");
				WindfarmData turbine = WindfarmData.builder()
					.gc_id("WT_" + nextId++)
					.gc_name(r.getString("naam"))
					.owner_id(r.getString("eigenaar"))
					.initially_active(true)
					.isSliderGC(false)
					.capacity_electric_kw(ratedPower_kW)
					.connection_capacity_kw(ratedPower_kW)
					.latitude(r.getDouble("lat"))
					.longitude(r.getDouble("lon"))
					.build();

				turbines.add(turbine);
				String key = RegionModelDataReader.normalizeBuurtcode(buurtcode);
				if (!key.isEmpty()) byBuurtcode.computeIfAbsent(key, k -> new ArrayList<>()).add(turbine);
			}
		}
		return turbines;
	}
}
