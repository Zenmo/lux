package energy.lux.loader;

import java.util.Map;

import com.anylogic.engine.Utilities;

import energy.lux.engine.dataclasses.I_GridOperatorTariffs;
import energy.lux.engine.dataclasses.J_AVGC_Economic_data;
import energy.lux.engine.dataclasses.J_AVGC_data;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_EnergyTaxesBracket;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_GridConnectionInsulationLabel;
import energy.lux.engine.optionlists.OL_GridOperator;
import energy.lux.engine.optionlists.OL_HouseholdCookingMethod;
import energy.lux.engine.optionlists.OL_PVOrientation;
import energy.lux.loader.dataclasses.gridoperatortariffs.GridOperatorTariffsEnexis_2025;
import energy.lux.loader.ProjectSettings;

/**
 * The model-wide generic averages: builds the engine's {@link J_AVGC_data} from the verbatim
 * AVGC_data/Variables.xml defaults. Extracted from {@link Loader}, which calls
 * {@link #buildAVGCData(ProjectSettings)} once and assigns the result to both its own field and
 * {@code energyModel.avgc_data}.
 *
 * <p>{@link ProjectSettings} is passed to {@link #buildAVGCData(ProjectSettings)} — {@code grid_operator()} and {@code start_year()} select the
 * year-layered economic catalog and the grid-operator tariff class.
 *
 * <p><i>PORT-DOC (bucket B) — written for the lux2 port, not AnyLogic-era text.</i>
 */
public class AVGCDataBuilder {

    public AVGCDataBuilder() {}

    /**
     * f_setAVGC_data (AVGC_data/Code/Functions.java): copies the AVGC_data agent params into the engine's
     * {@link J_AVGC_data} with the verbatim AVGC_data/Variables.xml defaults (no year-indexing on the demand /
     * heat fields). Populates the electricity-demand subset AND (Phase 2b) the heat/thermal subset the
     * residential heat path reads (gas conversion, gas-consumption shares, gas-burner / heat-pump / CHP /
     * district-heat params, insulation-label loss-factor + cooldown maps), plus (L4.3) the two CO2-emission
     * maps (f_setAVGC_data Functions.java r.122-124). {@code economicAVGC} now carries the full economic
     * catalog (L4.2, see the catalog fields below buildEconomicAvgc); the run itself still reads only the
     * HYDROGEN energy price (paused PRICE electrolyser) — filling != using, simulation outcomes untouched.
     */
    public J_AVGC_data buildAVGCData(ProjectSettings project) {
        J_AVGC_data avgc_data = new J_AVGC_data();
        avgc_data.p_defaultPVOrientation = OL_PVOrientation.SOUTH;

        //Hour of year on which each month starts (AVGC_data.monthStartHours / monthStartHours_leapYear).
        avgc_data.defaultMonthStartHours = new double[] {
            0,    // Jan
            744,  // Feb
            1416, // Mar
            2160, // Apr
            2880, // May
            3624, // Jun
            4344, // Jul
            5088, // Aug
            5832, // Sep
            6552, // Oct
            7296, // Nov
            8016  // Dec
        };
        avgc_data.leapYearMonthStartHours = new double[] {
            0,    // Jan
            744,  // Feb
            1440, // Mar   (+24 h from here on: February has 29 days)
            2184, // Apr
            2904, // May
            3648, // Jun
            4368, // Jul
            5112, // Aug
            5856, // Sep
            6576, // Oct
            7320, // Nov
            8040  // Dec
        };
        avgc_data.p_avgUtilityConnectionCapacity_kW = 55.0;              // company connection-capacity fallback
        avgc_data.p_avgHouseConnectionCapacity_kW = 17.25;              // house connection-capacity fallback (Woonwijk)
        avgc_data.p_avgHouseElectricityConsumption_kWh_yr = 2479.0;     // house base-load mean (Woonwijk)
        avgc_data.p_maxAvgHouseElectricityConsumptionOffset_kWhpa = 1000.0;
        avgc_data.p_avgNrOfCarsPerHouse = 1.1;
        // share of EVs in the netherlands. --> 5% (feb 2024).
        //
        // https://www.rvo.nl/onderwerpen/elektrisch-vervoer/stand-van-zaken
        avgc_data.p_ratioEVHousePersonalCars = 0.05;                    // = agent p_shareOfElectricVehicleOwnership
        avgc_data.p_avgAnnualTravelDistanceSecondVSFirstCar_fr = 0.6;
        avgc_data.p_avgRatioRoofPotentialPV = 0.5;
        avgc_data.p_avgPVPower_kWpm2 = 0.2;
        // Slider-effect params (AVGC_data/Variables.xml defaults, not demo-overridden). Needed by the
        // main-interface slider-GC-capacity effects (f_setPVOnLand ha->kW, f_setGridBatteries kWh->kW).
        // Previously unset (0.0) -> PV slider produced 0 kW and battery slider divided by 0. See docs/ui.
        avgc_data.p_avgSolarFieldPower_kWppha = 1000.0;                // grootschalig zon: kWp per hectare
        avgc_data.p_avgRatioBatteryCapacity_v_Power = 2.0;            // battery: kWh storage / kW power
        // Largest onshore turbine (AVGC_data/Variables.xml, description: windparkwieringermeer.nl). Read only by
        // the custom wind-park settings slider's max (issue #156).
        avgc_data.p_largestWindTurbine_land_MW = 7.5;
        avgc_data.p_avgRatioHouseBatteryStorageCapacity_v_PVPower = 1.25; // home battery: kWh storage / kWp PV
        avgc_data.p_avgPTPanelSize_m2 = 4.0;                          // PVT panel area (PV-potential compensation)
        avgc_data.p_v1gProbability = 0.8;
        avgc_data.p_v2gProbability = 0.2;                              // per-session V2G Bernoulli (CS1 sessions)
        avgc_data.p_defaultNrOfSocketsPerCharger = 2;
        avgc_data.p_defaultNrOfVehiclesPerChargerSocket = 2;
        avgc_data.p_avgEVMaxChargePowerCar_kW = 11.0;
        avgc_data.p_avgEVStorageCar_kWh = 116.0;
        avgc_data.p_avgEVEnergyConsumptionCar_kWhpkm = 0.16;
        // Vehicle fuel-consumption + travel-distance params (AVGC_data/Variables.xml). These feed the house
        // car chain (f_addFuelVehicle / f_addElectricVehicle). The petroleum values are DERIVED in
        // AnyLogic (kWh-per-litre / km-per-litre) — kept as the exact expression for faithfulness. They only
        // scale PETROLEUM-carrier energy (no electricity), so they are balance-neutral for the electricity run;
        // p_minAnnualTravelDistanceSurveyVehicle_km gates the survey-distance override (never taken for the
        // default house cars, which pass isDefaultVehicle=true / annualTravelDistance=0).
        avgc_data.p_avgGasolineConsumptionCar_kWhpkm = 8.8 / 15.0;      // p_gasoline_kWhpl / p_avgGasolineConsumptionCar_kmpl
        avgc_data.p_avgDieselConsumptionVan_kWhpkm = 10.0 / 9.1;        // p_diesel_kWhpl / p_avgDieselConsumptionVan_kmpl
        avgc_data.p_avgDieselConsumptionTruck_kWhpkm = 10.0 / 3.33;     // p_diesel_kWhpl / p_avgDieselConsumptionTruck_kmpl
        avgc_data.p_avgAnnualTravelDistanceVan_km = 22200.0;
        avgc_data.p_minAnnualTravelDistanceSurveyVehicle_km = 1000.0;
        avgc_data.p_gas_kWhpm3 = 9.77;                                 // AVGC:649 (METHANE m3->kWh; was 9.769 - faithful is 9.77)

        // --- Heat/thermal AVGC (AVGC_data/Variables.xml defaults; f_setAVGC_data copies them verbatim, NO
        // year-indexing on heat fields; none demo-overridden). Read by the residential heat path
        // (f_addHeatAssetsToHouses / f_addHeatAsset / f_addBuildingHeatModel). Values verified vs Variables.xml;
        // the three gas-consumption shares sum to 1.00 (f_sanityChecks invariant: 0.85 + 0.05 + 0.10). ---
        avgc_data.p_avgHouseHeatingMethod = OL_GridConnectionHeatingType.GAS_BURNER;    // AVGC:122
        avgc_data.p_avgCompanyHeatingMethod = OL_GridConnectionHeatingType.GAS_BURNER; // AVGC Variables.xml:1217 (read by f_iEAGenericCompanies gas/heat block)
        avgc_data.p_avgFullLoadHoursPV_hr = 920.0;                     // AVGC Variables.xml:1736 (annual PV full-load hours; survey non-metered PV-only branch, Functions.java:2075)
        avgc_data.p_avgCompanyElectricityConsumption_kWhpm2 = 188.0;   // AVGC Variables.xml:1767 (NL office kWh/m2; survey zero-consumption floor-area fallback, Functions.java:2225)
        avgc_data.p_avgCompanyGasConsumption_m3pm2 = 7.0;              // AVGC Variables.xml:1780 (company gas m3/m2; the gas twin of the 188.0 above, was Java-default 0.0). f_createHeatProfileFromEstimates uses it for a GAS company with no metered gas volume (BP GC 1122 'Demo bedrijf D'): 27156 m2 * 7 * 9.77 kWh/m3 / 0.94 = 1975.74 MWh methane (golden 1975.738).
        avgc_data.p_avgHouseCookingMethod = OL_HouseholdCookingMethod.GAS;              // AVGC:3060
        avgc_data.p_avgHouseGasConsumption_m3_yr = 1169.0;                              // AVGC:248 (Woonwijk override null -> default)
        avgc_data.p_maxAvgHouseGasConsumptionOffset_m3pa = 500.0;                       // AVGC:2959
        avgc_data.p_avgSpaceHeatingTotalGasConsumptionShare_fr = 0.85;                  // AVGC:2762
        avgc_data.p_avgCookingTotalGasConsumptionShare_fr = 0.05;                       // AVGC:2790
        avgc_data.p_avgDHWTotalGasConsumptionShare_fr = 0.10;                           // AVGC:2818
        avgc_data.p_PBL_HeatingLossFactor_fr = 52.5;                                    // AVGC:2668
        avgc_data.p_solarAbsorptionFloorSurfaceScalingFactor_fr = 0.04;                // AVGC:2734
        // gas burner
        avgc_data.p_avgEfficiencyGasBurner_fr = 0.94;                                   // AVGC:1495
        avgc_data.p_avgOutputTemperatureGasBurner_degC = 90.0;                          // AVGC:1526
        avgc_data.p_minGasBurnerOutputCapacity_kW = 6.0;                                // AVGC:2521
        // heat pump
        avgc_data.p_avgCOPHeatpump = 4.0;                                               // AVGC:1129
        avgc_data.p_avgEfficiencyHeatpump_fr = 0.5;                                     // AVGC:1433
        avgc_data.p_avgOutputTemperatureElectricHeatpump_degC = 40.0;                   // AVGC:1465
        avgc_data.p_avgOutputTemperatureHybridHeatpump_degC = 45.0;                     // AVGC:2611
        avgc_data.p_minHeatpumpElectricCapacity_kW = 1.2;                               // AVGC:2492
        // CHP + district heating (not exercised by Woonwijk gas-burner houses; faithful to f_setAVGC_data)
        avgc_data.p_avgEfficiencyCHP_thermal_fr = 0.5;                                  // AVGC:1892
        avgc_data.p_avgEfficiencyCHP_electric_fr = 0.42;                                // AVGC:1922
        avgc_data.p_avgOutputTemperatureCHP_degC = 90.0;                                // AVGC:1953
        avgc_data.p_minDistrictHeatingDeliverySetOutputCapacity_kW = 25.0;              // AVGC:2579
        avgc_data.p_avgOutputTemperatureDistrictHeatingDeliverySet_degC = 70.0;         // AVGC:2016
        avgc_data.p_avgEfficiencyDistrictHeatingDeliverySet_fr = 0.8;                   // AVGC:1985
        // insulation-label maps (AVGC:2696-2704 / 2992-3000; verbatim Map.of, keys A..G only -> missing key = null)
        avgc_data.map_insulationLabel_lossfactorPerFloorSurface_WpKm2 = java.util.Map.of(
                OL_GridConnectionInsulationLabel.A, 0.35, OL_GridConnectionInsulationLabel.B, 0.45,
                OL_GridConnectionInsulationLabel.C, 0.65, OL_GridConnectionInsulationLabel.D, 0.85,
                OL_GridConnectionInsulationLabel.E, 1.05, OL_GridConnectionInsulationLabel.F, 1.25,
                OL_GridConnectionInsulationLabel.G, 1.45);
        avgc_data.map_insulationLabel_cooldownPeriod_hr = java.util.Map.of(
                OL_GridConnectionInsulationLabel.A, 48.0, OL_GridConnectionInsulationLabel.B, 24.0,
                OL_GridConnectionInsulationLabel.C, 16.0, OL_GridConnectionInsulationLabel.D, 10.0,
                OL_GridConnectionInsulationLabel.E, 8.0, OL_GridConnectionInsulationLabel.F, 6.0,
                OL_GridConnectionInsulationLabel.G, 4.0);

        //Emissions (f_setAVGC_data Functions.java r.122-124; verbatim catalog fields, AVGC:3444 / AVGC:3510)
        avgc_data.map_avgDirectCO2EmissionOfEnergyCarrier_kgpkWh = map_avgDirectCO2EmissionOfEnergyCarrier_kgpkWh;
        avgc_data.map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh = map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh;

        avgc_data.economicAVGC = buildEconomicAvgc(project);
        return avgc_data;
    }

    /**
     * See gridoperator tarrif classes for the sources!
     *
     * <p>AVGC_data.map_gridOperatorTarrifs (Variables.xml AVGC:3309-3326; the double-r typo is verbatim source).
     * Only ENEXIS is live in the original: the LIANDER/STEDIN entries are commented out in the source CDATA
     * (kept below as the same comment), and their tariff classes (Class.J_GridOperatorTariffsLiander_2025 /
     * ...Stedin_2025.java, 14-line constructor+toString shells that do NOT implement the 4 interface methods)
     * are marked {@code <ExcludeFromBuild>true</ExcludeFromBuild>} in Zero_Interface-Loader.alpx — the original
     * build does not even compile them. Bug-compat: they are not ported, so WOONWIJK (LIANDER, ProjectSettings)
     * gets {@code map_gridOperatorTarrifs.get(LIANDER) == null} -> NPE -> the catch-path below -> null tariffs.
     */
    private static final Map<OL_GridOperator, Map<Integer, Class<? extends I_GridOperatorTariffs>>> map_gridOperatorTarrifs = Map.of(
      	OL_GridOperator.ENEXIS, Map.of(
	       //2026, J_GridOperatorTariffsEnexis_2026.class,
	       2025, GridOperatorTariffsEnexis_2025.class,
	       2024, GridOperatorTariffsEnexis_2025.class,
	       2023, GridOperatorTariffsEnexis_2025.class
		)/*,
		OL_GridOperator.LIANDER, Map.of(
	       //2026, J_GridOperatorTariffsStedin_2026.class,
	       //2025, J_GridOperatorTariffsStedin_2025.class //,
	       //2024, J_GridOperatorTariffsStedin_2024.class,
		),
		OL_GridOperator.STEDIN, Map.of(
	       //2026, J_GridOperatorTariffsStedin_2026.class,
	       //2025, J_GridOperatorTariffsStedin_2025.class //,
	       //2024, J_GridOperatorTariffsStedin_2024.class,
		)*/
	);

    // ------------------------------------------------------- economische catalogus + CO2-maps (L4.2/L4.3)
    // AVGC_data agent-parameters, VERBATIM getranscribeerd uit de <Code>-CDATA-bodies in
    // zero_Interface-Loader-main/_alp/Agents/AVGC_data/Variables.xml (extractiescript, byte-identiek incl.
    // bron-commentaren; alleen trailing whitespace voor de sluitende ';' gestript). Jaar-gelaagde maps
    // blijven jaar-gelaagd (keuze (a) uit de handoff): buildEconomicAvgc() selecteert met .get(year) exact
    // zoals f_getEconomicAVGC; headless year = ProjectSettings.start_year() = 2025.

    /** AVGC:3101 (CDATA r.3117-3145) - data_Generic\Sources\EnergyCarrierPrices; jaar-gelaagd 2023/2024/2025. */
    private static final Map<Integer, Map<OL_EnergyCarriers, Double>> map_avgCostOfEnergyCarrier_eurpkWh = Map.of(
		2025, Map.of(
		       OL_EnergyCarriers.ELECTRICITY, 0.0850,
		       OL_EnergyCarriers.HEAT, 0.1576,
		       OL_EnergyCarriers.METHANE, 0.0407,
		       OL_EnergyCarriers.PETROLEUM_FUEL, 0.1864,
		       OL_EnergyCarriers.HYDROGEN, 0.066//Grey hydrogen
		       //OL_EnergyCarriers.HYDROGEN, 0.225,//green hydrogen
		       //OL_EnergyCarriers.IRON_POWDER, 0.6
		),
		2024, Map.of(
		       OL_EnergyCarriers.ELECTRICITY, 0.078,
		       OL_EnergyCarriers.HEAT, 0.1681,
		       OL_EnergyCarriers.METHANE, 0.0346,
		       OL_EnergyCarriers.PETROLEUM_FUEL, 0.189,
		       OL_EnergyCarriers.HYDROGEN, 0.06//Grey hydrogen
		       //OL_EnergyCarriers.HYDROGEN, 0.21,//green hydrogen
		       //OL_EnergyCarriers.IRON_POWDER, 0.6
		),
		2023, Map.of(
		       OL_EnergyCarriers.ELECTRICITY, 0.097,
		       OL_EnergyCarriers.HEAT, 0.1706,
		       OL_EnergyCarriers.METHANE, 0.0396,
		       OL_EnergyCarriers.PETROLEUM_FUEL, 0.1843,
		       OL_EnergyCarriers.HYDROGEN, 0.075//Grey hydrogen
		       //OL_EnergyCarriers.HYDROGEN, 0.195,//green hydrogen
		       //OL_EnergyCarriers.IRON_POWDER, 0.6
		)
);

    /** AVGC:3339 (CDATA r.3354-3373) - niet-bracket energiebelasting per drager; jaar-gelaagd 2023/2024/2025. */
    private static final Map<Integer, Map<OL_EnergyCarriers, Double>> map_energyTaxesECImport_eurpkWh = Map.of(
      	2025, Map.of(
	       OL_EnergyCarriers.HEAT, 0.0,
	       OL_EnergyCarriers.PETROLEUM_FUEL, 0.04367,
	       OL_EnergyCarriers.HYDROGEN, 0.0,
	       OL_EnergyCarriers.IRON_POWDER, 0.0
		),
		2024, Map.of(
	       OL_EnergyCarriers.HEAT, 0.0,
	       OL_EnergyCarriers.PETROLEUM_FUEL, 0.04255,
	       OL_EnergyCarriers.HYDROGEN, 0.0,
	       OL_EnergyCarriers.IRON_POWDER, 0.0
		),
		2023, Map.of(
	       OL_EnergyCarriers.HEAT, 0.0,
	       OL_EnergyCarriers.PETROLEUM_FUEL, 0.04255,
	       OL_EnergyCarriers.HYDROGEN, 0.0,
	       OL_EnergyCarriers.IRON_POWDER, 0.0
		)
	);

    /** AVGC:3589 (CDATA r.3605-3670) - belastingdienst.nl energiebelasting-schijven; jaar-gelaagd 2023-2026. */
    private static final Map<Integer, Map<OL_EnergyCarriers, Map<OL_EnergyTaxesBracket, Double>>> map_bracketDependentEnergyTaxesECImport_eurpkWh = Map.of(
2026, Map.of(
    OL_EnergyCarriers.ELECTRICITY, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.09161,
        OL_EnergyTaxesBracket.BRACKET_2, 0.09161,
        OL_EnergyTaxesBracket.BRACKET_3, 0.06671,
        OL_EnergyTaxesBracket.BRACKET_4, 0.03735,
        OL_EnergyTaxesBracket.BRACKET_5, 0.00379
    ),
    OL_EnergyCarriers.METHANE, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.60066,
        OL_EnergyTaxesBracket.BRACKET_2, 0.60066,
        OL_EnergyTaxesBracket.BRACKET_3, 0.33085,
        OL_EnergyTaxesBracket.BRACKET_4, 0.21396,
        OL_EnergyTaxesBracket.BRACKET_5, 0.05313
    )
),
2025, Map.of(
    OL_EnergyCarriers.ELECTRICITY, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.10154,
        OL_EnergyTaxesBracket.BRACKET_2, 0.10154,
        OL_EnergyTaxesBracket.BRACKET_3, 0.06937,
        OL_EnergyTaxesBracket.BRACKET_4, 0.03868,
        OL_EnergyTaxesBracket.BRACKET_5, 0.00321
    ),
    OL_EnergyCarriers.METHANE, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.57816,
        OL_EnergyTaxesBracket.BRACKET_2, 0.57816,
        OL_EnergyTaxesBracket.BRACKET_3, 0.31573,
        OL_EnergyTaxesBracket.BRACKET_4, 0.20347,
        OL_EnergyTaxesBracket.BRACKET_5, 0.05385
    )
),
2024, Map.of(
    OL_EnergyCarriers.ELECTRICITY, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.10880,
        OL_EnergyTaxesBracket.BRACKET_2, 0.10880,
        OL_EnergyTaxesBracket.BRACKET_3, 0.09037,
        OL_EnergyTaxesBracket.BRACKET_4, 0.03943,
        OL_EnergyTaxesBracket.BRACKET_5, 0.00254
    ),
    OL_EnergyCarriers.METHANE, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.58301,
        OL_EnergyTaxesBracket.BRACKET_2, 0.58301,
        OL_EnergyTaxesBracket.BRACKET_3, 0.22378,
        OL_EnergyTaxesBracket.BRACKET_4, 0.12855,
        OL_EnergyTaxesBracket.BRACKET_5, 0.04886
    )
),
2023, Map.of(
    OL_EnergyCarriers.ELECTRICITY, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.12599,
        OL_EnergyTaxesBracket.BRACKET_2, 0.12599,
        OL_EnergyTaxesBracket.BRACKET_3, 0.10046,
        OL_EnergyTaxesBracket.BRACKET_4, 0.03942,
        OL_EnergyTaxesBracket.BRACKET_5, 0.00115
    ),
    OL_EnergyCarriers.METHANE, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.48980,
        OL_EnergyTaxesBracket.BRACKET_2, 0.48980,
        OL_EnergyTaxesBracket.BRACKET_3, 0.09621,
        OL_EnergyTaxesBracket.BRACKET_4, 0.05109,
        OL_EnergyTaxesBracket.BRACKET_5, 0.03919
    )
)
);

    /** AVGC:3549 (CDATA r.3571-3576) - vaste vermindering energiebelasting per 'Verblijfsobject', excl. btw; jaar-gelaagd 2023-2026. */
    private static final Map<Integer, Double> p_reductionInEnergyTaxes_eurpyr = Map.of(
   2026, 519.80,
   2025, 524.95,
   2024, 521.81,
   2023, 493.27
);

    /** AVGC:3386 (CDATA r.3402) - btw op energie(belasting), rijksoverheid.nl. */
    private static final double VAT_energy_fr = 0.21;

    /** AVGC:3683 (CDATA r.3699-3715) - data_Generic\Sources\CAPEX_OPEX_LifeTime/capex_references. */
    private static final Map<OL_EnergyAssetType, Double> map_avgAssetBaseCAPEX_eur = Map.ofEntries(
    Map.entry(OL_EnergyAssetType.STORAGE_ELECTRIC, 0.0),
    Map.entry(OL_EnergyAssetType.PHOTOVOLTAIC, 0.0),
    Map.entry(OL_EnergyAssetType.HEAT_PUMP_AIR, 0.0),
    Map.entry(OL_EnergyAssetType.PHOTOTHERMAL, 0.0),
    Map.entry(OL_EnergyAssetType.WINDMILL, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTROLYSER, 0.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_STORAGE, 0.0),
    Map.entry(OL_EnergyAssetType.FUEL_CELL, 0.0),
    Map.entry(OL_EnergyAssetType.DIESEL_GENERATOR, 0.0),
    Map.entry(OL_EnergyAssetType.METHANE_GENERATOR, 0.0),
    Map.entry(OL_EnergyAssetType.GAS_BURNER, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VEHICLE, 57_000.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VAN, 55_000.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_TRUCK, 300_000.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_TRUCK, 350_000.0)
);

    /** AVGC:3158 (CDATA r.3174-3190) - data_Generic\Sources\CAPEX_OPEX_LifeTime/capex_references. */
    private static final Map<OL_EnergyAssetType, Double> map_avgAssetSizeDependentCAPEX_eurpkW = Map.ofEntries(
    Map.entry(OL_EnergyAssetType.STORAGE_ELECTRIC, 180.0/2.0),//Value is in kWh -> Divided by 2 to get kW for C-rate of 0.5
    Map.entry(OL_EnergyAssetType.PHOTOVOLTAIC, 640.0),
    Map.entry(OL_EnergyAssetType.HEAT_PUMP_AIR, 1800.0),
    Map.entry(OL_EnergyAssetType.PHOTOTHERMAL, 600.0),
    Map.entry(OL_EnergyAssetType.WINDMILL, 1200.0),
    Map.entry(OL_EnergyAssetType.ELECTROLYSER, 1300.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_STORAGE, 15.0),
    Map.entry(OL_EnergyAssetType.FUEL_CELL, 800.0),
    Map.entry(OL_EnergyAssetType.DIESEL_GENERATOR, 500.0),
    Map.entry(OL_EnergyAssetType.METHANE_GENERATOR, 8.0),
    Map.entry(OL_EnergyAssetType.GAS_BURNER, 9.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VEHICLE, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VAN, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_TRUCK, 0.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_TRUCK, 0.0)
);

    /** AVGC:3728 (CDATA r.3744-3760) - bron-Description zegt (verbatim quirk) 'capex_references'. */
    private static final Map<OL_EnergyAssetType, Double> map_avgAssetBaseOPEX_eurpyr = Map.ofEntries(
    Map.entry(OL_EnergyAssetType.STORAGE_ELECTRIC, 0.0),
    Map.entry(OL_EnergyAssetType.PHOTOVOLTAIC, 0.0),
    Map.entry(OL_EnergyAssetType.HEAT_PUMP_AIR, 0.0),
    Map.entry(OL_EnergyAssetType.PHOTOTHERMAL, 0.0),
    Map.entry(OL_EnergyAssetType.WINDMILL, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTROLYSER, 0.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_STORAGE, 0.0),
    Map.entry(OL_EnergyAssetType.FUEL_CELL, 0.0),
    Map.entry(OL_EnergyAssetType.DIESEL_GENERATOR, 0.0),
    Map.entry(OL_EnergyAssetType.METHANE_GENERATOR, 0.0),
    Map.entry(OL_EnergyAssetType.GAS_BURNER, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VEHICLE, 57_000.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VAN, 55_000.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_TRUCK, 300_000.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_TRUCK, 350_000.0)
);

    /** AVGC:3248 (CDATA r.3264-3280) - data_Generic\Sources\CAPEX_OPEX_LifeTime/opex_references. */
    private static final Map<OL_EnergyAssetType, Double> map_avgAssetSizeDependentOPEX_eurpkWpyr = Map.ofEntries(
    Map.entry(OL_EnergyAssetType.STORAGE_ELECTRIC, 8.0/2.0),// value is in kWh -> /2.0 to get for kW assuming C-rate of 0.5 
    Map.entry(OL_EnergyAssetType.PHOTOVOLTAIC, 10.0),
    Map.entry(OL_EnergyAssetType.HEAT_PUMP_AIR, 30.0),
    Map.entry(OL_EnergyAssetType.PHOTOTHERMAL, 15.0),
    Map.entry(OL_EnergyAssetType.WINDMILL, 25.0),
    Map.entry(OL_EnergyAssetType.ELECTROLYSER, 35.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_STORAGE, 0.15),
    Map.entry(OL_EnergyAssetType.FUEL_CELL, 24.0),
    Map.entry(OL_EnergyAssetType.DIESEL_GENERATOR, 15.0),
    Map.entry(OL_EnergyAssetType.METHANE_GENERATOR, 30.0),
    Map.entry(OL_EnergyAssetType.GAS_BURNER, 3.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VEHICLE, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VAN, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_TRUCK, 0.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_TRUCK, 0.0)
);

    /** AVGC:3203 (CDATA r.3219-3235) - data_Generic\Sources\CAPEX_OPEX_LifeTime/asset_lifetime_references. */
    private static final Map<OL_EnergyAssetType, Double> map_avgAssetLifeTime_yr = Map.ofEntries(
    Map.entry(OL_EnergyAssetType.STORAGE_ELECTRIC, 15.0),
    Map.entry(OL_EnergyAssetType.PHOTOVOLTAIC, 30.0),
    Map.entry(OL_EnergyAssetType.HEAT_PUMP_AIR, 20.0),
    Map.entry(OL_EnergyAssetType.PHOTOTHERMAL, 25.0),
    Map.entry(OL_EnergyAssetType.WINDMILL, 25.0),
    Map.entry(OL_EnergyAssetType.ELECTROLYSER, 20.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_STORAGE, 20.0),
    Map.entry(OL_EnergyAssetType.FUEL_CELL, 20.0),
    Map.entry(OL_EnergyAssetType.DIESEL_GENERATOR, 25.0),
    Map.entry(OL_EnergyAssetType.METHANE_GENERATOR, 25.0),
    Map.entry(OL_EnergyAssetType.GAS_BURNER, 30.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VEHICLE, 15.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VAN, 12.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_TRUCK, 12.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_TRUCK, 12.0)
);

    /** AVGC:3415 (CDATA r.3431) - btw op CAPEX/OPEX, belastingdienst.nl. */
    private static final double VAT_CAPEXAndOPEX_fr = 0.21;

    /** AVGC:3444 (CDATA r.3460-3467) - data_Generic\Sources\CO2Emissions (direct). */
    private static final Map<OL_EnergyCarriers, Double> map_avgDirectCO2EmissionOfEnergyCarrier_kgpkWh = Map.of(
       OL_EnergyCarriers.ELECTRICITY, 0.0,
       OL_EnergyCarriers.HEAT, 0.0,
       OL_EnergyCarriers.METHANE, 0.202,
       OL_EnergyCarriers.PETROLEUM_FUEL, 0.264,
       OL_EnergyCarriers.HYDROGEN, 0.0,
       OL_EnergyCarriers.IRON_POWDER, 0.0
);

    /** AVGC:3510 (CDATA r.3526-3534) - data_Generic\Sources\CO2Emissions (life-cycle). */
    private static final Map<OL_EnergyCarriers, Double> map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh = Map.of(
       OL_EnergyCarriers.ELECTRICITY, 0.349, // 0.328–0.370
       OL_EnergyCarriers.HEAT, 0.095,
       OL_EnergyCarriers.METHANE, 0.244,
       OL_EnergyCarriers.PETROLEUM_FUEL, 0.312,
       OL_EnergyCarriers.HYDROGEN, 0.300 // Grey hydrogen
       //OL_EnergyCarriers.HYDROGEN, 0.0225, // 0.015–0.030, Green hydrogen       
       //OL_EnergyCarriers.IRON_POWDER, ???
);

    /**
     * f_getEconomicAVGC(gridOperator, year) (AVGC_data/Code/Functions.java r.150-182, mirrored verbatim):
     * operator from {@link ProjectSettings#gridOperator()}, year = {@link ProjectSettings#startYear()} (2025).
     * All setters of the original (r.154-167) now have their headless equivalent (L4.2); the year-layered
     * catalog maps above are selected with {@code .get(year)} exactly like the original. Filling is data-only:
     * the run reads only {@code getAvgCostOfEnergyCarrier_eurpkWh(HYDROGEN)} (paused PRICE electrolyser), so
     * simulation outcomes are untouched. BUSINESSPARK (ENEXIS) gets a {@link GridOperatorTariffsEnexis_2025};
     * WOONWIJK (LIANDER) lands in the catch-path and keeps null tariffs — faithful
     * (see {@link #map_gridOperatorTarrifs}).
     */
    protected J_AVGC_Economic_data buildEconomicAvgc(ProjectSettings project) {
        OL_GridOperator gridOperator = project.grid_operator();
        int year = project.start_year();

        J_AVGC_Economic_data economicAVGC = new J_AVGC_Economic_data();

        //Energy costs
        economicAVGC.setMap_avgCostOfEnergyCarrier_eurpkWh(map_avgCostOfEnergyCarrier_eurpkWh.get(year));
        economicAVGC.setMap_energyTaxesECImport_eurpkWh(map_energyTaxesECImport_eurpkWh.get(year));
        economicAVGC.setMap_bracketDependentEnergyTaxesECImport_eurpkWh(map_bracketDependentEnergyTaxesECImport_eurpkWh.get(year));
        economicAVGC.setReductionInEnergyTaxes_eurpyr(p_reductionInEnergyTaxes_eurpyr.get(year));
        economicAVGC.setVAT_energy_fr(VAT_energy_fr);

        //CAPEX & OPEX
        economicAVGC.setMap_avgAssetBaseCAPEX_eur(map_avgAssetBaseCAPEX_eur);
        economicAVGC.setMap_avgAssetSizeDependentCAPEX_eurpkW(map_avgAssetSizeDependentCAPEX_eurpkW);
        economicAVGC.setMap_avgAssetBaseOPEX_eurpyr(map_avgAssetBaseOPEX_eurpyr);
        economicAVGC.setMap_avgAssetSizeDependentOPEX_eurpkWpyr(map_avgAssetSizeDependentOPEX_eurpkWpyr);
        economicAVGC.setMap_avgAssetLifeTime_yr(map_avgAssetLifeTime_yr);
        economicAVGC.setVAT_CAPEXAndOPEX_fr(VAT_CAPEXAndOPEX_fr);

        //Grid operator tariffs
        if(gridOperator != null){
            try {
                economicAVGC.setGridOperatorTariffs(map_gridOperatorTarrifs.get(gridOperator).get(year).getDeclaredConstructor().newInstance());
            }
            catch (Exception e) {
                Utilities.traceln("No gridOperatorTariffs sheet found for this GridOperator ( " + gridOperator + " ) and/or simulation year ( " + year + " ) -> Connection costs chart won't be supported.");
            }
        }
        else{
            Utilities.traceln("No GridOperator found -> Connection costs chart won't be supported.");
        }
        return economicAVGC;
    }

}
