package energy.lux.inputs

import kotlin.js.JsExport

@JsExport
object MobilitySliderIds {
    //Region households
    const val REGION_HOUSEHOLD_MOBILITY_SAVINGS_PCT = "region_household_mobility_savings_pct"
    const val REGION_HOUSEHOLD_CARS_ELECTRIC_PCT = "region_household_cars_electric_pct"
    const val REGION_HOUSEHOLD_CARS_FOSSIL_PCT = "region_household_cars_fossil_pct"

    //Region companies
    const val REGION_COMPANY_MOBILITY_SAVINGS_PCT = "region_company_mobility_savings_pct"
    const val REGION_COMPANY_VEHICLES_ELECTRIC_PCT = "region_company_vehicles_electric_pct"
    const val REGION_COMPANY_VEHICLES_HYDROGEN_PCT = "region_company_vehicles_hydrogen_pct"
    const val REGION_COMPANY_VEHICLES_FOSSIL_PCT = "region_company_vehicles_fossil_pct"
}
