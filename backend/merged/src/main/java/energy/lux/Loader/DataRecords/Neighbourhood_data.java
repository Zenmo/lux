package energy.lux.Loader.DataRecords;

import energy.lux.Engine.EnergyAssets.*;
import energy.lux.Engine.OptionLists.*;
import energy.lux.Engine.*;
import java.util.List;

/** Class.Neighbourhood_data.java. Energy-total columns are declared but NOT loaded by the Demo override. */
public record Neighbourhood_data(
        String neighbourhoodcode, String neighbourhoodname, String districtcode, OL_GISObjectType neighbourhoodtype,
        double latitude, double longitude, String polygon,
        Double avg_house_elec_delivery_kwh_p_yr, Double avg_house_gas_delivery_m3_p_yr, Double avg_number_of_cars_per_house,
        Double total_comp_elec_delivery_kwh_p_yr, Double total_comp_gas_delivery_m3_p_yr,
        Integer total_nr_comp_cars, Integer total_nr_comp_vans, Integer total_nr_comp_trucks) {}
