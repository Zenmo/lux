<script lang="ts">
    // ── Z1 — the LEFT COLUMN: three stacked blocks — a SCENARIO radio list (each row with an info
    // button), four TYPE buttons (Electricity / Heat / Transport / E-hub) with a page pager below them,
    // and a tinted CONTEXT CARD whose body is that page's sliders. Scenario and type share one panel
    // card with a hairline rule between them.
    //
    // Data comes entirely from GET /catalog (tab → group → slider); paging wraps at both ends.
    //
    // Colour is never the only cue: the selected scenario has a filled dot AND a bold label; the active
    // type button has a fill AND a border AND bold text AND its own icon shape. Everything must still
    // read in greyscale.
    import type { Snippet } from "svelte"
    import Slider from "./Slider.svelte"
    import Checkbox from "../common/Checkbox.svelte"
    import Dropdown from "../common/Dropdown.svelte"
    import InfoPopover from "../common/InfoPopover.svelte"
    import SegmentedControl, {
        type SegOption,
    } from "../common/SegmentedControl.svelte"
    import TypeTabs from "../common/TypeTabs.svelte"
    import TypeCard from "../common/TypeCard.svelte"
    import PagerControl from "../common/PagerControl.svelte"
    import { untrack } from "svelte"
    import { t, tf, type LabelKey } from "../../i18n/labels"
    import { langState } from "../../i18n/lang.svelte"
    import {
        CatalogInputKind,
        ElectricitySliderIds as _ElectricitySliderIds,
        HeatSliderIds as _HeatSliderIds,
        MobilitySliderIds as _MobilitySliderIds,
    } from "lux-shared"
    import type {
        CatalogResponse,
        CatalogSlider,
        CatalogTab,
        CustomGcControl,
        CustomGcEntry,
        CustomGcSettings,
        ScenarioMetaData,
    } from "lux-shared"
    import type { InputTab } from "../../render-options"
    import type { CustomGcKind } from "../../customGc.svelte"

    const ElectricitySliderIds = _ElectricitySliderIds.getInstance()
    const HeatSliderIds = _HeatSliderIds.getInstance()
    const MobilitySliderIds = _MobilitySliderIds.getInstance()

    let {
        /** The `GET /catalog` DTO. */
        catalog,
        /** The scenario the session is on; null = Custom. */
        scenarioUUID = null,
        /** Model-derived bounds from the last standings, by slider id. */
        sliderRanges = {},
        /** Project override for the Electricity tab only; see `overridePages` below. */
        inputTabs = undefined,
        sliderValues = $bindable({}),
        oninput,
        oncommit = undefined, // fires when a slider knob is RELEASED (App applies it to the engine)
        onscenario,
        onsavescenario = undefined,
        savingScenario = false,
        saveScenarioError = null,
        ondismisssaveerror = undefined,
        busy = false,
        stagedScenario = null, // picked but not calculated yet: the list shows it, the model has not run it
        // E-hub is a TYPE like the other three: choosing it fills the context card with e-hub content
        // instead of opening a separate panel. `onehub(on)` tells App the type was picked (true) or left
        // (false); App owns the e-hub state and hands the card body back in via the `ehubCard` snippet, so
        // this component never touches e-hub state directly. Optional: without the prop the button still
        // renders, just disabled.
        onehub = undefined,
        /** Is the E-hub the chosen type right now? App owns this (ehubState.open); no second copy lives here. */
        ehubOpen = false,
        /** Does a hub EXIST right now? Marks the type button, so a configured hub stays findable from the
        other three types — leaving the tab no longer takes the hub down (issue #155). */
        ehubConfigured = false,
        /** The e-hub card BODY, rendered by App inside this component's context-card slot. */
        ehubCard = undefined,
        /** Blocky card title for the e-hub slot; App varies it with the hub's phase. */
        ehubTitle = "ENERGY HUB",
        onaddcustomgc = undefined,
        onremovecustomgc = undefined,
        onremoveallcustomgc = undefined,
        customGcAssets = [],
        customGcSettings = null,
        customGcDrawing = null,
        oncustomgccommit = undefined,
    }: {
        catalog: CatalogResponse
        scenarioUUID?: string | null
        sliderRanges?: Readonly<Record<string, readonly [number, number]>>
        inputTabs?: { electricity?: InputTab }
        sliderValues?: Record<string, number>
        oninput?: (id: string, value: number) => void
        oncommit?: (id: string, value: number) => void
        onscenario?: (scenarioUUID: string) => void
        onsavescenario?: (name: string, overwrite: boolean) => Promise<"saved" | "exists" | "failed">
        savingScenario?: boolean
        saveScenarioError?: LabelKey | null
        ondismisssaveerror?: () => void
        busy?: boolean
        stagedScenario?: string | null
        onehub?: (on: boolean) => void
        ehubOpen?: boolean
        ehubConfigured?: boolean
        ehubCard?: Snippet
        ehubTitle?: string
        onaddcustomgc?: (kind: CustomGcKind) => void
        onremovecustomgc?: () => void
        onremoveallcustomgc?: () => void
        customGcAssets?: CustomGcEntry[]
        customGcSettings?: CustomGcSettings | null
        /** Only `mode` and `kind` are read here; it is what App derives while a polygon is being drawn. */
        customGcDrawing?: {
            mode: "ADD" | "REMOVE"
            kind: CustomGcKind | null
        } | null
        oncustomgccommit?: (id: string, value: number) => void
    } = $props()

    /** The catalog's own tabs and scenarios as native arrays. */
    const tabs = $derived(catalog.tabsArray)
    const scenarioMetas = $derived(catalog.scenariosArray)

    const drawingKind = $derived(
        customGcDrawing?.mode === "ADD" ? customGcDrawing.kind : null,
    )

    // The contracted capacity only does anything while curtailment is on — it is the ceiling the curtailment
    // management feeds back to — so the row is shown only then, per kind.
    const CURTAILMENT_GATED: Record<string, string> = {
        customGCSolarfarmContractedCapacity_kW: "customGCSolarfarmCurtailment",
        customGCWindfarmContractedCapacity_MW: "customGCWindfarmCurtailment",
    }
    const customGcControlShown = (def: CustomGcControl) => {
        const toggle = CURTAILMENT_GATED[def.id]
        return !toggle || !!customGcValues[toggle]
    }

    let customGcValues = $state<Record<string, number>>({})
    $effect(() => {
        if (!customGcSettings) {
            return
        }
        const next: Record<string, number> = {}
        for (const def of customGcSettings.controlsArray) {
            next[def.id] = def.value
        }
        customGcValues = next
    })

    // svelte-ignore state_referenced_locally -- initial value only, on purpose; the $effect below re-validates
    // activeTab on every catalog change, so the live reference the warning asks for exists one line down.
    let activeTab = $state(catalog.tabsArray[0]?.id)
    // Keep the active tab valid across dataset/scenario reloads (tabs can differ per project).
    $effect(() => {
        if (!tabs.some((t) => t.id === activeTab)) {
            activeTab = tabs[0]?.id
        }
    })
    /** The E-hub is not one of the catalog's tabs (it serves no sliders), so its selection rides on `ehubOpen`
      and `activeTab` keeps remembering which SLIDER type to return to when the hub is left. */
    const ehubSelected = $derived(!!onehub && ehubOpen)
    const current = $derived(
        tabs.find((tab) => tab.id === activeTab) ?? tabs[0],
    )

    // --- The four TYPE buttons -------------------------------------------------------------------------------
    // The catalog labels the third tab "Mobiliteit"; the UI calls it "Transport" instead — overridden here in
    // the view, catalog label kept as fallback.
    const TYPE_LABEL_KEY: Record<string, LabelKey> = {
        electricity: "controls.type.electricity",
        warmte: "controls.type.heat",
        mobility: "controls.type.transport",
    }
    const typeLabel = (tab: CatalogTab) =>
        TYPE_LABEL_KEY[tab.id] ? t(TYPE_LABEL_KEY[tab.id]) : tab.label
    // What TypeTabs draws: the catalog's own tabs, then the E-hub, whose id is not a catalog tab at all.
    // A tab's id IS its look here — 'electricity' | 'warmte' | 'mobility' — so `type` and `id` coincide.
    const typeTabs = $derived([
        ...tabs.map((tab) => ({
            id: tab.id,
            type: tab.id,
            label: typeLabel(tab),
        })),
        {
            id: "ehub",
            type: "ehub",
            label: "E-hub",
            disabled: !onehub,
            testid: "z1-type-ehub",
            marked: ehubConfigured,
            markLabel: t("controls.ehub.configured"),
            title: t(
                ehubConfigured
                    ? "controls.ehub.configured"
                    : onehub
                      ? "controls.ehub.show"
                      : "controls.ehub.notWired",
            ),
        },
    ])
    const activeType = $derived(ehubSelected ? "ehub" : activeTab)
    /** One click router for the row: the E-hub is App's to open, the other three are a page change here. */
    function pickTypeTab(id: string) {
        if (id === "ehub") {
            onehub?.(true)
        } else {
            pickType(id)
        }
    }

    // --- Page system -------------------------------------------------------------------------------
    // Sliders are split into PAGES per tab (one page per catalog group, in catalog order), with a
    // "prev · i/n · next" pager that wraps and hides itself when a tab has one page or none.
    //
    // A page the app doesn't have real data for yet renders as a placeholder rather than being hidden or
    // faked. `PLACEHOLDER_PAGES` below is keyed by group id, so the day the catalog actually serves that
    // group, the real page takes its place automatically.
    const PLACEHOLDER_PAGES: Record<string, any[]> = {
        mobility: [
            {
                id: "mob_companies2",
                // Label matches the engine's own name for this group, so the header won't rename itself once
                // the group starts being served.
                get label() {
                    return t("controls.page.companiesVehicleMix")
                },
                get placeholder() {
                    return t("controls.page.companiesVehicleMix.placeholder")
                },
                get detail() {
                    return t("controls.page.companiesVehicleMix.detail")
                },
            },
        ],
    }
    // Which catalog group holds the add/remove-asset buttons, in the normal (non-override)
    // layout. Only `defaultPages` reads this. The markup itself checks `page.localAssets` instead, so a
    // page that isn't a catalog group at all — see `overridePages` — can host the buttons too.
    const LOCAL_ASSETS_GROUP = "el_collective"

    const SLIDER_SECTION_KEY: Record<string, LabelKey> = {
        [ElectricitySliderIds.REGION_HOUSEHOLD_ELECTRICITY_SAVINGS_PCT]:
            "controls.section.savings",
        [ElectricitySliderIds.REGION_HOUSEHOLD_ROOFTOP_PV_PCT]:
            "controls.section.solar",
        [ElectricitySliderIds.REGION_WIND_SMALL_NB]: "controls.section.wind",
        [HeatSliderIds.REGION_HOUSEHOLD_HEAT_SAVINGS_PCT]:
            "controls.section.savings",
        [HeatSliderIds.REGION_COMPANY_HEAT_SAVINGS_PCT]:
            "controls.section.savings",
        [HeatSliderIds.REGION_INDUSTRY_HEAT_SAVINGS_PCT]:
            "controls.section.savings",
        [HeatSliderIds.REGION_AGRICULTURE_HEAT_SAVINGS_PCT]:
            "controls.section.savings",
        [HeatSliderIds.REGION_HOUSEHOLD_GAS_BURNER_PCT]:
            "controls.section.heatSupply",
        [HeatSliderIds.REGION_COMPANY_GAS_BURNER_PCT]:
            "controls.section.heatSupply",
        [HeatSliderIds.REGION_INDUSTRY_HYDROGEN_PCT]:
            "controls.section.heatSupply",
        [HeatSliderIds.REGION_AGRICULTURE_GAS_BURNER_PCT]:
            "controls.section.heatSupply",
        [MobilitySliderIds.REGION_HOUSEHOLD_MOBILITY_SAVINGS_PCT]:
            "controls.section.savings",
        [MobilitySliderIds.REGION_HOUSEHOLD_CARS_ELECTRIC_PCT]:
            "controls.section.personalCars",
        [MobilitySliderIds.REGION_COMPANY_MOBILITY_SAVINGS_PCT]:
            "controls.section.savings",
        [MobilitySliderIds.REGION_COMPANY_VEHICLES_ELECTRIC_PCT]:
            "controls.section.companyVehicles",
    }
    const isRegionGroup = (id: string) => id.includes("_region_")

    const ENUM_LAYOUT: Record<string, string> = {
        region_ems: "radio",
    }

    let radioWarnings = $state<Record<string, boolean>>({})
    const isDisplayOnlyOption = (def: CatalogSlider, index: number) =>
        def.disabledOptionsArray.includes(index)
    function pickRadio(def: CatalogSlider, index: number) {
        if (isDisplayOnlyOption(def, index)) {
            radioWarnings[def.id] = true
            return
        }
        radioWarnings[def.id] = false
        if (index !== sliderValues[def.id]) {
            sliderValues[def.id] = index
            oncommit?.(def.id, index)
        }
    }

    const ELECTRICITY_TAB_ID = "electricity"
    const CUSTOM_GC_PAGE_TITLE: Record<string, (() => string) | undefined> = {
        SOLARFARM: () => t("customgc.page.SOLARFARM"),
        WINDFARM: () => t("customgc.page.WINDFARM"),
        BATTERY: () => t("customgc.page.BATTERY"),
    }
    const customGcPage = $derived(
        customGcSettings && current?.id === ELECTRICITY_TAB_ID
            ? {
                  id: `customgc:${customGcSettings.id}`,
                  label: (
                      CUSTOM_GC_PAGE_TITLE[customGcSettings.kind]
                      ?? (() => customGcSettings.name)
                  )(),
                  custom: customGcSettings,
              }
            : null,
    )

    // Flat id -> slider def map, built once from the catalog.
    const sliderDefs = $derived.by(() => {
        const out: Record<string, CatalogSlider> = {}
        for (const tab of tabs) {
            for (const g of tab.groupsArray) {
                for (const s of g.slidersArray) {
                    out[s.id] = s
                }
            }
        }
        return out
    })

    /** The bounds a slider actually offers: the model-derived range when the engine reported one. */
    const minOf = (def: CatalogSlider) => sliderRanges[def.id]?.[0] ?? def.min
    const maxOf = (def: CatalogSlider) => sliderRanges[def.id]?.[1] ?? def.max

    // The number of controls (sliders) to put on a page inside a tab.
    // This only kicks in if the default control collection is overridden in the project.
    const OVERRIDE_PAGE_SIZE = 5

    // Replaces the catalog's grouped/paged Electricity sliders with `sliderIds` chunked into pages of
    // OVERRIDE_PAGE_SIZE (same label on every chunk — the pager's own "i/n" is what tells them apart),
    // still followed by the custom-GC settings page when one applies (same as defaultPages below) so a
    // self-drawn asset's settings stay reachable under an override. Falls back to null — and so to
    // defaultPages — when every id fails to resolve, rather than rendering a permanently blank tab.
    //
    // The LAST chunk gets the add/remove-asset buttons, so they end up in the same place as without an
    // override: the backend always puts the `el_collective` group last on this tab (CatalogMapper), so
    // either way the buttons follow every slider on the tab.
    const overridePages = $derived.by(() => {
        const tab = inputTabs?.[ELECTRICITY_TAB_ID]
        if (!tab) {
            return null
        }

        const sliders = []
        for (const id of tab.sliderIds) {
            const def = sliderDefs[id]
            if (!def) {
                console.error(
                    `inputTabs.${ELECTRICITY_TAB_ID}: slider "${id}" not found in the current catalog`,
                )
                continue
            }
            sliders.push(def)
        }

        if (sliders.length === 0) {
            return null
        }

        const pages = []
        for (let i = 0; i < sliders.length; i += OVERRIDE_PAGE_SIZE) {
            const isLastPage = i + OVERRIDE_PAGE_SIZE >= sliders.length
            pages.push({
                id: `inputTabs:${ELECTRICITY_TAB_ID}:${pages.length}`,
                label: tab.label,
                sliders: sliders.slice(i, i + OVERRIDE_PAGE_SIZE),
                localAssets: isLastPage,
            })
        }
        return customGcPage ? [...pages, customGcPage] : pages
    })

    // The normal, catalog-driven pages for the active tab: one per group, plus any placeholder group not
    // yet served, plus the custom-GC settings page when one applies. This is what every tab uses, unless
    // `overridePages` above replaces it.
    const defaultPages = $derived.by(() => {
        // Native arrays: the template reads `page.sliders` with `{#each}`.
        const real = (current?.groupsArray ?? []).map((g) => ({
            id: g.id,
            label: g.label,
            sliders: g.slidersArray,
        }))
        const extra =
            !real.some((g) => !isRegionGroup(g.id))
                ? []
                : (PLACEHOLDER_PAGES[current?.id] ?? []).filter(
                      (p) => !real.some((g) => g.id === p.id),
                  )
        const base = extra.length ? [...real, ...extra] : real
        // Copy only the group that hosts the buttons, not every page: a placeholder page's label and text
        // re-read the label table on every language switch, so copying one of those would freeze it to
        // whatever language was active right now.
        const withLocalAssets = base.map((p: any) =>
            p.id === LOCAL_ASSETS_GROUP ? { ...p, localAssets: true } : p,
        )
        return customGcPage
            ? [...withLocalAssets, customGcPage]
            : withLocalAssets
    })

    let pageIndex = $state(0)
    const pagesInCurrentTab = $derived.by(() => {
        if (current?.id === ELECTRICITY_TAB_ID && overridePages) {
            return overridePages
        }
        return defaultPages
    })
    const page = $derived(
        pagesInCurrentTab[Math.min(pageIndex, pagesInCurrentTab.length - 1)],
    )
    const pageNumber = $derived(
        pagesInCurrentTab.length
            ? Math.min(pageIndex, pagesInCurrentTab.length - 1) + 1
            : 0,
    )
    function nextPage() {
        if (pagesInCurrentTab.length) {
            pageIndex =
                (Math.min(pageIndex, pagesInCurrentTab.length - 1) + 1)
                % pagesInCurrentTab.length
        }
    }
    function previousPage() {
        if (pagesInCurrentTab.length) {
            pageIndex =
                (Math.min(pageIndex, pagesInCurrentTab.length - 1)
                    - 1
                    + pagesInCurrentTab.length)
                % pagesInCurrentTab.length
        }
    }

    // Picking a self-drawn asset on the map opens ITS page, wherever the rail happens to be: the settings
    // group lives on the electricity tab, so bring the rail there first — leaving the hub type if that is
    // what is showing. The jump to the page itself is the effect below, which can only run once
    // `pagesInCurrentTab` has been recomputed for the new tab; hence two effects rather than one.
    let switchedTabForCustomGcId = $state<string | null>(null)
    $effect(() => {
        const id = customGcSettings?.id ?? null
        if (id === switchedTabForCustomGcId) {
            return
        }
        switchedTabForCustomGcId = id
        if (!id) {
            return
        }
        if (!tabs.some((tab) => tab.id === ELECTRICITY_TAB_ID)) {
            return
        }
        if (ehubSelected) {
            onehub?.(false)
        }
        if (untrack(() => activeTab) !== ELECTRICITY_TAB_ID) {
            activeTab = ELECTRICITY_TAB_ID
            pageIndex = 0
        }
    })

    let pageIndexBeforeCustomGc = $state<number | null>(null)
    let shownCustomGcPageId = $state<string | null>(null)
    $effect(() => {
        const id = customGcPage?.id ?? null
        const lastIndex = Math.max(0, pagesInCurrentTab.length - 1)
        if (id === shownCustomGcPageId) {
            return
        }
        if (id) {
            if (shownCustomGcPageId === null) {
                pageIndexBeforeCustomGc = untrack(() => pageIndex)
            }
            shownCustomGcPageId = id
            pageIndex = lastIndex
        } else {
            const back = pageIndexBeforeCustomGc
            shownCustomGcPageId = null
            pageIndexBeforeCustomGc = null
            if (back !== null && untrack(() => pageIndex) > lastIndex) {
                pageIndex = Math.min(back, lastIndex)
            }
        }
    })

    /** Picking one of the three slider types also LEAVES the hub, when the hub was the chosen type. */
    function pickType(id: string) {
        activeTab = id
        pageIndex = 0
        if (ehubSelected) {
            onehub?.(false)
        }
    }

    // --- Scenario choice -------------------------------------------------------------------------------------
    // The engine identifies a scenario by UUID, so that is what a segment carries and what `onscenario` hands
    // back. "Custom" is NOT one of them: the engine has nothing to apply for it, it just means "the sliders as
    // you left them", so it gets a sentinel that is deliberately not a UUID and is never posted.
    const CUSTOM_SCENARIO = "(custom)"
    const scenarioLabel = (meta: ScenarioMetaData) =>
        langState.current === "en"
            ? meta.scenarioNameEnglish
            : meta.scenarioNameDutch
    const scenarioOptions = $derived([
        ...scenarioMetas.map((meta) => ({
            value: meta.scenarioUUID,
            label: scenarioLabel(meta),
        })),
        { value: CUSTOM_SCENARIO, label: t("controls.custom") },
    ])
    // The served scenario travels as its own UUID (App's `scenarioUUID`), which is null once the session is
    // Custom — the state the sentinel stands for, and the one a UUID this list does not carry falls back to.
    const selectedScenario = $derived(
        stagedScenario
            ?? scenarioMetas.find((m) => m.scenarioUUID === scenarioUUID)
                ?.scenarioUUID
            ?? CUSTOM_SCENARIO,
    )

    // The list is unbounded — every scenario a user saves is another row — and the rail it sits in scrolls
    // WITHOUT a visible scrollbar, so a long list would push the sliders below the fold with nothing saying
    // so. Cap the list at MAX_SCENARIO_ROWS and let it scroll inside its own card, where the scrollbar is
    // left visible: there it is the only cue the list continues. `overflow-y: auto` keeps it absent entirely
    // while everything fits, so a short list looks exactly as it did.
    //
    // MEASURED rather than a fixed pixel height: a long scenario name wraps to a second line (`white-space:
    // normal` on the column labels), so the rows are not all the same height and neither is any five of them.
    const MAX_SCENARIO_ROWS = 5
    let scenarioListEl = $state<HTMLElement | null>(null)
    let scenarioListMax = $state<string | null>(null)

    $effect(() => {
        const rowCount = scenarioOptions.length // re-measure when the list changes, labels included (language)
        const el = scenarioListEl
        if (!el) {
            return
        }
        const rows = el.firstElementChild?.children
        if (!rows || rowCount <= MAX_SCENARIO_ROWS) {
            scenarioListMax = null
            return
        }
        let height = 0
        for (let i = 0; i < MAX_SCENARIO_ROWS; i++) {
            height += rows[i].getBoundingClientRect().height
        }
        scenarioListMax = `${Math.ceil(height)}px`
    })

    // Custom is the LAST row, so on a capped list it sits below the fold. Whenever the choice lands there,
    // scroll the list to the bottom so the row that is now selected is the one you can see.
    $effect(() => {
        if (selectedScenario !== CUSTOM_SCENARIO) {
            return
        }
        const el = scenarioListEl
        if (el) {
            el.scrollTop = el.scrollHeight
        }
    })

    const SCENARIO_NAME_MAX = 60
    let namingScenario = $state(false)
    let scenarioName = $state("")
    let scenarioNameEl = $state<HTMLInputElement | null>(null)
    let confirmOverwrite = $state<string | null>(null)

    $effect(() => {
        if (namingScenario && scenarioNameEl) {
            scenarioNameEl.focus()
        }
    })

    function toggleNaming() {
        namingScenario = !namingScenario
        confirmOverwrite = null
        if (namingScenario) {
            scenarioName = ""
        }
    }

    $effect(() => {
        if (selectedScenario !== CUSTOM_SCENARIO) {
            closeNaming()
        }
    })

    function portal(node: HTMLElement) {
        document.body.appendChild(node)
        return { destroy: () => node.remove() }
    }

    function focusOnMount(node: HTMLElement) {
        node.focus()
    }

    function closeNaming() {
        namingScenario = false
        confirmOverwrite = null
    }

    async function submitScenarioName(overwrite = false) {
        const name = scenarioName.trim()
        if (!name || busy || savingScenario) {
            return
        }
        const outcome = await onsavescenario?.(name, overwrite)
        if (outcome === "exists") {
            confirmOverwrite = name
        } else if (outcome === "saved") {
            closeNaming()
            scenarioName = ""
        }
    }

    // --- The ⓘ buttons ---------------------------------------------------------------------------------------
    // The original puts an ⓘ next to every scenario row and every slider; its text is served WITH the catalog
    // (GET /catalog: each scenario and each slider carries its own text, in Dutch and English).
    // Nothing is invented here: a slider or scenario with no served text says so, in the same option-B wording.

    /** InfoPopover's ChartInfo shape wants all three levels; only `what` has served content here. */
    const infoOf = (what: string) => ({ what, read: "", source: "" })
    /** Text for the Custom scenario's info popover (previously shown as a note under the scenario list).
      Kept as three joined string-table rows rather than raw HTML, since bolding "Custom" would mean
      injecting markup into a translated string. */
    const customNote = () =>
        `${t("controls.customNote")}${t("controls.custom")}.`
    /** Scenario help: the scenario's own served info text, else the placeholder. Custom is not a served
      scenario and gets the note above instead. */
    function scenarioInfo(uuid: string, label: string) {
        if (uuid === CUSTOM_SCENARIO) {
            return infoOf(customNote())
        }
        const meta = scenarioMetas.find((m) => m.scenarioUUID === uuid)
        const own =
            langState.current === "en"
                ? meta?.scenarioInfoEnglish
                : meta?.scenarioInfoDutch
        return infoOf(own ?? tf("controls.info.scenario", { name: label }))
    }
    function sliderInfo(def: CatalogSlider) {
        // A disabled slider's own `disabledReason` (why it's shown but inert) takes priority over the
        // generic help text — that's the question a locked control actually raises.
        if (def.disabled && def.disabledReason) {
            return infoOf(def.disabledReason)
        }
        const own = langState.current === "en" ? def.infoEnglish : def.infoDutch
        const label =
            langState.current === "en" ? def.labelEnglish : def.labelDutch
        return infoOf(own ?? tf("controls.info.slider", { name: label }))
    }
    /** A catalog control with its label in the language on screen, which is the `label` Slider, Checkbox and
      Dropdown print. */
    const localized = (def: any) => ({
        ...def,
        label: langState.current === "en" ? def.labelEnglish : def.labelDutch,
    })
</script>

<!-- The ⓘ that belongs to one scenario segment. Passed to SegmentedControl as its `after` snippet, so the
     button lands beside its own segment and keeps working exactly as before (same InfoPopover, same text). -->
{#snippet scenarioInfoBtn(opt: SegOption)}
    {#if opt.value === CUSTOM_SCENARIO && selectedScenario === CUSTOM_SCENARIO && onsavescenario}
        <button
            type="button"
            class="z1-save z1-save--icon"
            data-testid="z1-save-scenario"
            disabled={busy || savingScenario}
            aria-expanded={namingScenario}
            onclick={toggleNaming}
        >
            <svg
                viewBox="0 0 24 24"
                width="14"
                height="14"
                fill="none"
                stroke="currentColor"
                stroke-width="2"
                stroke-linecap="round"
                stroke-linejoin="round"
                aria-hidden="true"
            >
                <path
                    d="M5 3h11l5 5v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z"
                />
                <path d="M7 3v5h8V3" />
                <path d="M7 21v-7h10v7" />
            </svg>
            <span>{t("controls.saveScenario.confirm")}</span>
        </button>
    {/if}
    <InfoPopover title={opt.label} info={scenarioInfo(opt.value, opt.label)} />
{/snippet}

<div class="z1">
    <!-- Scenario radio list and the four type buttons are two separate cards (not one card with a
       hairline rule) — the app's own card-stack look, one block per concern. -->
    <section class="lux-panel z1-scenario" data-testid="z1-scenario">
        <div class="z1-scenario-head">
            <h2 class="z1-heading">Scenario</h2>
        </div>
        {#if saveScenarioError}
            <div class="z1-popup-scrim" role="presentation" use:portal>
                <div
                    class="z1-popup"
                    role="alertdialog"
                    aria-modal="true"
                    aria-describedby="z1-save-error-text"
                    data-testid="z1-save-error"
                >
                    <p class="z1-popup-text" id="z1-save-error-text">
                        {t(saveScenarioError)}
                    </p>
                    <div class="z1-popup-actions">
                        <button
                            type="button"
                            class="z1-save z1-save--go"
                            data-testid="z1-save-error-ok"
                            use:focusOnMount
                            onclick={() => ondismisssaveerror?.()}
                        >
                            {t("common.ok")}
                        </button>
                    </div>
                </div>
            </div>
        {/if}
        <!-- Long scenario names, so the choice list stacks vertically; each row's info button rides along
         in the `after` snippet so it stays inside the same box as its segment. Full-bleed rows (no card
         padding around the list) — each row carries its own padding instead. -->
        <div
            class="z1-radios lux-scroll"
            bind:this={scenarioListEl}
            style:max-height={scenarioListMax}
        >
            <SegmentedControl
                as="radio"
                layout="column"
                ariaLabel={t("controls.scenarioGroup")}
                value={selectedScenario}
                onselect={(v) => onscenario?.(v)}
                options={scenarioOptions}
                after={scenarioInfoBtn}
            />
        </div>
        {#if onsavescenario && namingScenario}
            <div
                class="z1-popup-scrim"
                role="presentation"
                use:portal
                onkeydown={(event) => {
                    if (event.key === "Escape" && !savingScenario) {
                        closeNaming()
                    }
                }}
            >
                <div
                    class="z1-popup z1-popup--plain"
                    role="dialog"
                    aria-modal="true"
                    aria-labelledby="z1-save-label"
                    data-testid="z1-save-form"
                >
                    <form
                        class="z1-popup-form"
                        onsubmit={(event) => {
                            event.preventDefault()
                            submitScenarioName()
                        }}
                    >
                        <label
                            class="z1-save-label"
                            id="z1-save-label"
                            for="z1-save-name"
                        >
                            {t("controls.saveScenario.nameLabel")}
                        </label>
                        <input
                            id="z1-save-name"
                            class="z1-save-input"
                            type="text"
                            maxlength={SCENARIO_NAME_MAX}
                            data-testid="z1-save-name"
                            bind:this={scenarioNameEl}
                            bind:value={scenarioName}
                            disabled={savingScenario}
                            oninput={() => (confirmOverwrite = null)}
                        />
                        {#if confirmOverwrite}
                            <p
                                class="z1-save-confirm"
                                role="alert"
                                data-testid="z1-save-exists"
                            >
                                {tf("controls.saveScenario.exists", {
                                    name: confirmOverwrite,
                                })}
                            </p>
                        {/if}
                        <div class="z1-save-actions">
                            <button
                                type="button"
                                class="z1-save"
                                disabled={savingScenario}
                                onclick={() =>
                                    confirmOverwrite
                                        ? (confirmOverwrite = null)
                                        : closeNaming()}
                            >
                                {t("controls.saveScenario.cancel")}
                            </button>
                            {#if confirmOverwrite}
                                <button
                                    type="button"
                                    class="z1-save z1-save--danger"
                                    data-testid="z1-save-overwrite"
                                    disabled={busy || savingScenario}
                                    aria-busy={savingScenario}
                                    onclick={() => submitScenarioName(true)}
                                >
                                    {savingScenario
                                        ? t("controls.saveScenario.busy")
                                        : t("controls.saveScenario.overwrite")}
                                </button>
                            {:else}
                                <button
                                    type="submit"
                                    class="z1-save z1-save--go"
                                    data-testid="z1-save-confirm"
                                    disabled={busy
                                        || savingScenario
                                        || !scenarioName.trim()}
                                    aria-busy={savingScenario}
                                >
                                    {savingScenario
                                        ? t("controls.saveScenario.busy")
                                        : t("controls.saveScenario.confirm")}
                                </button>
                            {/if}
                        </div>
                    </form>
                </div>
            </div>
        {/if}
    </section>

    <!-- Four type buttons, then the page pager. Dropping the "TYPES" heading loses nothing: each
       button still carries its own word and icon shape, and the tablist keeps its aria-label.
       The row itself is TypeTabs, which the Bedrijfsportaal draws too — one component, one look. -->
    <section class="lux-panel z1-typepanel" data-testid="z1-typepanel">
        <TypeTabs
            tabs={typeTabs}
            active={activeType}
            ariaLabel={t("controls.typeAria")}
            idPrefix="subj-tab"
            controls="subj-panel"
            testid="z1-types"
            onpick={pickTypeTab}
        />

        <!-- Pager: arrow · "Page i/n" · arrow — hidden when the tab has one page or none. Sits between the
         type buttons and the card. -->
        {#if !ehubSelected && pagesInCurrentTab.length > 1}
            <PagerControl
                page={pageNumber}
                total={pagesInCurrentTab.length}
                onprevious={previousPage}
                onnext={nextPage}
                previousLabel={t("controls.page.previous")}
                nextLabel={t("controls.page.next")}
                prefix={t("controls.page.prefix")}
            />
        {/if}
    </section>

    <!-- The CONTEXT CARD: tinted by the active type, blocky title, then that page's sliders. E-hub fills
       the same shell with its own body (passed in as `ehubCard`) instead of a separate floating panel. -->
    {#if ehubSelected && ehubCard}
        <TypeCard
            id="subj-panel"
            labelledBy="subj-tab-ehub"
            type="ehub"
            page="ehub"
            title={ehubTitle}
            testid="z1-card-ehub"
            scroll
            {busy}
        >
            {@render ehubCard()}
        </TypeCard>
    {:else if current && page}
        <TypeCard
            id="subj-panel"
            labelledBy={`subj-tab-${activeTab}`}
            type={activeTab}
            page={page.id}
            title={page.label}
            tight
            scroll
            {busy}
        >
            {#if page.custom}
                {@const readouts = page.custom.readouts.asJsReadonlyMapView()}
                {@const areaHa = readouts.get("area_ha")}
                {@const installedKw = readouts.get("installedCapacity_kW")}
                <dl class="z1-readouts" data-testid="customgc-readouts">
                    <div class="z1-readout">
                        <dt>{t("customgc.readout.name")}</dt>
                        <dd>{page.custom.name}</dd>
                    </div>
                    {#if areaHa !== undefined}
                        <div class="z1-readout">
                            <dt>{t("customgc.readout.area")}</dt>
                            <dd>
                                {(Math.round(areaHa * 10) / 10).toLocaleString(
                                    "nl-NL",
                                )} ha
                            </dd>
                        </div>
                    {/if}
                    {#if installedKw !== undefined}
                        <div class="z1-readout">
                            <dt>{t("customgc.readout.installed")}</dt>
                            <dd>
                                {Math.round(installedKw).toLocaleString(
                                    "nl-NL",
                                )} kW
                            </dd>
                        </div>
                    {/if}
                </dl>
                {#each page.custom.controlsArray as def (def.id)}
                    {#if customGcControlShown(def)}
                        <div class="z1-ctl">
                            <div class="z1-ctl-main">
                                {#if def.kind === "CHECKBOX"}
                                    <Checkbox
                                        {def}
                                        bind:value={customGcValues[def.id]}
                                        oninput={oncustomgccommit}
                                        disabled={busy}
                                    />
                                {:else if def.kind === "ENUM"}
                                    <Dropdown
                                        {def}
                                        options={def.optionsArray}
                                        bind:value={customGcValues[def.id]}
                                        oninput={oncustomgccommit}
                                        disabled={busy}
                                    />
                                {:else}
                                    <Slider
                                        {def}
                                        bind:value={customGcValues[def.id]}
                                        oncommit={oncustomgccommit}
                                        disabled={busy}
                                    />
                                {/if}
                            </div>
                        </div>
                    {/if}
                {/each}
            {:else if page.placeholder}
                <div
                    class="z1-gap"
                    data-testid="z1-placeholder"
                    data-gap-for={page.id}
                >
                    <p>{page.placeholder}</p>
                    {#if page.detail}<p class="z1-gap-detail">
                            {page.detail}
                        </p>{/if}
                </div>
            {:else}
                {#each page.sliders ?? [] as served (served.id)}
                    {@const def = localized(served)}
                    {#if SLIDER_SECTION_KEY[def.id]}
                        <p class="z1-section" data-testid="z1-section">
                            {t(SLIDER_SECTION_KEY[def.id])}
                        </p>
                    {/if}
                    <div class="z1-ctl">
                        {#if def.kind === CatalogInputKind.CHECKBOX}
                            <div class="z1-ctl-main">
                                <Checkbox
                                    {def}
                                    bind:value={sliderValues[def.id]}
                                    oninput={oncommit}
                                    disabled={busy || !!def.disabled}
                                />
                            </div>
                            <div class="z1-ctl-info">
                                <InfoPopover
                                    title={def.label}
                                    info={sliderInfo(def)}
                                />
                            </div>
                        {:else if def.kind === CatalogInputKind.ENUM && ENUM_LAYOUT[def.id] === "radio"}
                            <div class="z1-ctl-main">
                                <div class="z1-radio-label">{def.label}</div>
                                <SegmentedControl
                                    as="radio"
                                    layout="column"
                                    size="sm"
                                    ariaLabel={def.label}
                                    testid="z1-radio"
                                    value={sliderValues[def.id]}
                                    disabled={busy || !!def.disabled}
                                    onselect={(index) => pickRadio(def, index)}
                                    options={def.optionsArray.map(
                                        (label: string, index: number) => ({
                                            value: index,
                                            label,
                                            icon: isDisplayOnlyOption(
                                                def,
                                                index,
                                            )
                                                ? "lock"
                                                : undefined,
                                            testid: "z1-radio-option",
                                        }),
                                    )}
                                />
                                {#if radioWarnings[def.id] && def.optionReason}
                                    <p
                                        class="z1-radio-warning"
                                        role="alert"
                                        data-testid="z1-radio-warning"
                                    >
                                        {def.optionReason}
                                    </p>
                                {/if}
                            </div>
                            <div class="z1-ctl-info">
                                <InfoPopover
                                    title={def.label}
                                    info={sliderInfo(def)}
                                />
                            </div>
                        {:else if def.kind === CatalogInputKind.ENUM}
                            <div class="z1-ctl-main">
                                <Dropdown
                                    {def}
                                    options={def.optionsArray}
                                    bind:value={sliderValues[def.id]}
                                    oninput={oncommit}
                                    disabled={busy || !!def.disabled}
                                />
                            </div>
                            <div class="z1-ctl-info">
                                <InfoPopover
                                    title={def.label}
                                    info={sliderInfo(def)}
                                />
                            </div>
                        {:else}
                            <div class="z1-ctl-main">
                                <Slider
                                    {def}
                                    min={minOf(def)}
                                    max={maxOf(def)}
                                    bind:value={sliderValues[def.id]}
                                    {oninput}
                                    {oncommit}
                                    disabled={busy || !!def.disabled}
                                >
                                    {#snippet info()}<InfoPopover
                                            title={def.label}
                                            info={sliderInfo(def)}
                                        />{/snippet}
                                </Slider>
                            </div>
                        {/if}
                    </div>
                {/each}

                {#if page.localAssets && onaddcustomgc}
                    <p class="z1-section" data-testid="z1-section">
                        {t("controls.section.local")}
                    </p>
                    <div
                        class="z1-local"
                        role="group"
                        aria-label={t("customgc.add.aria")}
                        data-testid="customgc-buttons"
                    >
                        <button
                            type="button"
                            class="z1-local-btn"
                            class:is-active={drawingKind === "SOLARFARM"}
                            data-kind="SOLARFARM"
                            aria-pressed={drawingKind === "SOLARFARM"}
                            disabled={busy}
                            data-testid="customgc-add-solarfarm"
                            onclick={() => onaddcustomgc("SOLARFARM")}
                        >
                            <svg
                                viewBox="0 0 24 24"
                                width="16"
                                height="16"
                                fill="none"
                                stroke="currentColor"
                                stroke-width="1.8"
                                stroke-linecap="round"
                                stroke-linejoin="round"
                                aria-hidden="true"
                            >
                                <path
                                    d="M3 17h18l-2.4-9H5.4L3 17ZM9.3 8 8 17M14.7 8 16 17M4.2 12.5h15.6"
                                />
                            </svg>
                            <span>{t("customgc.add.solarpark")}</span>
                        </button>
                        <button
                            type="button"
                            class="z1-local-btn"
                            class:is-active={drawingKind === "WINDFARM"}
                            data-kind="WINDFARM"
                            aria-pressed={drawingKind === "WINDFARM"}
                            disabled={busy}
                            data-testid="customgc-add-windfarm"
                            onclick={() => onaddcustomgc("WINDFARM")}
                        >
                            <svg
                                viewBox="0 0 24 24"
                                width="16"
                                height="16"
                                fill="none"
                                stroke="currentColor"
                                stroke-width="1.8"
                                stroke-linecap="round"
                                stroke-linejoin="round"
                                aria-hidden="true"
                            >
                                <path
                                    d="M12 12V21M12 12 5.5 9M12 12l6-4.5M12 12l1.6 7"
                                />
                                <circle cx="12" cy="12" r="1.6" />
                            </svg>
                            <span>{t("customgc.add.windpark")}</span>
                        </button>
                        <button
                            type="button"
                            class="z1-local-btn"
                            class:is-active={drawingKind === "BATTERY"}
                            data-kind="BATTERY"
                            aria-pressed={drawingKind === "BATTERY"}
                            disabled={busy}
                            data-testid="customgc-add-battery"
                            onclick={() => onaddcustomgc("BATTERY")}
                        >
                            <svg
                                viewBox="0 0 24 24"
                                width="16"
                                height="16"
                                fill="none"
                                stroke="currentColor"
                                stroke-width="1.8"
                                stroke-linecap="round"
                                stroke-linejoin="round"
                                aria-hidden="true"
                            >
                                <rect
                                    x="3"
                                    y="8"
                                    width="15"
                                    height="9"
                                    rx="1.6"
                                />
                                <path d="M21 11v3M7 11v3M11 11v3" />
                            </svg>
                            <span>{t("customgc.add.battery")}</span>
                        </button>
                    </div>
                    {#if customGcAssets.length > 0}
                        <div
                            class="z1-local z1-local--danger"
                            data-testid="customgc-delete-buttons"
                        >
                            <button
                                type="button"
                                class="z1-local-btn is-danger"
                                disabled={busy}
                                data-testid="customgc-delete"
                                onclick={() => onremovecustomgc?.()}
                            >
                                <svg
                                    viewBox="0 0 24 24"
                                    width="16"
                                    height="16"
                                    fill="none"
                                    stroke="currentColor"
                                    stroke-width="1.8"
                                    stroke-linecap="round"
                                    stroke-linejoin="round"
                                    aria-hidden="true"
                                >
                                    <path
                                        d="M3 6h18M8 6V4h8v2M6 6l1 14h10l1-14"
                                    />
                                </svg>
                                <span>{t("customgc.delete")}</span>
                            </button>
                            <button
                                type="button"
                                class="z1-local-btn is-danger"
                                disabled={busy}
                                data-testid="customgc-delete-all"
                                onclick={() => onremoveallcustomgc?.()}
                            >
                                <svg
                                    viewBox="0 0 24 24"
                                    width="16"
                                    height="16"
                                    fill="none"
                                    stroke="currentColor"
                                    stroke-width="1.8"
                                    stroke-linecap="round"
                                    stroke-linejoin="round"
                                    aria-hidden="true"
                                >
                                    <path
                                        d="M3 6h18M8 6V4h8v2M6 6l1 14h10l1-14M10 11v6M14 11v6"
                                    />
                                </svg>
                                <span>{t("customgc.deleteAll")}</span>
                            </button>
                        </div>
                    {/if}
                {/if}
            {/if}
        </TypeCard>
    {/if}
</div>

<style>
    /* All values are tokens. The context card itself is plain --lux-surface in both themes; TypeCard.svelte
     mixes the type tint into --lux-surface for its own small chips (the icon badge, Slider's value
     readout) in dark mode instead of using --card-tint directly. */
    .z1 {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-2);
    }

    @media (min-width: 1024px) {
        .z1 {
            height: 100%;
            min-height: 0;
        }
    }

    /* corner-audit: exempt — plain, uniform rounded corners for this panel, not the app's house-corner
     cut (--lux-radius-lg is `14px 0 14px 14px`); redesign (issue #225 follow-up) direction.
     `flex: none`: neither block gives up height to the card below, which has a floor of its own. */
    .z1-scenario,
    .z1-typepanel {
        border-radius: 14px;
        flex: none;
    }

    /* No card-level padding: the header has its own, and every row below carries its own too (full-bleed
     rows, so the active row's tint and its left border reach the card's edges). overflow:hidden clips
     the first/last row's square corners to the card's own rounded ones. */
    .z1-scenario {
        overflow: hidden;
    }
    .z1-scenario-head {
        padding: var(--lux-space-3) var(--lux-space-4);
        border-bottom: 1px solid var(--lux-border);
    }

    .z1-save {
        flex: none;
        padding: var(--lux-space-1) var(--lux-space-2);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface);
        font: 600 var(--lux-text-xs)/1.2 var(--lux-font-body);
        color: var(--lux-text-muted);
        cursor: pointer;
        transition:
            border-color var(--lux-transition),
            color var(--lux-transition);
    }
    .z1-save:hover:not(:disabled) {
        border-color: var(--lux-accent-border);
        color: var(--lux-accent-strong);
    }
    .z1-save--icon {
        display: inline-flex;
        align-items: center;
        gap: var(--lux-space-1);
    }
    .z1-save:disabled {
        opacity: 0.45;
        cursor: not-allowed;
    }
    .z1-save--go {
        background: var(--lux-accent-fill);
        border-color: var(--lux-accent-fill);
        color: var(--lux-on-accent);
        font-weight: 800;
    }
    .z1-save--go:hover:not(:disabled) {
        background: var(--lux-accent-fill-hover);
        color: var(--lux-on-accent);
    }
    .z1-save--danger {
        border-color: var(--lux-danger-fg);
        background: var(--lux-danger-bg);
        color: var(--lux-danger-fg);
        font-weight: 800;
    }
    .z1-save--danger:hover:not(:disabled) {
        border-color: var(--lux-danger-fg);
        background: color-mix(
            in srgb,
            var(--lux-danger-fg) 18%,
            var(--lux-danger-bg)
        );
        color: var(--lux-danger-fg);
    }
    .z1-save-confirm {
        margin: 0;
        font-size: var(--lux-text-xs);
        line-height: 1.35;
        color: var(--lux-text);
    }
    .z1-save-label {
        font: 600 var(--lux-text-xs)/1.2 var(--lux-font-body);
        color: var(--lux-text-muted);
    }
    .z1-save-input {
        width: 100%;
        padding: var(--lux-space-1_5) var(--lux-space-2);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface);
        font: 400 var(--lux-text-sm)/1.3 var(--lux-font-body);
        color: var(--lux-text);
    }
    .z1-save-input:focus {
        outline: 2px solid var(--lux-accent-border);
        outline-offset: 0;
    }
    .z1-save-actions {
        display: flex;
        justify-content: flex-end;
        gap: var(--lux-space-1);
    }
    .z1-popup-scrim {
        position: fixed;
        inset: 0;
        z-index: var(--lux-z-drawer);
        display: grid;
        place-items: center;
        padding: var(--lux-space-4);
        background: color-mix(in srgb, var(--lux-bg) 45%, transparent);
    }
    .z1-popup {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-3);
        width: min(360px, 100%);
        padding: var(--lux-space-4);
        border: 1px solid
            color-mix(
                in srgb,
                var(--lux-warning-dialog-fg) 25%,
                var(--lux-warning-dialog-bg)
            );
        border-radius: var(--lux-radius-md);
        background: var(--lux-warning-dialog-bg);
        box-shadow: var(--lux-shadow-3);
    }
    .z1-popup--plain {
        border-color: var(--lux-border-strong);
        background: var(--lux-surface);
    }
    .z1-popup-form {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-3);
    }
    .z1-popup-text {
        margin: 0;
        font-size: var(--lux-text-sm);
        line-height: 1.4;
        color: var(--lux-warning-dialog-fg);
    }
    .z1-popup-actions {
        display: flex;
        justify-content: flex-end;
    }

    /* Scenario's own quiet caption — deliberately NOT kept in sync with ChartView's `.rc-title` anymore
     (that one stays the bold blocky teal look), but still the brand's own display font, just small. */
    .z1-heading {
        margin: 0;
        font: 700 var(--lux-text-xs)/1.2 var(--lux-font-display);
        letter-spacing: 0.08em;
        text-transform: uppercase;
        color: var(--lux-text-faint);
    }

    /* A capped list scrolls in place; `auto` means no scrollbar at all until there is something to scroll
     to. overscroll-behavior keeps the wheel inside the list instead of carrying on into the rail. */
    .z1-radios {
        display: flex;
        flex-direction: column;
        overflow-y: auto;
        overscroll-behavior: contain;
    }

    /* TYPES — TypeTabs draws its own grey groove (see TypeTabs.svelte); this card just gives it air on
     every side. Constant bottom padding (not the pager's margin) so the card looks the same whether
     the pager is showing or hidden (one page, or none). */
    .z1-typepanel {
        padding: var(--lux-space-3);
    }

    /* One control row = the control plus its info button, placed beside the row rather than inside the
     control's own label. */
    .z1-ctl {
        display: flex;
        align-items: flex-start;
        gap: var(--lux-space-1_5);
    }
    .z1-ctl-main {
        flex: 1;
        min-width: 0;
    }
    .z1-ctl-info {
        flex: none;
        padding-top: 2px;
    }
    .z1-radio-label {
        margin-bottom: var(--lux-space-1);
        font-size: var(--lux-text-sm);
        font-weight: 600;
        color: var(--lux-text);
    }
    .z1-radio-warning {
        margin-top: var(--lux-space-2);
        padding: var(--lux-space-2) var(--lux-space-3);
        border-left: 3px solid var(--lux-warning-fg);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-warning-bg);
        font-size: var(--lux-text-xs);
        line-height: 1.4;
        color: var(--lux-text);
    }

    /* Sub-heading inside a page. Pulled up by half the body's gap so it hugs the block of sliders it
     names instead of floating evenly between two blocks. */
    .z1-section {
        margin-bottom: calc(-1 * var(--lux-space-2));
        font: 700 var(--lux-text-sm)/1.3 var(--lux-font-body);
        color: var(--lux-text);
    }

    .z1-local {
        display: grid;
        grid-template-columns: repeat(3, minmax(0, 1fr));
        gap: var(--lux-space-2);
    }
    .z1-local--danger {
        grid-template-columns: repeat(2, minmax(0, 1fr));
        margin-top: var(--lux-space-2);
        padding-top: var(--lux-space-2);
        border-top: 1px solid var(--lux-border);
    }
    /* Same shell as the four type buttons above, so the rail reads as one family: surface fill, one-pixel
     border, the type's colour carried by the icon. Picking one fills it like the selected Elektriciteit
     button — these draw onto the electricity tab, so they borrow its yellow — and it returns to the plain
     shell when the drawing ends. Fill, 2px border and weight 800 travel together, so the active button is
     never signalled by colour alone. */
    .z1-local-btn {
        display: flex;
        flex-direction: column;
        align-items: center;
        gap: var(--lux-space-1);
        padding: var(--lux-space-2) var(--lux-space-1);
        border: 1px solid var(--lux-border);
        border-radius: var(--lux-radius-sm);
        background: var(--lux-surface);
        font: 600 var(--lux-text-xs)/1.2 var(--lux-font-body);
        color: var(--lux-text);
        text-align: center;
        cursor: pointer;
        transition:
            border-color var(--lux-transition),
            background var(--lux-transition);
    }
    .z1-local-btn:hover:not(:disabled) {
        border-color: var(--lux-accent-border);
    }
    .z1-local-btn.is-active {
        border-width: 2px;
        padding: calc(var(--lux-space-2) - 1px) calc(var(--lux-space-1) - 1px);
        border-color: var(--lux-type-electricity);
        background: var(--lux-type-electricity);
        font-weight: 800;
        color: var(--lux-type-ink);
    }
    .z1-local-btn:disabled {
        opacity: 0.45;
        cursor: not-allowed;
    }
    .z1-local-btn.is-danger {
        border-color: color-mix(in srgb, var(--lux-danger-fg) 55%, transparent);
        background: var(--lux-danger-bg);
        color: var(--lux-danger-fg);
    }
    .z1-local-btn.is-danger:hover:not(:disabled) {
        filter: none;
        background: color-mix(
            in srgb,
            var(--lux-danger-fg) 18%,
            var(--lux-danger-bg)
        );
    }

    .z1-readouts {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-1);
        margin: 0;
    }
    .z1-readout {
        display: flex;
        align-items: baseline;
        justify-content: space-between;
        gap: var(--lux-space-2);
    }
    .z1-readout dt {
        font-size: var(--lux-text-xs);
        color: var(--lux-text-muted);
    }
    .z1-readout dd {
        margin: 0;
        font: 700 var(--lux-text-sm)/1.2 var(--lux-font-body);
        color: var(--lux-text);
    }

    /* A page/section the app doesn't build yet, shown honestly in place rather than hidden. */
    .z1-gap {
        padding: var(--lux-space-4);
        border: 1px dashed var(--lux-border-strong);
        border-radius: var(--lux-radius-md);
        background: color-mix(in srgb, var(--lux-surface) 55%, transparent);
        font-size: var(--lux-text-sm);
        font-weight: 600;
        line-height: 1.4;
        color: var(--lux-text-muted);
    }
    .z1-gap-detail {
        margin-top: var(--lux-space-2);
        font-weight: 400;
        font-size: var(--lux-text-xs);
        color: var(--lux-text-faint);
    }
</style>
