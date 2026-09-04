package energy.lux.uiservices.inputs.engineinterfaces.heat;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.uiservices.catalog.SliderEffects;

import java.util.ArrayList;
import java.util.List;

public class HeatingSystemsSliders {
    // Reader
    private static double houseHeatingType_pct(List<GCHouse> houses, OL_GridConnectionHeatingType type) {
        int totalHeating = 0, ofType = 0;
        for (GCHouse h : houses) {
            if (h.v_isActive && h.f_getCurrentHeatingType() != OL_GridConnectionHeatingType.NONE) {
                totalHeating++;
                if (h.f_getCurrentHeatingType() == type) ofType++;
            }
        }
        return totalHeating == 0 ? 0 : 100.0 * ofType / totalHeating;
    }
    private static double companyHeatingTypePct(List<GCUtility> companies, OL_GridConnectionHeatingType type) {
        int totalHeating = 0, ofType = 0;
        for (GCUtility c : companies) {
            if (c.v_isActive && c.f_getCurrentHeatingType() != OL_GridConnectionHeatingType.NONE) {
                totalHeating++;
                if (c.f_getCurrentHeatingType() == type) ofType++;
            }
        }
        return totalHeating == 0 ? 0 : 100.0 * ofType / totalHeating;
    }

    // Effect
    private static void setHeatingClamped(EnergyModel em, List<? extends GridConnection> gcList, List<GridConnection> ordered, OL_GridConnectionHeatingType type, double pct) {
        // De interface kent het bereik hierboven en laat de knop er niet voorbij, maar een verzoek kan ook uit
        // een oud tabblad of met de hand komen. Klemmen in DEZE laag houdt SliderEffects verbatim en zorgt dat
        // een onbereikbaar percentage het dichtstbijzijnde bereikbare doet in plaats van de server op te blazen.
        double[] range = heatingTypeRange(gcList, type);
        SliderEffects.setHeatingSystems(em, new ArrayList<GridConnection>(gcList), ordered, type, Math.min(range[1], Math.max(range[0], pct)));
    }


}
