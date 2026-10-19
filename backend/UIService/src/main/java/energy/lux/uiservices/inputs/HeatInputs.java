package energy.lux.uiservices.inputs;

import java.util.List;

public class HeatInputs {
    protected final List<InputDef> inputObjects;

    public HeatInputs(List<InputDef> inputObjects) {
        this.inputObjects = List.copyOf(inputObjects);
    }

    public List<InputDef> getInputObjects() {
        return this.inputObjects;
    }
}
