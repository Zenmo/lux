package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.uiservices.ProjectSettings;
import energy.lux.uiservices.scenarios.ScenarioManager;
import energy.lux.uplux.UserScenarioRepository;
import java.util.function.Function;
import java.util.function.Supplier;

@lombok.Builder
public class InputCatalogFactory {

    @FunctionalInterface
    public interface CatalogConstructor {
        InputCatalog create(ProjectSettings project, ScenarioManager scenarios, MainInterfaceInputs mainInterface, CompanyInputs company);
    }

    @FunctionalInterface
    public interface ScenarioManagerConstructor {
        ScenarioManager create(EnergyModel em, ProjectSettings project, UserScenarioRepository userScenarioRepository);
    }

    @lombok.NonNull
    private final ProjectSettings project;
    private final UserScenarioRepository userScenarioRepository;
    @lombok.Builder.Default
    private final CatalogConstructor catalog = InputCatalog::new;
    @lombok.Builder.Default
    private final Function<EnergyModel, MainInterfaceInputs> mainInterfaceInputs = MainInterfaceInputs::new;
    @lombok.Builder.Default
    private final ScenarioManagerConstructor scenarios = ScenarioManager::new;
    @lombok.Builder.Default
    private final Supplier<CompanyInputs> companyInputs = CompanyInputs::new;

    public InputCatalog createInputCatalog(EnergyModel em) {
        return this.catalog.create(
                this.project,
                this.scenarios.create(em, this.project, this.userScenarioRepository),
                this.mainInterfaceInputs.apply(em),
                this.companyInputs.get()
        );
    }
}
