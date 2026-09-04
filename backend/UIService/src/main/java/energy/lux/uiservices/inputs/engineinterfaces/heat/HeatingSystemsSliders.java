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
    // TODO: Cleanup of this class
    // Reader
    private static double heatingType_pct(List<? extends GridConnection> gcs, OL_GridConnectionHeatingType type) {
        int totalHeating = 0, ofType = 0;
        for (GridConnection gc : gcs) {
            if (gc.v_isActive && gc.f_getCurrentHeatingType() != OL_GridConnectionHeatingType.NONE) {
                totalHeating++;
                if (gc.f_getCurrentHeatingType() == type) ofType++;
            }
        }
        return totalHeating == 0 ? 0 : 100.0 * ofType / totalHeating;
    }

    // Range Reader
    static double[] heatingTypeRange(List<? extends GridConnection> gcList, OL_GridConnectionHeatingType type) {
        // Het BEREIK dat f_setHeatingSystems voor dit type kan halen, uit dezelfde tellingen die de bron zelf
        // maakt (SliderEffects.setHeatingSystems r.492-505). Twee dingen zitten wel in de NOEMER maar kunnen
        // nooit omgezet worden, en die maken 0..100 tot een leugen:
        //   - SPOOK-installaties (f_getHeatingTypeIsGhost) tellen mee als warmte-installatie maar staan in geen
        //     enkele pool, dus ze kunnen niet naar een ander type en niet weg van hun eigen type;
        //   - CUSTOM wordt geteld maar krijgt in de bron helemaal geen pool - f_addHeatAsset kan het niet bouwen.
        // Vraag je meer dan bereikbaar is, dan gooit de bron "No more GC left to change into raised slider type!"
        // en bij verlagen onder het spook-aantal loopt hij op een null. Dit bereik is precies de rand daarvoor.
        int total = 0, ownAll = 0, ownGhost = 0, othersConvertible = 0;
        for (GridConnection gc : gcList) {
            if (!gc.v_isActive || gc.f_getCurrentHeatingType() == OL_GridConnectionHeatingType.NONE) continue;
            total++;
            OL_GridConnectionHeatingType heating = gc.f_getCurrentHeatingType();
            boolean ghost = gc.f_getHeatingTypeIsGhost();
            if (heating == type) { ownAll++; if (ghost) ownGhost++; }
            else if (!ghost && heating != OL_GridConnectionHeatingType.CUSTOM) othersConvertible++;
        }
        if (total == 0) return new double[] {0, 0};
        return new double[] {reachablePct(ownGhost, total, true), reachablePct(ownAll + othersConvertible, total, false)};
    }

    // Effect
    private static void setHeatingClamped(EnergyModel em, List<? extends GridConnection> gcList, List<GridConnection> ordered, OL_GridConnectionHeatingType type, double pct) {
        // De interface kent het bereik hierboven en laat de knop er niet voorbij, maar een verzoek kan ook uit
        // een oud tabblad of met de hand komen. Klemmen in DEZE laag houdt SliderEffects verbatim en zorgt dat
        // een onbereikbaar percentage het dichtstbijzijnde bereikbare doet in plaats van de server op te blazen.
        double[] range = heatingTypeRange(gcList, type);
        SliderEffects.setHeatingSystems(em, new ArrayList<GridConnection>(gcList), ordered, type, Math.min(range[1], Math.max(range[0], pct)));
    }

    private static double reachablePct(int count, int total, boolean floorSide) {
        // De bron rekent het doel om met roundToInt(total * pct / 100), dus het grootste TOONBARE percentage is
        // het grootste hele getal waarvan dat doel nog binnen `count` valt (en omgekeerd voor de ondergrens).
        for (int pct = 0; pct <= 100; pct++) {
            int goal = (int) Math.floor(total * (floorSide ? pct : 100 - pct) / 100.0 + 0.5);
            if (floorSide ? goal >= count : goal <= count) return floorSide ? pct : 100 - pct;
        }
        return floorSide ? 0 : 100;
    }
}
