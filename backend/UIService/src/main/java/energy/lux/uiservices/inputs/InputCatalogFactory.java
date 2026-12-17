package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.uiservices.ProjectSettings;
import energy.lux.uiservices.scenarios.ScenarioManager;
import energy.lux.uiservices.scenarios.ScenarioManagerFactory;
import energy.lux.uplux.UserScenarioRepository;

@lombok.Builder
public class InputCatalogFactory {

    @FunctionalInterface
    public interface CatalogConstructor {
        InputCatalog create(ProjectSettings project, ScenarioManager scenarios, MainInterfaceInputs mainInterface, CompanyInputs company,
                            CustomGcInputs customGc);
    }

    @lombok.NonNull
    private final ProjectSettings project;
    private final UserScenarioRepository userScenarioRepository;
    @lombok.Builder.Default
    private final CatalogConstructor catalog = InputCatalog::new;
    @lombok.Builder.Default
    private final MainInterfaceInputsFactory mainInterfaceInputs = MainInterfaceInputsFactory.builder().build();
    @lombok.Builder.Default
    private final ScenarioManagerFactory scenarios = new ScenarioManagerFactory();
    @lombok.Builder.Default
    private final CompanyInputsFactory companyInputs = new CompanyInputsFactory();
    @lombok.Builder.Default
    private final CustomGcInputsFactory customGcInputs = new CustomGcInputsFactory();

    public InputCatalog createInputCatalog(EnergyModel em) {
        return this.catalog.create(
                this.project,
                this.scenarios.create(em, this.project, this.userScenarioRepository),
                this.mainInterfaceInputs.create(em),
                this.companyInputs.create(),
                this.customGcInputs.create()
        );
    }
}
