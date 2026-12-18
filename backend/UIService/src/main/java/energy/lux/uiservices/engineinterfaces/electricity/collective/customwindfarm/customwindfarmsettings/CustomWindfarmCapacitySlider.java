package energy.lux.uiservices.engineinterfaces.electricity.collective.customwindfarm.customwindfarmsettings;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class CustomWindfarmCapacitySlider implements I_InputDefImplementation {
    public static final String ID = "customGCWindfarmInstalledCapacity_MW";

    private static final double MIN_CAPACITY_MW = 0.1;

    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je het vermogen van dit windpark instellen. "
                + "De maximumwaarde is het vermogen van de grootste windturbine op land. "
                + "De aansluiting van het park wordt automatisch mee aangepast.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set the capacity of this wind park. "
                + "The maximum value is the capacity of the largest onshore wind turbine. "
                + "The park's grid connection is adjusted along with it.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                ID,
                "Geïnstalleerd vermogen",
                "Installed capacity",
                OL_GISObjectType.WINDFARM.toString(),
                MIN_CAPACITY_MW,
                MIN_CAPACITY_MW,
                0.1,
                MIN_CAPACITY_MW,
                "MW",
                InputType.SLIDER,
                (m, gcs) -> capacity_MW(getSingle(gcs)),
                (m, v, gcs) -> setCapacity_MW(getSingle(gcs), v),
                (m, gcs) -> range_MW(m)
        );
    }

    public static double capacity_MW(GridConnection gc) {
        J_EAProduction turbine = CustomGcUtil.productionAsset(gc, OL_EnergyAssetType.WINDMILL);
        return (turbine != null ? turbine.getCapacityElectric_kW() : 0.0) / 1000.0;
    }

    // Range Reader
    public static double[] range_MW(EnergyModel em) {
        return new double[] {MIN_CAPACITY_MW, em.avgc_data.largestWindTurbine_land_MW()};
    }

    // Effect
    public static void setCapacity_MW(GridConnection gc, double capacity_MW) {
        J_EAProduction turbine = CustomGcUtil.productionAsset(gc, OL_EnergyAssetType.WINDMILL);
        if (turbine == null) {
            return;
        }
        double capacity_kW = capacity_MW * 1000.0;
        turbine.setCapacityElectric_kW(capacity_kW);
        gc.v_liveConnectionMetaData.setCapacities_kW(0, capacity_kW, capacity_kW);
    }
}
