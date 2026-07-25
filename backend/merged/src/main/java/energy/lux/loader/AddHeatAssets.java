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
 * Residential heat: space heat, hot water, cooking and the heat assets themselves - the
 * {@code f_addHeatAssetsToHouses} / {@code f_addHeatAsset} block of the loader. Lifted out of
 * {@link HeadlessLoader} unchanged (issue #10).
 *
 * <p><b>Where the name comes from:</b> the AnyLogic functions {@code f_addHeatAssetsToHouses} and
 * {@code f_addHeatAsset} (_alp/Agents/Zero_Loader/Code/Functions.xml), in the canvas group labelled
 * "Add EA functions" (_alp/Agents/Zero_Loader/Levels/Level.level.xml).
 *
 * <p>{@code f_addHeatAsset} is shared: {@link CreateSurveyCompanies} and {@link HeatingSurveyCompany} call it
 * too, which is why it is package-private here.
 *
 * <p>Pure move: every member below is byte-identical to the text it had in {@code HeadlessLoader}, apart from
 * the {@code loader.} qualifier on state that stayed behind. Rename freely.
 */
final class AddHeatAssets {

    private final HeadlessLoader loader;

    AddHeatAssets(HeadlessLoader loader) {
        this.loader = loader;
    }

    // ------------------------------------------------------------------ residential HEAT (Phase 2b)

    /**
     * f_addHeatAssetsToHouses (Functions.java:5006): the residential spaceheating/DHW/cooking attach. NON-PBL
     * branch only — Woonwijk hardcodes {@code use_pbl_data=false}, so {@code house.p_PBLParameters} is always
     * null (the PBL demand-lookup path is deferred with the PBL run; BUSINESSPARK has no houses). Draw order on
     * the shared LoaderRandom stream, BEFORE PV + the car chain (the documented RNG shift): gas
     * [{@code uniform}, only if gasDemand==null] -&gt; residents [{@code uniform_discr(1,5)}] -&gt; cooking
     * [{@code uniform_discr(70,130)}, only if the gas-derived cooking share &le; 0] -&gt; heating prefs
     * [{@code randomTrue}+3-7 draws] -&gt; building model [0-2 {@code uniform}, only on NONE/UNKNOWN insulation]
     * -&gt; DHW [0 draws for Woonwijk, empty pool]. VOID in the source (double return, no return statement).
     * For Woonwijk (all houses HR/GAS + gas non-null) this adds METHANE (gas burner input + gas hob) + HEAT
     * (space heating + hot water), NO electricity.
     */
    void f_addHeatAssetsToHouses(GCHouse house, Double gasDemand_m3pa, OL_GridConnectionHeatingType heatingType, OL_HouseholdCookingMethod cookingType) {
        // Add building heat model and asset
        double annualNaturalGasConsumption_kwhpa;
        if (gasDemand_m3pa != null) {
            annualNaturalGasConsumption_kwhpa = gasDemand_m3pa * loader.avgc_data.p_gas_kWhpm3;
        } else {
            annualNaturalGasConsumption_kwhpa = loader.random.uniform(loader.avgc_data.p_avgHouseGasConsumption_m3_yr - loader.avgc_data.p_maxAvgHouseGasConsumptionOffset_m3pa,
                    loader.avgc_data.p_avgHouseGasConsumption_m3_yr + loader.avgc_data.p_maxAvgHouseGasConsumptionOffset_m3pa)
                    * loader.avgc_data.p_gas_kWhpm3;
        }

        double spaceHeatingDemand_kwhpa;
        double hotWaterDemand_kWhpa;
        double cookingDemand_kWhpa;
        int numberOfResidents = 0;
        if (house.p_PBLParameters != null) {
            // PBL demand path (f_getPBLObject_* / f_getSpaceHeatingDemand_PBL_kWh / f_getNumberOfResidents_PBL)
            // NOT ported: Woonwijk use_pbl_data=false -> p_PBLParameters always null -> unreachable. Deferred
            // with the PBL run. Fail loudly if a PBL house ever appears.
            throw new UnsupportedOperationException("PBL residential heat path not ported (use_pbl_data=false; p_PBLParameters should be null)");
        } else {
            numberOfResidents = f_estimateHouseNmbrResidents();

            spaceHeatingDemand_kwhpa = annualNaturalGasConsumption_kwhpa * loader.avgc_data.p_avgSpaceHeatingTotalGasConsumptionShare_fr;
            hotWaterDemand_kWhpa = annualNaturalGasConsumption_kwhpa * loader.avgc_data.p_avgDHWTotalGasConsumptionShare_fr;
            cookingDemand_kWhpa = annualNaturalGasConsumption_kwhpa * loader.avgc_data.p_avgCookingTotalGasConsumptionShare_fr;

            if (cookingDemand_kWhpa <= 0) { // If still 0 -> no gas consumption in house, make estimation for cooking
                cookingDemand_kWhpa = f_estimateHouseCookingDemand_kWh();
            }
        }

        // Get the house heating preferences
        J_HeatingPreferences heatingPreferences = f_getHouseHeatingPreferences();

        f_addBuildingHeatModel(house, house.p_floorSurfaceArea_m2, spaceHeatingDemand_kwhpa, heatingPreferences);

        // Add hot water demand
        double maxHotWaterDemand_kW = 0;
        if (hotWaterDemand_kWhpa > 0) {
            maxHotWaterDemand_kW = f_addHotWaterDemand(house, hotWaterDemand_kWhpa, numberOfResidents);
        }

        // Add cooking demand
        if (cookingType == null || cookingType == OL_HouseholdCookingMethod.UNKNOWN) {
            cookingType = loader.avgc_data.p_avgHouseCookingMethod;
        }
        f_addCookingAsset(house, cookingType, cookingDemand_kWhpa);

        // Determine required heating capacity for the heating asset
        double maximalTemperatureDifference_K = 30.0; // Approximation
        double maxHeatOutputPower_kW = house.p_BuildingThermalAsset.getLossFactor_WpK() * maximalTemperatureDifference_K / 1000 + maxHotWaterDemand_kW;

        // Check if heating type is known: Else: take avgc
        if (heatingType == null || heatingType == OL_GridConnectionHeatingType.UNKNOWN) {
            heatingType = loader.avgc_data.p_avgHouseHeatingMethod;
        }

        // Add heating asset
        f_addHeatAsset(house, heatingType, maxHeatOutputPower_kW);

        // Add heating management and set the heating preferences
        house.f_addHeatManagement(heatingType, false);
        house.f_setHeatingPreferences(heatingPreferences);

        // For calibrating AVG data PBL loss factor
        loader.totalSpaceHeatDemand_kwhpa += spaceHeatingDemand_kwhpa;
    }

    /** f_estimateHouseNmbrResidents (Functions.java:5088): uniform_discr(1,5). */
    private int f_estimateHouseNmbrResidents() {
        return loader.random.uniformDiscr(1, 5);
    }

    /** f_estimateHouseCookingDemand_kWh (Functions.java:5094): uniform_discr(70,130) kWh (only when the
     *  gas-derived cooking share is &le; 0 — not hit for Woonwijk, gas is non-null). */
    private double f_estimateHouseCookingDemand_kWh() {
        return loader.random.uniformDiscr(70, 130);
    }

    /**
     * f_getHouseHeatingPreferences (Functions.java:3530): draws {@code randomTrue(0.5)} then 3-7
     * {@code uniform_discr} setpoints across three regimes (morning 50% / all-day 25% / afternoon-evening 25%).
     * Left-to-right operand evaluation preserves the two-draw order of {@code uniform_discr(a,b) +
     * uniform_discr(0,4)/4.0}.
     */
    private J_HeatingPreferences f_getHouseHeatingPreferences() {
        double nightTimeSetPoint_degC = 18;
        double dayTimeSetPoint_degC = 20;
        double startOfDayTime_h = 8;
        double startOfNightTime_h = 23;

        if (loader.random.randomTrue(0.5)) { // 50% kans op ochtend ritme
            nightTimeSetPoint_degC = loader.random.uniformDiscr(12, 18);
            dayTimeSetPoint_degC = loader.random.uniformDiscr(18, 24);
            startOfDayTime_h = loader.random.uniformDiscr(5, 10) + loader.random.uniformDiscr(0, 4) / 4.0;
            startOfNightTime_h = loader.random.uniformDiscr(21, 23);
        } else if (loader.random.randomTrue(0.5)) { // 25% kans op hele dag aan
            nightTimeSetPoint_degC = loader.random.uniformDiscr(18, 21);
            dayTimeSetPoint_degC = nightTimeSetPoint_degC;
            startOfDayTime_h = -1;
            startOfNightTime_h = 25;
        } else { // 25% kans op smiddags/savonds aan
            nightTimeSetPoint_degC = loader.random.uniformDiscr(14, 18);
            dayTimeSetPoint_degC = loader.random.uniformDiscr(18, 24);
            startOfDayTime_h = loader.random.uniformDiscr(14, 16) + loader.random.uniformDiscr(0, 4) / 4.0;
            startOfNightTime_h = loader.random.uniformDiscr(21, 23);
        }

        double maxComfortTemperature_degC = dayTimeSetPoint_degC + 2;
        double windowOpenSetpoint_degC = maxComfortTemperature_degC + 1; // Hardcoded offset of +1, prevents OffPeakHeating extra ventilation
        double minComfortTemperature_degC = dayTimeSetPoint_degC - 2;

        return new J_HeatingPreferences(startOfDayTime_h, startOfNightTime_h, dayTimeSetPoint_degC, nightTimeSetPoint_degC, maxComfortTemperature_degC, minComfortTemperature_degC, windowOpenSetpoint_degC);
    }

    /**
     * f_addBuildingHeatModel (Functions.java:3295): builds {@code parentGC.p_BuildingThermalAsset} (J_EABuilding).
     * Loss factor from heatDemand (when &gt;0, the Woonwijk path — gas non-null) else an insulation-label lookup
     * (NONE/UNKNOWN -&gt; {@code uniform(B,G)}*area); cooldown period from the label (NONE/UNKNOWN -&gt;
     * {@code uniform(B,G)} — hit for the 307/705 UNKNOWN-insulation houses). VOID in the source.
     */
    private void f_addBuildingHeatModel(GridConnection parentGC, double floorArea_m2, Double heatDemand_kwhpa, J_HeatingPreferences heatingPreferences) {
        double maxPowerHeat_kW = 1000;              // high enough not to limit heat transfer; only used in ratio-of-capacity step
        double lossFactor_WpK;
        double initialTemp_degC = heatingPreferences.getCurrentPreferedTemperatureSetpoint_degC(0);
        double buildingCooldownPeriod_hr;
        double heatCapacity_JpK;
        double solarAbsorptionFactor_m2;

        // Determine the heat loss factor based on yearly energy consumption for heating or energyLabel
        if (heatDemand_kwhpa != null && heatDemand_kwhpa > 0) {
            lossFactor_WpK = heatDemand_kwhpa / loader.avgc_data.p_PBL_HeatingLossFactor_fr;
        } else {
            switch (parentGC.p_insulationLabel) {
                case NONE:
                case UNKNOWN:
                    lossFactor_WpK = loader.random.uniform(loader.avgc_data.map_insulationLabel_lossfactorPerFloorSurface_WpKm2.get(OL_GridConnectionInsulationLabel.B), loader.avgc_data.map_insulationLabel_lossfactorPerFloorSurface_WpKm2.get(OL_GridConnectionInsulationLabel.G)) * floorArea_m2;
                    break;
                default:
                    lossFactor_WpK = loader.avgc_data.map_insulationLabel_lossfactorPerFloorSurface_WpKm2.get(parentGC.p_insulationLabel) * floorArea_m2;
            }
        }

        // Determine the solar absorption factor_m2 based on floor surface.
        solarAbsorptionFactor_m2 = floorArea_m2 * loader.avgc_data.p_solarAbsorptionFloorSurfaceScalingFactor_fr;

        // Determine the heat capacity of the building based on a cooldown period
        // Cooldown timescale as approximately 'measured' on an energy label A, free-standing, wooden house.
        // Modern, terraced and stone houses might have longer cooldown timescale. (meaning it can more
        // effectively buffer heat)
        // (original comment on AVGC_data.p_buildingDefaultCooldownTimescale_hr, an agent parameter no AnyLogic
        //  code ever reads - map_insulationLabel_cooldownPeriod_hr below is what the model actually uses.)
        switch (parentGC.p_insulationLabel) {
            case NONE:
            case UNKNOWN:
                buildingCooldownPeriod_hr = loader.random.uniform(loader.avgc_data.map_insulationLabel_cooldownPeriod_hr.get(OL_GridConnectionInsulationLabel.B), loader.avgc_data.map_insulationLabel_cooldownPeriod_hr.get(OL_GridConnectionInsulationLabel.G));
                break;
            default:
                buildingCooldownPeriod_hr = loader.avgc_data.map_insulationLabel_cooldownPeriod_hr.get(parentGC.p_insulationLabel);
        }

        double secondsPerHour = 3600;
        heatCapacity_JpK = lossFactor_WpK * secondsPerHour * buildingCooldownPeriod_hr; // as a function of LossFactor_WpK and cooldownTimescale_h
        parentGC.p_BuildingThermalAsset = new J_EABuilding(parentGC, maxPowerHeat_kW, lossFactor_WpK, loader.energyModel.p_timeParameters, initialTemp_degC, heatCapacity_JpK, solarAbsorptionFactor_m2);
        // Interior/exterior heat buffers left off (source has them commented out).
    }

    /** f_addHotWaterDemand (Functions.java:3278): DHW as a HEAT demand. Pool profile via f_getDHWProfile (null
     *  for Woonwijk -&gt; empty pool) -&gt; the default_house_hot_water_demand_fr J_EAConsumption (HEAT). Returns
     *  peak consumption kW (fed into the heating-asset sizing). double return in the source. */
    private double f_addHotWaterDemand(GridConnection GC, double yearlyHWD_kWh, int numberOfResidents) {
        if (yearlyHWD_kWh <= 0) {
            throw new RuntimeException("Trying to create a DHW asset, without specifying the yearly energy consumption");
        }
        J_ProfilePointer pp = f_getDHWProfile(numberOfResidents);
        if (pp == null) {
            pp = loader.energyModel.f_findProfile("default_house_hot_water_demand_fr");
            J_EAConsumption profile = new J_EAConsumption(GC, OL_EnergyAssetType.HOT_WATER_CONSUMPTION, "default_house_hot_water_demand_fr", yearlyHWD_kWh, OL_EnergyCarriers.HEAT, loader.energyModel.p_timeParameters, pp);
            return profile.getPeakConsumptionPower_kW();
        } else {
            J_EAProfile profile = new J_EAProfile(GC, OL_EnergyCarriers.HEAT, pp, OL_AssetFlowCategories.hotWaterConsumption_kW, loader.energyModel.p_timeParameters);
            return profile.getPeakConsumptionPower_kW();
        }
    }

    /** f_addCookingAsset (Functions.java:3251): GAS -&gt; GAS_HOB/METHANE, ELECTRIC -&gt; ELECTRIC_HOB/ELECTRICITY,
     *  NONE -&gt; no asset. Uses the default_house_cooking_demand_fr profile. VOID in the source. Woonwijk is all
     *  GAS -&gt; METHANE cooking load. */
    private void f_addCookingAsset(GCHouse GC, OL_HouseholdCookingMethod cookingType, double yearlyCookingDemand_kWh) {
        if (cookingType != OL_HouseholdCookingMethod.NONE) {
            if (yearlyCookingDemand_kWh <= 0) {
                throw new RuntimeException("Trying to create a cooking asset, without specifying the yearly energy consumption");
            }

            OL_EnergyAssetType energyAssetType;
            OL_EnergyCarriers energyCarrier;
            if (cookingType == OL_HouseholdCookingMethod.GAS) {
                energyAssetType = OL_EnergyAssetType.GAS_HOB;
                energyCarrier = OL_EnergyCarriers.METHANE;
            } else if (cookingType == OL_HouseholdCookingMethod.ELECTRIC) {
                energyAssetType = OL_EnergyAssetType.ELECTRIC_HOB;
                energyCarrier = OL_EnergyCarriers.ELECTRICITY;
            } else {
                throw new RuntimeException("Unsupported cookingtype found! ( " + cookingType + " )");
            }

            J_ProfilePointer pp = loader.energyModel.f_findProfile("default_house_cooking_demand_fr");
            new J_EAConsumption(GC, energyAssetType, "default_house_cooking_demand_fr", yearlyCookingDemand_kWh, energyCarrier, loader.energyModel.p_timeParameters, pp);
            GC.p_cookingMethod = cookingType;
        }
    }

    /**
     * f_addHeatAsset (Functions.java:2784): the heating conversion asset. Woonwijk is all GAS_BURNER (METHANE
     * -&gt; HEAT). HYBRID/ELECTRIC heat pump + CHP ported verbatim (unexercised in the demos). DISTRICTHEAT and
     * CUSTOM are documented deferrals (need f_createHeatGridNode / f_addCustomHeatAsset — no demo GC uses them).
     * The ctors self-register on the owner GC, so discarded references are faithful. VOID in the source.
     */
    void f_addHeatAsset(GridConnection parentGC, OL_GridConnectionHeatingType heatAssetType, double maxHeatOutputPower_kW) {
        double heatOutputCapacityGasBurner_kW;
        double inputCapacityElectric_kW;
        double efficiency;
        double baseTemperature_degC;
        double outputTemperature_degC;
        OL_AmbientTempType ambientTempType;
        double sourceAssetHeatPower_kW;
        double belowZeroHeatpumpEtaReductionFactor;
        if (parentGC.p_BuildingThermalAsset == null) {
            maxHeatOutputPower_kW = maxHeatOutputPower_kW * 2; // asset capacity twice as high to handle load in other scenarios
        }

        switch (heatAssetType) { // There is always only one heatingType; if there are many assets the type is CUSTOM
            case GAS_BURNER:
                heatOutputCapacityGasBurner_kW = Math.max(loader.avgc_data.p_minGasBurnerOutputCapacity_kW, maxHeatOutputPower_kW);
                new J_EAConversionGasBurner(parentGC, heatOutputCapacityGasBurner_kW, loader.avgc_data.p_avgEfficiencyGasBurner_fr, loader.energyModel.p_timeParameters, 90);
                break;

            case HYBRID_HEATPUMP:
                // Primary heating asset (heat pump)
                inputCapacityElectric_kW = Math.max(loader.avgc_data.p_minHeatpumpElectricCapacity_kW, maxHeatOutputPower_kW / 3);
                efficiency = loader.avgc_data.p_avgEfficiencyHeatpump_fr;
                baseTemperature_degC = loader.energyModel.pp_ambientTemperature_degC.getCurrentValue();
                outputTemperature_degC = loader.avgc_data.p_avgOutputTemperatureHybridHeatpump_degC;
                ambientTempType = OL_AmbientTempType.AMBIENT_AIR;
                sourceAssetHeatPower_kW = 0;
                belowZeroHeatpumpEtaReductionFactor = 1;

                J_EAConversionHeatPump heatPumpHybrid = new J_EAConversionHeatPump(parentGC, inputCapacityElectric_kW, efficiency, loader.energyModel.p_timeParameters, outputTemperature_degC, baseTemperature_degC, sourceAssetHeatPower_kW, belowZeroHeatpumpEtaReductionFactor, ambientTempType);
                loader.energyModel.c_ambientDependentAssets.add(heatPumpHybrid);

                // Secondary heating asset (gas burner)
                heatOutputCapacityGasBurner_kW = Math.max(loader.avgc_data.p_minGasBurnerOutputCapacity_kW, maxHeatOutputPower_kW);
                efficiency = loader.avgc_data.p_avgEfficiencyGasBurner_fr;
                outputTemperature_degC = loader.avgc_data.p_avgOutputTemperatureGasBurner_degC;
                new J_EAConversionGasBurner(parentGC, heatOutputCapacityGasBurner_kW, efficiency, loader.energyModel.p_timeParameters, outputTemperature_degC);
                break;

            case ELECTRIC_HEATPUMP:
                inputCapacityElectric_kW = Math.max(loader.avgc_data.p_minHeatpumpElectricCapacity_kW, maxHeatOutputPower_kW); // could be smaller due to high cop
                efficiency = loader.avgc_data.p_avgEfficiencyHeatpump_fr;
                baseTemperature_degC = loader.energyModel.pp_ambientTemperature_degC.getCurrentValue();
                outputTemperature_degC = loader.avgc_data.p_avgOutputTemperatureElectricHeatpump_degC;
                ambientTempType = OL_AmbientTempType.AMBIENT_AIR;
                sourceAssetHeatPower_kW = 0;
                belowZeroHeatpumpEtaReductionFactor = 1;

                new J_EAConversionHeatPump(parentGC, inputCapacityElectric_kW, efficiency, loader.energyModel.p_timeParameters, outputTemperature_degC, baseTemperature_degC, sourceAssetHeatPower_kW, belowZeroHeatpumpEtaReductionFactor, ambientTempType);
                break;

            case GAS_CHP:
                double outputCapacityElectric_kW = (maxHeatOutputPower_kW / loader.avgc_data.p_avgEfficiencyCHP_thermal_fr) * loader.avgc_data.p_avgEfficiencyCHP_electric_fr;
                outputTemperature_degC = loader.avgc_data.p_avgOutputTemperatureCHP_degC;
                efficiency = loader.avgc_data.p_avgEfficiencyCHP_thermal_fr + loader.avgc_data.p_avgEfficiencyCHP_electric_fr;
                new J_EAConversionGasCHP(parentGC, outputCapacityElectric_kW, maxHeatOutputPower_kW, efficiency, loader.energyModel.p_timeParameters, outputTemperature_degC);
                break;

            case DISTRICTHEAT:
                // Ported-but-unreached: needs f_createHeatGridNode (heat grid-node creation). Deferred (no demo
                // GC uses DISTRICTHEAT). Fail loudly rather than silently mis-model.
                throw new UnsupportedOperationException("DISTRICTHEAT heat asset not ported (f_createHeatGridNode deferred; unreached in both demos)");

            case CUSTOM:
                // Ported-but-unreached: needs f_addCustomHeatAsset (multi-asset custom heating). Deferred.
                throw new UnsupportedOperationException("CUSTOM heat asset not ported (f_addCustomHeatAsset deferred; unreached in both demos)");

            default:
                com.anylogic.engine.Utilities.traceln("HEATING TYPE NOT FOUND FOR GC: " + parentGC);
        }
    }

    /**
     * f_getDHWProfile (Functions.java:5221). Woonwijk's DHW pool is EMPTY: f_setDHWProfile_data is
     * {@code ExcludeFromBuild=true} AND commented out at its only call site in f_readDatabase_Demo_Woonwijk
     * (line 216) — the same faithful-off pattern as CHARGERPROFILES. So {@code map_nrOfResidentsToDHWProfiles_data}
     * is never keyed, and the engine-side {@code map_nrOfResidentsToDHWprofiles} is only ever filled BY the
     * (unreachable) first branch — both stay empty, the source draws NO rng, and returns null so hot water falls
     * back to default_house_hot_water_demand_fr. The pool-hit first branch (loader-map pick +
     * f_createProfilePointer + DHWProfile_data) is deferred as unreachable-while-the-DHW-read-is-disabled; the
     * engine-map branch below is kept verbatim (empty -&gt; skipped).
     */
    private J_ProfilePointer f_getDHWProfile(int numberOfResidents) {
        if (loader.energyModel.map_nrOfResidentsToDHWprofiles.containsKey(numberOfResidents)
                && loader.energyModel.map_nrOfResidentsToDHWprofiles.get(numberOfResidents).size() > 0) {
            List<J_ProfilePointer> assignedProfiles = loader.energyModel.map_nrOfResidentsToDHWprofiles.get(numberOfResidents);
            int randomIndex = loader.random.uniformDiscr(0, assignedProfiles.size() - 1);
            return assignedProfiles.get(randomIndex);
        }
        return null;
    }
}
