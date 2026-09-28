package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import java.util.ArrayList;
import java.util.List;

public final class MainInterfaceInputs {
    private final ElectricityInputs electricity;
    private final HeatInputs heat;
    private final MobilityInputs mobility;
    private final List<InputDef> inputObjects;

    MainInterfaceInputs(EnergyModel em) {
        this.electricity = new ElectricityInputs(em);
        this.heat = new HeatInputs(em);
        this.mobility = new MobilityInputs(em);
        List<InputDef> all = new ArrayList<>();
        all.addAll(this.electricity.getInputObjects());
        all.addAll(this.heat.getInputObjects());
        all.addAll(this.mobility.getInputObjects());
        this.inputObjects = List.copyOf(all);
    }

    public List<InputDef> getInputObjects() {
        return this.inputObjects;
    }

    public ElectricityInputs electricity() {
        return this.electricity;
    }

    public HeatInputs heat() {
        return this.heat;
    }

    public MobilityInputs mobility() {
        return this.mobility;
    }
}
