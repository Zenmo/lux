package energy.lux.loader;

import java.util.List;
import energy.lux.engine.EnergyModel;
import energy.lux.loader.utils.ConversionUtil;
import energy.lux.engine.ProfilePointer;
import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.optionlists.OL_ProfileUnits;
import energy.lux.loader.datarecords.CustomProfileData;
import energy.lux.loader.datarecords.DefaultProfilesData;

public class EngineProfileBuilder {

    public EngineProfileBuilder() {

    }

    /** f_setEngineProfiles (Functions.java:3041): build the six profile pointers + register the demand profiles. */
    public void f_setEngineProfiles(DefaultProfilesData d, List<CustomProfileData> c_customProfiles_data, EnergyModel energyModel) {

        //Arguments
        double[] args = ConversionUtil.doubleListToArray(d.arguments_hr());

        //Weather data
        energyModel.ambientTemperatureProfilePointer_degC = f_createEngineProfile(energyModel, "ambient_temperature_degC", args, ConversionUtil.doubleListToArray(d.ambientTemperatureProfile_degC()), OL_ProfileUnits.TEMPERATURE_DEGC);
        energyModel.pvProduction35DegreesSouthProfilePointer_fr = f_createEngineProfile(energyModel, "pv_production_35degsouth_fr", args, ConversionUtil.doubleListToArray(d.PVProductionProfile35DegSouth_fr()), OL_ProfileUnits.NORMALIZEDPOWER);
        energyModel.pvProduction15DegreesEastWestProfilePointer_fr = f_createEngineProfile(energyModel, "pv_production_15degeastwest_fr", args, ConversionUtil.doubleListToArray(d.PVProductionProfile15DegEastWest_fr()), OL_ProfileUnits.NORMALIZEDPOWER);
        energyModel.windProductionProfilePointer_fr = f_createEngineProfile(energyModel, "wind_production_fr", args, ConversionUtil.doubleListToArray(d.windProductionProfile_fr()), OL_ProfileUnits.NORMALIZEDPOWER);
        
        //EPEX data
        // A profile pointer per scenario year; the model price starts as that of the scenario price year, and a scenario
        // copies its own year into it (EnergyModel.setElectricityPriceScenarioYear).
        d.electricityPricePerScenarioYear_eurpMWh().forEach((year, values) -> energyModel.electricityPricePerScenarioYear_eurpMWh.put(year,
                f_createProfilePointer("day_ahead_price_" + year + "_eurpMWh", args, ConversionUtil.doubleListToArray(values), OL_ProfileUnits.PRICE_EURPMWH, null, energyModel.timeParameters)));
        energyModel.dayAheadElectricityPricingProfilePointer_eurpMWh = f_createEngineProfile(energyModel, "epex_price_eurpMWh", args, ConversionUtil.doubleListToArray(d.electricityPricePerScenarioYear_eurpMWh().get(d.scenarioPriceYear())), OL_ProfileUnits.PRICE_EURPMWH);
        energyModel.electricityPriceScenarioYear = d.scenarioPriceYear();

        //CO2 emission data
        energyModel.co2EmissionFactorElectricityImportProfilePointer_kgpkWh = f_createEngineProfile(energyModel, "CO2EmissionFactorElectricityImport_kgpkWh", args, ConversionUtil.doubleListToArray(d.CO2EmissionFactorElectricityImport_kgpkWh()), OL_ProfileUnits.CO2EMISSION_KGPKWH);
        
        //Various demand profile data
        f_createEngineProfile(energyModel, "default_house_electricity_demand_fr", args, ConversionUtil.doubleListToArray(d.defaultHouseElectricityDemandProfile_fr()), OL_ProfileUnits.YEARLYTOTALFRACTION);
        f_createEngineProfile(energyModel, "default_house_cooling_electricity_demand_fr", args, ConversionUtil.doubleListToArray(d.defaultHouseCoolingDemandProfile_fr()), OL_ProfileUnits.YEARLYTOTALFRACTION);
        f_createEngineProfile(energyModel, "default_house_hot_water_demand_fr", args, ConversionUtil.doubleListToArray(d.defaultHouseHotWaterDemandProfile_fr()), OL_ProfileUnits.YEARLYTOTALFRACTION);
        f_createEngineProfile(energyModel, "default_house_cooking_demand_fr", args, ConversionUtil.doubleListToArray(d.defaultHouseCookingDemandProfile_fr()), OL_ProfileUnits.YEARLYTOTALFRACTION);
        f_createEngineProfile(energyModel, "default_office_electricity_demand_fr", args, ConversionUtil.doubleListToArray(d.defaultOfficeElectricityDemandProfile_fr()), OL_ProfileUnits.YEARLYTOTALFRACTION);
        f_createEngineProfile(energyModel, "default_office_cooling_electricity_demand_fr", args, ConversionUtil.doubleListToArray(d.defaultOfficeCoolingDemandProfile_fr()), OL_ProfileUnits.YEARLYTOTALFRACTION);
        f_createEngineProfile(energyModel, "default_building_heat_demand_fr", args, ConversionUtil.doubleListToArray(d.defaultBuildingHeatDemandProfile_fr()), OL_ProfileUnits.YEARLYTOTALFRACTION);
        f_createEngineProfile(energyModel, "default_industry_other_electricity_demand_fr", args, ConversionUtil.doubleListToArray(d.defaultIndustryOtherElectricityDemandProfile_fr()), OL_ProfileUnits.YEARLYTOTALFRACTION);
        f_createEngineProfile(energyModel, "default_industry_other_heat_demand_fr", args, ConversionUtil.doubleListToArray(d.defaultIndustryOtherHeatDemandProfile_fr()), OL_ProfileUnits.YEARLYTOTALFRACTION);
        f_createEngineProfile(energyModel, "default_ict_electricity_demand_fr", args, ConversionUtil.doubleListToArray(d.defaultIctElectricityDemandProfile_fr()), OL_ProfileUnits.YEARLYTOTALFRACTION);

        //TIJDELIJK: landbouw heeft nog geen eigen bronkolom in db_profiles en leent daarom de industrie-curve.
        f_createEngineProfile(energyModel, "default_agriculture_electricity_demand_fr", args, ConversionUtil.doubleListToArray(d.defaultIndustryOtherElectricityDemandProfile_fr()), OL_ProfileUnits.YEARLYTOTALFRACTION);
        f_createEngineProfile(energyModel, "default_agriculture_heat_demand_fr", args, ConversionUtil.doubleListToArray(d.defaultIndustryOtherHeatDemandProfile_fr()), OL_ProfileUnits.YEARLYTOTALFRACTION);

        //Create custom engine profiles
        for(CustomProfileData customProfile : c_customProfiles_data){
            f_createEngineProfile(energyModel, customProfile.customProfileID(), customProfile.getArgumentsArray(), customProfile.getValuesArray(), customProfile.profileUnits()); // What type of profiles usually in custom profiles?? Custom production profiles?
        }

        //Set trips
        energyModel.truckTripsCsv     = d.truckTripsCSV();
        energyModel.householdTripsCsv = d.householdTripsCSV();
        energyModel.cookingPatternCsv = d.cookingPatternCSV();
    }

    public static ProfilePointer f_createEngineProfile(EnergyModel energyModel, String id, double[] args,
                                                         double[] vals, OL_ProfileUnits units) {
        ProfilePointer pp = f_createProfilePointer(id, args, vals, units, null, energyModel.timeParameters);
        energyModel.addProfile(pp);
        return pp;
    }

    public static ProfilePointer f_createProfilePointer(String profileID, double[] arguments, double[] values,
                                                          OL_ProfileUnits units, Double offset_h, TimeParameters timeParameters) {
        double simTimeStep_h = timeParameters.getTimeStep_h();
        double dataTimeStep_h = (arguments[arguments.length - 1] - arguments[0]) / (arguments.length - 1);
        double dataStartTime_h = (offset_h != null) ? arguments[0] - offset_h : arguments[0]; // :5255
        double[] a_profile;
        if (simTimeStep_h < dataTimeStep_h) {                                     // :5257 upsample
            if ((dataTimeStep_h / simTimeStep_h) % 1.0 != 0.0) {                  // :5259 must be integer multiple
                throw new RuntimeException("dataTimeStep_h is not an integer multiple of the model timestep");
            }
            int factor = (int) (dataTimeStep_h / simTimeStep_h);                  // 1.0/0.25 = 4
            a_profile = new double[values.length * factor];                       // 8760*4 = 35040  (:5263)
            for (int i = 0; i < a_profile.length; i++) {                          // :5264-5266
                a_profile[i] = tfGetLinearRepeat(arguments, values, arguments[0] + i * simTimeStep_h);
            }
            dataTimeStep_h = simTimeStep_h;                                        // :5267
        } else if (simTimeStep_h > dataTimeStep_h) {                              // :5268 downsampling unsupported
            throw new RuntimeException("Model timestep is larger than the profile data timestep (downsampling unsupported)");
        } else {                                                                  // :5271 equal -> store as-is
            a_profile = values;
        }
        return new ProfilePointer(profileID, a_profile, dataTimeStep_h, dataStartTime_h, units); // :5274
    }

    /**
     * {@code com.anylogic.engine.TableFunction.get(t)} for INTERPOLATION_LINEAR + OUTOFRANGE_REPEAT, exactly as
     * decompiled from anylogic-datautil.jar (recon: profiles-interp). l = arguments (ascending), g = values.
     *
     * <p>The subtle part is OUTOFRANGE_REPEAT: for t beyond the last node it WRAPS the phase back into
     * [l[0], l[n-1]) — it does NOT clamp/extrapolate — so the final 3 quarter-hour samples of a 35040 array
     * (t = start+8759.25/.50/.75, beyond node 8759.0) interpolate between hour 0 and hour 1 of the YEAR (a
     * year-boundary wrap), not off the tail. A naïve clamp would diverge here.
     */
    static double tfGetLinearRepeat(double[] l, double[] g, double t) {
        int n = l.length;
        // Range check (get bytecode 216-243): only remap when t is strictly outside [l[0], l[n-1]].
        if (t < l[0] || l[n - 1] < t) {
            // OUTOFRANGE_REPEAT (351-448): truncation-toward-zero phase wrap, then a clamp-to-start guard.
            double range = l[n - 1] - l[0];
            double d = t - l[0];
            int k = (int) (d / range);                       // d2i truncation
            t = (k > 0) ? (t - k * range) : (t + (-k + 1) * range);
            if (t < l[0] || t >= l[n - 1]) t = l[0];         // 414-448
        }
        // LINEAR interpolation (505-595).
        int i = indexOf(l, t);
        if (i == n - 1) {                                    // top node (action != EXTRAPOLATE) -> g[n-1]
            return g[n - 1];
        }
        return g[i] + (g[i + 1] - g[i]) * (t - l[i]) / (l[i + 1] - l[i]);
    }

    /** indexOf(t): index of greatest arg &lt;= t (binarySearch then -i-2), clamped &gt;= 0. */
    static int indexOf(double[] l, double t) {
        int j = java.util.Arrays.binarySearch(l, t);
        if (j < 0) {
            j = -j - 2;
            if (j < 0) j = 0;
        }
        return j;
    }
}
