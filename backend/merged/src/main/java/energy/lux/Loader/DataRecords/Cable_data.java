package energy.lux.Loader.DataRecords;

import energy.lux.Engine.*;
import energy.lux.Engine.EnergyAssets.*;
import energy.lux.Engine.OptionLists.*;
import java.util.List;

/** Class.Cable_data.java. */
public record Cable_data(
        String fid, OL_GISObjectType type, boolean status, Double nominal_voltage_v, String label,
        String description, double latitude, double longitude, String line) {}
