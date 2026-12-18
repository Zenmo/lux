package energy.lux.uiservices.engineinterfaces.electricity.collective.custombattery.customgridbatterysettings;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAStorageElectric;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class CustomBatteryPowerSlider implements I_InputDefImplementation {
    public static final String ID = "customGCGridBatteryInstalledCapacity_MW";

    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen met hoeveel vermogen deze batterij kan laden en ontladen. "
                + "De maximumwaarde hangt af van de opslagcapaciteit. "
                + "De aansluiting wordt automatisch mee aangepast.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set the power with which this battery can charge and discharge. "
                + "The maximum value depends on the storage capacity. "
                + "The grid connection is adjusted along with it.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                ID,
                "Laadvermogen",
                "Charging power",
                OL_GISObjectType.BATTERY.toString(),
                0,
                0,
                0.05,
                0,
                "MW",
                InputType.SLIDER,
                (m, gcs) -> power_MW(getSingle(gcs)),
                (m, v, gcs) -> setPower_MW(getSingle(gcs), v),
                (m, gcs) -> range_MW(m, getSingle(gcs))
        );
    }

    public static double power_MW(GridConnection gc) {
        J_EAStorageElectric asset = gc.p_batteryAsset;
        return asset != null ? asset.getCapacityElectric_kW() / 1000.0 : 0.0;
    }

    // Range Reader
    public static double[] range_MW(EnergyModel em, GridConnection gc) {
        double ratio = em.avgc_data.avgRatioBatteryCapacity_v_Power();
        return new double[] {
            CustomBatteryStorageSlider.MIN_STORAGE_MWH / ratio / 2,
            CustomBatteryStorageSlider.storage_MWh(gc) / ratio + CustomGcUtil.SLIDER_FP_EPSILON
        };
    }

    // Effect
    public static void setPower_MW(GridConnection gc, double power_MW) {
        J_EAStorageElectric asset = gc.p_batteryAsset;
        if (asset == null) {
            return;
        }
        double power_kW = power_MW * 1000.0;
        asset.setCapacityElectric_kW(power_kW);
        gc.v_liveConnectionMetaData.setCapacities_kW(power_kW, power_kW, power_kW);
    }
}
