package energy.lux.inputs

import kotlin.js.JsExport

@JsExport
object MobilitySliderIds {
    //Households
    const val HOUSEHOLD_PRIVATE_EV_PCT = "household_private_ev_pct"
    const val HOUSEHOLD_PRIVATE_CHARGING_STRATEGY = "household_private_charging_strategy"
    const val HOUSEHOLD_EVS_V2G_PCT = "household_evs_v2g_pct"
    const val HOUSEHOLD_V2G_PRIVATE_ACTIVE = "household_v2g_private_active"
    const val HOUSEHOLD_NR_OF_PUBLIC_CHARGERS = "household_nr_of_public_chargers"
    const val HOUSEHOLD_PUBLIC_CHARGING_STRATEGY = "household_public_charging_strategy"
    const val HOUSEHOLD_CHARGERS_V1G_PCT = "household_chargers_v1g_pct"
    const val HOUSEHOLD_CHARGERS_V2G_PCT = "household_chargers_v2g_pct"
    const val HOUSEHOLD_V2G_CHARGERS_ACTIVE = "household_v2g_chargers_active"

    //Companies
    const val COMPANY_CARS_ELECTRIC_PCT = "company_cars_electric_pct"
    const val COMPANY_CARS_HYDROGEN_PCT = "company_cars_hydrogen_pct"
    const val COMPANY_CARS_PETROLEUM_PCT = "company_cars_petroleum_pct"
    const val COMPANY_VANS_ELECTRIC_PCT = "company_vans_electric_pct"
    const val COMPANY_VANS_PETROLEUM_PCT = "company_vans_petroleum_pct"
    const val COMPANY_TRUCKS_ELECTRIC_PCT = "company_trucks_electric_pct"
    const val COMPANY_TRUCKS_HYDROGEN_PCT = "company_trucks_hydrogen_pct"
    const val COMPANY_TRUCKS_PETROLEUM_PCT = "company_trucks_petroleum_pct"
    const val COMPANY_MOBILITY_DEMAND_REDUCTION_PCT = "company_mobility_demand_reduction_pct"
    const val COMPANY_SPREAD_CHARGING = "company_spread_charging"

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
