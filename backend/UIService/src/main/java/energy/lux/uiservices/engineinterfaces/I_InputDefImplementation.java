package energy.lux.uiservices.engineinterfaces;

import energy.lux.uiservices.inputs.InputDefDefault;

public interface I_InputDefImplementation {
    public String getDutchDescription();
    public String getEnglishDescription();
    public InputDefDefault getInputDef();

    // The Inputs classes gather this, not getInputDef(): it is how the descriptions reach the catalog.
    public default InputDefDefault getInputDefWithDescriptions() {
        return getInputDef().withInfo(getDutchDescription(), getEnglishDescription());
    }
}
