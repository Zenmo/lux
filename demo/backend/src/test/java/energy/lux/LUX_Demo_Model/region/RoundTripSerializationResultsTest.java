package energy.lux.LUX_Demo_Model.region;

import static org.junit.jupiter.api.Assertions.assertEquals;

import energy.lux.LUX_Demo_Model.AnchorCheck;
import energy.lux.engine.EnergyModel;
import energy.lux.loader.Loader;
import energy.lux.uiservices.scenarios.SerializedScenario;
import energy.lux.uiservices.serialization.SerializerUtil;
import org.junit.jupiter.api.Test;

public class RoundTripSerializationResultsTest {

    @Test
    void aDeserialisedModelReproducesTheOriginalRunBitExactly() {
        long t0 = System.currentTimeMillis();
        EnergyModel original = Loader.builder().project(ProjectSettingsBuilder.getProjectSettings()).user(UserBuilder.getUser()).db(new DataReaderRegion()).build().loadAndBuild();
        original.runRapidSimulation();
        AnchorCheck.report("REGION original", original, t0);

        double consumed = original.totalEnergyConsumed_MWh;
        double produced = original.totalEnergyProduced_MWh;
        double imported = original.totalEnergyImport_MWh;
        double exported = original.totalEnergyExport_MWh;
        double deltaStored = original.totalDeltaStoredEnergy_MWh;
        int gridConnections = original.gridConnections.size();
        int energyAssets = original.energyAssets.size();

        String json = SerializerUtil.serialize(original);
        EnergyModel restored = new SerializedScenario("rt", "rt", "rt", "rt", json).applyScenario(original);

        long t1 = System.currentTimeMillis();
        restored.runRapidSimulation();
        AnchorCheck.report("REGION restored", restored, t1);

        assertEquals(gridConnections, restored.gridConnections.size(), "gridConnections survived the round trip");
        assertEquals(energyAssets, restored.energyAssets.size(), "energyAssets survived the round trip");

        assertEquals(consumed, restored.totalEnergyConsumed_MWh, "consumed_MWh after round trip (bit-exact)");
        assertEquals(produced, restored.totalEnergyProduced_MWh, "produced_MWh after round trip (bit-exact)");
        assertEquals(imported, restored.totalEnergyImport_MWh, "import_MWh after round trip (bit-exact)");
        assertEquals(exported, restored.totalEnergyExport_MWh, "export_MWh after round trip (bit-exact)");
        assertEquals(deltaStored, restored.totalDeltaStoredEnergy_MWh, "deltaStored_MWh after round trip (bit-exact)");

        AnchorCheck.assertBalanceCloses("REGION restored", restored);
    }
}
