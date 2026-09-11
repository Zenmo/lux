package energy.lux.loader.datareader.regionmodeldatareader;

import java.util.LinkedHashMap;
import java.util.Map;

import energy.lux.engine.optionlists.OL_GridNodeType;
import energy.lux.loader.datarecords.GridNodeData;

import static energy.lux.loader.datareader.regionmodeldatareader.CsvUtils.asDouble;
import static energy.lux.loader.datareader.regionmodeldatareader.CsvUtils.asInt;
import static energy.lux.loader.datareader.regionmodeldatareader.CsvUtils.col;
import static energy.lux.loader.datareader.regionmodeldatareader.CsvUtils.getString;

/**
* Parses data_Generic/transformers.csv (make_capaciteitskaart_csv.py — RNB
* voedingsgebieden + TenneT tussenstations, data.partnersinenergie.nl) into
* GridNodeData, using its region-model-only fields for everything the
* capaciteitskaart carries beyond a normal project gridnode.
*
* Unlike every other parser in this loader, transformers.csv has its own
* forecast-year axis (2026-2036, one row per transformer_id per year) that is
* unrelated to the CBS/buurten "yearData" (2023-2025) the rest of the model
* uses. GridNodeData holds one row's worth of state, so this parser takes an
* explicit targetYear and filters rows to just that one forecast year — pick
* whichever of 2026-2036 the model run cares about, independently of yearData.
*
* There is no buurtcode/gemeentecode column in transformers.csv (a
* voedingsgebied or TenneT station is not scoped to one buurt or gemeente),
* so extractBuurtcode() always returns null here. That is the legitimate use
* of CsvRowParser's default passesGmFilter "no buurtcode -> load anyway"
* behaviour — different from the bug fixed in WindTurbineRowParser/
* SolarPowerPlantRowParser, where rows genuinely had (but were missing) a
* buurtcode. All rows for targetYear load regardless of gemeente selection —
* load this with gemeenteCodes=null, since a Drechtsteden neighbourhood's
* TenneT parent can sit anywhere in NL.
*
* Load transformers.csv BEFORE neighborhoods.csv: NeighborhoodRowParser takes
* the resulting Map&lt;String, GridNodeData&gt; (keyed by gridnode_id) as a
* constructor argument and resolves each buurt's voedingsgebied_id against it
* while parsing, so a buurt only ever gets a gridnode_id that exists.
*
* capacity_kw / is_capacity_available reflect the afname (consumption/
* withdrawal) direction — the direction relevant to neighbourhoods drawing
* electricity from the grid. The invoeding (feed-in/production) direction is
* captured separately as capacity_feed_in_kw, not folded into capacity_kw /
* is_capacity_available.
*
* parent_node_id comes from primary_parent_id (RNB rows only, TenneT is the
* top layer here so it's blank for TenneT rows) — a single-value pick of the
* TenneT parent with the most linked PC6's, for the 6% of voedingsgebieden
* with 2-4 real TenneT parents (see transformer_links.csv for the full
* picture, not representable in a single-String field).
*/
public class TransformerRowParser implements CsvRowParser<GridNodeData> {

	private final int targetYear;
	private final Map<String, FieldProvenance> provenanceByGridnodeId = new LinkedHashMap<>();

	private int iId, iType, iNaam, iOperator, iJaar, iVoltageKv, iLat, iLon, iPolygon, iParent;
	private int iCapInvoeding, iCapAfname, iReqInvoeding, iReqAfname;
	private int iUniqInvoeding, iUniqAfname, iQueueInvoeding, iQueueAfname;
	private int iForecastInvoeding, iForecastAfname, iResolvedInvoeding, iResolvedAfname;
	private int iCongestieAfname, iCongestieOpwek, iAfnameKleur, iOpwekKleur, iProvincie, iInfo;

	public TransformerRowParser(int targetYear) {
		this.targetYear = targetYear;
	}

	/** gridnode_id -> which of its fields were never populated from source data. */
	public Map<String, FieldProvenance> getProvenanceByGridnodeId() {
		return provenanceByGridnodeId;
	}

	@Override
	public void initColumns(String[] h) {
		iId                = col(h, "transformer_id");
		iType              = col(h, "type");                 // "RNB" of "TenneT" -> OL_GridNodeType, zie mapType()
		iNaam              = col(h, "naam");
		iOperator          = col(h, "operator");
		iJaar              = col(h, "jaar");                 // forecast-jaar 2026-2036, NIET hetzelfde als yearData
		iVoltageKv         = col(h, "voltage_kv");
		iLat               = col(h, "latitude");
		iLon               = col(h, "longitude");
		iPolygon           = col(h, "service_area_polygon");
		iParent            = col(h, "primary_parent_id");    // leeg voor TenneT-rijen (bovenste laag)
		iCapInvoeding      = col(h, "aanwezige_transportcapaciteit_invoeding");
		iCapAfname         = col(h, "aanwezige_transportcapaciteit_afname");
		iReqInvoeding      = col(h, "benodigde_transportcapaciteit_invoeding");
		iReqAfname         = col(h, "benodigde_transportcapaciteit_afname");
		iUniqInvoeding     = col(h, "unieke_verzoeken_invoeding");
		iUniqAfname        = col(h, "unieke_verzoeken_afname");
		iQueueInvoeding    = col(h, "wachtrij_invoeding");
		iQueueAfname       = col(h, "wachtrij_afname");
		iForecastInvoeding = col(h, "voorspelde_capaciteit_invoeding");
		iForecastAfname    = col(h, "voorspelde_capaciteit_afname");
		iResolvedInvoeding = col(h, "jaartal_opgelost_invoeding");
		iResolvedAfname    = col(h, "jaartal_opgelost_afname");
		iCongestieAfname   = col(h, "congestiegebied_afname");
		iCongestieOpwek    = col(h, "congestiegebied_opwek");
		iAfnameKleur       = col(h, "afname_kleurcode");
		iOpwekKleur        = col(h, "opwek_kleurcode");
		iProvincie         = col(h, "provincie");
		iInfo              = col(h, "info");
	}

	@Override
	public String extractBuurtcode(String[] c) {
		return null; // transformers.csv heeft geen buurtcode-concept, zie klassecommentaar
	}

	@Override
	public String[] requiredColumns() {
		return new String[] {
			"transformer_id", "type", "naam", "operator", "jaar", "voltage_kv",
			"latitude", "longitude", "service_area_polygon", "primary_parent_id",
			"aanwezige_transportcapaciteit_invoeding", "aanwezige_transportcapaciteit_afname",
			"benodigde_transportcapaciteit_invoeding", "benodigde_transportcapaciteit_afname",
			"unieke_verzoeken_invoeding", "unieke_verzoeken_afname",
			"wachtrij_invoeding", "wachtrij_afname",
			"voorspelde_capaciteit_invoeding", "voorspelde_capaciteit_afname",
			"jaartal_opgelost_invoeding", "jaartal_opgelost_afname",
			"congestiegebied_afname", "congestiegebied_opwek",
			"afname_kleurcode", "opwek_kleurcode", "provincie", "info",
		};
	}

	@Override
	public GridNodeData parseRow(String[] c) {
		if (c.length <= iJaar) return null;

		int jaar = (int) Math.round(asDouble(c, iJaar));
		if (jaar != targetYear) return null;

		OL_GridNodeType type = mapType(getString(c, iType));
		if (type == null) return null;

		double wachtrijAfname = asDouble(c, iQueueAfname);
		String gridnodeId = getString(c, iId);

		GridNodeData transformer = GridNodeData.builder()
			.gridnode_id(gridnodeId)
			.fid(gridnodeId)
			.status(true)
			.type(type)
			.description(getString(c, iInfo))
			.latitude(asDouble(c, iLat))
			.longitude(asDouble(c, iLon))
			.parent_node_id(getString(c, iParent))
			.is_capacity_available(wachtrijAfname <= 0.0)
			.capacity_kw(asDouble(c, iCapAfname) * 1000.0)     // brondata in MW -> kW
			.service_area_polygon(getString(c, iPolygon))
			.name(getString(c, iNaam))
			.operator(getString(c, iOperator))
			.province(getString(c, iProvincie))
			.forecast_year(jaar)
			.voltage_kv(asDouble(c, iVoltageKv))
			.capacity_feed_in_kw(asDouble(c, iCapInvoeding) * 1000.0)
			.required_capacity_delivery_kw(asDouble(c, iReqAfname) * 1000.0)
			.required_capacity_feed_in_kw(asDouble(c, iReqInvoeding) * 1000.0)
			.unique_requests_delivery(asInt(c, iUniqAfname))
			.unique_requests_feed_in(asInt(c, iUniqInvoeding))
			.queue_delivery_kw(wachtrijAfname * 1000.0)
			.queue_feed_in_kw(asDouble(c, iQueueInvoeding) * 1000.0)
			.forecast_capacity_delivery_kw(asDouble(c, iForecastAfname) * 1000.0)
			.forecast_capacity_feed_in_kw(asDouble(c, iForecastInvoeding) * 1000.0)
			.resolved_year_delivery(asInt(c, iResolvedAfname))
			.resolved_year_feed_in(asInt(c, iResolvedInvoeding))
			.congestion_area_delivery(getString(c, iCongestieAfname))
			.congestion_area_feed_in(getString(c, iCongestieOpwek))
			.color_code_delivery(parseColorCode(c, iAfnameKleur))
			.color_code_feed_in(parseColorCode(c, iOpwekKleur))
			.build();

		provenanceByGridnodeId.put(gridnodeId, buildProvenance(c));
		return transformer;
	}

	/**
	 * afname_kleurcode/opwek_kleurcode and description (info) are deliberately not
	 * marked here: -1 is already the brondata's own meaningful "geen informatie"
	 * code (not ambiguous with a real value the way 0 is), and a blank info field
	 * is a legitimate "netbeheerder had niets toe te voegen", not a data gap.
	 */
	private FieldProvenance buildProvenance(String[] c) {
		FieldProvenance fp = new FieldProvenance();
		if (CsvUtils.isMissing(c, iVoltageKv))         fp.markUnknown("voltage_kv");
		if (CsvUtils.isMissing(c, iLat))               fp.markUnknown("latitude");
		if (CsvUtils.isMissing(c, iLon))               fp.markUnknown("longitude");
		if (CsvUtils.isMissing(c, iPolygon))           fp.markUnknown("service_area_polygon");
		if (CsvUtils.isMissing(c, iParent))            fp.markUnknown("parent_node_id");
		if (CsvUtils.isMissing(c, iCapAfname))         fp.markUnknown("capacity_kw");
		if (CsvUtils.isMissing(c, iCapInvoeding))      fp.markUnknown("capacity_feed_in_kw");
		if (CsvUtils.isMissing(c, iReqAfname))         fp.markUnknown("required_capacity_delivery_kw");
		if (CsvUtils.isMissing(c, iReqInvoeding))      fp.markUnknown("required_capacity_feed_in_kw");
		if (CsvUtils.isMissing(c, iUniqAfname))        fp.markUnknown("unique_requests_delivery");
		if (CsvUtils.isMissing(c, iUniqInvoeding))     fp.markUnknown("unique_requests_feed_in");
		if (CsvUtils.isMissing(c, iQueueInvoeding))    fp.markUnknown("queue_feed_in_kw");
		if (CsvUtils.isMissing(c, iQueueAfname)) { fp.markUnknown("queue_delivery_kw"); fp.markUnknown("is_capacity_available"); }
		if (CsvUtils.isMissing(c, iForecastAfname))    fp.markUnknown("forecast_capacity_delivery_kw");
		if (CsvUtils.isMissing(c, iForecastInvoeding)) fp.markUnknown("forecast_capacity_feed_in_kw");
		if (CsvUtils.isMissing(c, iResolvedAfname))    fp.markUnknown("resolved_year_delivery");
		if (CsvUtils.isMissing(c, iResolvedInvoeding)) fp.markUnknown("resolved_year_feed_in");
		if (CsvUtils.isMissing(c, iCongestieAfname))   fp.markUnknown("congestion_area_delivery");
		if (CsvUtils.isMissing(c, iCongestieOpwek))    fp.markUnknown("congestion_area_feed_in");
		if (CsvUtils.isMissing(c, iProvincie))         fp.markUnknown("province");
		return fp;
	}

	private static OL_GridNodeType mapType(String csvType) {
		if ("RNB".equals(csvType)) return OL_GridNodeType.HVMV;
		if ("TenneT".equals(csvType)) return OL_GridNodeType.HVHV;
		return null; // onbekend/leeg type -> rij overslaan
	}

	/**
	 * afname_kleurcode/opwek_kleurcode zijn een echte -1..3 categorale code uit de
	 * brondata zelf (-1 = geen informatie), niet CsvUtils' -99999 "onbekend"-sentinel
	 * — dus rechtstreeks parsen i.p.v. asInt(), dat een missende/lege waarde ook naar
	 * 0 (= "Transparant") zou omzetten in plaats van naar -1 (= "geen informatie").
	 */
	private static int parseColorCode(String[] c, int idx) {
		if (idx < 0 || idx >= c.length) return -1;
		String v = c[idx].trim();
		if (v.isEmpty() || v.equals("n.a.")) return -1;
		try {
			return (int) Math.round(Double.parseDouble(v.replace(",", ".")));
		} catch (NumberFormatException e) {
			return -1;
		}
	}
}
