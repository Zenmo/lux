package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;

import energy.lux.LUX_Demo_Model.AnchorCheck;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.J_AssetsMetaData;
import energy.lux.parity.ParityHarness;
import energy.lux.uiservices.scenarios.SerializedScenario;
import energy.lux.uiservices.serialization.SerializerUtil;
import org.junit.jupiter.api.Test;

public class RoundTripSerializationResultsTest {

    @Test
    void aDeserialisedModelReproducesTheOriginalRunBitExactly() {
        SurveyProvider.assertFixture();

        long t0 = System.currentTimeMillis();
        EnergyModel original = ParityHarness.buildAndRun(ProjectSettingsBuilder.getProjectSettings(), false, AnchorCheck.SCENARIO, null);
        original.f_runRapidSimulation();
        AnchorCheck.report("BUSINESSPARK original", original, t0);

        double consumed = original.v_totalEnergyConsumed_MWh;
        double produced = original.v_totalEnergyProduced_MWh;
        double imported = original.v_totalEnergyImport_MWh;
        double exported = original.v_totalEnergyExport_MWh;
        double deltaStored = original.v_totalDeltaStoredEnergy_MWh;
        int gridConnections = original.c_gridConnections.size();
        int energyAssets = original.c_energyAssets.size();

        String json = SerializerUtil.serialize(original);
        EnergyModel restored = new SerializedScenario("rt", "rt", "rt", "rt", json).applyScenario(original);

        long t1 = System.currentTimeMillis();
        restored.f_runRapidSimulation();
        AnchorCheck.report("BUSINESSPARK restored", restored, t1);

        assertEquals(gridConnections, restored.c_gridConnections.size(), "gridConnections survived the round trip");
        assertEquals(energyAssets, restored.c_energyAssets.size(), "energyAssets survived the round trip");

        assertEquals(consumed, restored.v_totalEnergyConsumed_MWh, "consumed_MWh after round trip (bit-exact)");
        assertEquals(produced, restored.v_totalEnergyProduced_MWh, "produced_MWh after round trip (bit-exact)");
        assertEquals(imported, restored.v_totalEnergyImport_MWh, "import_MWh after round trip (bit-exact)");
        assertEquals(exported, restored.v_totalEnergyExport_MWh, "export_MWh after round trip (bit-exact)");
        assertEquals(deltaStored, restored.v_totalDeltaStoredEnergy_MWh, "deltaStored_MWh after round trip (bit-exact)");

        J_AssetsMetaData ofActiveConnections = new J_AssetsMetaData(restored);
        ofActiveConnections.updateActiveAssetData(restored.c_gridConnections);
        assertEquals(ofActiveConnections.activeAssetFlows, restored.v_rapidRunData.assetsMetaData.activeAssetFlows, "only asset flows of active connections after round trip");

        AnchorCheck.assertBalanceCloses("BUSINESSPARK restored", restored);
    }
}
