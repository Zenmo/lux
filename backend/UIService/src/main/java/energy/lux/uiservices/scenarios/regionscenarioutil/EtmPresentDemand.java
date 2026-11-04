package energy.lux.uiservices.scenarios.regionscenarioutil;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Huidig (basisjaar) verbruik per ETM-node, opgehaald via POST /api/v3/scenarios/{id}/nodes/stats.
 * Gebruikt als gewichten bij het middelen van ETM-groeifactoren per subsector. Eén API-aanroep per
 * scenario-ID per run (cache); bij een fout worden de terugvalwaarden gebruikt.
 */
public class EtmPresentDemand {

	public static final java.util.List<String> NODES = java.util.List.of("industry_final_demand_for_chemical_fertilizers_electricity", "industry_final_demand_for_chemical_other_electricity", "industry_final_demand_for_other_food_electricity", "industry_final_demand_for_other_paper_electricity", "industry_final_demand_for_other_non_specified_electricity", "industry_useful_demand_for_chemical_fertilizers_useable_heat", "industry_useful_demand_for_chemical_other_useable_heat", "industry_useful_demand_for_other_food_useable_heat", "industry_useful_demand_for_other_paper_useable_heat", "industry_useful_demand_for_other_non_specified_useable_heat", "households_final_demand_for_space_heating_network_gas", "households_final_demand_for_hot_water_network_gas", "households_final_demand_for_cooking_network_gas", "households_final_demand_for_appliances_electricity", "households_final_demand_for_lighting_electricity", "households_final_demand_for_cooling_electricity", "households_final_demand_for_cooking_electricity");

	private static final java.util.Map<Integer, java.util.Map<String, Double>> CACHE = new java.util.concurrent.ConcurrentHashMap<>();
	private static final JsonMapper JSON = JsonMapper.builder().build();

	/** Huidig verbruik van een node in TJ. */
	public static double tj(int scenarioId, String node) {
		java.util.Map<String, Double> mj = CACHE.get(scenarioId);
		if (mj == null) {
			mj = haalOp(scenarioId);
			CACHE.put(scenarioId, mj);
		}
		Double v = mj.get(node);
		if (v == null) {
			throw new IllegalStateException("EtmPresentDemand: node " + node + " has no present demand in ETM scenario " + scenarioId);
		}
		return v / 1e6;
	}

	private static java.util.Map<String, Double> haalOp(int scenarioId) {
		java.util.Map<String, Double> uit = new java.util.HashMap<>();
		try {
			ObjectNode request = JSON.createObjectNode();
			ObjectNode keys = request.putObject("keys");
			for (String k : NODES) {
				keys.putArray(k).add("demand");
			}
			byte[] body = request.toString().getBytes(StandardCharsets.UTF_8);
			HttpURLConnection c = (HttpURLConnection) new URL("https://engine.energytransitionmodel.com/api/v3/scenarios/" + scenarioId + "/nodes/stats").openConnection();
			c.setRequestMethod("POST");
			c.setDoOutput(true);
			c.setConnectTimeout(5000);
			c.setReadTimeout(15000);
			c.setRequestProperty("Content-Type", "application/json");
			try (OutputStream os = c.getOutputStream()) {
				os.write(body);
			}
			if (c.getResponseCode() != HttpURLConnection.HTTP_OK) {
				throw new IllegalStateException("EtmPresentDemand: ETM scenario " + scenarioId + " returned response code " + c.getResponseCode());
			}
			StringBuilder sb = new StringBuilder();
			try (BufferedReader in = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
				String r;
				while ((r = in.readLine()) != null) {
					sb.append(r);
				}
			}
			JsonNode nodes = JSON.readTree(sb.toString()).get("nodes");
			for (String k : NODES) {
				if (nodes.has(k)) {
					JsonNode present = nodes.get(k).get("demand").path("present");
					if (!present.isMissingNode() && !present.isNull()) {
						uit.put(k, present.asDouble());
					}
				}
			}
		} catch (java.io.IOException e) {
			throw new IllegalStateException("EtmPresentDemand: fetching ETM scenario " + scenarioId + " failed", e);
		}
		return uit;
	}
}
