package energy.lux.engine.managementclasses.assetmanagements.backupgeneratormanagements;

import static com.anylogic.engine.UtilitiesCollection.findAll;
import static java.lang.Math.max;
import static java.lang.Math.min;

import java.util.List;

import energy.lux.engine.GridNode;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.energyassets.J_EAConversion;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;

public class J_BackupGeneratorManagementGridNodeCongestion implements I_BackupGeneratorManagement {
    private GridConnection gc;
    private J_TimeParameters timeParameters;
    private GridNode targetGridNode;
    private double maxGridNodeLoad_fr = 0.95;

    public J_BackupGeneratorManagementGridNodeCongestion() {
    }

    public J_BackupGeneratorManagementGridNodeCongestion(GridConnection gc, GridNode targetGridNode, J_TimeParameters timeParameters) {
        this.gc = gc;
        this.targetGridNode = targetGridNode;
        this.timeParameters = timeParameters;
    }

    public J_BackupGeneratorManagementGridNodeCongestion(GridConnection gc, GridNode targetGridNode, double maxGridNodeLoad_fr, J_TimeParameters timeParameters) {
        this.gc = gc;
        this.targetGridNode = targetGridNode;
        this.maxGridNodeLoad_fr = maxGridNodeLoad_fr;
        this.timeParameters = timeParameters;
    }

    public void manageBackupGenerator(J_TimeVariables timeVariables) {
        List<J_EAConversion> backupGenerators = getBackupGenerators();

        double previousBackupGeneratorOutput_kW = 0;
        for (J_EAConversion backupGenerator : backupGenerators) {
            previousBackupGeneratorOutput_kW += max(0, -backupGenerator.getLastFlows().get(OL_EnergyCarriers.ELECTRICITY));
        }

        double gridNodeLoadWithoutBackupGenerators_kW = targetGridNode.v_currentLoad_kW + previousBackupGeneratorOutput_kW;
        double maxGridNodeLoad_kW = maxGridNodeLoad_fr * targetGridNode.p_capacity_kW;
        double remainingSetpoint_kW = max(0, gridNodeLoadWithoutBackupGenerators_kW - maxGridNodeLoad_kW);

        double availableFeedinCapacity_kW = max(0, gc.v_liveConnectionMetaData.getContractedFeedinCapacity_kW() + gc.fm_currentBalanceFlows_kW.get(OL_EnergyCarriers.ELECTRICITY));
        remainingSetpoint_kW = min(remainingSetpoint_kW, availableFeedinCapacity_kW);

        for (J_EAConversion backupGenerator : backupGenerators) {
            double backupGeneratorSetpoint_kW = min(remainingSetpoint_kW, backupGenerator.getOutputCapacity_kW());
            double backupGeneratorPowerFraction_fr = backupGenerator.getOutputCapacity_kW() > 0 ? backupGeneratorSetpoint_kW / backupGenerator.getOutputCapacity_kW() : 0;
            gc.f_updateFlexAssetFlows(backupGenerator, backupGeneratorPowerFraction_fr, timeVariables);
            remainingSetpoint_kW -= backupGeneratorSetpoint_kW;
        }
    }

    private List<J_EAConversion> getBackupGenerators() {
        return findAll(gc.c_conversionAssets, asset -> asset.getEAType() == OL_EnergyAssetType.DIESEL_GENERATOR || asset.getEAType() == OL_EnergyAssetType.METHANE_GENERATOR || asset.getEAType() == OL_EnergyAssetType.FUEL_CELL);
    }

    public GridNode getTargetGridNode() {
        return targetGridNode;
    }

    public void setTargetGridNode(GridNode targetGridNode) {
        this.targetGridNode = targetGridNode;
    }

    public double getMaxGridNodeLoad_fr() {
        return maxGridNodeLoad_fr;
    }

    public void setMaxGridNodeLoad_fr(double maxGridNodeLoad_fr) {
        this.maxGridNodeLoad_fr = maxGridNodeLoad_fr;
    }

    public void restoreStates() {
    }

    public void storeStatesAndReset() {
    }

    @Override
    public String toString() {
        StringBuilder backupGeneratorsString = new StringBuilder();
        for (J_EAConversion backupGenerator : getBackupGenerators()) {
            backupGeneratorsString.append(System.lineSeparator());
            backupGeneratorsString.append(backupGenerator.toString());
        }
        return "J_BackupGeneratorManagementGridNodeCongestion: " + System.lineSeparator() + "Target grid node: " + (targetGridNode != null ? targetGridNode.p_gridNodeID : null) + System.lineSeparator() + "Max grid node load: " + maxGridNodeLoad_fr * 100 + " %" + System.lineSeparator() + "Currently controlling backupGenerators: " + backupGeneratorsString;
    }
}
