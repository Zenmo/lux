package energy.lux.uiservices.engineinterfaces.electricity.companydashboard;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.electricity.CompanyPVUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class DashboardPVSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen hoeveel zonnepanelen dit bedrijf heeft. "
                + "De minimumwaarde van de schuif is gezet op de hoeveelheid die al in het huidige scenario aanwezig is. "
                + "De maximumwaarde is gebaseerd op het dakoppervlak van het bedrijf.";

    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set how many solar panels this company has. "
                + "The minimum value of the slider is set to the amount already present in the current scenario. "
                + "The maximum value is based on the roof area of the company.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                "sl_rooftopPVCompany",
                "PV vermogen",
                "PV capacity",
                "electricity",
                0,
                0,
                1,
                0,
                "kW",
                InputType.SLIDER,
                (m, gcs) -> CompanyPVUtil.companyPV_kWp(getSingle(gcs)),
                (m, v, gcs) -> CompanyPVUtil.setCompanyPV_kWp(m, v, getSingle(gcs)),
                (m, gcs) -> rounded(companyPVRange_kWp(m, getSingle(gcs)))
        );
    }

    // RangeReader
    public static double[] companyPVRange_kWp(EnergyModel em, GridConnection gc) {
        double min = CompanyPVUtil.pvAtStartup_kWp(gc);
        double max = em.averageGCData.averageRatioRoofPotentialPV() * gc.roofSurfaceArea_m2 * em.averageGCData.averagePVPower_kWpm2();
        if (max <= min) {
            max = min + 1000;
        }
        return new double[] {min, max};
    }

    private static double[] rounded(double[] range) {
        return new double[] {Math.round(range[0]), Math.round(range[1])};
    }
}
