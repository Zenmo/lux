package energy.lux.Loader.DataRecords;

import energy.lux.Engine.EnergyAssets.*;
import energy.lux.Engine.OptionLists.*;
import energy.lux.Engine.*;
import java.util.List;

/**
 * Class.DefaultProfiles_data.java — the model-wide reference profiles as parallel HOURLY column lists
 * (8760 rows). arguments_hr is the time axis. These get upsampled to 0.25h by {@link ProfileUpsampler}.
 */
public record DefaultProfiles_data(
        List<Double> arguments_hr,
        List<Double> ambientTemperatureProfile_degC,
        List<Double> PVProductionProfile35DegSouth_fr,
        List<Double> PVProductionProfile15DegEastWest_fr,
        List<Double> windProductionProfile_fr,
        List<Double> epexProfile_eurpMWh,
        List<Double> CO2EmissionFactorElectricityImport_kgpkWh,
        List<Double> defaultHouseElectricityDemandProfile_fr,
        List<Double> defaultHouseHotWaterDemandProfile_fr,
        List<Double> defaultHouseCookingDemandProfile_fr,
        List<Double> defaultOfficeElectricityDemandProfile_fr,
        List<Double> defaultBuildingHeatDemandProfile_fr) {}
