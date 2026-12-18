package energy.lux.uiservices.engineinterfaces.electricity.collective;

import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.electricity.CurtailmentUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSliderSolarAndWindFarms;

public class CollectiveCurtailmentCheckbox implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze knop kun je curtailment van stroomproductie door grote zonne- en windparken aan of uit zetten. "
                + "Zet je hem aan, dan wordt alle elektriciteitsproductie die niet in de gecontracteerde teruglevercapaciteit "
                + "past gecurtaild (oftewel: 'weggegooid').";
    }

    @Override
    public String getEnglishDescription() {
        return "With this button you can switch curtailment of electricity production by large solar and wind farms on or off. "
                + "If you switch it on, all electricity production that does not fit within the contracted feed-in capacity "
                + "is curtailed (in other words: 'thrown away').";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                ElectricitySliderIds.GRID_CURTAILMENT,
                "Curtailment opwek",
                "Generation curtailment",
                "el_collective",
                0,
                InputType.CHECKBOX,
                (m, gcs) -> CurtailmentUtil.curtailmentActive(getSliderSolarAndWindFarms(gcs)),
                (m, v, gcs) -> CurtailmentUtil.setCurtailment(m, v != 0, getSliderSolarAndWindFarms(gcs))
        );
    }
}
