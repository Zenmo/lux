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

    const val REGION_HOUSEHOLD_ROOFTOP_PV_PCT = "region_household_rooftop_pv_pct"
    const val REGION_HOUSEHOLD_ELECTRICITY_SAVINGS_PCT = "region_household_electricity_savings_pct"
    const val REGION_COMPANY_ROOFTOP_PV_PCT = "region_company_rooftop_pv_pct"
    const val REGION_COMPANY_ELECTRICITY_SAVINGS_PCT = "region_company_electricity_savings_pct"
    const val REGION_INDUSTRY_ELECTRICITY_SAVINGS_PCT = "region_industry_electricity_savings_pct"
    const val REGION_AGRICULTURE_ELECTRICITY_SAVINGS_PCT = "region_agriculture_electricity_savings_pct"
    const val REGION_SOLARFIELDS_HA = "region_solarfields_ha"
    const val REGION_WIND_SMALL_NB = "region_wind_small_nb"
    const val REGION_WIND_MEDIUM_NB = "region_wind_medium_nb"
    const val REGION_WIND_LARGE_NB = "region_wind_large_nb"
    const val REGION_GRID_BATTERIES_MWH = "region_grid_batteries_mwh"
    const val REGION_HOUSEHOLD_BATTERIES_PCT = "region_household_batteries_pct"
    const val REGION_CURTAILMENT = "region_curtailment"
    const val REGION_EMS = "region_ems"
}
