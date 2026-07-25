package energy.lux.loader;

import energy.lux.model.*;

import com.anylogic.engine.TextFile;
import com.anylogic.engine.Utilities;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static com.anylogic.engine.UtilitiesCollection.findAll;

import com.zenmo.zummon.companysurvey.Survey;
import com.zenmo.zummon.companysurvey.Address;
import com.zenmo.zummon.companysurvey.PandID;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

import energy.lux.model.*;
import org.apache.commons.lang3.tuple.Triple;

/**
 * The survey company heat and gas carrier (P5): the {@code f_heatingSurveyCompany} block of the loader.
 * Lifted out of {@link HeadlessLoader} unchanged (issue #10).
 *
 * <p><b>Where the name comes from:</b> the AnyLogic function {@code f_heatingSurveyCompany}
 * (_alp/Agents/Zero_Loader/Code/Functions.xml).
 *
 * <p>Pure move: every member below is byte-identical to the text it had in {@code HeadlessLoader}, apart from
 * the {@code loader.} qualifier on state that stayed behind. Rename freely.
 */
final class HeatingSurveyCompany {

    private final HeadlessLoader loader;

    HeatingSurveyCompany(HeadlessLoader loader) {
        this.loader = loader;
    }

    // ============================================================= P5: survey heat/gas carrier =============

    /**
     * f_heatingSurveyCompany (Functions.java:3848) — NEW. Dispatcher for the survey heat carrier: resolve the
     * heating type, then either the CUSTOM guard (throws) or build heat/gas profiles + a heat asset. Mirrors the
     * source exactly incl. the thermal-storage no-op TODO and the ghost flag.
     */
    OL_GridConnectionHeatingType f_heatingSurveyCompany(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
        OL_GridConnectionHeatingType heatingType = f_getHeatingTypeSurvey(engineGC, surveyGC);
        if (heatingType == OL_GridConnectionHeatingType.CUSTOM) {
            f_addCustomHeatingSetup(engineGC, surveyGC);
        } else {
            Double peakHeatConsumption_kW = f_createSurveyHeatProfiles(engineGC, surveyGC, heatingType);
            if (peakHeatConsumption_kW != null) {
                loader.heatAssets.f_addHeatAsset(engineGC, heatingType, peakHeatConsumption_kW);
            }
            if (surveyGC.getStorage() != null && surveyGC.getStorage().getHasThermalStorage() != null) {
                // TODO thermal storage (commented out in source, no-op)
            }
            boolean isGhost = heatingType != OL_GridConnectionHeatingType.NONE && peakHeatConsumption_kW == null;
            engineGC.f_addHeatManagement(heatingType, isGhost);
        }
        return heatingType;
    }

    /**
     * f_getHeatingTypeSurvey (Functions.java:1235) — NEW. Maps the survey {@code HeatingType} list to the engine
     * {@link OL_GridConnectionHeatingType}. Verbatim: size&gt;1 only recognises GAS_BOILER + (HYBRID|ELECTRIC)
     * heatpump -&gt; HYBRID_HEATPUMP; size==1 switches the single type; size==0 with gas -&gt; GAS_BURNER else NONE;
     * an unresolved value falls through to CUSTOM. Keeps the default-throw on an unknown single type.
     */
    private OL_GridConnectionHeatingType f_getHeatingTypeSurvey(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
        OL_GridConnectionHeatingType heatingType = null;
        if (surveyGC.getHeat().getHeatingTypes().size() > 1) {
            if (surveyGC.getHeat().getHeatingTypes().size() == 2) {
                if (surveyGC.getHeat().getHeatingTypes().contains(com.zenmo.zummon.companysurvey.HeatingType.GAS_BOILER)) {
                    if (surveyGC.getHeat().getHeatingTypes().contains(com.zenmo.zummon.companysurvey.HeatingType.HYBRID_HEATPUMP)
                            || surveyGC.getHeat().getHeatingTypes().contains(com.zenmo.zummon.companysurvey.HeatingType.ELECTRIC_HEATPUMP)) {
                        heatingType = OL_GridConnectionHeatingType.HYBRID_HEATPUMP;
                    }
                }
            }
        } else if (surveyGC.getHeat().getHeatingTypes().size() == 1) {
            switch (surveyGC.getHeat().getHeatingTypes().get(0)) {
                case GAS_BOILER:
                    heatingType = OL_GridConnectionHeatingType.GAS_BURNER;
                    break;
                case HYBRID_HEATPUMP:
                    heatingType = OL_GridConnectionHeatingType.HYBRID_HEATPUMP;
                    break;
                case ELECTRIC_HEATPUMP:
                    heatingType = OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP;
                    break;
                case DISTRICT_HEATING:
                    heatingType = OL_GridConnectionHeatingType.DISTRICTHEAT;
                    break;
                case COMBINED_HEAT_AND_POWER:
                    heatingType = OL_GridConnectionHeatingType.GAS_CHP;
                    break;
                case OTHER:
                    heatingType = OL_GridConnectionHeatingType.CUSTOM;
                    break;
                default:
                    throw new RuntimeException("Incorrect heating: " + surveyGC.getHeat().getHeatingTypes().get(0) + " detected for '" + engineGC.p_ownerID + "'");
            }
        } else if (surveyGC.getHeat().getHeatingTypes().size() == 0) {
            if ((surveyGC.getNaturalGas().getAnnualDelivery_m3() != null && surveyGC.getNaturalGas().getAnnualDelivery_m3() > 0)
                    || (surveyGC.getNaturalGas().getHourlyDelivery_m3() != null && surveyGC.getNaturalGas().getHourlyDelivery_m3().hasNumberOfValuesForOneYear())) {
                heatingType = OL_GridConnectionHeatingType.GAS_BURNER;
            } else {
                heatingType = OL_GridConnectionHeatingType.NONE;
            }
        }
        if (heatingType == null) {
            heatingType = OL_GridConnectionHeatingType.CUSTOM;
        }
        return heatingType;
    }

    /**
     * f_createSurveyHeatProfiles (Functions.java:3883) — NEW. Verbatim switch on gas-connection presence and
     * heating type. Returns the peak heat power (kW) sizing the heat asset, or null when no heat asset is created
     * (pure gas-demand profile, NONE, or a ghost). The {@code getEan().equals("123456789012345678")} sentinel is
     * kept. Uses the RECONSTRUCTED {@link #f_createCurrentElectricityEA()} gate (see that method).
     */
    private Double f_createSurveyHeatProfiles(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC, OL_GridConnectionHeatingType heatingType) {
        if (surveyGC.getNaturalGas().checkHasConnection()) {
            switch (heatingType) {
                case HYBRID_HEATPUMP:
                    if (!loader.surveyCompanies.f_createCurrentElectricityEA() && (engineGC.v_hasQuarterHourlyValues || f_surveyHasGasData(surveyGC))) {
                        f_createGasProfileFromSurvey(engineGC, surveyGC);
                        return null;
                    } else {
                        return f_createHeatProfileFromEstimates(engineGC);
                    }
                case GAS_BURNER:
                case GAS_CHP:
                    return f_createHeatProfileFromGasSurvey(engineGC, surveyGC, heatingType);
                default:
                    if (surveyGC.getNaturalGas().getPercentageUsedForHeating() != null && surveyGC.getNaturalGas().getPercentageUsedForHeating() != 0.0) {
                        if (surveyGC.getNaturalGas().getEan().equals("123456789012345678")) {
                            return null;
                        }
                        throw new RuntimeException("Gas data used for heating in survey, but no corresponding heating type");
                    } else {
                        f_createGasProfileFromSurvey(engineGC, surveyGC);
                        return null;
                    }
            }
        } else if (heatingType == OL_GridConnectionHeatingType.DISTRICTHEAT || heatingType == OL_GridConnectionHeatingType.LT_DISTRICTHEAT) {
            return f_createHeatProfileFromSurvey(engineGC, surveyGC);
        } else if (heatingType == OL_GridConnectionHeatingType.NONE) {
            return null;
        } else {
            if (!loader.surveyCompanies.f_createCurrentElectricityEA() && engineGC.v_hasQuarterHourlyValues) {
                if (heatingType == OL_GridConnectionHeatingType.HYBRID_HEATPUMP) {
                    return null;
                }
                if (heatingType == OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP) {
                    return null;
                }
            }
            return f_createHeatProfileFromEstimates(engineGC);
        }
    }

    /** f_surveyHasGasData (Functions.java:3935) — NEW. True when the survey carries an annual gas total &gt; 0 or a
     *  full-year hourly gas TimeSeries. */
    private boolean f_surveyHasGasData(com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
        if (surveyGC.getNaturalGas().getAnnualDelivery_m3() != null && surveyGC.getNaturalGas().getAnnualDelivery_m3() > 0) {
            return true;
        } else if (surveyGC.getNaturalGas().getHourlyDelivery_m3() != null && surveyGC.getNaturalGas().getHourlyDelivery_m3().hasNumberOfValuesForOneYear()) {
            return true;
        } else {
            return false;
        }
    }

    // ------------------------------------------------------------------ P5 gas (METHANE) leaves

    /**
     * f_createGasProfileFromSurvey (Functions.java:4065) — NEW. METHANE. Dispatch: hourly gas TS -&gt; from TS;
     * else annual gas total &gt; 0 -&gt; from annual; else from floor-area estimate.
     */
    private void f_createGasProfileFromSurvey(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
        if (surveyGC.getNaturalGas().getHourlyDelivery_m3() != null && surveyGC.getNaturalGas().getHourlyDelivery_m3().hasNumberOfValuesForOneYear()) {
            f_createGasProfileFromGasTS(engineGC, surveyGC);
        } else if (surveyGC.getNaturalGas().getAnnualDelivery_m3() != null && surveyGC.getNaturalGas().getAnnualDelivery_m3() > 0) {
            double yearlyGasDelivery_m3 = surveyGC.getNaturalGas().getAnnualDelivery_m3();
            f_createGasProfileFromAnnualGasTotal(engineGC, yearlyGasDelivery_m3);
        } else {
            f_createGasProfileFromEstimates(engineGC);
        }
    }

    /**
     * f_createGasProfileFromGasTS (Functions.java:3948) — NEW. METHANE. Builds a per-GC METHANE {@link J_EAProfile}
     * from the hourly gas TimeSeries. Bug-faithful: {@code profile_kW} is computed then DISCARDED, and the RAW
     * m3 array (not the kW array) is what is passed to the engine profile.
     */
    private void f_createGasProfileFromGasTS(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
        double[] profile_m3pqh = loader.surveyCompanies.f_timeSeriesToQuarterHourlyDoubleArray(surveyGC.getNaturalGas().getHourlyDelivery_m3());
        Utilities.traceln("Gas data array length: %s", profile_m3pqh.length);
        double dataTimeStep_h = 0.25;
        double[] a_arguments_hr = new double[profile_m3pqh.length];
        for (int i = 0; i < profile_m3pqh.length; i++) {
            a_arguments_hr[i] = i * dataTimeStep_h;
        }
        double yearlyGasDelivery_m3pa = Arrays.stream(profile_m3pqh).sum();
        String energyAssetName = engineGC.p_ownerID + " custom gas profile";
        @SuppressWarnings("unused")
        double[] profile_kW = LUXMath.multiplyArray(profile_m3pqh, loader.avgc_data.p_gas_kWhpm3); // computed then DISCARDED (bug, keep faithful)
        J_ProfilePointer profilePointer = loader.createEngineProfile(energyAssetName, a_arguments_hr, profile_m3pqh, OL_ProfileUnits.KWHPQUARTERHOUR); // passes RAW m3 array, not profile_kW (bug)
        J_EAProfile j_ea = new J_EAProfile(engineGC, OL_EnergyCarriers.METHANE, profilePointer, null, loader.energyModel.p_timeParameters);
        j_ea.setEnergyAssetName(energyAssetName);
        if (engineGC.p_owner.p_detailedCompany) {
            loader.p_remainingTotals.adjustRemainingGasDeliveryCompanies_m3(engineGC, -yearlyGasDelivery_m3pa);
        }
    }

    /**
     * f_createGasProfileFromAnnualGasTotal (Functions.java:4027) — NEW. METHANE. Annual gas m3 -&gt; METHANE_DEMAND
     * consumption on the default building-heat profile. Distinct from the HEAT-carrier
     * {@link #f_createHeatProfileFromAnnualGasTotal} (overloaded name in source, split here by arity).
     */
    private void f_createGasProfileFromAnnualGasTotal(GridConnection engineGC, double yearlyGasDelivery_m3) {
        double yearlyGasConsumption_kWh = yearlyGasDelivery_m3 * loader.avgc_data.p_gas_kWhpm3;
        String profileName = "default_building_heat_demand_fr";
        J_ProfilePointer buildingHeatConsumptionProfile = loader.energyModel.f_findProfile(profileName);
        new J_EAConsumption(engineGC, OL_EnergyAssetType.METHANE_DEMAND, profileName, yearlyGasConsumption_kWh, OL_EnergyCarriers.METHANE, loader.energyModel.p_timeParameters, buildingHeatConsumptionProfile);
        if (engineGC.p_owner.p_detailedCompany) {
            loader.p_remainingTotals.adjustRemainingGasDeliveryCompanies_m3(engineGC, -yearlyGasDelivery_m3);
        }
    }

    /**
     * f_createGasProfileFromEstimates (Functions.java:4184) — NEW. METHANE. Floor-area * avg gas intensity, then
     * annual-total. Bug-faithful: this subtracts from the gas pool AND the delegate
     * {@link #f_createGasProfileFromAnnualGasTotal} subtracts AGAIN -&gt; DOUBLE subtraction (keep faithful).
     */
    private void f_createGasProfileFromEstimates(GridConnection engineGC) {
        double yearlyGasDelivery_m3 = engineGC.p_floorSurfaceArea_m2 * loader.avgc_data.p_avgCompanyGasConsumption_m3pm2;
        f_createGasProfileFromAnnualGasTotal(engineGC, yearlyGasDelivery_m3); // also adjusts the pool ...
        if (engineGC.p_owner.p_detailedCompany) {
            loader.p_remainingTotals.adjustRemainingGasDeliveryCompanies_m3(engineGC, -yearlyGasDelivery_m3); // ... and this adjusts AGAIN -> DOUBLE subtraction (bug, keep faithful)
        }
    }

    // ------------------------------------------------------------------ P5 heat (HEAT) leaves

    /**
     * f_createHeatProfileFromGasSurvey (Functions.java:4079) — NEW. HEAT. Dispatch on gas data shape: hourly gas
     * TS -&gt; heat-from-TS; annual gas total -&gt; heat-from-annual (with the gas-used-for-heating ratio); else
     * floor-area estimate. Returns peak heat power (kW).
     */
    private double f_createHeatProfileFromGasSurvey(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC, OL_GridConnectionHeatingType heatingType) {
        if (surveyGC.getNaturalGas().getHourlyDelivery_m3() != null && surveyGC.getNaturalGas().getHourlyDelivery_m3().hasNumberOfValuesForOneYear()) {
            return f_createHeatProfileFromGasTS(engineGC, surveyGC, heatingType);
        } else if (surveyGC.getNaturalGas().getAnnualDelivery_m3() != null && surveyGC.getNaturalGas().getAnnualDelivery_m3() > 0) {
            double yearlyGasDelivery_m3 = surveyGC.getNaturalGas().getAnnualDelivery_m3();
            double ratioGasUsedForHeating = f_getRatioGasUsedForHeating(surveyGC);
            return loader.surveyCompanies.f_createHeatProfileFromAnnualGasTotal(engineGC, heatingType, yearlyGasDelivery_m3, ratioGasUsedForHeating);
        } else {
            return f_createHeatProfileFromEstimates(engineGC);
        }
    }

    /**
     * f_createHeatProfileFromGasTS (Functions.java:4094) — NEW. HEAT. Builds a per-GC HEAT {@link J_EAProfile} from
     * the hourly gas TS scaled by gas-to-heat efficiency and the gas-used-for-heating ratio. Bug-faithful: the
     * return is {@code max(profile_m3pqh)/0.25} — the RAW m3 peak, NOT the kWh heat peak (keep faithful).
     */
    private double f_createHeatProfileFromGasTS(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC, OL_GridConnectionHeatingType heatingType) {
        double[] profile_m3pqh = loader.surveyCompanies.f_timeSeriesToQuarterHourlyDoubleArray(surveyGC.getNaturalGas().getHourlyDelivery_m3());
        double dataTimeStep_h = 0.25;
        double[] a_arguments_hr = new double[profile_m3pqh.length];
        for (int i = 0; i < profile_m3pqh.length; i++) {
            a_arguments_hr[i] = i * dataTimeStep_h;
        }
        double yearlyGasDelivery_m3pa = Arrays.stream(profile_m3pqh).sum();
        String energyAssetName = engineGC.p_ownerID + " custom building heat profile";
        double gasToHeatEfficiency = loader.surveyCompanies.f_getGasToHeatEfficiency(heatingType);
        double ratioGasUsedForHeating = f_getRatioGasUsedForHeating(surveyGC);
        double[] profile_kWhpqh = LUXMath.multiplyArray(profile_m3pqh, loader.avgc_data.p_gas_kWhpm3 * gasToHeatEfficiency * ratioGasUsedForHeating);
        J_ProfilePointer profilePointer = loader.createEngineProfile(energyAssetName, a_arguments_hr, profile_kWhpqh, OL_ProfileUnits.KWHPQUARTERHOUR);
        J_EAProfile j_ea = new J_EAProfile(engineGC, OL_EnergyCarriers.HEAT, profilePointer, null, loader.energyModel.p_timeParameters);
        j_ea.setEnergyAssetName(energyAssetName);
        if (engineGC.p_owner.p_detailedCompany) {
            loader.p_remainingTotals.adjustRemainingGasDeliveryCompanies_m3(engineGC, -yearlyGasDelivery_m3pa);
        }
        return com.anylogic.engine.UtilitiesArray.max(profile_m3pqh) / dataTimeStep_h; // RAW m3 peak/0.25, NOT the kWh heat peak (bug, keep faithful)
    }

    /**
     * f_createHeatProfileFromSurvey (Functions.java:4295) — NEW. HEAT (district-heat path). Dispatch: heat delivery
     * TS -&gt; heat-from-TS; else annual district-heat GJ -&gt; kWh (*277.777778) * DH efficiency -&gt; annual-total;
     * else floor-area estimate.
     */
    private double f_createHeatProfileFromSurvey(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
        if (surveyGC.getHeat() != null && surveyGC.getHeat().getHeatDeliveryTimeSeries_kWh() != null) {
            return f_createHeatProfileFromHeatTS(engineGC, surveyGC);
        } else if (surveyGC.getHeat() != null && surveyGC.getHeat().getAnnualDistrictHeatingDelivery_GJ() != null) {
            double yearlyHeatDelivery_kWh = surveyGC.getHeat().getAnnualDistrictHeatingDelivery_GJ() * 277.777778;
            double yearlyHeatConsumption_kWh = yearlyHeatDelivery_kWh * loader.avgc_data.p_avgEfficiencyDistrictHeatingDeliverySet_fr;
            return f_createHeatProfileFromAnnualHeatTotal(engineGC, yearlyHeatConsumption_kWh);
        } else {
            return f_createHeatProfileFromEstimates(engineGC);
        }
    }

    /**
     * f_createHeatProfileFromHeatTS (Functions.java:4201) — NEW. HEAT. Builds a per-GC HEAT {@link J_EAProfile}
     * from the quarter-hourly heat-delivery TS scaled by the DH efficiency. Verbatim: a series with &lt; 10_000
     * points throws (the &gt;10000 branch is the only assumed-quarter-hourly path).
     */
    private double f_createHeatProfileFromHeatTS(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
        String energyAssetName = engineGC.p_ownerID + " custom heat profile";
        double[] profile_kWhpqh = loader.surveyCompanies.f_timeSeriesToQuarterHourlyDoubleArray(surveyGC.getHeat().getHeatDeliveryTimeSeries_kWh());
        double[] a_arguments_hr;
        double dataTimeStep_h;
        if (profile_kWhpqh.length > 10000) {
            dataTimeStep_h = 0.25;
            a_arguments_hr = new double[profile_kWhpqh.length];
            for (int i = 0; i < profile_kWhpqh.length; i++) {
                a_arguments_hr[i] = i * dataTimeStep_h;
            }
        } else {
            throw new RuntimeException("Assumed heatprofile was quarter-hourly, but it has less than 10_000 datapoints!");
        }
        profile_kWhpqh = LUXMath.multiplyArray(profile_kWhpqh, loader.avgc_data.p_avgEfficiencyDistrictHeatingDeliverySet_fr);
        J_ProfilePointer profilePointer = loader.createEngineProfile(energyAssetName, a_arguments_hr, profile_kWhpqh, OL_ProfileUnits.KWHPQUARTERHOUR);
        J_EAProfile j_ea = new J_EAProfile(engineGC, OL_EnergyCarriers.HEAT, profilePointer, null, loader.energyModel.p_timeParameters);
        j_ea.setEnergyAssetName(energyAssetName);
        return com.anylogic.engine.UtilitiesArray.max(profile_kWhpqh) / dataTimeStep_h;
    }

    /**
     * f_createHeatProfileFromAnnualHeatTotal (Functions.java:4285) — NEW. HEAT. Annual heat kWh -&gt; HEAT_DEMAND
     * consumption on the default building-heat profile. Returns peak heat power (kW).
     */
    private double f_createHeatProfileFromAnnualHeatTotal(GridConnection engineGC, double yearlyConsumptionHeat_kWh) {
        String profileName = "default_building_heat_demand_fr";
        J_ProfilePointer profilePointer = loader.energyModel.f_findProfile(profileName);
        new J_EAConsumption(engineGC, OL_EnergyAssetType.HEAT_DEMAND, profileName, yearlyConsumptionHeat_kWh, OL_EnergyCarriers.HEAT, loader.energyModel.p_timeParameters, profilePointer);
        return yearlyConsumptionHeat_kWh * com.anylogic.engine.UtilitiesArray.max(profilePointer.getAllValues()) / loader.energyModel.p_timeParameters.getTimeStep_h();
    }

    /**
     * f_createHeatProfileFromEstimates (Functions.java:4194) — NEW. HEAT. Floor-area * avg gas intensity -&gt; kWh
     * heat, then annual-heat-total. Returns peak heat power (kW).
     */
    private double f_createHeatProfileFromEstimates(GridConnection engineGC) {
        double yearlyGasConsumption_m3 = engineGC.p_floorSurfaceArea_m2 * loader.avgc_data.p_avgCompanyGasConsumption_m3pm2;
        double yearlyHeatConsumption_kWh = yearlyGasConsumption_m3 * loader.avgc_data.p_gas_kWhpm3;
        return f_createHeatProfileFromAnnualHeatTotal(engineGC, yearlyHeatConsumption_kWh);
    }

    /** f_getRatioGasUsedForHeating (Functions.java:4174) — NEW. percentageUsedForHeating/100.0, or 1.0 when null. */
    private double f_getRatioGasUsedForHeating(com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
        if (surveyGC.getNaturalGas().getPercentageUsedForHeating() != null) {
            return surveyGC.getNaturalGas().getPercentageUsedForHeating() / 100.0;
        } else {
            return 1.0;
        }
    }

    /** f_addCustomHeatingSetup (Functions.java:4359) — NEW. Real guard: CUSTOM heating must be overridden by a
     *  model-specific subclass; headless has none, so it throws (verbatim). */
    private double f_addCustomHeatingSetup(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
        throw new RuntimeException("HeatingType is CUSTOM. You must override the function: f_addCustomHeatingSetup!");
    }
}
