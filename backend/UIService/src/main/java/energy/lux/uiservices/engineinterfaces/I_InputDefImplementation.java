package energy.lux.uiservices.engineinterfaces;

import energy.lux.uiservices.inputs.InputDef;

public interface I_InputDefImplementation {
    public String getDutchDescription();
    public String getEnglishDescription();
    public InputDef getInputDef();

    // The Inputs classes gather this, not getInputDef(): it is how the descriptions reach the catalog.
    public default InputDef getInputDefWithDescriptions() {
        return getInputDef().withInfo(getDutchDescription(), getEnglishDescription());
    }
}
