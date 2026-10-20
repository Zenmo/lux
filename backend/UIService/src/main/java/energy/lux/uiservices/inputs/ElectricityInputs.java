package energy.lux.uiservices.inputs;

import java.util.List;

public class ElectricityInputs {
    protected final List<InputDef> inputObjects;

    public ElectricityInputs(List<InputDef> inputObjects) {
        this.inputObjects = List.copyOf(inputObjects);
    }

    public List<InputDef> getInputObjects() {
        return this.inputObjects;
    }
}
