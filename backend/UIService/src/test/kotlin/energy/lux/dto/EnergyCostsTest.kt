package energy.lux.dto

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * What the energy costs type works out where it is read, on made-up amounts: the comparison with the current
 * situation, the net costs, all carriers together and the variant with btw.
 */
class EnergyCostsTest {

    private val rounding = 1e-9

    @Test
    fun aComparedAmountSaysWhetherTheChangeIsGood() {
        val lowerCosts = ComparedAmount(8.0, 10.0, higherIsBetter = false)
        assertEquals(-2.0, lowerCosts.change_eur)
        assertEquals(true, lowerCosts.changeIsFavourable)

        assertEquals(false, ComparedAmount(12.0, 10.0, higherIsBetter = false).changeIsFavourable)
        assertEquals(true, ComparedAmount(12.0, 10.0, higherIsBetter = true).changeIsFavourable)
        // An investment that grows is neither good nor bad, and no change is neither either.
        assertNull(ComparedAmount(12.0, 10.0, higherIsBetter = null).changeIsFavourable)
        assertNull(ComparedAmount(10.0, 10.0, higherIsBetter = false).changeIsFavourable)

        val withoutCurrentSituation = ComparedAmount(8.0, null, higherIsBetter = false)
        assertNull(withoutCurrentSituation.change_eur)
        assertNull(withoutCurrentSituation.changeIsFavourable)
    }

    @Test
    fun theNetCostsAndTheYearAmountsFollowFromTheMonths() {
        val amounts = EnergyCostAmounts(
            monthlyImportCosts_eur = arrayOf(10.0, 20.0),
            monthlyExportRevenue_eur = arrayOf(4.0, 1.0),
            currentSituationImportCosts_eur = 25.0,
            currentSituationExportRevenue_eur = 3.0,
        )

        assertArrayEquals(arrayOf(6.0, 19.0), amounts.monthlyNetCosts_eur)
        assertCompared(amounts.importCosts, 30.0, 25.0, false)
        assertCompared(amounts.exportRevenue, 5.0, 3.0, true)
        assertCompared(amounts.netCosts, 25.0, 22.0, false)
    }

    @Test
    fun allCarriersAddUpTheMonthsAndTheCurrentSituationOfEveryCarrier() {
        val variant = EnergyCosts(
            vat_fr = 0.21,
            carriers = arrayOf(
                carrier("ELECTRICITY", arrayOf(10.0, 20.0), arrayOf(4.0, 1.0), 25.0, 3.0),
                carrier("METHANE", arrayOf(5.0, 6.0), arrayOf(0.0, 0.0), 12.0, 0.0),
            ),
        ).variant(EnergyCostVat.EXCLUDING_VAT)

        val all = variant.allCarriers
        assertArrayEquals(arrayOf(15.0, 26.0), all.monthlyImportCosts_eur)
        assertArrayEquals(arrayOf(4.0, 1.0), all.monthlyExportRevenue_eur)
        assertEquals(37.0, all.currentSituationImportCosts_eur)
        assertEquals(3.0, all.currentSituationExportRevenue_eur)

        val withoutCurrentSituation = EnergyCosts(
            carriers = arrayOf(carrier("ELECTRICITY", arrayOf(10.0), arrayOf(4.0), null, null)),
        ).variant(EnergyCostVat.EXCLUDING_VAT)
        assertNull(withoutCurrentSituation.allCarriers.currentSituationImportCosts_eur)
        assertNull(withoutCurrentSituation.allCarriers.netCosts.change_eur)
    }

    @Test
    fun theVariantWithBtwPutsBtwOnTheCostsOnly() {
        val costs = EnergyCosts(
            vat_fr = 0.21,
            carriers = arrayOf(carrier("ELECTRICITY", arrayOf(100.0, 200.0), arrayOf(40.0, 10.0), 250.0, 30.0)),
        )

        val without = costs.variant(EnergyCostVat.EXCLUDING_VAT).carriers.single().amounts
        assertArrayEquals(arrayOf(100.0, 200.0), without.monthlyImportCosts_eur)

        val with = costs.variant(EnergyCostVat.INCLUDING_VAT).carriers.single().amounts
        assertEquals(EnergyCostVat.INCLUDING_VAT, costs.variant(EnergyCostVat.INCLUDING_VAT).vat)
        assertEquals(121.0, with.monthlyImportCosts_eur[0], rounding)
        assertEquals(242.0, with.monthlyImportCosts_eur[1], rounding)
        assertArrayEquals(arrayOf(40.0, 10.0), with.monthlyExportRevenue_eur)
        assertEquals(302.5, with.currentSituationImportCosts_eur!!, rounding)
        assertEquals(30.0, with.currentSituationExportRevenue_eur)
        assertEquals(363.0 - 50.0, with.netCosts.scenario_eur!!, rounding)
    }

    private fun carrier(
        name: String,
        imports: Array<Double>,
        exports: Array<Double>,
        currentImport: Double?,
        currentExport: Double?,
    ) = EnergyCostCarrier(name, EnergyCostAmounts(imports, exports, currentImport, currentExport))

    private fun assertCompared(amount: ComparedAmount, scenario: Double, current: Double, favourable: Boolean) {
        assertEquals(scenario, amount.scenario_eur!!, rounding)
        assertEquals(current, amount.currentSituation_eur!!, rounding)
        assertEquals(scenario - current, amount.change_eur!!, rounding)
        assertEquals(favourable, amount.changeIsFavourable)
    }
}
