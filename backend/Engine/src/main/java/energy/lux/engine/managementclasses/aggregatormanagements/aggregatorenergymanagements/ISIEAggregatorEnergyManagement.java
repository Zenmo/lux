package energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.ProfilePointer;
import energy.lux.engine.activitytrackers.ActivityTrackerTrips;
import energy.lux.engine.activitytrackers.ActivityTrackerTrips.TripRecord;
import energy.lux.engine.actors.EnergyCoop;
import energy.lux.engine.dataclasses.HeatingPreferences;
import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.dataclasses.TimeVariables;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.energyassets.EAElectricVehicle.ElectricVehicleTrip;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.holonalgorithms.*;
import energy.lux.engine.managementclasses.aggregatormanagements.I_AggregatorAssetManagement;
import energy.lux.engine.managementclasses.aggregatormanagements.aggregatorbatterymanagements.I_AggregatorBatteryManagement;
import energy.lux.engine.managementclasses.aggregatormanagements.aggregatorchargingmanagements.I_AggregatorChargingManagement;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.BatteryManagementExternalSetpoint;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargingRequest;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.ChargingManagementExternalSetpoint;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.ChargingManagementSimple;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.I_HeatingManagement;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.HeatingFunctionLibrary;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.HeatingManagementProportionalIntegralControl;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.HeatingManagementProportionalIntegralControlHybridHeatpump;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.utils.DoubleCompare;
import java.util.*;

import lombok.Getter;
import org.apache.commons.lang3.tuple.Pair;

/**
 * ISIEAggregatorEnergyManagement
 */
public class ISIEAggregatorEnergyManagement implements I_AggregatorEnergyManagement {
    private EnergyCoop energyCoop;
    private TimeParameters timeParameters;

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
    private final double NATIONAL_PRICE_ELASTICITY_EURPMWHPGW = 5.0;
    private final double NATIONAL_COMMUTER_ELECTRIC_VEHICLE_POWER_GW = 33.0;
    private final double NATIONAL_NON_COMMUTER_ELECTRIC_VEHICLE_POWER_GW = 22.0;
    private final double NATIONAL_HEATPUMP_POWER_GW = 8.0;
    private final double NATIONAL_BATTERY_POWER_GW = 20.0;

    private final int NUMBER_OF_POWER_STEPS = 20;

    // What a house pays on top of the price for what it takes from the grid, and does not get back on what it
    // feeds in. Zero by default, which schedules as before these existed.
    private double VALUE_ADDED_TAX_FR = 0.0;
    private double ENERGY_TAX_EURPMWH = 0.0;
    private double CONGESTIONFACTOR_EURPMWHPKW = 1000.0;
    private double CONGESTIONDEADZONE_FR = 0.9;
    private double congestionDeadzone_kW;

    private final double PRICE_SPREAD_THRESHOLD_EURPMWH = 10.0;

    // Every EV, V1G and V2G. Placeholders until the project settles them.
    // The target an EV leaves with is its trip need, the tracker's 10 kWh buffer included, or this share of its
    // battery when that is more.
    private final double ELECTRIC_VEHICLE_MINIMUM_DEPARTURE_STATE_OF_CHARGE_FR = 0.0;
    // How many timesteps before a departure its target must be met already. None needed while ElectricVehicleTimeline plans
    // exactly the timesteps the setpoints are carried out in.
    private final int ELECTRIC_VEHICLE_DEPARTURE_MARGIN_TIMESTEPS = 0;
    // The setpoints of a timestep are set at the end of the timestep before, see operateAggregatorEnergyManagement,
    // also for an EV that is still away, so it is steered from the timestep it comes home in.
    private final int ELECTRIC_VEHICLE_PLUGGED_IN_DELAY_TIMESTEPS = 0;
    private final int ELECTRIC_VEHICLE_STATE_OF_CHARGE_READ_DELAY_TIMESTEPS = 1;

    // V2G, for the EVs whose charging management has it active. Placeholders until the project settles them.
    private final double V2G_MINIMUM_STATE_OF_CHARGE_FR = 0.2;
    private final double NATIONAL_V2G_POWER_GW = 10.0;
    // Wear of the EV battery: a spread below this is not worth a cycle.
    private final double V2G_PRICE_SPREAD_THRESHOLD_EURPMWH = 50.0;
    // A departure counts as below its target, and an EV as below its floor, when it misses it by more than this.
    private final double STATE_OF_CHARGE_TOLERANCE_KWH = 0.001;

    // GridConnection ID to the (24 hour) EV charging profile. Supports only one EV per GC.
    private Map<String, double[]> electricVehicleProfilesMap = new HashMap<String, double[]>();
    // GridConnection ID to the (24 hour) battery profile. Supports only one battery per GC.
    private Map<String, double[]> batteryProfilesMap = new HashMap<String, double[]>();
    // GridConnection ID to the floor the plan keeps its V2G EV above.
    private Map<String, double[]> v2gFloorsMap = new HashMap<String, double[]>();
    // GridConnection ID to what its EV requires over the whole run.
    private Map<String, ElectricVehicleChargingRequirement> chargingRequirementsMap =
            new HashMap<String, ElectricVehicleChargingRequirement>();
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

    private static final long SCHEDULE_SEED = 20260916L;
    private Random scheduleRandom = new Random(SCHEDULE_SEED);

    // Stored States
    private Random scheduleRandomStored;
    private Map<String, double[]> electricVehicleProfilesMapStored;
    private Map<String, double[]> batteryProfilesMapStored;
    private Map<String, double[]> v2gFloorsMapStored;
    private Map<String, Deque<DepartureCheck>> departureChecksMapStored;
    private int departuresCheckedStored;
    private int departuresBelowTargetStored;
    private int timeStepsCheckedAgainstFloorStored;
    private int timeStepsBelowFloorStored;

    /**
     * Empty constructor for serialization
     */
    public ISIEAggregatorEnergyManagement() {
    }

    /**
     * Default constructor
     */
    public ISIEAggregatorEnergyManagement(EnergyCoop energyCoop, TimeParameters timeParameters) {
        this.energyCoop = energyCoop;
        EnergyModel energyModel = energyCoop.energyModel;
        this.timeParameters = timeParameters;
        if (energyCoop.getAllChildMemberGridConnections().size() > 0) {
            String parentNodeId = energyCoop.getAllChildMemberGridConnections().get(0).parentNodeElectricID;
            GridNode gn = findFirst(energyModel.gridNodes, x -> x.gridNodeID.equals(parentNodeId));
            if (gn != null) {
                this.congestionDeadzone_kW = this.CONGESTIONDEADZONE_FR * gn.capacity_kW;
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
     * A planned departure of an EV: the timestep it leaves in, counted from hour 0 as time_h is, and the state of
     * charge it should leave with. That is its target, or less when the plan itself could not reach it.
     */
    private record DepartureCheck(int departureTimeStep, double requiredStateOfCharge_kWh) {}

    public void setCongestionFactor(double congestionFactor_eurpMWhpkW) {
        this.CONGESTIONFACTOR_EURPMWHPKW = congestionFactor_eurpMWhpkW;
    }

    public void setImportTaxes(double valueAddedTax_fr, double energyTax_eurpMWh) {
        this.VALUE_ADDED_TAX_FR = valueAddedTax_fr;
        this.ENERGY_TAX_EURPMWH = energyTax_eurpMWh;
    }

    /**
     * Makes the schedule at the start of the simulation and every day one timestep before midnight, and executes it.
     * Before the first schedule the assets have no defined behaviour; the external setpoint asset managements operate
     * them in that first timestep (with powerFraction 0 by default).
     */
    public void operateAggregatorEnergyManagement(TimeVariables timeVariables) {
        this.checkDepartures(timeVariables);
        this.checkFloors(timeVariables);

        double timeAtStartForecast_h;
        if (timeVariables.getTime_h() == 0.0) {
            timeAtStartForecast_h = 0.0;
            this.clearElectricVehicleSchedules();
            this.createFlexAssetSchedules(timeAtStartForecast_h);
        } else if (DoubleCompare.equals(timeVariables.getTimeOfDay_h(), 24.0 - this.timeParameters.getTimeStep_h())) {
            timeAtStartForecast_h = timeVariables.getTime_h() + this.timeParameters.getTimeStep_h();
            this.clearElectricVehicleSchedules();
            this.createFlexAssetSchedules(timeAtStartForecast_h);
        }

        int timeStepOfToday = (roundToInt(timeVariables.getTimeOfDay_h() / this.timeParameters.getTimeStep_h()) + 1)
                % this.TIMESTEPS_IN_FORECAST;
        for (GridConnection gc : this.energyCoop.getAllChildMemberGridConnections()) {
            // EVs
            if (gc.electricVehicles.size() > 0) {
                if (gc.getChargingManagement() instanceof ChargingManagementExternalSetpoint chargingManagement) {
                    // Keyed by the EV, which is its own charging request, and set also while it is away: an EV that
                    // comes home in the next timestep registers at its charge point before its charging is managed,
                    // and an EV that is away then has its setpoint ignored.
                    EAElectricVehicle electricVehicle = gc.electricVehicles.get(0);
                    double[] electricVehicleProfile_kW = electricVehicleProfilesMap.get(gc.gridConnectionID);
                    Map<I_ChargingRequest, Double> chargingSetpoints = new HashMap<I_ChargingRequest, Double>();
                    chargingSetpoints.put(electricVehicle, electricVehicleProfile_kW[timeStepOfToday]);
                    chargingManagement.setChargingSetpoints(chargingSetpoints);
                }
            }

            // Batteries
            if (gc.batteryAsset != null) {
                if (gc.getBatteryManagement() instanceof BatteryManagementExternalSetpoint batteryManagement) {
                    double[] batteryProfile_kW = batteryProfilesMap.get(gc.gridConnectionID);
                    batteryManagement.setChargeSetpoint_kW(batteryProfile_kW[timeStepOfToday]);
                }
            }
        }
    }

    private void clearElectricVehicleSchedules() {
        this.electricVehicleProfilesMap.clear();
        this.v2gFloorsMap.clear();
    }


    /**
     * Counts every planned departure of an EV that leaves below what it should have. A departure is checked
     * after the timestep the EV leaves in has run, while the EV is away: the state of charge does not change
     * during a trip until the EV comes home. A trip that starts and ends within one timestep is never seen away;
     * its check is dropped rather than made at the next departure, after that trip's energy is gone.
     */
    private void checkDepartures(TimeVariables timeVariables) {
        int timeStepJustRun = roundToInt(timeVariables.getTime_h() / this.timeParameters.getTimeStep_h());
        for (GridConnection gc : this.energyCoop.getAllChildMemberGridConnections()) {
            Deque<DepartureCheck> departureChecks = this.departureChecksMap.get(gc.gridConnectionID);
            if (departureChecks == null) {
                continue;
            }
            DepartureCheck latestDeparture = null;
            while (!departureChecks.isEmpty() && departureChecks.peekFirst().departureTimeStep() <= timeStepJustRun) {
                latestDeparture = departureChecks.pollFirst();
            }
            EAElectricVehicle electricVehicle = gc.electricVehicles.get(0);
            if (latestDeparture != null && !electricVehicle.getAvailability()) {
                this.checkDeparture(gc, electricVehicle, latestDeparture, timeVariables.getTime_h());
            }
        }
    }

    private void checkDeparture(GridConnection gc, EAElectricVehicle electricVehicle, DepartureCheck departureCheck, double time_h) {
        this.departuresChecked++;
        if (electricVehicle.getCurrentStateOfCharge_kWh() < departureCheck.requiredStateOfCharge_kWh() - STATE_OF_CHARGE_TOLERANCE_KWH) {
            this.departuresBelowTarget++;
            traceln(
                    "EV of grid connection %s left by hour %s with %s kWh, below the %s kWh it should have",
                    gc.gridConnectionID,
                    time_h,
                    roundToDecimal(electricVehicle.getCurrentStateOfCharge_kWh(), 2),
                    roundToDecimal(departureCheck.requiredStateOfCharge_kWh(), 2)
            );
        }
    }

    /**
     * Counts every timestep a V2G EV ends below the floor its plan keeps it above. The scheduler never plans below
     * the floor, so an EV below it means its state of charge drifted from the plan. Only an EV that is home is
     * checked: during a trip its state of charge is still the one it left with, while the floor already counts the
     * trip's energy as gone. Runs before a new plan replaces the floors, on the timestep the last plan ended with.
     */
    private void checkFloors(TimeVariables timeVariables) {
        int timeStepOfTodayJustRun = roundToInt(timeVariables.getTimeOfDay_h() / this.timeParameters.getTimeStep_h());
        for (GridConnection gc : this.energyCoop.getAllChildMemberGridConnections()) {
            double[] floor_kWh = this.v2gFloorsMap.get(gc.gridConnectionID);
            if (floor_kWh == null) {
                continue;
            }
            EAElectricVehicle electricVehicle = gc.electricVehicles.get(0);
            if (electricVehicle.getAvailability()) {
                this.checkFloor(gc, electricVehicle, floor_kWh[timeStepOfTodayJustRun], timeVariables.getTime_h());
            }
        }
    }

    private void checkFloor(GridConnection gc, EAElectricVehicle electricVehicle, double floor_kWh, double time_h) {
        this.timeStepsCheckedAgainstFloor++;
        if (electricVehicle.getCurrentStateOfCharge_kWh() < floor_kWh - STATE_OF_CHARGE_TOLERANCE_KWH) {
            this.timeStepsBelowFloor++;
            traceln(
                    "EV of grid connection %s ended the timestep at hour %s with %s kWh, below its V2G floor of %s kWh",
                    gc.gridConnectionID,
                    time_h,
                    roundToDecimal(electricVehicle.getCurrentStateOfCharge_kWh(), 2),
                    roundToDecimal(floor_kWh, 2)
            );
        }
    }

    private void createFlexAssetSchedules(double timeAtStartForecast_h) {
        double[] dailyPriceCurve_eurpMWh = this.getDailyPriceCurve(timeAtStartForecast_h);

        // Start with the load of the fixed assets and of the gridconnections the aggregator does not manage
        Map<String, double[]> gridConnectionLoads_kW = new HashMap<>();
        double[] totalLoad_kW = this.estimateTotalLoadOtherGridConnectionsAndAssets(
                timeAtStartForecast_h,
                gridConnectionLoads_kW
        );
        // Shuffle a copy of the GCs, so that it is random which GCs get 'the most' flexibility. Sorted first, so the
        // shuffle does not depend on the order the coop happens to hold its members in.
        List<GridConnection> gcList = new ArrayList<>(this.energyCoop.getAllChildMemberGridConnections());
        gcList.sort(Comparator.comparing(gc -> gc.gridConnectionID));
        Collections.shuffle(gcList, this.scheduleRandom);

        EnergyPosition energyPosition = new EnergyPosition(totalLoad_kW, dailyPriceCurve_eurpMWh, gridConnectionLoads_kW);

        energyPosition = this.createElectricVehicleSchedules(timeAtStartForecast_h, gcList, energyPosition);
        energyPosition = this.createBatterySchedules(timeAtStartForecast_h, gcList, energyPosition);
    }

    private EnergyPosition createElectricVehicleSchedules(
            double timeAtStartForecast_h,
            List<GridConnection> gcList,
            EnergyPosition energyPosition
    ) {
        for (GridConnection gc : gcList) {
            if (gc.electricVehicles.size() > 0
                    && gc.getChargingManagement() instanceof ChargingManagementExternalSetpoint) {
                energyPosition = createGridConnectionElectricVehicleSchedule(timeAtStartForecast_h, gc, energyPosition);
            }
        }
        return energyPosition;
    }

    /**
     * Every EV charges what ElectricVehicleChargingRequirement asks of each stay at home, in the cheapest of the stay's
     * timesteps: that is V1G. An EV with V2G is then also charged and discharged on top of that.
     */
    private EnergyPosition createGridConnectionElectricVehicleSchedule(
            double timeAtStartForecast_h,
            GridConnection gc,
            EnergyPosition energyPosition
    ) {
        // Assumes one EV per GC
        EAElectricVehicle electricVehicle = gc.electricVehicles.get(0);
        ElectricVehicleTimeline timeline = this.createElectricVehicleTimeline(timeAtStartForecast_h, electricVehicle, this.createElectricVehicleSettings(electricVehicle));
        double[] requiredStateOfCharge_kWh = this.getChargingRequirement(gc, electricVehicle)
                .getRequiredStateOfCharge_kWh(timeAtStartForecast_h, this.TIMESTEPS_IN_FORECAST);
        double[] stateOfChargeWithoutCharging_kWh =
                timeline.getStateOfChargeWithoutCharging_kWh(timeAtStartForecast_h, electricVehicle.getCurrentStateOfCharge_kWh());
        double[] gridConnectionLoad_kW = getGridConnectionLoad(energyPosition, gc);

        Pair<EnergyPosition, double[]> obligation = this.scheduleChargingObligations(
                timeline,
                requiredStateOfCharge_kWh,
                stateOfChargeWithoutCharging_kWh,
                electricVehicle,
                energyPosition,
                gridConnectionLoad_kW
        );
        energyPosition = obligation.getLeft();
        double[] obligationProfile_kW = obligation.getRight();

        if (!isV2GActive(gc, electricVehicle)) {
            this.electricVehicleProfilesMap.put(gc.gridConnectionID, obligationProfile_kW);
            return energyPosition;
        }
        return this.scheduleV2GOpportunities(
                timeAtStartForecast_h,
                gc,
                electricVehicle,
                timeline,
                requiredStateOfCharge_kWh,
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
    private static boolean isV2GActive(GridConnection gc, EAElectricVehicle electricVehicle) {
        return gc.getChargingManagement() instanceof ChargingManagementExternalSetpoint chargingManagement
                && chargingManagement.getV2GActive()
                && gc.getChargePoint() != null
                && gc.getChargePoint().getV2GCapable()
                && electricVehicle.getV2GCapable();
    }

    /**
     * For every stay at home, the energy its requirement asks on top of what is in the battery by then, charged in
     * the cheapest of the stay's timesteps. A requirement that does not fit in its timesteps is capped.
     *
     * @return the energy position and the charging profile
     */
    private Pair<EnergyPosition, double[]> scheduleChargingObligations(
            ElectricVehicleTimeline timeline,
            double[] requiredStateOfCharge_kWh,
            double[] stateOfChargeWithoutCharging_kWh,
            EAElectricVehicle electricVehicle,
            EnergyPosition energyPosition,
            double[] gridConnectionLoad_kW
    ) {
        double timeStep_h = this.timeParameters.getTimeStep_h();
        double maximumPower_kW = electricVehicle.getVehicleChargingCapacity_kW();
        double marketFeedback_eurpMWhpkW = this.NATIONAL_PRICE_ELASTICITY_EURPMWHPGW
                * (this.NATIONAL_COMMUTER_ELECTRIC_VEHICLE_POWER_GW + this.NATIONAL_NON_COMMUTER_ELECTRIC_VEHICLE_POWER_GW)
                / maximumPower_kW;
        double[] totalLoad_kW = energyPosition.load_kW();
        double[] dailyPriceCurve_eurpMWh = energyPosition.marketPriceCurve_eurpMWh();
        double[] obligationProfile_kW = new double[this.TIMESTEPS_IN_FORECAST];
        boolean[] pluggedIn = timeline.getPluggedIn();

        for (ElectricVehicleTimeline.Stay stay : timeline.getStays()) {
            int requiredTimeStep = Math.max(0, stay.lastChargingTimeStep());
            boolean[] allowedOperatingTimes = allowedDuring(pluggedIn, stay);
            double stateOfChargeAfterEarlierStays_kWh =
                    this.addCharging(stateOfChargeWithoutCharging_kWh, obligationProfile_kW)[requiredTimeStep];
            double maximumWork_kWh = countTrue(allowedOperatingTimes) * maximumPower_kW * timeStep_h;
            double work_kWh = min(max(0, requiredStateOfCharge_kWh[requiredTimeStep] - stateOfChargeAfterEarlierStays_kWh), maximumWork_kWh);
            if (work_kWh == 0) {
                continue;
            }

            VirtualFlexAsset stayElectricVehicle = new VirtualFlexAsset(
                    maximumPower_kW,
                    this.NUMBER_OF_POWER_STEPS,
                    timeStep_h,
                    this.FORECAST_TIME_H,
                    allowedOperatingTimes
            );
            VirtualMarket market =
                    this.createMarket(dailyPriceCurve_eurpMWh, marketFeedback_eurpMWhpkW, gridConnectionLoad_kW);
            totalLoad_kW = FlexAssetScheduler.scheduleWrapper(
                    totalLoad_kW,
                    stayElectricVehicle,
                    work_kWh,
                    market,
                    timeStep_h
            );
            addProfile(obligationProfile_kW, stayElectricVehicle.profile_kW);
            addProfile(gridConnectionLoad_kW, stayElectricVehicle.profile_kW);
            dailyPriceCurve_eurpMWh = market.getMarketFeedbackDailyPriceCurve_eurpMWh(stayElectricVehicle.profile_kW);
        }

        energyPosition =
                new EnergyPosition(totalLoad_kW, dailyPriceCurve_eurpMWh, energyPosition.gridConnectionLoads_kW());
        return Pair.of(energyPosition, obligationProfile_kW);
    }

    /**
     * The opportunity pass of an EV with V2G: BatteryScheduler charges and discharges on top of the obligation,
     * between the floor of V2GFloor and the battery, for its own market feedback and price spread.
     */
    private EnergyPosition scheduleV2GOpportunities(
            double timeAtStartForecast_h,
            GridConnection gc,
            EAElectricVehicle electricVehicle,
            ElectricVehicleTimeline timeline,
            double[] requiredStateOfCharge_kWh,
            double[] stateOfChargeWithoutCharging_kWh,
            double[] obligationProfile_kW,
            EnergyPosition energyPosition,
            double[] gridConnectionLoad_kW
    ) {
        double[] stateOfChargeAfterObligation_kWh =
                this.addCharging(stateOfChargeWithoutCharging_kWh, obligationProfile_kW);
        VirtualBattery virtualElectricVehicle = this.createVirtualElectricVehicle(
                timeline,
                requiredStateOfCharge_kWh,
                electricVehicle,
                obligationProfile_kW,
                stateOfChargeAfterObligation_kWh
        );
        double[] totalLoad_kW = energyPosition.load_kW();
        double marketFeedback_eurpMWhpkW = this.NATIONAL_PRICE_ELASTICITY_EURPMWHPGW
                * this.NATIONAL_V2G_POWER_GW
                / electricVehicle.getVehicleChargingCapacity_kW();
        VirtualMarket market = this.createMarket(
                energyPosition.marketPriceCurve_eurpMWh(),
                marketFeedback_eurpMWhpkW,
                gridConnectionLoad_kW
        );
        // The battery scheduler returns the whole profile, the obligation included.
        double[] electricVehicleProfile_kW = BatteryScheduler.scheduleWrapper(
                totalLoad_kW,
                virtualElectricVehicle,
                market,
                this.timeParameters.getTimeStep_h(),
                this.V2G_PRICE_SPREAD_THRESHOLD_EURPMWH
        ).clone();
        double[] opportunityProfile_kW = subtractProfiles(electricVehicleProfile_kW, obligationProfile_kW);
        addProfile(totalLoad_kW, opportunityProfile_kW);
        addProfile(gridConnectionLoad_kW, opportunityProfile_kW);

        this.electricVehicleProfilesMap.put(gc.gridConnectionID, electricVehicleProfile_kW);
        this.v2gFloorsMap.put(gc.gridConnectionID, virtualElectricVehicle.minimumStateOfCharge_kWh.clone());
        this.addDepartureChecks(gc, timeAtStartForecast_h, timeline, virtualElectricVehicle.stateOfCharge_kWh);

        double[] dailyPriceCurve_eurpMWh = market.getMarketFeedbackDailyPriceCurve_eurpMWh(opportunityProfile_kW);
        return new EnergyPosition(totalLoad_kW, dailyPriceCurve_eurpMWh, energyPosition.gridConnectionLoads_kW());
    }

    private ElectricVehicleTimeline createElectricVehicleTimeline(double timeAtStartForecast_h, EAElectricVehicle electricVehicle, ElectricVehicleTimeline.Settings settings) {
        double timeAtEndForecast_h = timeAtStartForecast_h + this.FORECAST_TIME_H;
        return new ElectricVehicleTimeline(
                timeAtStartForecast_h,
                getElectricVehicleTripsFrom(electricVehicle, timeAtStartForecast_h, timeAtEndForecast_h),
                ElectricVehicleTimeline.Vehicle.of(electricVehicle),
                settings,
                this.timeParameters.getTimeStep_h(),
                this.TIMESTEPS_IN_FORECAST
        );
    }

    /**
     * Worked out once per EV and kept, until the next rapid run starts: an input such as the distance scaling
     * may have changed in between.
     */
    private ElectricVehicleChargingRequirement getChargingRequirement(GridConnection gc, EAElectricVehicle electricVehicle) {
        return this.chargingRequirementsMap.computeIfAbsent(
                gc.gridConnectionID,
                gridConnectionID -> new ElectricVehicleChargingRequirement(
                        getElectricVehicleTripsFrom(
                                electricVehicle,
                                this.timeParameters.getRunStartTime_h(),
                                this.timeParameters.getRunEndTime_h()
                        ),
                        ElectricVehicleTimeline.Vehicle.of(electricVehicle),
                        this.createElectricVehicleSettings(electricVehicle),
                        this.timeParameters
                )
        );
    }

    /**
     * The trips a plan from timeAtStart_h on has to know: the one the EV is on then, which may have started days
     * before, and those that start before timeAtEnd_h. A plan is made at the end of the timestep before it, so a
     * trip that ends in that timestep is over and already in the state of charge.
     */
    private List<ElectricVehicleTrip> getElectricVehicleTripsFrom(EAElectricVehicle electricVehicle, double timeAtStart_h, double timeAtEnd_h) {
        ActivityTrackerTrips tripTracker = electricVehicle.getTripTracker();
        List<TripRecord> tripsFromStart =
                tripTracker.getTripsActiveBetween_h(timeAtStart_h - this.timeParameters.getTimeStep_h(), timeAtEnd_h);
        if (tripsFromStart.isEmpty()) {
            return List.of();
        }
        return electricVehicle.getElectricVehicleTripsStartingBetween(tripsFromStart.get(0).startTime_h(), timeAtEnd_h);
    }

    private ElectricVehicleTimeline.Settings createElectricVehicleSettings(EAElectricVehicle electricVehicle) {
        return new ElectricVehicleTimeline.Settings(
                this.ELECTRIC_VEHICLE_MINIMUM_DEPARTURE_STATE_OF_CHARGE_FR * electricVehicle.getStorageCapacity_kWh(),
                this.ELECTRIC_VEHICLE_DEPARTURE_MARGIN_TIMESTEPS,
                this.ELECTRIC_VEHICLE_PLUGGED_IN_DELAY_TIMESTEPS,
                this.ELECTRIC_VEHICLE_STATE_OF_CHARGE_READ_DELAY_TIMESTEPS
        );
    }

    // Lossless, as in EAElectricVehicle: what is charged in a timestep is in the battery at its end and from then on.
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
     * The EV as BatteryScheduler sees it in the opportunity pass: lossless, as fast in both directions, holding
     * the obligation as its profile and state of charge, and bounded by the V2G floor and the battery.
     */
    private VirtualBattery createVirtualElectricVehicle(
            ElectricVehicleTimeline timeline,
            double[] requiredStateOfCharge_kWh,
            EAElectricVehicle electricVehicle,
            double[] obligationProfile_kW,
            double[] stateOfChargeAfterObligation_kWh
    ) {
        double maximumPower_kW = electricVehicle.getVehicleChargingCapacity_kW();
        double storageCapacity_kWh = electricVehicle.getStorageCapacity_kWh();
        boolean[] pluggedIn = timeline.getPluggedIn();
        VirtualBattery virtualElectricVehicle = new VirtualBattery(
                maximumPower_kW,
                maximumPower_kW,
                maximumPower_kW / this.NUMBER_OF_POWER_STEPS,
                storageCapacity_kWh,
                electricVehicle.getCurrentStateOfCharge_kWh() / storageCapacity_kWh,
                1.0,
                1.0,
                this.timeParameters.getTimeStep_h(),
                this.FORECAST_TIME_H,
                pluggedIn
        );
        virtualElectricVehicle.stateOfCharge_kWh = stateOfChargeAfterObligation_kWh.clone();
        virtualElectricVehicle.profile_kW = obligationProfile_kW.clone();
        double[] ceiling_kWh = new double[this.TIMESTEPS_IN_FORECAST];
        Arrays.fill(ceiling_kWh, storageCapacity_kWh);
        double[] floor_kWh = V2GFloor.afterObligation(
                pluggedIn,
                requiredStateOfCharge_kWh,
                this.V2G_MINIMUM_STATE_OF_CHARGE_FR * storageCapacity_kWh,
                stateOfChargeAfterObligation_kWh
        );
        virtualElectricVehicle.setStateOfChargeBounds(floor_kWh, ceiling_kWh);
        return virtualElectricVehicle;
    }

    // What the plan promises at each departure: the target, or less where the plan could not reach it.
    private void addDepartureChecks(
            GridConnection gc,
            double timeAtStartForecast_h,
            ElectricVehicleTimeline timeline,
            double[] plannedStateOfCharge_kWh
    ) {
        Deque<DepartureCheck> departureChecks =
                this.departureChecksMap.computeIfAbsent(gc.gridConnectionID, gridConnectionID -> new ArrayDeque<>());
        int timeStepAtStartForecast = roundToInt(timeAtStartForecast_h / this.timeParameters.getTimeStep_h());
        for (ElectricVehicleTimeline.DepartureTarget departure : timeline.getDepartureTargets()) {
            double plannedAtDeparture_kWh = plannedStateOfCharge_kWh[departure.lastTimeStep()];
            departureChecks.addLast(new DepartureCheck(
                    timeStepAtStartForecast + departure.lastTimeStep() + 1,
                    min(departure.target_kWh(), plannedAtDeparture_kWh)
            ));
        }
    }

    private static boolean[] allowedDuring(boolean[] pluggedIn, ElectricVehicleTimeline.Stay stay) {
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
            if (gc.batteryAsset != null
                    && gc.getBatteryManagement() instanceof BatteryManagementExternalSetpoint) {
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
        EAStorageElectric battery = gc.batteryAsset;
        double[] totalLoad_kW = energyPosition.load_kW();
        double[] dailyPriceCurve_eurpMWh = energyPosition.marketPriceCurve_eurpMWh();

        // Are these values like current SOC off by one timestep? The schedule is made at 23:45, not 00:00?
        double maximumPower_kW = battery.getCapacityElectric_kW();
        double batteryPowerStep_kW = maximumPower_kW / this.NUMBER_OF_POWER_STEPS;
        double storageCapacity_kWh = battery.getStorageCapacity_kWh();
        double initialStateOfCharge_fr = battery.getCurrentStateOfCharge_fr();
        double etaCharge_fr = battery.getChargingEfficiency_r();
        double etaDischarge_fr = battery.getDischargingEfficiency_r();

        boolean[] allowedOperatingTimes = new boolean[this.TIMESTEPS_IN_FORECAST];
        Arrays.fill(allowedOperatingTimes, true);

        VirtualBattery virtualBattery = new VirtualBattery(
                maximumPower_kW,
                batteryPowerStep_kW,
                storageCapacity_kWh,
                initialStateOfCharge_fr,
                etaCharge_fr,
                etaDischarge_fr,
                this.timeParameters.getTimeStep_h(),
                this.FORECAST_TIME_H,
                allowedOperatingTimes
        );

        double marketFeedback_eurpMWhpkW =
                this.NATIONAL_PRICE_ELASTICITY_EURPMWHPGW * this.NATIONAL_BATTERY_POWER_GW / maximumPower_kW;
        double[] gridConnectionLoad_kW = getGridConnectionLoad(energyPosition, gc);
        VirtualMarket market =
                this.createMarket(dailyPriceCurve_eurpMWh, marketFeedback_eurpMWhpkW, gridConnectionLoad_kW);

        // Unlike FlexAssetScheduler, the battery scheduler returns the battery load, not the total load.
        double[] batteryProfile_kW = BatteryScheduler.scheduleWrapper(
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

        batteryProfilesMap.put(gc.gridConnectionID, batteryProfile_kW);

        dailyPriceCurve_eurpMWh = market.getMarketFeedbackDailyPriceCurve_eurpMWh(batteryProfile_kW);

        energyPosition =
                new EnergyPosition(totalLoad_kW, dailyPriceCurve_eurpMWh, energyPosition.gridConnectionLoads_kW());
        return energyPosition;
    }

    private VirtualMarket createMarket(
            double[] dailyPriceCurve_eurpMWh,
            double marketFeedback_eurpMWhpkW,
            double[] gridConnectionLoad_kW
    ) {
        VirtualMarket market = new VirtualMarket(
                dailyPriceCurve_eurpMWh,
                marketFeedback_eurpMWhpkW,
                this.congestionDeadzone_kW,
                this.CONGESTIONFACTOR_EURPMWHPKW
        );
        market.setImportTaxes(gridConnectionLoad_kW, this.VALUE_ADDED_TAX_FR, this.ENERGY_TAX_EURPMWH);
        return market;
    }

    /**
     * The forecast net load of a grid connection. One that has nothing in the forecast, such as a house whose only
     * asset is the EV being scheduled, starts at zero.
     */
    private double[] getGridConnectionLoad(EnergyPosition energyPosition, GridConnection gc) {
        return energyPosition.gridConnectionLoads_kW().computeIfAbsent(
                gc.gridConnectionID,
                gridConnectionID -> new double[this.TIMESTEPS_IN_FORECAST]
        );
    }

    private static void addProfile(double[] load_kW, double[] profile_kW) {
        for (int i = 0; i < load_kW.length; i++) {
            load_kW[i] += profile_kW[i];
        }
    }

    private double[] getDailyPriceCurve(double timeAtStartForecast_h) {
        ProfilePointer dayAheadElectricityPricingProfilePointer_eurpMWh =
                this.energyCoop.energyModel.dayAheadElectricityPricingProfilePointer_eurpMWh;

        int priceProfileTimeStepsInForecast =
                roundToInt(this.FORECAST_TIME_H / dayAheadElectricityPricingProfilePointer_eurpMWh.getDataTimeStep_h());
        int indexAtStartForecast =
                roundToInt(timeAtStartForecast_h / dayAheadElectricityPricingProfilePointer_eurpMWh.getDataTimeStep_h());
        int indexAtEndForecast = indexAtStartForecast + priceProfileTimeStepsInForecast;

        double[] dailyPriceCurve_eurpMWh = Arrays.copyOfRange(
                dayAheadElectricityPricingProfilePointer_eurpMWh.getAllValues(),
                indexAtStartForecast,
                indexAtEndForecast
        );
        if (priceProfileTimeStepsInForecast != this.TIMESTEPS_IN_FORECAST) {
            int profileTimeStep_min = roundToInt(dayAheadElectricityPricingProfilePointer_eurpMWh.getDataTimeStep_h() * 60);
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
        double[] simpleChargingElectricVehiclesLoad_kW =
                this.estimateSimpleChargingElectricVehiclesLoad(timeAtStartForecast_h, gridConnectionLoads_kW);

        for (int i = 0; i < totalLoad_kW.length; i++) {
            totalLoad_kW[i] += heatingAssetsLoad_kW[i] + simpleChargingElectricVehiclesLoad_kW[i];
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
        for (GridConnection gc : this.energyCoop.getAllChildMemberGridConnections()) {
            if (gc.electricVehicles.size() > 0 && !isChargingInTheForecast(gc)) {
                this.warnOnceAboutAssetOutsideTheForecast("an EV", gc.getChargingManagement(), gc);
            }
            if (gc.batteryAsset != null && !(gc.getBatteryManagement() instanceof BatteryManagementExternalSetpoint)) {
                this.warnOnceAboutAssetOutsideTheForecast("a battery", gc.getBatteryManagement(), gc);
            }
        }
    }

    private static boolean isChargingInTheForecast(GridConnection gc) {
        return gc.getChargingManagement() instanceof ChargingManagementExternalSetpoint
                || gc.getChargingManagement() instanceof ChargingManagementSimple;
    }
    
    private void warnOnceAboutAssetOutsideTheForecast(String assetDescription, Object management, GridConnection gc) {
        String managementName = management == null ? "no management" : management.getClass().getSimpleName();
        if (this.assetsOutsideTheForecastWarnedAbout.add(assetDescription + " with " + managementName)) {
            traceln(
                    "Warning! The ISIE aggregator does not forecast %s with %s, such as the one of grid connection %s",
                    assetDescription,
                    managementName,
                    gc.gridConnectionID
            );
        }
    }

    private double[] estimateTotalBaseLoad(double timeAtStartForecast_h, Map<String, double[]> gridConnectionLoads_kW) {
        double[] loadProfile_kW = new double[this.TIMESTEPS_IN_FORECAST];

        for (GridConnection gc : this.energyCoop.getAllChildMemberGridConnections()) {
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

        List<EAProfile> electricityProfiles = new ArrayList<>();
        electricityProfiles.addAll(
                findAll(gc.profileAssets, ea -> ea.getEnergyCarrier() == OL_EnergyCarriers.ELECTRICITY)
        );

        for (EAProfile profile : electricityProfiles) {
            double scalar = profile.getProfileScaling_fr() * profile.getProfileUnitScaler_fr();
            if (profile instanceof EAProduction) {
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

        for (GridConnection gc : this.energyCoop.getAllChildMemberGridConnections()) {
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
        switch (gc.getCurrentHeatingType()) {
            case ELECTRIC_HEATPUMP:
            case HYBRID_HEATPUMP:
                break;
            case CUSTOM:
                for (EAConversion heatingAsset : gc.heatingAssets) {
                    if (heatingAsset.getActiveConsumptionEnergyCarriers().contains(OL_EnergyCarriers.ELECTRICITY)) {
                        throw new RuntimeException(String.format(
                                "ISIEAggregatorEnergyManagement can not forecast the custom heating strategy in GridConnection: %s",
                                gc.gridConnectionID
                        ));
                    }
                }
                break;
            default:
                return loadProfile_kW;
        }

        EAConversionHeatPump heatpump =
                (EAConversionHeatPump) findFirst(gc.heatingAssets, ea -> ea instanceof EAConversionHeatPump);
        ProfilePointer ambientTemperatures = this.energyCoop.energyModel.ambientTemperatureProfilePointer_degC;

        List<EAProfile> heatProfiles = new ArrayList<>();
        heatProfiles.addAll(findAll(gc.profileAssets, ea -> ea.getEnergyCarrier() == OL_EnergyCarriers.HEAT));

        double[] buildingHeatDemandProfile_kW =
                this.getBuildingHeatDemandProfile(timeAtStartForecast_h, gc, ambientTemperatures);

        for (int i = 0; i < this.TIMESTEPS_IN_FORECAST; i++) {
            double t = timeAtStartForecast_h + i * timeParameters.getTimeStep_h();
            double heatDemand_kW = buildingHeatDemandProfile_kW[i];
            for (EAProfile profile : heatProfiles) {
                heatDemand_kW += profile.getProfilePointer().getValue(t);
            }
            double efficiency_fr = heatpump.calculateCoefficientOfPerformance(heatpump.getOutputTemperature_degC(), ambientTemperatures.getValue(t));
            double load_kW = heatDemand_kW / efficiency_fr;
            if (gc.getCurrentHeatingType() == OL_GridConnectionHeatingType.HYBRID_HEATPUMP) {
                EAConversionGasBurner gasBurner = (EAConversionGasBurner) findFirst(
                        gc.heatingAssets,
                        ea -> ea instanceof EAConversionGasBurner
                );
                double gasBurnerOutputCapacity_kW = gasBurner.getOutputCapacity_kW();
                // Not getOutputCapacity_kW: that depends on the current ambient temperature
                double heatPumpOutputCapacity_kW = heatpump.getInputCapacity_kW() * efficiency_fr;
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
            ProfilePointer ambientTemperatures
    ) {
        double[] buildingHeatDemandProfile_kW = new double[this.TIMESTEPS_IN_FORECAST];
        if (gc.buildingThermalAsset == null) {
            return buildingHeatDemandProfile_kW;
        }

        EABuilding building = gc.buildingThermalAsset;
        HeatingPreferences heatingPreferences = gc.getHeatingPreferences();

        double dayStartTime_h = heatingPreferences.getStartOfDayTime_h();
        double nightStartTime_h = heatingPreferences.getStartOfNightTime_h();
        double daySetpoint_degC = heatingPreferences.getDayTimeSetPoint_degC();
        double nightSetpoint_degC = heatingPreferences.getNightTimeSetPoint_degC();
        double averageTemperature24h_degC = gc.energyModel.ambientTemperatureProfileForecaster_degC.getForecast();

        // Seed from the ACTUAL controller state at the moment the forecast is made,
        // not from equilibrium - the integrator and filtered setpoint carry real memory.
        double simulatedBuildingTemperature_degC = building.getCurrentTemperature();

        // Both PI controllers run the same loop but neither extends the other, so the state
        // has to be read per type. A house on any other kind of heating management has no PI
        // state to forecast from.
        I_HeatingManagement heatingManagement = gc.getHeatingManagement();
        double simulatedFilteredSetpoint_degC;
        double simulatedIntegralState_hDegC;
        double proportionalGain_kWpDegC;
        double integralGain_kWphDegC;
        double filterTimeScale_h;
        if (heatingManagement instanceof HeatingManagementProportionalIntegralControl proportionalIntegralControl) {
            simulatedFilteredSetpoint_degC = proportionalIntegralControl.getFilteredCurrentSetpoint_degC();
            simulatedIntegralState_hDegC = proportionalIntegralControl.getIntegralState_hDegC();
            proportionalGain_kWpDegC = proportionalIntegralControl.getProportionalGain_kWpDegC();
            integralGain_kWphDegC = proportionalIntegralControl.getIntegralGain_kWphDegC();
            filterTimeScale_h = proportionalIntegralControl.getSetpointFilterTimeScale_h();
        } else if (heatingManagement instanceof HeatingManagementProportionalIntegralControlHybridHeatpump hybridProportionalIntegralControl) {
            simulatedFilteredSetpoint_degC = hybridProportionalIntegralControl.getFilteredCurrentSetpoint_degC();
            simulatedIntegralState_hDegC = hybridProportionalIntegralControl.getIntegralState_hDegC();
            proportionalGain_kWpDegC = hybridProportionalIntegralControl.getProportionalGain_kWpDegC();
            integralGain_kWphDegC = hybridProportionalIntegralControl.getIntegralGain_kWphDegC();
            filterTimeScale_h = hybridProportionalIntegralControl.getSetpointFilterTimeScale_h();
        } else {
            traceln(
                    "Aggregator EMS cannot forecast building heat demand of grid connection %s: heating management %s has no PI control state.",
                    gc.gridConnectionID,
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
            double ambientTemperature_degC = ambientTemperatures.getValue(t);

            // Same setpoint-selection logic as manageHeating, incl. the heating-season hysteresis
            double currentSetpoint_degC = daySetpoint_degC;
            if (averageTemperature24h_degC > HeatingFunctionLibrary.heatingDaysAverageTemperatureThreshold_degC) {
                currentSetpoint_degC = nightSetpoint_degC;
            } else if (timeOfDay_h < dayStartTime_h || timeOfDay_h >= nightStartTime_h) {
                currentSetpoint_degC = nightSetpoint_degC;
            }

            // Same order of operations as manageHeating: filter first, then temperature difference vs *previous* building temp
            simulatedFilteredSetpoint_degC += (timeStep_h / filterTimeScale_h) * (currentSetpoint_degC - simulatedFilteredSetpoint_degC);
            double temperatureDifference_degC = simulatedFilteredSetpoint_degC - simulatedBuildingTemperature_degC;
            simulatedIntegralState_hDegC = max(0, simulatedIntegralState_hDegC + temperatureDifference_degC * timeStep_h);
            double heatingDemand_kW = max(0, temperatureDifference_degC * proportionalGain_kWpDegC + simulatedIntegralState_hDegC * integralGain_kWphDegC);

            buildingHeatDemandProfile_kW[i] = heatingDemand_kW;

            // Advance building temperature under this heat input for the next step
            double heatLoss_kW = (lossFactor_WpK * (simulatedBuildingTemperature_degC - ambientTemperature_degC) / 1000) * lossScalingFactor_fr;
            double netHeat_kW = heatingDemand_kW - heatLoss_kW;
            simulatedBuildingTemperature_degC += (netHeat_kW / heatCapacity_kWhpK) * timeStep_h;
        }

        return buildingHeatDemandProfile_kW;
    }

    private double[] estimateSimpleChargingElectricVehiclesLoad(
            double timeAtStartForecast_h,
            Map<String, double[]> gridConnectionLoads_kW
    ) {
        double[] electricVehiclesLoad_kW = new double[this.TIMESTEPS_IN_FORECAST];

        for (GridConnection gc : this.energyCoop.getAllChildMemberGridConnections()) {
            if (gc.getChargingManagement() instanceof ChargingManagementSimple) {
                double[] electricVehicleLoad_kW = this.estimateSimpleChargingElectricVehicleLoad(timeAtStartForecast_h, gc);

                for (int i = 0; i < electricVehiclesLoad_kW.length; i++) {
                    electricVehiclesLoad_kW[i] += electricVehicleLoad_kW[i];
                }
                addToGridConnectionLoad(gridConnectionLoads_kW, gc, electricVehicleLoad_kW);
            }
        }

        return electricVehiclesLoad_kW;
    }

    private void addToGridConnectionLoad(
            Map<String, double[]> gridConnectionLoads_kW,
            GridConnection gc,
            double[] load_kW
    ) {
        double[] gridConnectionLoad_kW = gridConnectionLoads_kW.computeIfAbsent(
                gc.gridConnectionID,
                gridConnectionID -> new double[this.TIMESTEPS_IN_FORECAST]
        );
        addProfile(gridConnectionLoad_kW, load_kW);
    }

    /**
     * ChargingManagementSimple charges at full power in every timestep the EV is home, until its battery is full.
     * The trips and the state of charge come from the same timeline as the aggregator's own EVs, so a trip of several
     * days and the stay after the last trip of the day are forecast too.
     */
    private double[] estimateSimpleChargingElectricVehicleLoad(double timeAtStartForecast_h, GridConnection gc) {
        EAElectricVehicle electricVehicle = gc.electricVehicles.get(0);
        ElectricVehicleTimeline timeline = this.createElectricVehicleTimeline(timeAtStartForecast_h, electricVehicle, this.createSimpleChargingSettings());
        boolean[] pluggedIn = timeline.getPluggedIn();
        double[] stateOfChargeWithoutCharging_kWh =
                timeline.getStateOfChargeWithoutCharging_kWh(timeAtStartForecast_h, electricVehicle.getCurrentStateOfCharge_kWh());

        double[] electricVehicleLoad_kW = new double[this.TIMESTEPS_IN_FORECAST];
        double charged_kWh = 0;
        for (int i = 0; i < electricVehicleLoad_kW.length; i++) {
            if (pluggedIn[i]) {
                double stateOfCharge_kWh = stateOfChargeWithoutCharging_kWh[i] + charged_kWh;
                electricVehicleLoad_kW[i] = this.getSimpleChargingPower_kW(electricVehicle, stateOfCharge_kWh);
                charged_kWh += electricVehicleLoad_kW[i] * this.timeParameters.getTimeStep_h();
            }
        }
        return electricVehicleLoad_kW;
    }

    // Full power, or what fills the battery in this timestep; scaled, as EAElectricVehicle charges.
    private double getSimpleChargingPower_kW(EAElectricVehicle electricVehicle, double stateOfCharge_kWh) {
        double room_kWh = electricVehicle.getStorageCapacity_kWh() - stateOfCharge_kWh;
        return max(0, min(electricVehicle.getVehicleChargingCapacity_kW(), room_kWh / this.timeParameters.getTimeStep_h()));
    }

    /**
     * A simply charging EV charges as soon as it is home. The forecast is made at the end of the timestep before it,
     * so the state of charge is read a timestep early, as for the aggregator's own EVs. It has no departure targets.
     */
    private ElectricVehicleTimeline.Settings createSimpleChargingSettings() {
        return new ElectricVehicleTimeline.Settings(0, 0, 0, this.ELECTRIC_VEHICLE_STATE_OF_CHARGE_READ_DELAY_TIMESTEPS);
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
        electricVehicleProfilesMapStored = electricVehicleProfilesMap;
        batteryProfilesMapStored = batteryProfilesMap;
        v2gFloorsMapStored = v2gFloorsMap;
        departureChecksMapStored = departureChecksMap;
        departuresCheckedStored = departuresChecked;
        departuresBelowTargetStored = departuresBelowTarget;
        timeStepsCheckedAgainstFloorStored = timeStepsCheckedAgainstFloor;
        timeStepsBelowFloorStored = timeStepsBelowFloor;
        // New objects rather than clear() or a reseed: the stored ones must keep the live state. Every rapid run
        // shuffles from the seed, so running it twice gives the same result.
        scheduleRandom = new Random(SCHEDULE_SEED);
        electricVehicleProfilesMap = new HashMap<>();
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
        electricVehicleProfilesMap = electricVehicleProfilesMapStored;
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
            double sourceIndex = (double) i * targetMinutes / sourceMinutes;
            int low = (int) sourceIndex;
            int high = Math.min(low + 1, values.length - 1);
            double t = sourceIndex - low;

            result[i] = values[low] + t * (values[high] - values[low]);
        }

        return result;
    }
}
