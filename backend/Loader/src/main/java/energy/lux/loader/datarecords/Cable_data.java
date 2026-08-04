package energy.lux.loader.datarecords;

import energy.lux.engine.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.optionlists.*;
import java.util.List;

/** Class.Cable_data.java. */
public record Cable_data(
        String fid, OL_GISObjectType type, boolean status, Double nominal_voltage_v, String label,
        String description, double latitude, double longitude, String line) {}
