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

		//ETM scenarios size home batteries (kWh and kW per battery) as the ETM does, instead of the AVGC defaults
		boolean household_battery_size_from_etm;

		//Custom project scenarios
		@lombok.Builder.Default
		List<I_Scenario> projectScenarios = new ArrayList<>();
}
