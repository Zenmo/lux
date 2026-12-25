package energy.lux.engine.managementclasses.assetmanagements.flexprofilemanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.HeatingManagementNeighborhood;
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.LUXMath;

import java.util.*;

public class FlexProfileManagementHeatprofileNeighborhood implements I_FlexProfileManagement {
    private GridConnection gc;
    private TimeParameters timeParameters;
    private double[] flexProfileSetpointArrayHouseholds_fr;
    private double[] flexProfileSetpointArrayServices_fr;
    private int currentFlexProfileSetpointArrayIndex;
    private boolean hasSetpointPlan = false;
    private double forecastingDuration_h = 24;
    private double maximumFlexProfileShift_fr = 0.3;

    //Stored states
    private double[] flexProfileSetpointArrayHouseholdsStored_fr;
    private double[] flexProfileSetpointArrayServicesStored_fr;
    private int currentFlexProfileSetpointArrayIndexStored;
    private boolean hasSetpointPlanStored;

    public FlexProfileManagementHeatprofileNeighborhood() {
    }

    public FlexProfileManagementHeatprofileNeighborhood(GridConnection gc, TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
        int numberOfTimeSteps = roundToInt(forecastingDuration_h / timeParameters.getTimeStep_h());
        this.flexProfileSetpointArrayHouseholds_fr = new double[numberOfTimeSteps];
        this.flexProfileSetpointArrayServices_fr = new double[numberOfTimeSteps];
        Arrays.fill(flexProfileSetpointArrayHouseholds_fr, 1.0);
        Arrays.fill(flexProfileSetpointArrayServices_fr, 1.0);
        this.currentFlexProfileSetpointArrayIndex = 0;
    }

    public void manageFlexProfiles(TimeVariables timeVariables) {
        if (!hasSetpointPlan || timeVariables.getTime_h() % forecastingDuration_h == 0) {
            createNewFlexProfileSetpointArray(timeVariables);
        }

        HeatingManagementNeighborhood heatingManagementNeighborhood = (HeatingManagementNeighborhood) gc.getHeatingManagement();
        EAFlexProfile flexibleHeatProfileHouseholds = flexibleHeatProfile(
                heatingManagementNeighborhood,
                OL_Sectors.HOUSEHOLDS
        );
        EAFlexProfile flexibleHeatProfileServices = flexibleHeatProfile(heatingManagementNeighborhood, OL_Sectors.SERVICES);

        gc.updateFlexAssetFlows(
                flexibleHeatProfileHouseholds,
                flexProfileSetpointArrayHouseholds_fr[currentFlexProfileSetpointArrayIndex],
                timeVariables
        );
        gc.updateFlexAssetFlows(
                flexibleHeatProfileServices,
                flexProfileSetpointArrayServices_fr[currentFlexProfileSetpointArrayIndex],
                timeVariables
        );
        currentFlexProfileSetpointArrayIndex++;
    }

    private void createNewFlexProfileSetpointArray(TimeVariables timeVariables) {
        int numberOfTimeSteps = roundToInt(forecastingDuration_h / timeParameters.getTimeStep_h());
        HeatingManagementNeighborhood heatingManagementNeighborhood = (HeatingManagementNeighborhood) gc.getHeatingManagement();

        double[] nettoBalanceForecastElectricity_kW = gc.getFixedAssetForecast(
                timeVariables.getTime_h(),
                timeVariables.getTime_h() + forecastingDuration_h,
                OL_EnergyCarriers.ELECTRICITY,
                timeParameters
        );

        EAFlexProfile flexibleHeatProfileHouseholds = flexibleHeatProfile(
                heatingManagementNeighborhood,
                OL_Sectors.HOUSEHOLDS
        );
        EAFlexProfile flexibleHeatProfileServices = flexibleHeatProfile(heatingManagementNeighborhood, OL_Sectors.SERVICES);

        double[] originalFlexprofileNettoHeatBalanceHouseholds_kW = flexibleHeatProfileHouseholds.getForecast_kW(
                timeVariables.getTime_h(),
                timeVariables.getTime_h() + forecastingDuration_h
        );
        double[] originalFlexprofileNettoHeatBalanceServices_kW = flexibleHeatProfileServices.getForecast_kW(
                timeVariables.getTime_h(),
                timeVariables.getTime_h() + forecastingDuration_h
        );

        EAConversionHeatPump heatPump = (EAConversionHeatPump) findFirst(
                gc.heatingAssets,
                asset -> asset instanceof EAConversionHeatPump
        );
        if (heatPump == null) {
            throw new RuntimeException("FlexProfileManagementHeatprofileNeighborhood active at GC " + gc.gridConnectionID + " without a heatpump being present!");
        }
        double[] inverseCoefficientOfPerformance = new double[numberOfTimeSteps];
        ProfilePointer ambientTemperatures = gc.energyModel.ambientTemperatureProfilePointer_degC;
        for (int i = 0; i < numberOfTimeSteps; i++) {
            inverseCoefficientOfPerformance[i] = 1.0 / heatPump.calculateCoefficientOfPerformance(
                    heatPump.getOutputTemperature_degC(),
                    ambientTemperatures.getValue(timeVariables.getTime_h() + i * timeParameters.getTimeStep_h())
            );
        }

        double[] originalFlexprofileNettoElectricityBalanceHouseholds_kW = LUXMath.multiplyArrays(
                originalFlexprofileNettoHeatBalanceHouseholds_kW,
                inverseCoefficientOfPerformance
        );
        double[] originalFlexprofileNettoElectricityBalanceServices_kW = LUXMath.multiplyArrays(
                originalFlexprofileNettoHeatBalanceServices_kW,
                inverseCoefficientOfPerformance
        );

        double[] flexProfileSetpointArrayHouseholds_fr = new double[numberOfTimeSteps];
        Arrays.fill(flexProfileSetpointArrayHouseholds_fr, 1.0);
        double[] flexProfileSetpointArrayServices_fr = new double[numberOfTimeSteps];
        Arrays.fill(flexProfileSetpointArrayServices_fr, 1.0);
        double[] baseElectricityBalanceForHouseholds_kW = new double[numberOfTimeSteps];
        double[] baseElectricityBalanceForServices_kW = new double[numberOfTimeSteps];

        final int maximumSweeps = 50;
        final double convergenceTolerance_fr = 1e-7;
        for (int sweep = 0; sweep < maximumSweeps; sweep++) {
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

            double maximumFractionChange_fr = 0.0;
            for (int i = 0; i < numberOfTimeSteps; i++) {
                maximumFractionChange_fr = max(
                        maximumFractionChange_fr,
                        abs(newFlexProfileSetpointArrayHouseholds_fr[i] - flexProfileSetpointArrayHouseholds_fr[i])
                );
                maximumFractionChange_fr = max(
                        maximumFractionChange_fr,
                        abs(newFlexProfileSetpointArrayServices_fr[i] - flexProfileSetpointArrayServices_fr[i])
                );
            }
            flexProfileSetpointArrayHouseholds_fr = newFlexProfileSetpointArrayHouseholds_fr;
            flexProfileSetpointArrayServices_fr = newFlexProfileSetpointArrayServices_fr;
            if (maximumFractionChange_fr < convergenceTolerance_fr) {
                break;
            }
        }

        this.currentFlexProfileSetpointArrayIndex = 0;
        this.hasSetpointPlan = true;
        this.flexProfileSetpointArrayHouseholds_fr = flexProfileSetpointArrayHouseholds_fr;
        this.flexProfileSetpointArrayServices_fr = flexProfileSetpointArrayServices_fr;
    }

    private EAFlexProfile flexibleHeatProfile(
            HeatingManagementNeighborhood heatingManagementNeighborhood,
            OL_Sectors sector
    ) {
        I_ProfileAsset heatDemandProfile = heatingManagementNeighborhood.getHeatDemandProfile(
                sector,
                OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP
        );
        if (!(heatDemandProfile instanceof EAFlexProfile flexibleHeatProfile)) {
            throw new RuntimeException("FlexProfileManagementHeatprofileNeighborhood active at GC " + gc.gridConnectionID + " but the " + sector + " heatpump heat demand profile is not an EAFlexProfile!");
        }
        return flexibleHeatProfile;
    }

    private double[] solveWaterFill(double[] base, double[] flexElectricity, double[] heat, int n) {
        final double L = 1.0 - maximumFlexProfileShift_fr;
        final double U = 1.0 + maximumFlexProfileShift_fr;
        double[] f = new double[n];

        double totalHeatTarget = 0.0;
        for (int i = 0; i < n; i++) {
            totalHeatTarget += heat[i];
        }

        double wLow = Double.POSITIVE_INFINITY, wHigh = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < n; i++) {
            if (flexElectricity[i] == 0.0) {
                continue;
            }
            double tA = base[i] + flexElectricity[i] * L;
            double tB = base[i] + flexElectricity[i] * U;
            wLow = min(wLow, min(tA, tB));
            wHigh = max(wHigh, max(tA, tB));
        }

        double level = 1.0;
        if (wLow <= wHigh) {
            double low = wLow, high = wHigh;
            for (int iteration = 0; iteration < 200 && (high - low) > 1e-9; iteration++) {
                double middle = 0.5 * (low + high);
                double heatSum = 0.0;
                for (int i = 0; i < n; i++) {
                    if (flexElectricity[i] == 0.0) {
                        continue;
                    }
                    double field = (middle - base[i]) / flexElectricity[i];
                    field = max(L, min(U, field));
                    heatSum += heat[i] * field;
                }
                if (heatSum >= totalHeatTarget) {
                    high = middle;
                } else {
                    low = middle;
                }
            }
            level = 0.5 * (low + high);
        }

        for (int i = 0; i < n; i++) {
            if (flexElectricity[i] == 0.0) {
                f[i] = 1.0;
                continue;
            }
            double field = (level - base[i]) / flexElectricity[i];
            f[i] = max(L, min(U, field));
        }
        return f;
    }

    public void setMaximumFlexProfileShift_fr(double maximumFlexProfileShift_fr) {
        if (maximumFlexProfileShift_fr < 0) {
            throw new RuntimeException(
                    "Trying to set the max flex profile shift of FlexProfileManagementHeatprofileNeighborhood to a negative value, not allowed!");
        }
        this.maximumFlexProfileShift_fr = maximumFlexProfileShift_fr;
    }

    public void storeStatesAndReset() {
        this.flexProfileSetpointArrayHouseholdsStored_fr = this.flexProfileSetpointArrayHouseholds_fr;
        this.flexProfileSetpointArrayServicesStored_fr = this.flexProfileSetpointArrayServices_fr;
        this.currentFlexProfileSetpointArrayIndexStored = this.currentFlexProfileSetpointArrayIndex;
        this.hasSetpointPlanStored = this.hasSetpointPlan;
        this.hasSetpointPlan = false;
    }

    public void restoreStates() {
        this.flexProfileSetpointArrayHouseholds_fr = this.flexProfileSetpointArrayHouseholdsStored_fr;
        this.flexProfileSetpointArrayServices_fr = this.flexProfileSetpointArrayServicesStored_fr;
        this.currentFlexProfileSetpointArrayIndex = this.currentFlexProfileSetpointArrayIndexStored;
        this.hasSetpointPlan = this.hasSetpointPlanStored;
    }

    @Override
    public String toString() {
        List<EAFlexProfile> flexProfiles = gc.flexProfileAssets;
        StringBuilder flexProfilesString = new StringBuilder();
        for (EAFlexProfile flexProfile : flexProfiles) {
            flexProfilesString.append(System.lineSeparator());
            flexProfilesString.append(flexProfile.toString());
        }

        return "FlexProfileManagementHeatprofileNeighborhood: " + System.lineSeparator() + "Currently controlling EAFlexProfiles: " + flexProfilesString.toString();
    }
}
