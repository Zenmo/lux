package energy.lux.uiservices.engineinterfaces.electricity.collective.custombattery.customgridbatterysettings;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAStorageElectric;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class CustomBatteryStorageSlider implements I_InputDefImplementation {
    public static final String ID = "customGCGridBatteryInstalledCapacity_MWh";

    public static final double MIN_STORAGE_MWH = 0.2;
    private static final double MAX_STORAGE_MWH = 20;

    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen hoeveel energie deze batterij kan opslaan. "
                + "Het laadvermogen schaalt mee, zodat de verhouding tussen opslag en vermogen gelijk blijft "
                + "(binnen het bereik van de vermogensschuif), en de aansluiting wordt mee aangepast.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set how much energy this battery can store. "
                + "The charging power scales along, so the ratio between storage and power stays the same "
                + "(within the power slider's range), and the grid connection is adjusted along with it.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                ID,
                "Opslagcapaciteit",
                "Storage capacity",
                OL_GISObjectType.BATTERY.toString(),
                MIN_STORAGE_MWH,
                MAX_STORAGE_MWH,
                0.1,
                MIN_STORAGE_MWH,
                "MWh",
                InputType.SLIDER,
                (m, gcs) -> storage_MWh(getSingle(gcs)),
                (m, v, gcs) -> setStorage_MWh(m, getSingle(gcs), v),
                null
        );
    }

    public static double storage_MWh(GridConnection gc) {
        J_EAStorageElectric asset = gc.p_batteryAsset;
        return asset != null ? asset.getStorageCapacity_kWh() / 1000.0 : 0.0;
    }

    // Effect
    public static void setStorage_MWh(EnergyModel em, GridConnection gc, double storage_MWh) {
        J_EAStorageElectric asset = gc.p_batteryAsset;
        if (asset == null) {
            return;
        }
        // Keeps the battery's own power/storage ratio, within the power slider's range.
        double power_MW = storage_MWh * asset.getCapacityElectric_kW() / asset.getStorageCapacity_kWh();
        asset.setStorageCapacity_kWh(storage_MWh * 1000.0);
        double[] powerRange_MW = CustomBatteryPowerSlider.range_MW(em, gc);
        double power_kW = Math.min(Math.max(power_MW, powerRange_MW[0]), powerRange_MW[1]) * 1000.0;
        asset.setCapacityElectric_kW(power_kW);
        gc.v_liveConnectionMetaData.setCapacities_kW(power_kW, power_kW, power_kW);
    }
}
