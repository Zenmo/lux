package energy.lux.uiservices.engineinterfaces.electricity.collective;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.inputs.CustomGcButtonIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;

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
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                CustomGcButtonIds.REMOVE_ALL,
                "Verwijder alles",
                "Remove all",
                "el_collective",
                InputType.BUTTON,
                (m, v, gcs) -> removeAll(m, gcs)
        );
    }

    public static void removeAll(EnergyModel energyModel, List<GridConnection> drawnAssets) {
        for (GridConnection gc : drawnAssets) {
            CustomGcRemoveButton.remove(energyModel, gc.p_gridConnectionID);
        }
    }
}
