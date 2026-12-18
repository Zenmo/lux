package energy.lux.uiservices.engineinterfaces.grid;

import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class DashboardFeedinCapacitySlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je de gecontracteerde terugleveringscapaciteit van het bedrijf instellen.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set the contracted feed-in capacity of the company.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                "sl_GCCapacityCompany_Feedin",
                "Contr. capaciteit (te.)",
                "Contr. capacity (feed-in)",
                "grid",
                0,
                0,
                1,
                0,
                "kW",
                InputType.SLIDER,
                (m, gcs) -> CapacityUtil.GCCapacity_kW(getSingle(gcs), CapacityUtil.FEEDIN),
                (m, v, gcs) -> CapacityUtil.setGCCapacity_kW(getSingle(gcs), v, CapacityUtil.FEEDIN),
                (m, gcs) -> CapacityUtil.GCCapacityRange_kW(getSingle(gcs))
        );
    }
}
