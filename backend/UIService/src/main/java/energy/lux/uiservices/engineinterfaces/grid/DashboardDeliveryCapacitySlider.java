package energy.lux.uiservices.engineinterfaces.grid;

import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDef;
import energy.lux.uiservices.inputs.InputType;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class DashboardDeliveryCapacitySlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je de gecontracteerde afnamecapaciteit van het bedrijf instellen.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set the contracted offtake capacity of the company.";
    }

    @Override
    public InputDef getInputDef() {
        return new InputDef(
                "sl_GCCapacityCompany",
                "Contr. capaciteit (af.)",
                "Contr. capacity (offtake)",
                "grid",
                0,
                0,
                1,
                0,
                "kW",
                InputType.SLIDER,
                (m, gcs) -> CapacityUtil.GCCapacity_kW(getSingle(gcs), CapacityUtil.DELIVERY),
                (m, v, gcs) -> CapacityUtil.setGCCapacity_kW(getSingle(gcs), v, CapacityUtil.DELIVERY),
                (m, gcs) -> CapacityUtil.GCCapacityRange_kW(getSingle(gcs))
        );
    }
}
