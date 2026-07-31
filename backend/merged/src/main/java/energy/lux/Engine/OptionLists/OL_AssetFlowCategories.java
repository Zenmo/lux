package energy.lux.Engine.OptionLists;

import energy.lux.Engine.J_AssetFlowsAccumulatorMap;
import energy.lux.Engine.DataStructures.J_ValueMap;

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
    // APPENDED at indices 20-21 by zero_engine@6b95330 (PR #309, Ate, 2026-07-06) — Zero_engine.alpx
    // OptionList 'OL_AssetFlowCategories' gains exactly these two Options at the END of the list.
    // Ordinals 0-19 are unmoved (see the PR's literal-by-literal table); appending is the safe enum edit
    // under the frozen-physics floor. J_AssetFlowsAccumulatorMap sizes its backing array as
    // OL_AssetFlowCategories.values().length and J_ValueMap as enumClass.getEnumConstants().length, so both
    // grow automatically; activeAssetFlows is an EnumSet, whose iteration order is ordinal order.
    hydrogenForTransport_kW,
    petroleumFuelForTransport_kW
}
