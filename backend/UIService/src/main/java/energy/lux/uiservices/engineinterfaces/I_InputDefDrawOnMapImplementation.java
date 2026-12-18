package energy.lux.uiservices.engineinterfaces;

import energy.lux.uiservices.inputs.InputDefDrawOnMap;

public interface I_InputDefDrawOnMapImplementation {
    public String getDutchDescription();
    public String getEnglishDescription();
    public InputDefDrawOnMap getInputDefDrawOnMap();

    // The Inputs classes gather this, not getInputDefDrawOnMap(): it is how the descriptions reach the screen.
    public default InputDefDrawOnMap getInputDefDrawOnMapWithDescriptions() {
        return getInputDefDrawOnMap().withInfo(getDutchDescription(), getEnglishDescription());
    }
}
