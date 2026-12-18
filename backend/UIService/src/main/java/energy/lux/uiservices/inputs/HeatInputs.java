package energy.lux.uiservices.inputs;

import java.util.List;

public class HeatInputs {
    protected final List<InputDefDefault> inputObjects;

    public HeatInputs(List<InputDefDefault> inputObjects) {
        this.inputObjects = List.copyOf(inputObjects);
    }

    public List<InputDefDefault> getInputObjects() {
        return this.inputObjects;
    }
}
