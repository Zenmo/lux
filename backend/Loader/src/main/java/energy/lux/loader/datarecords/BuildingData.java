package energy.lux.loader.datarecords;

import energy.lux.engine.optionlists.OL_GridConnectionEnergyLabel;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_GridConnectionInsulationLabel;
import energy.lux.engine.optionlists.OL_HouseholdCookingMethod;
import energy.lux.engine.optionlists.OL_PBL_DwellingType;
import energy.lux.engine.optionlists.OL_PBL_OwnershipType;
import energy.lux.engine.optionlists.OL_PVOrientation;

/**
 * BuildingData
 */
@lombok.Builder(toBuilder = true)
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class BuildingData {
	//Database column name
	String address_id;
	String building_id;
	String streetname;
	Integer house_number;
	String house_letter;
	String house_addition;
	String postalcode;
	String city;
	Integer build_year;
	String status;
	String purpose;
	Double address_floor_surface_m2;
	Double polygon_area_m2;
	String gc_id;
	String annotation;
	String extra_info;
	Double contracted_capacity_kw;
	Double electricity_consumption_kwhpa;
	Double gas_consumption_m3pa;
	Double pv_installed_kwp;
	Double pv_potential_kwp;
	OL_PVOrientation pv_orientation;
	OL_GridConnectionEnergyLabel energy_label;
	Boolean has_private_parking;
	String gridnode_id;
	Double latitude;
	Double longitude;
	String polygon;
	/** LoD2.2 shell as MULTIPOLYGON Z WKT; The 3D sibling of polygon; null when absent. */
	String polygon_3d;
	java.util.List<RoofSurfaceData> roof_surfaces;

	//Heating customizability
	OL_GridConnectionHeatingType heating_type;
	String heatnode_id;

	//PBL data
	boolean use_pbl_data; // Maybe in project settings instead ?
	OL_PBL_DwellingType dwelling_type;
	OL_PBL_OwnershipType ownership_type;
	OL_HouseholdCookingMethod cooking_type;
	OL_GridConnectionInsulationLabel insulation_label;
	Double local_factor;
	Double regional_climate_correction_factor;

	//Share of the measured use of its grid node, set while loading
	String gridnode_profile_pointer_id;
	Double gridnode_profile_electricity_consumption_kwhpa;
}
