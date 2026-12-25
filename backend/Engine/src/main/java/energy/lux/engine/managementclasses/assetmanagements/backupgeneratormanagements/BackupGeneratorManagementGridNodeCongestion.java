package energy.lux.engine.managementclasses.assetmanagements.backupgeneratormanagements;

import static com.anylogic.engine.UtilitiesCollection.findAll;
import static java.lang.Math.max;
import static java.lang.Math.min;

import java.util.List;

import energy.lux.engine.GridNode;
import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.dataclasses.TimeVariables;
import energy.lux.engine.energyassets.EAConversion;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;

public class BackupGeneratorManagementGridNodeCongestion implements I_BackupGeneratorManagement {
    private GridConnection gc;
    private TimeParameters timeParameters;
    private GridNode targetGridNode;
    private double maximumGridNodeLoad_fr = 0.95;

    public BackupGeneratorManagementGridNodeCongestion() {
    }

    public BackupGeneratorManagementGridNodeCongestion(GridConnection gc, GridNode targetGridNode, TimeParameters timeParameters) {
        this.gc = gc;
        this.targetGridNode = targetGridNode;
        this.timeParameters = timeParameters;
    }

    public BackupGeneratorManagementGridNodeCongestion(GridConnection gc, GridNode targetGridNode, double maximumGridNodeLoad_fr, TimeParameters timeParameters) {
        this.gc = gc;
        this.targetGridNode = targetGridNode;
        this.maximumGridNodeLoad_fr = maximumGridNodeLoad_fr;
        this.timeParameters = timeParameters;
    }

    public void manageBackupGenerator(TimeVariables timeVariables) {
        List<EAConversion> backupGenerators = getBackupGenerators();

        double previousBackupGeneratorOutput_kW = 0;
        for (EAConversion backupGenerator : backupGenerators) {
            previousBackupGeneratorOutput_kW += max(0, -backupGenerator.getLastFlows().get(OL_EnergyCarriers.ELECTRICITY));
        }

        double gridNodeLoadWithoutBackupGenerators_kW = targetGridNode.currentLoad_kW + previousBackupGeneratorOutput_kW;
        double maximumGridNodeLoad_kW = maximumGridNodeLoad_fr * targetGridNode.capacity_kW;
        double remainingSetpoint_kW = max(0, gridNodeLoadWithoutBackupGenerators_kW - maximumGridNodeLoad_kW);

        double availableFeedinCapacity_kW = max(0, gc.liveConnectionMetaData.getContractedFeedinCapacity_kW() + gc.currentBalanceFlowsMap_kW.get(OL_EnergyCarriers.ELECTRICITY));
        remainingSetpoint_kW = min(remainingSetpoint_kW, availableFeedinCapacity_kW);

        for (EAConversion backupGenerator : backupGenerators) {
            double backupGeneratorSetpoint_kW = min(remainingSetpoint_kW, backupGenerator.getOutputCapacity_kW());
            double backupGeneratorPowerFraction_fr = backupGenerator.getOutputCapacity_kW() > 0 ? backupGeneratorSetpoint_kW / backupGenerator.getOutputCapacity_kW() : 0;
            gc.updateFlexAssetFlows(backupGenerator, backupGeneratorPowerFraction_fr, timeVariables);
            remainingSetpoint_kW -= backupGeneratorSetpoint_kW;
        }
    }

    private List<EAConversion> getBackupGenerators() {
        return findAll(gc.conversionAssets, asset -> asset.getEAType() == OL_EnergyAssetType.DIESEL_GENERATOR || asset.getEAType() == OL_EnergyAssetType.METHANE_GENERATOR || asset.getEAType() == OL_EnergyAssetType.FUEL_CELL);
    }

    public GridNode getTargetGridNode() {
        return targetGridNode;
    }

    public void setTargetGridNode(GridNode targetGridNode) {
        this.targetGridNode = targetGridNode;
    }

    public double getMaximumGridNodeLoad_fr() {
        return maximumGridNodeLoad_fr;
    }

    public void setMaximumGridNodeLoad_fr(double maximumGridNodeLoad_fr) {
        this.maximumGridNodeLoad_fr = maximumGridNodeLoad_fr;
    }

    public void restoreStates() {
    }

    public void storeStatesAndReset() {
    }

    @Override
    public String toString() {
        StringBuilder backupGeneratorsString = new StringBuilder();
        for (EAConversion backupGenerator : getBackupGenerators()) {
            backupGeneratorsString.append(System.lineSeparator());
            backupGeneratorsString.append(backupGenerator.toString());
        }
        return "BackupGeneratorManagementGridNodeCongestion: " + System.lineSeparator() + "Target grid node: " + (targetGridNode != null ? targetGridNode.gridNodeID : null) + System.lineSeparator() + "Max grid node load: " + maximumGridNodeLoad_fr * 100 + " %" + System.lineSeparator() + "Currently controlling backupGenerators: " + backupGeneratorsString;
    }
}
