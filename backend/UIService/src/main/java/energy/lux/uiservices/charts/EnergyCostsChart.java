package energy.lux.uiservices.charts;

import energy.lux.dto.EnergyCostAmounts;
import energy.lux.dto.EnergyCostCarrier;
import energy.lux.dto.EnergyCosts;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.AverageGCEconomicData;
import energy.lux.engine.dataclasses.RapidRunData;
import energy.lux.engine.datastructures.Accumulator;
import energy.lux.engine.gridconnections.GCDistrictHeating;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.utils.LUXMath;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

/**
 * The numbers of the energy costs chart: what the energy taken from the grid costs and what the energy fed
 * back in earns, per carrier and per month, without VAT. For several connections it gives their own charts
 * added up. Next to them stand the year amounts of the current situation. The shared type works out the rest,
 * the amounts with VAT among them. Worked out on every request, nothing is kept.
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
     * The chart of one connection. The current situation is left out when there is none to compare with.
     */
    public static EnergyCosts of(EnergyModel energyModel, RapidRunData scenario, RapidRunData currentSituation) {
        return chartOf(energyModel, List.of(scenario), currentSituation == null ? null : List.of(currentSituation));
    }

    /**
     * The charts of the active connections added up, like those of the area or of an energy hub. Every
     * connection pays energy tax at the brackets of its own yearly use.
     */
    public static EnergyCosts ofConnections(EnergyModel energyModel, List<GridConnection> connections, boolean withCurrentSituation) {
        return chartOf(
                energyModel,
                resultsOf(connections, connection -> connection.rapidRunData),
                withCurrentSituation ? resultsOf(connections, connection -> connection.originalRapidRunData) : null
        );
    }

    public static EnergyCosts ofConnections(EnergyModel energyModel, List<GridConnection> connections, Function<GridConnection, RapidRunData> resultsOf) {
        return chartOf(energyModel, resultsOf(connections, resultsOf), null);
    }

    private static EnergyCosts chartOf(EnergyModel energyModel, List<RapidRunData> scenarios, List<RapidRunData> currentSituations) {
        // A carrier that only the current situation uses is listed too, so the comparison is complete.
        List<EnergyCostCarrier> carriers = new ArrayList<>();
        for (OL_EnergyCarriers carrier : CARRIER_ORDER) {
            if (!anyHasCosts(scenarios, carrier) && !anyHasCosts(currentSituations, carrier)) {
                continue;
            }
            CarrierMonths months = addedUp(energyModel, scenarios, carrier);
            CarrierMonths current = currentSituations == null ? null : addedUp(energyModel, currentSituations, carrier);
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
                energyModel.averageGCData.economicAverageGC().getValueAddedTaxEnergy_fr(),
                carriers.toArray(new EnergyCostCarrier[0])
        );
    }

    private static boolean anyHasCosts(List<RapidRunData> results, OL_EnergyCarriers carrier) {
        return results != null && results.stream().anyMatch(connectionResults -> hasCosts(connectionResults, carrier));
    }

    /**
     * Whether the chart counts costs for this carrier. Heat only counts on a heat grid: for a connection that a
     * heat grid delivers to, and for the heat plant that delivers into it.
     */
    private static boolean hasCosts(RapidRunData rapidRunData, OL_EnergyCarriers carrier) {
        if (rapidRunData == null || !rapidRunData.activeEnergyCarriers.contains(carrier)) {
            return false;
        }
        if (carrier == OL_EnergyCarriers.HEAT
                && !rapidRunData.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.districtHeatDelivery_kW)
                && !(rapidRunData.assetsMetaData.parentAgent instanceof GCDistrictHeating)) {
            return false;
        }
        return rapidRunData.totalBalanceAccumulators_kW.get(carrier) != null;
    }

    private static CarrierMonths addedUp(EnergyModel energyModel, List<RapidRunData> results, OL_EnergyCarriers carrier) {
        double[] importCosts_eur = new double[MONTHS_PER_YEAR];
        double[] exportRevenue_eur = new double[MONTHS_PER_YEAR];
        for (RapidRunData connectionResults : results) {
            CarrierMonths months = monthsOf(energyModel, connectionResults, carrier);
            for (int month = 0; month < MONTHS_PER_YEAR; month++) {
                importCosts_eur[month] += months.importCosts_eur()[month];
                exportRevenue_eur[month] += months.exportRevenue_eur()[month];
            }
        }
        return new CarrierMonths(importCosts_eur, exportRevenue_eur);
    }

    /**
     * The costs and revenue per month of one carrier. A carrier without costs in these results gives zeros.
     *
     * <p>Energy taken from the grid costs the price of the carrier plus energy tax. Energy fed back in earns
     * the price of the carrier. The price of electricity changes through the year, that of the other carriers
     * is fixed.
     */
    private static CarrierMonths monthsOf(EnergyModel energyModel, RapidRunData rapidRunData, OL_EnergyCarriers carrier) {
        double[] importCosts_eur = new double[MONTHS_PER_YEAR];
        double[] exportRevenue_eur = new double[MONTHS_PER_YEAR];
        if (!hasCosts(rapidRunData, carrier)) {
            return new CarrierMonths(importCosts_eur, exportRevenue_eur);
        }
        Accumulator balance = rapidRunData.totalBalanceAccumulators_kW.get(carrier);
        double[] balance_kW = balance.getTimeSeries_kW();
        double timeStep_h = balance.getSignalResolution_h();
        double[] monthStartHours = energyModel.timeParameters.getMonthStartHours();
        double runStartTime_h = energyModel.timeParameters.getRunStartTime_h();
        AverageGCEconomicData economicData = energyModel.averageGCData.economicAverageGC();
        double price_eurpkWh = economicData.getAverageCostOfEnergyCarrier_eurpkWh(carrier);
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
                price_eurpkWh = energyModel.dayAheadElectricityPricingProfilePointer_eurpMWh.getValue(time_h % HOURS_PER_YEAR) / 1000.0;
            }
            if (balance_kW[step] > 0.0) {
                importCosts_eur[month] += price_eurpkWh * balance_kW[step] * timeStep_h;
                taken_kWh[month] += balance_kW[step] * timeStep_h;
            } else {
                exportRevenue_eur[month] += price_eurpkWh * -balance_kW[step] * timeStep_h;
            }
        }
        // The energy tax per kWh follows from how much is taken from the grid over the whole year, so it is added
        // once the year has been walked through.
        double energyTax_eurpkWh = economicData.getEnergyTaxesEnergyCarrierImport_eurpkWh(carrier, LUXMath.sumArray(taken_kWh));
        for (int index = 0; index < MONTHS_PER_YEAR; index++) {
            importCosts_eur[index] += energyTax_eurpkWh * taken_kWh[index];
        }
        return new CarrierMonths(importCosts_eur, exportRevenue_eur);
    }

    /**
     * The results of the active connections.
     */
    private static List<RapidRunData> resultsOf(List<GridConnection> connections, Function<GridConnection, RapidRunData> resultsOf) {
        List<RapidRunData> results = new ArrayList<>();
        for (GridConnection connection : connections) {
            RapidRunData connectionResults = connection.isActive ? resultsOf.apply(connection) : null;
            if (connectionResults != null) {
                results.add(connectionResults);
            }
        }
        return results;
    }

    private static Double[] boxed(double[] values) {
        return Arrays.stream(values).boxed().toArray(Double[]::new);
    }
}
