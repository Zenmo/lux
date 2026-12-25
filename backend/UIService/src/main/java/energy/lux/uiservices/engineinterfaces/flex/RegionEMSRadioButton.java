package energy.lux.uiservices.engineinterfaces.flex;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.BatteryManagementLocalBalancing;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.BatteryManagementPrice;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.ChargingManagementLocalBalancing;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.ChargingManagementSimple;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.I_CurtailManagement;
import energy.lux.engine.managementclasses.assetmanagements.flexprofilemanagements.FlexProfileManagementDefault;
import energy.lux.engine.managementclasses.assetmanagements.flexprofilemanagements.FlexProfileManagementHeatprofileNeighborhood;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.I_HeatingManagement;
import energy.lux.engine.managementclasses.energymanagements.EnergyManagementDefault;
import energy.lux.engine.managementclasses.energymanagements.EnergyManagementNeighborhoodLocalBalanceExternal;
import energy.lux.engine.managementclasses.energymanagements.EnergyManagementNeighborhoodLocalBalanceInternal;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import static com.anylogic.engine.Utilities.traceln;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveNeighborhoods;

public class RegionEMSRadioButton implements I_InputDefImplementation {
    public static final int LOCAL_BALANCE = 0;
    public static final int SIMPLE = 1;
    public static final int VARYING = 2;
    public static final List<String> EMS_LABELS = List.of("Slimme sturing op lokale balans", "Simpel", "Variërend");
    public static final String WHY_VARYING = "\"Variërend\" is geen optie die geselecteerd kan worden. Deze optie wordt alleen gebruikt om weer te geven dat de buurten verschillende sturingen hebben.";

    @Override
    public String getDutchDescription() {
        return null;
    }

    @Override
    public String getEnglishDescription() {
        return null;
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                ElectricitySliderIds.REGION_EMS,
                "Sturing",
                "Management strategy",
                "el_region_flex",
                RegionEMSRadioButton.SIMPLE,
                InputType.ENUM,
                (m, gcs) -> emsOptionIndex(getActiveNeighborhoods(gcs)),
                (m, v, gcs) -> setEMSFromOptionIndex(
                        m,
                        v,
                        getActiveNeighborhoods(gcs)
                ),
                RegionEMSRadioButton.EMS_LABELS,
                List.of(RegionEMSRadioButton.VARYING),
                RegionEMSRadioButton.WHY_VARYING
        );
    }

    public static double emsOptionIndex(List<GCNeighborhood> neighborhoods) {
        Set<Integer> optionIndices = new HashSet<>();
        for (GCNeighborhood NBH : neighborhoods) {
            if (NBH.f_getEnergyManagement() != null) {
                optionIndices.add(emsOptionIndex(NBH));
            }
        }
        if (optionIndices.size() == 1) {
            return optionIndices.iterator().next();
        }
        return optionIndices.isEmpty() ? SIMPLE : VARYING;
    }

    public static void setEMSFromOptionIndex(EnergyModel em, double v, List<GCNeighborhood> neighborhoods) {
        if ((v % 1) != 0 || v < 0 || v >= EMS_LABELS.size()) {
            throw new IllegalArgumentException("value for setEMSFromOptionIndex should be an integer in [0, " + (EMS_LABELS.size() - 1) + "], got " + v);
        }
        int optionIndex = (int) v;
        if (optionIndex == VARYING) {
            return;
        }
        for (GCNeighborhood NBH : neighborhoods) {
            if (optionIndex == LOCAL_BALANCE) {
                f_setLocalBalanceEMS(em, NBH);
            } else {
                f_setDefaultEMS(em, NBH);
            }
        }
    }

    private static int emsOptionIndex(GCNeighborhood NBH) {
        if (NBH.f_getEnergyManagement() instanceof EnergyManagementNeighborhoodLocalBalanceExternal || NBH.f_getEnergyManagement() instanceof EnergyManagementNeighborhoodLocalBalanceInternal) {
            return LOCAL_BALANCE;
        }
        if (NBH.f_getEnergyManagement() instanceof EnergyManagementDefault) {
            return SIMPLE;
        }
        return VARYING;
    }

    public static void f_setDefaultEMS(EnergyModel em, GCNeighborhood GCNBH) {
        if (GCNBH.f_getEnergyManagement() != null) {
            TimeParameters timeParameters = em.p_timeParameters;
            I_HeatingManagement currentHeatingManagement = GCNBH.f_getHeatingManagement();
            I_CurtailManagement currentCurtailManagement = GCNBH.f_getExternalAssetManagement(I_CurtailManagement.class);
            GCNBH.f_setEnergyManagement(new EnergyManagementDefault(GCNBH, timeParameters));
            if (currentHeatingManagement != null) {
                GCNBH.f_setHeatingManagement(currentHeatingManagement);
            }
            if (currentCurtailManagement != null) {
                GCNBH.f_setExternalAssetManagement(currentCurtailManagement);
            }
            GCNBH.f_setBatteryManagement(new BatteryManagementPrice(GCNBH, timeParameters));
            GCNBH.f_setChargingManagement(new ChargingManagementSimple(GCNBH, timeParameters));
            if (GCNBH.c_flexProfileAssets.size() > 0) {
                GCNBH.f_setExternalAssetManagement(new FlexProfileManagementDefault(GCNBH, timeParameters));
            }
        } else {
            traceln("GCNBH found without management!");
        }
    }

    public static void f_setLocalBalanceEMS(EnergyModel em, GCNeighborhood GCNBH) {
        if (GCNBH.f_getEnergyManagement() != null) {
            f_setLocalBalanceEMS_Internal(em, GCNBH);
        } else {
            traceln("GCNBH found without management!");
        }
    }

    public static void f_setLocalBalanceEMS_External(EnergyModel em, GCNeighborhood GCNBH) {
        TimeParameters timeParameters = em.p_timeParameters;
        I_HeatingManagement currentHeatingManagement = GCNBH.f_getHeatingManagement();
        I_CurtailManagement currentCurtailManagement = GCNBH.f_getExternalAssetManagement(I_CurtailManagement.class);
        GCNBH.f_setEnergyManagement(new EnergyManagementNeighborhoodLocalBalanceExternal(GCNBH, timeParameters));
        if (currentHeatingManagement != null) {
            GCNBH.f_setHeatingManagement(currentHeatingManagement);
        }
        if (currentCurtailManagement != null) {
            GCNBH.f_setExternalAssetManagement(currentCurtailManagement);
        }
        if (GCNBH.c_flexProfileAssets.size() > 0) {
            GCNBH.f_setExternalAssetManagement(new FlexProfileManagementHeatprofileNeighborhood(GCNBH, timeParameters));
        }
        GCNBH.f_setBatteryManagement(new BatteryManagementLocalBalancing(GCNBH, timeParameters));
        GCNBH.f_setChargingManagement(new ChargingManagementLocalBalancing(GCNBH, timeParameters));
    }

    public static void f_setLocalBalanceEMS_Internal(EnergyModel em, GCNeighborhood GCNBH) {
        TimeParameters timeParameters = em.p_timeParameters;
        I_HeatingManagement currentHeatingManagement = GCNBH.f_getHeatingManagement();
        I_CurtailManagement currentCurtailManagement = GCNBH.f_getExternalAssetManagement(I_CurtailManagement.class);
        GCNBH.f_setEnergyManagement(new EnergyManagementNeighborhoodLocalBalanceInternal(GCNBH, timeParameters));
        if (currentHeatingManagement != null) {
            GCNBH.f_setHeatingManagement(currentHeatingManagement);
        }
        if (currentCurtailManagement != null) {
            GCNBH.f_setExternalAssetManagement(currentCurtailManagement);
        }
    }
}
