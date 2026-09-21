package energy.lux.mapper

import energy.lux.dto.CatalogGroup
import energy.lux.dto.CatalogInputKind
import energy.lux.dto.CatalogResponse
import energy.lux.dto.CatalogSettings
import energy.lux.dto.CatalogSlider
import energy.lux.dto.CatalogTab
import energy.lux.engine.EnergyModel
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.uiservices.catalog.InfoTexts
import energy.lux.uiservices.inputs.GridConnectionScopes
import energy.lux.uiservices.inputs.InputCatalog
import energy.lux.uiservices.inputs.InputDef
import energy.lux.uiservices.inputs.InputType

/**
 * Builds the slider catalogue document (`GET /catalog`) for one [InputCatalog] and its EnergyModel.
 *
 * [GROUP_ORDER] is the display order of tabs.
 * It does not affect the order of operations.
 */
object CatalogMapper {

    private data class GroupDef(val id: String, val tab: String, val tabLabel: String, val groupLabel: String)

    private val GROUP_ORDER = listOf(
        // Electricity — order = the ADD-ORDER of f_initializeElectricityPages: households -> companies ->
        // collective, with collective ALWAYS last.
        GroupDef("el_households", "electricity", "Elektriciteit", "Huizen"),
        GroupDef("el_companies", "electricity", "Elektriciteit", "Bedrijven"),
        GroupDef("el_collective", "electricity", "Elektriciteit", "Collectief"),
        // Heat tab (appears as soon as one of its groups is filled).
        GroupDef("wm_households", "warmte", "Warmte", "Woningen"),
        GroupDef("wm_companies", "warmte", "Warmte", "Bedrijven"),
        // Mobility — ADD-ORDER of f_initializeMobilityPages. The two company vehicle-mix pages carry the
        // SAME name on purpose: the layout below counts how many groups on a tab share a name and appends
        // "(i/n)" as soon as there is more than one, so a project that fills only one of them keeps the
        // name bare.
        GroupDef("mob_households1", "mobility", "Mobiliteit", "Privé geparkeerde autos"),
        GroupDef("mob_households2", "mobility", "Mobiliteit", "Publieke laadpalen"),
        GroupDef("mob_companies1", "mobility", "Mobiliteit", "Bedrijven - algemeen"),
        GroupDef("mob_companies2", "mobility", "Mobiliteit", "Bedrijven - voertuigmix"),
        GroupDef("mob_companies3", "mobility", "Mobiliteit", "Bedrijven - voertuigmix"),
    )

    fun toResponse(
        catalog: InputCatalog,
        em: EnergyModel,
        gridConnectionIds: List<String>,
        scenarioUUID: String?,
        residential: Boolean,
    ): CatalogResponse {
        // The scope arrives as IDS and becomes connections once, here, rather than per input.
        val gcs = GridConnectionScopes.resolve(em, gridConnectionIds)
        // Bucket the inputs by their group id, preserving first-seen order within a group. An input these
        // connections are not served is left out entirely — that is f_initializeElectricityPages' "no
        // houses, no household page", asked per request instead of once when the catalogue was built —
        // and the GROUP_ORDER walk below then drops whatever group that leaves empty.
        val byGroup = LinkedHashMap<String, MutableList<CatalogSlider>>()
        for (d in catalog.inputObjects) {
            if (!d.isPresent(em, gcs)) continue
            byGroup.getOrPut(d.group()) { ArrayList() }.add(toSlider(d, em, gcs, residential))
        }
        // Two groups on the SAME tab with the SAME name are two pages of one thing and get "(i/n)"
        // appended; if only one of them is filled the name stays bare. Only groups that actually
        // received inputs count, so the numbering follows the presence-gating on its own.
        val sameNameTotal = LinkedHashMap<String, MutableMap<String, Int>>()
        for (g in GROUP_ORDER) {
            if (!byGroup[g.id].isNullOrEmpty()) {
                sameNameTotal.getOrPut(g.tab) { LinkedHashMap() }.merge(g.groupLabel, 1, Int::plus)
            }
        }
        val sameNameSeen = LinkedHashMap<String, MutableMap<String, Int>>()
        // Walk GROUP_ORDER, nesting each non-empty group under its tab (tabs appear in first-seen order).
        val tabs = ArrayList<CatalogTab>()
        val tabsById = LinkedHashMap<String, MutableList<CatalogGroup>>()
        val tabLabels = LinkedHashMap<String, String>()
        for (g in GROUP_ORDER) {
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
            infoTexts = InfoTexts.all(),
            tabs = tabs,
        )
    }

    private fun toSlider(
        d: InputDef,
        em: EnergyModel,
        gcs: List<GridConnection>,
        residential: Boolean,
    ): CatalogSlider {
        // The BOUNDS come from the live range when there is one — a live range moves with the model —
        // and the declared min/max are only the fallback. A reader that cannot produce a finite number
        // falls back to the default value, so the served value is always a number the frontend can
        // render; `DashboardInputs.currentValues` makes the same substitution, so both paths agree.
        val liveRange = d.range()?.read(em, gcs)
        val raw = d.reader()?.read(em, gcs) ?: Double.NaN
        return CatalogSlider(
            id = d.id(),
            label = d.label(),
            group = d.group(),
            min = liveRange?.get(0) ?: d.min(),
            max = liveRange?.get(1) ?: d.max(),
            step = d.step(),
            unit = d.unit(),
            kind = when (d.kind()) {
                InputType.SLIDER -> CatalogInputKind.SLIDER
                InputType.CHECKBOX -> CatalogInputKind.CHECKBOX
                InputType.ENUM -> CatalogInputKind.ENUM
                else -> throw IllegalArgumentException("unknown input kind for ${d.id()}")
            },
            options = d.options() ?: emptyList(),
            value = if (raw.isFinite()) raw else d.defaultValue(),
            disabled = d.disabled(),
            disabledReason = d.disabledReason(),
            // The info-icon wiring of the remake tab XMLs — the KEY only, so the text is not duplicated
            // per input (the frontend looks it up in the root infoTexts).
            infoKey = InfoTexts.infoKey(d.id(), residential),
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
            simDuration_h = time.runEndTime_h - time.runStartTime_h,
            isPublicModel = project.is_public_model(),
            resultsUISelectedChartTypes_Energy = project.uiChartTypesEnergy().toList(),
            resultsUISelectedChartTypes_Economic = project.uiChartTypesEconomic().toList(),
            resultsUISelectedChartTypes_Sustainability = project.uiChartTypesSustainability().toList(),
            activeMapOverlayTypes = project.mapOverlayTypes().toList(),
            source = mapOf(
                "timeStep_h" to "model",
                "summerWeekNumber" to "model",
                "winterWeekNumber" to "model",
                "simDuration_h" to "model",
                "isPublicModel" to "project",
                "resultsUISelectedChartTypes_Energy" to "project",
                "resultsUISelectedChartTypes_Economic" to "project",
                "resultsUISelectedChartTypes_Sustainability" to "project",
                "activeMapOverlayTypes" to "project",
            ),
        )
    }
}
