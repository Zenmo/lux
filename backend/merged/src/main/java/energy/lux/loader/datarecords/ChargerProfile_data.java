package energy.lux.loader.datarecords;

import energy.lux.engine.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.optionlists.*;
import java.util.List;

/** Class.ChargerProfile_data.java — one per CS column; valuesList = non-null cells top-to-bottom. */
public record ChargerProfile_data(String chargerProfileID, List<String> valuesList) {}
