package energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.J_ProfilePointer;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips.EVTrip;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips.TripRecord;
import energy.lux.engine.actors.EnergyCoop;
import energy.lux.engine.dataclasses.J_HeatingPreferences;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.energyassets.*;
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
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementPIcontrolHybridHeatpump;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.utils.DoubleCompare;
import java.util.*;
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

    // The (for now hardcoded) values of the national energy system. The market feedback parameters are based on these.
    private double NATIONAL_PRICE_ELASTICITY_EURPMWHPGW = 5.0;
    private double NATIONAL_COMMUTER_EV_POWER_GW = 33.0;
    private double NATIONAL_NON_COMMUTER_EV_POWER_GW = 22.0;
    private double NATIONAL_HEATPUMP_POWER_GW = 8.0;
    private double NATIONAL_BATTERY_POWER_GW = 20.0;

    private int POWERSTEPS_NR = 20;

    // What a house pays on top of the price for what it takes from the grid, and does not get back on what it
    // feeds in. Zero by default, which schedules as before these existed.
    private double VAT_FR = 0.0;
    private double ENERGY_TAX_EURPMWH = 0.0;
    private double CONGESTIONFACTOR_EURPMWHPKW = 1000.0;
    private double CONGESTIONDEADZONE_FR = 0.9;
    private double congestionDeadzone_kW;

    private double PRICE_SPREAD_THRESHOLD_EURPMWH = 10.0;
    private boolean SEPERATE_MARKET_AND_CONGESTION = true;

    // V2G, for the EVs whose charging management has it active. Placeholders until the project settles them.
    // The target an EV leaves with is its trip need, the tracker's 10 kWh buffer included, or this share of its
    // battery when that is more.
    private double V2G_MINIMUM_SOC_FR = 0.2;
    private double V2G_MINIMUM_DEPARTURE_SOC_FR = 0.0;
    // How many timesteps before a departure its target must be met already. None needed while J_V2GDay plans
    // exactly the timesteps the setpoints are carried out in; on the ISIE year no departure misses its target.
    private int V2G_DEPARTURE_MARGIN_TIMESTEPS = 0;
    private double NATIONAL_V2G_POWER_GW = 10.0;
    // Wear of the EV battery: a spread below this is not worth a cycle.
    private double V2G_PRICE_SPREAD_THRESHOLD_EURPMWH = 50.0;
    // A departure counts as below its target when it misses it by more than this.
    private static final double V2G_DEPARTURE_TOLERANCE_KWH = 0.01;

    // GridConnection ID to the (24 hour) EV charging profile. Supports only one EV per GC.
    private Map<String, double[]> evProfilesMap = new HashMap<String, double[]>();
    // GridConnection ID to the (24 hour) battery profile. Supports only one battery per GC.
    private Map<String, double[]> batteryProfilesMap = new HashMap<String, double[]>();
    // GridConnection ID to the floor of its V2G EV, which a discharge setpoint may not take it below.
    private Map<String, double[]> v2gFloorsMap = new HashMap<String, double[]>();
    // GridConnection ID to what its V2G EV requires over the whole run.
    private Map<String, J_V2GRequirement> v2gRequirementsMap = new HashMap<String, J_V2GRequirement>();
    // GridConnection ID to the departures of its V2G EV that are still to be checked, in order. A new schedule adds
    // to them: a departure just after 23:45 is only checked after the next day's schedule is made.
    private Map<String, Deque<DepartureCheck>> v2gDepartureChecksMap = new HashMap<String, Deque<DepartureCheck>>();
    // Kinds of asset and management already warned about, so that each is warned about once.
    private Set<String> assetsOutsideTheForecastWarnedAbout = new HashSet<String>();
    // Since the start of the last rapid run.
    private int v2gDeparturesChecked = 0;
    private int v2gDeparturesBelowTarget = 0;

    private static final long SCHEDULE_SEED = 20260916L;
    private Random scheduleRandom = new Random(SCHEDULE_SEED);

    // Stored
    private Random scheduleRandomStored;
    private Map<String, double[]> evProfilesMapStored;
    private Map<String, double[]> batteryProfilesMapStored;
    private Map<String, double[]> v2gFloorsMapStored;
    private Map<String, Deque<DepartureCheck>> v2gDepartureChecksMapStored;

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
     * A planned departure of a V2G EV: the timestep it leaves in, counted from hour 0 as t_h is, and the state of
     * charge it should leave with. That is its target, or less when the plan itself could not reach it.
     */
    private record DepartureCheck(int departureTimeStep, double requiredSOC_kWh) {}

    public void setCongestionFactor(double CongestionFactor_eurpMWhpkW) {
        this.CONGESTIONFACTOR_EURPMWHPKW = CongestionFactor_eurpMWhpkW;
    }

    public void setImportTaxes(double VAT_fr, double energyTax_eurpMWh) {
        this.VAT_FR = VAT_fr;
        this.ENERGY_TAX_EURPMWH = energyTax_eurpMWh;
    }

    /**
     * Makes the schedule at the start of the simulation and every day one timestep before midnight, and executes it.
     * Before the first schedule the assets have no defined behaviour; the external setpoint asset managements operate
     * them in that first timestep (with powerFraction 0 by default).
     */
    public void operateAggregatorEnergyManagement(J_TimeVariables timeVariables) {
        this.checkV2GDepartures(timeVariables);

        double timeAtStartForecast_h;
        if (timeVariables.getT_h() == 0.0) {
            timeAtStartForecast_h = 0.0;
            this.clearEVSchedules();
            this.createFlexAssetSchedules(timeAtStartForecast_h);
        } else if (DoubleCompare.equals(timeVariables.getTimeOfDay_h(), 24.0 - this.timeParameters.getTimeStep_h())) {
            timeAtStartForecast_h = timeVariables.getT_h() + this.timeParameters.getTimeStep_h();
            this.clearEVSchedules();
            this.createFlexAssetSchedules(timeAtStartForecast_h);
        }

        int timeStepOfToday = (roundToInt(timeVariables.getTimeOfDay_h() / this.timeParameters.getTimeStep_h()) + 1)
                % this.TIMESTEPS_IN_FORECAST;
        for (GridConnection gc : this.energyCoop.f_getAllChildMemberGridConnections()) {
            // EVs
            if (gc.c_electricVehicles.size() > 0) {
                if (gc.f_getChargingManagement() instanceof J_ChargingManagementExternalSetpoint chargingManagement) {
                    // Also while the EV is on a trip: one that comes home in the next timestep is registered by its
                    // trip tracker before its charging is managed, and then charges with this setpoint.
                    J_EAEV ev = gc.c_electricVehicles.get(0);
                    double[] evProfile_kW = evProfilesMap.get(gc.p_gridConnectionID);
                    double setpoint_kW = evProfile_kW[timeStepOfToday];
                    if (setpoint_kW < 0) {
                        setpoint_kW = this.limitDischargeToFloor(
                                gc,
                                ev,
                                setpoint_kW,
                                timeStepOfToday,
                                timeVariables.getT_h() + this.timeParameters.getTimeStep_h()
                        );
                    }
                    Map<I_ChargingRequest, Double> chargingSetpoints = new HashMap<I_ChargingRequest, Double>();
                    chargingSetpoints.put(ev, setpoint_kW);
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
        }
    }

    private void clearEVSchedules() {
        this.evProfilesMap.clear();
        this.v2gFloorsMap.clear();
    }

    /**
     * The safety net under the plan: a discharge never takes the EV below the floor of this timestep, measured on
     * the state of charge it actually has. The plan already keeps to the floor; this catches a plan that runs a
     * timestep off, or a state of charge that drifted from it. Charging is never changed here.
     */
    private double limitDischargeToFloor(
            GridConnection gc,
            J_EAEV ev,
            double setpoint_kW,
            int timeStepOfToday,
            double timeAtNextTimeStep_h
    ) {
        double[] floor_kWh = this.v2gFloorsMap.get(gc.p_gridConnectionID);
        if (floor_kWh == null) {
            throw new IllegalStateException(String.format(
                    "Grid connection %s has a discharge setpoint but no V2G floor",
                    gc.p_gridConnectionID
            ));
        }
        double stateOfCharge_kWh = this.getStateOfChargeAtHome_kWh(gc, ev, timeAtNextTimeStep_h);
        double lowestSetpoint_kW =
                (floor_kWh[timeStepOfToday] - stateOfCharge_kWh) / this.timeParameters.getTimeStep_h();
        return min(0, max(setpoint_kW, lowestSetpoint_kW));
    }

    /**
     * The state of charge an EV has at home in the next timestep. One that comes home in it is still on its trip
     * now, and has not paid for it yet: J_EAEV takes a trip's energy when it ends.
     */
    private double getStateOfChargeAtHome_kWh(GridConnection gc, J_EAEV ev, double timeAtNextTimeStep_h) {
        if (ev.getAvailability()) {
            return ev.getCurrentSOC_kWh();
        }
        List<EVTrip> trips =
                getEVTripsFrom(ev, timeAtNextTimeStep_h, timeAtNextTimeStep_h + this.timeParameters.getTimeStep_h());
        if (trips.isEmpty()) {
            throw new IllegalStateException(String.format(
                    "The EV of grid connection %s is away at hour %s, but its trip tracker has no trip then",
                    gc.p_gridConnectionID,
                    timeAtNextTimeStep_h
            ));
        }
        return ev.getCurrentSOC_kWh() - getTripEnergy_kWh(ev, trips.get(0));
    }

    /**
     * Counts every planned departure of a V2G EV that leaves below what it should have. A departure is checked
     * after the timestep the EV leaves in has run, while the EV is away: the state of charge does not change
     * during a trip until the EV comes home. A trip that starts and ends within one timestep is never seen away;
     * its check is dropped rather than made at the next departure, after that trip's energy is gone.
     */
    private void checkV2GDepartures(J_TimeVariables timeVariables) {
        int timeStepJustRun = roundToInt(timeVariables.getT_h() / this.timeParameters.getTimeStep_h());
        for (GridConnection gc : this.energyCoop.f_getAllChildMemberGridConnections()) {
            Deque<DepartureCheck> departureChecks = this.v2gDepartureChecksMap.get(gc.p_gridConnectionID);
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
        this.v2gDeparturesChecked++;
        if (ev.getCurrentSOC_kWh() < departureCheck.requiredSOC_kWh() - V2G_DEPARTURE_TOLERANCE_KWH) {
            this.v2gDeparturesBelowTarget++;
            traceln(
                    "V2G EV of grid connection %s left by hour %s with %s kWh, below the %s kWh it should have",
                    gc.p_gridConnectionID,
                    time_h,
                    roundToDecimal(ev.getCurrentSOC_kWh(), 2),
                    roundToDecimal(departureCheck.requiredSOC_kWh(), 2)
            );
        }
    }

    public int getV2GDeparturesChecked() {
        return this.v2gDeparturesChecked;
    }

    public int getV2GDeparturesBelowTarget() {
        return this.v2gDeparturesBelowTarget;
    }

    private void createFlexAssetSchedules(double timeAtStartForecast_h) {
        double[] dailyPriceCurve_eurpMWh = this.getDailyPriceCurve(timeAtStartForecast_h);

        // Start with the load of the fixed assets and of the gridconnections the aggregator does not manage
        Map<String, double[]> gridConnectionLoads_kW = new HashMap<>();
        double[] totalLoad_kW =
                this.estimateTotalLoadOtherGridConnectionsAndAssets(timeAtStartForecast_h, gridConnectionLoads_kW);

        // Shuffle a copy of the GCs, so that it is random which GCs get 'the most' flexibility. Sorted first, so the
        // shuffle does not depend on the order the coop happens to hold its members in.
        List<GridConnection> gcList = new ArrayList<>(this.energyCoop.f_getAllChildMemberGridConnections());
        gcList.sort(Comparator.comparing(gc -> gc.p_gridConnectionID));
        Collections.shuffle(gcList, this.scheduleRandom);

        EnergyPosition energyPosition = new EnergyPosition(totalLoad_kW, dailyPriceCurve_eurpMWh, gridConnectionLoads_kW);

        energyPosition = this.createEVSchedules(timeAtStartForecast_h, gcList, energyPosition);
        energyPosition = this.createBatterySchedules(timeAtStartForecast_h, gcList, energyPosition);
    }

    /**
     * The coop holds every grid connection under its grid node, also those on a fixed contract, so only an EV
     * that takes the aggregator's setpoints is scheduled. One that charges simply is in the forecast already, see
     * estimateSimpleChargingEVsLoad.
     */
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

    private EnergyPosition createGridConnectionEVSchedule(
            double timeAtStartForecast_h,
            GridConnection gc,
            EnergyPosition energyPosition
    ) {
        double[] evProfile_kW = new double[this.TIMESTEPS_IN_FORECAST];
        // Assumes one EV per GC
        J_EAEV ev = gc.c_electricVehicles.get(0);
        if (isV2GActive(gc, ev)) {
            return this.createGridConnectionV2GSchedule(timeAtStartForecast_h, gc, ev, energyPosition);
        }

        EVForecast forecast = this.createEVForecast(timeAtStartForecast_h, ev);
        List<EVTrip> trips = forecast.tripsStartingInForecast();
        double currentSOC_kWh = forecast.stateOfChargeAtHome_kWh();
        double maximalStorageCapacity_kWh = ev.getStorageCapacity_kWh();
        // In hours since the start of the forecast, as the trip times in the schedule
        double endTimeLastTrip_h = forecast.timeAtHome_h() - timeAtStartForecast_h;
        // Scaled, like the storage capacity above and the charge point that executes the setpoints. The AnyLogic
        // source read the unscaled capacityElectric_kW field.
        double maxPower_kW = ev.getVehicleChargingCapacity_kW();
        double[] gridConnectionLoad_kW = getGridConnectionLoad(energyPosition, gc);

        if (trips.size() > 0) {
            Pair<EnergyPosition, double[]> pair = createGridConnectionEVScheduleWithTrips(
                    timeAtStartForecast_h,
                    energyPosition,
                    ev,
                    trips,
                    currentSOC_kWh,
                    maximalStorageCapacity_kWh,
                    endTimeLastTrip_h,
                    maxPower_kW,
                    gridConnectionLoad_kW
            );
            energyPosition = pair.getLeft();
            evProfile_kW = pair.getRight();
        } else {
            Pair<EnergyPosition, double[]> pair = createGridConnectionEVScheduleWithoutTrips(
                    timeAtStartForecast_h,
                    energyPosition,
                    ev,
                    currentSOC_kWh,
                    maximalStorageCapacity_kWh,
                    endTimeLastTrip_h,
                    maxPower_kW,
                    gridConnectionLoad_kW
            );
            energyPosition = pair.getLeft();
            evProfile_kW = pair.getRight();
        }

        evProfilesMap.put(gc.p_gridConnectionID, evProfile_kW);

        return energyPosition;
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

    /**
     * An EV with V2G is scheduled in two passes on one state of charge. The obligation pass charges, as V1G does,
     * what each stay at home needs for its departure. The opportunity pass then lets J_BatteryScheduler charge and
     * discharge on top of that, between the floor and the ceiling of J_V2GDay, for its own market feedback and
     * price spread.
     */
    private EnergyPosition createGridConnectionV2GSchedule(
            double timeAtStartForecast_h,
            GridConnection gc,
            J_EAEV ev,
            EnergyPosition energyPosition
    ) {
        J_V2GDay day = this.createV2GDay(timeAtStartForecast_h, gc, ev);
        double[] gridConnectionLoad_kW = getGridConnectionLoad(energyPosition, gc);

        Pair<EnergyPosition, double[]> obligation =
                this.scheduleV2GObligations(day, ev, energyPosition, gridConnectionLoad_kW);
        energyPosition = obligation.getLeft();
        double[] obligationProfile_kW = obligation.getRight();
        double[] stateOfChargeAfterObligation_kWh =
                this.addCharging(day.getStateOfChargeWithoutCharging_kWh(), obligationProfile_kW);

        J_VirtualBattery virtualEV =
                this.createVirtualEV(day, ev, obligationProfile_kW, stateOfChargeAfterObligation_kWh);
        double[] totalLoad_kW = energyPosition.load_kW();
        double marketFeedback_eurpMWhpkW = this.NATIONAL_PRICE_ELASTICITY_EURPMWHPGW
                * this.NATIONAL_V2G_POWER_GW
                / ev.getVehicleChargingCapacity_kW();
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
                this.V2G_PRICE_SPREAD_THRESHOLD_EURPMWH,
                this.SEPERATE_MARKET_AND_CONGESTION
        ).clone();
        double[] opportunityProfile_kW = subtractProfiles(evProfile_kW, obligationProfile_kW);
        addProfile(totalLoad_kW, opportunityProfile_kW);
        addProfile(gridConnectionLoad_kW, opportunityProfile_kW);

        this.evProfilesMap.put(gc.p_gridConnectionID, evProfile_kW);
        this.v2gFloorsMap.put(gc.p_gridConnectionID, virtualEV.minimumSOC_kWh.clone());
        this.addDepartureChecks(gc, timeAtStartForecast_h, day, virtualEV.SOC_kWh);

        double[] dailyPriceCurve_eurpMWh = market.getMarketFeedbackDailyPriceCurve_eurpMWh(opportunityProfile_kW);
        return new EnergyPosition(totalLoad_kW, dailyPriceCurve_eurpMWh, energyPosition.gridConnectionLoads_kW());
    }

    private J_V2GDay createV2GDay(double timeAtStartForecast_h, GridConnection gc, J_EAEV ev) {
        double timeStep_h = this.timeParameters.getTimeStep_h();
        double timeAtEndForecast_h = timeAtStartForecast_h + this.FORECAST_TIME_H;
        double requiredAtEndOfForecast_kWh = this.getV2GRequirement(gc, ev)
                .getRequiredSOCAtEndOf_kWh(timeAtEndForecast_h - timeStep_h);
        return new J_V2GDay(
                timeAtStartForecast_h,
                getEVTripsFrom(ev, timeAtStartForecast_h, timeAtEndForecast_h),
                requiredAtEndOfForecast_kWh,
                createV2GVehicle(ev),
                this.createV2GSettings(ev),
                timeStep_h,
                this.TIMESTEPS_IN_FORECAST
        );
    }

    /**
     * Worked out once per EV and kept, until the next rapid run starts: an input such as the distance scaling
     * may have changed in between.
     */
    private J_V2GRequirement getV2GRequirement(GridConnection gc, J_EAEV ev) {
        return this.v2gRequirementsMap.computeIfAbsent(gc.p_gridConnectionID, gridConnectionID -> {
            double timeAtStartRun_h = this.timeParameters.getRunStartTime_h();
            double timeAtEndRun_h = this.timeParameters.getRunEndTime_h();
            return new J_V2GRequirement(
                    timeAtStartRun_h,
                    timeAtEndRun_h,
                    getEVTripsFrom(ev, timeAtStartRun_h, timeAtEndRun_h),
                    createV2GVehicle(ev),
                    this.createV2GSettings(ev),
                    this.timeParameters.getTimeStep_h()
            );
        });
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
        return tripTracker.getEVTripsStartingBetween(tripsFromStart.get(0).startTime_h(), timeAtEnd_h);
    }

    private static J_V2GDay.Vehicle createV2GVehicle(J_EAEV ev) {
        return new J_V2GDay.Vehicle(
                ev.getCurrentSOC_kWh(),
                ev.getStorageCapacity_kWh(),
                ev.getVehicleChargingCapacity_kW(),
                ev.getEnergyConsumption_kWhpkm()
        );
    }

    private J_V2GDay.Settings createV2GSettings(J_EAEV ev) {
        double storageCapacity_kWh = ev.getStorageCapacity_kWh();
        return new J_V2GDay.Settings(
                this.V2G_MINIMUM_SOC_FR * storageCapacity_kWh,
                this.V2G_MINIMUM_DEPARTURE_SOC_FR * storageCapacity_kWh,
                this.V2G_DEPARTURE_MARGIN_TIMESTEPS
        );
    }

    /**
     * The V1G part of a V2G EV: for every stay at home, the energy its requirement asks on top of what is in the
     * battery by then, charged in the cheapest of the stay's timesteps. A requirement that does not fit in its
     * timesteps is capped, as V1G caps an impossible trip.
     *
     * @return the energy position and the obligation profile
     */
    private Pair<EnergyPosition, double[]> scheduleV2GObligations(
            J_V2GDay day,
            J_EAEV ev,
            EnergyPosition energyPosition,
            double[] gridConnectionLoad_kW
    ) {
        double timeStep_h = this.timeParameters.getTimeStep_h();
        double maxPower_kW = ev.getVehicleChargingCapacity_kW();
        double marketFeedback_eurpMWhpkW = this.NATIONAL_PRICE_ELASTICITY_EURPMWHPGW
                * (this.NATIONAL_COMMUTER_EV_POWER_GW + this.NATIONAL_NON_COMMUTER_EV_POWER_GW)
                / maxPower_kW;
        double[] totalLoad_kW = energyPosition.load_kW();
        double[] dailyPriceCurve_eurpMWh = energyPosition.marketPriceCurve_eurpMWh();
        double[] obligationProfile_kW = new double[this.TIMESTEPS_IN_FORECAST];
        boolean[] pluggedIn = day.getPluggedIn();

        for (J_V2GDay.StayRequirement requirement : day.getStayRequirements()) {
            boolean[] allowedOperatingTimes = allowedDuring(pluggedIn, requirement);
            double stateOfCharge_kWh =
                    this.addCharging(day.getStateOfChargeWithoutCharging_kWh(), obligationProfile_kW)[
                            Math.max(0, requirement.requiredTimeStep())];
            double maxWork_kWh = countTrue(allowedOperatingTimes) * maxPower_kW * timeStep_h;
            double work_kWh = min(max(0, requirement.requiredSOC_kWh() - stateOfCharge_kWh), maxWork_kWh);
            if (work_kWh == 0) {
                continue;
            }

            J_VirtualFlexAsset stayEV = new J_VirtualFlexAsset(
                    maxPower_kW,
                    this.POWERSTEPS_NR,
                    timeStep_h,
                    this.FORECAST_TIME_H,
                    allowedOperatingTimes
            );
            J_VirtualMarket market =
                    this.createMarket(dailyPriceCurve_eurpMWh, marketFeedback_eurpMWhpkW, gridConnectionLoad_kW);
            totalLoad_kW = J_FlexAssetScheduler.scheduleWrapper(
                    totalLoad_kW,
                    stayEV,
                    work_kWh,
                    market,
                    timeStep_h,
                    this.SEPERATE_MARKET_AND_CONGESTION
            );
            addProfile(obligationProfile_kW, stayEV.profile_kW);
            addProfile(gridConnectionLoad_kW, stayEV.profile_kW);
            dailyPriceCurve_eurpMWh = market.getMarketFeedbackDailyPriceCurve_eurpMWh(stayEV.profile_kW);
        }

        energyPosition =
                new EnergyPosition(totalLoad_kW, dailyPriceCurve_eurpMWh, energyPosition.gridConnectionLoads_kW());
        return Pair.of(energyPosition, obligationProfile_kW);
    }

    // Lossless, as in J_EAEV: what is charged in a timestep is in the battery at its end and from then on.
    private double[] addCharging(double[] stateOfCharge_kWh, double[] chargingProfile_kW) {
        double[] stateOfChargeWithCharging_kWh = stateOfCharge_kWh.clone();
        double charged_kWh = 0;
        for (int i = 0; i < stateOfChargeWithCharging_kWh.length; i++) {
            charged_kWh += chargingProfile_kW[i] * this.timeParameters.getTimeStep_h();
            stateOfChargeWithCharging_kWh[i] += charged_kWh;
        }
        return stateOfChargeWithCharging_kWh;
    }

    /**
     * The EV as J_BatteryScheduler sees it in the opportunity pass: lossless, as fast in both directions, holding
     * the obligation as its profile and state of charge, and bounded by the floor of J_V2GDay and the battery.
     */
    private J_VirtualBattery createVirtualEV(
            J_V2GDay day,
            J_EAEV ev,
            double[] obligationProfile_kW,
            double[] stateOfChargeAfterObligation_kWh
    ) {
        double maxPower_kW = ev.getVehicleChargingCapacity_kW();
        double storageCapacity_kWh = ev.getStorageCapacity_kWh();
        J_VirtualBattery virtualEV = new J_VirtualBattery(
                maxPower_kW,
                maxPower_kW,
                maxPower_kW / this.POWERSTEPS_NR,
                storageCapacity_kWh,
                ev.getCurrentSOC_kWh() / storageCapacity_kWh,
                1.0,
                1.0,
                this.timeParameters.getTimeStep_h(),
                this.FORECAST_TIME_H,
                day.getPluggedIn()
        );
        virtualEV.SOC_kWh = stateOfChargeAfterObligation_kWh.clone();
        virtualEV.profile_kW = obligationProfile_kW.clone();
        double[] ceiling_kWh = new double[this.TIMESTEPS_IN_FORECAST];
        Arrays.fill(ceiling_kWh, storageCapacity_kWh);
        virtualEV.setStateOfChargeBounds(day.getFloorAfter(stateOfChargeAfterObligation_kWh), ceiling_kWh);
        return virtualEV;
    }

    // What the plan promises at each departure: the target, or less where the plan could not reach it.
    private void addDepartureChecks(
            GridConnection gc,
            double timeAtStartForecast_h,
            J_V2GDay day,
            double[] plannedSOC_kWh
    ) {
        Deque<DepartureCheck> departureChecks =
                this.v2gDepartureChecksMap.computeIfAbsent(gc.p_gridConnectionID, gridConnectionID -> new ArrayDeque<>());
        int timeStepAtStartForecast = roundToInt(timeAtStartForecast_h / this.timeParameters.getTimeStep_h());
        for (J_V2GDay.DepartureTarget departure : day.getDepartureTargets()) {
            double plannedAtDeparture_kWh = plannedSOC_kWh[departure.lastTimeStep()];
            departureChecks.addLast(new DepartureCheck(
                    timeStepAtStartForecast + departure.lastTimeStep() + 1,
                    min(departure.target_kWh(), plannedAtDeparture_kWh)
            ));
        }
    }

    private static boolean[] allowedDuring(boolean[] pluggedIn, J_V2GDay.StayRequirement requirement) {
        boolean[] allowedOperatingTimes = new boolean[pluggedIn.length];
        for (int i = max(0, requirement.firstTimeStep()); i <= requirement.requiredTimeStep(); i++) {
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

    /**
     * Returns the energy position (total load and market price with feedback) and the EV profile.
     *
     * @param gridConnectionLoad_kW the forecast net load of the EV's grid connection, which gets the EV's
     *                              charging added
     */
    private Pair<EnergyPosition, double[]> createGridConnectionEVScheduleWithTrips(
            double timeAtStartForecast_h,
            EnergyPosition energyPosition,
            J_EAEV ev,
            List<EVTrip> trips,
            double currentSOC_kWh,
            double maximalStorageCapacity_kWh,
            double endTimeLastTrip_h,
            double maxPower_kW,
            double[] gridConnectionLoad_kW
    ) {
        double[] totalLoad_kW = energyPosition.load_kW();
        double[] dailyPriceCurve_eurpMWh = energyPosition.marketPriceCurve_eurpMWh();
        double[] evProfile_kW = new double[this.TIMESTEPS_IN_FORECAST];
        double marketFeedback_eurpMWhpkW = this.NATIONAL_PRICE_ELASTICITY_EURPMWHPGW
                * (this.NATIONAL_COMMUTER_EV_POWER_GW + this.NATIONAL_NON_COMMUTER_EV_POWER_GW)
                / maxPower_kW;

        for (EVTrip trip : trips) {
            double startTime_h = trip.startTime_h() - timeAtStartForecast_h;
            double endTime_h = trip.endTime_h() - timeAtStartForecast_h;
            double distance_km = trip.drivenDistance_km();

            double work_kWh = maximalStorageCapacity_kWh - currentSOC_kWh;
            boolean[] allowedOperatingTimes = this.getTimeStepsAtHome(endTimeLastTrip_h, startTime_h);

            // Cap the work for an 'impossible trip'
            double maxWork_kWh = this.getMaxWork_kWh(allowedOperatingTimes, maxPower_kW);
            if (maxWork_kWh < work_kWh) {
                work_kWh = max(0, maxWork_kWh);
            }

            J_VirtualFlexAsset trip_ev = new J_VirtualFlexAsset(
                    maxPower_kW,
                    this.POWERSTEPS_NR,
                    this.timeParameters.getTimeStep_h(),
                    this.FORECAST_TIME_H,
                    allowedOperatingTimes
            );

            J_VirtualMarket market =
                    this.createMarket(dailyPriceCurve_eurpMWh, marketFeedback_eurpMWhpkW, gridConnectionLoad_kW);

            totalLoad_kW = J_FlexAssetScheduler.scheduleWrapper(
                    totalLoad_kW,
                    trip_ev,
                    work_kWh,
                    market,
                    this.timeParameters.getTimeStep_h(),
                    this.SEPERATE_MARKET_AND_CONGESTION
            );
            for (int i = 0; i < this.TIMESTEPS_IN_FORECAST; i++) {
                evProfile_kW[i] += trip_ev.profile_kW[i];
            }
            addProfile(gridConnectionLoad_kW, trip_ev.profile_kW);
            // The price curve for the other flex assets
            dailyPriceCurve_eurpMWh = market.getMarketFeedbackDailyPriceCurve_eurpMWh(trip_ev.profile_kW);
            // The state for the next trip of this EV
            currentSOC_kWh += work_kWh - distance_km * ev.getEnergyConsumption_kWhpkm();
            endTimeLastTrip_h = endTime_h;
        }

        energyPosition =
                new EnergyPosition(totalLoad_kW, dailyPriceCurve_eurpMWh, energyPosition.gridConnectionLoads_kW());
        return Pair.of(energyPosition, evProfile_kW);
    }

    /**
     * As createGridConnectionEVScheduleWithTrips, with one charging session from arrival until the end of the day.
     */
    private Pair<EnergyPosition, double[]> createGridConnectionEVScheduleWithoutTrips(
            double timeAtStartForecast_h,
            EnergyPosition energyPosition,
            J_EAEV ev,
            double currentSOC_kWh,
            double maximalStorageCapacity_kWh,
            double endTimeLastTrip_h,
            double maxPower_kW,
            double[] gridConnectionLoad_kW
    ) {
        double[] totalLoad_kW = energyPosition.load_kW();
        double[] dailyPriceCurve_eurpMWh = energyPosition.marketPriceCurve_eurpMWh();
        double marketFeedback_eurpMWhpkW = this.NATIONAL_PRICE_ELASTICITY_EURPMWHPGW
                * (this.NATIONAL_COMMUTER_EV_POWER_GW + this.NATIONAL_NON_COMMUTER_EV_POWER_GW)
                / maxPower_kW;
        J_VirtualMarket market =
                this.createMarket(dailyPriceCurve_eurpMWh, marketFeedback_eurpMWhpkW, gridConnectionLoad_kW);

        double work_kWh = maximalStorageCapacity_kWh - currentSOC_kWh;
        boolean[] allowedOperatingTimes = this.getTimeStepsAtHome(endTimeLastTrip_h, this.FORECAST_TIME_H);
        double maxWork_kWh = this.getMaxWork_kWh(allowedOperatingTimes, maxPower_kW);
        if (maxWork_kWh < work_kWh) {
            work_kWh = max(0, maxWork_kWh);
        }
        J_VirtualFlexAsset trip_ev = new J_VirtualFlexAsset(
                maxPower_kW,
                this.POWERSTEPS_NR,
                this.timeParameters.getTimeStep_h(),
                this.FORECAST_TIME_H,
                allowedOperatingTimes
        );
        totalLoad_kW = J_FlexAssetScheduler.scheduleWrapper(
                totalLoad_kW,
                trip_ev,
                work_kWh,
                market,
                this.timeParameters.getTimeStep_h(),
                this.SEPERATE_MARKET_AND_CONGESTION
        );
        double[] evProfile_kW = trip_ev.profile_kW;
        addProfile(gridConnectionLoad_kW, evProfile_kW);
        dailyPriceCurve_eurpMWh = market.getMarketFeedbackDailyPriceCurve_eurpMWh(evProfile_kW);

        energyPosition =
                new EnergyPosition(totalLoad_kW, dailyPriceCurve_eurpMWh, energyPosition.gridConnectionLoads_kW());
        return Pair.of(energyPosition, evProfile_kW);
    }

    /**
     * Where the V1G schedule and the simple charging estimate of an EV start from: the time it is home, after the
     * trip it may be on, however long ago that started, with the state of charge it then has; and the trips that
     * start in the forecast, in order. A trip that starts at the end of the forecast is one of them: its last
     * timestep at home is the last of the forecast.
     */
    private record EVForecast(double timeAtHome_h, double stateOfChargeAtHome_kWh, List<EVTrip> tripsStartingInForecast) {}

    /**
     * The forecast is made at the end of the timestep before it, so the state of charge read now is the one it starts
     * with. A trip that starts before the forecast is underway, or starts in the timestep in between.
     */
    private EVForecast createEVForecast(double timeAtStartForecast_h, J_EAEV ev) {
        double timeAtEndForecast_h = timeAtStartForecast_h + this.FORECAST_TIME_H;
        // getEVTripsFrom leaves out the trips that start at its end
        List<EVTrip> trips = getEVTripsFrom(ev, timeAtStartForecast_h, Math.nextUp(timeAtEndForecast_h));
        if (trips.isEmpty() || trips.get(0).startTime_h() >= timeAtStartForecast_h) {
            return new EVForecast(timeAtStartForecast_h, ev.getCurrentSOC_kWh(), trips);
        }
        EVTrip tripUnderway = trips.get(0);
        return new EVForecast(
                tripUnderway.endTime_h(),
                ev.getCurrentSOC_kWh() - getTripEnergy_kWh(ev, tripUnderway),
                trips.subList(1, trips.size())
        );
    }

    // What J_EAEV takes from its state of charge when the trip ends.
    private static double getTripEnergy_kWh(J_EAEV ev, EVTrip trip) {
        return trip.drivenDistance_km() * ev.getEnergyConsumption_kWhpkm();
    }

    /**
     * The timesteps of the forecast an EV is home in, between arrival_h and departure_h, both in hours since the start
     * of the forecast. It is home from the timestep it comes home in, as its trip tracker registers it before its
     * charging is managed, up to the timestep it leaves in: a trip starts in the first timestep that starts at or
     * after the trip's start time. V2G counts the same timesteps, see J_V2GDay.
     */
    private boolean[] getTimeStepsAtHome(double arrival_h, double departure_h) {
        double timeStep_h = this.timeParameters.getTimeStep_h();
        int firstTimeStep = max(0, (int) Math.ceil(arrival_h / timeStep_h));
        int departureTimeStep = min(this.TIMESTEPS_IN_FORECAST, (int) Math.ceil(departure_h / timeStep_h));
        boolean[] atHome = new boolean[this.TIMESTEPS_IN_FORECAST];
        for (int i = firstTimeStep; i < departureTimeStep; i++) {
            atHome[i] = true;
        }
        return atHome;
    }

    private double getMaxWork_kWh(boolean[] timeStepsAtHome, double maxPower_kW) {
        return countTrue(timeStepsAtHome) * this.timeParameters.getTimeStep_h() * maxPower_kW;
    }

    // Only a battery that takes the aggregator's setpoints, as for the EVs.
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

        double marketFeedback_eurpMWhpkW =
                this.NATIONAL_PRICE_ELASTICITY_EURPMWHPGW * this.NATIONAL_BATTERY_POWER_GW / maxPower_kW;
        double[] gridConnectionLoad_kW = getGridConnectionLoad(energyPosition, gc);
        J_VirtualMarket market =
                this.createMarket(dailyPriceCurve_eurpMWh, marketFeedback_eurpMWhpkW, gridConnectionLoad_kW);

        // Unlike J_FlexAssetScheduler, the battery scheduler returns the battery load, not the total load.
        double[] batteryProfile_kW = J_BatteryScheduler.scheduleWrapper(
                totalLoad_kW,
                virtualBattery,
                market,
                this.timeParameters.getTimeStep_h(),
                this.PRICE_SPREAD_THRESHOLD_EURPMWH,
                this.SEPERATE_MARKET_AND_CONGESTION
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
        return market;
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
        J_ProfilePointer pp_dayAheadElectricityPricing_eurpMWh =
                this.energyCoop.energyModel.pp_dayAheadElectricityPricing_eurpMWh;

        int priceProfileTimeStepsInForecast =
                roundToInt(this.FORECAST_TIME_H / pp_dayAheadElectricityPricing_eurpMWh.getDataTimeStep_h());
        int indexAtStartForecast =
                roundToInt(timeAtStartForecast_h / pp_dayAheadElectricityPricing_eurpMWh.getDataTimeStep_h());
        int indexAtEndForecast = indexAtStartForecast + priceProfileTimeStepsInForecast;

        double[] dailyPriceCurve_eurpMWh = Arrays.copyOfRange(
                pp_dayAheadElectricityPricing_eurpMWh.getAllValues(),
                indexAtStartForecast,
                indexAtEndForecast
        );
        if (priceProfileTimeStepsInForecast != this.TIMESTEPS_IN_FORECAST) {
            int profileTimeStep_min = roundToInt(pp_dayAheadElectricityPricing_eurpMWh.getDataTimeStep_h() * 60);
            int modelTimeStep_min = roundToInt(this.timeParameters.getTimeStep_h() * 60);
            dailyPriceCurve_eurpMWh = this.resample(dailyPriceCurve_eurpMWh, profileTimeStep_min, modelTimeStep_min);
        }

        return dailyPriceCurve_eurpMWh;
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
     * An EV or battery that neither takes the aggregator's setpoints nor has its load estimated is left out of the
     * forecast, such as the self-consumption battery of a house on a fixed contract. Its load still flows; the
     * schedules only do not see it coming. Warned once per kind of asset and management.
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

    // assetDescription as it reads in a sentence, such as "a battery".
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

    private double[] estimateSimpleChargingEVLoad(double timeAtStartForecast_h, GridConnection gc) {
        double[] EVLoad_kW = new double[this.TIMESTEPS_IN_FORECAST];

        J_EAEV ev = gc.c_electricVehicles.get(0);
        EVForecast forecast = this.createEVForecast(timeAtStartForecast_h, ev);
        List<EVTrip> trips = forecast.tripsStartingInForecast();

        double currentSOC_kWh = forecast.stateOfChargeAtHome_kWh();
        double maximalStorageCapacity_kWh = ev.getStorageCapacity_kWh();
        // See createGridConnectionEVSchedule
        double endTimeLastTrip_h = forecast.timeAtHome_h() - timeAtStartForecast_h;
        // Scaled, see createGridConnectionEVSchedule
        double maxPower_kW = ev.getVehicleChargingCapacity_kW();

        if (trips.size() > 0) {
            for (EVTrip trip : trips) {
                double startTime_h = trip.startTime_h() - timeAtStartForecast_h;
                double endTime_h = trip.endTime_h() - timeAtStartForecast_h;
                double distance_km = trip.drivenDistance_km();

                double work_kWh = maximalStorageCapacity_kWh - currentSOC_kWh;
                boolean[] timeStepsAtHome = this.getTimeStepsAtHome(endTimeLastTrip_h, startTime_h);
                double maxWork_kWh = this.getMaxWork_kWh(timeStepsAtHome, maxPower_kW);
                if (maxWork_kWh < work_kWh) {
                    work_kWh = max(0, maxWork_kWh);
                }
                this.chargeAsSoonAsPossible(EVLoad_kW, timeStepsAtHome, work_kWh, maxPower_kW);
                // The state for the next trip of this EV
                currentSOC_kWh += work_kWh - distance_km * ev.getEnergyConsumption_kWhpkm();
                endTimeLastTrip_h = endTime_h;
            }
        } else {
            double work_kWh = maximalStorageCapacity_kWh - currentSOC_kWh;
            boolean[] timeStepsAtHome = this.getTimeStepsAtHome(endTimeLastTrip_h, this.FORECAST_TIME_H);
            double maxWork_kWh = this.getMaxWork_kWh(timeStepsAtHome, maxPower_kW);
            if (maxWork_kWh < work_kWh) {
                work_kWh = max(0, maxWork_kWh);
            }
            this.chargeAsSoonAsPossible(EVLoad_kW, timeStepsAtHome, work_kWh, maxPower_kW);
        }
        return EVLoad_kW;
    }

    // As J_ChargingManagementSimple charges: at full power from the first timestep at home, until work_kWh is done.
    private void chargeAsSoonAsPossible(
            double[] EVLoad_kW,
            boolean[] timeStepsAtHome,
            double work_kWh,
            double maxPower_kW
    ) {
        double timeStep_h = this.timeParameters.getTimeStep_h();
        for (int i = 0; i < this.TIMESTEPS_IN_FORECAST; i++) {
            if (timeStepsAtHome[i]) {
                EVLoad_kW[i] = max(0, min(maxPower_kW, work_kWh / timeStep_h));
                work_kWh -= EVLoad_kW[i] * timeStep_h;
                if (work_kWh == 0 || DoubleCompare.lessThanZero(work_kWh)) {
                    break;
                }
            }
        }
        if (DoubleCompare.greaterThanZero((work_kWh))) {
            throw new RuntimeException(
                    "charging requirement of EV with simple charging strategy exceeded limit, when it should have been capped."
            );
        }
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
        v2gDepartureChecksMapStored = v2gDepartureChecksMap;
        // New objects rather than clear() or a reseed: the stored ones must keep the live state. Every rapid run
        // shuffles from the seed, so running it twice gives the same result.
        scheduleRandom = new Random(SCHEDULE_SEED);
        evProfilesMap = new HashMap<>();
        batteryProfilesMap = new HashMap<>();
        v2gFloorsMap = new HashMap<>();
        v2gDepartureChecksMap = new HashMap<>();
        // Not stored and restored: after a rapid run they still tell how its departures went.
        v2gDeparturesChecked = 0;
        v2gDeparturesBelowTarget = 0;
        // Worked out again from the inputs as they are now; the live simulation then keeps those too.
        v2gRequirementsMap = new HashMap<>();
    }

    public void restoreStates() {
        scheduleRandom = scheduleRandomStored;
        evProfilesMap = evProfilesMapStored;
        batteryProfilesMap = batteryProfilesMapStored;
        v2gFloorsMap = v2gFloorsMapStored;
        v2gDepartureChecksMap = v2gDepartureChecksMapStored;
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
