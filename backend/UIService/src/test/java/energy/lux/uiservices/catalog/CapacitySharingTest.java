package energy.lux.uiservices.catalog;

import static energy.lux.uiservices.catalog.CapacitySharingEffects.BOTH;
import static energy.lux.uiservices.catalog.CapacitySharingEffects.DELIVERY;
import static energy.lux.uiservices.catalog.CapacitySharingEffects.FEED_IN;
import static energy.lux.uiservices.catalog.CapacitySharingEffects.constructCapacitySharingArrays;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.dataclasses.J_ConnectionMetaData;
import energy.lux.engine.dataclasses.contracts.J_CapacitySharingContract;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/**
 * Pins {@link CapacitySharingEffects#constructCapacitySharingArrays} — the NFATO wizard's slider-to-24h-array
 * math — against the AnyLogic source (tabEHub/Code/Functions.java:144-215). Model-free by design: the
 * function is pure arithmetic, so this runs in milliseconds and needs no dataset.
 *
 * <p>Three source behaviours are load-bearing and easy to "fix" by accident, so they are asserted explicitly:
 * <ul>
 *   <li>the normal window {@code start < end} zeroes outside [start,end);</li>
 *   <li>the NIGHT-WRAP branch {@code start >= end} — capacity at the edges, zero in the middle;</li>
 *   <li>bug-compat: with the weekend distinction OFF the source assigns {@code weekendCapacities =
 *       weekCapacities} (r.210), i.e. the SAME array instance, not a copy. A defensive copy here would be a
 *       silent deviation, so identity is asserted.</li>
 * </ul>
 *
 * <p>Not covered here (needs a loaded model, and is pre-existing verbatim engine code rather than this port):
 * {@code J_CapacitySharingContract}'s coupling into {@code J_ConnectionMetaData.getContractedDeliveryCapacity_kW}.
 *
 * <p>Ported 2026-07-25 from the lux-refactor spike gate program
 * {@code com.zenmo.zero.catalog.CapacitySharingTest#main} to a JUnit test (marathon plan 0.2). Same
 * assertions, same numbers; {@code System.exit(1)} became failed assertions.
 */
public class CapacitySharingTest {

    @Test
    void normalWindowZeroesOutsideTheWindow() {
        double[][] arr = constructCapacitySharingArrays(8, 20, 100, false, 8, 20, 100);
        double[] week = arr[0];
        double[] weekend = arr[1];
        System.out.println("week 8-20 @100 : " + Arrays.toString(week));

        assertEquals(24, week.length, "week array length");
        assertTrue(allEqual(week, 0, 8, 0), "hours 0..7 must be 0");
        assertTrue(allEqual(week, 8, 20, 100), "hours 8..19 must be 100");
        assertTrue(allEqual(week, 20, 24, 0), "hours 20..23 must be 0");

        // bug-compat (source r.210): no distinction -> the SAME instance, not a copy
        assertSame(week, weekend, "weekend array must be the SAME instance as week when distinction is off");
    }

    @Test
    void nightWrapSharesAtTheEdgesOfTheDay() {
        double[] night = constructCapacitySharingArrays(20, 8, 50, false, 8, 20, 100)[0];
        System.out.println("week 20-8 @50  : " + Arrays.toString(night));
        assertTrue(allEqual(night, 0, 8, 50), "night wrap: hours 0..7 must be 50");
        assertTrue(allEqual(night, 8, 20, 0), "night wrap: hours 8..19 must be 0");
        assertTrue(allEqual(night, 20, 24, 50), "night wrap: hours 20..23 must be 50");
    }

    @Test
    void weekendDistinctionGivesIndependentArrays() {
        double[][] split = constructCapacitySharingArrays(8, 20, 100, true, 10, 14, 40);
        double[] wkWeek = split[0];
        double[] wkEnd = split[1];
        System.out.println("weekend 10-14  : " + Arrays.toString(wkEnd));
        assertNotSame(wkWeek, wkEnd, "with distinction ON the arrays must be separate instances");
        assertTrue(allEqual(wkEnd, 0, 10, 0), "weekend hours 0..9 must be 0");
        assertTrue(allEqual(wkEnd, 10, 14, 40), "weekend hours 10..13 must be 40");
        assertTrue(allEqual(wkEnd, 14, 24, 0), "weekend hours 14..23 must be 0");
        assertTrue(allEqual(wkWeek, 8, 20, 100), "week array must be unaffected by the weekend window");
    }

    @Test
    void radioIndicesMatchTheSource() {
        assertEquals(0, DELIVERY, "rb_capacitySharingDeliveryOrFeedin: DELIVERY");
        assertEquals(1, FEED_IN, "rb_capacitySharingDeliveryOrFeedin: FEED_IN");
        assertEquals(2, BOTH, "rb_capacitySharingDeliveryOrFeedin: BOTH");
    }

    @Test
    void invalidRadioIndexThrowsTheSourcesMessage() {
        double[] week = constructCapacitySharingArrays(8, 20, 100, false, 8, 20, 100)[0];
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> CapacitySharingEffects.setCapacitySharingContract(null, null, null, 99, week, week));
        assertEquals("Invalid Setting in rb_deliveryOrFeedin", e.getMessage(),
                "invalid radio index must throw the source's verbatim message");
    }

    /** True when every hour in [from,to) equals {@code expected}. */
    private static boolean allEqual(double[] a, int from, int to, double expected) {
        for (int i = from; i < to; i++) {
            if (a[i] != expected) return false;
        }
        return true;
    }
}
