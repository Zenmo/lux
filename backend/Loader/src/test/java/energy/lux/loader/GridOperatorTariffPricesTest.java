package energy.lux.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.dataclasses.I_GridOperatorTariffs;
import energy.lux.engine.dataclasses.J_ConnectionMetaData;
import energy.lux.engine.optionlists.OL_ConnectionSizeType;
import energy.lux.loader.dataclasses.gridoperatortariffs.GridOperatorTariffsEnexis_2023;
import energy.lux.loader.dataclasses.gridoperatortariffs.GridOperatorTariffsEnexis_2024;
import energy.lux.loader.dataclasses.gridoperatortariffs.GridOperatorTariffsEnexis_2025;
import energy.lux.loader.dataclasses.gridoperatortariffs.GridOperatorTariffsEnexis_2026;
import energy.lux.loader.dataclasses.gridoperatortariffs.GridOperatorTariffsLiander_2023;
import energy.lux.loader.dataclasses.gridoperatortariffs.GridOperatorTariffsLiander_2024;
import energy.lux.loader.dataclasses.gridoperatortariffs.GridOperatorTariffsLiander_2025;
import energy.lux.loader.dataclasses.gridoperatortariffs.GridOperatorTariffsLiander_2026;
import energy.lux.loader.dataclasses.gridoperatortariffs.GridOperatorTariffsStedin_2023;
import energy.lux.loader.dataclasses.gridoperatortariffs.GridOperatorTariffsStedin_2024;
import energy.lux.loader.dataclasses.gridoperatortariffs.GridOperatorTariffsStedin_2025;
import energy.lux.loader.dataclasses.gridoperatortariffs.GridOperatorTariffsStedin_2026;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The prices a tariff sheet hands out add up to the costs it charges. Checked for every tariff sheet and for
 * connections from the smallest to the largest tariff group.
 */
public class GridOperatorTariffPricesTest {

    private static final double ROUNDING = 1e-9;

    private static final List<I_GridOperatorTariffs> TARIFF_SHEETS = List.of(
            new GridOperatorTariffsEnexis_2023(),
            new GridOperatorTariffsEnexis_2024(),
            new GridOperatorTariffsEnexis_2025(),
            new GridOperatorTariffsEnexis_2026(),
            new GridOperatorTariffsLiander_2023(),
            new GridOperatorTariffsLiander_2024(),
            new GridOperatorTariffsLiander_2025(),
            new GridOperatorTariffsLiander_2026(),
            new GridOperatorTariffsStedin_2023(),
            new GridOperatorTariffsStedin_2024(),
            new GridOperatorTariffsStedin_2025(),
            new GridOperatorTariffsStedin_2026()
    );

    /** Per connection: contracted offtake, contracted feed-in and physical capacity, in kW. */
    private static final double[][] CONNECTIONS_KW = {
            // Small connections, from a single phase up to the largest.
            {2, 0, 2.3},
            {17, 17, 17.25},
            {20, 0, 24.15},
            {30, 30, 34.5},
            {40, 0, 43.47},
            {55, 55, 55.2},
            // Large connections, one for every tariff group.
            {40, 0, 100},
            {0, 0, 150},
            {100, 80, 173},
            {0, 120, 500},
            {800, 500, 1000},
            {1600, 0, 1700},
            {2500, 2500, 5000},
            {9000, 0, 20000},
            {50000, 0, 120000},
    };

    @Test
    void theContractCostsAreTheFixedAmountPlusTheCapacityTimesItsPrice() {
        forEverySheetAndConnection((where, tariffs, connection) -> {
            double fromParts_eur = tariffs.getContractCapacityFixedCost_eurpyr(connection)
                    + tariffs.getContractCapacityCharged_kW(connection) * tariffs.getContractCapacityPrice_eurpkWpyr(connection);
            assertEquals(tariffs.getContractCapacityCost_eurpyr(connection), fromParts_eur, fromParts_eur * ROUNDING, where);
        });
    }

    @Test
    void theTransportCostsAreTheFixedAmountPlusTheOfftakeTimesItsPrice() {
        forEverySheetAndConnection((where, tariffs, connection) -> {
            double fixed_eur = tariffs.getTransportCost_eur(connection, 0);
            for (double offtake_kWh : new double[] {0, 1234.5, 2.5e6}) {
                double fromParts_eur = fixed_eur + offtake_kWh * tariffs.getTransportPrice_eurpkWh(connection);
                assertEquals(tariffs.getTransportCost_eur(connection, offtake_kWh), fromParts_eur, fromParts_eur * ROUNDING, where);
            }
        });
    }

    @Test
    void theMonthlyPeakCostsAreThePeakTimesItsPrice() {
        forEverySheetAndConnection((where, tariffs, connection) -> {
            for (double peak_kW : new double[] {0, 12.5, 4000}) {
                double fromParts_eur = peak_kW * tariffs.getMonthlyPeakPrice_eurpkWpmonth(connection);
                assertEquals(tariffs.getMonthlyPeakCost_eur(connection, peak_kW), fromParts_eur, fromParts_eur * ROUNDING, where);
            }
        });
    }

    @Test
    void aSmallConnectionPaysFixedAmountsOnly() {
        forEverySheetAndConnection((where, tariffs, connection) -> {
            if (connection.getConnectionSizeType() != OL_ConnectionSizeType.SMALL_CONNECTION) {
                return;
            }
            assertTrue(tariffs.getContractCapacityFixedCost_eurpyr(connection) > 0, where);
            assertEquals(0, tariffs.getContractCapacityPrice_eurpkWpyr(connection), 0.0, where);
            assertEquals(0, tariffs.getTransportPrice_eurpkWh(connection), 0.0, where);
            assertEquals(0, tariffs.getMonthlyPeakPrice_eurpkWpmonth(connection), 0.0, where);
        });
    }

    /** The capacity that is charged is the contracted offtake, or the contracted feed-in when there is no offtake. */
    @Test
    void theChargedCapacityIsTheOfftakeOrElseTheFeedIn() {
        forEverySheetAndConnection((where, tariffs, connection) -> {
            double offtake_kW = connection.getContractedDeliveryCapacity_kW();
            double expected_kW = offtake_kW > 0 ? offtake_kW : connection.getContractedFeedinCapacity_kW();
            assertEquals(expected_kW, tariffs.getContractCapacityCharged_kW(connection), 0.0, where);
        });
    }

    private interface Check {
        void on(String where, I_GridOperatorTariffs tariffs, J_ConnectionMetaData connection);
    }

    private static void forEverySheetAndConnection(Check check) {
        for (I_GridOperatorTariffs tariffs : TARIFF_SHEETS) {
            for (J_ConnectionMetaData connection : connections()) {
                String where = tariffs.getClass().getSimpleName()
                        + ", offtake " + connection.getContractedDeliveryCapacity_kW()
                        + " kW, feed-in " + connection.getContractedFeedinCapacity_kW()
                        + " kW, physical " + connection.getPhysicalCapacity_kW() + " kW";
                check.on(where, tariffs, connection);
            }
        }
    }

    private static List<J_ConnectionMetaData> connections() {
        List<J_ConnectionMetaData> connections = new ArrayList<>();
        for (double[] capacities_kW : CONNECTIONS_KW) {
            J_ConnectionMetaData connection = new J_ConnectionMetaData();
            connection.setCapacities_kW(capacities_kW[0], capacities_kW[1], capacities_kW[2]);
            connections.add(connection);
        }
        return connections;
    }
}
