package energy.lux.engine.managementclasses.assetmanagements.heatingmanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.GridNode;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.GCDistrictHeating;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_HeatNodeType;
import java.util.*;

/**
 * J_HeatingFunctionLibrary
 */
public abstract class J_HeatingFunctionLibrary {
    public static double heatingDaysAvgTempTreshold_degC = 18;
    public static double heatLossByWindowVentilationMultiplier = 5;

    public static double manageHotWaterHeatBuffer(
            J_EAStorageHeat hotWaterBuffer,
            double hotWaterDemand_kW,
            double availableHeatingPower_kWth,
            double timeStep_h,
            J_TimeVariables timeVariables,
            GridConnection gc
    ) {
        if (hotWaterDemand_kW > availableHeatingPower_kWth
                + hotWaterBuffer.getCurrentStateOfCharge_kWh() / timeStep_h) {
            throw new RuntimeException("Hot water demand is higher than available power.");
        }
        // Heating asset should always try to fill the heat buffer as fast as possible.
        double hotWaterDemandFromHeatingAsset_kW = min(
                availableHeatingPower_kWth,
                hotWaterDemand_kW
                + (hotWaterBuffer.getStorageCapacity_kWh() - hotWaterBuffer.getCurrentStateOfCharge_kWh()) / timeStep_h
        );
        double heatIntoBuffer_kW = hotWaterDemandFromHeatingAsset_kW - hotWaterDemand_kW;

        double powerFraction_fr = heatIntoBuffer_kW / hotWaterBuffer.getCapacityHeat_kW();
        gc.f_updateFlexAssetFlows(hotWaterBuffer, powerFraction_fr, timeVariables);

        return hotWaterDemandFromHeatingAsset_kW;
    }

    public static void setWindowVentilation_fr(J_EABuilding dwelling, double windowOpenSetpoint_degc) {
        double additionalVentilation_fr = 0;

        if (dwelling.getCurrentTemperature() > windowOpenSetpoint_degc
                && dwelling.getAmbientTemperature_degC() < dwelling.getCurrentTemperature()) {
            additionalVentilation_fr = heatLossByWindowVentilationMultiplier;
        }
        dwelling.setAdditionalVentilation_fr(additionalVentilation_fr);
    }

    /*
  public void setHeatingDaysSetpoint_degC(double value) {
  	this.heatingDaysSetpoint_degC = value;
  }
  public double getHeatingDaysSetpoint_degC() {
  	return this.heatingDaysSetpoint_degC;
  }*/
    public static double managePTAndHotWaterHeatBuffer(
            J_EAStorageHeat hotWaterBuffer,
            List<J_EAProduction> ptAssets,
            double hotWaterDemand_kW,
            J_TimeVariables timeVariables,
            GridConnection gc
    ) {
        // Calculate the pt production
        double ptProduction_kW = 0;
        for (J_EA j_ea : ptAssets) {
            ptProduction_kW -= j_ea.getLastFlows().get(OL_EnergyCarriers.HEAT);
        }
        // Calculate the remaining hot water energy need after pt production, also calculate the
        // remaining unused pt production
        double remainingHotWater_kW =
                max(
                        // Need to do this, because pt has already compensated the hot
                        0,
                        hotWaterDemand_kW - ptProduction_kW
        );
        // water demand in the gc flows, so just need to update this
        // value
        double remainingPTProduction_kW = max(0, ptProduction_kW - hotWaterDemand_kW);

        if (hotWaterBuffer != null) {
            double chargeSetpoint_kW = 0;
            if (remainingHotWater_kW > 0) {
                chargeSetpoint_kW = -remainingHotWater_kW;
            } else if (remainingPTProduction_kW > 0) {
                chargeSetpoint_kW = remainingPTProduction_kW;
            }
            double powerFraction_fr = chargeSetpoint_kW / hotWaterBuffer.getCapacityHeat_kW();
            gc.f_updateFlexAssetFlows(hotWaterBuffer, powerFraction_fr, timeVariables);

            double heatBufferCharge_kW = hotWaterBuffer.getLastFlows().get(OL_EnergyCarriers.HEAT);

            if (remainingHotWater_kW > 0) {
                // Only if the current pt production, wasnt enough, adjust the hotwater demand with
                // the buffer, cause then the buffer will have tried to discharge
                remainingHotWater_kW = max(0, remainingHotWater_kW + heatBufferCharge_kW);
            } else {
                // Curtail the remaining pt that is not used for hot water
                remainingPTProduction_kW = max(0, remainingPTProduction_kW - heatBufferCharge_kW);
            }
        }
        if (remainingPTProduction_kW > 0) {
            // Heat (for now always curtail over produced heat!)
            for (J_EAProduction j_ea : ptAssets) {
                J_FlowPacket flowPacket =
                        j_ea.curtailEnergyCarrierProduction(OL_EnergyCarriers.HEAT, remainingPTProduction_kW);
                gc.f_removeFlows(flowPacket, j_ea);
                // Curtailed energyUse_kW will be a negative number when curtailing a
                remainingPTProduction_kW += flowPacket.energyUse_kW;
                // production asset, hence the += !
                if (remainingPTProduction_kW <= 0) {
                    break;
                }
            }
        }
        return remainingHotWater_kW;
    }

    /**
     * Calculates the total heat balance demand and losses across the heat grid connected to the given district heating connection.
     */
    public static double calculateCurrentHeatBalanceOnHeatGrid_kW(GCDistrictHeating gc) {
        if (gc.p_parentNodeHeat == null) {
            return 0.0;
        }
        List<GridConnection> allLowerLVLConsumerGridConnections = findAll(
                gc.p_parentNodeHeat.f_getAllLowerLVLConnectedGridConnections(),
                lowerLVLGC -> !(lowerLVLGC instanceof GCDistrictHeating)
        );
        // Heat consumption
        double currentHeatrequest_kW = sum(
                allLowerLVLConsumerGridConnections,
                lowerLVLGC -> lowerLVLGC.fm_currentBalanceFlows_kW.get(OL_EnergyCarriers.HEAT)
        );
        // Heat distribution to consumer losses
        currentHeatrequest_kW += sum(
                allLowerLVLConsumerGridConnections,
                lowerLVLGC -> lowerLVLGC.p_parentNodeHeat.p_heatLossFactorDistribution_kW
        );
        // Heat transport to heatnodes losses
        List<GridNode> transportNodes = findAll(
                gc.p_parentNodeHeat.f_getLowerLVLConnectedGridNodes(),
                lowerLVLGN -> lowerLVLGN.p_heatNodeType == OL_HeatNodeType.TRANSPORT
        );
        for (GridNode transportNode : transportNodes) {
            for (GridNode childHeatNode : transportNode.f_getConnectedGridNodes()) {
                if (!childHeatNode.f_getConnectedGridConnections().isEmpty()
                        || (!childHeatNode.f_getConnectedGridNodes().isEmpty()
                            && !childHeatNode.f_getAllLowerLVLConnectedGridConnections().isEmpty())) {
                    currentHeatrequest_kW += transportNode.f_calculateHeatNodeTransportLoss_kW(
                            childHeatNode.p_latitude,
                            childHeatNode.p_longitude
                    );
                }
            }
        }
        return currentHeatrequest_kW;
    }
}
