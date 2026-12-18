package energy.lux.uiservices.engineinterfaces.electricity.collective;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EA;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.gridconnections.GCGridBattery;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.inputs.CustomGcButtonIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.ArrayList;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

/**
 * The button that removes one solar park, wind park or battery the user drew: the one they pick on the map.
 */
public class CustomGcRemoveButton implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze knop haal je een zonnepark, windpark of batterij weg die je zelf op de kaart hebt gezet. "
                + "Kies daarna op de kaart welke.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this button you remove a solar park, wind park or battery that you put on the map yourself. "
                + "Then pick which one on the map.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                CustomGcButtonIds.REMOVE,
                "Verwijderen",
                "Remove",
                "el_collective",
                InputType.BUTTON,
                (m, v, gcs) -> remove(m, getSingle(gcs).p_gridConnectionID)
        );
    }

    /** @return false when no drawn asset has this id */
    public static boolean remove(EnergyModel energyModel, String gcId) {
        GridConnection gc = CustomGcUtil.find(energyModel, gcId);
        if (gc == null) return false;

        gc.f_setActive(false, energyModel.p_timeParameters, energyModel.p_timeVariables);

        for (J_EA ea : new ArrayList<>(gc.c_energyAssets)) {
            ea.removeEnergyAsset();
        }

        for (GIS_Object obj : new ArrayList<>(gc.c_connectedGISObjects)) {
            obj.c_containedGridConnections.remove(gc);
            energyModel.remove_pop_GIS_Objects(obj);
        }
        gc.c_connectedGISObjects.clear();

        energyModel.c_pausedGridConnections.remove(gc);
        energyModel.c_gridConnections.remove(gc);
        if (gc instanceof GCEnergyProduction production) {
            energyModel.remove_EnergyProductionSites(production);
        } else if (gc instanceof GCGridBattery gridBattery) {
            energyModel.remove_GridBatteries(gridBattery);
        }
        return true;
    }
}
