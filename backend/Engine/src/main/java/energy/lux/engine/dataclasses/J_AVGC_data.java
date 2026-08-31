package energy.lux.engine.dataclasses;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.energyassets.J_EAEV;
import energy.lux.engine.optionlists.*;
import java.util.*;

/**
 * J_AVGC_data
 *
 * <p>The per-field comments below are the modellers' own {@code <Description>} texts from the
 * AVGC_data agent - {@code zero_Interface-Loader/_alp/Agents/AVGC_data/Variables.xml} - restored
 * verbatim (issue #11: "where do the average numbers come from"). They carry the sources:
 * CBS/RVO/Milieucentraal links, the arithmetic behind a value, and the modellers' own open
 * questions ("Bron???", "FIND SOURCE!!!") - which are kept exactly as written, because an unsourced
 * number that says so is worth more than a silent one. The AnyLogic export stores them outside the
 * Java, so the port dropped them; nothing else was changed. Eleven further descriptions belong to
 * fields that live in {@link J_AVGC_Economic_data} or in {@code Loader}, and sit there.
 */
public class J_AVGC_data {
    //// Averages
    // Houses
    /**
     * - https://www.overstappen.nl/energie/gemiddeld-energieverbruik/ -
     * https://www.milieucentraal.nl/energie-besparen/inzicht-in-je-energierekening/gemiddeld-energieverbruik/
     * --> 1169 m3 is the average of NL --> Overwrite if numbers are available in the project
     * selection agent
     */
    public double p_avgHouseGasConsumption_m3_yr;
    public double p_maxAvgHouseGasConsumptionOffset_m3pa;
    /**
     * -
     * https://www.milieucentraal.nl/energie-besparen/inzicht-in-je-energierekening/gemiddeld-energieverbruik/
     * - https://www.overstappen.nl/energie/gemiddeld-energieverbruik/ --> 2479 kWh/yr is the average
     * of NL --> Overwrite if numbers are available in the project selection agent
     */
    public double p_avgHouseElectricityConsumption_kWh_yr;
    public double p_maxAvgHouseElectricityConsumptionOffset_kWhpa;
    /**
     * volgens gegevens van het CBS (Centraal Bureau voor de Statistiek) en RVO (Rijksdienst voor
     * Ondernemend Nederland), was het gemiddelde geïnstalleerde piekvermogen van residentiële
     * zonnepanelen in Nederland in 2020 ongeveer 4 kilowatt piek (kWp) per huishouden. --> 4kWp
     */
    public double p_avgHousePVInstallationPower_kWp;
    /**
     * https://www.enexis.nl/aansluitingen/welke-aansluiting-heb-ik-nodig 3*25 A --> 3*25*230 = 17.25
     * kW
     */
    public double p_avgHouseConnectionCapacity_kW;
    public OL_GridConnectionHeatingType p_avgHouseHeatingMethod;
    public OL_HouseholdCookingMethod p_avgHouseCookingMethod;
    /**
     * https://opendata.cbs.nl/#/CBS/nl/dataset/85039NED/table?searchKeywords=motorvoertuigen -> 1.1
     */
    public double p_avgNrOfCarsPerHouse;
    public double p_ratioEVHousePersonalCars;
    /**
     * How many houses have installed PV in The Netherlands: 25% (end of 2022)
     * https://solarmagazine.nl/nieuws-zonne-energie/i34591/de-harde-cijfers-drenthe-verstevigt-koppositie-38-procent-woningen-heeft-zonnepanelen
     */
    public double p_ratioHouseInstalledPV;
    /**
     * https://www.essent.nl/thuisbatterij/capaciteit-thuisbatterij : Essent: "Over het algemeen kun
     * je ervan uitgaan dat een thuisbatterij zo'n 1 à 1,5 kWh capaciteit nodig heeft per kWp
     * zonnepanelen vermogen. "
     */
    public double p_avgRatioHouseBatteryStorageCapacity_v_PVPower;
    public double p_avgSpaceHeatingTotalGasConsumptionShare_fr;
    public double p_avgDHWTotalGasConsumptionShare_fr;
    public double p_avgCookingTotalGasConsumptionShare_fr;
    // Utilities
    public OL_GridConnectionHeatingType p_avgUtilityHeatingMethod;
    /**
     * https://www.enexis.nl/aansluitingen/welke-aansluiting-heb-ik-nodig -> 17.25 -> set to 17, to
     * prevent slider errors (stepsize cant be double, otherwise to small for user experience)
     *
     * <p>--> 17.25 is way to small -> 3x80 is taken : 55 kW
     */
    public double p_avgUtilityConnectionCapacity_kW;
    /**
     * FIND SOURCE!!! ????????
     */
    public double p_avgUtilityPVPower_kWp;
    /**
     * Ratio of how many trucks are electric vs petroleumFuel. ???
     * https://nos.nl/artikel/2483604-elektrische-vrachtwagens-blijven-achter-door-complexe-serie-aan-uitdagingen
     * --> 'volgens cbs nog geen half procent.'
     */
    public double p_ratioElectricTrucks;
    /**
     * Source?? --> Should definatly be still the case in 2024
     */
    public OL_GridConnectionHeatingType p_avgCompanyHeatingMethod;
    /**
     * https://www.odyssee-mure.eu/publications/efficiency-by-sector/services/offices-specific-energy-and-electricity-consumption.html
     *
     * <p>--> 188 kWh/m2 for offices in NL
     */
    public double p_avgCompanyElectricityConsumption_kWhpm2;
    /**
     * https://publications.tno.nl/publication/34629408/3xJn98/e16056.pdf -> page 28
     *
     * <p>9 m3 p m2 for label A 12 m3 p m2 for label B to 18 m3 p m2 for label G
     *
     * <p>--> take 7 for now.
     */
    public double p_avgCompanyGasConsumption_m3pm2;
    /**
     * https://www.wearepossible.org/parks-toolkit/5-investigating-heat-demand
     *
     * <p>--> estimated benchmark 100 kWh/m2
     */
    public double p_avgCompanyHeatConsumption_kWhpm2;
    // Energy assets
    /**
     * https://www.vaillant.be/consumenten/ons-advies/blog/het-rendement-van-een-warmtepomp/
     *
     * <p>Gemiddelde COP is 4.
     */
    public double p_avgCOPHeatpump;
    /**
     * Efficiency (eta_r) used to calculate the COP in the energy asset based on temperature
     * differences.
     *
     * <p>'0.5' comes from old code, no source found for it yet.
     */
    public double p_avgEfficiencyHeatpump_fr;
    /**
     * https://www.milieucentraal.nl/energie-besparen/duurzaam-verwarmen-en-koelen/volledige-warmtepomp/?utm_source=chatgpt.com
     * - max 45-55 https://warmtepomp-panel.nl/afgiftesysteem.html?utm_source=chatgpt.com -> 35 graden
     * afgifte bij -10 graden.
     *
     * <p>-> Voor nu gemiddeld 40 genomen.
     */
    public double p_avgOutputTemperatureElectricHeatpump_degC;
    /**
     * https://www.milieucentraal.nl/energie-besparen/duurzaam-verwarmen-en-koelen/volledige-warmtepomp/?
     * -> max 45-55 https://warmtepomp-panel.nl/afgiftesysteem.html? -> 35 graden afgifte bij -10
     * graden.
     *
     * <p>-> Voor nu gemiddeld 45 genomen.
     */
    public double p_avgOutputTemperatureHybridHeatpump_degC;
    /**
     * https://comfortklimaat.nl/collectie/warmtepompen -> Thermisch vermogen is minimaal 4.
     * https://www.bluesolid.nl/warmtepomp-monoblock-9-kw-1ph.html -> Thermisch vermogen van minimaal
     * 5. https://www.dewarmte.nl/all-electric-warmtepomp/ -> thermisch vermogen van 2-8 kW.
     *
     * <p>-> (4+5+2)/3 -> Gemiddeld ongeveer 3.6 thermisch-> 3.6/3 = 1.2 elektrisch
     */
    public double p_minHeatpumpElectricCapacity_kW;
    /**
     * Average heating efficiency of a gas burner. https://www.mdpi.com/1999-4893/18/7/416 -> 100-104
     * % efficiency, based on gas energy density of 8.8 kWh/m3 (lower heating value), we use higher
     * heating value: 9.77 -> 8.8*1.04/9.77 = 0.94
     */
    public double p_avgEfficiencyGasBurner_fr;
    /**
     * Average output temperature of a gas burner unit in degC.
     *
     * <p>--> Source?
     */
    public double p_avgOutputTemperatureGasBurner_degC;
    /**
     * https://www.warmteservice.nl/Verwarming/CV-ketel/HR-Combiketel/c/163 -> Minimum ranged van 4 -
     * 7.8 -> gekozen voor 6
     */
    public double p_minGasBurnerOutputCapacity_kW;
    /**
     * Average heating efficiency of a hydrogen burner.
     *
     * <p>-
     * https://h2sciencecoalition.com/blog/hydrogen-for-heating-a-comparison-with-heat-pumps-part-1/
     *
     * <p>- https://www.csrf.ac.uk/blog/hydrogen-for-heating/
     */
    public double p_avgEfficiencyHydrogenBurner_fr;
    /**
     * Average output temperature of a hydrogen burner unit in degC.
     *
     * <p>--> Source?
     */
    public double p_avgOutputTemperatureHydrogenBurner_degC;
    /**
     * Zelfde gekozen als gasbrander.
     */
    public double p_minHydrogenBurnerOutputCapacity_kW;
    /**
     * Average heating efficiency of a district heating delivery set Set as 0.8 to account for the
     * losses of the heatgrid, as they are not yet part of our model.
     * https://www.grundfos.com/nl/learn/research-and-insights/pipe-heat-loss
     * https://www.klimaat030.nl/warmteverlies-van-stadsverwarming-gigantisch/
     */
    public double p_avgEfficiencyDistrictHeatingDeliverySet_fr;
    /**
     * Average output temperature of a districtheating delivery set in degC.
     *
     * <p>70 -> https://www.nplw.nl/warmtenet/warmtetechnieken/middentemperatuur-warmtenet
     */
    public double p_avgOutputTemperatureDistrictHeatingDeliverySet_degC;
    /**
     * 25 kw is a default set:
     * https://www.acm.nl/nl/energie/warmte-en-koude/warmtetarieven/tarieven-warmte-en-koude
     */
    public double p_minDistrictHeatingDeliverySetOutputCapacity_kW;
    /**
     * https://hallostroom.nl/zonnepanelen/opbrengst/per-m2/ --> 177 W/m2
     * https://www.zonneplan.nl/kenniscentrum/zonnepanelen/vermogen --> 212 W/m2
     * https://www.zonnepanelennoord.nl/vermogen-zonnepanelen/ --> 215 W/m2
     */
    public double p_avgPVPower_kWpm2;
    public double p_avgAnnualProductionPV_kWhpWp;
    /**
     * Parameter used to estimate the total solar production in a year in a function like:
     * p_avgFullLoadHoursPV_hr * kWp_of_PV_panels = XXX kWh pv production in a year.
     */
    // survey-only: PV full-load hours; read by
    public double p_avgFullLoadHoursPV_hr;
    // f_getPreprocessedElectricityConsumptionTotal (feedin present,
    // production null, pvPower>0). UNPOPULATED in the headless
    // demand-relevant subset (stays 0.0) -> MUST be wired in
    // f_setAVGC_data before survey-company parity.
    /**
     * value for the ratio of the avg Usable Roof Area For PV fr
     */
    public double p_avgRatioRoofPotentialPV;
    /**
     * 1000
     */
    public double p_avgSolarFieldPower_kWppha;
    /**
     * Nameplate power of the largest ONSHORE wind turbine, in MW. AnyLogic default 7.5, sourced there from
     * windparkwieringermeer.nl. Only reader: the custom wind-park settings slider's upper bound (issue #156),
     * which the AnyLogic tabElectricity writes as
     * {@code sl_customGCWindfarmInstalledCapacity_MW.setRange(0.1, p_largestWindTurbine_land_MW)} - one custom
     * park is one turbine, so it cannot be built bigger than the biggest turbine that exists.
     */
    public double p_largestWindTurbine_land_MW;
    public OL_PVOrientation p_defaultPVOrientation;
    /**
     * Hour of year on which each month starts, non-leap year. Feeds {@code J_TimeParameters.monthStartHours},
     * which the monthly result aggregations index by month.
     */
    public double[] defaultMonthStartHours;
    /**
     * Hour of year on which each month starts, LEAP year (February gains 24 h, so every month from March on
     * shifts by 24). Selected over {@link #defaultMonthStartHours} when startYear % 4 == 0.
     */
    public double[] leapYearMonthStartHours;
    /**
     * 50% -> blijkt uit aangeleverde data door "kas als energiebron".
     * (https://www.kasalsenergiebron.nl/) Ook te vinden hier:
     * https://www.kasalsenergiebron.nl/content/nieuws/2023/E22001_Rapport_WKK_Barometer_2023.pdf
     */
    public double p_avgEfficiencyCHP_thermal_fr;
    /**
     * 42% -> blijkt uit aangeleverde data door "kas als energiebron".
     * (https://www.kasalsenergiebron.nl/) Ook te vinden hier:
     * https://www.kasalsenergiebron.nl/content/nieuws/2023/E22001_Rapport_WKK_Barometer_2023.pdf
     */
    public double p_avgEfficiencyCHP_electric_fr;
    /**
     * Average output temperature of a hydrogen burner unit in degC.
     *
     * <p>--> Source?
     */
    public double p_avgOutputTemperatureCHP_degC;
    public double p_avgPTPower_kWpm2;
    /**
     * https://www.econo.nl/m24hpcpc-400-h2-heatpipe-zonnecollector-prisma-pro-24-cpc -> +- 4 m2
     */
    public double p_avgPTPanelSize_m2;
    /**
     * ???
     */
    public double p_avgMaxHeatBufferTemperature_degC;
    public double p_avgMinHeatBufferTemperature_degC;
    /**
     * https://www.kachelplaats.nl/buffervaten-cv-houtkachels/ -> 50 liter per m2 zonnecollector =
     * 0.050 m3/m2
     */
    public double p_avgHeatBufferWaterVolumePerPTSurface_m3pm2;
    /**
     * https://www.kachelplaats.nl/buffervaten-cv-houtkachels/ -> 25 liter per kW warmtepomp vermogen
     * = 0.025 m3/kW
     */
    public double p_avgHeatBufferWaterVolumePerHPPower_m3pkW;
    /**
     * Average ratio of battery capacity over battery power. --> If battery capacity (in kWh) is twice
     * the battery power (in kW) --> ratio = 2.
     */
    public double p_avgRatioBatteryCapacity_v_Power;
    // Thermal model parametes
    /**
     * Manually calibrated value tested on 3 neighborhoods to get the total nbh yearly total to match
     * with the expected outcome.
     */
    public double p_PBL_HeatingLossFactor_fr;
    public Map<OL_GridConnectionInsulationLabel, Double> map_insulationLabel_lossfactorPerFloorSurface_WpKm2;
    /**
     * Roughly aligned with data-analysis/fitting by Zin Li (TU/e PhD) based on measured data of 100
     * houses in Dalenm during DACS-HW project. Increased by a factor ~2 after manual
     * testing/calibration by Gillis and Naud.
     */
    public double p_solarAbsorptionFloorSurfaceScalingFactor_fr;
    /**
     * Map that contains average values for the cooldown period in hours per insulation label. The
     * cooldown period is defined as the duration of time before a building is cooled down to the
     * outside temperature (when there is no internal heat source).
     *
     * <p>FIND SOURCE AND CORRECT THE NUMBERS BEFORE USE!
     */
    public Map<OL_GridConnectionInsulationLabel, Double> map_insulationLabel_cooldownPeriod_hr;
    public double p_heatCapacitySizingConstant_JpK;
    public double p_heatCapacitySizingSlope_JpKm2;
    public double p_heatCapacitySizingFactor_fr;
    // Vehicles
    /**
     * Bron???
     */
    public double p_avgEVMaxChargePowerCar_kW;
    /**
     * Bron???
     */
    public double p_avgEVMaxChargePowerVan_kW;
    /**
     * Bron???
     */
    public double p_avgEVMaxChargePowerTruck_kW;
    /**
     * -https://www.eonenergy.com/electric-vehicle-charging/running-costs-and-benefits/battery-capacity-and-lifespan.html
     *
     * <p>-https://www.edi.be/blog/laadstation-3/hoe-is-het-gesteld-met-de-autonomie-van-de-elektrische-auto-in-2023-12
     *
     * <p>40 kWh (kleine autos)
     *
     * <p>50-80 kWh (middel grote autos)
     *
     * <p>80-100 kWh (grote autos)
     *
     * <p>Minimaal: 116 kWh minimum nodig, anders soms negatieve SOC.
     */
    public double p_avgEVStorageCar_kWh;
    /**
     * ????
     */
    public double p_avgEVStorageVan_kWh;
    /**
     * ??
     */
    public double p_avgEVStorageTruck_kWh;
    /**
     * https://ev-database.org/nl/auto/1555/Tesla-Model-3: 0.142 kWh/km
     *
     * <p>https://www.vattenfall.nl/elektrische-auto/verbruik/
     *
     * <p>--> Tesla model 3: 15.1 kWh per 100 km --> 0.151 kWh/km --> Kia niro: 17.1 kWh per 100 km
     * --> 0.171 kWh/km --> taking 0.16 kWh/km as the average
     */
    public double p_avgEVEnergyConsumptionCar_kWhpkm;
    /**
     * praktijkverbruik van 26,9 kWh per 100 kilometer:
     * https://www.debedrijfswagenadviseurs.nl/praktijkverbruik-elektrische-bedrijfswagen/
     */
    public double p_avgEVEnergyConsumptionVan_kWhpkm;
    /**
     * https://www.elektrischevrachtwagen.nl/post/hoe-ver-kan-een-elektrische-vrachtwagen-rijden,
     * https://topsectorlogistiek.nl/wp-content/uploads/2024/06/20240126_Stappenplan-ZE-vrachtwagens.pdf
     * 0.9 - 1.7 kWh/km --> pak gemiddelde: 1.3
     */
    public double p_avgEVEnergyConsumptionTruck_kWhpkm;
    /**
     * https://www.unitedconsumers.com/blog/auto/zuinig-rijden.jsp
     */
    public double p_avgDieselConsumptionCar_kmpl;
    /**
     * https://www.unitedconsumers.com/blog/auto/zuinig-rijden.jsp
     */
    public double p_avgGasolineConsumptionCar_kmpl;
    public double p_avgDieselConsumptionCar_kWhpkm;
    public double p_avgGasolineConsumptionCar_kWhpkm;
    /**
     * https://www.webfleet.com/nl_nl/webfleet/blog/hoeveel-diesel-verbruikt-een-vrachtwagen-per-kilometer/
     *
     * <p>11 liter per 100 km = 9.1 km per liter.
     */
    public double p_avgDieselConsumptionVan_kmpl;
    public double p_avgDieselConsumptionVan_kWhpkm;
    /**
     * https://www.webfleet.com/nl_nl/webfleet/blog/hoeveel-diesel-verbruikt-een-vrachtwagen-per-kilometer/
     *
     * <p>--> 25 - 30 - 40 liter per 100 km. = 4 - 3.33 - 2.5 km per l Heavely dependend on load,
     * city/highway, etc. For now: Picking 3.33 km per l
     */
    public double p_avgDieselConsumptionTruck_kmpl;
    public double p_avgDieselConsumptionTruck_kWhpkm;
    /**
     * https://magnuscmd.com/hydrogen-fuel-cell-vehicles-a-threat-to-the-electric-car/
     *
     * <p>--> avg: 29 kWh per 100 km --> 0.29 kWh/km
     */
    public double p_avgHydrogenConsumptionCar_kWhpkm;
    /**
     * https://www.huiskes-kokkeler.nl/bedrijfswagens/volkswagen-bedrijfswagens/modellen/crafter-hymotion-concept
     * --> 1.4 kg Waterstof per 100 km = 0.014 kg/km --> 0.014 * 33.6 (p_hydrogenSpecificEnergy_kWh_kg
     * = 0.47 kWh/kg
     */
    public double p_avgHydrogenConsumptionVan_kWhpkm;
    /**
     * https://transportenmilieu.nl/nieuwsarchief/item/hyundai-op-waterstof-voor-havi-zwitserland -->
     * 6.6 kg Waterstof per 100 km = 0.066 kg/km --> 0.066 * 33.6 (p_hydrogenSpecificEnergy_kWh_kg =
     * 2.22 kWh/kg
     */
    public double p_avgHydrogenConsumptionTruck_kWhpkm;
    /**
     * When not using default charger profiles, this parameter is used to define how much J_EAEV
     * should be created per charger socket. To simulate a charging need.
     */
    public int p_defaultNrOfVehiclesPerChargerSocket;
    public int p_defaultNrOfSocketsPerCharger;
    /**
     * SOURCE!?!?!?!
     */
    public double p_v1gProbability;
    /**
     * SOURCE!?!?!?!
     */
    public double p_v2gProbability;
    /**
     * https://www.cbs.nl/nl-nl/visualisaties/verkeer-en-vervoer/verkeer/verkeersprestaties-personenautos
     */
    public double p_avgAnnualTravelDistancePrivateCar_km;
    /**
     * https://www.cbs.nl/nl-nl/visualisaties/verkeer-en-vervoer/verkeer/verkeersprestaties-personenautos
     */
    public double p_avgAnnualTravelDistanceCompanyCar_km;
    /**
     * Scaling factor used to scale down the average annual travel distance of the additional cars for
     * households that have multiple cars. SOURCE!???
     */
    // PHASE2B port-gap: AVGC_data agent param read by f_addCarsToHouses (default 0.6); the extractor
    // omitted it.
    public double p_avgAnnualTravelDistanceSecondVSFirstCar_fr;
    /**
     * https://www.cbs.nl/nl-nl/visualisaties/verkeer-en-vervoer/verkeer/verkeersprestaties-bestelautos
     * -> 4 jaar oude bestlbussen gemiddeld 22.2 duizend km in een jaar.
     */
    public double p_avgAnnualTravelDistanceVan_km;
    /**
     * https://www.cbs.nl/nl-nl/cijfers/detail/84651NED
     */
    public double p_avgAnnualTravelDistanceTruck_km;
    public double p_minAnnualTravelDistanceSurveyVehicle_km;
    // Emissions
    /**
     * data_Generic\Sources\CO2Emissions
     */
    public Map<OL_EnergyCarriers, Double> map_avgDirectCO2EmissionOfEnergyCarrier_kgpkWh;
    /**
     * data_Generic\Sources\CO2Emissions
     */
    public Map<OL_EnergyCarriers, Double> map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh;
    public J_AVGC_Economic_data economicAVGC;
    //// Constants
    /**
     * - https://www.greenchoice.nl/stroom-en-gas/bosgecompenseerd-gas/hoeveel-is-1-kuub-gas/ -
     * https://econvice.nl/op-gas-of-elektra-verwarmen-wat-is-gunstig/ -
     * https://www.joostdevree.nl/shtmls/calorische_waarde.shtml
     */
    public double p_gas_kWhpm3;
    /**
     * https://www.joostdevree.nl/shtmls/calorische_waarde.shtml
     */
    public double p_diesel_kWhpl;
    /**
     * https://www.joostdevree.nl/shtmls/calorische_waarde.shtml
     */
    public double p_gasoline_kWhpl;
    /**
     * https://www.engineeringtoolbox.com/water-thermal-properties-d_162.html -> 4185 J/kg K bij 20 *C
     *
     * <p>-> Verschilt eigenlijk met temperatuur, weer net iets lager bij 40 graden (4180), weer 4185
     * bij 60*C en net iets hoger bij 80 graden. (4197 bij 80 *C).
     *
     * <p>Voor nu gekozen voor 4185.
     */
    public double p_waterHeatCapacity_JpkgK;
    /**
     * https://www.sigmaaldrich.com/NL/en/substance/densitystandard998kgm318027732185 --> 998 kg/m3
     */
    public double p_waterDensity_kgpm3;
    /**
     * https://www.enapter.com/kb_post/what-is-the-energy-content-of-hydrogen
     *
     * <p>LHV = 3.00 kWh/Nm3 HHV = 3.54 kWh/Nm3
     */
    public double p_hydrogenEnergyDensity_kWh_Nm3;
    /**
     * https://www.cenex.co.uk/app/uploads/2021/05/Intro-to-hydrogen-1.pdf --> 33.6
     */
    public double p_hydrogenSpecificEnergy_kWh_kg;
    /**
     * https://keengas.com/gases/hydrogen/
     */
    public double p_hydrogenDensity_kg_Nm3;
    /**
     * http://www.uigi.com/o2_conv.html
     */
    public double p_oxygenDensity_kg_Nm3;
    /**
     * H20 = 2H + O MM H = 1.008 g/mol MM O = 16 g/mol --> 1.008*2/16 = 0.126. 0.126 g waterstof per g
     * water conversie. 1-0.126 = 0.874 g zuurstof per gram water conversie.
     *
     * <p>--> 1/0.126 =7.9365 gram zuurstof productie per gram waterstof productie.
     */
    public double p_oxygenProduction_kgO2pkgH2;

    /**
     * Default constructor
     */
    public J_AVGC_data() {
    }

    @Override
    public String toString() {
        return super.toString();
    }
}
