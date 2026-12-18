package energy.lux.uiservices.inputs;

import java.util.List;

public class MobilityInputs {
    protected final List<InputDefDefault> inputObjects;

    public MobilityInputs(List<InputDefDefault> inputObjects) {
        this.inputObjects = List.copyOf(inputObjects);
    }

    public List<InputDefDefault> getInputObjects() {
        return this.inputObjects;
    }
}
