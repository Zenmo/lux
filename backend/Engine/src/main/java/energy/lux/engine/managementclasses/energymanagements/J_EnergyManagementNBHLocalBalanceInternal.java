package energy.lux.engine.managementclasses.energymanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.J_ProfilePointer;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.I_AssetManagement;
import energy.lux.engine.managementclasses.assetmanagements.backupgeneratormanagements.I_BackupGeneratorManagement;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.I_BatteryManagement;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargingManagement;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargingRequest;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.J_ChargePoint;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.I_CurtailManagement;
import energy.lux.engine.managementclasses.assetmanagements.flexprofilemanagements.I_FlexProfileManagement;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.I_HeatingManagement;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementNeighborhood;
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.LUXMath;

import java.util.*;

public class J_EnergyManagementNBHLocalBalanceInternal implements I_EnergyManagement {
    private GridConnection GC;
    private J_TimeParameters timeParameters;
    List<Class<? extends I_AssetManagement>> internalAssetManagements = new ArrayList<>(Arrays.asList(
            I_ChargingManagement.class,
            I_BatteryManagement.class,
            I_FlexProfileManagement.class
    ));
    List<Class<? extends I_AssetManagement>> supportedExternalAssetManagements = new ArrayList<>(Arrays.asList(
            J_HeatingManagementNeighborhood.class,
            I_BackupGeneratorManagement.class,
            I_CurtailManagement.class
    ));
    Map<Class<? extends I_AssetManagement>, I_AssetManagement> activeExternalAssetManagements = new HashMap();
    boolean isChecked = false;
    private int currentSetpointArrayIndex;
    private boolean hasSetpointPlan = false;
    private double forecastingDuration_h = 24;

    //Flex profile
    private Map<J_EAFlexProfile, double[]> flexProfileSetpointArrayMap_fr;
    private double maxFlexProfileShift_fr = 0.3;

    //Charging management
    private Map<I_ChargingRequest, double[]> chargerSetpointArrayMap_kW;
    private boolean V2GActive = false;

    //Battery management
    private double[] batteryProfileSetpointArray_kW;

    //Stored states
    private int currentSetpointArrayIndexStored;
    private boolean hasSetpointPlanStored;
    private Map<J_EAFlexProfile, double[]> flexProfileSetpointArrayMapStored_fr;
    private Map<I_ChargingRequest, double[]> chargerSetpointArrayMapStored_kW;
    private double[] batteryProfileSetpointArrayStored_kW;

    public J_EnergyManagementNBHLocalBalanceInternal() {
    }

    public J_EnergyManagementNBHLocalBalanceInternal(GridConnection GC, J_TimeParameters timeParameters) {
        this.GC = GC;
        this.timeParameters = timeParameters;
    }

    public void manageFlexAssets(J_TimeVariables timeVariables) {
        if (!isChecked) {
            this.checkConfiguration(GC.c_flexAssets);
        }
        if (!hasSetpointPlan || timeVariables.getT_h() % forecastingDuration_h == 0) {
            createNewFlexAssetsSetpointArrays(timeVariables);
        }

        if (this.getExternalAssetManagement(I_HeatingManagement.class) != null) {
            J_EAFlexProfile flexibleHeatProfileHouseholds = flexibleHeatProfile(OL_Sectors.HOUSEHOLDS);
            J_EAFlexProfile flexibleHeatProfileServices = flexibleHeatProfile(OL_Sectors.SERVICES);

            GC.f_updateFlexAssetFlows(
                    flexibleHeatProfileHouseholds,
                    flexProfileSetpointArrayMap_fr.get(flexibleHeatProfileHouseholds)[currentSetpointArrayIndex],
                    timeVariables
            );
            GC.f_updateFlexAssetFlows(
                    flexibleHeatProfileServices,
                    flexProfileSetpointArrayMap_fr.get(flexibleHeatProfileServices)[currentSetpointArrayIndex],
                    timeVariables
            );

            this.getExternalAssetManagement(I_HeatingManagement.class).manageHeating(timeVariables);
        }

        J_ChargePoint chargePoint = GC.f_getChargePoint();
        for (I_ChargingRequest chargingRequest : chargePoint.getCurrentActiveChargingRequests()) {
            chargePoint.charge(
                    chargingRequest,
                    chargerSetpointArrayMap_kW.get(chargingRequest)[currentSetpointArrayIndex],
                    timeVariables,
                    GC
            );
        }

        if (GC.p_batteryAsset != null && GC.p_batteryAsset.getStorageCapacity_kWh() > 0) {
            GC.f_updateFlexAssetFlows(
                    GC.p_batteryAsset,
                    batteryProfileSetpointArray_kW[currentSetpointArrayIndex] / GC.p_batteryAsset.getCapacityElectric_kW(),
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

    private void createNewFlexAssetsSetpointArrays(J_TimeVariables timeVariables) {
        int numberOfTimeSteps = roundToInt(forecastingDuration_h / timeParameters.getTimeStep_h());

        double[] nettoBalanceForecastElectricity_kW = GC.f_getFixedAssetForecast(
                timeVariables.getT_h(),
                timeVariables.getT_h() + forecastingDuration_h,
                OL_EnergyCarriers.ELECTRICITY,
                timeParameters
        );

        if (GC.f_getHeatingManagement() != null) {
            J_HeatingManagementNeighborhood heatingManagementNBH = (J_HeatingManagementNeighborhood) GC.f_getHeatingManagement();

            J_EAFlexProfile flexibleHeatProfileHouseholds = flexibleHeatProfile(OL_Sectors.HOUSEHOLDS);
            J_EAFlexProfile flexibleHeatProfileServices = flexibleHeatProfile(OL_Sectors.SERVICES);

            double[] originalFlexprofileNettoHeatBalanceHouseholds_kW = flexibleHeatProfileHouseholds.getForecast_kW(
                    timeVariables.getT_h(),
                    timeVariables.getT_h() + forecastingDuration_h
            );
            double[] originalFlexprofileNettoHeatBalanceServices_kW = flexibleHeatProfileServices.getForecast_kW(
                    timeVariables.getT_h(),
                    timeVariables.getT_h() + forecastingDuration_h
            );

            J_EAConversionHeatPump heatPump = (J_EAConversionHeatPump) findFirst(
                    GC.c_heatingAssets,
                    asset -> asset instanceof J_EAConversionHeatPump
            );
            if (heatPump == null) {
                throw new RuntimeException("J_EnergyManagementNBHLocalBalanceInternal active at GC " + GC.p_gridConnectionID + " with heat flex but without a heatpump being present!");
            }
            double[] invCOP = new double[numberOfTimeSteps];
            J_ProfilePointer ambientTemperatures = GC.energyModel.pp_ambientTemperature_degC;
            for (int i = 0; i < numberOfTimeSteps; i++) {
                invCOP[i] = 1.0 / heatPump.calculateCOP(
                        heatPump.getOutputTemperature_degC(),
                        ambientTemperatures.getValue(timeVariables.getT_h() + i * timeParameters.getTimeStep_h())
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
        J_ChargePoint chargePoint = GC.f_getChargePoint();
        double timeStep_h = timeParameters.getTimeStep_h();
        double horizonStart_h = timeVariables.getT_h();
        double horizonEnd_h = horizonStart_h + forecastingDuration_h;

        for (I_ChargingRequest chargingRequest : GC.c_electricVehicles) {
            double[] chargingSetpointArray_kW = new double[numberOfTimeSteps];

            double maxChargePower_kW = chargePoint.getMaxChargingCapacity_kW(chargingRequest);
            double storageCapacity_kWh = chargingRequest.getStorageCapacity_kWh();

            boolean v2gAllowed = chargingRequest.getV2GCapable() && chargePoint.getV2GCapable();
            double energyConsumption_kWhpkm = 0.0;
            double distanceScaling_fr = 1.0;
            List<J_ActivityTrackerTrips.TripRecord> tripsInHorizon = new ArrayList<>();

            double windowStart_h = horizonStart_h;
            double socEnteringWindow_kWh = chargingRequest.getCurrentSOC_kWh();
            int firstUpcomingTripIndex = 0;

            if (chargingRequest instanceof J_EAEV ev && ev.getTripTracker() != null) {
                J_ActivityTrackerTrips tracker = ev.getTripTracker();
                v2gAllowed = v2gAllowed && this.V2GActive;
                energyConsumption_kWhpkm = ev.getEnergyConsumption_kWhpkm();
                distanceScaling_fr = tracker.getDistanceScaling_fr();
                tripsInHorizon = tracker.getTripsActiveBetween_h(horizonStart_h, horizonEnd_h);

                if (!tripsInHorizon.isEmpty()) {
                    J_ActivityTrackerTrips.TripRecord first = tripsInHorizon.get(0);
                    double firstStart_h = toAbsoluteTime_h(first.startTime_h(), horizonStart_h);
                    if (firstStart_h > horizonStart_h) {
                        firstStart_h -= 168.0;
                    }

                    double firstDuration_h = first.endTime_h() - first.startTime_h();
                    if (firstDuration_h < 0) {
                        firstDuration_h += 168.0;
                    }
                    double firstEnd_h = firstStart_h + firstDuration_h;

                    if (firstStart_h <= horizonStart_h && firstEnd_h > horizonStart_h) {
                        windowStart_h = firstEnd_h;
                        socEnteringWindow_kWh = max(
                                0.0,
                                socEnteringWindow_kWh - energyConsumption_kWhpkm * distanceScaling_fr * first.distance_km()
                        );
                        firstUpcomingTripIndex = 1;
                    }
                }
            }

            List<J_ActivityTrackerTrips.TripRecord> upcomingTrips = tripsInHorizon.subList(
                    firstUpcomingTripIndex,
                    tripsInHorizon.size()
            );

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
                for (J_ActivityTrackerTrips.TripRecord trip : upcomingTrips) {
                    if (windowStart_h >= horizonEnd_h) {
                        break;
                    }

                    double leaveTime_h = toAbsoluteTime_h(trip.startTime_h(), horizonStart_h);
                    if (leaveTime_h <= windowStart_h) {
                        continue;
                    }

                    double tripEnergy_kWh = energyConsumption_kWhpkm * distanceScaling_fr * trip.distance_km();
                    double demand_kWh = max(0.0, tripEnergy_kWh - socEnteringWindow_kWh);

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

                    socEnteringWindow_kWh = max(
                            0.0,
                            min(
                                    storageCapacity_kWh,
                                    socEnteringWindow_kWh + delivered_kWh
                            ) - tripEnergy_kWh
                    );

                    double tripDuration_h = trip.endTime_h() - trip.startTime_h();
                    if (tripDuration_h < 0) {
                        tripDuration_h += 168.0;
                    }
                    windowStart_h = leaveTime_h + tripDuration_h;
                }
            }

            chargerSetpointArrayMap_kW.put(chargingRequest, chargingSetpointArray_kW);
        }

        if (GC.p_batteryAsset != null && GC.p_batteryAsset.getStorageCapacity_kWh() > 0 && GC.p_batteryAsset instanceof J_EAStorageElectric battery) {
            double maxChargePower_kW = battery.getMaxChargePower_kW();
            double maxDischargePower_kW = battery.getMaxDischargePower_kW();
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

    private J_EAFlexProfile flexibleHeatProfile(OL_Sectors sector) {
        I_ProfileAsset heatDemandProfile = ((J_HeatingManagementNeighborhood) this.getExternalAssetManagement(
                I_HeatingManagement.class)).getHeatDemandProfile(
                sector,
                OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP
        );
        if (!(heatDemandProfile instanceof J_EAFlexProfile flexibleHeatProfile)) {
            throw new RuntimeException("J_EnergyManagementNBHLocalBalanceInternal active at GC " + GC.p_gridConnectionID + " but the " + sector + " heatpump heat demand profile is not a J_EAFlexProfile!");
        }
        return flexibleHeatProfile;
    }

    private double[] solveWaterFill(double[] base, double[] flexElec, double[] heat, int n) {
        final double L = 1.0 - this.maxFlexProfileShift_fr;
        final double U = 1.0 + this.maxFlexProfileShift_fr;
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

    private double toAbsoluteTime_h(double weekClockTime_h, double referenceTime_h) {
        double timeSinceWeekStart_h = (referenceTime_h + (timeParameters.getDayOfWeek1jan() - 1) * 24.0) % (7 * 24);
        double weekStartOffset_h = referenceTime_h - timeSinceWeekStart_h;
        double absolute_h = weekClockTime_h + weekStartOffset_h;
        while (absolute_h < referenceTime_h) {
            absolute_h += 168.0;
        }
        return absolute_h;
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
        this.V2GActive = activateV2G;
        this.GC.c_electricVehicles.forEach(ev -> ev.setV2GActive(activateV2G));
        this.GC.c_chargingSessions.forEach(cs -> cs.setV2GActive(activateV2G));
    }

    public boolean getV2GActive() {
        return this.V2GActive;
    }

    public void setMaxFlexProfileShift_fr(double maxFlexProfileShift_fr) {
        if (maxFlexProfileShift_fr < 0) {
            throw new RuntimeException(
                    "Trying to set the max flex profile shift of J_EnergyManagementNBHLocalBalanceInternal to a negative value, not allowed!");
        }
        this.maxFlexProfileShift_fr = maxFlexProfileShift_fr;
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

    public void checkConfigurationEMSSpecific(List<J_EAFlex> flexAssetsGCList) {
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
        String outputString = "J_EnergyManagementNBHLocalBalanceInternal: \n" + "Active internal managements: \n";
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
