package energy.lux.Loader.DataRecords;

import energy.lux.Engine.EnergyAssets.*;
import energy.lux.Engine.OptionLists.*;
import energy.lux.Engine.*;
import java.util.List;

/** Class.Chargingstation_data.java. DB column IS_CHARGING_CENTRE is present but NOT mapped by the loader. */
public record Chargingstation_data(
        String gc_id, String gc_name, String owner_id, String streetname, Integer house_number,
        String house_letter, String house_addition, String postalcode, String city, String gridnode_id,
        Double connection_capacity_kw, OL_VehicleType vehicle_type, boolean uses_charging_sessions,
        Integer number_of_sockets, Double power_per_socket_kw, boolean initially_active,
        double latitude, double longitude, String polygon) {}
