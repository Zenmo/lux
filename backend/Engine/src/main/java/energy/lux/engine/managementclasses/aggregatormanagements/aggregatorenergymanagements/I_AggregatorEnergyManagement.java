package energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.*;
import energy.lux.engine.I_StoreStatesAndReset;
import energy.lux.engine.dataclasses.J_PriceCurves;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.managementclasses.aggregatormanagements.I_AggregatorAssetManagement;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargingManagement;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.I_HeatingManagement;
import java.util.*;

@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
@JsonTypeInfo(
        use = JsonTypeInfo.Id.CLASS,
        include = JsonTypeInfo.As.PROPERTY,
        // 👈 this will be the field name in your JSON
property = "type"
        )
public interface I_AggregatorEnergyManagement extends I_StoreStatesAndReset {
    // Must be implemented by the class (the class should contain these Lists and Map!!)
    public // Inherent asset management that the EMS handles
    List<Class<? extends I_AggregatorAssetManagement>> getInternalAggregatorAssetManagements();

    // itself
    public // Supported submanagements that can support
    List<Class<? extends I_AggregatorAssetManagement>> getSupportedExternalAggregatorAssetManagements();

    // the EMS code
    public // Submanagements that actively support the EMS
    Map<Class<? extends I_AggregatorAssetManagement>, I_AggregatorAssetManagement> getActiveExternalAggregatorAssetManagements();

    // code
    // Manage EMS (Called by GC)
    public void operateAggregatorEnergyManagement(J_TimeVariables timeVariables);

    /**
     * Called once at the start of a run, before the grid connections carry out the first timestep.
     * operateAggregatorEnergyManagement runs after the grid connections in every timestep, so the setpoints it sets
     * hold for the timestep after; this is where an EMS sets the setpoints of the first timestep. Most have none
     * to set.
     */
    default void prepareFirstTimeStep(J_TimeVariables timeVariables) {
    }

    /**
     * The price curves the last rapid run was planned on, for the results; null for an aggregator that keeps none,
     * or before its first rapid run. Not part of a saved model: it is worked out again by the next rapid run.
     */
    @JsonIgnore
    default J_PriceCurves getLastRapidRunPriceCurves() {
        return null;
    }

    // Set sub managements
    default void setExternalAggregatorAssetManagement(I_AggregatorAssetManagement aggregatorAssetManagementInstance) {
        if (aggregatorAssetManagementInstance == null) {
            throw new RuntimeException(
                    "Can't call setExternalAssetManagement() with input 'null'. -> If you are trying to remove "
                    + "something, use removeExternalAssetManagement() instead."
            );
        }
        // Get the assetmanagement (interface) type (I_ChargingManagement, I_HeatingManagement, etc.)
        Class<? extends I_AggregatorAssetManagement> aggregatorAssetManagementType =
                aggregatorAssetManagementInstance.getAggregatorAssetManagementInterfaceType();
        // Check if setAssetManagement is actually supported by this EnergyManagement class
        if (getSupportedExternalAggregatorAssetManagements()
            .stream()
            .noneMatch(supported -> supported.isAssignableFrom(aggregatorAssetManagementType))) {
            throw new RuntimeException("Trying to set an unsupported sub asset management type for an EMS.");
        }
        getActiveExternalAggregatorAssetManagements().put(
                aggregatorAssetManagementType,
                aggregatorAssetManagementInstance
        );
    }

    default void removeExternalAggregatorAssetManagement(
            Class<? extends I_AggregatorAssetManagement> aggregatorAssetManagementType
    ) {
        if (aggregatorAssetManagementType.cast(getActiveExternalAggregatorAssetManagements()
            .get(aggregatorAssetManagementType)
        ) != null) {
            getActiveExternalAggregatorAssetManagements().remove(aggregatorAssetManagementType);
        }
    }

    // Get assetManagements (return null if not present)
    default <T extends I_AggregatorAssetManagement> T getExternalAggregatorAssetManagement(
            Class<T> aggregatorAssetManagementType
    ) {
        // Inputs can be I_HeatingManagement,
        // I_ChargingManagement, etc.
        // Check if getAssetManagement is actually supported by this EnergyManagement class if not ->
        // return null automatically.
        if (getSupportedExternalAggregatorAssetManagements()
            .stream()
            .noneMatch(supported -> aggregatorAssetManagementType.isAssignableFrom(supported))) {
            return null;
        }
        return aggregatorAssetManagementType.cast(getActiveExternalAggregatorAssetManagements()
            .get(aggregatorAssetManagementType)
        );
    }

    // Check of certain AssetManagement is present in the EMS (Inherent or through external
    // management)
    default <T> boolean isAggregatorAssetManagementActive(Class<T> aggregatorAssetManagementType) {
        return getInternalAggregatorAssetManagements().contains(aggregatorAssetManagementType)
                || getActiveExternalAggregatorAssetManagements().get(aggregatorAssetManagementType) != null;
    }

    // Check of certain Assets can potentially be managed by the EMS (Internal or through potentially
    // externalmanagement)
    default <T> boolean isAggregatorAssetManagementSupported(Class<T> aggregatorAssetManagementType) {
        return getInternalAggregatorAssetManagements().contains(aggregatorAssetManagementType)
                || getSupportedExternalAggregatorAssetManagements().contains(aggregatorAssetManagementType);
    }
}
