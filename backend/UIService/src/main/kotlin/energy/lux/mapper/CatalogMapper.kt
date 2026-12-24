package energy.lux.mapper

import energy.lux.dto.CatalogGroup
import energy.lux.dto.CatalogInputKind
import energy.lux.dto.CatalogResponse
import energy.lux.dto.CatalogSettings
import energy.lux.dto.CatalogSlider
import energy.lux.dto.CatalogTab
import energy.lux.engine.EnergyModel
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.uiservices.inputs.InputCatalog
import energy.lux.uiservices.inputs.InputDef
import energy.lux.uiservices.inputs.InputDefDefault
import energy.lux.uiservices.inputs.InputType

/**
 * Builds the slider catalogue document (`GET /catalog`) for one [InputCatalog] and its EnergyModel.
 *
 * [GROUP_ORDER] is the display order of tabs.
 * It does not affect the order of operations.
 */
object CatalogMapper {

    private data class GroupDef(val id: String, val tab: String, val tabLabel: String, val groupLabel: String)

    /**
     * The groups an energy hub shows. A hub is about businesses, so it shows the company pages and the
     * collective page. The household pages are left out, including "Publieke laadpalen", which is a
     * household page even though it is about public chargers.
     *
     * Which sliders EXIST is settled once, when the model is loaded. Inputs with a `shown` check are
     * not shown in every scope, see [toResponse].
     */
    private val ENERGY_HUB_GROUPS = setOf(
        "el_companies",
        "el_collective",
        "wm_companies",
        "mob_companies1",
        "mob_companies2",
        "mob_companies3",
    )

    private val GROUP_ORDER = listOf(
        // Electricity — order = the ADD-ORDER of f_initializeElectricityPages: households -> companies ->
        // collective, with collective ALWAYS last.
        GroupDef("el_households", "electricity", "Elektriciteit", "Huizen"),
        GroupDef("el_companies", "electricity", "Elektriciteit", "Bedrijven"),
        GroupDef("el_region_savings", "electricity", "Elektriciteit", "Besparing"),
        GroupDef("el_region_production", "electricity", "Elektriciteit", "Zon en wind"),
        GroupDef("el_region_flex", "electricity", "Elektriciteit", "Flex"),
        GroupDef("el_collective", "electricity", "Elektriciteit", "Collectief"),
        // Heat tab (appears as soon as one of its groups is filled).
        GroupDef("wm_households", "warmte", "Warmte", "Woningen"),
        GroupDef("wm_companies", "warmte", "Warmte", "Bedrijven"),
        GroupDef("wm_district_heating", "warmte", "Warmte", "Warmtenet"),
        GroupDef("wm_region_households", "warmte", "Warmte", "Huishoudens"),
        GroupDef("wm_region_companies", "warmte", "Warmte", "Bedrijven en instanties"),
        GroupDef("wm_region_industry", "warmte", "Warmte", "Industrie"),
        GroupDef("wm_region_agriculture", "warmte", "Warmte", "Agricultuur"),
        // Mobility — ADD-ORDER of f_initializeMobilityPages. The two company vehicle-mix pages carry the
        // SAME name on purpose: the layout below counts how many groups on a tab share a name and appends
        // "(i/n)" as soon as there is more than one, so a project that fills only one of them keeps the
        // name bare.
        GroupDef("mob_households1", "mobility", "Mobiliteit", "Privé geparkeerde autos"),
        GroupDef("mob_households2", "mobility", "Mobiliteit", "Publieke laadpalen"),
        GroupDef("mob_companies1", "mobility", "Mobiliteit", "Bedrijven - algemeen"),
        GroupDef("mob_companies2", "mobility", "Mobiliteit", "Bedrijven - voertuigmix"),
        GroupDef("mob_companies3", "mobility", "Mobiliteit", "Bedrijven - voertuigmix"),
        GroupDef("mob_region_households", "mobility", "Mobiliteit", "Huishoudens"),
        GroupDef("mob_region_companies", "mobility", "Mobiliteit", "Bedrijven en instanties"),
    )

    /**
     * Build the catalogue document.
     *
     * [coopId] says which connections the values and ranges are read over. Null means the whole area.
     *
     * [energyHub] says whether that coop is the energy hub. Only a hub shows a shorter rail. A committed map
     * filter also has a coop, but a filter only narrows the results, so its rail stays whole.
     */
    fun toResponse(
        catalog: InputCatalog,
        em: EnergyModel,
        coopId: String?,
        scenarioUUID: String?,
        energyHub: Boolean = false,
    ): CatalogResponse {
        // The scope is one coop id — null for the whole area — and becomes connections once, here.
        val gcs = catalog.connectionsOf(em, coopId)
        val groupOrder = if (energyHub) GROUP_ORDER.filter { it.id in ENERGY_HUB_GROUPS } else GROUP_ORDER
        // Bucket the inputs by their group id, preserving first-seen order within a group. Which inputs
        // there ARE was settled when the catalogue was built (f_initializeElectricityPages' "no houses, no
        // household page"). An input whose `shown` check says no is still served, so the screen can
        // show it once another input changes that; a group with no shown inputs drops out below.
        val byGroup = LinkedHashMap<String, MutableList<CatalogSlider>>()
        for (d in catalog.inputObjects) {
            if (energyHub && d.group() !in ENERGY_HUB_GROUPS) {
                continue
            }
            byGroup.getOrPut(d.group()) { ArrayList() }.add(toSlider(d, em, gcs))
        }
        byGroup.values.removeIf { inputs -> inputs.none { it.shown } }
        // Two groups on the SAME tab with the SAME name are two pages of one thing and get "(i/n)"
        // appended; if only one of them is filled the name stays bare. Only groups that actually
        // received inputs count, so the numbering follows the presence-gating on its own.
        val sameNameTotal = LinkedHashMap<String, MutableMap<String, Int>>()
        for (g in groupOrder) {
            if (!byGroup[g.id].isNullOrEmpty()) {
                sameNameTotal.getOrPut(g.tab) { LinkedHashMap() }.merge(g.groupLabel, 1, Int::plus)
            }
        }
        val sameNameSeen = LinkedHashMap<String, MutableMap<String, Int>>()
        // Walk GROUP_ORDER, nesting each non-empty group under its tab (tabs appear in first-seen order).
        val tabs = ArrayList<CatalogTab>()
        val tabsById = LinkedHashMap<String, MutableList<CatalogGroup>>()
        val tabLabels = LinkedHashMap<String, String>()
        for (g in groupOrder) {
            val groupInputs = byGroup[g.id]
            if (groupInputs.isNullOrEmpty()) continue
            tabsById.getOrPut(g.tab) { ArrayList() }
            tabLabels.putIfAbsent(g.tab, g.tabLabel)
            var groupLabel = g.groupLabel
            if ((sameNameTotal[g.tab]?.get(g.groupLabel) ?: 0) > 1) {
                val i = sameNameSeen.getOrPut(g.tab) { LinkedHashMap() }.merge(g.groupLabel, 1, Int::plus)!!
                groupLabel = "$groupLabel ($i/${sameNameTotal[g.tab]?.get(g.groupLabel)})"
            }
            tabsById[g.tab]!!.add(CatalogGroup(id = g.id, label = groupLabel, sliders = groupInputs))
        }
        for ((id, groups) in tabsById) {
            tabs.add(CatalogTab(id = id, label = tabLabels[id]!!, groups = groups))
        }
        return CatalogResponse(
            scenarioUUID = scenarioUUID,
            scenarios = catalog.getScenariosMetaDataKotlin().toList(),
            settings = toSettings(catalog, em),
            tabs = tabs,
            customGcButtons = catalog.mainInterface().electricity().customGc().buttons().map { toButton(it, em, gcs) },
        )
    }

    /**
     * The row the screen draws a button for drawn assets from: its labels, help text and whether it is shown or greyed
     * out. These buttons sit in the collective group and hold no value.
     */
    private fun toButton(d: InputDef, em: EnergyModel, gcs: List<GridConnection>): CatalogSlider = CatalogSlider(
        id = d.id(),
        labelDutch = d.labelDutch(),
        labelEnglish = d.labelEnglish(),
        group = "el_collective",
        min = 0.0,
        max = 0.0,
        step = 0.0,
        kind = CatalogInputKind.BUTTON,
        value = 0.0,
        disabled = d.disabled()?.read(em, gcs) == true,
        disabledReason = d.disabledReason(),
        shown = d.shown()?.read(em, gcs) != false,
        infoDutch = d.infoDutch(),
        infoEnglish = d.infoEnglish(),
    )

    private fun toSlider(
        d: InputDefDefault,
        em: EnergyModel,
        gcs: List<GridConnection>,
    ): CatalogSlider {
        // The BOUNDS come from the live range when there is one — a live range moves with the model —
        // and the declared min/max are only the fallback. A reader that cannot produce a finite number
        // falls back to the default value, so the served value is always a number the frontend can
        // render; `MainInterfaceInputs.currentValues` makes the same substitution, so both paths agree.
        val liveRange = d.range()?.read(em, gcs)
        val raw = d.reader()?.read(em, gcs) ?: Double.NaN
        return CatalogSlider(
            id = d.id(),
            labelDutch = d.labelDutch(),
            labelEnglish = d.labelEnglish(),
            group = d.group(),
            min = liveRange?.get(0) ?: d.min(),
            max = liveRange?.get(1) ?: d.max(),
            step = d.step(),
            unit = d.unit(),
            kind = when (d.kind()) {
                InputType.SLIDER -> CatalogInputKind.SLIDER
                InputType.CHECKBOX -> CatalogInputKind.CHECKBOX
                InputType.ENUM -> CatalogInputKind.ENUM
                InputType.BUTTON -> CatalogInputKind.BUTTON
                else -> throw IllegalArgumentException("unknown input kind for ${d.id()}")
            },
            options = d.options() ?: emptyList(),
            value = if (raw.isFinite()) raw else d.defaultValue(),
            disabled = d.disabled()?.read(em, gcs) == true,
            disabledReason = d.disabledReason(),
            shown = d.shown()?.read(em, gcs) != false,
            infoDutch = d.infoDutch(),
            infoEnglish = d.infoEnglish(),
            disabledOptions = d.disabledOptions(),
            optionReason = d.optionReason(),
        )
    }

    private fun toSettings(catalog: InputCatalog, em: EnergyModel): CatalogSettings {
        // Time values are read from the live model; the rest from the project's own settings.
        val project = catalog.project()
        val time = em.p_timeParameters
        return CatalogSettings(
            timeStep_h = time.timeStep_h,
            summerWeekNumber = time.summerWeekNumber,
            winterWeekNumber = time.winterWeekNumber,
            simDuration_h = time.runDuration_h,
            isPublicModel = project.is_public_model(),
            source = mapOf(
                "timeStep_h" to "model",
                "summerWeekNumber" to "model",
                "winterWeekNumber" to "model",
                "simDuration_h" to "model",
                "isPublicModel" to "project",
                "hasHiddenCompanyData" to "model",
            ),
            hasHiddenCompanyData = em.f_getAllGridConnections().any { it.p_owner?.b_dataIsAccessible == false },
        )
    }
}
