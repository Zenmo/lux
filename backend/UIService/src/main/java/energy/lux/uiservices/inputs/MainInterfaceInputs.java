package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import java.util.ArrayList;
import java.util.List;

public class MainInterfaceInputs {
    private final ElectricityInputs electricity;
    private final HeatInputs heat;
    private final MobilityInputs mobility;
    private List<InputDef> inputObjects;

    public MainInterfaceInputs() {
        this.electricity = new ElectricityInputs();
        this.heat = new HeatInputs();
        this.mobility = new MobilityInputs();
    }

    public void initialize(EnergyModel em) {
        this.electricity.initialize(em);
        this.heat.initialize(em);
        this.mobility.initialize(em);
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
