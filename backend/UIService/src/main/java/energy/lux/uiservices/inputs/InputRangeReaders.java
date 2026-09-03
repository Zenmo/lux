package energy.lux.uiservices.inputs;

import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;

import java.util.List;

public class InputRangeReaders {


    /** Active utility GCs (headless stand-in for uI_Tabs.f_getActiveSliderGridConnections_utilities). */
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

}
