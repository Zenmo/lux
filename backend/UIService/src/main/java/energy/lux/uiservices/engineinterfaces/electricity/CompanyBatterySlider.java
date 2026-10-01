package energy.lux.uiservices.engineinterfaces.electricity;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAStorage;
import energy.lux.engine.energyassets.J_EAStorageElectric;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementSelfConsumption;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDef;
import energy.lux.uiservices.inputs.InputType;

import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class CompanyBatterySlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen hoe groot de batterij is van dit bedrijf. "
                + "De standaard aansturing voor deze batterij is maximalisatie van de zelfconsumptie. "
                + "Het standaard vermogen van de batterij (in kW) is de helft van de opslagcapaciteit (in kWh).";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set the battery size for this company. "
                + "The default strategy for this battery is maximisation of self-consumption. "
                + "The default power of the battery (in kW) is half of the storage capacity (in kWh).";
    }

    @Override
    public InputDef getInputDef() {
        return new InputDef(
                "sl_batteryCompany",
                "Batterij capaciteit",
                "Battery capacity",
                "electricity",
                0,
                0,
                1,
                0,
                "kWh",
                InputType.SLIDER,
                (m, gcs) -> installedBattery_kWh(getSingle(gcs)),
                (m, v, gcs) -> setBattery_kWh(m, v, getSingle(gcs)),
                (m, gcs) -> rounded(batteryRange_kWh(getSingle(gcs)))
        );
    }

    // Reader
    public static double installedBattery_kWh(GridConnection gc) {
        return gc.p_batteryAsset != null ? gc.p_batteryAsset.getStorageCapacity_kWh() : 0;
    }

    // RangeReader
    public static double[] batteryRange_kWh(GridConnection gc) {
        double min = 0;
        double max = 1000;
        return new double[]{min, max};
    }

    // Effect
    public static void setBattery_kWh(EnergyModel em, double setBatteryCapacity_kWh, GridConnection gc) {
        J_EAStorageElectric batteryAsset = gc.p_batteryAsset;
        if (setBatteryCapacity_kWh == 0) {
            if (batteryAsset != null) {
                batteryAsset.removeEnergyAsset();
            }
        } else {
            double c_rate = 1.0 / em.avgc_data.avgRatioBatteryCapacity_v_Power();
            if (batteryAsset == null) {
                batteryAsset = new J_EAStorageElectric(
                        gc,
                        setBatteryCapacity_kWh * c_rate,
                        setBatteryCapacity_kWh,
                        0.5,
                        em.p_timeParameters
                );
            } else {
                if (batteryAsset.getStorageCapacity_kWh() != 0) {
                    c_rate = batteryAsset.getCapacityElectric_kW() / batteryAsset.getStorageCapacity_kWh();
                }
                batteryAsset.setStorageCapacity_kWh(setBatteryCapacity_kWh, gc);
                batteryAsset.setCapacityElectric_kW(c_rate * setBatteryCapacity_kWh);
            }
            // Add battery algorithm if it is not present
            if (gc.f_getBatteryManagement() == null) {
                gc.f_setBatteryManagement(new J_BatteryManagementSelfConsumption(gc, em.p_timeParameters));
            }
        }
    }

    private static double[] rounded(double[] range) {
        return new double[] {Math.round(range[0]), Math.round(range[1])};
    }
}
