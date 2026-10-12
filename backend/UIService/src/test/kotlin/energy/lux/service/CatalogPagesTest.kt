package energy.lux.service

import energy.lux.dto.CatalogTab
import energy.lux.engine.EnergyModel
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.mapper.CatalogMapper
import energy.lux.uiservices.ProjectSettings
import energy.lux.uiservices.inputs.InputCatalogFactory
import energy.lux.uiservices.inputs.InputDef
import energy.lux.uiservices.inputs.InputPage
import energy.lux.uiservices.inputs.InputType
import energy.lux.uiservices.inputs.MainInterfaceInputs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

/**
 * A project can add pages of its own to the standard pages of the main interface.
 *
 * The controls in these tests do nothing. Only the page each of them is on matters.
 */
class CatalogPagesTest {

    private fun controlOn(page: String) = InputDef(
        "control_on_$page",
        "Schakelaar",
        "Switch",
        page,
        0.0,
        InputType.CHECKBOX,
        InputDef.Reader { _, _ -> 0.0 },
        InputDef.Effect { _, _, _ -> },
    )

    /** The tabs the main interface gets for a project with these controls and these pages of its own. */
    private fun tabsOf(
        controls: List<InputDef>,
        extraPages: List<InputPage>? = null,
        energyHub: Boolean = false,
    ): List<CatalogTab> {
        val em = EnergyModel()
        em.p_timeParameters = J_TimeParameters(0.25, 2023, 0.0, 8760.0, 18, 49)
        val catalog = InputCatalogFactory.builder()
            .project(ProjectSettings.builder().build())
            .mainInterfaceInputs { model ->
                object : MainInterfaceInputs(model) {
                    override fun getInputObjects() = controls
                    override fun getExtraPages() = extraPages ?: super.getExtraPages()
                }
            }
            .build()
            .createInputCatalog(em)
        return CatalogMapper.toResponse(catalog, em, null, null, energyHub).tabs
    }

    /** What the pager shows: per tab, the id and the title of every page, in order. */
    private fun layout(tabs: List<CatalogTab>) =
        tabs.map { tab -> tab.label to tab.groups.map { it.id to it.label } }

    @Test
    fun aPageOfAProjectComesAfterTheStandardPageItNames() {
        val tabs = tabsOf(
            controls = listOf("el_households", "el_collective", "el_roofs").map(::controlOn),
            extraPages = listOf(InputPage("el_roofs", "Zon op daken", "el_households")),
        )

        assertEquals(
            listOf(
                "Elektriciteit" to listOf(
                    "el_households" to "Huizen",
                    "el_roofs" to "Zon op daken",
                    "el_collective" to "Collectief",
                ),
            ),
            layout(tabs),
        )
        assertEquals(listOf("control_on_el_roofs"), tabs.single().groups[1].sliders.map { it.id })
    }

    @Test
    fun withoutPagesOfAProjectTheStandardPagesAreServedAsBefore() {
        val controls = listOf("el_collective", "el_households", "wm_households", "mob_companies3", "mob_companies2")
            .map(::controlOn)
        val standardPages = listOf(
            "Elektriciteit" to listOf("el_households" to "Huizen", "el_collective" to "Collectief"),
            "Warmte" to listOf("wm_households" to "Woningen"),
            "Mobiliteit" to listOf(
                "mob_companies2" to "Bedrijven - voertuigmix (1/2)",
                "mob_companies3" to "Bedrijven - voertuigmix (2/2)",
            ),
        )

        assertEquals(standardPages, layout(tabsOf(controls)))

        // A page without controls is not shown, so it changes nothing either.
        val unusedPage = listOf(InputPage("el_roofs", "Zon op daken", "el_households"))
        assertEquals(standardPages, layout(tabsOf(controls, unusedPage)))
    }

    @Test
    fun pagesAfterTheSameStandardPageKeepTheOrderOfTheProject() {
        val tabs = tabsOf(
            controls = listOf("wm_network", "el_second", "el_first", "el_households").map(::controlOn),
            extraPages = listOf(
                InputPage("el_first", "Eerste", "el_households"),
                InputPage("wm_network", "Warmtenet", "wm_households"),
                InputPage("el_second", "Tweede", "el_households"),
            ),
        )

        // The heat page shows that a page lands under the tab of the page it comes after.
        assertEquals(
            listOf(
                "Elektriciteit" to listOf(
                    "el_households" to "Huizen",
                    "el_first" to "Eerste",
                    "el_second" to "Tweede",
                ),
                "Warmte" to listOf("wm_network" to "Warmtenet"),
            ),
            layout(tabs),
        )
    }

    @Test
    fun aControlOnAPageNobodyDeclaredIsStillLeftOut() {
        val tabs = tabsOf(listOf("el_households", "el_roofs").map(::controlOn))

        assertEquals(listOf("Elektriciteit" to listOf("el_households" to "Huizen")), layout(tabs))
    }

    @Test
    fun anEnergyHubDoesNotShowThePagesOfAProject() {
        val tabs = tabsOf(
            controls = listOf("el_collective", "el_roofs").map(::controlOn),
            extraPages = listOf(InputPage("el_roofs", "Zon op daken", "el_collective")),
            energyHub = true,
        )

        assertEquals(listOf("Elektriciteit" to listOf("el_collective" to "Collectief")), layout(tabs))
    }

    @Test
    fun aPageThatCannotBePlacedIsRefused() {
        val controls = listOf(controlOn("el_households"))
        val afterAnUnknownPage = InputPage("el_roofs", "Zon op daken", "no_such_page")
        val withTheIdOfAStandardPage = InputPage("el_collective", "Zon op daken", "el_households")
        val roofs = InputPage("el_roofs", "Zon op daken", "el_households")

        assertThrows(IllegalStateException::class.java) { tabsOf(controls, listOf(afterAnUnknownPage)) }
        assertThrows(IllegalStateException::class.java) { tabsOf(controls, listOf(withTheIdOfAStandardPage)) }
        assertThrows(IllegalStateException::class.java) { tabsOf(controls, listOf(roofs, roofs)) }
    }
}
