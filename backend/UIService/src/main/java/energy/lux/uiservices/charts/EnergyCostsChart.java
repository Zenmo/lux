package energy.lux.uiservices.charts;

import energy.lux.dto.EnergyCostAmounts;
import energy.lux.dto.EnergyCostCarrier;
import energy.lux.dto.EnergyCosts;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.ConnectionOwner;
import energy.lux.engine.dataclasses.J_AVGC_Economic_data;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.datastructures.ZeroAccumulator;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.utils.LUXMath;
import energy.lux.uiservices.engineinterfaces.economic.CompanyTariffUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The numbers of the energy costs chart: what the energy taken from the grid costs and what the energy fed
 * back in earns, per carrier and per month, without VAT. Next to them stand the year amounts of the current
 * situation. The shared type works out the rest, the amounts with VAT among them. Worked out on every request,
 * nothing is kept.
 */
public final class EnergyCostsChart {
    private static final int MONTHS_PER_YEAR = 12;
    private static final int HOURS_PER_YEAR = 8760;
    /**
     * The order in which the chart lists the carriers.
     */
    private static final OL_EnergyCarriers[] CARRIER_ORDER = {
            OL_EnergyCarriers.ELECTRICITY,
            OL_EnergyCarriers.METHANE,
            OL_EnergyCarriers.PETROLEUM_FUEL,
            OL_EnergyCarriers.HEAT,
            OL_EnergyCarriers.HYDROGEN,
            OL_EnergyCarriers.IRON_POWDER
    };

    private EnergyCostsChart() {
    }

    /**
     * The months of one carrier: the costs of what is taken from the grid and the revenue of what is fed back
     * in, both without VAT.
     */
    private record CarrierMonths(double[] importCosts_eur, double[] exportRevenue_eur) {
    }

    /**
     * The chart of a scope with year results of its own: the area, a connection or a group of connections.
     * The current situation is left out when there is none to compare with.
     *
     * @param company the company whose own prices count, for the chart of one connection. Null for the
     *     standard prices of the area
     */
    public static EnergyCosts of(
            EnergyModel energyModel,
            J_RapidRunData scenario,
            J_RapidRunData currentSituation,
            ConnectionOwner company
    ) {
        // A carrier that only the current situation uses is listed too, so the comparison is complete.
        List<EnergyCostCarrier> carriers = new ArrayList<>();
        for (OL_EnergyCarriers carrier : CARRIER_ORDER) {
            if (!hasCosts(scenario, carrier) && !hasCosts(currentSituation, carrier)) {
                continue;
            }
            CarrierMonths months = monthsOf(energyModel, scenario, carrier, company);
            CarrierMonths current = currentSituation == null ? null : monthsOf(energyModel, currentSituation, carrier, company);
            carriers.add(
                    new EnergyCostCarrier(
                            carrier.toString(),
                            new EnergyCostAmounts(
                                    boxed(months.importCosts_eur()),
                                    boxed(months.exportRevenue_eur()),
                                    current == null ? null : LUXMath.sumArray(current.importCosts_eur()),
                                    current == null ? null : LUXMath.sumArray(current.exportRevenue_eur())
                            )
                    )
            );
        }
        return new EnergyCosts(
                energyModel.avgc_data.economicAVGC().getVAT_energy_fr(),
                carriers.toArray(new EnergyCostCarrier[0])
        );
    }

    /**
     * Whether the chart counts costs for this carrier. Heat only counts when a heat grid delivers it.
     */
    private static boolean hasCosts(J_RapidRunData rapidRunData, OL_EnergyCarriers carrier) {
        if (rapidRunData == null || !rapidRunData.activeEnergyCarriers.contains(carrier)) {
            return false;
        }
        if (carrier == OL_EnergyCarriers.HEAT
                && !rapidRunData.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.districtHeatDelivery_kW)) {
            return false;
        }
        return rapidRunData.am_totalBalanceAccumulators_kW.get(carrier) != null;
    }

    /**
     * The costs and revenue per month of one carrier. A carrier without costs in these results gives zeros.
     *
     * <p>Energy taken from the grid costs the price of the carrier plus energy tax. Energy fed back in earns
     * the price of the carrier. The price of electricity changes through the year, that of the other carriers
     * is fixed. A company with a price of its own pays and earns that price.
     */
    private static CarrierMonths monthsOf(
            EnergyModel energyModel,
            J_RapidRunData rapidRunData,
            OL_EnergyCarriers carrier,
            ConnectionOwner company
    ) {
        double[] importCosts_eur = new double[MONTHS_PER_YEAR];
        double[] exportRevenue_eur = new double[MONTHS_PER_YEAR];
        if (!hasCosts(rapidRunData, carrier)) {
            return new CarrierMonths(importCosts_eur, exportRevenue_eur);
        }
        ZeroAccumulator balance = rapidRunData.am_totalBalanceAccumulators_kW.get(carrier);
        double[] balance_kW = balance.getTimeSeries_kW();
        double timeStep_h = balance.getSignalResolution_h();
        double[] monthStartHours = energyModel.p_timeParameters.getMonthStartHours();
        double runStartTime_h = energyModel.p_timeParameters.getRunStartTime_h();
        J_AVGC_Economic_data economicData = energyModel.avgc_data.economicAVGC();
        double price_eurpkWh = economicData.getAvgCostOfEnergyCarrier_eurpkWh(carrier);
        Double ownPrice_eurpkWh = CompanyTariffUtil.ownPrice_eurpkWh(company, carrier);
        Double ownFeedinPrice_eurpkWh = CompanyTariffUtil.ownFeedinPrice_eurpkWh(company, carrier);
        double[] taken_kWh = new double[MONTHS_PER_YEAR];

        // The month the run starts in.
        int month = MONTHS_PER_YEAR - 1;
        for (int candidate = 0; candidate < MONTHS_PER_YEAR - 1; candidate++) {
            if (monthStartHours[candidate + 1] >= runStartTime_h) {
                month = candidate;
                break;
            }
        }
        for (int step = 0; step < balance_kW.length; step++) {
            double time_h = step * timeStep_h + runStartTime_h;
            // On to the next month; from December back to January when the run passes the end of the year.
            if (month == MONTHS_PER_YEAR - 1) {
                if (time_h > HOURS_PER_YEAR) {
                    month = 0;
                }
            } else if (monthStartHours[month + 1] < time_h % HOURS_PER_YEAR) {
                month += 1;
            }

            if (balance_kW[step] == 0.0) {
                continue;
            }
            if (carrier == OL_EnergyCarriers.ELECTRICITY) {
                price_eurpkWh = energyModel.pp_dayAheadElectricityPricing_eurpMWh.getValue(time_h % HOURS_PER_YEAR) / 1000.0;
            }
            if (balance_kW[step] > 0.0) {
                double deliveryPrice_eurpkWh = ownPrice_eurpkWh != null ? ownPrice_eurpkWh : price_eurpkWh;
                importCosts_eur[month] += deliveryPrice_eurpkWh * balance_kW[step] * timeStep_h;
                taken_kWh[month] += balance_kW[step] * timeStep_h;
            } else {
                double feedinPrice_eurpkWh = ownFeedinPrice_eurpkWh != null ? ownFeedinPrice_eurpkWh : price_eurpkWh;
                exportRevenue_eur[month] += feedinPrice_eurpkWh * -balance_kW[step] * timeStep_h;
            }
        }
        // The energy tax per kWh follows from how much is taken from the grid over the whole year, so it is added
        // once the year has been walked through.
        double energyTax_eurpkWh = economicData.getEnergyTaxesECImport_eurpkWh(carrier, LUXMath.sumArray(taken_kWh));
        for (int index = 0; index < MONTHS_PER_YEAR; index++) {
            importCosts_eur[index] += energyTax_eurpkWh * taken_kWh[index];
        }
        return new CarrierMonths(importCosts_eur, exportRevenue_eur);
    }

    private static Double[] boxed(double[] values) {
        return Arrays.stream(values).boxed().toArray(Double[]::new);
    }
}
