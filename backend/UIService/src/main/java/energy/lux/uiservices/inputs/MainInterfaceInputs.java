package energy.lux.uiservices.inputs;

import java.util.ArrayList;
import java.util.List;

public class MainInterfaceInputs {
    protected final ElectricityInputs electricity;
    protected final HeatInputs heat;
    protected final MobilityInputs mobility;
    protected final List<InputDefDefault> inputObjects;

    public MainInterfaceInputs(ElectricityInputs electricity, HeatInputs heat, MobilityInputs mobility) {
        this.electricity = electricity;
        this.heat = heat;
        this.mobility = mobility;
        List<InputDefDefault> all = new ArrayList<>();
        all.addAll(electricity.getInputObjects());
        all.addAll(heat.getInputObjects());
        all.addAll(mobility.getInputObjects());
        this.inputObjects = List.copyOf(all);
    }

    public List<InputDefDefault> getInputObjects() {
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
