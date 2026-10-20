package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;

@lombok.Builder
public class MainInterfaceInputsFactory {
    @lombok.Builder.Default
    private final ElectricityInputsFactory electricityInputs = new ElectricityInputsFactory();
    @lombok.Builder.Default
    private final HeatInputsFactory heatInputs = new HeatInputsFactory();
    @lombok.Builder.Default
    private final MobilityInputsFactory mobilityInputs = new MobilityInputsFactory();

    public MainInterfaceInputs create(EnergyModel em) {
        return new MainInterfaceInputs(
                this.electricityInputs.create(em),
                this.heatInputs.create(em),
                this.mobilityInputs.create(em)
        );
    }
}
