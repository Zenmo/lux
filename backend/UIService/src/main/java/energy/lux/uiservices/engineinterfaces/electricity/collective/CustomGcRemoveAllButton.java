package energy.lux.uiservices.engineinterfaces.electricity.collective;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.inputs.CustomGcButtonIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDef;
import energy.lux.uiservices.inputs.InputType;

/**
 * The button that removes every solar park, wind park and battery the user drew on the map.
 */
public class CustomGcRemoveAllButton implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze knop haal je alle zonneparken, windparken en batterijen weg die je zelf op de kaart hebt gezet.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this button you remove all solar parks, wind parks and batteries that you put on the map yourself.";
    }

    @Override
    public InputDef getInputDef() {
        return new InputDef(CustomGcButtonIds.REMOVE_ALL, "Verwijder alles", "Remove all", "el_collective", InputType.BUTTON);
    }

    /**
     * What a press does: removes each drawn asset the way the remove button does, so a project that changes removing
     * only changes that button. A project changes this too by overriding this method in its own button.
     */
    public void press(EnergyModel energyModel, CustomGcRemoveButton removeButton) {
        for (GridConnection gc : CustomGcUtil.list(energyModel)) {
            removeButton.press(energyModel, gc.p_gridConnectionID);
        }
    }
}
