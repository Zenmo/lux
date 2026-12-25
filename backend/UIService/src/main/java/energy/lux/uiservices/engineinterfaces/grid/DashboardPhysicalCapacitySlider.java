package energy.lux.uiservices.engineinterfaces.grid;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.CompanyScenarioCurrent;
import energy.lux.engine.dataclasses.CompanyScenarioFuture;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class DashboardPhysicalCapacitySlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je de fysieke capaciteit van de aansluiting van het bedrijf instellen. "
                + "Een gecontracteerde capaciteit die hoger is, wordt mee verlaagd. "
                + "Boven 55,2 kW is het een grootverbruikaansluiting en gelden andere tarieven.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set the physical capacity of the company's grid connection. "
                + "A contracted capacity that is higher is lowered with it. "
                + "Above 55.2 kW it is a large connection and other tariffs apply.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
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
                (m, gcs) -> physicalCapacityRange_kW(m, getSingle(gcs))
        );
    }

    // RangeReader
    private static double[] physicalCapacityRange_kW(EnergyModel em, GridConnection gc) {
        CompanyScenarioCurrent current = em.c_scenarioMap_Current.get(gc.p_uid);
        CompanyScenarioFuture future = em.c_scenarioMap_Future.get(gc.p_uid);
        double min = 0;
        double max = Math.max(CapacityUtil.GCCapacity_kW(gc, CapacityUtil.PHYSICAL), 10000);
        if (current != null) {
            max = Math.max(max, current.getCurrentPhysicalConnectionCapacity_kW());
        }
        if (future != null) {
            max = Math.max(max, future.getRequestedPhysicalConnectionCapacity_kW());
        }
        return new double[] {min, max};
    }
}
