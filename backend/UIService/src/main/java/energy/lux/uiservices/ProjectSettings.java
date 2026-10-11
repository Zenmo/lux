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

		//Selected map overlays
		@lombok.Builder.Default
		List<String> active_map_overlay_types = List.of("DEFAULT", "ELECTRICITY_CONSUMPTION", "PV_PRODUCTION", "GRID_NEIGHBOURS", "CONGESTION");

		//Custom project scenarios
		@lombok.Builder.Default
		List<I_Scenario> projectScenarios = new ArrayList<>();

		/**
		 * Hand-written accessor. Lombok's fluent getter for this field is invisible to kotlinc because
		 * it is generated in the same module, so the Kotlin mapper
		 * ({@code energy.lux.mapper.CatalogMapper}) reads it through this.
		 */
		public List<String> mapOverlayTypes() {
				return active_map_overlay_types;
		}
}
