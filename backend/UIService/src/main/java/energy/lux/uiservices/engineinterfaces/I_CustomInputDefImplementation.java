package energy.lux.uiservices.engineinterfaces;

import energy.lux.uiservices.inputs.CustomInputDef;

public interface I_CustomInputDefImplementation {
    public String getDutchDescription();
    public String getEnglishDescription();
    public CustomInputDef getCustomInputDef();

    // The Inputs classes gather this, not getCustomInputDef(): it is how the descriptions reach the screen.
    public default CustomInputDef getCustomInputDefWithDescriptions() {
        return getCustomInputDef().withInfo(getDutchDescription(), getEnglishDescription());
    }
}
