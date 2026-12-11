package energy.lux.uiservices.engineinterfaces.grid;

import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDef;
import energy.lux.uiservices.inputs.InputType;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class DashboardPhysicalCapacitySlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je de fysieke capaciteit van de aansluiting van het bedrijf instellen. "
                + "Die kan niet lager zijn dan de gecontracteerde capaciteiten. "
                + "Boven 55,2 kW is het een grootverbruikaansluiting en gelden andere tarieven.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set the physical capacity of the company's grid connection. "
                + "It cannot be lower than the contracted capacities. "
                + "Above 55.2 kW it is a large connection and other tariffs apply.";
    }

    @Override
    public InputDef getInputDef() {
        return new InputDef(
                "sl_GCCapacityCompany_Physical",
                "Fysieke capaciteit",
                "Physical capacity",
                "grid",
                0,
                0,
                1,
                0,
                "kW",
                InputType.SLIDER,
                (m, gcs) -> CapacityUtil.GCCapacity_kW(getSingle(gcs), CapacityUtil.PHYSICAL),
                (m, v, gcs) -> CapacityUtil.setGCCapacity_kW(getSingle(gcs), v, CapacityUtil.PHYSICAL),
                (m, gcs) -> CapacityUtil.physicalCapacityRange_kW(getSingle(gcs))
        );
    }
}
