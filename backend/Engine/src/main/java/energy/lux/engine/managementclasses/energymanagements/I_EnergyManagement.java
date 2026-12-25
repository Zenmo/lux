package energy.lux.engine.managementclasses.energymanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.*;
import energy.lux.engine.I_StoreStatesAndReset;
import energy.lux.engine.dataclasses.TimeVariables;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.I_AssetManagement;
import energy.lux.engine.managementclasses.assetmanagements.backupgeneratormanagements.I_BackupGeneratorManagement;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.I_BatteryManagement;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargingManagement;
import energy.lux.engine.managementclasses.assetmanagements.electrolysermanagements.I_ElectrolyserManagement;
import energy.lux.engine.managementclasses.assetmanagements.flexprofilemanagements.I_FlexProfileManagement;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.I_HeatingManagement;
import energy.lux.engine.optionlists.*;
import java.util.*;

@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
@JsonTypeInfo(
        use = JsonTypeInfo.Id.CLASS,
        include = JsonTypeInfo.As.PROPERTY,
        // 👈 this will be the field name in your JSON
property = "type"
        )
public interface I_EnergyManagement extends I_StoreStatesAndReset {
    // Must be implemented by the class (the class should contain these Lists and Map!!)
    public List<Class<? extends I_AssetManagement>> getInternalAssetManagements();

    // Inherent asset management that the EMS handles itself
    public List<Class<? extends I_AssetManagement>> getSupportedExternalAssetManagements();

    // Supported submanagements that can support the EMS
    // code
    public Map<Class<? extends I_AssetManagement>, I_AssetManagement> getActiveExternalAssetManagements();

    // Submanagements that actively support the EMS code
    // Manage EMS (Called by GC)
    public void manageFlexAssets(TimeVariables timeVariables);

    //// Checks
    // Check configuration: Should be called whenever a management or asset has been
    // removed/added/changed.
    public default void checkConfiguration(List<EAFlex> flexAssetsGCList) {
        // Check if all active flex assets are managed by the EMS
        List<EAFlex> flexAssets = new ArrayList<>(flexAssetsGCList);

        while (flexAssets.size() > 0) {
            // While loop to prevent checking the same EAFlex type multiple times.
            for (EAFlex asset : flexAssets) {
                if (asset instanceof EAElectricVehicle || asset instanceof EAChargingSession) {
                    if (!isAssetManagementActive(I_ChargingManagement.class)) {
                        throw new RuntimeException(
                                "An " + asset.getEAType() + " is found at GC that has an EMS that does not have active charging management."
                        );
                    }
                    flexAssets.removeAll(
                            findAll(flexAssets, vehicle -> vehicle instanceof EAElectricVehicle
                            || vehicle instanceof EAChargingSession)
                    );
                    break;
                } else if (asset instanceof I_HeatingAsset
                        || asset instanceof EAStorageHeat
                        || asset instanceof EAConversionAirConditioner) {
                    if (!isAssetManagementActive(I_HeatingManagement.class)) {
                        throw new RuntimeException(
                                "A heating asset of type "
                                + asset.getClass()
                                + " is found at GC "
                                + ((GridConnection) asset.getOwner()).p_gridConnectionID
                                + " that has an EMS that does not have active heating management."
                        );
                    }
                    if (getExternalAssetManagement(I_HeatingManagement.class) != null) {
                        getExternalAssetManagement(I_HeatingManagement.class).initializeAssets();
                    }
                    flexAssets.removeAll(
                            findAll(flexAssets, heatAsset -> heatAsset instanceof I_HeatingAsset
                            || heatAsset instanceof EAStorageHeat
                            || heatAsset instanceof EAConversionAirConditioner)
                    );
                    break;
                } else if (asset instanceof EAStorageElectric) {
                    if (!isAssetManagementActive(I_BatteryManagement.class)) {
                        throw new RuntimeException(
                                "A battery is found at a GC that has an EMS that does not have active battery management."
                        );
                    }
                    flexAssets.removeAll(findAll(flexAssets, battery -> battery instanceof EAStorageElectric));
                    break;
                } else if (asset instanceof EAConversionElectrolyser) {
                    if (!isAssetManagementActive(I_ElectrolyserManagement.class)) {
                        throw new RuntimeException(
                                "An electrolyser is found at a GC that has an EMS that does not have active electrolyser management."
                        );
                    }
                    flexAssets.removeAll(
                            findAll(flexAssets, electrolyser -> electrolyser instanceof EAConversionElectrolyser)
                    );
                    break;
                } else if (asset.getEAType() == OL_EnergyAssetType.DIESEL_GENERATOR
                        || asset.getEAType() == OL_EnergyAssetType.METHANE_GENERATOR
                        || asset.getEAType() == OL_EnergyAssetType.FUEL_CELL) {
                    if (!isAssetManagementActive(I_BackupGeneratorManagement.class)) {
                        throw new RuntimeException(
                                "A backup generator is found at a GC that has an EMS that does not have active Backup Generator management."
                        );
                    }
                    flexAssets.removeAll(
                            findAll(flexAssets, generator -> generator.getEAType() == OL_EnergyAssetType.DIESEL_GENERATOR
                            || generator.getEAType() == OL_EnergyAssetType.METHANE_GENERATOR
                            || generator.getEAType() == OL_EnergyAssetType.FUEL_CELL)
                    );
                    break;
                } else if (asset instanceof EAFlexProfile) {
                    if (!isAssetManagementActive(I_FlexProfileManagement.class)) {
                        throw new RuntimeException(
                                "An EAFlexProfile is found at a GC that has an EMS that does not have an active FlexProfileManagement."
                        );
                    }
                    flexAssets.removeAll(findAll(flexAssets, flexProfile -> flexProfile instanceof EAFlexProfile));
                    break;
                } else {
                    throw new RuntimeException(
                            "Asset found that is not managed by I_AssetManagement, can not be checked."
                    );
                    // If you create a custom EMS, who does support other assets, override this method!
                }
            }
        }
        // This EMS class specific Checks
        checkConfigurationEnergyManagementSpecific(new ArrayList<>(flexAssetsGCList));
        // Set checked boolean to true
        setChecked(true);
    }

    // Function used to add specific checks to EMS class
    public void checkConfigurationEnergyManagementSpecific(List<EAFlex> flexAssetsGCList);

    // Boolean setting
    public void setChecked(boolean checked);

    // Set boolean to false so class doesn't check itself at start of next timestep.
    //// Specific Management calls
    // Specific management activation
    public void setV2GActive(boolean enableV2G);

    public boolean getV2GActive();

    // Get specific types
    public OL_GridConnectionHeatingType getCurrentHeatingType();

    public OL_ChargingAttitude getCurrentChargingType();

    // Set sub managements
    default void setExternalAssetManagement(I_AssetManagement assetManagementInstance) {
        if (assetManagementInstance == null) {
            throw new RuntimeException(
                    "Can't call setExternalAssetManagement() with input 'null'. -> If you are trying to remove "
                    + "something, use removeExternalAssetManagement() instead."
            );
        }
        // Get the assetmanagement class
        Class<?> assetManagementClass = assetManagementInstance.getClass();
        // Check if setAssetManagement is actually supported by this EnergyManagement class
        if (getSupportedExternalAssetManagements()
            .stream()
            .noneMatch(supported -> supported.isAssignableFrom(assetManagementClass))) {
            throw new RuntimeException("Trying to set an unsupported sub asset management type for an EMS.");
        }
        // Set assetManagementInstance as value of the assetManagementInterfaceType key.
        getActiveExternalAssetManagements()
            .put(assetManagementInstance.getAssetManagementInterfaceType(), assetManagementInstance);
        // Recheck configuration
        setChecked(false);
    }

    default void removeExternalAssetManagement(Class<? extends I_AssetManagement> assetManagementType) {
        if (assetManagementType.cast(getActiveExternalAssetManagements().get(assetManagementType)) != null) {
            getActiveExternalAssetManagements().remove(assetManagementType);
            // Recheck configuration
            setChecked(false);
        }
    }

    // Get assetManagements (return null if not present)
    default <T extends I_AssetManagement> T getExternalAssetManagement(Class<T> assetManagementType) {
        // Inputs can be I_HeatingManagement, I_ChargingManagement, etc.
        // Check if getAssetManagement is actually supported by this EnergyManagement class if not ->
        // return null automatically.
        if (getSupportedExternalAssetManagements()
            .stream()
            .noneMatch(supported -> assetManagementType.isAssignableFrom(supported))) {
            return null;
        }
        return assetManagementType.cast(getActiveExternalAssetManagements().get(assetManagementType));
    }

    // Check of certain AssetManagement is present in the EMS (Inherent or through external
    // management)
    default <T> boolean isAssetManagementActive(Class<T> assetManagementType) {
        return getInternalAssetManagements().contains(assetManagementType)
                || getActiveExternalAssetManagements().get(assetManagementType) != null;
    }

    // Check of certain Assets can potentially be managed by the EMS (Internal or through potentially
    // externalmanagement)
    default <T> boolean isAssetManagementSupported(Class<T> assetManagementType) {
        return getInternalAssetManagements().contains(assetManagementType)
                || getSupportedExternalAssetManagements().contains(assetManagementType);
    }
}
