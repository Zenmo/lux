package energy.lux.uiservices.engineinterfaces.mobility.households;

import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.optionlists.OL_ChargingAttitude;
import energy.lux.inputs.MobilitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.ArrayList;
import java.util.List;
import energy.lux.uiservices.engineinterfaces.mobility.SmartChargingUtil;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveHouses;

public class HouseholdPrivateEVChargingAttitudeDropdown implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met dit dropdownmenu kun je uitkiezen welke laadstrategie je wilt toepassen op alle privé geladen EV's.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this drop-down menu you can choose which charging strategy to apply to all privately charged EVs.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                MobilitySliderIds.HOUSEHOLD_PRIVATE_CHARGING_STRATEGY,
                "Laad strategie",
                "Charging strategy",
                "mob_households1",
                0,
                InputType.ENUM,
                (m, gcs) -> chargingStrategyIndexHouseholdPrivateParking(
                        getActiveHouses(gcs),
                        SmartChargingUtil.CHARGING_OPTIONS
                ),
                (m, v, gcs) -> SmartChargingUtil.setChargingAttitude(
                        m,
                        SmartChargingUtil.attitudeForIndex((int) v, false),
                        getActiveHouses(gcs)
                ),
                SmartChargingUtil.CHARGING_OPTIONS
        );
    }

    // Reader
    public static double chargingStrategyIndexHouseholdPrivateParking(
            List<GCHouse> houses,
            List<String> CHARGING_OPTIONS
    ) {
        List<GCHouse> housesWithPrivateParking = new ArrayList<>();
        for (GCHouse h : houses) {
            if (h.v_isActive && h.p_eigenOprit) {
                housesWithPrivateParking.add(h);
            }
        }
        OL_ChargingAttitude cur = null;
        for (GCHouse h : housesWithPrivateParking) {
            if (!h.c_electricVehicles.isEmpty()) {
                cur = h.f_getCurrentChargingType();
                break;
            }
        }
        if (cur == null) {
            cur = OL_ChargingAttitude.SIMPLE;
        }
        for (GCHouse h : housesWithPrivateParking) {
            if (!h.c_electricVehicles.isEmpty()
                    && cur != OL_ChargingAttitude.CUSTOM
                    && h.f_getCurrentChargingType() != cur) {
                cur = OL_ChargingAttitude.CUSTOM;
            }
        }
        return SmartChargingUtil.chargingAttitudeToIndex(cur, false, CHARGING_OPTIONS);
    }
}
