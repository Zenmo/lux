package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.energyassets.J_EAStorageElectric;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.gridconnections.GCGridBattery;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.uiservices.catalog.SliderEffects;

import java.util.ArrayList;
import java.util.List;

import static com.anylogic.engine.Utilities.roundToInt;

public class InputEffects {


    private static void setHeatingClamped(EnergyModel em, List<? extends GridConnection> gcList, List<GridConnection> ordered, OL_GridConnectionHeatingType type, double pct) {
        // De interface kent het bereik hierboven en laat de knop er niet voorbij, maar een verzoek kan ook uit
        // een oud tabblad of met de hand komen. Klemmen in DEZE laag houdt SliderEffects verbatim en zorgt dat
        // een onbereikbaar percentage het dichtstbijzijnde bereikbare doet in plaats van de server op te blazen.
        double[] range = heatingTypeRange(gcList, type);
        SliderEffects.setHeatingSystems(em, new ArrayList<GridConnection>(gcList), ordered, type, Math.min(range[1], Math.max(range[0], pct)));
    }

    private static void setPVOnLand(EnergyModel em, double allocatedSolarField_ha, List<GCEnergyProduction> gcListProduction) {
        for (GCEnergyProduction gc : gcListProduction) {
            for (J_EAProduction j_ea : gc.c_productionAssets) {
                if (j_ea.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC) {
                    if (!gc.f_isActive()) {
                        gc.f_setActive(true, em.p_timeParameters, em.p_timeVariables);
                    }
                    double allocatedSolarField_kW = allocatedSolarField_ha * em.avgc_data.p_avgSolarFieldPower_kWppha;
                    j_ea.setCapacityElectric_kW(allocatedSolarField_kW, gc);
                    gc.v_liveConnectionMetaData.setCapacities_kW(gc.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(), allocatedSolarField_kW, allocatedSolarField_kW);
                    if (allocatedSolarField_ha == 0) {
                        gc.f_setActive(false, em.p_timeParameters, em.p_timeVariables);
                    }
                    break;
                }
            }
        }
    }

    private static void setWindTurbines(EnergyModel em, double allocatedWindPower_MW, List<GCEnergyProduction> gcListProduction) {
        for (GCEnergyProduction gc : gcListProduction) {
            for (J_EAProduction j_ea : gc.c_productionAssets) {
                if (j_ea.getEAType() == OL_EnergyAssetType.WINDMILL) {
                    if (!gc.f_isActive()) {
                        gc.f_setActive(true, em.p_timeParameters, em.p_timeVariables);
                    }
                    double allocatedWindPower_kW = roundToInt(1000 * allocatedWindPower_MW);
                    j_ea.setCapacityElectric_kW(allocatedWindPower_kW, gc);
                    gc.v_liveConnectionMetaData.setCapacities_kW(gc.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(), allocatedWindPower_kW, allocatedWindPower_kW);

                    if (allocatedWindPower_MW == 0) {
                        gc.f_setActive(false, em.p_timeParameters, em.p_timeVariables);
                    }
                    break;
                }
            }
        }
    }

    private static void setGridBatteries(EnergyModel em, double allocatedStorageCapacity_kWh, List<GCGridBattery> gcListGridBatteries) {
        for (GCGridBattery gc : gcListGridBatteries) {
            if (gc.p_batteryAsset == null) {
                throw new RuntimeException("GCGridBattery found without p_batteryAsset");
            }
            J_EAStorageElectric batteryAsset = gc.p_batteryAsset;
            if (!gc.f_isActive()) {
                gc.f_setActive(true, em.p_timeParameters, em.p_timeVariables);
            }

            double allocatedElecticCapacity_kW = allocatedStorageCapacity_kWh / em.avgc_data.p_avgRatioBatteryCapacity_v_Power;
            if (batteryAsset.getCapacityElectric_kW() > 0 && batteryAsset.getStorageCapacity_kWh() > 0) { // keep power/storage ratio
                allocatedElecticCapacity_kW = allocatedStorageCapacity_kWh * (batteryAsset.getStorageCapacity_kWh() / batteryAsset.getCapacityElectric_kW());
            }
            batteryAsset.setCapacityElectric_kW(allocatedElecticCapacity_kW);
            batteryAsset.setStorageCapacity_kWh(allocatedStorageCapacity_kWh, gc);
            gc.v_liveConnectionMetaData.setCapacities_kW(allocatedElecticCapacity_kW, allocatedElecticCapacity_kW, allocatedElecticCapacity_kW);

            if (allocatedStorageCapacity_kWh == 0) {
                gc.f_setActive(false, em.p_timeParameters, em.p_timeVariables);
            }
        }
    }

}
