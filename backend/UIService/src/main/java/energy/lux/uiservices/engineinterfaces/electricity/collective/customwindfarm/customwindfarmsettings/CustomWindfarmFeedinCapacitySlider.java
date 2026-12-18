package energy.lux.uiservices.engineinterfaces.electricity.collective.customwindfarm.customwindfarmsettings;

import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.electricity.CurtailmentUtil;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcUtil;
import energy.lux.uiservices.engineinterfaces.grid.CapacityUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class CustomWindfarmFeedinCapacitySlider implements I_InputDefImplementation {
    public static final String ID = "customGCWindfarmContractedCapacity_MW";

    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je de gecontracteerde teruglevercapaciteit van dit windpark instellen. "
                + "Opwek boven deze capaciteit wordt gecurtaild. "
                + "De maximumwaarde is het geïnstalleerde vermogen van het park.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set the contracted feed-in capacity of this wind park. "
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
                OL_GISObjectType.WINDFARM.toString(),
                0,
                0,
                0.1,
                0,
                "MW",
                InputType.SLIDER,
                (m, gcs) -> CapacityUtil.GCCapacity_kW(getSingle(gcs), CapacityUtil.FEEDIN) / 1000.0,
                (m, v, gcs) -> CapacityUtil.setGCCapacity_kW(getSingle(gcs), v * 1000.0, CapacityUtil.FEEDIN),
                (m, gcs) -> range_MW(getSingle(gcs))
        ).withShown((m, gcs) -> CurtailmentUtil.curtailmentActive(List.of(getSingle(gcs))) == 1.0);
    }

    // Range Reader
    public static double[] range_MW(GridConnection gc) {
        double max_MW = CapacityUtil.GCCapacity_kW(gc, CapacityUtil.PHYSICAL) / 1000.0;
        return new double[] {0, max_MW + CustomGcUtil.SLIDER_FP_EPSILON};
    }
}
