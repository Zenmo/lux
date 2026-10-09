package energy.lux.uiservices.charts;

import energy.lux.dto.Co2CarrierDto;
import energy.lux.dto.Co2Dto;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.datastructures.ZeroAccumulator;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The numbers of the CO2 chart: the CO2 that comes with the energy taken from the grid, per carrier and per
 * month, with the totals and each carrier's share. Worked out on every request, nothing is kept.
 */
public final class Co2Chart {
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

    private Co2Chart() {
    }

    /**
     * The chart of a scope with year results of its own: the area, a connection or a group of connections.
     */
    public static Co2Dto of(EnergyModel energyModel, J_RapidRunData rapidRunData) {
        List<OL_EnergyCarriers> carriers = new ArrayList<>();
        List<double[]> monthlyPerCarrier_kg = new ArrayList<>();
        for (OL_EnergyCarriers carrier : CARRIER_ORDER) {
            if (!rapidRunData.activeConsumptionEnergyCarriers.contains(carrier)) {
                continue;
            }
            // Heat only counts when a heat grid delivers it.
            if (carrier == OL_EnergyCarriers.HEAT
                    && !rapidRunData.assetsMetaData.activeAssetFlows.contains(
                            OL_AssetFlowCategories.districtHeatDelivery_kW
            )) {
                continue;
            }
            ZeroAccumulator balance = rapidRunData.am_totalBalanceAccumulators_kW.get(carrier);
            if (balance == null) {
                continue;
            }
            carriers.add(carrier);
            monthlyPerCarrier_kg.add(monthlyEmissions_kg(energyModel, balance, carrier));
        }
        return chartOf(carriers, monthlyPerCarrier_kg);
    }

    /**
     * The chart of a grid node: the CO2 of what the node itself takes from the grid, in the node's own carrier.
     * Null as long as no year has been run. A grid node is for electricity or for heat; any other carrier is
     * refused.
     */
    public static Co2Dto ofGridNode(EnergyModel energyModel, GridNode gridNode) {
        OL_EnergyCarriers carrier = gridNode.p_energyCarrier;
        ZeroAccumulator balance;
        if (carrier == OL_EnergyCarriers.ELECTRICITY) {
            balance = gridNode.acc_annualElectricityBalance_kW;
        } else if (carrier == OL_EnergyCarriers.HEAT) {
            balance = gridNode.acc_annualHeatBalance_kW;
        } else {
            throw new IllegalStateException(
                    "grid node " + gridNode.p_gridNodeID + " keeps no balance for carrier " + carrier
            );
        }
        if (balance == null) {
            return null;
        }
        return chartOf(List.of(carrier), List.of(monthlyEmissions_kg(energyModel, balance, carrier)));
    }

    /**
     * Adds the carriers up and works out each carrier's share.
     */
    private static Co2Dto chartOf(List<OL_EnergyCarriers> carriers, List<double[]> monthlyPerCarrier_kg) {
        double[] monthlyAllCarriers_kg = new double[MONTHS_PER_YEAR];
        for (double[] monthly_kg : monthlyPerCarrier_kg) {
            for (int month = 0; month < MONTHS_PER_YEAR; month++) {
                monthlyAllCarriers_kg[month] += monthly_kg[month];
            }
        }
        double totalAllCarriers_kg = sumOf(monthlyAllCarriers_kg);

        List<Co2CarrierDto> carrierDtos = new ArrayList<>();
        for (int index = 0; index < carriers.size(); index++) {
            double[] monthly_kg = monthlyPerCarrier_kg.get(index);
            double total_kg = sumOf(monthly_kg);
            Double share_pct = totalAllCarriers_kg > 0 ? finiteOrNull(total_kg / totalAllCarriers_kg * 100) : null;
            carrierDtos.add(
                    new Co2CarrierDto(
                            carriers.get(index).toString(),
                            Arrays.stream(monthly_kg).boxed().toList(),
                            finiteOrNull(total_kg),
                            share_pct
                    )
            );
        }
        return new Co2Dto(
                carrierDtos,
                Arrays.stream(monthlyAllCarriers_kg).boxed().toList(),
                finiteOrNull(totalAllCarriers_kg)
        );
    }

    /**
     * The CO2 per month of one carrier. Only energy taken from the grid counts; energy fed back in does not
     * lower it. The CO2 content of electricity changes through the year, that of the other carriers is fixed.
     */
    private static double[] monthlyEmissions_kg(
            EnergyModel energyModel,
            ZeroAccumulator balance,
            OL_EnergyCarriers carrier
    ) {
        double[] balance_kW = balance.getTimeSeries_kW();
        double timeStep_h = balance.getSignalResolution_h();
        double[] monthStartHours = energyModel.p_timeParameters.getMonthStartHours();
        double runStartTime_h = energyModel.p_timeParameters.getRunStartTime_h();
        double emissionFactor_kgpkWh =
                energyModel.avgc_data.map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh().get(carrier);

        double[] monthlyEmissions_kg = new double[MONTHS_PER_YEAR];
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

            double import_kW = Math.max(0, balance_kW[step]);
            if (import_kW == 0) {
                continue;
            }

            if (carrier == OL_EnergyCarriers.ELECTRICITY) {
                emissionFactor_kgpkWh = energyModel.pp_CO2EmissionFactorElectricityImport_kgpkWh.getValue(
                        time_h % HOURS_PER_YEAR
                );
            }
            monthlyEmissions_kg[month] += emissionFactor_kgpkWh * import_kW * timeStep_h;
        }
        return monthlyEmissions_kg;
    }

    private static double sumOf(double[] values) {
        double sum = 0;
        for (double value : values) {
            sum += value;
        }
        return sum;
    }

    private static Double finiteOrNull(double value) {
        return Double.isFinite(value) ? value : null;
    }
}
