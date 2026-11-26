package energy.lux.engine.holonalgorithms;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * One-hour timesteps, a market without feedback, congestion or taxes, so the price per kWh of heat is the day-ahead
 * price divided by the COP. The power step is large, so each slot fills in one go unless a limit says otherwise.
 */
public class J_HeatPumpSchedulerTest {
    private static final double timeStep_h = 1.0;
    private static final double largePowerStep_kW = 100.0;
    private static final double tolerance = 1e-6;

    @Test
    void oneChainWithoutLossesFillsTheCheapestEarlierSlot() {
        J_VirtualHeatChain chain = createLosslessChain(10, 0, new double[] {0, 0, 0, 4});
        J_VirtualHeatPump heatPump = createHeatPump(new double[] {4, 4, 4, 4}, new double[] {2, 2, 2, 2}, chain);

        double[] electricProfile_kW = schedule(heatPump, new double[] {30, 10, 20, 40});

        assertArrayEquals(new double[] {0, 4, 0, 0}, heatPump.getPlannedHeat_kW(chain), tolerance);
        assertArrayEquals(new double[] {0, 2, 0, 0}, electricProfile_kW, tolerance);
    }

    /**
     * Only 2 kWh fits in the cheap timestep 1 and holds until the draw; the rest goes in the draw's own timestep, the
     * only one with room left under the ceiling.
     */
    @Test
    void theCeilingPushesHeatLater() {
        J_VirtualHeatChain chain = createLosslessChain(2, 0, new double[] {0, 0, 0, 4});
        J_VirtualHeatPump heatPump = createHeatPump(new double[] {4, 4, 4, 4}, new double[] {2, 2, 2, 2}, chain);

        schedule(heatPump, new double[] {30, 10, 20, 40});

        assertArrayEquals(new double[] {0, 2, 0, 2}, heatPump.getPlannedHeat_kW(chain), tolerance);
    }

    /**
     * All of the chain is RC heat battery, with τ = 10 h. Heat put in at hour 0 loses a tenth an hour, so the
     * house needs 4 / 0.81 kWh then to have 4 kWh left for the draw in hour 2.
     */
    @Test
    void heatInTheHeatBatteryLeaks() {
        J_VirtualHeatChain chain = new J_VirtualHeatChain(20, 0, 10, 0, new double[] {0, 0, 4});
        J_VirtualHeatPump heatPump = createHeatPump(new double[] {10, 10, 10}, new double[] {1, 1, 1}, chain);

        schedule(heatPump, new double[] {10, 50, 50});

        assertArrayEquals(new double[] {4 / 0.81, 0, 0}, heatPump.getPlannedHeat_kW(chain), tolerance);
        assertEquals(0, chain.getContent_kWh(heatPump.getPlannedHeat_kW(chain), timeStep_h)[2], tolerance);
    }

    /**
     * The buffer of 5 kWh does not leak, the heat above it does: below the buffer capacity the plan holds without loss.
     */
    @Test
    void onlyHeatAboveTheBufferLeaks() {
        J_VirtualHeatChain chain = new J_VirtualHeatChain(20, 5, 10, 0, new double[] {0, 0, 4});

        double[] content_kWh = chain.getContent_kWh(new double[] {6, 0, 0}, timeStep_h);

        assertArrayEquals(new double[] {6, 5.9, 1.81}, content_kWh, tolerance);
    }

    /**
     * Both chains need 4 kWh in hour 1 and hour 0 is cheaper, but the heat pump makes 4 kW at most: the hot water
     * chain, the first one, gets hour 0 and the space heating chain the rest.
     */
    @Test
    void twoChainsShareTheHeatPumpAtItsMaximum() {
        J_VirtualHeatChain hotWater = createLosslessChain(10, 0, new double[] {0, 4});
        J_VirtualHeatChain spaceHeating = createLosslessChain(10, 0, new double[] {0, 4});
        J_VirtualHeatPump heatPump = new J_VirtualHeatPump(
                new double[] {4, 4},
                new double[] {1, 1},
                largePowerStep_kW,
                List.of(hotWater, spaceHeating)
        );

        double[] electricProfile_kW = schedule(heatPump, new double[] {10, 50});

        assertArrayEquals(new double[] {4, 0}, heatPump.getPlannedHeat_kW(hotWater), tolerance);
        assertArrayEquals(new double[] {0, 4}, heatPump.getPlannedHeat_kW(spaceHeating), tolerance);
        assertArrayEquals(new double[] {4, 4}, electricProfile_kW, tolerance);
    }

    /**
     * The compressor takes 2 kW. Hot water at a COP of 2 needs all of it for its 4 kWh in the cheap hour 0, so space
     * heating, at the COP of 4 of the heat pump, waits for hour 1. At a single COP of 4 both would fit in hour 0.
     */
    @Test
    void theHotWaterChainTakesTheCompressorAtItsOwnCOP() {
        J_VirtualHeatChain hotWater = createLosslessChain(10, 0, new double[] {0, 4});
        hotWater.setCOP_r(new double[] {2, 2});
        J_VirtualHeatChain spaceHeating = createLosslessChain(10, 0, new double[] {0, 4});
        J_VirtualHeatPump heatPump = new J_VirtualHeatPump(
                new double[] {8, 8},
                new double[] {4, 4},
                largePowerStep_kW,
                List.of(hotWater, spaceHeating)
        );

        double[] electricProfile_kW = schedule(heatPump, new double[] {10, 50});

        assertArrayEquals(new double[] {4, 0}, heatPump.getPlannedHeat_kW(hotWater), tolerance);
        assertArrayEquals(new double[] {0, 4}, heatPump.getPlannedHeat_kW(spaceHeating), tolerance);
        assertArrayEquals(new double[] {2, 1}, electricProfile_kW, tolerance);
    }

    @Test
    void aShortfallThatCannotBePlacedIsUnmet() {
        J_VirtualHeatChain chain = createLosslessChain(10, 0, new double[] {0, 4, 1});
        J_VirtualHeatPump heatPump = createHeatPump(new double[] {1, 1, 1}, new double[] {1, 1, 1}, chain);

        schedule(heatPump, new double[] {10, 20, 30});

        assertArrayEquals(new double[] {1, 1, 1}, heatPump.getPlannedHeat_kW(chain), tolerance);
        // 2 kWh short in hour 1; hour 2 brings in as much as it draws, so the deficit does not grow.
        assertEquals(2, chain.unmetHeat_kWh, tolerance);
    }

    @Test
    void aHybridLeavesWhatCannotBePlacedToItsGasBurner() {
        J_VirtualHeatChain chain = createLosslessChain(10, 0, new double[] {0, 4});
        chain.setBackupCoversShortfall(true);
        J_VirtualHeatPump heatPump = createHeatPump(new double[] {1, 0}, new double[] {3.5, 2.5}, chain);

        schedule(heatPump, new double[] {10, 20});

        assertArrayEquals(new double[] {1, 0}, heatPump.getPlannedHeat_kW(chain), tolerance);
        assertArrayEquals(new double[] {0, 3}, chain.backupHeat_kW, tolerance);
        assertEquals(0, chain.unmetHeat_kWh, tolerance);
    }

    /**
     * The next day draws 6 kW for two hours against 4 kW of heat pump: 4 kWh has to be in hand at midnight.
     */
    @Test
    void theEndOfDayFloorKeepsUpWithTheNextDay() {
        double floor_kWh = J_HeatPumpScheduler.calculateEndOfDayFloor_kWh(
                new double[] {6, 6, 0, 0},
                new double[] {4, 4, 4, 4},
                0,
                timeStep_h
        );
        J_VirtualHeatChain chain = createLosslessChain(10, 0, new double[] {0, 0});
        chain.setEndOfDayFloor_kWh(floor_kWh);
        J_VirtualHeatPump heatPump = createHeatPump(new double[] {10, 10}, new double[] {1, 1}, chain);

        schedule(heatPump, new double[] {10, 50});

        assertEquals(4, floor_kWh, tolerance);
        assertArrayEquals(new double[] {4, 0}, heatPump.getPlannedHeat_kW(chain), tolerance);
    }

    /**
     * The next day's first cheap slot is hour 2: the chain holds the 1 + 2 kWh drawn before it. After that the 6 kW
     * draw runs 2 kWh ahead of the heat pump, which comes on top. The plan heats the floor in today's cheap hour.
     */
    @Test
    void theEndOfDayFloorHoldsTheDrawsUntilTheFirstCheapSlot() {
        double floor_kWh = J_HeatPumpScheduler.calculateEndOfDayFloor_kWh(
                new double[] {1, 2, 6, 0},
                new double[] {4, 4, 4, 4},
                2,
                timeStep_h
        );
        J_VirtualHeatChain chain = createLosslessChain(10, 0, new double[] {0, 0, 0});
        chain.setEndOfDayFloor_kWh(floor_kWh);
        J_VirtualHeatPump heatPump = createHeatPump(new double[] {10, 10, 10}, new double[] {1, 1, 1}, chain);

        schedule(heatPump, new double[] {50, 10, 40});

        assertEquals(5, floor_kWh, tolerance);
        assertArrayEquals(new double[] {0, 5, 0}, heatPump.getPlannedHeat_kW(chain), tolerance);
    }

    /**
     * The ISIE aggregator gives a hybrid unlimited heat after the first cheap slot: its gas burner covers the rest.
     */
    @Test
    void anUnlimitedHeatPumpLeavesOnlyTheDrawsUntilTheFirstCheapSlot() {
        double floor_kWh = J_HeatPumpScheduler.calculateEndOfDayFloor_kWh(
                new double[] {1, 2, 6, 0},
                filled(4, Double.POSITIVE_INFINITY),
                2,
                timeStep_h
        );

        assertEquals(3, floor_kWh, tolerance);
    }

    @Test
    void heatComesInPowerSteps() {
        J_VirtualHeatChain chain = createLosslessChain(10, 0, new double[] {0, 0, 0, 6});
        J_VirtualHeatPump heatPump = new J_VirtualHeatPump(
                new double[] {8, 8, 8, 8},
                new double[] {2, 2, 2, 2},
                1.0,
                List.of(chain)
        );

        schedule(heatPump, new double[] {10, 10, 10, 10});

        // Equal prices go to the latest slot, where heat leaks the shortest; steps of 2 kW heat fill it to 6.
        assertArrayEquals(new double[] {0, 0, 0, 6}, heatPump.getPlannedHeat_kW(chain), tolerance);
    }

    @Test
    void justInTimeHeatsWhatEachTimestepLacks() {
        J_VirtualHeatChain chain = createLosslessChain(10, 2, new double[] {1, 2, 3});
        J_VirtualHeatPump heatPump = createHeatPump(new double[] {10, 10, 10}, new double[] {2, 2, 2}, chain);

        double[] electricProfile_kW = J_HeatPumpScheduler.scheduleJustInTime(heatPump, timeStep_h);

        assertArrayEquals(new double[] {0, 1, 3}, heatPump.getPlannedHeat_kW(chain), tolerance);
        assertArrayEquals(new double[] {0, 0.5, 1.5}, electricProfile_kW, tolerance);
    }

    @Test
    void theScheduleNeverLeavesAChainBelowEmptyWhenItCanBeHelped() {
        double[] draw_kW = {1, 0, 3, 0.5, 2, 0, 0, 4};
        J_VirtualHeatChain chain = new J_VirtualHeatChain(12, 6, 20, 1, draw_kW);
        J_VirtualHeatPump heatPump = new J_VirtualHeatPump(
                filled(8, 3),
                filled(8, 3),
                0.1,
                List.of(chain)
        );

        schedule(heatPump, new double[] {50, 20, 80, 10, 90, 30, 60, 70});

        double[] content_kWh = chain.getContent_kWh(heatPump.getPlannedHeat_kW(chain), timeStep_h);
        for (int i = 0; i < content_kWh.length; i++) {
            assertTrue(content_kWh[i] > -tolerance, "below empty in timestep " + i);
            assertTrue(content_kWh[i] < 12 + tolerance, "overflows in timestep " + i);
            assertTrue(heatPump.getRoom_kW(0, i) > -tolerance, "heat pump above its maximum in timestep " + i);
        }
        assertEquals(0, chain.unmetHeat_kWh, tolerance);
    }

    private static J_VirtualHeatChain createLosslessChain(double capacity_kWh, double initialContent_kWh, double[] draw_kW) {
        return new J_VirtualHeatChain(capacity_kWh, capacity_kWh, Double.POSITIVE_INFINITY, initialContent_kWh, draw_kW);
    }

    private static J_VirtualHeatPump createHeatPump(double[] maxHeat_kW, double[] COP_r, J_VirtualHeatChain chain) {
        return new J_VirtualHeatPump(maxHeat_kW, COP_r, largePowerStep_kW, List.of(chain));
    }

    private static double[] schedule(J_VirtualHeatPump heatPump, double[] priceCurve_eurpMWh) {
        J_VirtualMarket market = new J_VirtualMarket(priceCurve_eurpMWh, 0.0, Double.MAX_VALUE, 0.0);
        return J_HeatPumpScheduler.scheduleWrapper(new double[priceCurve_eurpMWh.length], heatPump, market, timeStep_h);
    }

    private static double[] filled(int length, double value) {
        double[] values = new double[length];
        Arrays.fill(values, value);
        return values;
    }
}
