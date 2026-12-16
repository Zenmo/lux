package energy.lux.engine.managementclasses.assetmanagements.heatingmanagements;

import static java.lang.Math.abs;
import static java.lang.Math.max;

import com.anylogic.engine.Agent;
import energy.lux.engine.dataclasses.J_HeatingPreferences;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.energyassets.J_EAStorageHeatATES;
import energy.lux.engine.gridconnections.GCDistrictHeating;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import java.util.Arrays;
import java.util.List;

/**
 * Heating management for a heat plant fed by an ATES (WKO in Dutch, J_EAStorageHeatATES): every time step the ATES
 * gives the heat network what it asks for. When the network has heat to spare (it asks for less than nothing), the
 * ATES takes that in.
 *
 * <p>The ATES is the plant's only heat source. When it cannot follow the network, because the network asks for more
 * power than the ATES has or because it has run empty (or full), the run stops, as it does for the other heat plants
 * that fall short.
 */
public class J_HeatingManagementDistrictHeatingATES implements I_HeatingManagement {
    /** How far the heat the ATES delivers may differ from what the network asks: rounding, not a shortfall. */
    private static final double TOLERANCE_kW = 1e-6;

    private boolean isInitialized = false;
    private GCDistrictHeating gc;
    private J_TimeParameters timeParameters;
    private final List<OL_GridConnectionHeatingType> validHeatingTypes = Arrays.asList(OL_GridConnectionHeatingType.ATES);
    private OL_GridConnectionHeatingType currentHeatingType;
    private J_EAStorageHeatATES ates;
    private J_HeatingPreferences heatingPreferences = null;

    /**
     * Default constructor for serialization.
     */
    public J_HeatingManagementDistrictHeatingATES() {
    }

    public J_HeatingManagementDistrictHeatingATES(
            GridConnection gc,
            J_TimeParameters timeParameters,
            OL_GridConnectionHeatingType heatingType
    ) {
        if (!(gc instanceof GCDistrictHeating)) {
            throw new RuntimeException(this.getClass() + " can only be used on GCDistrictHeating connections.");
        }
        if (!validHeatingTypes.contains(heatingType)) {
            throw new RuntimeException(heatingType + " is not a valid heating type for " + this.getClass());
        }
        this.gc = (GCDistrictHeating) gc;
        this.timeParameters = timeParameters;
        this.currentHeatingType = heatingType;
    }

    @Override
    public void manageHeating(J_TimeVariables timeVariables) {
        if (!isInitialized) {
            this.initializeAssets();
        }

        // Positive: the network needs heat. Negative: the network has heat to spare.
        double currentHeatRequest_kW = J_HeatingFunctionLibrary.calculateCurrentHeatBalanceOnHeatGrid_kW(gc);
        double capacityHeat_kW = ates.getCapacityHeat_kW();
        if (abs(currentHeatRequest_kW) > capacityHeat_kW + TOLERANCE_kW) {
            throw new RuntimeException(String.format(
                    "ATES of %s cannot follow the heat network: it asks %.3f kW, the ATES has %.3f kW.",
                    gc.p_gridConnectionID,
                    currentHeatRequest_kW,
                    capacityHeat_kW
            ));
        }

        // The storage takes in heat at a positive power fraction, so giving heat is a negative one.
        gc.f_updateFlexAssetFlows(ates, -currentHeatRequest_kW / capacityHeat_kW, timeVariables);

        double delivered_kW = -ates.getLastFlows().get(OL_EnergyCarriers.HEAT);
        if (abs(delivered_kW - currentHeatRequest_kW) > TOLERANCE_kW * max(1.0, abs(currentHeatRequest_kW))) {
            throw new RuntimeException(String.format(
                    "ATES of %s cannot follow the heat network: it asks %.3f kW, the ATES gave %.3f kW. "
                    + "It is %s (%.0f of %.0f kWh left).",
                    gc.p_gridConnectionID,
                    currentHeatRequest_kW,
                    delivered_kW,
                    currentHeatRequest_kW > 0 ? "empty" : "full",
                    ates.getRemainingHeatStorageHeat_kWh(),
                    ates.getStorageCapacity_kWh()
            ));
        }
    }

    @Override
    public void initializeAssets() {
        if (!validHeatingTypes.contains(this.currentHeatingType)) {
            throw new RuntimeException(this.getClass() + " does not support heating type: " + this.currentHeatingType);
        }
        if (gc.p_parentNodeHeat == null) {
            throw new RuntimeException(
                    this.getClass() + " requires the GC: " + gc.p_gridConnectionID + " to be connected to a GridNodeHeat"
            );
        }
        if (!(gc.p_heatBuffer instanceof J_EAStorageHeatATES atesAsset)) {
            throw new RuntimeException(
                    this.getClass() + " requires a J_EAStorageHeatATES on GC: " + gc.p_gridConnectionID
            );
        }
        if (gc.p_BuildingThermalAsset != null) {
            throw new RuntimeException(this.getClass() + " does not support a building asset.");
        }
        if (!gc.c_heatingAssets.isEmpty()) {
            throw new RuntimeException(
                    this.getClass() + " does not support heating assets besides the ATES on GC: " + gc.p_gridConnectionID
            );
        }
        this.ates = atesAsset;
        this.isInitialized = true;
    }

    public void notInitialized() {
        this.isInitialized = false;
    }

    @Override
    public List<OL_GridConnectionHeatingType> getValidHeatingTypes() {
        return this.validHeatingTypes;
    }

    @Override
    public OL_GridConnectionHeatingType getCurrentHeatingType() {
        return this.currentHeatingType;
    }

    @Override
    public void setHeatingPreferences(J_HeatingPreferences heatingPreferences) {
        this.heatingPreferences = heatingPreferences;
    }

    @Override
    public J_HeatingPreferences getHeatingPreferences() {
        return this.heatingPreferences;
    }

    @Override
    public void storeStatesAndReset() {
        // Stateless management: the ATES keeps and resets its own state of charge.
    }

    @Override
    public void restoreStates() {
        // Stateless management
    }

    public Agent getParentAgent() {
        return this.gc;
    }
}
