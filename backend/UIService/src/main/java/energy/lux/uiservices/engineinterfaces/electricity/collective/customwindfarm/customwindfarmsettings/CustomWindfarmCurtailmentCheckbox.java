package energy.lux.uiservices.engineinterfaces.electricity.collective.customwindfarm.customwindfarmsettings;

import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.electricity.CurtailmentUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class CustomWindfarmCurtailmentCheckbox implements I_InputDefImplementation {
    public static final String ID = "customGCWindfarmCurtailment";

    @Override
    public String getDutchDescription() {
        return "Met deze knop kun je curtailment van stroomproductie door dit windpark aan of uit zetten. "
                + "Zet je hem aan, dan wordt alle stroomproductie die niet in de gecontracteerde teruglevercapaciteit "
                + "past gecurtaild (oftewel: 'weggegooid'). "
                + "Die capaciteit stel je in met de schuif die dan verschijnt.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this button you can switch curtailment of electricity production by this wind park on or off. "
                + "If you switch it on, all electricity production that does not fit within the contracted feed-in capacity "
                + "is curtailed (in other words: 'thrown away'). "
                + "You set that capacity with the slider that then appears.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                ID,
                "Curtailment opwek",
                "Generation curtailment",
                OL_GISObjectType.WINDFARM.toString(),
                0,
                InputType.CHECKBOX,
                (m, gcs) -> CurtailmentUtil.curtailmentActive(List.of(getSingle(gcs))),
                (m, v, gcs) -> CurtailmentUtil.setCurtailment(m, v != 0, List.of(getSingle(gcs)))
        );
    }
}
