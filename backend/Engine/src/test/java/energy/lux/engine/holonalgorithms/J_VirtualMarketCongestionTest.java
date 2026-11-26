package energy.lux.engine.holonalgorithms;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * A flat price of 0, no market feedback and no taxes, so the price curves hold only the congestion term: 1000 EUR/MWh
 * for every kW the load of the coop is beyond the deadzone of 1 kW.
 */
public class J_VirtualMarketCongestionTest {
    private static final double congestionDeadzone_kW = 1.0;
    private static final double congestionFactor_eurpMWhpkW = 1000.0;
    private static final double tolerance = 1e-9;
    private static final double[] noFlex_kW = new double[1];

    @Test
    void aMoveWithoutSizeIsPricedAtTheLoadItStartsFrom() {
        J_VirtualMarket market = createMarket();

        assertEquals(200.0, market.getMarginalPriceCurveUpwards(noFlex_kW, new double[] {1.2})[0], tolerance);
        assertEquals(-200.0, market.getMarginalPriceCurveDownwards(noFlex_kW, new double[] {-1.2})[0], tolerance);
    }

    /**
     * From 0.8 kW up by 0.4 kW: the first half of the move is free, the second half rises from 0 to 200 EUR/MWh, so
     * the move costs 50 EUR/MWh on average. Down from 1.2 kW by the same move is the same path the other way.
     */
    @Test
    void aMoveThatCrossesTheDeadzonePaysForItsPartBeyondIt() {
        J_VirtualMarket market = createMarket();
        double[] step_kW = {0.4};

        assertEquals(50.0, market.getMarginalPriceCurveUpwards(noFlex_kW, new double[] {0.8}, step_kW)[0], tolerance);
        assertEquals(50.0, market.getMarginalPriceCurveDownwards(noFlex_kW, new double[] {1.2}, step_kW)[0], tolerance);
    }

    // From 1.2 kW up by 0.4 kW the term rises from 200 to 600 EUR/MWh, so the move costs 400 on average.
    @Test
    void aMoveBeyondTheDeadzonePaysTheTermHalfwayAlongIt() {
        J_VirtualMarket market = createMarket();

        assertEquals(
                400.0,
                market.getMarginalPriceCurveUpwards(noFlex_kW, new double[] {1.2}, new double[] {0.4})[0],
                tolerance
        );
    }

    // Feeding in beyond the deadzone earns the term back, as before: from -0.8 kW down by 0.4 kW.
    @Test
    void aMoveThatCrossesTheDeadzoneOfFeedingInEarnsForItsPartBeyondIt() {
        J_VirtualMarket market = createMarket();

        assertEquals(
                -50.0,
                market.getMarginalPriceCurveDownwards(noFlex_kW, new double[] {-0.8}, new double[] {0.4})[0],
                tolerance
        );
    }

    private static J_VirtualMarket createMarket() {
        return new J_VirtualMarket(new double[] {0.0}, 0.0, congestionDeadzone_kW, congestionFactor_eurpMWhpkW);
    }
}
