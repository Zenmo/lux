package energy.lux.loader.datarecords;

import energy.lux.engine.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.optionlists.*;
import java.util.List;

/** Class.Building_data.java. Only a subset is loaded from BUILDINGS; gc_id/energy_label/PBL/heating fields are null. */
public record Building_data(
        String address_id, String building_id, String streetname, Integer house_number, String house_letter,
        String house_addition, String postalcode, String city, Integer build_year, String status, String purpose,
        Double address_floor_surface_m2, Double polygon_area_m2, String gc_id, String annotation, String extra_info,
        Double contracted_capacity_kw, Double electricity_consumption_kwhpa, Double gas_consumption_m3pa,
        Double pv_installed_kwp, Double pv_potential_kwp, OL_PVOrientation pv_orientation,
        OL_GridConnectionEnergyLabel energy_label, Boolean has_private_parking, String gridnode_id,
        Double latitude, Double longitude, String polygon,
        OL_GridConnectionHeatingType heating_type, String heatnode_id,
        boolean use_pbl_data, OL_PBL_DwellingType dwelling_type, OL_PBL_OwnershipType ownership_type,
        OL_HouseholdCookingMethod cooking_type, OL_GridConnectionInsulationLabel insulation_label,
        Double local_factor, Double regional_climate_correction_factor) {}
