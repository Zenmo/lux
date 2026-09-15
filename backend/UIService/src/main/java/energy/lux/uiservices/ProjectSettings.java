package energy.lux.uiservices;

import java.util.ArrayList;
import java.util.List;

import energy.lux.loader.LoaderProjectSettings;
import energy.lux.uiservices.scenarios.I_Scenario;

/**
 * Class that holds all project specific ui settings (+ inherited loader settings). Mandatory to build for each project.
 */
@lombok.experimental.SuperBuilder(toBuilder = true)
@lombok.Getter
@lombok.experimental.FieldDefaults(makeFinal = true, level = lombok.AccessLevel.PRIVATE)
@lombok.experimental.Accessors(fluent = true)
public class ProjectSettings extends LoaderProjectSettings {

		//Map centre starting coordinates
		Double map_centre_latitude;
		Double map_centre_longitude;
		Double map_scale;

		//Selected charts
		@lombok.Builder.Default
		List<String> results_ui_selected_chart_types_energy = List.of("PROFILES", "BAR_TOTALS", "LOAD_DURATION_CURVES", "SANKEY");
		@lombok.Builder.Default
		List<String> results_ui_selected_chart_types_economic = List.of("ENERGY_COSTS", "CONNECTION_COSTS", "CAPEX_AND_OPEX", "TOTAL_COSTS");
		@lombok.Builder.Default
		List<String> results_ui_selected_chart_types_sustainability = List.of("CO2");

		//Selected map overlays
		@lombok.Builder.Default
		List<String> active_map_overlay_types = List.of("DEFAULT", "ELECTRICITY_CONSUMPTION", "PV_PRODUCTION", "GRID_NEIGHBOURS", "CONGESTION");

		//Custom project scenarios
		@lombok.Builder.Default
		List<I_Scenario> projectScenarios = new ArrayList<>();

		/**
		 * Hand-written accessors for the UI settings lists. Lombok's fluent getters for these fields
		 * are invisible to kotlinc because they are generated in the same module, so the Kotlin mapper
		 * ({@code energy.lux.mapper.CatalogMapper}) reads them through these.
		 */
		public List<String> uiChartTypesEnergy() {
				return results_ui_selected_chart_types_energy;
		}

		public List<String> uiChartTypesEconomic() {
				return results_ui_selected_chart_types_economic;
		}

		public List<String> uiChartTypesSustainability() {
				return results_ui_selected_chart_types_sustainability;
		}

		public List<String> mapOverlayTypes() {
				return active_map_overlay_types;
		}
}
