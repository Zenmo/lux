package energy.lux.uiservices.charts;

import energy.lux.dto.AssetFlowCategory;
import energy.lux.dto.EnergyCarrier;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyCarriers;

/**
 * The engine's carriers and devices as the shared types name them. A new value in the engine stops the build
 * here until it is given its shared name.
 */
public final class ResultsEnums {
    private ResultsEnums() {
    }

    public static EnergyCarrier carrierOf(OL_EnergyCarriers carrier) {
        return switch (carrier) {
            case ELECTRICITY -> EnergyCarrier.ELECTRICITY;
            case HEAT -> EnergyCarrier.HEAT;
            case METHANE -> EnergyCarrier.METHANE;
            case HYDROGEN -> EnergyCarrier.HYDROGEN;
            case PETROLEUM_FUEL -> EnergyCarrier.PETROLEUM_FUEL;
            case IRON_POWDER -> EnergyCarrier.IRON_POWDER;
        };
    }

    public static OL_EnergyCarriers engineCarrierOf(EnergyCarrier carrier) {
        return switch (carrier) {
            case ELECTRICITY -> OL_EnergyCarriers.ELECTRICITY;
            case HEAT -> OL_EnergyCarriers.HEAT;
            case METHANE -> OL_EnergyCarriers.METHANE;
            case HYDROGEN -> OL_EnergyCarriers.HYDROGEN;
            case PETROLEUM_FUEL -> OL_EnergyCarriers.PETROLEUM_FUEL;
            case IRON_POWDER -> OL_EnergyCarriers.IRON_POWDER;
        };
    }

    public static AssetFlowCategory deviceOf(OL_AssetFlowCategories category) {
        return switch (category) {
            case fixedConsumptionElectric_kW -> AssetFlowCategory.fixedConsumptionElectric_kW;
            case heatPumpElectricityConsumption_kW -> AssetFlowCategory.heatPumpElectricityConsumption_kW;
            case airConditionersElectricPower_kW -> AssetFlowCategory.airConditionersElectricPower_kW;
            case evChargingPower_kW -> AssetFlowCategory.evChargingPower_kW;
            case V2GPower_kW -> AssetFlowCategory.V2GPower_kW;
            case batteriesChargingPower_kW -> AssetFlowCategory.batteriesChargingPower_kW;
            case batteriesDischargingPower_kW -> AssetFlowCategory.batteriesDischargingPower_kW;
            case electrolyserElectricityConsumption_kW -> AssetFlowCategory.electrolyserElectricityConsumption_kW;
            case electricHobConsumption_kW -> AssetFlowCategory.electricHobConsumption_kW;
            case districtHeatDelivery_kW -> AssetFlowCategory.districtHeatDelivery_kW;
            case pvProductionElectric_kW -> AssetFlowCategory.pvProductionElectric_kW;
            case windProductionElectric_kW -> AssetFlowCategory.windProductionElectric_kW;
            case ptProductionHeat_kW -> AssetFlowCategory.ptProductionHeat_kW;
            case CHPProductionElectric_kW -> AssetFlowCategory.CHPProductionElectric_kW;
            case hotWaterConsumption_kW -> AssetFlowCategory.hotWaterConsumption_kW;
            case spaceHeating_kW -> AssetFlowCategory.spaceHeating_kW;
            case electricHeaterElectricityConsumption_kW -> AssetFlowCategory.electricHeaterElectricityConsumption_kW;
            case dieselGeneratorProductionElectric_kW -> AssetFlowCategory.dieselGeneratorProductionElectric_kW;
            case methaneGeneratorProductionElectric_kW -> AssetFlowCategory.methaneGeneratorProductionElectric_kW;
            case hydrogenFuelCellProductionElectric_kW -> AssetFlowCategory.hydrogenFuelCellProductionElectric_kW;
            case hydrogenForTransport_kW -> AssetFlowCategory.hydrogenForTransport_kW;
            case petroleumFuelForTransport_kW -> AssetFlowCategory.petroleumFuelForTransport_kW;
            case baseloadHouseholds_kW -> AssetFlowCategory.baseloadHouseholds_kW;
            case baseloadIndustry_kW -> AssetFlowCategory.baseloadIndustry_kW;
            case baseloadAgriculture_kW -> AssetFlowCategory.baseloadAgriculture_kW;
            case baseloadUtility_kW -> AssetFlowCategory.baseloadUtility_kW;
            case baseloadICT_kW -> AssetFlowCategory.baseloadICT_kW;
            case coolingHouseholds_kW -> AssetFlowCategory.coolingHouseholds_kW;
            case coolingUtility_kW -> AssetFlowCategory.coolingUtility_kW;
            case heatIntoATES_kW -> AssetFlowCategory.heatIntoATES_kW;
            case heatOutOfATES_kW -> AssetFlowCategory.heatOutOfATES_kW;
        };
    }
}
