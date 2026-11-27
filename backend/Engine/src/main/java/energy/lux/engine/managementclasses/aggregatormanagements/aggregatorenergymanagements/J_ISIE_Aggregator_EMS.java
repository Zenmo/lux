package energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.J_ProfilePointer;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips.TripRecord;
import energy.lux.engine.actors.EnergyCoop;
import com.fasterxml.jackson.annotation.JsonIgnore;
import energy.lux.engine.dataclasses.J_HeatingPreferences;
import energy.lux.engine.dataclasses.J_MarketFeedbackWeights;
import energy.lux.engine.dataclasses.J_NationalFlexPowers;
import energy.lux.engine.dataclasses.J_PriceCurves;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.energyassets.J_EAEV.EVTrip;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.holonalgorithms.*;
import energy.lux.engine.managementclasses.aggregatormanagements.I_AggregatorAssetManagement;
import energy.lux.engine.managementclasses.aggregatormanagements.aggregatorbatterymanagements.I_AggregatorBatteryManagement;
import energy.lux.engine.managementclasses.aggregatormanagements.aggregatorchargingmanagements.I_AggregatorChargingManagement;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementExternalSetpoint;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargingRequest;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.J_ChargingManagementExternalSetpoint;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.J_ChargingManagementSimple;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.I_HeatingManagement;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingFunctionLibrary;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementPIcontrol;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementISIE;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementPIcontrolHybridHeatpump;
import energy.lux.engine.optionlists.OL_AmbientTempType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.utils.DoubleCompare;
import java.util.*;

import lombok.Getter;
import org.apache.commons.lang3.tuple.Pair;

/**
 * J_ISIE_Aggregator_EMS
 */
public class J_ISIE_Aggregator_EMS implements I_AggregatorEnergyManagement {
    private EnergyCoop energyCoop;
    private J_TimeParameters timeParameters;

    // Inherent asset management that the EMS handles itself
    List<Class<? extends I_AggregatorAssetManagement>> internalAggregatorAssetManagements = new ArrayList<>(
            Arrays.asList(I_AggregatorChargingManagement.class, I_AggregatorBatteryManagement.class)
    );
    List<Class<? extends I_AggregatorAssetManagement>> supportedExternalAggregatorAssetManagements = new ArrayList<>();
    Map<Class<? extends I_AggregatorAssetManagement>, I_AggregatorAssetManagement> activeExternalAggregatorAssetManagements =
            new HashMap<>();

    // Changing this requires updating the trip tracker
    private final double FORECAST_TIME_H = 24.0;
    private final int TIMESTEPS_IN_FORECAST = 96;

    // How much the national price rises per GW of extra demand. The market feedback parameters are based on it.
    private final double NATIONAL_PRICE_ELASTICITY_EURPMWHPGW = 5.0;

    private final int POWERSTEPS_NR = 20;

    // What a house pays on top of the price for what it takes from the grid, and does not get back on what it
    // feeds in. Zero by default, which schedules as before these existed.
    private double VAT_FR = 0.0;
    private double ENERGY_TAX_EURPMWH = 0.0;
    // The grid operator's time of use tariff, charged on top of the price only on what a house takes from the grid.
    // Null: no tariff. dailyTimeOfUseTariff_eurpMWh is its forecast for the day being planned.
    private J_ProfilePointer timeOfUseTariffProfile = null;
    private double[] dailyTimeOfUseTariff_eurpMWh;
    private double CONGESTIONFACTOR_EURPMWHPKW = 1000.0;
    private double CONGESTIONDEADZONE_FR = 0.9;
    private double congestionDeadzone_kW;

    private final double PRICE_SPREAD_THRESHOLD_EURPMWH = 10.0;

    // Every EV, V1G and V2G. Placeholders until the project settles them.
    // The target an EV leaves with is its trip need, the tracker's 10 kWh buffer included, or this share of its
    // battery when that is more. ISIE assumes every EV leaves at 80%. Its trip then takes the energy of the next
    // charging session, so the EV comes home at 80% minus what that session charges.
    private final double EV_MINIMUM_DEPARTURE_SOC_FR = 0.8;
    // How many timesteps before a departure its target must be met already. None needed while J_EVTimeline plans
    // exactly the timesteps the setpoints are carried out in.
    private final int EV_DEPARTURE_MARGIN_TIMESTEPS = 0;
    // The setpoints of a timestep are set at the end of the timestep before, see operateAggregatorEnergyManagement,
    // also for an EV that is still away, so it is steered from the timestep it comes home in.
    private final int EV_PLUGGED_IN_DELAY_TIMESTEPS = 0;
    private final int EV_STATE_OF_CHARGE_READ_DELAY_TIMESTEPS = 1;

    // V2G, for the EVs whose charging management has it active. Placeholders until the project settles them.
    // The floor is a setting, one value for every EV, see setV2GMinimumStateOfCharge_fr.
    private double V2G_MINIMUM_SOC_FR = 0.2;
    // Wear of the EV battery: a spread below this is not worth a cycle.
    private final double V2G_PRICE_SPREAD_THRESHOLD_EURPMWH = 50.0;
    // A departure counts as below its target, and an EV as below its floor, when it misses it by more than this.
    private final double STATE_OF_CHARGE_TOLERANCE_KWH = 0.001;

    // The least power an EV of scaling 1 can charge and discharge at, for every EV and charger alike. Zero by default,
    // which schedules as before these existed. The batteries of houses have no minimum.
    private double EV_MINIMUM_CHARGE_POWER_KW = 0.0;
    private double EV_MINIMUM_DISCHARGE_POWER_KW = 0.0;
    private boolean evBelowMinimumDischargePowerWarnedAbout = false;

    // Below this COP a hybrid heats with its gas burner, so the plan gives its heat pump no room there. Probably high;
    // still to be tuned.
    private double HYBRID_HEATPUMP_COP_SWITCH_R = 3.0;
    // Plan unmet heat below this is rounding and not reported.
    private final double UNMET_HEAT_TOLERANCE_KWH = 0.001;
    // The heat chains end the day holding the next day's draws until this hour, its first cheap slot. The next day's
    // prices are not known when its plan is made, so this stands in for them: in the 2050 day-ahead prices of ISIE the
    // night price falls from midnight to its lowest around 04:00 (77 against 94 EUR/MWh at 00:00, averaged over the year).
    private final double END_OF_DAY_FLOOR_COVERS_UNTIL_H = 4.0;

    // GridConnection ID to the (24 hour) EV charging profile. Supports only one EV per GC.
    private Map<String, double[]> evProfilesMap = new HashMap<String, double[]>();
    // GridConnection ID to the (24 hour) battery profile. Supports only one battery per GC.
    private Map<String, double[]> batteryProfilesMap = new HashMap<String, double[]>();
    // GridConnection ID to the (24 hour) heat its heat pump puts into each chain, for houses on J_HeatingManagementISIE.
    private Map<String, double[]> hotWaterHeatProfilesMap = new HashMap<String, double[]>();
    private Map<String, double[]> spaceHeatingHeatProfilesMap = new HashMap<String, double[]>();
    // GridConnection ID to the floor the plan keeps its V2G EV above.
    private Map<String, double[]> v2gFloorsMap = new HashMap<String, double[]>();
    // GridConnection ID to what its EV requires over the whole run.
    private Map<String, J_EVChargingRequirement> chargingRequirementsMap =
            new HashMap<String, J_EVChargingRequirement>();
    // GridConnection ID to the departures of its EV that are still to be checked, in order.
    private Map<String, Deque<DepartureCheck>> departureChecksMap = new HashMap<String, Deque<DepartureCheck>>();
    // Kinds of asset and management already warned about, so that each is warned about once.
    private Set<String> assetsOutsideTheForecastWarnedAbout = new HashSet<String>();
    // Since the start of the simulation, or of the rapid run while one runs.
    private int departuresChecked = 0;
    private int departuresBelowTarget = 0;
    @Getter
    private int lastRapidRunDeparturesChecked = 0;
    @Getter
    private int lastRapidRunDeparturesBelowTarget = 0;
    // Since the start of the simulation, or of the rapid run while one runs.
    private int timeStepsCheckedAgainstFloor = 0;
    private int timeStepsBelowFloor = 0;
    @Getter
    private int lastRapidRunTimeStepsCheckedAgainstFloor = 0;
    @Getter
    private int lastRapidRunTimeStepsBelowFloor = 0;
    // Since the start of the simulation, or of the rapid run while one runs.
    private double plannedUnmetHeat_kWh = 0;
    private int heatingTimeStepsChecked = 0;
    private int heatingTimeStepsWithChangedSetpoints = 0;
    @Getter
    private double lastRapidRunPlannedUnmetHeat_kWh = 0;
    @Getter
    private int lastRapidRunHeatingTimeStepsChecked = 0;
    @Getter
    private int lastRapidRunHeatingTimeStepsWithChangedSetpoints = 0;

    // The price curves the plans were made on, see J_PriceCurves. The live simulation and a rapid run each keep their
    // own; created at the first plan, so a simulation that never plans keeps none.
    @JsonIgnore
    private J_PriceCurves priceCurves;
    @JsonIgnore
    private J_PriceCurves priceCurvesStored;
    @JsonIgnore
    private J_PriceCurves lastRapidRunPriceCurves;

    private static final long SCHEDULE_SEED = 20260916L;
    private Random scheduleRandom = new Random(SCHEDULE_SEED);

    // Stored States
    private Random scheduleRandomStored;
    private Map<String, double[]> evProfilesMapStored;
    private Map<String, double[]> batteryProfilesMapStored;
    private Map<String, double[]> hotWaterHeatProfilesMapStored;
    private Map<String, double[]> spaceHeatingHeatProfilesMapStored;
    private double plannedUnmetHeatStored_kWh;
    private int heatingTimeStepsCheckedStored;
    private int heatingTimeStepsWithChangedSetpointsStored;
    private Map<String, double[]> v2gFloorsMapStored;
    private Map<String, Deque<DepartureCheck>> departureChecksMapStored;
    private int departuresCheckedStored;
    private int departuresBelowTargetStored;
    private int timeStepsCheckedAgainstFloorStored;
    private int timeStepsBelowFloorStored;

    /**
     * Empty constructor for serialization
     */
    public J_ISIE_Aggregator_EMS() {
    }

    /**
     * Default constructor
     */
    public J_ISIE_Aggregator_EMS(EnergyCoop energyCoop, J_TimeParameters timeParameters) {
        this.energyCoop = energyCoop;
        EnergyModel energyModel = energyCoop.energyModel;
        this.timeParameters = timeParameters;
        if (energyCoop.f_getAllChildMemberGridConnections().size() > 0) {
            String parentNodeId = energyCoop.f_getAllChildMemberGridConnections().get(0).p_parentNodeElectricID;
            GridNode gn = findFirst(energyModel.pop_gridNodes, x -> x.p_gridNodeID.equals(parentNodeId));
            if (gn != null) {
                this.congestionDeadzone_kW = this.CONGESTIONDEADZONE_FR * gn.p_capacity_kW;
            }
        }
    }

    /**
     * Where the schedule stands after the assets scheduled so far: the load of the coop, the price curve with
     * their market feedback, and the forecast net load of every member grid connection, which decides whether a
     * house imports or exports in a timestep.
     */
    private record EnergyPosition(
            double[] load_kW,
            double[] marketPriceCurve_eurpMWh,
            Map<String, double[]> gridConnectionLoads_kW
    ) {}

    /**
     * A planned departure of an EV: the timestep it leaves in, counted from hour 0 as t_h is, and the state of
     * charge it should leave with. That is its target, or less when the plan itself could not reach it.
     */
    private record DepartureCheck(int departureTimeStep, double requiredSOC_kWh) {}

    /**
     * The summed maximum power of each kind of flex asset the aggregator plans. The coop's fleet of a kind stands for
     * the national fleet of that kind: the market feedback of one asset is its share of the fleet, so the whole fleet
     * at full power moves the price as much as the national fleet would. Without this every asset moved the price as
     * the whole national fleet, and the 224 heat pumps of ISIE raised the price the EVs saw to ten times the day-ahead.
     * Only used while there are no market feedback weights.
     */
    private record FleetPowers(double heatPumps_kW, double evs_kW, double v2gEVs_kW, double batteries_kW) {}

    private FleetPowers fleetPowers;

    // How many assets in the country one planned asset stands for. Null: the coop's fleet stands for the national
    // fleet of nationalFlexPowers, see FleetPowers.
    private J_MarketFeedbackWeights marketFeedbackWeights;

    private J_NationalFlexPowers nationalFlexPowers = J_NationalFlexPowers.KOERSVASTE_MIDDENWEG_2050;
    private boolean fleetMarketFeedbackLogged = false;

    private static final double KILOWATTS_PER_GIGAWATT = 1_000_000.0;

    /**
     * From then on an asset moves the price as much as the assets in the country it stands for, instead of as its
     * share of the national fleet of the constants. A neighbourhood is then one of several that together stand for
     * the country.
     */
    public void setMarketFeedbackWeights(J_MarketFeedbackWeights marketFeedbackWeights) {
        this.marketFeedbackWeights = marketFeedbackWeights;
    }

    public J_MarketFeedbackWeights getMarketFeedbackWeights() {
        return this.marketFeedbackWeights;
    }

    /**
     * The national fleet the coop's fleet stands for while there are no market feedback weights. Koersvaste
     * Middenweg 2050 unless set; J_NationalFlexPowers has the other ISIE scenarios.
     */
    public void setNationalFlexPowers(J_NationalFlexPowers nationalFlexPowers) {
        if (nationalFlexPowers == null) {
            throw new IllegalArgumentException("The national flex powers cannot be null");
        }
        this.nationalFlexPowers = nationalFlexPowers;
    }

    public J_NationalFlexPowers getNationalFlexPowers() {
        return this.nationalFlexPowers;
    }

    public void setCongestionFactor(double CongestionFactor_eurpMWhpkW) {
        this.CONGESTIONFACTOR_EURPMWHPKW = CongestionFactor_eurpMWhpkW;
    }

    public double getCongestionFactor_eurpMWhpkW() {
        return this.CONGESTIONFACTOR_EURPMWHPKW;
    }

    // The load of the coop above which every kW is charged the congestion factor, a share of the capacity of its grid node.
    public double getCongestionDeadzone_kW() {
        return this.congestionDeadzone_kW;
    }

    public void setImportTaxes(double VAT_fr, double energyTax_eurpMWh) {
        this.VAT_FR = VAT_fr;
        this.ENERGY_TAX_EURPMWH = energyTax_eurpMWh;
    }

    /**
     * The tariff is not part of the day-ahead price profile: a house pays it on what it takes from the grid and earns
     * nothing of it on what it feeds in, so V2G and batteries cannot trade on it.
     */
    public void setTimeOfUseTariff(J_ProfilePointer timeOfUseTariffProfile) {
        if (timeOfUseTariffProfile == null) {
            throw new IllegalArgumentException("The time of use tariff profile cannot be null");
        }
        this.timeOfUseTariffProfile = timeOfUseTariffProfile;
    }

    // Null when no tariff is set.
    public J_ProfilePointer getTimeOfUseTariffProfile() {
        return this.timeOfUseTariffProfile;
    }

    /**
     * The plan of an EV then holds per timestep either no power or at least the minimum of that direction. A charger
     * has a minimum current, so charging on one phase and discharging on three give different minimum powers. Near a
     * full battery J_EAEV still charges less than planned.
     */
    public void setEVMinimumPowers(double minimumChargePower_kW, double minimumDischargePower_kW) {
        if (minimumChargePower_kW < 0 || minimumDischargePower_kW < 0) {
            throw new IllegalArgumentException(String.format(
                    "EV minimum powers cannot be negative, got %s kW charging and %s kW discharging",
                    minimumChargePower_kW,
                    minimumDischargePower_kW
            ));
        }
        this.EV_MINIMUM_CHARGE_POWER_KW = minimumChargePower_kW;
        this.EV_MINIMUM_DISCHARGE_POWER_KW = minimumDischargePower_kW;
    }

    /**
     * V2G never discharges an EV below this share of its battery. The share the owner keeps for an unplanned trip;
     * the ISIE ESDL states it per charge point, and the loader sets it here when all charge points agree.
     */
    public void setV2GMinimumStateOfCharge_fr(double minimumStateOfCharge_fr) {
        if (minimumStateOfCharge_fr < 0 || minimumStateOfCharge_fr >= 1) {
            throw new IllegalArgumentException(
                    "The V2G minimum state of charge must be at least 0 and below 1, got " + minimumStateOfCharge_fr
            );
        }
        this.V2G_MINIMUM_SOC_FR = minimumStateOfCharge_fr;
    }

    public double getV2GMinimumStateOfCharge_fr() {
        return this.V2G_MINIMUM_SOC_FR;
    }

    /**
     * Also handed to every J_HeatingManagementISIE, so a house without a plan heats with the same switch.
     */
    public void setHybridHeatPumpCOPSwitch(double COPSwitch_r) {
        if (!(COPSwitch_r > 0)) {
            throw new IllegalArgumentException("The COP switch of hybrid heat pumps must be above 0, got " + COPSwitch_r);
        }
        this.HYBRID_HEATPUMP_COP_SWITCH_R = COPSwitch_r;
    }

    public double getHybridHeatPumpCOPSwitch_r() {
        return this.HYBRID_HEATPUMP_COP_SWITCH_R;
    }

    /**
     * Makes the schedule at the start of the simulation and every day one timestep before midnight, and executes it.
     * Before the first schedule the assets have no defined behaviour; the external setpoint asset managements operate
     * them in that first timestep (with powerFraction 0 by default).
     */
    /**
     * Plans the first day before its first timestep is carried out. Every later day is planned at the end of the
     * timestep before it, in operateAggregatorEnergyManagement; the first day has no timestep before it, and planning
     * it at the end of its own first timestep would plan a timestep that has already happened.
     */
    @Override
    public void prepareFirstTimeStep(J_TimeVariables timeVariables) {
        double timeAtStartForecast_h = timeVariables.getT_h();
        this.clearEVSchedules();
        this.createFlexAssetSchedules(timeAtStartForecast_h);
        this.setSetpoints(roundToInt(timeVariables.getTimeOfDay_h() / this.timeParameters.getTimeStep_h()));
    }

    /**
     * Runs after the grid connections have carried out a timestep, so the setpoints it sets hold for the next one.
     * At the end of the last timestep of a day it plans the next day.
     */
    public void operateAggregatorEnergyManagement(J_TimeVariables timeVariables) {
        this.checkDepartures(timeVariables);
        this.checkFloors(timeVariables);
        this.checkHeatingSetpoints();

        if (DoubleCompare.equals(timeVariables.getTimeOfDay_h(), 24.0 - this.timeParameters.getTimeStep_h())) {
            double timeAtStartForecast_h = timeVariables.getT_h() + this.timeParameters.getTimeStep_h();
            this.clearEVSchedules();
            this.createFlexAssetSchedules(timeAtStartForecast_h);
        }

        int timeStepOfToday = (roundToInt(timeVariables.getTimeOfDay_h() / this.timeParameters.getTimeStep_h()) + 1)
                % this.TIMESTEPS_IN_FORECAST;
        this.setSetpoints(timeStepOfToday);
    }

    // Hands every managed asset its setpoint of this timestep of the day's plan.
    private void setSetpoints(int timeStepOfToday) {
        for (GridConnection gc : this.energyCoop.f_getAllChildMemberGridConnections()) {
            // EVs
            if (gc.c_electricVehicles.size() > 0) {
                if (gc.f_getChargingManagement() instanceof J_ChargingManagementExternalSetpoint chargingManagement) {
                    // Keyed by the EV, which is its own charging request, and set also while it is away: an EV that
                    // comes home in the next timestep registers at its charge point before its charging is managed,
                    // and an EV that is away then has its setpoint ignored.
                    J_EAEV ev = gc.c_electricVehicles.get(0);
                    double[] evProfile_kW = this.findEVProfile(gc);
                    Map<I_ChargingRequest, Double> chargingSetpoints = new HashMap<I_ChargingRequest, Double>();
                    chargingSetpoints.put(ev, evProfile_kW[timeStepOfToday]);
                    chargingManagement.setChargingSetpoints(chargingSetpoints);
                }
            }

            // Batteries
            if (gc.p_batteryAsset != null) {
                if (gc.f_getBatteryManagement() instanceof J_BatteryManagementExternalSetpoint batteryManagement) {
                    double[] batteryProfile_kW = batteryProfilesMap.get(gc.p_gridConnectionID);
                    batteryManagement.setChargeSetpoint_kW(batteryProfile_kW[timeStepOfToday]);
                }
            }

            // Heat pumps
            if (gc.f_getHeatingManagement() instanceof J_HeatingManagementISIE heatingManagement) {
                heatingManagement.setHybridCOPSwitch_r(this.HYBRID_HEATPUMP_COP_SWITCH_R);
                double[] spaceHeatingHeat_kW = this.spaceHeatingHeatProfilesMap.get(gc.p_gridConnectionID);
                if (heatingManagement.isPlannedByAggregator() && spaceHeatingHeat_kW != null) {
                    double[] hotWaterHeat_kW = this.hotWaterHeatProfilesMap.get(gc.p_gridConnectionID);
                    heatingManagement.setHeatSetpoints_kW(
                            hotWaterHeat_kW[timeStepOfToday],
                            spaceHeatingHeat_kW[timeStepOfToday]
                    );
                }
            }
        }
    }

    // Missing when the engine never called prepareFirstTimeStep, so that the first day has no plan.
    private double[] findEVProfile(GridConnection gc) {
        double[] evProfile_kW = this.evProfilesMap.get(gc.p_gridConnectionID);
        if (evProfile_kW == null) {
            throw new IllegalStateException(
                    "No charging plan for the EV of grid connection " + gc.p_gridConnectionID
                    + "; was prepareFirstTimeStep called before the first timestep?"
            );
        }
        return evProfile_kW;
    }

    /**
     * Counts every timestep a house that followed a plan had to change a setpoint to keep a chain from running below
     * empty or overflowing. The plan and the house use the same model, so a change means the house drifted from it.
     */
    private void checkHeatingSetpoints() {
        for (GridConnection gridConnection : this.energyCoop.f_getAllChildMemberGridConnections()) {
            if (gridConnection.f_getHeatingManagement() instanceof J_HeatingManagementISIE heatingManagement
                    && heatingManagement.isLastTimeStepPlanned()) {
                this.heatingTimeStepsChecked++;
                if (heatingManagement.getSetpointsChangedInLastTimeStep() > 0) {
                    this.heatingTimeStepsWithChangedSetpoints++;
                }
            }
        }
    }

    private void clearEVSchedules() {
        this.evProfilesMap.clear();
        this.v2gFloorsMap.clear();
    }


    /**
     * Counts every planned departure of an EV that leaves below what it should have. A departure is checked
     * after the timestep the EV leaves in has run, while the EV is away: the state of charge does not change
     * during a trip until the EV comes home. A trip that starts and ends within one timestep is never seen away;
     * its check is dropped rather than made at the next departure, after that trip's energy is gone.
     */
    private void checkDepartures(J_TimeVariables timeVariables) {
        int timeStepJustRun = roundToInt(timeVariables.getT_h() / this.timeParameters.getTimeStep_h());
        for (GridConnection gc : this.energyCoop.f_getAllChildMemberGridConnections()) {
            Deque<DepartureCheck> departureChecks = this.departureChecksMap.get(gc.p_gridConnectionID);
            if (departureChecks == null) {
                continue;
            }
            DepartureCheck latestDeparture = null;
            while (!departureChecks.isEmpty() && departureChecks.peekFirst().departureTimeStep() <= timeStepJustRun) {
                latestDeparture = departureChecks.pollFirst();
            }
            J_EAEV ev = gc.c_electricVehicles.get(0);
            if (latestDeparture != null && !ev.getAvailability()) {
                this.checkDeparture(gc, ev, latestDeparture, timeVariables.getT_h());
            }
        }
    }

    private void checkDeparture(GridConnection gc, J_EAEV ev, DepartureCheck departureCheck, double time_h) {
        this.departuresChecked++;
        if (ev.getCurrentSOC_kWh() < departureCheck.requiredSOC_kWh() - STATE_OF_CHARGE_TOLERANCE_KWH) {
            this.departuresBelowTarget++;
            traceln(
                    "EV of grid connection %s left by hour %s with %s kWh, below the %s kWh it should have",
                    gc.p_gridConnectionID,
                    time_h,
                    roundToDecimal(ev.getCurrentSOC_kWh(), 2),
                    roundToDecimal(departureCheck.requiredSOC_kWh(), 2)
            );
        }
    }

    /**
     * Counts every timestep a V2G EV ends below the floor its plan keeps it above. The scheduler never plans below
     * the floor, so an EV below it means its state of charge drifted from the plan. Only an EV that is home is
     * checked: during a trip its state of charge is still the one it left with, while the floor already counts the
     * trip's energy as gone. Runs before a new plan replaces the floors, on the timestep the last plan ended with.
     */
    private void checkFloors(J_TimeVariables timeVariables) {
        int timeStepOfTodayJustRun = roundToInt(timeVariables.getTimeOfDay_h() / this.timeParameters.getTimeStep_h());
        for (GridConnection gc : this.energyCoop.f_getAllChildMemberGridConnections()) {
            double[] floor_kWh = this.v2gFloorsMap.get(gc.p_gridConnectionID);
            if (floor_kWh == null) {
                continue;
            }
            J_EAEV ev = gc.c_electricVehicles.get(0);
            if (ev.getAvailability()) {
                this.checkFloor(gc, ev, floor_kWh[timeStepOfTodayJustRun], timeVariables.getT_h());
            }
        }
    }

    private void checkFloor(GridConnection gc, J_EAEV ev, double floor_kWh, double time_h) {
        this.timeStepsCheckedAgainstFloor++;
        if (ev.getCurrentSOC_kWh() < floor_kWh - STATE_OF_CHARGE_TOLERANCE_KWH) {
            this.timeStepsBelowFloor++;
            traceln(
                    "EV of grid connection %s ended the timestep at hour %s with %s kWh, below its V2G floor of %s kWh",
                    gc.p_gridConnectionID,
                    time_h,
                    roundToDecimal(ev.getCurrentSOC_kWh(), 2),
                    roundToDecimal(floor_kWh, 2)
            );
        }
    }

    private void createFlexAssetSchedules(double timeAtStartForecast_h) {
        double[] dailyPriceCurve_eurpMWh = this.getDailyPriceCurve(timeAtStartForecast_h);
        this.fleetPowers = this.measureFleetPowers();
        this.logFleetMarketFeedbackOnce();
        this.dailyTimeOfUseTariff_eurpMWh = this.getDailyTimeOfUseTariff(timeAtStartForecast_h);

        // Start with the load of the fixed assets and of the gridconnections the aggregator does not manage
        Map<String, double[]> gridConnectionLoads_kW = new HashMap<>();
        double[] totalLoad_kW = this.estimateTotalLoadOtherGridConnectionsAndAssets(
                timeAtStartForecast_h,
                gridConnectionLoads_kW
        );
        // Shuffle a copy of the GCs, so that it is random which GCs get 'the most' flexibility. Sorted first, so the
        // shuffle does not depend on the order the coop happens to hold its members in.
        List<GridConnection> gcList = new ArrayList<>(this.energyCoop.f_getAllChildMemberGridConnections());
        gcList.sort(Comparator.comparing(gc -> gc.p_gridConnectionID));
        Collections.shuffle(gcList, this.scheduleRandom);

        EnergyPosition energyPosition = new EnergyPosition(totalLoad_kW, dailyPriceCurve_eurpMWh, gridConnectionLoads_kW);
        this.recordPriceCurve(J_PriceCurves.Stage.DAY_AHEAD, timeAtStartForecast_h, energyPosition);

        // Heat pumps first: their windows are the shortest, a few hours of buffer, and their demand cannot move to
        // another day.
        energyPosition = this.createHeatPumpSchedules(timeAtStartForecast_h, gcList, energyPosition);
        this.recordPriceCurve(J_PriceCurves.Stage.AFTER_HEAT_PUMPS, timeAtStartForecast_h, energyPosition);
        energyPosition = this.createEVSchedules(timeAtStartForecast_h, gcList, energyPosition);
        this.recordPriceCurve(J_PriceCurves.Stage.AFTER_EVS, timeAtStartForecast_h, energyPosition);
        energyPosition = this.createBatterySchedules(timeAtStartForecast_h, gcList, energyPosition);
        this.recordPriceCurve(J_PriceCurves.Stage.AFTER_BATTERIES, timeAtStartForecast_h, energyPosition);
    }

    private void recordPriceCurve(J_PriceCurves.Stage stage, double timeAtStartForecast_h, EnergyPosition position) {
        if (this.priceCurves == null) {
            this.priceCurves = J_PriceCurves.forRun(this.timeParameters);
        }
        this.priceCurves.record(stage, timeAtStartForecast_h, position.marketPriceCurve_eurpMWh());
    }

    @Override
    public J_PriceCurves getLastRapidRunPriceCurves() {
        return this.lastRapidRunPriceCurves;
    }

    private EnergyPosition createHeatPumpSchedules(
            double timeAtStartForecast_h,
            List<GridConnection> gcList,
            EnergyPosition energyPosition
    ) {
        for (GridConnection gridConnection : gcList) {
            if (gridConnection.f_getHeatingManagement() instanceof J_HeatingManagementISIE heatingManagement
                    && heatingManagement.isPlannedByAggregator()) {
                energyPosition = this.createGridConnectionHeatPumpSchedule(
                        timeAtStartForecast_h,
                        gridConnection,
                        heatingManagement,
                        energyPosition
                );
            }
        }
        return energyPosition;
    }

    private EnergyPosition createGridConnectionHeatPumpSchedule(
            double timeAtStartForecast_h,
            GridConnection gridConnection,
            J_HeatingManagementISIE heatingManagement,
            EnergyPosition energyPosition
    ) {
        J_VirtualHeatPump virtualHeatPump = this.createVirtualHeatPump(timeAtStartForecast_h, heatingManagement);
        double[] totalLoad_kW = energyPosition.load_kW();
        double marketFeedback_eurpMWhpkW = this.heatPumpMarketFeedback_eurpMWhpkW(heatingManagement);
        double[] gridConnectionLoad_kW = getGridConnectionLoad(energyPosition, gridConnection);
        J_VirtualMarket market = this.createMarket(
                energyPosition.marketPriceCurve_eurpMWh(),
                marketFeedback_eurpMWhpkW,
                gridConnectionLoad_kW
        );

        double[] heatPumpProfile_kW = J_HeatPumpScheduler.scheduleWrapper(
                totalLoad_kW,
                virtualHeatPump,
                market,
                this.timeParameters.getTimeStep_h()
        );
        addProfile(totalLoad_kW, heatPumpProfile_kW);
        addProfile(gridConnectionLoad_kW, heatPumpProfile_kW);
        this.storeHeatPumpPlan(gridConnection, heatingManagement, virtualHeatPump);
        this.countUnmetHeat(gridConnection, virtualHeatPump, timeAtStartForecast_h);

        double[] dailyPriceCurve_eurpMWh = market.getMarketFeedbackDailyPriceCurve_eurpMWh(heatPumpProfile_kW);
        return new EnergyPosition(totalLoad_kW, dailyPriceCurve_eurpMWh, energyPosition.gridConnectionLoads_kW());
    }

    /**
     * The heat pump of a house with its chains: the hot water chain first, when the house has a hot water buffer,
     * then the space heating chain. The hot water of a hybrid never enters the plan: its gas burner heats it in the
     * timestep it is drawn. The hot water chain is heated at the COP of the hot water output temperature, the space
     * heating chain at the COP of the heat pump itself.
     */
    private J_VirtualHeatPump createVirtualHeatPump(
            double timeAtStartForecast_h,
            J_HeatingManagementISIE heatingManagement
    ) {
        heatingManagement.setHybridCOPSwitch_r(this.HYBRID_HEATPUMP_COP_SWITCH_R);
        J_EAConversionHeatPump heatPump = heatingManagement.getHeatPump();
        // Today and the next day, for the end of day floor.
        double[] COP_r = this.forecastCOP_r(
                timeAtStartForecast_h,
                heatPump,
                heatPump.getOutputTemperature_degC(),
                2 * this.TIMESTEPS_IN_FORECAST
        );
        double[] maxElectricity_kW = this.forecastMaxElectricity_kW(heatingManagement, COP_r);
        double[] maxHeat_kW = multiplyArrays(maxElectricity_kW, COP_r);

        List<J_VirtualHeatChain> chains = new ArrayList<>();
        if (heatingManagement.getHotWaterBuffer() != null) {
            chains.add(this.createHotWaterChain(timeAtStartForecast_h, heatingManagement, maxElectricity_kW));
        }
        chains.add(this.createSpaceHeatingChain(timeAtStartForecast_h, heatingManagement, this.nextDayOf(maxHeat_kW)));
        return new J_VirtualHeatPump(
                this.todayOf(maxHeat_kW),
                this.todayOf(COP_r),
                heatPump.getInputCapacity_kW() / this.POWERSTEPS_NR,
                chains
        );
    }

    /**
     * The electricity the compressor can take, or 0 where the heat pump of a hybrid may not run.
     */
    private double[] forecastMaxElectricity_kW(J_HeatingManagementISIE heatingManagement, double[] COP_r) {
        double[] maxElectricity_kW = new double[COP_r.length];
        for (int i = 0; i < COP_r.length; i++) {
            maxElectricity_kW[i] = heatingManagement.heatPumpMayRun(COP_r[i])
                    ? heatingManagement.getHeatPump().getInputCapacity_kW()
                    : 0;
        }
        return maxElectricity_kW;
    }

    private double[] nextDayOf(double[] twoDays) {
        return Arrays.copyOfRange(twoDays, this.TIMESTEPS_IN_FORECAST, twoDays.length);
    }

    private double[] todayOf(double[] twoDays) {
        return Arrays.copyOf(twoDays, this.TIMESTEPS_IN_FORECAST);
    }

    private static double[] multiplyArrays(double[] a, double[] b) {
        double[] product = new double[a.length];
        for (int i = 0; i < a.length; i++) {
            product[i] = a[i] * b[i];
        }
        return product;
    }

    /**
     * The COP J_EAConversionHeatPump will have at this output temperature, from the forecast ambient temperature. A
     * heat pump on another source keeps the COP it has now, for its hot water too.
     */
    private double[] forecastCOP_r(
            double timeAtStartForecast_h,
            J_EAConversionHeatPump heatPump,
            double outputTemperature_degC,
            int timeSteps
    ) {
        double[] COP_r = new double[timeSteps];
        J_ProfilePointer ambientTemperatures = this.energyCoop.energyModel.pp_ambientTemperature_degC;
        if (heatPump.getAmbientTempType() != OL_AmbientTempType.AMBIENT_AIR
                && heatPump.getAmbientTempType() != OL_AmbientTempType.FIXED
                && this.assetsOutsideTheForecastWarnedAbout.add("a heat pump on " + heatPump.getAmbientTempType())) {
            traceln(
                    "Warning! The ISIE aggregator plans a heat pump on %s with the COP it has now",
                    heatPump.getAmbientTempType()
            );
        }
        for (int i = 0; i < timeSteps; i++) {
            double time_h = timeAtStartForecast_h + i * this.timeParameters.getTimeStep_h();
            COP_r[i] = heatPump.getAmbientTempType() == OL_AmbientTempType.AMBIENT_AIR
                    ? heatPump.calculateCOP(outputTemperature_degC, ambientTemperatures.getValue(time_h))
                    : heatPump.getCOP();
        }
        return COP_r;
    }

    /**
     * @param maxElectricity_kW today and the next day
     */
    private J_VirtualHeatChain createHotWaterChain(
            double timeAtStartForecast_h,
            J_HeatingManagementISIE heatingManagement,
            double[] maxElectricity_kW
    ) {
        double[] hotWaterCOP_r = this.forecastCOP_r(
                timeAtStartForecast_h,
                heatingManagement.getHeatPump(),
                heatingManagement.getHotWaterOutputTemperature_degC(),
                maxElectricity_kW.length
        );
        double[] nextDayMaxHeat_kW = this.nextDayOf(multiplyArrays(maxElectricity_kW, hotWaterCOP_r));
        J_EAStorageHeat buffer = heatingManagement.getHotWaterBuffer();
        double storageCapacity_kWh = buffer.getStorageCapacity_kWh();
        J_VirtualHeatChain chain = new J_VirtualHeatChain(
                storageCapacity_kWh,
                storageCapacity_kWh,
                Double.POSITIVE_INFINITY,
                heatingManagement.getHotWaterContent_kWh(),
                this.forecastDraw_kW(heatingManagement.getHotWaterDemand(), timeAtStartForecast_h)
        );
        chain.setMaxNetCharge_kW(buffer.getCapacityHeat_kW());
        chain.setCOP_r(this.todayOf(hotWaterCOP_r));
        chain.setEndOfDayFloor_kWh(this.getEndOfDayFloor_kWh(
                heatingManagement.getHotWaterDemand(),
                timeAtStartForecast_h,
                nextDayMaxHeat_kW,
                storageCapacity_kWh
        ));
        return chain;
    }

    /**
     * A hybrid's gas burner covers what the plan cannot place and what its heat pump cannot make the next day, so its
     * end of day floor holds only the draws until the next day's first cheap slot. A floor the plan cannot place is
     * dropped, not left to the gas burner.
     */
    private J_VirtualHeatChain createSpaceHeatingChain(
            double timeAtStartForecast_h,
            J_HeatingManagementISIE heatingManagement,
            double[] nextDayMaxHeat_kW
    ) {
        double bufferCapacity_kWh = heatingManagement.getSpaceHeatingBuffer().getStorageCapacity_kWh();
        double storageCapacity_kWh = bufferCapacity_kWh + heatingManagement.getHeatBatteryCapacity_kWh();
        J_VirtualHeatChain chain = new J_VirtualHeatChain(
                storageCapacity_kWh,
                bufferCapacity_kWh,
                heatingManagement.getHeatBatteryTimeConstant_h(),
                heatingManagement.getSpaceHeatingBufferContent_kWh() + heatingManagement.getHeatBatteryContent_kWh(),
                this.forecastDraw_kW(heatingManagement.getSpaceHeatingDemand(), timeAtStartForecast_h)
        );
        chain.setMaxNetCharge_kW(min(
                heatingManagement.getSpaceHeatingBuffer().getCapacityHeat_kW(),
                heatingManagement.getHeatBattery().getCapacityHeat_kW()
        ));
        double[] floorMaxHeat_kW = nextDayMaxHeat_kW;
        if (heatingManagement.isHybrid()) {
            chain.setBackupCoversShortfall(true);
            floorMaxHeat_kW = new double[nextDayMaxHeat_kW.length];
            Arrays.fill(floorMaxHeat_kW, Double.POSITIVE_INFINITY);
        }
        chain.setEndOfDayFloor_kWh(this.getEndOfDayFloor_kWh(
                heatingManagement.getSpaceHeatingDemand(),
                timeAtStartForecast_h,
                floorMaxHeat_kW,
                storageCapacity_kWh
        ));
        return chain;
    }

    /**
     * Counted against the whole heat pump, as if the other chain did not need it; a floor above the capacity of the
     * chain is the most the chain can hold. Until END_OF_DAY_FLOOR_COVERS_UNTIL_H both chains hold their own draws, so
     * there the heat pump is not shared.
     */
    private double getEndOfDayFloor_kWh(
            J_EAProfile demand,
            double timeAtStartForecast_h,
            double[] nextDayMaxHeat_kW,
            double storageCapacity_kWh
    ) {
        double[] nextDayDraw_kW = this.forecastDraw_kW(demand, timeAtStartForecast_h + this.FORECAST_TIME_H);
        double floor_kWh = J_HeatPumpScheduler.calculateEndOfDayFloor_kWh(
                nextDayDraw_kW,
                nextDayMaxHeat_kW,
                roundToInt(this.END_OF_DAY_FLOOR_COVERS_UNTIL_H / this.timeParameters.getTimeStep_h()),
                this.timeParameters.getTimeStep_h()
        );
        return min(floor_kWh, storageCapacity_kWh);
    }

    private double[] forecastDraw_kW(J_EAProfile demand, double timeAtStartForecast_h) {
        if (demand == null) {
            return new double[this.TIMESTEPS_IN_FORECAST];
        }
        return demand.getForecast_kW(timeAtStartForecast_h, timeAtStartForecast_h + this.FORECAST_TIME_H);
    }

    private void storeHeatPumpPlan(
            GridConnection gridConnection,
            J_HeatingManagementISIE heatingManagement,
            J_VirtualHeatPump virtualHeatPump
    ) {
        int spaceHeatingChainIndex = virtualHeatPump.chains.size() - 1;
        double[] hotWaterHeat_kW = heatingManagement.getHotWaterBuffer() == null
                ? new double[this.TIMESTEPS_IN_FORECAST]
                : virtualHeatPump.plannedHeat_kW[0];
        this.hotWaterHeatProfilesMap.put(gridConnection.p_gridConnectionID, hotWaterHeat_kW);
        this.spaceHeatingHeatProfilesMap.put(
                gridConnection.p_gridConnectionID,
                getSpaceHeatingSetpoints_kW(virtualHeatPump, spaceHeatingChainIndex)
        );
    }

    /**
     * The setpoint is all heat into the chain: the heat pump's share and, for a hybrid, what the plan leaves to the gas
     * burner. Without the gas burner's share the safety rule of the house would raise the setpoint every timestep the
     * plan relies on it.
     */
    private static double[] getSpaceHeatingSetpoints_kW(J_VirtualHeatPump virtualHeatPump, int spaceHeatingChainIndex) {
        double[] setpoints_kW = virtualHeatPump.plannedHeat_kW[spaceHeatingChainIndex].clone();
        addProfile(setpoints_kW, virtualHeatPump.chains.get(spaceHeatingChainIndex).backupHeat_kW);
        return setpoints_kW;
    }

    /**
     * Heat a full heat pump house lacks in its plan, as the departures below target are counted for EVs. A hybrid
     * has none: its gas burner covers it.
     */
    private void countUnmetHeat(GridConnection gridConnection, J_VirtualHeatPump virtualHeatPump, double timeAtStartForecast_h) {
        double unmetHeat_kWh = 0;
        for (J_VirtualHeatChain chain : virtualHeatPump.chains) {
            unmetHeat_kWh += chain.unmetHeat_kWh;
        }
        if (unmetHeat_kWh > this.UNMET_HEAT_TOLERANCE_KWH) {
            this.plannedUnmetHeat_kWh += unmetHeat_kWh;
            traceln(
                    "The heat pump of grid connection %s cannot cover %s kWh of heat in the plan from hour %s",
                    gridConnection.p_gridConnectionID,
                    roundToDecimal(unmetHeat_kWh, 2),
                    timeAtStartForecast_h
            );
        }
    }

    private EnergyPosition createEVSchedules(
            double timeAtStartForecast_h,
            List<GridConnection> gcList,
            EnergyPosition energyPosition
    ) {
        for (GridConnection gc : gcList) {
            if (gc.c_electricVehicles.size() > 0
                    && gc.f_getChargingManagement() instanceof J_ChargingManagementExternalSetpoint) {
                energyPosition = createGridConnectionEVSchedule(timeAtStartForecast_h, gc, energyPosition);
            }
        }
        return energyPosition;
    }

    /**
     * Every EV charges what J_EVChargingRequirement asks of each stay at home, in the cheapest of the stay's
     * timesteps: that is V1G. An EV with V2G is then also charged and discharged on top of that.
     */
    private EnergyPosition createGridConnectionEVSchedule(
            double timeAtStartForecast_h,
            GridConnection gc,
            EnergyPosition energyPosition
    ) {
        // Assumes one EV per GC
        J_EAEV ev = gc.c_electricVehicles.get(0);
        this.assertEVReachesMinimumChargePower(gc, ev);
        J_EVTimeline timeline = this.createEVTimeline(timeAtStartForecast_h, ev, this.createEVSettings(ev));
        double[] requiredSOC_kWh = this.getChargingRequirement(gc, ev)
                .getRequiredSOC_kWh(timeAtStartForecast_h, this.TIMESTEPS_IN_FORECAST);
        double[] stateOfChargeWithoutCharging_kWh =
                timeline.getStateOfChargeWithoutCharging_kWh(timeAtStartForecast_h, ev.getCurrentSOC_kWh());
        double[] gridConnectionLoad_kW = getGridConnectionLoad(energyPosition, gc);

        Pair<EnergyPosition, double[]> obligation = this.scheduleChargingObligations(
                timeline,
                requiredSOC_kWh,
                stateOfChargeWithoutCharging_kWh,
                ev,
                energyPosition,
                gridConnectionLoad_kW
        );
        energyPosition = obligation.getLeft();
        double[] obligationProfile_kW = obligation.getRight();

        if (!isV2GActive(gc, ev) || !this.canDischargeAtMinimumPower(gc, ev)) {
            this.storeEVPlan(gc, ev, obligationProfile_kW);
            return energyPosition;
        }
        return this.scheduleV2GOpportunities(
                timeAtStartForecast_h,
                gc,
                ev,
                timeline,
                requiredSOC_kWh,
                stateOfChargeWithoutCharging_kWh,
                obligationProfile_kW,
                energyPosition,
                gridConnectionLoad_kW
        );
    }

    /**
     * Only an EV whose charging management, charge point and vehicle all allow V2G may be discharged; the external
     * setpoint management refuses a negative setpoint otherwise. Nothing in the ESDL turns it on, so every EV is
     * scheduled with V1G until something activates V2G on its charging management.
     */
    private static boolean isV2GActive(GridConnection gc, J_EAEV ev) {
        return gc.f_getChargingManagement() instanceof J_ChargingManagementExternalSetpoint chargingManagement
                && chargingManagement.getV2GActive()
                && gc.f_getChargePoint() != null
                && gc.f_getChargePoint().getV2GCapable()
                && ev.getV2GCapable();
    }

    // An EV that cannot reach the minimum could never charge, and its departures would silently be missed.
    private void assertEVReachesMinimumChargePower(GridConnection gc, J_EAEV ev) {
        if (ev.getVehicleChargingCapacity_kW() < this.getMinimumChargePower_kW(ev)) {
            throw new IllegalStateException(String.format(
                    "The EV of grid connection %s charges at most %s kW, below the minimum charging power of %s kW",
                    gc.p_gridConnectionID,
                    ev.getVehicleChargingCapacity_kW(),
                    this.getMinimumChargePower_kW(ev)
            ));
        }
    }

    // An EV that cannot reach the minimum still charges normally, so it only loses V2G. Warned once for all EVs.
    private boolean canDischargeAtMinimumPower(GridConnection gc, J_EAEV ev) {
        if (this.reachesMinimumDischargePower(ev)) {
            return true;
        }
        if (!this.evBelowMinimumDischargePowerWarnedAbout) {
            this.evBelowMinimumDischargePowerWarnedAbout = true;
            traceln(
                    "Warning! V2G is off for EVs below the minimum discharging power, such as the one of grid connection %s: at most %s kW, minimum %s kW",
                    gc.p_gridConnectionID,
                    ev.getVehicleChargingCapacity_kW(),
                    this.getMinimumDischargePower_kW(ev)
            );
        }
        return false;
    }

    private boolean reachesMinimumDischargePower(J_EAEV ev) {
        return ev.getVehicleChargingCapacity_kW() >= this.getMinimumDischargePower_kW(ev);
    }

    private double heatPumpMarketFeedback_eurpMWhpkW(J_HeatingManagementISIE heatingManagement) {
        if (this.marketFeedbackWeights == null) {
            return this.fleetMarketFeedback_eurpMWhpkW(this.nationalFlexPowers.heatPumps_GW(), this.fleetPowers.heatPumps_kW());
        }
        double weight = heatingManagement.isHybrid()
                ? this.marketFeedbackWeights.hybridHeatPump()
                : this.marketFeedbackWeights.heatPump();
        return weightedMarketFeedback_eurpMWhpkW(this.NATIONAL_PRICE_ELASTICITY_EURPMWHPGW, weight);
    }

    private double evMarketFeedback_eurpMWhpkW() {
        if (this.marketFeedbackWeights == null) {
            return this.fleetMarketFeedback_eurpMWhpkW(this.nationalFlexPowers.evs_GW(), this.fleetPowers.evs_kW());
        }
        return weightedMarketFeedback_eurpMWhpkW(this.NATIONAL_PRICE_ELASTICITY_EURPMWHPGW, this.marketFeedbackWeights.ev());
    }

    private double v2gMarketFeedback_eurpMWhpkW() {
        if (this.marketFeedbackWeights == null) {
            return this.fleetMarketFeedback_eurpMWhpkW(this.nationalFlexPowers.v2gEVs_GW(), this.fleetPowers.v2gEVs_kW());
        }
        return weightedMarketFeedback_eurpMWhpkW(this.NATIONAL_PRICE_ELASTICITY_EURPMWHPGW, this.marketFeedbackWeights.v2gEV());
    }

    private double batteryMarketFeedback_eurpMWhpkW() {
        if (this.marketFeedbackWeights == null) {
            return this.fleetMarketFeedback_eurpMWhpkW(this.nationalFlexPowers.batteries_GW(), this.fleetPowers.batteries_kW());
        }
        return weightedMarketFeedback_eurpMWhpkW(this.NATIONAL_PRICE_ELASTICITY_EURPMWHPGW, this.marketFeedbackWeights.battery());
    }

    // The fleet's market feedback follows from the fleet the coop has, so it is only known once the run has started.
    private void logFleetMarketFeedbackOnce() {
        if (this.marketFeedbackWeights != null || this.fleetMarketFeedbackLogged) {
            return;
        }
        this.fleetMarketFeedbackLogged = true;
        traceln(
                "Market feedback of the fleet, for %s: heat pumps %s kW, %s EUR/MWh per kW; EVs %s kW, %s EUR/MWh per kW; "
                        + "V2G EVs %s kW, %s EUR/MWh per kW; batteries %s kW, %s EUR/MWh per kW",
                this.nationalFlexPowers,
                roundToDecimal(this.fleetPowers.heatPumps_kW(), 1),
                this.fleetMarketFeedback_eurpMWhpkW(this.nationalFlexPowers.heatPumps_GW(), this.fleetPowers.heatPumps_kW()),
                roundToDecimal(this.fleetPowers.evs_kW(), 1),
                this.fleetMarketFeedback_eurpMWhpkW(this.nationalFlexPowers.evs_GW(), this.fleetPowers.evs_kW()),
                roundToDecimal(this.fleetPowers.v2gEVs_kW(), 1),
                this.fleetMarketFeedback_eurpMWhpkW(this.nationalFlexPowers.v2gEVs_GW(), this.fleetPowers.v2gEVs_kW()),
                roundToDecimal(this.fleetPowers.batteries_kW(), 1),
                this.fleetMarketFeedback_eurpMWhpkW(this.nationalFlexPowers.batteries_GW(), this.fleetPowers.batteries_kW())
        );
    }

    // The coop's fleet stands for the whole national fleet, see FleetPowers.
    private double fleetMarketFeedback_eurpMWhpkW(double nationalPower_GW, double fleetPower_kW) {
        return this.NATIONAL_PRICE_ELASTICITY_EURPMWHPGW * nationalPower_GW / fleetPower_kW;
    }

    /**
     * A kW of a planned asset stands for weight kW in the country, so it moves the price by the elasticity times that
     * national power in GW. Unlike the fleet's feedback this does not depend on how many assets the coop has.
     */
    static double weightedMarketFeedback_eurpMWhpkW(double priceElasticity_eurpMWhpGW, double weight) {
        return priceElasticity_eurpMWhpGW * weight / KILOWATTS_PER_GIGAWATT;
    }

    private FleetPowers measureFleetPowers() {
        double heatPumps_kW = 0;
        double evs_kW = 0;
        double v2gEVs_kW = 0;
        double batteries_kW = 0;
        for (GridConnection gc : this.energyCoop.f_getAllChildMemberGridConnections()) {
            heatPumps_kW += plannedHeatPumpPower_kW(gc);
            evs_kW += plannedEVPower_kW(gc);
            v2gEVs_kW += this.plannedV2GPower_kW(gc);
            batteries_kW += plannedBatteryPower_kW(gc);
        }
        return new FleetPowers(heatPumps_kW, evs_kW, v2gEVs_kW, batteries_kW);
    }

    private static double plannedHeatPumpPower_kW(GridConnection gc) {
        if (gc.f_getHeatingManagement() instanceof J_HeatingManagementISIE heatingManagement
                && heatingManagement.isPlannedByAggregator()) {
            return heatingManagement.getHeatPump().getInputCapacity_kW();
        }
        return 0;
    }

    private static double plannedEVPower_kW(GridConnection gc) {
        if (gc.c_electricVehicles.size() > 0 && gc.f_getChargingManagement() instanceof J_ChargingManagementExternalSetpoint) {
            return gc.c_electricVehicles.get(0).getVehicleChargingCapacity_kW();
        }
        return 0;
    }

    private double plannedV2GPower_kW(GridConnection gc) {
        if (plannedEVPower_kW(gc) == 0) {
            return 0;
        }
        J_EAEV ev = gc.c_electricVehicles.get(0);
        if (isV2GActive(gc, ev) && this.reachesMinimumDischargePower(ev)) {
            return ev.getVehicleChargingCapacity_kW();
        }
        return 0;
    }

    private static double plannedBatteryPower_kW(GridConnection gc) {
        if (gc.p_batteryAsset != null && gc.f_getBatteryManagement() instanceof J_BatteryManagementExternalSetpoint) {
            return gc.p_batteryAsset.getCapacityElectric_kW();
        }
        return 0;
    }

    // Scaled, because the maximum power of an EV is too: a scaled EV stands for that many EVs at their minimum.
    private double getMinimumChargePower_kW(J_EAEV ev) {
        return this.EV_MINIMUM_CHARGE_POWER_KW * ev.getVehicleScaling_fr();
    }

    private double getMinimumDischargePower_kW(J_EAEV ev) {
        return this.EV_MINIMUM_DISCHARGE_POWER_KW * ev.getVehicleScaling_fr();
    }

    private void storeEVPlan(GridConnection gc, J_EAEV ev, double[] evProfile_kW) {
        this.assertPlanAvoidsForbiddenPowers(gc, ev, evProfile_kW);
        this.evProfilesMap.put(gc.p_gridConnectionID, evProfile_kW);
    }

    // The schedulers should never plan these. A charger would not carry them out, so the results would be wrong unseen.
    private void assertPlanAvoidsForbiddenPowers(GridConnection gc, J_EAEV ev, double[] evProfile_kW) {
        J_PowerRange powerRange = new J_PowerRange(
                ev.getVehicleChargingCapacity_kW() / this.POWERSTEPS_NR,
                this.getMinimumChargePower_kW(ev),
                this.getMinimumDischargePower_kW(ev)
        );
        for (int i = 0; i < evProfile_kW.length; i++) {
            if (!powerRange.allows(evProfile_kW[i])) {
                throw new IllegalStateException(String.format(
                        "The plan of the EV of grid connection %s has %s kW in timestep %d, with minimums of %s kW charging and %s kW discharging",
                        gc.p_gridConnectionID,
                        evProfile_kW[i],
                        i,
                        powerRange.minimumChargePower_kW(),
                        powerRange.minimumDischargePower_kW()
                ));
            }
        }
    }

    /**
     * For every stay at home, the energy its requirement asks on top of what is in the battery by then, charged in
     * the cheapest of the stay's timesteps. A requirement that does not fit in its timesteps is capped.
     * The requirement and its cap are energy in the battery; the flex asset is scheduled in grid energy, which is
     * more by the charging losses.
     *
     * @return the energy position and the charging profile
     */
    private Pair<EnergyPosition, double[]> scheduleChargingObligations(
            J_EVTimeline timeline,
            double[] requiredSOC_kWh,
            double[] stateOfChargeWithoutCharging_kWh,
            J_EAEV ev,
            EnergyPosition energyPosition,
            double[] gridConnectionLoad_kW
    ) {
        double timeStep_h = this.timeParameters.getTimeStep_h();
        double maxPower_kW = ev.getVehicleChargingCapacity_kW();
        double chargingEfficiency_r = ev.getChargingEfficiency_r();
        double marketFeedback_eurpMWhpkW = this.evMarketFeedback_eurpMWhpkW();
        double[] totalLoad_kW = energyPosition.load_kW();
        double[] dailyPriceCurve_eurpMWh = energyPosition.marketPriceCurve_eurpMWh();
        double[] obligationProfile_kW = new double[this.TIMESTEPS_IN_FORECAST];
        boolean[] pluggedIn = timeline.getPluggedIn();

        for (J_EVTimeline.Stay stay : timeline.getStays()) {
            int requiredTimeStep = Math.max(0, stay.lastChargingTimeStep());
            boolean[] allowedOperatingTimes = allowedDuring(pluggedIn, stay);
            double stateOfChargeAfterEarlierStays_kWh = addCharging(
                    stateOfChargeWithoutCharging_kWh,
                    obligationProfile_kW,
                    ev.getStorageCapacity_kWh(),
                    timeStep_h,
                    chargingEfficiency_r
            )[requiredTimeStep];
            double maxWork_kWh = countTrue(allowedOperatingTimes) * maxPower_kW * chargingEfficiency_r * timeStep_h;
            double work_kWh = min(max(0, requiredSOC_kWh[requiredTimeStep] - stateOfChargeAfterEarlierStays_kWh), maxWork_kWh);
            if (work_kWh == 0) {
                continue;
            }
            double gridWork_kWh = work_kWh / chargingEfficiency_r;

            J_VirtualFlexAsset stayEV = new J_VirtualFlexAsset(
                    maxPower_kW,
                    this.POWERSTEPS_NR,
                    timeStep_h,
                    this.FORECAST_TIME_H,
                    allowedOperatingTimes
            );
            stayEV.setMinimumPower(this.getMinimumChargePower_kW(ev));
            J_VirtualMarket market =
                    this.createMarket(dailyPriceCurve_eurpMWh, marketFeedback_eurpMWhpkW, gridConnectionLoad_kW);
            totalLoad_kW = J_FlexAssetScheduler.scheduleWrapper(
                    totalLoad_kW,
                    stayEV,
                    gridWork_kWh,
                    market,
                    timeStep_h
            );
            addProfile(obligationProfile_kW, stayEV.profile_kW);
            addProfile(gridConnectionLoad_kW, stayEV.profile_kW);
            dailyPriceCurve_eurpMWh = market.getMarketFeedbackDailyPriceCurve_eurpMWh(stayEV.profile_kW);
        }

        energyPosition =
                new EnergyPosition(totalLoad_kW, dailyPriceCurve_eurpMWh, energyPosition.gridConnectionLoads_kW());
        return Pair.of(energyPosition, obligationProfile_kW);
    }

    /**
     * The opportunity pass of an EV with V2G: J_BatteryScheduler charges and discharges on top of the obligation,
     * between the floor of J_V2GFloor and the battery, for its own market feedback and price spread.
     */
    private EnergyPosition scheduleV2GOpportunities(
            double timeAtStartForecast_h,
            GridConnection gc,
            J_EAEV ev,
            J_EVTimeline timeline,
            double[] requiredSOC_kWh,
            double[] stateOfChargeWithoutCharging_kWh,
            double[] obligationProfile_kW,
            EnergyPosition energyPosition,
            double[] gridConnectionLoad_kW
    ) {
        double[] stateOfChargeAfterObligation_kWh = addCharging(
                stateOfChargeWithoutCharging_kWh,
                obligationProfile_kW,
                ev.getStorageCapacity_kWh(),
                this.timeParameters.getTimeStep_h(),
                ev.getChargingEfficiency_r()
        );
        J_VirtualBattery virtualEV = this.createVirtualEV(
                timeline,
                requiredSOC_kWh,
                ev,
                obligationProfile_kW,
                stateOfChargeAfterObligation_kWh
        );
        double[] totalLoad_kW = energyPosition.load_kW();
        double marketFeedback_eurpMWhpkW = this.v2gMarketFeedback_eurpMWhpkW();
        J_VirtualMarket market = this.createMarket(
                energyPosition.marketPriceCurve_eurpMWh(),
                marketFeedback_eurpMWhpkW,
                gridConnectionLoad_kW
        );
        // The battery scheduler returns the whole profile, the obligation included.
        double[] evProfile_kW = J_BatteryScheduler.scheduleWrapper(
                totalLoad_kW,
                virtualEV,
                market,
                this.timeParameters.getTimeStep_h(),
                this.V2G_PRICE_SPREAD_THRESHOLD_EURPMWH
        ).clone();
        double[] opportunityProfile_kW = subtractProfiles(evProfile_kW, obligationProfile_kW);
        addProfile(totalLoad_kW, opportunityProfile_kW);
        addProfile(gridConnectionLoad_kW, opportunityProfile_kW);

        this.storeEVPlan(gc, ev, evProfile_kW);
        this.v2gFloorsMap.put(gc.p_gridConnectionID, virtualEV.minimumSOC_kWh.clone());
        this.addDepartureChecks(gc, timeAtStartForecast_h, timeline, virtualEV.SOC_kWh);

        double[] dailyPriceCurve_eurpMWh = market.getMarketFeedbackDailyPriceCurve_eurpMWh(opportunityProfile_kW);
        return new EnergyPosition(totalLoad_kW, dailyPriceCurve_eurpMWh, energyPosition.gridConnectionLoads_kW());
    }

    private J_EVTimeline createEVTimeline(double timeAtStartForecast_h, J_EAEV ev, J_EVTimeline.Settings settings) {
        double timeAtEndForecast_h = timeAtStartForecast_h + this.FORECAST_TIME_H;
        return new J_EVTimeline(
                timeAtStartForecast_h,
                getEVTripsFrom(ev, timeAtStartForecast_h, timeAtEndForecast_h),
                J_EVTimeline.Vehicle.of(ev),
                settings,
                this.timeParameters.getTimeStep_h(),
                this.TIMESTEPS_IN_FORECAST
        );
    }

    /**
     * Worked out once per EV and kept, until the next rapid run starts: an input such as the distance scaling
     * may have changed in between.
     */
    private J_EVChargingRequirement getChargingRequirement(GridConnection gc, J_EAEV ev) {
        return this.chargingRequirementsMap.computeIfAbsent(
                gc.p_gridConnectionID,
                gridConnectionID -> new J_EVChargingRequirement(
                        getEVTripsFrom(
                                ev,
                                this.timeParameters.getRunStartTime_h(),
                                this.timeParameters.getRunEndTime_h()
                        ),
                        J_EVTimeline.Vehicle.of(ev),
                        this.createEVSettings(ev),
                        this.timeParameters,
                        ev.getInitialStateOfCharge_kWh()
                )
        );
    }

    /**
     * The trips a plan from timeAtStart_h on has to know: the one the EV is on then, which may have started days
     * before, and those that start before timeAtEnd_h. A plan is made at the end of the timestep before it, so a
     * trip that ends in that timestep is over and already in the state of charge.
     */
    private List<EVTrip> getEVTripsFrom(J_EAEV ev, double timeAtStart_h, double timeAtEnd_h) {
        J_ActivityTrackerTrips tripTracker = ev.getTripTracker();
        List<TripRecord> tripsFromStart =
                tripTracker.getTripsActiveBetween_h(timeAtStart_h - this.timeParameters.getTimeStep_h(), timeAtEnd_h);
        if (tripsFromStart.isEmpty()) {
            return List.of();
        }
        return ev.getEVTripsStartingBetween(tripsFromStart.get(0).startTime_h(), timeAtEnd_h);
    }

    private J_EVTimeline.Settings createEVSettings(J_EAEV ev) {
        return new J_EVTimeline.Settings(
                this.EV_MINIMUM_DEPARTURE_SOC_FR * ev.getStorageCapacity_kWh(),
                this.EV_DEPARTURE_MARGIN_TIMESTEPS,
                this.EV_PLUGGED_IN_DELAY_TIMESTEPS,
                this.EV_STATE_OF_CHARGE_READ_DELAY_TIMESTEPS
        );
    }

    /**
     * As in J_EAEV: what is charged in a timestep is in the battery at its end and from then on, after the charging
     * losses. Also as in J_EAEV, what does not fit in the battery is not charged. A plan can ask for that because the
     * last bit of work opens a timestep at the minimum power; counting it would have later stays and V2G use energy
     * that never arrived.
     *
     * @param chargingProfile_kW   grid side, as planned
     * @param chargingEfficiency_r the share of the grid energy that ends up in the battery
     */
    static double[] addCharging(
            double[] stateOfCharge_kWh,
            double[] chargingProfile_kW,
            double storageCapacity_kWh,
            double timeStep_h,
            double chargingEfficiency_r
    ) {
        double[] stateOfChargeWithCharging_kWh = stateOfCharge_kWh.clone();
        double charged_kWh = 0;
        for (int i = 0; i < stateOfChargeWithCharging_kWh.length; i++) {
            charged_kWh += chargingProfile_kW[i] * chargingEfficiency_r * timeStep_h;
            charged_kWh -= max(0, stateOfCharge_kWh[i] + charged_kWh - storageCapacity_kWh);
            stateOfChargeWithCharging_kWh[i] += charged_kWh;
        }
        return stateOfChargeWithCharging_kWh;
    }

    /**
     * The EV as J_BatteryScheduler sees it in the opportunity pass: with the EV's losses, as fast in both directions,
     * holding the obligation as its profile and state of charge, and bounded by the V2G floor and the battery.
     * The profile is grid side and the state of charge battery side, as the scheduler's own steps are: it charges
     * eta * power and discharges power / eta. addCharging has put the obligation in the state of charge the same way.
     * Where the scheduler discharges in a timestep the obligation charges in, it counts the reduction as
     * discharging, power / eta, while the EV only charges eta * power less; the EV then ends fuller than planned.
     */
    private J_VirtualBattery createVirtualEV(
            J_EVTimeline timeline,
            double[] requiredSOC_kWh,
            J_EAEV ev,
            double[] obligationProfile_kW,
            double[] stateOfChargeAfterObligation_kWh
    ) {
        double maxPower_kW = ev.getVehicleChargingCapacity_kW();
        double storageCapacity_kWh = ev.getStorageCapacity_kWh();
        boolean[] pluggedIn = timeline.getPluggedIn();
        J_VirtualBattery virtualEV = new J_VirtualBattery(
                maxPower_kW,
                maxPower_kW,
                maxPower_kW / this.POWERSTEPS_NR,
                storageCapacity_kWh,
                ev.getCurrentSOC_kWh() / storageCapacity_kWh,
                ev.getChargingEfficiency_r(),
                ev.getDischargingEfficiency_r(),
                this.timeParameters.getTimeStep_h(),
                this.FORECAST_TIME_H,
                pluggedIn
        );
        virtualEV.setMinimumPowers(this.getMinimumChargePower_kW(ev), this.getMinimumDischargePower_kW(ev));
        virtualEV.SOC_kWh = stateOfChargeAfterObligation_kWh.clone();
        virtualEV.profile_kW = obligationProfile_kW.clone();
        double[] ceiling_kWh = new double[this.TIMESTEPS_IN_FORECAST];
        Arrays.fill(ceiling_kWh, storageCapacity_kWh);
        double[] floor_kWh = J_V2GFloor.afterObligation(
                pluggedIn,
                requiredSOC_kWh,
                this.V2G_MINIMUM_SOC_FR * storageCapacity_kWh,
                stateOfChargeAfterObligation_kWh
        );
        virtualEV.setStateOfChargeBounds(floor_kWh, ceiling_kWh);
        return virtualEV;
    }

    // What the plan promises at each departure: the target, or less where the plan could not reach it.
    private void addDepartureChecks(
            GridConnection gc,
            double timeAtStartForecast_h,
            J_EVTimeline timeline,
            double[] plannedSOC_kWh
    ) {
        Deque<DepartureCheck> departureChecks =
                this.departureChecksMap.computeIfAbsent(gc.p_gridConnectionID, gridConnectionID -> new ArrayDeque<>());
        int timeStepAtStartForecast = roundToInt(timeAtStartForecast_h / this.timeParameters.getTimeStep_h());
        for (J_EVTimeline.DepartureTarget departure : timeline.getDepartureTargets()) {
            double plannedAtDeparture_kWh = plannedSOC_kWh[departure.lastTimeStep()];
            departureChecks.addLast(new DepartureCheck(
                    timeStepAtStartForecast + departure.lastTimeStep() + 1,
                    min(departure.target_kWh(), plannedAtDeparture_kWh)
            ));
        }
    }

    private static boolean[] allowedDuring(boolean[] pluggedIn, J_EVTimeline.Stay stay) {
        boolean[] allowedOperatingTimes = new boolean[pluggedIn.length];
        for (int i = max(0, stay.firstTimeStep()); i <= stay.lastChargingTimeStep(); i++) {
            allowedOperatingTimes[i] = pluggedIn[i];
        }
        return allowedOperatingTimes;
    }

    private static int countTrue(boolean[] values) {
        int count = 0;
        for (boolean value : values) {
            if (value) {
                count++;
            }
        }
        return count;
    }

    private static double[] subtractProfiles(double[] profile_kW, double[] subtractedProfile_kW) {
        double[] difference_kW = new double[profile_kW.length];
        for (int i = 0; i < profile_kW.length; i++) {
            difference_kW[i] = profile_kW[i] - subtractedProfile_kW[i];
        }
        return difference_kW;
    }

    private EnergyPosition createBatterySchedules(
            double timeAtStartForecast_h,
            List<GridConnection> gcList,
            EnergyPosition energyPosition
    ) {
        for (GridConnection gc : gcList) {
            if (gc.p_batteryAsset != null
                    && gc.f_getBatteryManagement() instanceof J_BatteryManagementExternalSetpoint) {
                energyPosition = createGridConnectionBatterySchedule(timeAtStartForecast_h, gc, energyPosition);
            }
        }
        return energyPosition;
    }

    private EnergyPosition createGridConnectionBatterySchedule(
            double timeAtStartForecast_h,
            GridConnection gc,
            EnergyPosition energyPosition
    ) {
        J_EAStorageElectric battery = gc.p_batteryAsset;
        double[] totalLoad_kW = energyPosition.load_kW();
        double[] dailyPriceCurve_eurpMWh = energyPosition.marketPriceCurve_eurpMWh();

        // Are these values like current SOC off by one timestep? The schedule is made at 23:45, not 00:00?
        double maxPower_kW = battery.getCapacityElectric_kW();
        double batteryPowerStep_kW = maxPower_kW / this.POWERSTEPS_NR;
        double storageCapacity_kWh = battery.getStorageCapacity_kWh();
        double initialSOC_fr = battery.getCurrentStateOfCharge_fr();
        double etaCharge_fr = battery.getChargingEfficiency_r();
        double etaDischarge_fr = battery.getDischargingEfficiency_r();

        boolean[] allowedOperatingTimes = new boolean[this.TIMESTEPS_IN_FORECAST];
        Arrays.fill(allowedOperatingTimes, true);

        J_VirtualBattery virtualBattery = new J_VirtualBattery(
                maxPower_kW,
                batteryPowerStep_kW,
                storageCapacity_kWh,
                initialSOC_fr,
                etaCharge_fr,
                etaDischarge_fr,
                this.timeParameters.getTimeStep_h(),
                this.FORECAST_TIME_H,
                allowedOperatingTimes
        );

        double marketFeedback_eurpMWhpkW = this.batteryMarketFeedback_eurpMWhpkW();
        double[] gridConnectionLoad_kW = getGridConnectionLoad(energyPosition, gc);
        J_VirtualMarket market =
                this.createMarket(dailyPriceCurve_eurpMWh, marketFeedback_eurpMWhpkW, gridConnectionLoad_kW);

        // Unlike J_FlexAssetScheduler, the battery scheduler returns the battery load, not the total load.
        double[] batteryProfile_kW = J_BatteryScheduler.scheduleWrapper(
                totalLoad_kW,
                virtualBattery,
                market,
                this.timeParameters.getTimeStep_h(),
                this.PRICE_SPREAD_THRESHOLD_EURPMWH
        );
        for (int i = 0; i < this.TIMESTEPS_IN_FORECAST; i++) {
            totalLoad_kW[i] += batteryProfile_kW[i];
        }
        addProfile(gridConnectionLoad_kW, batteryProfile_kW);

        batteryProfilesMap.put(gc.p_gridConnectionID, batteryProfile_kW);

        dailyPriceCurve_eurpMWh = market.getMarketFeedbackDailyPriceCurve_eurpMWh(batteryProfile_kW);

        energyPosition =
                new EnergyPosition(totalLoad_kW, dailyPriceCurve_eurpMWh, energyPosition.gridConnectionLoads_kW());
        return energyPosition;
    }

    private J_VirtualMarket createMarket(
            double[] dailyPriceCurve_eurpMWh,
            double marketFeedback_eurpMWhpkW,
            double[] gridConnectionLoad_kW
    ) {
        J_VirtualMarket market = new J_VirtualMarket(
                dailyPriceCurve_eurpMWh,
                marketFeedback_eurpMWhpkW,
                this.congestionDeadzone_kW,
                this.CONGESTIONFACTOR_EURPMWHPKW
        );
        market.setImportTaxes(gridConnectionLoad_kW, this.VAT_FR, this.ENERGY_TAX_EURPMWH);
        if (this.dailyTimeOfUseTariff_eurpMWh != null) {
            market.setTimeOfUseTariff(this.dailyTimeOfUseTariff_eurpMWh);
        }
        return market;
    }

    // Null when no tariff is set.
    private double[] getDailyTimeOfUseTariff(double timeAtStartForecast_h) {
        if (this.timeOfUseTariffProfile == null) {
            return null;
        }
        return this.getDailyCurve(this.timeOfUseTariffProfile, timeAtStartForecast_h);
    }

    /**
     * The forecast net load of a grid connection. One that has nothing in the forecast, such as a house whose only
     * asset is the EV being scheduled, starts at zero.
     */
    private double[] getGridConnectionLoad(EnergyPosition energyPosition, GridConnection gc) {
        return energyPosition.gridConnectionLoads_kW().computeIfAbsent(
                gc.p_gridConnectionID,
                gridConnectionID -> new double[this.TIMESTEPS_IN_FORECAST]
        );
    }

    private static void addProfile(double[] load_kW, double[] profile_kW) {
        for (int i = 0; i < load_kW.length; i++) {
            load_kW[i] += profile_kW[i];
        }
    }

    private double[] getDailyPriceCurve(double timeAtStartForecast_h) {
        return this.getDailyCurve(this.energyCoop.energyModel.pp_dayAheadElectricityPricing_eurpMWh, timeAtStartForecast_h);
    }

    // The values of a price profile over the forecast, at the model timestep.
    private double[] getDailyCurve(J_ProfilePointer profile, double timeAtStartForecast_h) {
        double profileTimeStep_h = profile.getDataTimeStep_h();
        int profileTimeStepsInForecast = roundToInt(this.FORECAST_TIME_H / profileTimeStep_h);

        // The price the assets are billed for, so the planner sees the same moment, see J_ProfilePointer.getValues.
        double[] dailyCurve = profile.getValues(
                timeAtStartForecast_h,
                profileTimeStep_h,
                profileTimeStepsInForecast
        );
        if (profileTimeStepsInForecast != this.TIMESTEPS_IN_FORECAST) {
            int profileTimeStep_min = roundToInt(profileTimeStep_h * 60);
            int modelTimeStep_min = roundToInt(this.timeParameters.getTimeStep_h() * 60);
            dailyCurve = this.resample(dailyCurve, profileTimeStep_min, modelTimeStep_min);
        }

        return dailyCurve;
    }

    /**
     * The forecast load of the coop, and of every member grid connection into gridConnectionLoads_kW. The coop
     * total is summed per kind of load, as it was before the grid connections were kept, so it does not change.
     */
    private double[] estimateTotalLoadOtherGridConnectionsAndAssets(
            double timeAtStartForecast_h,
            Map<String, double[]> gridConnectionLoads_kW
    ) {
        double[] totalLoad_kW = this.estimateTotalBaseLoad(timeAtStartForecast_h, gridConnectionLoads_kW);
        double[] heatingAssetsLoad_kW = this.estimateTotalHeatingLoad_kW(timeAtStartForecast_h, gridConnectionLoads_kW);
        double[] simpleChargingEVsLoad_kW =
                this.estimateSimpleChargingEVsLoad(timeAtStartForecast_h, gridConnectionLoads_kW);

        for (int i = 0; i < totalLoad_kW.length; i++) {
            totalLoad_kW[i] += heatingAssetsLoad_kW[i] + simpleChargingEVsLoad_kW[i];
        }

        // TODO: Forecasting of SELFCONSUMPTION batteries
        this.warnAboutAssetsOutsideTheForecast();

        return totalLoad_kW;
    }

    /**
     * An asset that neither takes the aggregator's setpoints nor has its load estimated is left out of the forecast.
     * Warned once per kind of asset and management.
     */
    private void warnAboutAssetsOutsideTheForecast() {
        for (GridConnection gc : this.energyCoop.f_getAllChildMemberGridConnections()) {
            if (gc.c_electricVehicles.size() > 0 && !isChargingInTheForecast(gc)) {
                this.warnOnceAboutAssetOutsideTheForecast("an EV", gc.f_getChargingManagement(), gc);
            }
            if (gc.p_batteryAsset != null && !(gc.f_getBatteryManagement() instanceof J_BatteryManagementExternalSetpoint)) {
                this.warnOnceAboutAssetOutsideTheForecast("a battery", gc.f_getBatteryManagement(), gc);
            }
        }
    }

    private static boolean isChargingInTheForecast(GridConnection gc) {
        return gc.f_getChargingManagement() instanceof J_ChargingManagementExternalSetpoint
                || gc.f_getChargingManagement() instanceof J_ChargingManagementSimple;
    }
    
    private void warnOnceAboutAssetOutsideTheForecast(String assetDescription, Object management, GridConnection gc) {
        String managementName = management == null ? "no management" : management.getClass().getSimpleName();
        if (this.assetsOutsideTheForecastWarnedAbout.add(assetDescription + " with " + managementName)) {
            traceln(
                    "Warning! The ISIE aggregator does not forecast %s with %s, such as the one of grid connection %s",
                    assetDescription,
                    managementName,
                    gc.p_gridConnectionID
            );
        }
    }

    private double[] estimateTotalBaseLoad(double timeAtStartForecast_h, Map<String, double[]> gridConnectionLoads_kW) {
        double[] loadProfile_kW = new double[this.TIMESTEPS_IN_FORECAST];

        for (GridConnection gc : this.energyCoop.f_getAllChildMemberGridConnections()) {
            double[] gcLoad_kW = this.estimateGridConnectionBaseLoad(timeAtStartForecast_h, gc);
            for (int i = 0; i < this.TIMESTEPS_IN_FORECAST; i++) {
                loadProfile_kW[i] += gcLoad_kW[i];
            }
            addToGridConnectionLoad(gridConnectionLoads_kW, gc, gcLoad_kW);
        }

        return loadProfile_kW;
    }

    private double[] estimateGridConnectionBaseLoad(double timeAtStartForecast_h, GridConnection gc) {
        double[] loadProfile_kW = new double[this.TIMESTEPS_IN_FORECAST];

        int indexAtStartForecast = roundToInt(timeAtStartForecast_h / timeParameters.getTimeStep_h());

        List<J_EAProfile> electricityProfiles = new ArrayList<>();
        electricityProfiles.addAll(
                findAll(gc.c_profileAssets, j_ea -> j_ea.getEnergyCarrier() == OL_EnergyCarriers.ELECTRICITY)
        );

        for (J_EAProfile profile : electricityProfiles) {
            double scalar = profile.getProfileScaling_fr() * profile.getProfileUnitScaler_fr();
            if (profile instanceof J_EAProduction) {
                scalar *= -1;
            }
            for (int i = 0; i < this.TIMESTEPS_IN_FORECAST; i++) {
                loadProfile_kW[i] += scalar
                        * profile.getProfilePointer().getValue((i + indexAtStartForecast) * timeParameters.getTimeStep_h());
            }
        }

        return loadProfile_kW;
    }

    private double[] estimateTotalHeatingLoad_kW(
            double timeAtStartForecast_h,
            Map<String, double[]> gridConnectionLoads_kW
    ) {
        double[] loadProfile_kW = new double[this.TIMESTEPS_IN_FORECAST];

        for (GridConnection gc : this.energyCoop.f_getAllChildMemberGridConnections()) {
            double[] gcLoad_kW = this.estimateGridConnectionHeatingLoad_kW(timeAtStartForecast_h, gc);

            for (int i = 0; i < this.TIMESTEPS_IN_FORECAST; i++) {
                loadProfile_kW[i] += gcLoad_kW[i];
            }
            addToGridConnectionLoad(gridConnectionLoads_kW, gc, gcLoad_kW);
        }

        return loadProfile_kW;
    }

    private double[] estimateGridConnectionHeatingLoad_kW(double timeAtStartForecast_h, GridConnection gc) {
        if (gc.f_getHeatingManagement() instanceof J_HeatingManagementISIE heatingManagement) {
            return this.estimateHeatingLoadWithoutPlan_kW(timeAtStartForecast_h, heatingManagement);
        }
        double[] loadProfile_kW = new double[this.TIMESTEPS_IN_FORECAST];

        // A GC that does not heat with electricity gets a profile of zeros
        switch (gc.f_getCurrentHeatingType()) {
            case ELECTRIC_HEATPUMP:
            case HYBRID_HEATPUMP:
                break;
            case CUSTOM:
                for (J_EAConversion heatingAsset : gc.c_heatingAssets) {
                    if (heatingAsset.getActiveConsumptionEnergyCarriers().contains(OL_EnergyCarriers.ELECTRICITY)) {
                        throw new RuntimeException(String.format(
                                "J_ISIE_Aggregator_EMS can not forecast the custom heating strategy in GridConnection: %s",
                                gc.p_gridConnectionID
                        ));
                    }
                }
                break;
            default:
                return loadProfile_kW;
        }

        J_EAConversionHeatPump hp =
                (J_EAConversionHeatPump) findFirst(gc.c_heatingAssets, ea -> ea instanceof J_EAConversionHeatPump);
        J_ProfilePointer ambientTemperatures = this.energyCoop.energyModel.pp_ambientTemperature_degC;

        List<J_EAProfile> heatProfiles = new ArrayList<>();
        heatProfiles.addAll(findAll(gc.c_profileAssets, ea -> ea.getEnergyCarrier() == OL_EnergyCarriers.HEAT));

        double[] buildingHeatDemandProfile_kW =
                this.getBuildingHeatDemandProfile(timeAtStartForecast_h, gc, ambientTemperatures);

        for (int i = 0; i < this.TIMESTEPS_IN_FORECAST; i++) {
            double t = timeAtStartForecast_h + i * timeParameters.getTimeStep_h();
            double heatDemand_kW = buildingHeatDemandProfile_kW[i];
            for (J_EAProfile profile : heatProfiles) {
                heatDemand_kW += profile.getProfilePointer().getValue(t);
            }
            double efficiency_fr = hp.calculateCOP(hp.getOutputTemperature_degC(), ambientTemperatures.getValue(t));
            double load_kW = heatDemand_kW / efficiency_fr;
            if (gc.f_getCurrentHeatingType() == OL_GridConnectionHeatingType.HYBRID_HEATPUMP) {
                J_EAConversionGasBurner gasBurner = (J_EAConversionGasBurner) findFirst(
                        gc.c_heatingAssets,
                        ea -> ea instanceof J_EAConversionGasBurner
                );
                double gasBurnerOutputCapacity_kW = gasBurner.getOutputCapacity_kW();
                // Not getOutputCapacity_kW: that depends on the current ambient temperature
                double heatPumpOutputCapacity_kW = hp.getInputCapacity_kW() * efficiency_fr;
                if (efficiency_fr < 3.0) {
                    load_kW = max(0, heatDemand_kW - gasBurnerOutputCapacity_kW) / efficiency_fr;
                } else {
                    load_kW = min(heatDemand_kW, heatPumpOutputCapacity_kW) / efficiency_fr;
                }
            }
            loadProfile_kW[i] += load_kW;
        }

        return loadProfile_kW;
    }

    /**
     * A planned house is left out here: createHeatPumpSchedules adds its plan to the load. A house without a plan heats
     * just in time by the safety rule of its heating management, which is forecast on the chains a plan would use.
     */
    private double[] estimateHeatingLoadWithoutPlan_kW(
            double timeAtStartForecast_h,
            J_HeatingManagementISIE heatingManagement
    ) {
        if (heatingManagement.isPlannedByAggregator()) {
            return new double[this.TIMESTEPS_IN_FORECAST];
        }
        return J_HeatPumpScheduler.scheduleJustInTime(
                this.createVirtualHeatPump(timeAtStartForecast_h, heatingManagement),
                this.timeParameters.getTimeStep_h()
        );
    }

    private double[] getBuildingHeatDemandProfile(
            double timeAtStartForecast_h,
            GridConnection gc,
            J_ProfilePointer ambientTemperatures
    ) {
        double[] buildingHeatDemandProfile_kW = new double[this.TIMESTEPS_IN_FORECAST];
        if (gc.p_BuildingThermalAsset == null) {
            return buildingHeatDemandProfile_kW;
        }

        J_EABuilding building = gc.p_BuildingThermalAsset;
        J_HeatingPreferences heatingPreferences = gc.getHeatingPreferences();

        double dayStartTime_h = heatingPreferences.getStartOfDayTime_h();
        double nightStartTime_h = heatingPreferences.getStartOfNightTime_h();
        double daySetpoint_degC = heatingPreferences.getDayTimeSetPoint_degC();
        double nightSetpoint_degC = heatingPreferences.getNightTimeSetPoint_degC();
        double avgTemp24h_degC = gc.energyModel.pf_ambientTemperature_degC.getForecast();

        // Seed from the ACTUAL controller state at the moment the forecast is made,
        // not from equilibrium - the integrator and filtered setpoint carry real memory.
        double simBuildingTemp_degC = building.getCurrentTemperature();

        // Both PI controllers run the same loop but neither extends the other, so the state
        // has to be read per type. A house on any other kind of heating management has no PI
        // state to forecast from.
        I_HeatingManagement heatingManagement = gc.f_getHeatingManagement();
        double simFilteredSetpoint_degC;
        double simIState_hDegC;
        double pGain_kWpDegC;
        double iGain_kWphDegC;
        double filterTimeScale_h;
        if (heatingManagement instanceof J_HeatingManagementPIcontrol piControl) {
            simFilteredSetpoint_degC = piControl.getFilteredCurrentSetpoint_degC();
            simIState_hDegC = piControl.getIState_hDegC();
            pGain_kWpDegC = piControl.getPGain_kWpDegC();
            iGain_kWphDegC = piControl.getIGain_kWphDegC();
            filterTimeScale_h = piControl.getSetpointFilterTimeScale_h();
        } else if (heatingManagement instanceof J_HeatingManagementPIcontrolHybridHeatpump hybridPIcontrol) {
            simFilteredSetpoint_degC = hybridPIcontrol.getFilteredCurrentSetpoint_degC();
            simIState_hDegC = hybridPIcontrol.getIState_hDegC();
            pGain_kWpDegC = hybridPIcontrol.getPGain_kWpDegC();
            iGain_kWphDegC = hybridPIcontrol.getIGain_kWphDegC();
            filterTimeScale_h = hybridPIcontrol.getSetpointFilterTimeScale_h();
        } else {
            traceln(
                    "Aggregator EMS cannot forecast building heat demand of grid connection %s: heating management %s has no PI control state.",
                    gc.p_gridConnectionID,
                    heatingManagement == null ? "none" : heatingManagement.getClass().getSimpleName()
            );
            return buildingHeatDemandProfile_kW;
        }
        double timeStep_h = this.timeParameters.getTimeStep_h();

        double lossFactor_WpK = building.getLossFactor_WpK();
        double lossScalingFactor_fr = building.getLossScalingFactor_fr();
        double heatCapacity_kWhpK = building.getHeatCapacity_JpK() / 3.6e6;

        for (int i = 0; i < this.TIMESTEPS_IN_FORECAST; i++) {
            double t = timeAtStartForecast_h + i * timeStep_h;
            double timeOfDay_h = t % 24.0;
            double ambientTemp_degC = ambientTemperatures.getValue(t);

            // Same setpoint-selection logic as manageHeating, incl. the heating-season hysteresis
            double currentSetpoint_degC = daySetpoint_degC;
            if (avgTemp24h_degC > J_HeatingFunctionLibrary.heatingDaysAvgTempTreshold_degC) {
                currentSetpoint_degC = nightSetpoint_degC;
            } else if (timeOfDay_h < dayStartTime_h || timeOfDay_h >= nightStartTime_h) {
                currentSetpoint_degC = nightSetpoint_degC;
            }

            // Same order of operations as manageHeating: filter first, then deltaT vs *previous* building temp
            simFilteredSetpoint_degC += (timeStep_h / filterTimeScale_h) * (currentSetpoint_degC - simFilteredSetpoint_degC);
            double deltaT_degC = simFilteredSetpoint_degC - simBuildingTemp_degC;
            simIState_hDegC = max(0, simIState_hDegC + deltaT_degC * timeStep_h);
            double heatingDemand_kW = max(0, deltaT_degC * pGain_kWpDegC + simIState_hDegC * iGain_kWphDegC);

            buildingHeatDemandProfile_kW[i] = heatingDemand_kW;

            // Advance building temperature under this heat input for the next step
            double heatLoss_kW = (lossFactor_WpK * (simBuildingTemp_degC - ambientTemp_degC) / 1000) * lossScalingFactor_fr;
            double netHeat_kW = heatingDemand_kW - heatLoss_kW;
            simBuildingTemp_degC += (netHeat_kW / heatCapacity_kWhpK) * timeStep_h;
        }

        return buildingHeatDemandProfile_kW;
    }

    private double[] estimateSimpleChargingEVsLoad(
            double timeAtStartForecast_h,
            Map<String, double[]> gridConnectionLoads_kW
    ) {
        double[] EVsLoad_kW = new double[this.TIMESTEPS_IN_FORECAST];

        for (GridConnection gc : this.energyCoop.f_getAllChildMemberGridConnections()) {
            if (gc.f_getChargingManagement() instanceof J_ChargingManagementSimple) {
                double[] EVLoad_kW = this.estimateSimpleChargingEVLoad(timeAtStartForecast_h, gc);

                for (int i = 0; i < EVsLoad_kW.length; i++) {
                    EVsLoad_kW[i] += EVLoad_kW[i];
                }
                addToGridConnectionLoad(gridConnectionLoads_kW, gc, EVLoad_kW);
            }
        }

        return EVsLoad_kW;
    }

    private void addToGridConnectionLoad(
            Map<String, double[]> gridConnectionLoads_kW,
            GridConnection gc,
            double[] load_kW
    ) {
        double[] gridConnectionLoad_kW = gridConnectionLoads_kW.computeIfAbsent(
                gc.p_gridConnectionID,
                gridConnectionID -> new double[this.TIMESTEPS_IN_FORECAST]
        );
        addProfile(gridConnectionLoad_kW, load_kW);
    }

    /**
     * J_ChargingManagementSimple charges at full power in every timestep the EV is home, until its battery is full.
     * The trips and the state of charge come from the same timeline as the aggregator's own EVs, so a trip of several
     * days and the stay after the last trip of the day are forecast too.
     */
    private double[] estimateSimpleChargingEVLoad(double timeAtStartForecast_h, GridConnection gc) {
        J_EAEV ev = gc.c_electricVehicles.get(0);
        J_EVTimeline timeline = this.createEVTimeline(timeAtStartForecast_h, ev, this.createSimpleChargingSettings());
        boolean[] pluggedIn = timeline.getPluggedIn();
        double[] stateOfChargeWithoutCharging_kWh =
                timeline.getStateOfChargeWithoutCharging_kWh(timeAtStartForecast_h, ev.getCurrentSOC_kWh());

        double[] evLoad_kW = new double[this.TIMESTEPS_IN_FORECAST];
        double charged_kWh = 0;
        for (int i = 0; i < evLoad_kW.length; i++) {
            if (pluggedIn[i]) {
                double stateOfCharge_kWh = stateOfChargeWithoutCharging_kWh[i] + charged_kWh;
                evLoad_kW[i] = this.getSimpleChargingPower_kW(ev, stateOfCharge_kWh);
                charged_kWh += evLoad_kW[i] * ev.getChargingEfficiency_r() * this.timeParameters.getTimeStep_h();
            }
        }
        return evLoad_kW;
    }

    /**
     * Full power, or what fills the battery in this timestep; scaled, as J_EAEV charges. The room is energy in the
     * battery, the power grid side, so filling the room takes more by the charging losses.
     */
    private double getSimpleChargingPower_kW(J_EAEV ev, double stateOfCharge_kWh) {
        double room_kWh = ev.getStorageCapacity_kWh() - stateOfCharge_kWh;
        double powerToFill_kW = room_kWh / ev.getChargingEfficiency_r() / this.timeParameters.getTimeStep_h();
        return max(0, min(ev.getVehicleChargingCapacity_kW(), powerToFill_kW));
    }

    /**
     * A simply charging EV charges as soon as it is home. The forecast is made at the end of the timestep before it,
     * so the state of charge is read a timestep early, as for the aggregator's own EVs. It has no departure targets.
     */
    private J_EVTimeline.Settings createSimpleChargingSettings() {
        return new J_EVTimeline.Settings(0, 0, 0, this.EV_STATE_OF_CHARGE_READ_DELAY_TIMESTEPS);
    }

    // Get inherent, supported and active Asset management classes
    public List<Class<? extends I_AggregatorAssetManagement>> getInternalAggregatorAssetManagements() {
        return this.internalAggregatorAssetManagements;
    }

    public List<Class<? extends I_AggregatorAssetManagement>> getSupportedExternalAggregatorAssetManagements() {
        return this.supportedExternalAggregatorAssetManagements;
    }

    public Map<Class<? extends I_AggregatorAssetManagement>, I_AggregatorAssetManagement> getActiveExternalAggregatorAssetManagements() {
        return this.activeExternalAggregatorAssetManagements;
    }

    // Store and reset states
    public void storeStatesAndReset() {
        scheduleRandomStored = scheduleRandom;
        evProfilesMapStored = evProfilesMap;
        batteryProfilesMapStored = batteryProfilesMap;
        v2gFloorsMapStored = v2gFloorsMap;
        departureChecksMapStored = departureChecksMap;
        departuresCheckedStored = departuresChecked;
        departuresBelowTargetStored = departuresBelowTarget;
        timeStepsCheckedAgainstFloorStored = timeStepsCheckedAgainstFloor;
        timeStepsBelowFloorStored = timeStepsBelowFloor;
        hotWaterHeatProfilesMapStored = hotWaterHeatProfilesMap;
        spaceHeatingHeatProfilesMapStored = spaceHeatingHeatProfilesMap;
        plannedUnmetHeatStored_kWh = plannedUnmetHeat_kWh;
        heatingTimeStepsCheckedStored = heatingTimeStepsChecked;
        heatingTimeStepsWithChangedSetpointsStored = heatingTimeStepsWithChangedSetpoints;
        priceCurvesStored = priceCurves;
        priceCurves = null;
        hotWaterHeatProfilesMap = new HashMap<>();
        spaceHeatingHeatProfilesMap = new HashMap<>();
        plannedUnmetHeat_kWh = 0;
        heatingTimeStepsChecked = 0;
        heatingTimeStepsWithChangedSetpoints = 0;
        // New objects rather than clear() or a reseed: the stored ones must keep the live state. Every rapid run
        // shuffles from the seed, so running it twice gives the same result.
        scheduleRandom = new Random(SCHEDULE_SEED);
        evProfilesMap = new HashMap<>();
        batteryProfilesMap = new HashMap<>();
        v2gFloorsMap = new HashMap<>();
        departureChecksMap = new HashMap<>();
        departuresChecked = 0;
        departuresBelowTarget = 0;
        timeStepsCheckedAgainstFloor = 0;
        timeStepsBelowFloor = 0;
        // Worked out again from the inputs as they are now; the live simulation then keeps those too.
        chargingRequirementsMap = new HashMap<>();
    }

    public void restoreStates() {
        scheduleRandom = scheduleRandomStored;
        evProfilesMap = evProfilesMapStored;
        batteryProfilesMap = batteryProfilesMapStored;
        v2gFloorsMap = v2gFloorsMapStored;
        departureChecksMap = departureChecksMapStored;
        lastRapidRunDeparturesChecked = departuresChecked;
        lastRapidRunDeparturesBelowTarget = departuresBelowTarget;
        departuresChecked = departuresCheckedStored;
        departuresBelowTarget = departuresBelowTargetStored;
        lastRapidRunTimeStepsCheckedAgainstFloor = timeStepsCheckedAgainstFloor;
        lastRapidRunTimeStepsBelowFloor = timeStepsBelowFloor;
        timeStepsCheckedAgainstFloor = timeStepsCheckedAgainstFloorStored;
        timeStepsBelowFloor = timeStepsBelowFloorStored;
        hotWaterHeatProfilesMap = hotWaterHeatProfilesMapStored;
        spaceHeatingHeatProfilesMap = spaceHeatingHeatProfilesMapStored;
        lastRapidRunPlannedUnmetHeat_kWh = plannedUnmetHeat_kWh;
        lastRapidRunHeatingTimeStepsChecked = heatingTimeStepsChecked;
        lastRapidRunHeatingTimeStepsWithChangedSetpoints = heatingTimeStepsWithChangedSetpoints;
        plannedUnmetHeat_kWh = plannedUnmetHeatStored_kWh;
        heatingTimeStepsChecked = heatingTimeStepsCheckedStored;
        heatingTimeStepsWithChangedSetpoints = heatingTimeStepsWithChangedSetpointsStored;
        lastRapidRunPriceCurves = priceCurves;
        priceCurves = priceCurvesStored;
    }

    /**
     * Setpoint minus temperature of the RC heat batteries, summed over the timesteps below the setpoint and over all
     * member houses on J_HeatingManagementISIE.
     */
    public double getComfortDeficit_Kh() {
        double comfortDeficit_Kh = 0;
        for (GridConnection gridConnection : this.energyCoop.f_getAllChildMemberGridConnections()) {
            if (gridConnection.f_getHeatingManagement() instanceof J_HeatingManagementISIE heatingManagement) {
                comfortDeficit_Kh += heatingManagement.getComfortDeficit_Kh();
            }
        }
        return comfortDeficit_Kh;
    }

    public double getLastRapidRunComfortDeficit_Kh() {
        double comfortDeficit_Kh = 0;
        for (GridConnection gridConnection : this.energyCoop.f_getAllChildMemberGridConnections()) {
            if (gridConnection.f_getHeatingManagement() instanceof J_HeatingManagementISIE heatingManagement) {
                comfortDeficit_Kh += heatingManagement.getLastRapidRunComfortDeficit_Kh();
            }
        }
        return comfortDeficit_Kh;
    }

    @Override
    public String toString() {
        return super.toString();
    }

    public static double[] resample(double[] values, int sourceMinutes, int targetMinutes) {
        if (values == null || values.length == 0) {
            return new double[0];
        }
        if (sourceMinutes == targetMinutes) {
            return values.clone();
        }

        int resultLength = values.length * sourceMinutes / targetMinutes;
        double[] result = new double[resultLength];

        for (int i = 0; i < resultLength; i++) {
            double srcIndex = (double) i * targetMinutes / sourceMinutes;
            int lo = (int) srcIndex;
            int hi = Math.min(lo + 1, values.length - 1);
            double t = srcIndex - lo;

            result[i] = values[lo] + t * (values[hi] - values[lo]);
        }

        return result;
    }
}
