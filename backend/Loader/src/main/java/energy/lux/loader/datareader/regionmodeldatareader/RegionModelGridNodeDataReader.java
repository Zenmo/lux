package energy.lux.loader.datareader.regionmodeldatareader;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import energy.lux.engine.optionlists.OL_GridNodeType;
import energy.lux.loader.datareader.RowReader;
import energy.lux.loader.datarecords.GridNodeData;

/**
* Reads data_Generic/transformers.csv (make_capaciteitskaart_csv.py — RNB
* voedingsgebieden + TenneT tussenstations, data.partnersinenergie.nl) into
* GridNodeData, using its region-model-only fields for everything the
* capaciteitskaart carries beyond a normal project gridnode.
*
* Unlike every other source here, transformers.csv has its own forecast-year axis
* (2026-2036, one row per transformer_id per year) that is unrelated to the
* CBS/buurten "yearData" (2023-2025) the rest of the model uses. GridNodeData holds
* one row's worth of state, so read() takes an explicit targetYear and keeps only
* that forecast year — pick whichever of 2026-2036 the run cares about.
*
* There is no buurtcode column here (a voedingsgebied or TenneT station is not
* scoped to one buurt), so every row for targetYear is read regardless of which
* neighbourhoods were selected. Narrowing to the voedingsgebieden the loaded buurten
* actually hang off (plus their TenneT parents, which no buurt references directly)
* happens afterwards, in RegionModelDataReader.keepConnectedGridNodes().
*
* Read this AFTER the neighbourhoods, which is what makes that narrowing possible.
* The neighbourhood reader needs nothing from here: a buurt's gridnode_id is its own
* published voedingsgebied_id, and whether a node with that id exists is settled by
* the engine when GridConnection.f_connectToParents() resolves p_parentNodeElectricID
* against pop_gridNodes.
*
* capacity_kw / is_capacity_available reflect the afname (consumption/withdrawal)
* direction — the direction relevant to neighbourhoods drawing electricity from the
* grid. The invoeding (feed-in/production) direction is captured separately as
* capacity_feed_in_kw, not folded into capacity_kw / is_capacity_available.
*
* parent_node_id comes from primary_parent_id (RNB rows only, TenneT is the top layer
* here so it's blank for TenneT rows) — a single-value pick of the TenneT parent with
* the most linked PC6's, for the 6% of voedingsgebieden with 2-4 real TenneT parents
* (see transformer_links.csv for the full picture, not representable in a single field).
*/
public class RegionModelGridNodeDataReader {

	public List<GridNodeData> read(Path file, int targetYear) throws IOException {
		List<GridNodeData> transformers = new ArrayList<>();
		int skippedIncomplete = 0;

		try (RowReader r = RowReader.openIfPresent(file)) {
			while (r.next()) {
				int jaar = r.getInt("jaar");
				if (jaar != targetYear) continue;

				OL_GridNodeType type = mapType(r.getString("type"));
				if (type == null) continue; // onbekend/leeg type -> rij overslaan

				//Zonder plek of afnamecapaciteit is een voedingsgebied niet te plaatsen en niet te beoordelen;
				//die rij wordt overgeslagen in plaats van met een verzonnen nul geladen.
				Double wachtrijAfname = r.getDoubleN("wachtrij_afname");
				Double latitude = r.getDoubleN("latitude");
				Double longitude = r.getDoubleN("longitude");
				Double capaciteitAfname = r.getDoubleN("aanwezige_transportcapaciteit_afname");
				if (wachtrijAfname == null || latitude == null || longitude == null || capaciteitAfname == null) { skippedIncomplete++; continue; }

				String gridnodeId = r.getString("transformer_id");

				transformers.add(GridNodeData.builder()
					.gridnode_id(gridnodeId)
					.fid(gridnodeId)
					.status(true)
					.type(type)
					.description(r.getString("info"))
					.latitude(latitude)
					.longitude(longitude)
					.parent_node_id(r.getString("primary_parent_id"))
					.is_capacity_available(wachtrijAfname <= 0.0)
					.capacity_kw(capaciteitAfname * 1000.0)     // brondata in MW -> kW
					.service_area_polygon(r.getString("service_area_polygon"))
					.name(r.getString("naam"))
					.operator(r.getString("operator"))
					.province(r.getString("provincie"))
					.forecast_year(jaar)
					.voltage_kv(r.getDoubleN("voltage_kv"))
					.capacity_feed_in_kw(toKw(r.getDoubleN("aanwezige_transportcapaciteit_invoeding")))
					.required_capacity_delivery_kw(toKw(r.getDoubleN("benodigde_transportcapaciteit_afname")))
					.required_capacity_feed_in_kw(toKw(r.getDoubleN("benodigde_transportcapaciteit_invoeding")))
					.unique_requests_delivery(r.getIntN("unieke_verzoeken_afname"))
					.unique_requests_feed_in(r.getIntN("unieke_verzoeken_invoeding"))
					.queue_delivery_kw(wachtrijAfname * 1000.0)
					.queue_feed_in_kw(toKw(r.getDoubleN("wachtrij_invoeding")))
					.forecast_capacity_delivery_kw(toKw(r.getDoubleN("voorspelde_capaciteit_afname")))
					.forecast_capacity_feed_in_kw(toKw(r.getDoubleN("voorspelde_capaciteit_invoeding")))
					.resolved_year_delivery(r.getIntN("jaartal_opgelost_afname"))
					.resolved_year_feed_in(r.getIntN("jaartal_opgelost_invoeding"))
					.congestion_area_delivery(r.getString("congestiegebied_afname"))
					.congestion_area_feed_in(r.getString("congestiegebied_opwek"))
					.color_code_delivery(colorCode(r, "afname_kleurcode"))
					.color_code_feed_in(colorCode(r, "opwek_kleurcode"))
					.build());
			}
		}
		if (skippedIncomplete > 0) System.out.println("Region model: " + skippedIncomplete + " transformer row(s) for " + targetYear + " skipped -- no latitude/longitude, afnamecapaciteit or wachtrij (n.a. in the source)");
		return transformers;
	}

	/** MW uit de brondata naar kW; onbekend blijft onbekend in plaats van nul. */
	private static Double toKw(Double megawatt) { return megawatt == null ? null : megawatt * 1000.0; }

	private static OL_GridNodeType mapType(String csvType) {
		if ("RNB".equals(csvType)) return OL_GridNodeType.HVMV;
		if ("TenneT".equals(csvType)) return OL_GridNodeType.HVHV;
		return null;
	}

	/**
	 * afname_kleurcode/opwek_kleurcode zijn een echte -1..3 categorale code uit de
	 * brondata zelf, waarin -1 "geen informatie" betekent — een lege cel is dus -1
	 * en niet 0, want 0 is daar de echte waarde "Transparant".
	 */
	private static int colorCode(RowReader r, String column) {
		Integer v = r.getIntN(column);
		return v == null ? -1 : v;
	}
}
