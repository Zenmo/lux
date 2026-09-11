package energy.lux.loader.datareader.regionmodeldatareader;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import energy.lux.loader.datarecords.WindfarmData;

import static energy.lux.loader.datareader.regionmodeldatareader.CsvUtils.asDouble;
import static energy.lux.loader.datareader.regionmodeldatareader.CsvUtils.col;
import static energy.lux.loader.datareader.regionmodeldatareader.CsvUtils.getString;

/**
* Parses data_Generic/windturbines_{jaar}.csv (RIVM windturbine registry, matched
* to CBS buurten by the loader pipeline) into WindfarmData — one record per
* turbine, not per farm: the registry has no farm/cluster concept. Real headers
* (2023 and 2024 differ in a few descriptive columns, but the fields this parser
* needs are stable across both):
*   2023: diam;ash;kw;x;y;land;lat;lon;buurtcode_2023;gemeentecode_2023;buurtcode_2024;...
*   2024: diam;ash;kw;x;y;land;naam;regio;wt_type;eigenaar;lat;lon;buurtcode_2023;...
*
* A previous version of this parser looked up "id", "vermogen_kw", "latitude",
* "longitude", "in_bedrijf" and "buurtcode" — none of which exist in either real
* file (confirmed against both headers). Every one of those col() calls silently
* returned -1, so every turbine loaded with zero power, zero coordinates and no
* neighbourhood link — and since extractBuurtcode() always returned null,
* passesGmFilter()'s default "no buurtcode -> load anyway" behaviour meant the
* Drechtsteden gemeente filter was silently bypassed entirely (every turbine
* nationally would load).
*
* There is no id/reference column in this source at all, unlike SDE_elektra's
* Referentie, so gc_id is assigned sequentially per load (see nextId below)
* rather than derived from the data.
*
* initially_active is hardcoded true — this is a registry of existing turbines,
* not a planning pipeline (no status/date-decommissioned column exists to check).
*
* connection_capacity_kw is set to the rated power: the registry publishes no
* separate grid connection capacity, and a turbine's connection is never sized
* below what it can produce.
*
* getByBuurtcode() groups the parsed records for NeighborhoodRowParser, which
* fills GCNeighbourhoodData.windfarms from it — so windturbines_{jaar}.csv must
* be loaded BEFORE neighborhoods.csv.
*/
public class WindTurbineRowParser implements CsvRowParser<WindfarmData> {

	private final Map<String, List<WindfarmData>> byBuurtcode = new LinkedHashMap<>();
	private final Map<String, FieldProvenance> provenanceByGcId = new LinkedHashMap<>();
	private int nextId = 1;

	private int iPower, iLat, iLon, iBuurt, iGemCode, iNaam, iEigenaar;

	/** buurtcode -> the turbines matched to it, in file order. */
	public Map<String, List<WindfarmData>> getByBuurtcode() {
		return byBuurtcode;
	}

	/** gc_id -> which of its fields were never populated from source data. */
	public Map<String, FieldProvenance> getProvenanceByGcId() {
		return provenanceByGcId;
	}

	@Override
	public void initColumns(String[] h) {
		iPower    = col(h, "kw");
		iLat      = col(h, "lat");
		iLon      = col(h, "lon");
		iBuurt    = col(h, "buurtcode_2023");     // matches SDE_elektra_2023.csv / neighborhoods loaded from the 2023 kerncijfers_buurten CSV
		iGemCode  = col(h, "gemeentecode_2023");  // used for passesGmFilter — see override below, NOT the interface default
		iNaam     = col(h, "naam");               // 2024 only, -1 for 2023
		iEigenaar = col(h, "eigenaar");           // 2024 only, -1 for 2023
	}

	@Override
	public String extractBuurtcode(String[] c) {
		if (iBuurt < 0 || iBuurt >= c.length) return null;
		String v = c[iBuurt].trim();
		return v.isEmpty() || v.equals("n.a.") ? null : v;
	}

	/**
	* Overridden rather than relying on CsvRowParser's default: that default treats a
	* null buurtcode (extractBuurtcode() returning null) as "load anyway", which is
	* correct for data that's never expected to have a buurtcode at all, but wrong
	* here — 850 of 3727 rows in windturbines_2023.csv have an empty buurtcode_2023
	* (unmatched by the loader pipeline's polygon matching), and with the default
	* behaviour every one of those loaded regardless of the gemeente selection. This
	* was found by testing: 854 turbines loaded for a 7-gemeente Drechtsteden filter
	* (850 unmatched-buurtcode rows + ~4 real Drechtsteden turbines), not the ~4
	* expected. Checking gemeentecode_2023 directly instead rejects a row with no
	* confirmed gemeente match instead of loading it unconditionally.
	*/
	@Override
	public boolean passesGmFilter(String[] c, Set<String> gmFilter) {
		if (gmFilter == null) return true;
		if (iGemCode < 0 || iGemCode >= c.length) return false;
		String digits = c[iGemCode].trim().replaceAll("[^0-9]", "");
		if (digits.length() < 4) return false;
		return gmFilter.contains(digits.substring(0, 4));
	}

	@Override
	public String[] requiredColumns() {
		return new String[] { "kw", "lat", "lon", "buurtcode_2023", "gemeentecode_2023" };
	}

	@Override
	public WindfarmData parseRow(String[] c) {
		if (c.length <= iPower) return null;

		String gcId = "WT_" + nextId++;
		double ratedPower_kW = asDouble(c, iPower);

		WindfarmData turbine = WindfarmData.builder()
			.gc_id(gcId)
			.gc_name(getString(c, iNaam))
			.owner_id(getString(c, iEigenaar))
			.initially_active(true)
			.isSliderGC(false)
			.capacity_electric_kw(ratedPower_kW)
			.connection_capacity_kw(ratedPower_kW)
			.latitude(asDouble(c, iLat))
			.longitude(asDouble(c, iLon))
			.build();

		FieldProvenance fp = new FieldProvenance();
		if (CsvUtils.isMissing(c, iPower)) { fp.markUnknown("capacity_electric_kw"); fp.markUnknown("connection_capacity_kw"); }
		if (CsvUtils.isMissing(c, iLat))   fp.markUnknown("latitude");
		if (CsvUtils.isMissing(c, iLon))   fp.markUnknown("longitude");
		if (CsvUtils.isMissing(c, iNaam))  fp.markUnknown("gc_name");
		if (CsvUtils.isMissing(c, iEigenaar)) fp.markUnknown("owner_id");
		provenanceByGcId.put(gcId, fp);

		String buurtcode = extractBuurtcode(c);
		String key = CsvUtils.normalizeBuurtcode(buurtcode);
		if (!key.isEmpty()) byBuurtcode.computeIfAbsent(key, k -> new ArrayList<>()).add(turbine);

		return turbine;
	}
}
