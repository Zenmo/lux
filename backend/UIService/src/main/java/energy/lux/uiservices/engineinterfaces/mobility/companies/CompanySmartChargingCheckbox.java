package energy.lux.uiservices.engineinterfaces.mobility.companies;

import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_ChargingAttitude;
import energy.lux.inputs.MobilitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import energy.lux.uiservices.engineinterfaces.mobility.SmartChargingUtil;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveCompanies;

public class CompanySmartChargingCheckbox implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Standaard laden wagens gewoon met een maximaal vermogen. "
                + "Vink je deze knop aan, dan gaan de wagens van de bedrijven slim laden: "
                + "Voertuigen laden op met een zo vlak mogelijk profiel, "
                + "waardoor ze vervolgens wel hun geplande rit kunnen maken, zonder voor grote pieken te zorgen.";
    }

    @Override
    public String getEnglishDescription() {
        return "By default, vehicles simply charge at maximum power. "
                + "If you tick this box, the vehicles of companies charge smartly: "
                + "vehicles charge with a profile that is as flat as possible, "
                + "so that they can still make their planned trip without causing large peaks.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                MobilitySliderIds.COMPANY_SPREAD_CHARGING,
                "Slim laden bedrijfs-EVs",
                "Smart charging company EVs",
                "mob_companies1",
                0,
                InputType.CHECKBOX,
                (m, gcs) -> companySmartChargingOn(getActiveCompanies(gcs)),
                (m, v, gcs) -> SmartChargingUtil.setChargingAttitude(
                        m,
                        v != 0 ? OL_ChargingAttitude.MAX_POWER : OL_ChargingAttitude.SIMPLE,
                        getActiveCompanies(gcs)
                )
        );
    }

    // Reader
    public static double companySmartChargingOn(List<? extends GridConnection> companies) {
        for (GridConnection gc : companies) {
            if (!gc.c_electricVehicles.isEmpty() && gc.f_getCurrentChargingType() != OL_ChargingAttitude.SIMPLE) {
                return 1;
            }
        }
        return 0;
    }
}
