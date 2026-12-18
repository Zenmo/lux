package energy.lux.uiservices.engineinterfaces.electricity.companydashboard;

import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.I_CurtailManagement;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.electricity.CurtailmentUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class DashboardCurtailmentCheckbox implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze knop kun je curtailment van stroomproductie door dit bedrijf aan of uit zetten. "
                + "Zet je hem aan, dan wordt alle stroomproductie die niet in de gecontracteerde teruglevercapaciteit "
                + "past gecurtaild (oftewel: 'weggegooid').";
    }

    @Override
    public String getEnglishDescription() {
        return "With this button you can switch curtailment of electricity production by this company on or off. "
                + "If you switch it on, all electricity production that does not fit within the contracted feed-in capacity "
                + "is curtailed (in other words: 'thrown away').";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                "cb_curtailmentCompany",
                "Curtailment opwek",
                "Generation curtailment",
                "grid",
                0,
                InputType.CHECKBOX,
                (m, gcs) -> getSingle(gcs).f_isAssetManagementActive(I_CurtailManagement.class) ? 1 : 0,
                (m, v, gcs) -> CurtailmentUtil.setCurtailment(m, v != 0, List.of(getSingle(gcs)))
        );
    }
}
