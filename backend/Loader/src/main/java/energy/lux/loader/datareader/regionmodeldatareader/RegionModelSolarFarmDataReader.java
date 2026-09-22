package energy.lux.loader.datareader.regionmodeldatareader;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import energy.lux.loader.datareader.RowReader;
import energy.lux.loader.datarecords.SolarfarmData;

/**
* Reads data_Generic/SDE_elektra_2023.csv (a stable copy of the processed
* WarmteAtlas "SDE_elektra" layer, currently matched to 2023 buurt boundaries —
* see data_loader/README.md) into SolarfarmData.
*
* Source: RVO SDE (Stimulering Duurzame Energieproductie) subsidy register, all
* energy types and statuses nationally. Filtered here to solar installations that
* are actually built:
*   - Categorie == "Zon"          (excludes Wind op land, Biomassa, Waterkracht, ...)
*   - Status    == "Gerealiseerd" (excludes "Nog te realiseren" — awarded but not
*                                  yet built)
* 30.521 of 35.239 rows match both filters (2026-06-30 pull). Every matching row is
* therefore already built, so initially_active is hardcoded true.
*
* Rooftop vs. ground-mounted: SDE_elektra has exactly one column that distinguishes
* this, Zon_PV (Cat_narrat carries a coarser, redundant version of the same thing).
* SolarfarmData has no installation-type field — only orientation, which is a
* different concept — so that distinction is not carried over. orientation is left
* unset: the source has no azimuth column, and a null lets the builder fall back to
* the project default rather than inventing SOUTH for every plant.
*
* Not available in this source either: plot/roof area (SDE_elektra has only rated
* power, V_MW) and any address beyond Plaats.
*
* connection_capacity_kw is set to the rated power: the register publishes no
* separate grid connection capacity.
*
* The ~12 of 35.239 rows whose free-text Aanvrager field contains an unescaped ";"
* (e.g. "OMO Scholengroep Bergen op Zoom e.o.; ZuidWestHoek College") read correctly
* here: RowReader honours RFC-4180 quoting, where the split(";") this code used
* before shifted every later column on those rows and silently dropped them.
*
* byBuurtcode() groups what the last read() produced, for the neighbourhood reader
* to fill GCNeighbourhoodData.solarfarms from — SolarfarmData itself carries no
* buurtcode, so the grouping cannot be recovered from the returned list.
*/
public class RegionModelSolarFarmDataReader {

	private final Map<String, List<SolarfarmData>> byBuurtcode = new LinkedHashMap<>();

	/** buurtcode -> the solar installations matched to it, in file order, from the last read(). */
	public Map<String, List<SolarfarmData>> byBuurtcode() {
		return byBuurtcode;
	}

	public List<SolarfarmData> read(Path file, Set<String> nbhFilter) throws IOException {
		List<SolarfarmData> plants = new ArrayList<>();

		try (RowReader r = RowReader.openIfPresent(file)) {
			while (r.next()) {
				String buurtcode = r.getString("buurtcode_2023"); // matches the 2023 kerncijfers_buurten CSV the neighbourhoods come from
				if (!RegionModelDataReader.inSelection(nbhFilter, buurtcode)) continue;
				if (!"Gerealiseerd".equals(r.getString("Status")) || !"Zon".equals(r.getString("Categorie"))) continue;

				double ratedPower_kW = r.getDouble("V_MW") * 1000.0; // V_MW is in MW; het record verwacht kW
				String plaats = r.getString("Plaats");

				SolarfarmData plant = SolarfarmData.builder()
					.gc_id(r.getString("Referentie"))
					.gc_name(plaats)
					.city(plaats)
					.initially_active(true)
					.isSliderGC(false)
					.capacity_electric_kw(ratedPower_kW)
					.connection_capacity_kw(ratedPower_kW)
					.latitude(r.getDouble("lat"))
					.longitude(r.getDouble("lon"))
					.build();

				plants.add(plant);
				String key = RegionModelDataReader.normalizeBuurtcode(buurtcode);
				if (!key.isEmpty()) byBuurtcode.computeIfAbsent(key, k -> new ArrayList<>()).add(plant);
			}
		}
		return plants;
	}
}
