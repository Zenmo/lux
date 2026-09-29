package energy.lux.engine.results;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.datastructures.ZeroAccumulator;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import java.util.ArrayList;
import java.util.List;

/**
 * The CO2 that the energy taken from the grid brings with it, per carrier and per month.
 *
 * <p>Ported from the CO2 chart of the original results screen, which worked these numbers out itself. Two parts of
 * that chart were not ported: extra CO2 amounts a project could add (no project ever did), and the comparison with
 * the run before (the interface compares with the scenario instead).
 */
public final class CO2Emissions {

    /** The carriers in the order the chart shows them: the order of the original's carrier list. */
    private static final OL_EnergyCarriers[] CARRIER_ORDER = {
            OL_EnergyCarriers.ELECTRICITY,
            OL_EnergyCarriers.METHANE,
            OL_EnergyCarriers.PETROLEUM_FUEL,
            OL_EnergyCarriers.HEAT,
            OL_EnergyCarriers.HYDROGEN,
            OL_EnergyCarriers.IRON_POWDER
    };

    private static final int HOURS_IN_YEAR = 8760;

    /** The CO2 of one carrier: one number per month, and the whole year. */
    public record CarrierEmissions(OL_EnergyCarriers carrier, double[] monthly_kg, double total_kg) {
    }

    private CO2Emissions() {
    }

    /**
     * The CO2 of every carrier a scope takes from the grid, in the order the chart shows them. Heat only counts
     * where a heat network really delivers it.
     */
    public static List<CarrierEmissions> ofScope(EnergyModel em, J_RapidRunData r) {
        List<CarrierEmissions> out = new ArrayList<>();
        for (OL_EnergyCarriers carrier : CARRIER_ORDER) {
            if (!r.activeConsumptionEnergyCarriers.contains(carrier)) {
                continue;
            }
            if (carrier == OL_EnergyCarriers.HEAT
                    && !r.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.districtHeatDelivery_kW)) {
                continue;
            }
            ZeroAccumulator balance = r.am_totalBalanceAccumulators_kW.get(carrier);
            if (balance == null) {
                continue;
            }
            out.add(ofBalance(em, balance, carrier));
        }
        return out;
    }

    /** The CO2 of one balance over the year, in one carrier. Only what is taken from the grid counts. */
    public static CarrierEmissions ofBalance(EnergyModel em, ZeroAccumulator balance, OL_EnergyCarriers carrier) {
        double[] monthly_kg = monthly_kg(em, balance.getTimeSeries_kW(), balance.getSignalResolution_h(), carrier);
        double total_kg = 0;
        for (double month_kg : monthly_kg) {
            total_kg += month_kg;
        }
        return new CarrierEmissions(carrier, monthly_kg, total_kg);
    }

    /**
     * The CO2 per month of a balance over the year, in kg. Only what is taken from the grid counts. Every carrier
     * has one emission factor, except electricity, whose factor changes over the year.
     */
    public static double[] monthly_kg(EnergyModel em, double[] balance_kW, double signalResolution_h,
                                      OL_EnergyCarriers carrier) {
        double[] startHourPerMonth = em.p_timeParameters.getMonthStartHours();

        double emission_kgpkWh = em.avgc_data.map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh().get(carrier);

        double[] monthly_kg = new double[12];

        double modelStartTime_h = em.p_timeParameters.getRunStartTime_h();
        int currentMonth = 11;
        for (int i = 0; i < 11; i++) {
            if (startHourPerMonth[i + 1] >= modelStartTime_h) {
                currentMonth = i;
                break;
            }
        }
        for (int i = 0; i < balance_kW.length; i++) {
            if (currentMonth == 11) {
                if ((i * signalResolution_h + modelStartTime_h) > HOURS_IN_YEAR) {
                    currentMonth = 0;
                }
            } else if (startHourPerMonth[currentMonth + 1] < (i * signalResolution_h + modelStartTime_h) % HOURS_IN_YEAR) {
                currentMonth += 1;
            }

            double import_kW = Math.max(0, balance_kW[i]);
            if (import_kW == 0) {
                continue;
            }

            if (carrier == OL_EnergyCarriers.ELECTRICITY) {
                emission_kgpkWh = em.pp_CO2EmissionFactorElectricityImport_kgpkWh
                        .getValue((i * signalResolution_h + modelStartTime_h) % HOURS_IN_YEAR);
            }

            monthly_kg[currentMonth] += emission_kgpkWh * import_kW * signalResolution_h;
        }

        return monthly_kg;
    }
}
