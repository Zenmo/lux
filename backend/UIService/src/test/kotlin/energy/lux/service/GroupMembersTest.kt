package energy.lux.service

import energy.lux.engine.dataclasses.J_Address
import energy.lux.engine.gridconnections.GCEnergyProduction
import energy.lux.engine.gridconnections.GCGridBattery
import energy.lux.engine.gridconnections.GCUtility
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.uiservices.charts.GroupMembers
import energy.lux.uiservices.inputs.GridConnectionFilters
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Which connections of a group a chart lists one by one, and what each is called. The year results and the live
 * chart both ask the same place, so the rules are checked once, here.
 */
class GroupMembersTest {

    @Test
    fun anEnergyHubsOwnConnectionsHaveANameInDutchAndInEnglish() {
        val listed = GroupMembers.listed(
            listOf(
                GCEnergyProduction().apply { p_gridConnectionID = GridConnectionFilters.EHUB_SOLAR_SLIDER_GC_ID },
                GCEnergyProduction().apply { p_gridConnectionID = GridConnectionFilters.EHUB_WIND_SLIDER_GC_ID },
                GCGridBattery().apply { p_gridConnectionID = GridConnectionFilters.EHUB_BATTERY_SLIDER_GC_ID },
            ),
        )

        assertEquals(
            listOf(
                GroupMembers.Name("Zonnepark (energiehub)", "Solar park (energy hub)"),
                GroupMembers.Name("Windpark (energiehub)", "Wind park (energy hub)"),
                GroupMembers.Name("Batterij (energiehub)", "Battery (energy hub)"),
            ),
            listed.map { it.name },
        )
    }

    @Test
    fun anyOtherConnectionKeepsItsNameInBothLanguages() {
        val listed = GroupMembers.listed(listOf(company("addressuid.1", "Rijksstraatweg", 52)))

        assertEquals(GroupMembers.Name("Rijksstraatweg 52", "Rijksstraatweg 52"), listed.single().name)
    }

    @Test
    fun aSwitchedOffConnectionIsNotListed() {
        val company = company("addressuid.1", "Rijksstraatweg", 52)
        // An energy hub's solar park while its slider stands at zero.
        val solarPark = GCEnergyProduction().apply {
            p_gridConnectionID = GridConnectionFilters.EHUB_SOLAR_SLIDER_GC_ID
            v_isActive = false
        }

        val listed = GroupMembers.listed(listOf(company, solarPark))

        assertEquals(listOf<GridConnection>(company), listed.map { it.gridConnection })
    }

    @Test
    fun twoConnectionsWithTheSameNameGetTheirIdAfterIt() {
        val listed = GroupMembers.listed(
            listOf(
                company("addressuid.1", "Rijksstraatweg", 52),
                company("addressuid.2", "Rijksstraatweg", 52),
                company("addressuid.3", "Dorpsstraat", 1),
            ),
        )

        assertEquals(
            listOf("Rijksstraatweg 52 (addressuid.1)", "Rijksstraatweg 52 (addressuid.2)", "Dorpsstraat 1"),
            listed.map { it.name.dutch },
        )
        assertEquals(listed.map { it.name.dutch }, listed.map { it.name.english })
    }

    @Test
    fun aSwitchedOffConnectionDoesNotCountAsASecondName() {
        val switchedOff = company("addressuid.2", "Rijksstraatweg", 52).apply { v_isActive = false }

        val listed = GroupMembers.listed(listOf(company("addressuid.1", "Rijksstraatweg", 52), switchedOff))

        assertEquals(listOf("Rijksstraatweg 52"), listed.map { it.name.dutch })
    }

    private fun company(id: String, street: String, number: Int): GCUtility =
        GCUtility().apply {
            p_gridConnectionID = id
            p_address = J_Address(street, number, null, null, "3316EH", "Dordrecht")
        }
}
