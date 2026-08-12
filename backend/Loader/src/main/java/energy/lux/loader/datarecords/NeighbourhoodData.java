package energy.lux.loader.datarecords;

import energy.lux.engine.optionlists.OL_GISObjectType;

/**
 * NeighbourhoodData
 */
@lombok.Builder
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class NeighbourhoodData {
	String neighbourhoodcode;
	String neighbourhoodname;
	String districtcode;
	OL_GISObjectType neighbourhoodtype; //REGION OR ANTILAYER (OR IN FUTURE GCNBH)
	double latitude;
	double longitude;
	String polygon;

	//Energy totals
	Double avg_house_elec_delivery_kwh_p_yr;
	Double avg_house_gas_delivery_m3_p_yr;
	Double avg_number_of_cars_per_house;
	Double total_comp_elec_delivery_kwh_p_yr;
	Double total_comp_gas_delivery_m3_p_yr;
	Integer total_nr_comp_cars;
	Integer total_nr_comp_vans;
	Integer total_nr_comp_trucks;
}
