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
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.LUXMath;
import java.util.*;

/**
 * FlexProfileManagementHeatprofileHeatpump
 */
public class FlexProfileManagementHeatprofileHeatpump implements I_FlexProfileManagement {
    private GridConnection gc;
    private TimeParameters timeParameters;
    private double[] flexProfileSetpointArray_fr;
    private int currentFlexProfileSetpointArrayIndex;
    private double forecastingDuration_h = 24;
    private double maximumFlexProfileShift_fr = 0.3;

    // maximum shift per timestep.
    /**
     * Empty constructor for serialization
     */
    public FlexProfileManagementHeatprofileHeatpump() {
    }

    /**
     * Default constructor
     */
    public FlexProfileManagementHeatprofileHeatpump(GridConnection gc, TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
        this.flexProfileSetpointArray_fr = new double[roundToInt(forecastingDuration_h / timeParameters.getTimeStep_h())];
        Arrays.fill(flexProfileSetpointArray_fr, 1.0);
        // Is not in sync with real time_h, but doesnt matter, forecast will reset at right time and
        this.currentFlexProfileSetpointArrayIndex = 0;
        // override.
    }

    public void manageFlexProfiles(TimeVariables timeVariables) {
        if (timeVariables.getTime_h() % forecastingDuration_h == 0) {
            createNewFlexProfileSetpointArray(timeVariables);
        }

        List<EAFlexProfile> flexibleHeatProfiles =
                findAll(gc.flexProfileAssets, flexProfile -> flexProfile.getEnergyCarrier() == OL_EnergyCarriers.HEAT);

        gc.updateFlexAssetFlows(
                flexibleHeatProfiles.get(0),
                flexProfileSetpointArray_fr[currentFlexProfileSetpointArrayIndex],
                timeVariables
        );
        currentFlexProfileSetpointArrayIndex++;
    }

    public void restoreStates() {
        // Nothing to restore
    }

    @Override
    public String toString() {
        List<EAFlexProfile> flexProfiles = gc.flexProfileAssets;
        StringBuilder flexProfilesString = new StringBuilder();
        for (EAFlexProfile flexProfile : flexProfiles) {
            flexProfilesString.append(System.lineSeparator());
            flexProfilesString.append(flexProfile.toString());
        }

        return "FlexProfileManagementHeatprofileHeatpump: "
                + System.lineSeparator()
                + "Currently controlling EAFlexProfiles: "
                + flexProfilesString.toString();
    }

    // Setters
    public void setMaximumFlexProfileShift_fr(double maximumFlexProfileShift_fr) {
        if (maximumFlexProfileShift_fr < 0) {
            throw new RuntimeException(
                    "Trying to set the max flex profile shift of FlexProfileManagementHeatprofileHeatpump to a negative value, not allowed!"
            );
        }
        this.maximumFlexProfileShift_fr = maximumFlexProfileShift_fr;
    }

    //// Store and reset states
    public void storeStatesAndReset() {
        // Nothing to store and reset
    }

    private void createNewFlexProfileSetpointArray(TimeVariables timeVariables) {
        int numberOfTimeSteps = roundToInt(forecastingDuration_h / timeParameters.getTimeStep_h());
        // Get fixed nettobalance forecast
        double[] nettoBalanceForecastElectricity_kW = gc.getFixedAssetForecast(
                timeVariables.getTime_h(),
                timeVariables.getTime_h() + forecastingDuration_h,
                OL_EnergyCarriers.ELECTRICITY,
                timeParameters
        );
        // Get flexprofile netto Heat balance forecast
        double[] originalFlexprofileNettoHeatBalance_kW = new double[numberOfTimeSteps];
        List<EAFlexProfile> flexibleHeatProfiles =
                findAll(gc.flexProfileAssets, flexProfile -> flexProfile.getEnergyCarrier() == OL_EnergyCarriers.HEAT);

        if (flexibleHeatProfiles.size() == 0
                || flexibleHeatProfiles.size() > 1
                || gc.getCurrentHeatingType() != OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP
                || gc.getHeatingTypeIsGhost()) {
            throw new RuntimeException(
                    "Flex profile management heatprofile heatpump active with multiple, or without a heat flex "
                    + "profile or (non ghost) heatpump being present!"
            );
        }

        originalFlexprofileNettoHeatBalance_kW = LUXMath.addArrays(
                originalFlexprofileNettoHeatBalance_kW,
                flexibleHeatProfiles.get(0).getForecast_kW(
                        timeVariables.getTime_h(),
                        timeVariables.getTime_h() + forecastingDuration_h
                )
        );
        // Convert flexprofile to (forecasted) electricity profile
        double[] originalFlexprofileNettoElectricityBalance_kW = new double[numberOfTimeSteps];
        // Calculate the actual power the heating asset would use (by calculating the efficiency) and
        // add to nettoBalance_kW
        EAConversionHeatPump heatPump = (EAConversionHeatPump) gc.heatingAssets.get(0);
        double[] inverseCoefficientOfPerformance = new double[numberOfTimeSteps];
        // Todo -> Make work for other ambient temp types!
        ProfilePointer ambientTemperatures = gc.energyModel.ambientTemperatureProfilePointer_degC;
        for (int i = 0; i < numberOfTimeSteps; i++) {
            inverseCoefficientOfPerformance[i] = 1.0 / heatPump.calculateCoefficientOfPerformance(
                    heatPump.getOutputTemperature_degC(),
                    ambientTemperatures.getValue(timeVariables.getTime_h() + i * timeParameters.getTimeStep_h())
            );
        }
        originalFlexprofileNettoElectricityBalance_kW = LUXMath.multiplyArrays(
                originalFlexprofileNettoHeatBalance_kW,
                inverseCoefficientOfPerformance
        );
        // Calculate total
        double[] totalElectricityBalanceForecast_kW =
                LUXMath.addArrays(nettoBalanceForecastElectricity_kW, originalFlexprofileNettoElectricityBalance_kW);
        //// Determine power fraction of flex profile, and store!
        double[] newFlexProfileSetpointArray = new double[numberOfTimeSteps];
        // --- Peak shaving + self-consumption via water-filling, total heat is conserved ---
        // One "water level" W on the total electricity curve does everything:
        // total[i] = base[i] + flexElectricity[i] * f[i]
        // Steps that can reach W settle at total[i] = W; steps that can't are pinned
        // at their shift limit (f = L or f = U). Raising W pours the fixed heat budget
        // into the lowest valleys first -> (a) minimises the peak and (b) fills the
        // deepest (export) valleys first = maximises self-consumption.
        // f stays in [L, U]; heat is conserved.
        final double L = 1.0 - maximumFlexProfileShift_fr;
        final double U = 1.0 + maximumFlexProfileShift_fr;

        final double[] base = nettoBalanceForecastElectricity_kW;
        final double[] flexElectricity = originalFlexprofileNettoElectricityBalance_kW;
        final double[] heat = originalFlexprofileNettoHeatBalance_kW;
        // Heat to preserve over the horizon (== the sum at f == 1 everywhere).
        double totalHeatTarget = 0.0;
        for (int i = 0; i < numberOfTimeSteps; i++) {
            totalHeatTarget += heat[i];
        }
        // Bracket the water level by the totals reachable within the shift band.
        double wLow = Double.POSITIVE_INFINITY, wHigh = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < numberOfTimeSteps; i++) {
            // no electricity coupling, no heat
            if (flexElectricity[i] == 0.0) {
                continue;
            }
            double tA = base[i] + flexElectricity[i] * L;
            double tB = base[i] + flexElectricity[i] * U;
            wLow = min(wLow, min(tA, tB));
            wHigh = max(wHigh, max(tA, tB));
        }
        // fallback only if there is no flex at all
        double level = 1.0;
        if (wLow <= wHigh) {
            // sum_i heat[i]*f(W) is monotonically increasing in W (per-step slope is
            // heat[i]/flexElectricity[i] == COP[i] > 0), so binary-search the W that conserves heat.
            double low = wLow, high = wHigh;
            for (int iteration = 0; iteration < 200 && (high - low) > 1e-9; iteration++) {
                double middle = 0.5 * (low + high);
                double heatSum = 0.0;
                for (int i = 0; i < numberOfTimeSteps; i++) {
                    if (flexElectricity[i] == 0.0) {
                        continue;
                    }
                    double f = (middle - base[i]) / flexElectricity[i];
                    f = max(L, min(U, f));
                    heatSum += heat[i] * f;
                }
                if (heatSum >= totalHeatTarget) {
                    high = middle;
                } else {
                    low = middle;
                }
            }
            level = 0.5 * (low + high);
        }
        // Materialise the power fractions at the solved level.
        for (int i = 0; i < numberOfTimeSteps; i++) {
            if (flexElectricity[i] == 0.0) {
                // nothing to shift here
                newFlexProfileSetpointArray[i] = 1.0;
                continue;
            }
            double f = (level - base[i]) / flexElectricity[i];
            newFlexProfileSetpointArray[i] = max(L, min(U, f));
        }
        // Store new array
        this.currentFlexProfileSetpointArrayIndex = 0;
        this.flexProfileSetpointArray_fr = newFlexProfileSetpointArray;
    }
}
