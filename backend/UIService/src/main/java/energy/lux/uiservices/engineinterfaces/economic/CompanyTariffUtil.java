package energy.lux.uiservices.engineinterfaces.economic;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.ConnectionOwner;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyCarriers;

/**
 * What the tariff controls of the company screen and the energy costs chart share: the prices a company can
 * have of its own for its energy, and the standard price it pays without them.
 */
public final class CompanyTariffUtil {

    private CompanyTariffUtil() {
    }

    /**
     * The company's own price for what it takes of a carrier. Null when it pays the standard price.
     */
    public static Double ownPrice_eurpkWh(ConnectionOwner company, OL_EnergyCarriers carrier) {
        if (company == null) {
            return null;
        }
        return switch (carrier) {
            case ELECTRICITY -> company.p_ownElectricityDeliveryPrice_eurpkWh;
            case METHANE -> company.p_ownMethanePrice_eurpkWh;
            case HEAT -> company.p_ownHeatPrice_eurpkWh;
            case HYDROGEN -> company.p_ownHydrogenPrice_eurpkWh;
            case PETROLEUM_FUEL -> company.p_ownPetroleumFuelPrice_eurpkWh;
            default -> null;
        };
    }

    /**
     * The company's own price for what it feeds back in. Null when it gets the standard price. Only
     * electricity has a separate price for feeding in; for the other carriers it is the price of taking.
     */
    public static Double ownFeedinPrice_eurpkWh(ConnectionOwner company, OL_EnergyCarriers carrier) {
        if (company == null) {
            return null;
        }
        return carrier == OL_EnergyCarriers.ELECTRICITY
                ? company.p_ownElectricityFeedinPrice_eurpkWh
                : ownPrice_eurpkWh(company, carrier);
    }

    /**
     * Gives the company of this connection a price of its own for a carrier, or takes it away with null.
     */
    public static void setOwnPrice_eurpkWh(GridConnection gridConnection, OL_EnergyCarriers carrier, Double price_eurpkWh) {
        ConnectionOwner company = companyOf(gridConnection);
        requireValid(price_eurpkWh);
        switch (carrier) {
            case ELECTRICITY -> company.p_ownElectricityDeliveryPrice_eurpkWh = price_eurpkWh;
            case METHANE -> company.p_ownMethanePrice_eurpkWh = price_eurpkWh;
            case HEAT -> company.p_ownHeatPrice_eurpkWh = price_eurpkWh;
            case HYDROGEN -> company.p_ownHydrogenPrice_eurpkWh = price_eurpkWh;
            case PETROLEUM_FUEL -> company.p_ownPetroleumFuelPrice_eurpkWh = price_eurpkWh;
            default -> throw new IllegalArgumentException("a company cannot have a price of its own for " + carrier);
        }
    }

    /**
     * Gives the company of this connection a price of its own for the electricity it feeds back in, or takes
     * it away with null.
     */
    public static void setOwnElectricityFeedinPrice_eurpkWh(GridConnection gridConnection, Double price_eurpkWh) {
        requireValid(price_eurpkWh);
        companyOf(gridConnection).p_ownElectricityFeedinPrice_eurpkWh = price_eurpkWh;
    }

    /**
     * Whether the company of this connection has a price of its own for a carrier.
     */
    public static boolean hasOwnPrice(GridConnection gridConnection, OL_EnergyCarriers carrier) {
        return ownPrice_eurpkWh(gridConnection.p_owner, carrier) != null;
    }

    /**
     * The price of a carrier without a price of one's own. Electricity follows the market by the hour: this
     * gives the average of the year, as a place to start from.
     */
    public static double standardPrice_eurpkWh(EnergyModel energyModel, OL_EnergyCarriers carrier) {
        if (carrier != OL_EnergyCarriers.ELECTRICITY) {
            return energyModel.avgc_data.economicAVGC().getAvgCostOfEnergyCarrier_eurpkWh(carrier);
        }
        double[] prices_eurpMWh = energyModel.pp_dayAheadElectricityPricing_eurpMWh.getAllValues();
        double sum_eurpMWh = 0;
        for (double price_eurpMWh : prices_eurpMWh) {
            sum_eurpMWh += price_eurpMWh;
        }
        return prices_eurpMWh.length == 0 ? 0 : sum_eurpMWh / prices_eurpMWh.length / 1000.0;
    }

    /**
     * Whether this connection pays for a carrier, so whether a price for it has anything to act on. Heat
     * only counts when a heat grid delivers it.
     */
    public static boolean usesCarrier(GridConnection gridConnection, OL_EnergyCarriers carrier) {
        J_RapidRunData results = gridConnection.v_rapidRunData;
        if (results == null) {
            return gridConnection.v_liveData.activeEnergyCarriers.contains(carrier);
        }
        if (carrier == OL_EnergyCarriers.HEAT
                && !results.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.districtHeatDelivery_kW)) {
            return false;
        }
        return results.activeEnergyCarriers.contains(carrier);
    }

    private static ConnectionOwner companyOf(GridConnection gridConnection) {
        if (gridConnection.p_owner == null) {
            throw new IllegalArgumentException("connection " + gridConnection.p_gridConnectionID + " has no company to keep a price for");
        }
        return gridConnection.p_owner;
    }

    private static void requireValid(Double price_eurpkWh) {
        if (price_eurpkWh != null && (!Double.isFinite(price_eurpkWh) || price_eurpkWh < 0)) {
            throw new IllegalArgumentException("a price cannot be " + price_eurpkWh);
        }
    }
}
