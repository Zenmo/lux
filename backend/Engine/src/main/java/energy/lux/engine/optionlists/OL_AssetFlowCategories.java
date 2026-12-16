package energy.lux.engine.optionlists;

/**
 * Generated from Zero_engine.alpx OptionList 'OL_AssetFlowCategories'. Literal order preserved.
 */
public enum OL_AssetFlowCategories {
    fixedConsumptionElectric_kW,
    heatPumpElectricityConsumption_kW,
    airConditionersElectricPower_kW,
    evChargingPower_kW,
    V2GPower_kW,
    batteriesChargingPower_kW,
    batteriesDischargingPower_kW,
    electrolyserElectricityConsumption_kW,
    electricHobConsumption_kW,
    districtHeatDelivery_kW,
    pvProductionElectric_kW,
    windProductionElectric_kW,
    ptProductionHeat_kW,
    CHPProductionElectric_kW,
    hotWaterConsumption_kW,
    spaceHeating_kW,
    electricHeaterElectricityConsumption_kW,
    dieselGeneratorProductionElectric_kW,
    methaneGeneratorProductionElectric_kW,
    hydrogenFuelCellProductionElectric_kW,
    hydrogenForTransport_kW,
    petroleumFuelForTransport_kW,
    // Electricity base load per sector, for region models (zero_engine ca8b71b, AnyLogic Drechtsteden_RES).
    // A neighbourhood's sector demand assets carry these instead of fixedConsumptionElectric_kW.
    baseloadHouseholds_kW,
    baseloadIndustry_kW,
    baseloadAgriculture_kW,
    baseloadUtility_kW,
    baseloadICT_kW,
    // Electricity for cooling of households and services (utility), split off their base load in region models.
    coolingHouseholds_kW,
    coolingUtility_kW,
    heatIntoATES_kW,
    heatOutOfATES_kW;

    /**
     * Every category that is electricity base load: the general one plus the sector ones. Code that means
     * "the base load" (the electricity savings slider, for instance) should test against this set rather than
     * against {@link #fixedConsumptionElectric_kW} alone.
     */
    public static final java.util.Set<OL_AssetFlowCategories> ELECTRIC_BASELOAD = java.util.Collections.unmodifiableSet(
            java.util.EnumSet.of(fixedConsumptionElectric_kW, baseloadHouseholds_kW, baseloadIndustry_kW,
                    baseloadAgriculture_kW, baseloadUtility_kW, baseloadICT_kW));
}
