package energy.lux.Loader.DataRecords;

import energy.lux.Engine.EnergyAssets.*;
import energy.lux.Engine.OptionLists.*;
import energy.lux.Engine.*;
import java.util.List;

/** Class.Solarfarm_data.java. orientation/isSliderGC declared but NOT loaded (null/false). */
public record Solarfarm_data(
        String gc_id, String gc_name, String owner_id, String streetname, Integer house_number,
        String house_letter, String house_addition, String postalcode, String city, String gridnode_id,
        boolean initially_active, OL_PVOrientation orientation, boolean isSliderGC,
        double capacity_electric_kw, double connection_capacity_kw,
        Double contracted_delivery_capacity_kw, Double contracted_feed_in_capacity_kw,
        double latitude, double longitude, String polygon) {}
