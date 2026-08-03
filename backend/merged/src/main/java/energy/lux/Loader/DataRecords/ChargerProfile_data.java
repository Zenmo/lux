package energy.lux.Loader.DataRecords;

import energy.lux.Engine.*;
import energy.lux.Engine.EnergyAssets.*;
import energy.lux.Engine.OptionLists.*;
import java.util.List;

/** Class.ChargerProfile_data.java — one per CS column; valuesList = non-null cells top-to-bottom. */
public record ChargerProfile_data(String chargerProfileID, List<String> valuesList) {}
