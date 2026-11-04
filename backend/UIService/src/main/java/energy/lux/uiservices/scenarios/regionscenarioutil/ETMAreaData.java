package energy.lux.uiservices.scenarios.regionscenarioutil;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

public class ETMAreaData {

	private static final java.util.Map<String, JsonNode> areas = new java.util.concurrent.ConcurrentHashMap<>();
	private static final JsonMapper JSON = JsonMapper.builder().build();

	/** Start-intensiteit kWh/m² per type × periode; valt terug op de regio. */
	public static double[][] getIntensity(String area) {
		return typePeriodMatrix(area, "typical_useful_demand_for_space_heating_");
	}

	/** ETM's eigen start-aantallen per type × periode (noemer voor sloop/nieuwbouw-fracties). */
	public static double[][] getEtmDwellings(String area) {
		return typePeriodMatrix(area, "present_number_of_");
	}

	/** number_of_inhabitants, present_number_of_buildings, area_per_building_residence_equivalent,
	 *  typical_useful_demand_for_space_heating_buildings_present/_future. 0 als niet geladen. */
	public static double getTotal(String area, String key) {
		JsonNode value = area(area).path(key);
		if (value.isMissingNode() || value.isNull()) {
			throw new IllegalStateException("ETMAreaData: ETM area " + area + " has no value for " + key);
		}
		return value.asDouble();
	}

	private static double[][] typePeriodMatrix(String areaCode, String keyPrefix) {
		JsonNode area = area(areaCode);
		double[][] matrix = new double[ETMScenarioInput.NT][ETMScenarioInput.NP];
		for (int t = 0; t < ETMScenarioInput.NT; t++) {
			for (int p = 0; p < ETMScenarioInput.NP; p++) {
				matrix[t][p] = area.path(keyPrefix + ETMScenarioInput.TYPES[t] + "_" + ETMScenarioInput.PERIODS[p]).asDouble(0.0);
			}
		}
		return matrix;
	}

	private static JsonNode area(String areaCode) {
		JsonNode area = areas.get(areaCode);
		if (area == null) {
			area = fetchArea(areaCode);
			areas.put(areaCode, area);
		}
		return area;
	}

	private static JsonNode fetchArea(String areaCode) {
		try {
			HttpURLConnection connection = (HttpURLConnection) URI.create("https://engine.energytransitionmodel.com/api/v3/areas/" + areaCode).toURL().openConnection();
			connection.setRequestMethod("GET");
			connection.setConnectTimeout(5000);
			connection.setReadTimeout(15000);
			if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
				throw new IllegalStateException("ETMAreaData: ETM area " + areaCode + " returned response code " + connection.getResponseCode());
			}
			try (InputStream in = connection.getInputStream()) {
				return JSON.readTree(in);
			}
		} catch (IOException e) {
			throw new IllegalStateException("ETMAreaData: ETM area " + areaCode + " could not be fetched", e);
		}
	}
}
