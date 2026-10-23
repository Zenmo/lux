package energy.lux.uiservices.results;

import energy.lux.engine.*;
import energy.lux.engine.datastructures.*;
import energy.lux.engine.optionlists.*;

/**
 * What is left of the old results output: the carrier order of the cost charts.
 */
public final class RapidRunSerializer {

    /** c_defaultOrderEC (UI_Results) — de vaste dragervolgorde van de EC-comboboxen. */
    public static final OL_EnergyCarriers[] EC_ORDER = {OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.METHANE,
            OL_EnergyCarriers.PETROLEUM_FUEL, OL_EnergyCarriers.HEAT,
            OL_EnergyCarriers.HYDROGEN, OL_EnergyCarriers.IRON_POWDER};
}
