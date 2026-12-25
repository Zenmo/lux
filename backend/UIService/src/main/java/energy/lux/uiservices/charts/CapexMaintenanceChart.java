package energy.lux.uiservices.charts;

import energy.lux.dto.CapexMaintenance;
import energy.lux.dto.CapexMaintenanceAsset;
import energy.lux.dto.CapexMaintenanceAssetType;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.AverageGCEconomicData;
import energy.lux.engine.dataclasses.RapidRunData;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import java.util.ArrayList;
import java.util.List;

/**
 * The numbers of the CAPEX and maintenance chart: what each energy asset type costs to buy and to keep running, in the
 * scenario and, where there is one, in the current situation. The shared type adds up the asset types that are
 * ticked and works out the costs of each year. Worked out on every request, nothing is kept.
 */
public final class CapexMaintenanceChart {

    private CapexMaintenanceChart() {
    }

    /**
     * What one asset type costs: to buy, and per year to keep running.
     */
    private record AssetCosts(double count, double capacity_kW, double storageCapacity_kWh, double lifetime_yr, double investment_eur, double maintenance_eurpyr) {
    }

    /**
     * The chart of a scope with year results of its own: the area, a connection or a group of connections.
     *
     * @param currentSituation what to compare with, or null when there is nothing to compare with
     */
    public static CapexMaintenance of(
            EnergyModel energyModel,
            RapidRunData scenario,
            RapidRunData currentSituation
    ) {
        List<CapexMaintenanceAsset> assets = new ArrayList<>();
        boolean compared = currentSituation != null;
        for (CapexMaintenanceAssetType asset : CapexMaintenanceAssetType.values()) {
            // An asset type that only one of the two has is listed too, so the comparison is complete.
            AssetCosts costs = costsOf(energyModel, scenario, asset);
            AssetCosts currentCosts = compared ? costsOf(energyModel, currentSituation, asset) : null;
            if (costs == null && currentCosts == null) {
                continue;
            }
            if (costs == null) {
                costs = new AssetCosts(0.0, 0.0, 0.0, currentCosts.lifetime_yr(), 0.0, 0.0);
            }
            OL_EnergyAssetType assetType = engineTypeOf(asset);
            AverageGCEconomicData economicData = energyModel.averageGCData.economicAverageGC();
            // An asset type the current situation does not have costs nothing there.
            assets.add(new CapexMaintenanceAsset(asset, ChartUtil.finiteOrNull(costs.count()), ChartUtil.finiteOrNull(costs.lifetime_yr()), costs.investment_eur(), costs.maintenance_eurpyr(), compared ? (currentCosts == null ? 0.0 : currentCosts.investment_eur()) : null, compared ? (currentCosts == null ? 0.0 : currentCosts.maintenance_eurpyr()) : null, ChartUtil.finiteOrNull(costs.capacity_kW()), ChartUtil.finiteOrNull(economicData.getAverageAssetBaseCAPEX_eur(assetType)), ChartUtil.finiteOrNull(economicData.getAverageAssetSizeDependentCAPEX_eurpkW(assetType)), ChartUtil.finiteOrNull(economicData.getAverageAssetBaseMaintenance_eurpyr(assetType)), ChartUtil.finiteOrNull(economicData.getAverageAssetSizeDependentMaintenance_eurpkWpyr(assetType)), ChartUtil.finiteOrNull(costs.storageCapacity_kWh()), ChartUtil.finiteOrNull(economicData.getAverageAssetStorageDependentCAPEX_eurpkWh(assetType)), ChartUtil.finiteOrNull(economicData.getAverageAssetStorageDependentMaintenance_eurpkWhpyr(assetType))));
        }
        return new CapexMaintenance(assets.toArray(new CapexMaintenanceAsset[0]), energyModel.averageGCData.economicAverageGC().getValueAddedTaxCAPEXAndMaintenance_fr());
    }

    /**
     * What these results have of one asset type. Null when they have none of it.
     *
     * <p>The investment is a price per kW times the installed capacity, plus a fixed price per asset. The
     * costs to keep it running follow the same two parts, per year.
     */
    private static AssetCosts costsOf(EnergyModel energyModel, RapidRunData rapidRunData, CapexMaintenanceAssetType asset) {
        OL_EnergyAssetType assetType = engineTypeOf(asset);
        if (!rapidRunData.assetsMetaData.getActiveAssets().contains(assetType)) {
            return null;
        }
        AverageGCEconomicData economicData = energyModel.averageGCData.economicAverageGC();
        double count = rapidRunData.assetsMetaData.getNumberOfActiveAssets(assetType);
        double capacity_kW = rapidRunData.assetsMetaData.getActiveAssetCapacity_kW(assetType);
        double storageCapacity_kWh = rapidRunData.assetsMetaData.getActiveAssetStorageCapacity_kWh(assetType);
        double lifetime_yr = economicData.getAverageAssetLifeTime_yr(assetType);
        if (count <= 0.0) {
            return new AssetCosts(count, capacity_kW, storageCapacity_kWh, lifetime_yr, 0.0, 0.0);
        }
        return new AssetCosts(count, capacity_kW, storageCapacity_kWh, lifetime_yr, capacity_kW * economicData.getAverageAssetSizeDependentCAPEX_eurpkW(assetType) + storageCapacity_kWh * economicData.getAverageAssetStorageDependentCAPEX_eurpkWh(assetType) + count * economicData.getAverageAssetBaseCAPEX_eur(assetType), capacity_kW * economicData.getAverageAssetSizeDependentMaintenance_eurpkWpyr(assetType) + storageCapacity_kWh * economicData.getAverageAssetStorageDependentMaintenance_eurpkWhpyr(assetType) + count * economicData.getAverageAssetBaseMaintenance_eurpyr(assetType));
    }

    /**
     * The asset type of the model behind each asset type of the chart.
     */
    private static OL_EnergyAssetType engineTypeOf(CapexMaintenanceAssetType asset) {
        return switch (asset) {
            case STORAGE_ELECTRIC -> OL_EnergyAssetType.STORAGE_ELECTRIC;
            case PHOTOVOLTAIC -> OL_EnergyAssetType.PHOTOVOLTAIC;
            case HEAT_PUMP_AIR -> OL_EnergyAssetType.HEAT_PUMP_AIR;
            case HEAT_PUMP_GROUND -> OL_EnergyAssetType.HEAT_PUMP_GROUND;
            case HEAT_PUMP_WATER -> OL_EnergyAssetType.HEAT_PUMP_WATER;
            case PHOTOTHERMAL -> OL_EnergyAssetType.PHOTOTHERMAL;
            case WINDMILL -> OL_EnergyAssetType.WINDMILL;
            case ELECTROLYSER -> OL_EnergyAssetType.ELECTROLYSER;
            case HYDROGEN_STORAGE -> OL_EnergyAssetType.HYDROGEN_STORAGE;
            case FUEL_CELL -> OL_EnergyAssetType.FUEL_CELL;
            case DIESEL_GENERATOR -> OL_EnergyAssetType.DIESEL_GENERATOR;
            case METHANE_GENERATOR -> OL_EnergyAssetType.METHANE_GENERATOR;
            case GAS_BURNER -> OL_EnergyAssetType.GAS_BURNER;
            case HYDROGEN_BURNER -> OL_EnergyAssetType.HYDROGEN_BURNER;
            case IRON_POWDER_BURNER -> OL_EnergyAssetType.IRON_POWDER_BURNER;
            case HEAT_DELIVERY_SET -> OL_EnergyAssetType.HEAT_DELIVERY_SET;
            case METHANE_CHP -> OL_EnergyAssetType.METHANE_CHP;
            case AIR_CONDITIONER -> OL_EnergyAssetType.AIR_CONDITIONER;
            case STORAGE_GAS -> OL_EnergyAssetType.STORAGE_GAS;
            case ELECTRIC_VEHICLE -> OL_EnergyAssetType.ELECTRIC_VEHICLE;
            case ELECTRIC_VAN -> OL_EnergyAssetType.ELECTRIC_VAN;
            case ELECTRIC_TRUCK -> OL_EnergyAssetType.ELECTRIC_TRUCK;
            case HYDROGEN_TRUCK -> OL_EnergyAssetType.HYDROGEN_TRUCK;
            case STORAGE_HEAT -> OL_EnergyAssetType.STORAGE_HEAT;
            case STORAGE_HEAT_ATES -> OL_EnergyAssetType.STORAGE_HEAT_ATES;
            case HYDROGEN_VEHICLE -> OL_EnergyAssetType.HYDROGEN_VEHICLE;
            case HYDROGEN_VAN -> OL_EnergyAssetType.HYDROGEN_VAN;
            case PETROLEUM_FUEL_VEHICLE -> OL_EnergyAssetType.PETROLEUM_FUEL_VEHICLE;
            case PETROLEUM_FUEL_VAN -> OL_EnergyAssetType.PETROLEUM_FUEL_VAN;
            case PETROLEUM_FUEL_TRUCK -> OL_EnergyAssetType.PETROLEUM_FUEL_TRUCK;
        };
    }
}
