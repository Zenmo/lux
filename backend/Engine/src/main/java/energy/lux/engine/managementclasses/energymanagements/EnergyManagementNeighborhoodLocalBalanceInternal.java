package energy.lux.engine.managementclasses.energymanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.ProfilePointer;
import energy.lux.engine.activitytrackers.ActivityTrackerTrips;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.I_AssetManagement;
import energy.lux.engine.managementclasses.assetmanagements.backupgeneratormanagements.I_BackupGeneratorManagement;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.I_BatteryManagement;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargingManagement;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargingRequest;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.ChargePoint;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.I_CurtailManagement;
import energy.lux.engine.managementclasses.assetmanagements.flexprofilemanagements.I_FlexProfileManagement;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.I_HeatingManagement;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.HeatingManagementNeighborhood;
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.LUXMath;

import java.util.*;

public class EnergyManagementNeighborhoodLocalBalanceInternal implements I_EnergyManagement {
    private GridConnection GC;
    private TimeParameters timeParameters;
    List<Class<? extends I_AssetManagement>> internalAssetManagements = new ArrayList<>(Arrays.asList(
            I_ChargingManagement.class,
            I_BatteryManagement.class,
            I_FlexProfileManagement.class
    ));
    List<Class<? extends I_AssetManagement>> supportedExternalAssetManagements = new ArrayList<>(Arrays.asList(
            HeatingManagementNeighborhood.class,
            I_BackupGeneratorManagement.class,
            I_CurtailManagement.class
    ));
    Map<Class<? extends I_AssetManagement>, I_AssetManagement> activeExternalAssetManagements = new HashMap();
    boolean isChecked = false;
    private int currentSetpointArrayIndex;
    private boolean hasSetpointPlan = false;
    private double forecastingDuration_h = 24;

    //Flex profile
    private Map<EAFlexProfile, double[]> flexProfileSetpointArrayMap_fr;
    private double maximumFlexProfileShift_fr = 0.3;

    //Charging management
    private Map<I_ChargingRequest, double[]> chargerSetpointArrayMap_kW;
    private boolean v2gActive = false;

    //Battery management
    private double[] batteryProfileSetpointArray_kW;

    //Stored states
    private int currentSetpointArrayIndexStored;
    private boolean hasSetpointPlanStored;
    private Map<EAFlexProfile, double[]> flexProfileSetpointArrayMapStored_fr;
    private Map<I_ChargingRequest, double[]> chargerSetpointArrayMapStored_kW;
    private double[] batteryProfileSetpointArrayStored_kW;

    public EnergyManagementNeighborhoodLocalBalanceInternal() {
    }

    public EnergyManagementNeighborhoodLocalBalanceInternal(GridConnection GC, TimeParameters timeParameters) {
        this.GC = GC;
        this.timeParameters = timeParameters;
    }

    public void manageFlexAssets(TimeVariables timeVariables) {
        if (!isChecked) {
            this.checkConfiguration(GC.flexAssets);
        }
        if (!hasSetpointPlan || timeVariables.getTime_h() % forecastingDuration_h == 0) {
            createNewFlexAssetsSetpointArrays(timeVariables);
        }

        if (this.getExternalAssetManagement(I_HeatingManagement.class) != null) {
            EAFlexProfile flexibleHeatProfileHouseholds = flexibleHeatProfile(OL_Sectors.HOUSEHOLDS);
            EAFlexProfile flexibleHeatProfileServices = flexibleHeatProfile(OL_Sectors.SERVICES);

            GC.updateFlexAssetFlows(
                    flexibleHeatProfileHouseholds,
                    flexProfileSetpointArrayMap_fr.get(flexibleHeatProfileHouseholds)[currentSetpointArrayIndex],
                    timeVariables
            );
            GC.updateFlexAssetFlows(
                    flexibleHeatProfileServices,
                    flexProfileSetpointArrayMap_fr.get(flexibleHeatProfileServices)[currentSetpointArrayIndex],
                    timeVariables
            );

            this.getExternalAssetManagement(I_HeatingManagement.class).manageHeating(timeVariables);
        }

        ChargePoint chargePoint = GC.getChargePoint();
        for (I_ChargingRequest chargingRequest : chargePoint.getCurrentActiveChargingRequests()) {
            chargePoint.charge(
                    chargingRequest,
                    chargerSetpointArrayMap_kW.get(chargingRequest)[currentSetpointArrayIndex],
                    timeVariables,
                    GC
            );
        }

        if (GC.batteryAsset != null && GC.batteryAsset.getStorageCapacity_kWh() > 0) {
            GC.updateFlexAssetFlows(
                    GC.batteryAsset,
                    batteryProfileSetpointArray_kW[currentSetpointArrayIndex] / GC.batteryAsset.getCapacityElectric_kW(),
                    timeVariables
            );
        }
        currentSetpointArrayIndex++;

        if (this.getExternalAssetManagement(I_BackupGeneratorManagement.class) != null) {
            this.getExternalAssetManagement(I_BackupGeneratorManagement.class).manageBackupGenerator(timeVariables);
        }

        if (this.getExternalAssetManagement(I_CurtailManagement.class) != null) {
            this.getExternalAssetManagement(I_CurtailManagement.class).manageCurtailment(timeVariables);
        }
    }

    private void createNewFlexAssetsSetpointArrays(TimeVariables timeVariables) {
        int numberOfTimeSteps = roundToInt(forecastingDuration_h / timeParameters.getTimeStep_h());

        double[] nettoBalanceForecastElectricity_kW = GC.getFixedAssetForecast(
                timeVariables.getTime_h(),
                timeVariables.getTime_h() + forecastingDuration_h,
                OL_EnergyCarriers.ELECTRICITY,
                timeParameters
        );

        if (GC.getHeatingManagement() != null) {
            HeatingManagementNeighborhood heatingManagementNBH = (HeatingManagementNeighborhood) GC.getHeatingManagement();

            EAFlexProfile flexibleHeatProfileHouseholds = flexibleHeatProfile(OL_Sectors.HOUSEHOLDS);
            EAFlexProfile flexibleHeatProfileServices = flexibleHeatProfile(OL_Sectors.SERVICES);

            double[] originalFlexprofileNettoHeatBalanceHouseholds_kW = flexibleHeatProfileHouseholds.getForecast_kW(
                    timeVariables.getTime_h(),
                    timeVariables.getTime_h() + forecastingDuration_h
            );
            double[] originalFlexprofileNettoHeatBalanceServices_kW = flexibleHeatProfileServices.getForecast_kW(
                    timeVariables.getTime_h(),
                    timeVariables.getTime_h() + forecastingDuration_h
            );

            EAConversionHeatPump heatPump = (EAConversionHeatPump) findFirst(
                    GC.heatingAssets,
                    asset -> asset instanceof EAConversionHeatPump
            );
            if (heatPump == null) {
                throw new RuntimeException("EnergyManagementNeighborhoodLocalBalanceInternal active at GC " + GC.gridConnectionID + " with heat flex but without a heatpump being present!");
            }
            double[] invCOP = new double[numberOfTimeSteps];
            ProfilePointer ambientTemperatures = GC.energyModel.ambientTemperatureProfilePointer_degC;
            for (int i = 0; i < numberOfTimeSteps; i++) {
                invCOP[i] = 1.0 / heatPump.calculateCoefficientOfPerformance(
                        heatPump.getOutputTemperature_degC(),
                        ambientTemperatures.getValue(timeVariables.getTime_h() + i * timeParameters.getTimeStep_h())
                );
            }

            double[] originalFlexprofileNettoElectricityBalanceHouseholds_kW = LUXMath.multiplyArrays(
                    originalFlexprofileNettoHeatBalanceHouseholds_kW,
                    invCOP
            );
            double[] originalFlexprofileNettoElectricityBalanceServices_kW = LUXMath.multiplyArrays(
                    originalFlexprofileNettoHeatBalanceServices_kW,
                    invCOP
            );

            double[] flexProfileSetpointArrayHouseholds_fr = new double[numberOfTimeSteps];
            Arrays.fill(flexProfileSetpointArrayHouseholds_fr, 1.0);
            double[] flexProfileSetpointArrayServices_fr = new double[numberOfTimeSteps];
            Arrays.fill(flexProfileSetpointArrayServices_fr, 1.0);
            double[] baseElectricityBalanceForHouseholds_kW = new double[numberOfTimeSteps];
            double[] baseElectricityBalanceForServices_kW = new double[numberOfTimeSteps];

            final int maxSweeps = 50;
            final double convergenceTolerance_fr = 1e-7;
            for (int sweep = 0; sweep < maxSweeps; sweep++) {
                for (int i = 0; i < numberOfTimeSteps; i++) {
                    baseElectricityBalanceForHouseholds_kW[i] = nettoBalanceForecastElectricity_kW[i] + originalFlexprofileNettoElectricityBalanceServices_kW[i] * flexProfileSetpointArrayServices_fr[i];
                }
                double[] newFlexProfileSetpointArrayHouseholds_fr = solveWaterFill(
                        baseElectricityBalanceForHouseholds_kW,
                        originalFlexprofileNettoElectricityBalanceHouseholds_kW,
                        originalFlexprofileNettoHeatBalanceHouseholds_kW,
                        numberOfTimeSteps
                );

                for (int i = 0; i < numberOfTimeSteps; i++) {
                    baseElectricityBalanceForServices_kW[i] = nettoBalanceForecastElectricity_kW[i] + originalFlexprofileNettoElectricityBalanceHouseholds_kW[i] * newFlexProfileSetpointArrayHouseholds_fr[i];
                }
                double[] newFlexProfileSetpointArrayServices_fr = solveWaterFill(
                        baseElectricityBalanceForServices_kW,
                        originalFlexprofileNettoElectricityBalanceServices_kW,
                        originalFlexprofileNettoHeatBalanceServices_kW,
                        numberOfTimeSteps
                );

                double maxFractionChange_fr = 0.0;
                for (int i = 0; i < numberOfTimeSteps; i++) {
                    maxFractionChange_fr = max(
                            maxFractionChange_fr,
                            abs(newFlexProfileSetpointArrayHouseholds_fr[i] - flexProfileSetpointArrayHouseholds_fr[i])
                    );
                    maxFractionChange_fr = max(
                            maxFractionChange_fr,
                            abs(newFlexProfileSetpointArrayServices_fr[i] - flexProfileSetpointArrayServices_fr[i])
                    );
                }
                flexProfileSetpointArrayHouseholds_fr = newFlexProfileSetpointArrayHouseholds_fr;
                flexProfileSetpointArrayServices_fr = newFlexProfileSetpointArrayServices_fr;
                if (maxFractionChange_fr < convergenceTolerance_fr) {
                    break;
                }
            }

            for (int i = 0; i < numberOfTimeSteps; i++) {
                nettoBalanceForecastElectricity_kW[i] += originalFlexprofileNettoElectricityBalanceHouseholds_kW[i] * flexProfileSetpointArrayHouseholds_fr[i] + originalFlexprofileNettoElectricityBalanceServices_kW[i] * flexProfileSetpointArrayServices_fr[i];
            }

            this.flexProfileSetpointArrayMap_fr = new HashMap<>();
            this.flexProfileSetpointArrayMap_fr.put(
                    flexibleHeatProfileHouseholds,
                    flexProfileSetpointArrayHouseholds_fr
            );
            this.flexProfileSetpointArrayMap_fr.put(flexibleHeatProfileServices, flexProfileSetpointArrayServices_fr);
        }

        this.chargerSetpointArrayMap_kW = new HashMap<>();
        ChargePoint chargePoint = GC.getChargePoint();
        double timeStep_h = timeParameters.getTimeStep_h();
        double horizonStart_h = timeVariables.getTime_h();
        double horizonEnd_h = horizonStart_h + forecastingDuration_h;

        for (I_ChargingRequest chargingRequest : GC.electricVehicles) {
            double[] chargingSetpointArray_kW = new double[numberOfTimeSteps];

            double maxChargePower_kW = chargePoint.getMaximumChargingCapacity_kW(chargingRequest);
            double storageCapacity_kWh = chargingRequest.getStorageCapacity_kWh();

            boolean v2gAllowed = chargingRequest.getV2GCapable() && chargePoint.getV2GCapable();
            double energyConsumption_kWhpkm = 0.0;
            List<EAElectricVehicle.ElectricVehicleTrip> tripsInHorizon = new ArrayList<>();

            double windowStart_h = horizonStart_h;
            double socEnteringWindow_kWh = chargingRequest.getCurrentStateOfCharge_kWh();
            int firstUpcomingTripIndex = 0;

            if (chargingRequest instanceof EAElectricVehicle ev && ev.getTripTracker() != null) {
                ActivityTrackerTrips tracker = ev.getTripTracker();
                v2gAllowed = v2gAllowed && this.v2gActive;
                energyConsumption_kWhpkm = ev.getEnergyConsumption_kWhpkm();
                List<ActivityTrackerTrips.TripRecord> tripsActiveInHorizon = tracker.getTripsActiveBetween_h(horizonStart_h, horizonEnd_h);
                if (!tripsActiveInHorizon.isEmpty()) {
                    tripsInHorizon = ev.getElectricVehicleTripsStartingBetween(tripsActiveInHorizon.get(0).startTime_h(), horizonEnd_h);
                }

                if (!tripsInHorizon.isEmpty()) {
                    EAElectricVehicle.ElectricVehicleTrip first = tripsInHorizon.get(0);
                    double firstStart_h = first.startTime_h();
                    double firstEnd_h = first.endTime_h();

                    if (firstStart_h <= horizonStart_h && firstEnd_h > horizonStart_h) {
                        windowStart_h = firstEnd_h;
                        socEnteringWindow_kWh = socEnteringWindow_kWh - energyConsumption_kWhpkm * first.drivenDistance_km();
                        firstUpcomingTripIndex = 1;
                    }
                }
            }

            List<EAElectricVehicle.ElectricVehicleTrip> upcomingTrips = tripsInHorizon.subList(firstUpcomingTripIndex, tripsInHorizon.size());

            if (upcomingTrips.isEmpty()) {
                if (windowStart_h < horizonEnd_h) {
                    double demand_kWh = chargingRequest.getRemainingChargeDemand_kWh();
                    int[] window = eligibleSteps(
                            windowStart_h,
                            horizonEnd_h,
                            horizonStart_h,
                            timeStep_h,
                            numberOfTimeSteps
                    );
                    double[] windowSetpoints_kW = solveChargingValleyFill(
                            nettoBalanceForecastElectricity_kW,
                            maxChargePower_kW,
                            demand_kWh,
                            socEnteringWindow_kWh,
                            storageCapacity_kWh,
                            v2gAllowed,
                            timeStep_h,
                            window[0],
                            window[1],
                            numberOfTimeSteps
                    );
                    accumulate(
                            chargingSetpointArray_kW,
                            nettoBalanceForecastElectricity_kW,
                            windowSetpoints_kW,
                            numberOfTimeSteps
                    );
                }
            } else {
                double[] departureNeed_kWh = new double[upcomingTrips.size()];
                for (int k = upcomingTrips.size() - 1; k >= 0; k--) {
                    EAElectricVehicle.ElectricVehicleTrip trip = upcomingTrips.get(k);
                    double need_kWh = trip.energyNeedAtDeparture_kWh();
                    if (k + 1 < upcomingTrips.size()) {
                        int[] nextWindow = eligibleSteps(trip.endTime_h(), upcomingTrips.get(k + 1).startTime_h(), horizonStart_h, timeStep_h, numberOfTimeSteps);
                        double chargeableBeforeNextTrip_kWh = (nextWindow[1] - nextWindow[0]) * maxChargePower_kW * timeStep_h;
                        need_kWh = max(need_kWh, energyConsumption_kWhpkm * trip.drivenDistance_km() + max(0.0, departureNeed_kWh[k + 1] - chargeableBeforeNextTrip_kWh));
                    }
                    departureNeed_kWh[k] = min(need_kWh, storageCapacity_kWh);
                }

                for (int k = 0; k < upcomingTrips.size(); k++) {
                    EAElectricVehicle.ElectricVehicleTrip trip = upcomingTrips.get(k);
                    if (windowStart_h >= horizonEnd_h) {
                        break;
                    }

                    double leaveTime_h = trip.startTime_h();
                    if (leaveTime_h <= windowStart_h) {
                        continue;
                    }

                    double tripEnergy_kWh = energyConsumption_kWhpkm * trip.drivenDistance_km();
                    double demand_kWh = max(0.0, departureNeed_kWh[k] - socEnteringWindow_kWh);

                    int[] window = eligibleSteps(
                            windowStart_h,
                            leaveTime_h,
                            horizonStart_h,
                            timeStep_h,
                            numberOfTimeSteps
                    );
                    double[] windowSetpoints_kW = solveChargingValleyFill(
                            nettoBalanceForecastElectricity_kW,
                            maxChargePower_kW,
                            demand_kWh,
                            socEnteringWindow_kWh,
                            storageCapacity_kWh,
                            v2gAllowed,
                            timeStep_h,
                            window[0],
                            window[1],
                            numberOfTimeSteps
                    );

                    double delivered_kWh = 0.0;
                    for (int i = window[0]; i < window[1]; i++) {
                        delivered_kWh += windowSetpoints_kW[i] * timeStep_h;
                    }

                    accumulate(
                            chargingSetpointArray_kW,
                            nettoBalanceForecastElectricity_kW,
                            windowSetpoints_kW,
                            numberOfTimeSteps
                    );

                    socEnteringWindow_kWh = min(storageCapacity_kWh, socEnteringWindow_kWh + delivered_kWh) - tripEnergy_kWh;

                    windowStart_h = trip.endTime_h();
                }
            }

            chargerSetpointArrayMap_kW.put(chargingRequest, chargingSetpointArray_kW);
        }

        if (GC.batteryAsset != null && GC.batteryAsset.getStorageCapacity_kWh() > 0 && GC.batteryAsset instanceof EAStorageElectric battery) {
            double maxChargePower_kW = battery.getMaximumChargePower_kW();
            double maxDischargePower_kW = battery.getMaximumDischargePower_kW();
            double socStart_kWh = battery.getCurrentStateOfCharge_fr() * battery.getStorageCapacity_kWh();
            double storageCapacity_kWh = battery.getStorageCapacity_kWh();
            double etaCharge_r = battery.getChargingEfficiency_r();
            double etaDischarge_r = battery.getDischargingEfficiency_r();

            this.batteryProfileSetpointArray_kW = solveBatteryPeakShave(
                    nettoBalanceForecastElectricity_kW,
                    maxChargePower_kW,
                    maxDischargePower_kW,
                    socStart_kWh,
                    storageCapacity_kWh,
                    etaCharge_r,
                    etaDischarge_r,
                    timeStep_h,
                    numberOfTimeSteps
            );

            for (int i = 0; i < numberOfTimeSteps; i++) {
                nettoBalanceForecastElectricity_kW[i] += batteryProfileSetpointArray_kW[i];
            }
        }

        this.currentSetpointArrayIndex = 0;
        this.hasSetpointPlan = true;
    }

    private EAFlexProfile flexibleHeatProfile(OL_Sectors sector) {
        I_ProfileAsset heatDemandProfile = ((HeatingManagementNeighborhood) this.getExternalAssetManagement(
                I_HeatingManagement.class)).getHeatDemandProfile(
                sector,
                OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP
        );
        if (!(heatDemandProfile instanceof EAFlexProfile flexibleHeatProfile)) {
            throw new RuntimeException("EnergyManagementNeighborhoodLocalBalanceInternal active at GC " + GC.gridConnectionID + " but the " + sector + " heatpump heat demand profile is not an EAFlexProfile!");
        }
        return flexibleHeatProfile;
    }

    private double[] solveWaterFill(double[] base, double[] flexElec, double[] heat, int n) {
        final double L = 1.0 - this.maximumFlexProfileShift_fr;
        final double U = 1.0 + this.maximumFlexProfileShift_fr;
        double[] f = new double[n];

        double totalHeatTarget = 0.0;
        for (int i = 0; i < n; i++) {
            totalHeatTarget += heat[i];
        }

        double wLow = Double.POSITIVE_INFINITY, wHigh = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < n; i++) {
            if (flexElec[i] == 0.0) {
                continue;
            }
            double tA = base[i] + flexElec[i] * L;
            double tB = base[i] + flexElec[i] * U;
            wLow = min(wLow, min(tA, tB));
            wHigh = max(wHigh, max(tA, tB));
        }

        double level = 1.0;
        if (wLow <= wHigh) {
            double lo = wLow, hi = wHigh;
            for (int iter = 0; iter < 200 && (hi - lo) > 1e-9; iter++) {
                double mid = 0.5 * (lo + hi);
                double heatSum = 0.0;
                for (int i = 0; i < n; i++) {
                    if (flexElec[i] == 0.0) {
                        continue;
                    }
                    double ff = (mid - base[i]) / flexElec[i];
                    ff = max(L, min(U, ff));
                    heatSum += heat[i] * ff;
                }
                if (heatSum >= totalHeatTarget) {
                    hi = mid;
                } else {
                    lo = mid;
                }
            }
            level = 0.5 * (lo + hi);
        }

        for (int i = 0; i < n; i++) {
            if (flexElec[i] == 0.0) {
                f[i] = 1.0;
                continue;
            }
            double ff = (level - base[i]) / flexElec[i];
            f[i] = max(L, min(U, ff));
        }
        return f;
    }

    private double[] solveChargingValleyFill(
            double[] residualBalance_kW,
            double maxChargePower_kW,
            double energyDemand_kWh,
            double socEnteringWindow_kWh,
            double storageCapacity_kWh,
            boolean v2gAllowed,
            double timeStep_h,
            int firstEligibleStep,
            int lastEligibleStep,
            int numberOfTimeSteps
    ) {
        double[] chargingSetpointArray_kW = new double[numberOfTimeSteps];

        if (maxChargePower_kW <= 0.0 || lastEligibleStep <= firstEligibleStep || energyDemand_kWh <= 0.0 && !v2gAllowed) {
            return chargingSetpointArray_kW;
        }

        final double lowerPowerBound_kW = v2gAllowed ? -maxChargePower_kW : 0.0;
        final double upperPowerBound_kW = maxChargePower_kW;

        double waterLevelLow_kW = Double.POSITIVE_INFINITY, waterLevelHigh_kW = Double.NEGATIVE_INFINITY;
        for (int i = firstEligibleStep; i < lastEligibleStep; i++) {
            waterLevelLow_kW = min(waterLevelLow_kW, residualBalance_kW[i] + lowerPowerBound_kW);
            waterLevelHigh_kW = max(waterLevelHigh_kW, residualBalance_kW[i] + upperPowerBound_kW);
        }

        double lo = waterLevelLow_kW, hi = waterLevelHigh_kW;
        for (int iter = 0; iter < 200 && (hi - lo) > 1e-9; iter++) {
            double mid = 0.5 * (lo + hi);
            double netEnergy_kWh = 0.0;
            for (int i = firstEligibleStep; i < lastEligibleStep; i++) {
                double power_kW = max(lowerPowerBound_kW, min(upperPowerBound_kW, mid - residualBalance_kW[i]));
                netEnergy_kWh += power_kW * timeStep_h;
            }
            if (netEnergy_kWh >= energyDemand_kWh) {
                hi = mid;
            } else {
                lo = mid;
            }
        }
        double waterLevel_kW = 0.5 * (lo + hi);

        for (int i = firstEligibleStep; i < lastEligibleStep; i++) {
            chargingSetpointArray_kW[i] = max(
                    lowerPowerBound_kW,
                    min(upperPowerBound_kW, waterLevel_kW - residualBalance_kW[i])
            );
        }

        if (!v2gAllowed) {
            return chargingSetpointArray_kW;
        }

        double soc_kWh = socEnteringWindow_kWh;
        for (int i = firstEligibleStep; i < lastEligibleStep; i++) {
            double newSOC_kWh = soc_kWh + chargingSetpointArray_kW[i] * timeStep_h;
            if (newSOC_kWh > storageCapacity_kWh) {
                chargingSetpointArray_kW[i] = (storageCapacity_kWh - soc_kWh) / timeStep_h;
                newSOC_kWh = storageCapacity_kWh;
            } else if (newSOC_kWh < 0.0) {
                chargingSetpointArray_kW[i] = (0.0 - soc_kWh) / timeStep_h;
                newSOC_kWh = 0.0;
            }
            soc_kWh = newSOC_kWh;
        }

        double deliveredEnergy_kWh = 0.0;
        for (int i = firstEligibleStep; i < lastEligibleStep; i++) {
            deliveredEnergy_kWh += chargingSetpointArray_kW[i] * timeStep_h;
        }
        double shortfall_kWh = energyDemand_kWh - deliveredEnergy_kWh;
        if (shortfall_kWh > 1e-9) {
            Integer[] order = new Integer[lastEligibleStep - firstEligibleStep];
            for (int k = 0; k < order.length; k++) {
                order[k] = firstEligibleStep + k;
            }
            Arrays.sort(order, (a, b) -> Double.compare(residualBalance_kW[a], residualBalance_kW[b]));
            for (int oi = 0; oi < order.length && shortfall_kWh > 1e-9; oi++) {
                int i = order[oi];
                double powerHeadroom_kW = upperPowerBound_kW - chargingSetpointArray_kW[i];
                if (powerHeadroom_kW <= 0.0) {
                    continue;
                }
                double socAtStep_kWh = socEnteringWindow_kWh;
                for (int k = firstEligibleStep; k <= i; k++) {
                    socAtStep_kWh += chargingSetpointArray_kW[k] * timeStep_h;
                }
                double socRoom_kWh = storageCapacity_kWh - socAtStep_kWh;
                if (socRoom_kWh <= 0.0) {
                    continue;
                }
                double addEnergy_kWh = min(shortfall_kWh, min(powerHeadroom_kW * timeStep_h, socRoom_kWh));
                chargingSetpointArray_kW[i] += addEnergy_kWh / timeStep_h;
                shortfall_kWh -= addEnergy_kWh;
            }
        }
        return chargingSetpointArray_kW;
    }


    private int[] eligibleSteps(
            double windowStart_h,
            double windowEnd_h,
            double t0_h,
            double timeStep_h,
            int numberOfTimeSteps
    ) {
        int firstStep = numberOfTimeSteps;
        for (int i = 0; i < numberOfTimeSteps; i++) {
            if (t0_h + i * timeStep_h >= windowStart_h - 1e-9) {
                firstStep = i;
                break;
            }
        }
        int lastStep = 0;
        for (int i = 0; i < numberOfTimeSteps; i++) {
            if (t0_h + (i + 1) * timeStep_h <= windowEnd_h + 1e-9) {
                lastStep = i + 1;
            } else {
                break;
            }
        }
        return new int[]{firstStep, max(firstStep, lastStep)};
    }

    private void accumulate(double[] evArray_kW, double[] runningBalance_kW, double[] windowSetpoints_kW, int n) {
        for (int i = 0; i < n; i++) {
            evArray_kW[i] += windowSetpoints_kW[i];
            runningBalance_kW[i] += windowSetpoints_kW[i];
        }
    }

    private double[] solveBatteryPeakShave(
            double[] residualBalance_kW,
            double maxChargePower_kW,
            double maxDischargePower_kW,
            double socStart_kWh,
            double storageCapacity_kWh,
            double etaCharge_r,
            double etaDischarge_r,
            double timeStep_h,
            int numberOfTimeSteps
    ) {
        double[] batterySetpointArray_kW = new double[numberOfTimeSteps];
        if (maxChargePower_kW <= 0.0 && maxDischargePower_kW <= 0.0) {
            return batterySetpointArray_kW;
        }

        double low_kW = Double.POSITIVE_INFINITY, high_kW = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < numberOfTimeSteps; i++) {
            low_kW = min(low_kW, residualBalance_kW[i]);
            high_kW = max(high_kW, residualBalance_kW[i]);
        }
        if (low_kW >= high_kW) {
            return batterySetpointArray_kW;
        }

        double lo = low_kW, hi = high_kW;
        double[] best = batterySetpointArray_kW;
        for (int iter = 0; iter < 200 && (hi - lo) > 1e-9; iter++) {
            double W = 0.5 * (lo + hi);
            double[] trial = new double[numberOfTimeSteps];
            double soc_kWh = socStart_kWh;
            boolean hitCeiling = false, hitFloor = false;

            for (int i = 0; i < numberOfTimeSteps; i++) {
                double desired_kW = W - residualBalance_kW[i];
                double grid_kW;
                double deltaSOC_kWh;
                if (desired_kW >= 0.0) {
                    grid_kW = min(desired_kW, maxChargePower_kW);
                    deltaSOC_kWh = etaCharge_r * grid_kW * timeStep_h;
                    double room_kWh = storageCapacity_kWh - soc_kWh;
                    if (deltaSOC_kWh > room_kWh) {
                        deltaSOC_kWh = room_kWh;
                        grid_kW = (room_kWh / timeStep_h) / etaCharge_r;
                        hitCeiling = true;
                    }
                } else {
                    grid_kW = max(desired_kW, -maxDischargePower_kW);
                    deltaSOC_kWh = grid_kW / etaDischarge_r * timeStep_h;
                    double avail_kWh = soc_kWh;
                    if (-deltaSOC_kWh > avail_kWh) {
                        deltaSOC_kWh = -avail_kWh;
                        grid_kW = (-avail_kWh / timeStep_h) * etaDischarge_r;
                        hitFloor = true;
                    }
                }
                trial[i] = grid_kW;
                soc_kWh += deltaSOC_kWh;
            }

            best = trial;
            if (hitFloor && !hitCeiling) {
                lo = W;
            } else if (hitCeiling && !hitFloor) {
                hi = W;
            } else {
                lo = W - (W - lo) * 0.5;
                hi = W + (hi - W) * 0.5;
            }
        }
        return best;
    }

    public void setV2GActive(boolean activateV2G) {
        this.v2gActive = activateV2G;
        this.GC.electricVehicles.forEach(ev -> ev.setV2GActive(activateV2G));
        this.GC.chargingSessions.forEach(cs -> cs.setV2GActive(activateV2G));
    }

    public boolean getV2GActive() {
        return this.v2gActive;
    }

    public void setMaximumFlexProfileShift_fr(double maxFlexProfileShift_fr) {
        if (maxFlexProfileShift_fr < 0) {
            throw new RuntimeException(
                    "Trying to set the max flex profile shift of EnergyManagementNeighborhoodLocalBalanceInternal to a negative value, not allowed!");
        }
        this.maximumFlexProfileShift_fr = maxFlexProfileShift_fr;
    }

    public OL_GridConnectionHeatingType getCurrentHeatingType() {
        if (this.getExternalAssetManagement(I_HeatingManagement.class) != null) {
            return this.getExternalAssetManagement(I_HeatingManagement.class).getCurrentHeatingType();
        } else {
            return OL_GridConnectionHeatingType.NONE;
        }
    }

    public OL_ChargingAttitude getCurrentChargingType() {
        if (this.getExternalAssetManagement(I_ChargingManagement.class) != null) {
            return this.getExternalAssetManagement(I_ChargingManagement.class).getCurrentChargingType();
        } else {
            return OL_ChargingAttitude.NONE;
        }
    }

    public List<Class<? extends I_AssetManagement>> getInternalAssetManagements() {
        return this.internalAssetManagements;
    }

    public List<Class<? extends I_AssetManagement>> getSupportedExternalAssetManagements() {
        return this.supportedExternalAssetManagements;
    }

    public Map<Class<? extends I_AssetManagement>, I_AssetManagement> getActiveExternalAssetManagements() {
        return this.activeExternalAssetManagements;
    }

    public void checkConfigurationEnergyManagementSpecific(List<EAFlex> flexAssetsGCList) {
    }

    public void setChecked(boolean isChecked) {
        this.isChecked = isChecked;
    }

    public void storeStatesAndReset() {
        this.currentSetpointArrayIndexStored = this.currentSetpointArrayIndex;
        this.hasSetpointPlanStored = this.hasSetpointPlan;
        this.flexProfileSetpointArrayMapStored_fr = this.flexProfileSetpointArrayMap_fr;
        this.chargerSetpointArrayMapStored_kW = this.chargerSetpointArrayMap_kW;
        this.batteryProfileSetpointArrayStored_kW = this.batteryProfileSetpointArray_kW;
        this.hasSetpointPlan = false;
        activeExternalAssetManagements.values().forEach(subManagement -> subManagement.storeStatesAndReset());
    }

    public void restoreStates() {
        this.currentSetpointArrayIndex = this.currentSetpointArrayIndexStored;
        this.hasSetpointPlan = this.hasSetpointPlanStored;
        this.flexProfileSetpointArrayMap_fr = this.flexProfileSetpointArrayMapStored_fr;
        this.chargerSetpointArrayMap_kW = this.chargerSetpointArrayMapStored_kW;
        this.batteryProfileSetpointArray_kW = this.batteryProfileSetpointArrayStored_kW;
        activeExternalAssetManagements.values().forEach(subManagement -> subManagement.restoreStates());
    }

    @Override
    public String toString() {
        String outputString = "EnergyManagementNeighborhoodLocalBalanceInternal: \n" + "Active internal managements: \n";
        for (Class<? extends I_AssetManagement> internalAssetManagement : this.internalAssetManagements) {
            outputString += "-" + internalAssetManagement + "\n";
        }
        outputString += "\n" + "Active external managements: \n";
        for (I_AssetManagement activeExternalAssetManagement : this.activeExternalAssetManagements.values()) {
            outputString += "-" + activeExternalAssetManagement.toString() + "\n";
        }
        return outputString;
    }
}
