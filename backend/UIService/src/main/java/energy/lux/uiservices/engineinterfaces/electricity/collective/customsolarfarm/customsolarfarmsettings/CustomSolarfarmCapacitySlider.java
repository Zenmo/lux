package energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.customsolarfarmsettings;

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

public class CustomSolarfarmCapacitySlider implements I_InputDefImplementation {
    public static final String ID = "customGCSolarfarmInstalledCapacity_kWpha";

    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen hoeveel vermogen aan zonnepanelen er per hectare op dit zonnepark staat. "
                + "Het totale vermogen is deze waarde maal het oppervlak dat je hebt getekend. "
                + "De aansluiting van het park wordt automatisch mee aangepast.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set how much solar panel capacity is installed per hectare of this solar park. "
                + "The total capacity is this value times the area you drew. "
                + "The park's grid connection is adjusted along with it.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                ID,
                "Vermogen per hectare",
                "Power per hectare",
                OL_GISObjectType.SOLARFARM.toString(),
                0,
                0,
                10,
                0,
                "kW/ha",
                InputType.SLIDER,
                (m, gcs) -> capacity_kWpha(getSingle(gcs)),
                (m, v, gcs) -> setCapacity_kWpha(getSingle(gcs), v),
                (m, gcs) -> range_kWpha(m)
        );
    }

    public static double capacity_kW(GridConnection gc) {
        J_EAProduction pv = CustomGcUtil.productionAsset(gc, OL_EnergyAssetType.PHOTOVOLTAIC);
        return pv != null ? pv.getCapacityElectric_kW() : 0.0;
    }

    public static double capacity_kWpha(GridConnection gc) {
        double area_ha = CustomGcUtil.solarfarmArea_ha(gc);
        return area_ha > 0 ? capacity_kW(gc) / area_ha : 0.0;
    }

    // Range Reader
    public static double[] range_kWpha(EnergyModel em) {
        double average_kWpha = em.avgc_data.avgSolarFieldPower_kWppha();
        return new double[] {(int) (0.8 * average_kWpha), (int) (1.2 * average_kWpha)};
    }

    // Effect
    public static void setCapacity_kWpha(GridConnection gc, double capacity_kWpha) {
        J_EAProduction pv = CustomGcUtil.productionAsset(gc, OL_EnergyAssetType.PHOTOVOLTAIC);
        if (pv == null) {
            return;
        }
        double installedCapacity_kW = capacity_kWpha * CustomGcUtil.solarfarmArea_ha(gc);
        double maxContractedCapacity_kW = Math.ceil(installedCapacity_kW / 10.0) * 10.0;
        pv.setCapacityElectric_kW(installedCapacity_kW);
        gc.v_liveConnectionMetaData.setCapacities_kW(0, maxContractedCapacity_kW, maxContractedCapacity_kW);
    }
}
