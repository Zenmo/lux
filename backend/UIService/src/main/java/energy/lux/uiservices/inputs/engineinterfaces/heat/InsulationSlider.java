package energy.lux.uiservices.inputs.engineinterfaces.heat;

import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.optionlists.OL_GridConnectionInsulationLabel;

import java.util.List;

public class InsulationSlider {
    // Reader
    private static double houseInsulation_pct(List<GCHouse> houses) {
        long nbNonA = houses.stream().filter(x -> x.p_insulationLabel != OL_GridConnectionInsulationLabel.A).count();
        if (nbNonA == 0) return 0;
        long improved = houses.stream().filter(x -> x.p_insulationLabel != OL_GridConnectionInsulationLabel.A
                && x.p_BuildingThermalAsset.getLossScalingFactor_fr() < 1).count();
        return 100.0 * improved / nbNonA;
    }

     // Effect
}
