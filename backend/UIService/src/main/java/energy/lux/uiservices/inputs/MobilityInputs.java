package energy.lux.uiservices.inputs;

import java.util.List;

public class MobilityInputs {
    protected final List<InputDef> inputObjects;

    public MobilityInputs(List<InputDef> inputObjects) {
        this.inputObjects = List.copyOf(inputObjects);
    }

    public List<InputDef> getInputObjects() {
        return this.inputObjects;
    }
}
