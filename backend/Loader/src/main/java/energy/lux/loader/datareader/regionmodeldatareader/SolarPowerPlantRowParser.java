package energy.lux.loader.datareader.regionmodeldatareader;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import energy.lux.loader.datarecords.SolarfarmData;

import static energy.lux.loader.datareader.regionmodeldatareader.CsvUtils.asDouble;
import static energy.lux.loader.datareader.regionmodeldatareader.CsvUtils.col;
import static energy.lux.loader.datareader.regionmodeldatareader.CsvUtils.getString;

/**
* Parses data_Generic/SDE_elektra_2023.csv (a stable copy of the processed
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
* Known data-quality gap: ~12 of 35.239 rows have a free-text Aanvrager field
* containing an unescaped ";" (e.g. "OMO Scholengroep Bergen op Zoom e.o.;
* ZuidWestHoek College"), which shifts every column after it for that row — a
* naive split(";") (as used throughout this codebase's CSV loading, not something
* specific to this parser) cannot handle CSV-quoted separators. These rows end up
* with garbage in the Status/Categorie columns, so they simply fail the Zon +
* Gerealiseerd filter and are silently skipped rather than loaded with wrong data
* — a small (0.03%), self-limiting gap, not something this parser works around.
*
* getByBuurtcode() groups the parsed records for NeighborhoodRowParser, which fills
* GCNeighbourhoodData.solarfarms from it — so SDE_elektra_2023.csv must be loaded
* BEFORE neighborhoods.csv.
*/
public class SolarPowerPlantRowParser implements CsvRowParser<SolarfarmData> {

	private final Map<String, List<SolarfarmData>> byBuurtcode = new LinkedHashMap<>();
	private final Map<String, FieldProvenance> provenanceByGcId = new LinkedHashMap<>();

	private int iRef, iStatus, iCategorie, iVMW, iLat, iLon, iPlaats, iBuurt, iGemCode;

	/** buurtcode -> the solar installations matched to it, in file order. */
	public Map<String, List<SolarfarmData>> getByBuurtcode() {
		return byBuurtcode;
	}

	/** gc_id -> which of its fields were never populated from source data. */
	public Map<String, FieldProvenance> getProvenanceByGcId() {
		return provenanceByGcId;
	}

	@Override
	public void initColumns(String[] h) {
		iRef       = col(h, "Referentie");
		iStatus    = col(h, "Status");
		iCategorie = col(h, "Categorie");
		iVMW       = col(h, "V_MW");
		iLat       = col(h, "lat");
		iLon       = col(h, "lon");
		iPlaats    = col(h, "Plaats");
		iBuurt     = col(h, "buurtcode_2023");    // matches SDE_elektra_2023.csv / neighborhoods loaded from the 2023 kerncijfers_buurten CSV
		iGemCode   = col(h, "gemeentecode_2023"); // used for passesGmFilter — see override below, NOT the interface default
	}

	@Override
	public String extractBuurtcode(String[] c) {
		if (iBuurt < 0 || iBuurt >= c.length) return null;
		String v = c[iBuurt].trim();
		return v.isEmpty() || v.equals("n.a.") ? null : v;
	}

	/**
	 * Overridden rather than relying on CsvRowParser's default: that default treats
	 * a null buurtcode as "load anyway", which would silently bypass the gemeente
	 * filter for any row with an unmatched buurtcode_2023 — exactly the bug found
	 * in WindTurbineRowParser (850 of 3727 rows had no buurtcode there and all
	 * loaded regardless of gemeente selection). SDE_elektra_2023.csv currently has
	 * 0 rows with an empty buurtcode_2023, so this parser wasn't actually producing
	 * wrong results yet, but the same latent gap was here — fixed defensively by
	 * checking gemeentecode_2023 directly instead.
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
		return new String[] { "Referentie", "Status", "Categorie", "V_MW", "lat", "lon", "Plaats", "buurtcode_2023", "gemeentecode_2023" };
	}

	@Override
	public SolarfarmData parseRow(String[] c) {
		if (c.length <= iStatus || c.length <= iCategorie) return null;

		String status = getString(c, iStatus);
		String categorie = getString(c, iCategorie);
		if (!"Gerealiseerd".equals(status) || !"Zon".equals(categorie)) return null;

		String gcId = getString(c, iRef);
		double ratedPower_kW = asDouble(c, iVMW) * 1000.0; // V_MW is in MW; het record verwacht kW

		SolarfarmData plant = SolarfarmData.builder()
			.gc_id(gcId)
			.gc_name(getString(c, iPlaats))
			.city(getString(c, iPlaats))
			.initially_active(true)
			.isSliderGC(false)
			.capacity_electric_kw(ratedPower_kW)
			.connection_capacity_kw(ratedPower_kW)
			.latitude(asDouble(c, iLat))
			.longitude(asDouble(c, iLon))
			.build();

		FieldProvenance fp = new FieldProvenance();
		if (CsvUtils.isMissing(c, iVMW)) { fp.markUnknown("capacity_electric_kw"); fp.markUnknown("connection_capacity_kw"); }
		if (CsvUtils.isMissing(c, iLat))    fp.markUnknown("latitude");
		if (CsvUtils.isMissing(c, iLon))    fp.markUnknown("longitude");
		if (CsvUtils.isMissing(c, iPlaats)) { fp.markUnknown("gc_name"); fp.markUnknown("city"); }
		provenanceByGcId.put(gcId, fp);

		String buurtcode = extractBuurtcode(c);
		String key = CsvUtils.normalizeBuurtcode(buurtcode);
		if (!key.isEmpty()) byBuurtcode.computeIfAbsent(key, k -> new ArrayList<>()).add(plant);

		return plant;
	}
}
