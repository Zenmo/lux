package energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements;

import static energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements.J_EVTimelineTest.commute;
import static energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements.J_EVTimelineTest.timeSteps;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The commuter of J_EVTimelineTest with a V2G minimum of 12 kWh.
 */
public class J_V2GFloorTest {
    private static final double minimumSOC_kWh = 12;

    @Test
    void theFloorIsTheRequirementWhereThatIsAboveTheMinimum() {
        double[] floor_kWh = floorAfter(fullBattery());

        assertEquals(30.0, floor_kWh[31]);
        assertEquals(30.0, floor_kWh[30]);
        assertEquals(30.0 - 2.75, floor_kWh[29]);
    }

    @Test
    void theMinimumHoldsOnlyWhilePluggedIn() {
        double[] floor_kWh = floorAfter(fullBattery());

        assertEquals(12.0, floor_kWh[0]);
        assertEquals(0.0, floor_kWh[50], "no floor while away");
        assertEquals(12.0, floor_kWh[95], "nothing required at the end, the minimum holds");
    }

    @Test
    void anEVThatComesHomeBelowTheMinimumKeepsItsOwnStateOfCharge() {
        double[] floor_kWh = floorAfter(
                J_EVTimelineTest.commuterDay().getStateOfChargeWithoutCharging_kWh(0, J_EVTimelineTest.currentSOC_kWh)
        );

        assertEquals(10.0, floor_kWh[80], "home with 10 kWh, under the 12 kWh minimum");
    }

    private static double[] floorAfter(double[] stateOfChargeAfterObligation_kWh) {
        return J_V2GFloor.afterObligation(
                J_EVTimelineTest.commuterDay().getPluggedIn(),
                J_EVChargingRequirementTest.oneDayOf(List.of(commute)),
                minimumSOC_kWh,
                stateOfChargeAfterObligation_kWh
        );
    }

    private static double[] fullBattery() {
        double[] stateOfCharge_kWh = new double[timeSteps];
        Arrays.fill(stateOfCharge_kWh, 60);
        return stateOfCharge_kWh;
    }
}
