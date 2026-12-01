package energy.lux.engine.energyassets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import energy.lux.engine.I_AssetOwner;
import energy.lux.engine.dataclasses.J_FlowPacket;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import org.junit.jupiter.api.Test;

/**
 * The iron powder burner burns iron powder for heat, as much as it is asked for.
 */
public class J_EAConversionIronPowderBurnerTest {
    private static final double TOL = 1e-6;
    private final J_TimeParameters timeParameters = new J_TimeParameters(0.25, 2025, 0.0, 8760.0, 18, 49);
    private final J_TimeVariables timeVariables = new J_TimeVariables(0, timeParameters);

    private J_EAConversionIronPowderBurner burner() {
        // 1500 kW of heat, 90% efficient.
        return new J_EAConversionIronPowderBurner(new StubOwner(), 1500.0, 0.9, timeParameters, 90.0);
    }

    @Test
    void burnsIronPowderForHeat() {
        J_EAConversionIronPowderBurner burner = burner();

        assertEquals(OL_EnergyAssetType.IRON_POWDER_BURNER, burner.getEAType());
        assertEquals(OL_EnergyCarriers.HEAT, burner.getEnergyCarrierProduced());
        assertEquals(1500.0 / 0.9, burner.getInputCapacity_kW(), TOL);
    }

    @Test
    void deliversWhatIsAskedForAtItsEfficiency() {
        J_FlowPacket flows = burner().f_updateAllFlows(0.5, timeVariables);

        assertEquals(-750.0, flows.flowsMap.get(OL_EnergyCarriers.HEAT), TOL);
        assertEquals(750.0 / 0.9, flows.flowsMap.get(OL_EnergyCarriers.IRON_POWDER), TOL);
        assertEquals(750.0 / 0.9 - 750.0, flows.energyUse_kW, TOL);
    }

    @Test
    void askedForLittleItBurnsOnlyForThat() {
        J_FlowPacket flows = burner().f_updateAllFlows(0.05, timeVariables);
        // 75 kW of heat: no minimum power keeps it burning for more.
        assertEquals(-75.0, flows.flowsMap.get(OL_EnergyCarriers.HEAT), TOL);
        assertEquals(75.0 / 0.9, flows.flowsMap.get(OL_EnergyCarriers.IRON_POWDER), TOL);
        assertEquals(75.0 / 0.9 - 75.0, flows.energyUse_kW, TOL);
    }

    @Test
    void offItBurnsNothing() {
        J_FlowPacket flows = burner().f_updateAllFlows(0.0, timeVariables);

        assertEquals(0.0, flows.flowsMap.get(OL_EnergyCarriers.HEAT), TOL);
        assertEquals(0.0, flows.flowsMap.get(OL_EnergyCarriers.IRON_POWDER), TOL);
        assertEquals(0.0, flows.energyUse_kW, TOL);
    }

    @Test
    void refusesAnEmptyBurner() {
        assertThrows(RuntimeException.class, () -> new J_EAConversionIronPowderBurner(
                new StubOwner(),
                0.0,
                0.9,
                timeParameters,
                90.0
        ));
    }

    private static final class StubOwner implements I_AssetOwner {
        @Override
        public void f_connectToJ_EA(J_EA ea, J_TimeParameters timeParameters) {}

        @Override
        public void f_removeTheJ_EA(J_EA ea) {}

        @Override
        public boolean f_isActive() {
            return true;
        }
    }
}
