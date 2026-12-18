package energy.lux.uiservices.inputs;

import java.util.List;

public class ElectricityInputs {
    protected final List<InputDefDefault> inputObjects;
    /// The buttons and settings of the solar parks, wind parks and batteries a user draws on the map. They stay out of
    /// the input list, which is read over the whole area: a setting acts on one drawn asset, and a button holds no value.
    protected final CustomGcInputs customGc;

    public ElectricityInputs(List<InputDefDefault> inputObjects, CustomGcInputs customGc) {
        this.inputObjects = List.copyOf(inputObjects);
        this.customGc = customGc;
    }

    public List<InputDefDefault> getInputObjects() {
        return this.inputObjects;
    }

    public CustomGcInputs customGc() {
        return this.customGc;
    }
}
