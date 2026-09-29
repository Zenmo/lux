package energy.lux.engine.gridconnections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.gridconnections.CustomGridConnections.AreaProblem;
import energy.lux.engine.gridconnections.CustomGridConnections.Kind;
import org.junit.jupiter.api.Test;

/**
 * The checks on an area a user draws for a solar park, without a model. Building and changing the drawn
 * connections themselves needs a loaded project and is tested on the demo model.
 */
public class CustomGridConnectionsTest {

    private static final double[] SQUARE = {52.0, 4.0, 52.0, 4.01, 52.01, 4.01, 52.01, 4.0};

    @Test
    void aSquareIsAUsableArea() {
        assertNull(CustomGridConnections.checkArea(SQUARE));
    }

    @Test
    void anAreaNeedsThreeCorners() {
        assertEquals(AreaProblem.TOO_FEW_CORNERS, CustomGridConnections.checkArea(new double[] {52.0, 4.0, 52.1, 4.1}));
        assertEquals(AreaProblem.TOO_FEW_CORNERS, CustomGridConnections.checkArea(new double[0]));
        assertEquals(AreaProblem.TOO_FEW_CORNERS, CustomGridConnections.checkArea(null));
        assertNull(CustomGridConnections.checkArea(new double[] {52.0, 4.0, 52.1, 4.1, 52.0, 4.1}), "a triangle is fine");
    }

    @Test
    void aCornerNeedsBothItsNumbers() {
        assertEquals(AreaProblem.TOO_FEW_CORNERS,
                CustomGridConnections.checkArea(new double[] {52.0, 4.0, 52.1, 4.1, 52.0, 4.1, 52.1}));
    }

    @Test
    void theLinesOfAnAreaMayNotCross() {
        double[] bowTie = {52.0, 4.0, 52.1, 4.1, 52.0, 4.1, 52.1, 4.0};
        assertEquals(AreaProblem.LINES_CROSS, CustomGridConnections.checkArea(bowTie));
    }

    @Test
    void onlyASolarParkIsDrawnAsAnArea() {
        assertTrue(Kind.SOLARFARM.isDrawnAsArea());
        assertFalse(Kind.WINDFARM.isDrawnAsArea());
        assertFalse(Kind.BATTERY.isDrawnAsArea());
    }
}
