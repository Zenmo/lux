package energy.lux.inputs

import kotlin.js.JsExport

/** Slider ids `ElectricityInputs` (backend/UIService) defines, shared so `inputTabs` overrides (issue #225)
 *  can reference them instead of repeating raw strings. */
@JsExport
object ElectricitySliderIds {
    const val LARGE_SCALE_PV_HA = "large_scale_pv_ha"
    const val LARGE_SCALE_WIND_MW = "large_scale_wind_mw"
    const val GRID_BATTERIES_MWH = "grid_batteries_mwh"
    const val GRID_CURTAILMENT = "grid_curtailment"

    const val HOUSEHOLD_ROOFTOP_PV_PCT = "household_rooftop_pv_pct"
    const val HOUSEHOLD_BATTERIES_PCT = "household_batteries_pct"
    const val HOUSEHOLD_ELECTRIC_COOKING_PCT = "household_electric_cooking_pct"
    const val HOUSEHOLD_CURTAILMENT = "household_curtailment"
    const val HOUSEHOLD_DEMAND_INCREASE_PCT = "household_demand_increase_pct"

    const val COMPANY_ROOFTOP_PV_PCT = "company_rooftop_pv_pct"
    const val COMPANY_DEMAND_REDUCTION_PCT = "company_demand_reduction_pct"
    const val COMPANY_CURTAILMENT = "company_curtailment"
}
