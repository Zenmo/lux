package energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.customsolarfarmsettings;

import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.electricity.CurtailmentUtil;
import energy.lux.uiservices.engineinterfaces.grid.CapacityUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class CustomSolarfarmFeedinCapacitySlider implements I_InputDefImplementation {
    public static final String ID = "customGCSolarfarmContractedCapacity_kW";

    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je de gecontracteerde teruglevercapaciteit van dit zonnepark instellen. "
                + "Opwek boven deze capaciteit wordt gecurtaild. "
                + "De maximumwaarde is het geïnstalleerde vermogen van het park.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set the contracted feed-in capacity of this solar park. "
                + "Production above this capacity is curtailed. "
                + "The maximum value is the installed capacity of the park.";
    }

    // Only shown while curtailment is on: without it the contracted capacity limits nothing.
    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                ID,
                "Gecontracteerd vermogen",
                "Contracted capacity",
                OL_GISObjectType.SOLARFARM.toString(),
                0,
                0,
                10,
                0,
                "kW",
                InputType.SLIDER,
                (m, gcs) -> CapacityUtil.GCCapacity_kW(getSingle(gcs), CapacityUtil.FEEDIN),
                (m, v, gcs) -> CapacityUtil.setGCCapacity_kW(getSingle(gcs), v, CapacityUtil.FEEDIN),
                (m, gcs) -> CapacityUtil.GCCapacityRange_kW(getSingle(gcs))
        ).withShown((m, gcs) -> CurtailmentUtil.curtailmentActive(List.of(getSingle(gcs))) == 1.0);
    }
}
