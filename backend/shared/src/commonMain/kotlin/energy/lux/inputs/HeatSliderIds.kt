package energy.lux.inputs

import kotlin.js.JsExport

@JsExport
object HeatSliderIds {
    //Region households
    const val REGION_HOUSEHOLD_HEAT_SAVINGS_PCT = "region_household_heat_savings_pct"
    const val REGION_HOUSEHOLD_GAS_BURNER_PCT = "region_household_gas_burner_pct"
    const val REGION_HOUSEHOLD_HEAT_PUMP_PCT = "region_household_heat_pump_pct"
    const val REGION_HOUSEHOLD_HYBRID_HEATPUMP_PCT = "region_household_hybrid_heatpump_pct"
    const val REGION_HOUSEHOLD_DISTRICT_HEATING_PCT = "region_household_district_heating_pct"
    const val REGION_HOUSEHOLD_LT_DISTRICT_HEATING_PCT = "region_household_lt_district_heating_pct"

    //Region companies
    const val REGION_COMPANY_HEAT_SAVINGS_PCT = "region_company_heat_savings_pct"
    const val REGION_COMPANY_GAS_BURNER_PCT = "region_company_gas_burner_pct"
    const val REGION_COMPANY_HEAT_PUMP_PCT = "region_company_heat_pump_pct"
    const val REGION_COMPANY_HYBRID_HEATPUMP_PCT = "region_company_hybrid_heatpump_pct"
    const val REGION_COMPANY_DISTRICT_HEATING_PCT = "region_company_district_heating_pct"
    const val REGION_COMPANY_LT_DISTRICT_HEATING_PCT = "region_company_lt_district_heating_pct"

    //Region industry
    const val REGION_INDUSTRY_HEAT_SAVINGS_PCT = "region_industry_heat_savings_pct"
    const val REGION_INDUSTRY_HYDROGEN_PCT = "region_industry_hydrogen_pct"
    const val REGION_INDUSTRY_GAS_BURNER_PCT = "region_industry_gas_burner_pct"
    const val REGION_INDUSTRY_HEAT_PUMP_PCT = "region_industry_heat_pump_pct"
    const val REGION_INDUSTRY_HYBRID_HEATPUMP_PCT = "region_industry_hybrid_heatpump_pct"
    const val REGION_INDUSTRY_DISTRICT_HEATING_PCT = "region_industry_district_heating_pct"

    //Region agriculture
    const val REGION_AGRICULTURE_HEAT_SAVINGS_PCT = "region_agriculture_heat_savings_pct"
    const val REGION_AGRICULTURE_GAS_BURNER_PCT = "region_agriculture_gas_burner_pct"
    const val REGION_AGRICULTURE_HEAT_PUMP_PCT = "region_agriculture_heat_pump_pct"
    const val REGION_AGRICULTURE_HYBRID_HEATPUMP_PCT = "region_agriculture_hybrid_heatpump_pct"
    const val REGION_AGRICULTURE_DISTRICT_HEATING_PCT = "region_agriculture_district_heating_pct"
}
