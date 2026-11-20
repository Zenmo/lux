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
 * The iron powder burner burns iron powder for heat, and never burns below its minimum power.
 */
public class J_EAConversionIronPowderBurnerTest {
    private static final double TOL = 1e-6;
    private final J_TimeParameters timeParameters = new J_TimeParameters(0.25, 2025, 0.0, 8760.0, 18, 49);
    private final J_TimeVariables timeVariables = new J_TimeVariables(0, timeParameters);

    private J_EAConversionIronPowderBurner burner() {
        // 1500 kW of heat, 90% efficient, at least a fifth of its full power when it burns.
        return new J_EAConversionIronPowderBurner(new StubOwner(), 1500.0, 0.9, 0.2, timeParameters, 90.0);
    }

    @Test
    void burnsIronPowderForHeat() {
        J_EAConversionIronPowderBurner burner = burner();

        assertEquals(OL_EnergyAssetType.IRON_POWDER_BURNER, burner.getEAType());
        assertEquals(OL_EnergyCarriers.HEAT, burner.getEnergyCarrierProduced());
        assertEquals(1500.0 / 0.9, burner.getInputCapacity_kW(), TOL);
        assertEquals(300.0, burner.getMinimumPower_kW(), TOL);
    }

    @Test
    void aboveItsMinimumItDeliversWhatIsAskedForAtItsEfficiency() {
        J_FlowPacket flows = burner().f_updateAllFlows(0.5, timeVariables);

        assertEquals(-750.0, flows.flowsMap.get(OL_EnergyCarriers.HEAT), TOL);
        assertEquals(750.0 / 0.9, flows.flowsMap.get(OL_EnergyCarriers.IRON_POWDER), TOL);
        assertEquals(750.0 / 0.9 - 750.0, flows.energyUse_kW, TOL);
    }

    @Test
    void belowItsMinimumItBurnsAtItsMinimumAndLosesTheRest() {
        J_FlowPacket flows = burner().f_updateAllFlows(0.1, timeVariables);
        // Asked for 150 kW of heat; it burns for its minimum of 300 kW and loses the 150 kW not asked for.
        assertEquals(-150.0, flows.flowsMap.get(OL_EnergyCarriers.HEAT), TOL);
        assertEquals(300.0 / 0.9, flows.flowsMap.get(OL_EnergyCarriers.IRON_POWDER), TOL);
        assertEquals(300.0 / 0.9 - 150.0, flows.energyUse_kW, TOL);
    }

    @Test
    void offItBurnsNothing() {
        J_FlowPacket flows = burner().f_updateAllFlows(0.0, timeVariables);

        assertEquals(0.0, flows.flowsMap.get(OL_EnergyCarriers.HEAT), TOL);
        assertEquals(0.0, flows.flowsMap.get(OL_EnergyCarriers.IRON_POWDER), TOL);
        assertEquals(0.0, flows.energyUse_kW, TOL);
    }

    @Test
    void itsMinimumGrowsWithItsSize() {
        J_EAConversionIronPowderBurner burner = burner();
        burner.setOutputCapacity_kW(3000.0);

        assertEquals(600.0, burner.getMinimumPower_kW(), TOL);
    }

    @Test
    void refusesAMinimumOutsideZeroToOneAndAnEmptyBurner() {
        assertThrows(RuntimeException.class, () -> new J_EAConversionIronPowderBurner(
                new StubOwner(),
                1500.0,
                0.9,
                1.5,
                timeParameters,
                90.0
        ));
        assertThrows(RuntimeException.class, () -> new J_EAConversionIronPowderBurner(
                new StubOwner(),
                1500.0,
                0.9,
                -0.1,
                timeParameters,
                90.0
        ));
        assertThrows(RuntimeException.class, () -> new J_EAConversionIronPowderBurner(
                new StubOwner(),
                0.0,
                0.9,
                0.2,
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
