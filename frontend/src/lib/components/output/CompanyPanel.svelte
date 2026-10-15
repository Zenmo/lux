<script lang="ts">
    // G4-④ — the remake's UI_company screen: SELECT A CONNECTION, then everything on this panel is that one
    // connection's. It is the only screen in the model whose controls address a single GridConnection
    // (issue #14, Ate's bullet "sliders specifically for a single (company) GC"); every other screen addresses
    // the whole area. The data path is GET/POST /company (CompanyGetEndpoint/CompanyPostEndpoint → CompanyMapper), and the
    // per-connection results come from the same GET /scope the map-click detail panel uses — same chart builders,
    // same thresholds, no second implementation.
    //
    // REGISTRY-DRIVEN, and honest. The server returns ALL 43 controls of the AnyLogic screen. A control the
    // engine can serve is rendered live; one it cannot is rendered DISABLED WITH ITS REASON, never hidden. That
    // is a deliberate deviation from the original (which just shows every control as if it worked): a gap you can
    // read on screen is a gap someone can close.
    //
    // ── Z4, 26 Jul: PUT IN THE ORIGINAL'S ORDER (plan "Svelte UI in the AnyLogic order", zone Z4) ──────────────
    // The original's bedrijvenportaal is a SCREEN, not a side panel: `C:\dev\lux2\screenshots-anylogic\
    // chrome_Elv7YV692v.png` (the portal as it opens) and `...\chrome_uKhijmnJBX.png` (Financieel open). Read off
    // those two pictures, the layout is:
    //
    //   ┌ capaciteit-tabel ┬ bedrijfsnaam + adres ┬ klok ┬ Terug naar hoofdscherm ┐
    //   ├──────────────────┴──────────────────────┴──────┴────────────────────────┤
    //   │ scenario radios │  resultatenpaneel A          │  resultatenpaneel B     │
    //   │ WARMTE          │  (Energie/Financieel/        │  (zelfde tabset —       │
    //   │ ELEKTRICITEIT   │   Duurzaamheid + sub-pillen) │   de vergelijking)      │
    //   │ TRANSPORT       │                              │                         │
    //   └─────────────────┴──────────────────────────────┴─────────────────────────┘
    //
    // WHAT CHANGED HERE, and nothing else: the ORDER and the SHELL. Every data binding, every POST, every
    // control id and every data-testid is the one that was here before. What moved:
    //   1. the panel became the portal SCREEN (a fixed layer under the app header, on the original's petrol
    //      canvas) instead of a stack of cards in the 440 px right rail — the two side-by-side result panels
    //      do not exist at 440 px, and they are the point of this screen;
    //   2. the three capacity numbers became the original's Aansluitings-capaciteit TABLE (type / status / kW);
    //   3. the sliders are ordered by the ORIGINAL's stacks — Warmte, then Elektriciteit, then Transport with
    //      its Auto's / Busjes / Trucks blocks — instead of by the server's group order. The server's groups
    //      are still the source of every control; only the reading order is the original's (see STACKS).
    //   4. the results got the original's Energie / Financieel / Duurzaamheid tab set with its sub-pills.
    // Anything the server serves that this order does not name still renders, under "Overige bedieningen" —
    // an unnamed control must never silently disappear.
    //
    // THE CLOCK of the original's header is deliberately NOT rebuilt here: this app computes a whole year in
    // one go, so there is no simulation clock to show. (The top strip that used to carry the run period was
    // removed in smaakronde 1, Auke 26 juli.)
    import ChartBoard from "./ChartBoard.svelte"
    import type { ResolvedChartSelection } from "../../results"
    import Skeleton from "../common/Skeleton.svelte"
    import SegmentedControl from "../common/SegmentedControl.svelte"
    // Three pieces main extracted out of this file (#188) while this branch was out. They are adopted rather
    // than re-inlined; what the second round of feedback changed about each of them moved INTO them.
    import CompanyCapacityTable from "./CompanyCapacityTable.svelte"
    import CompanyControlRow from "./CompanyControlRow.svelte"
    import TripConfigDialog from "./TripConfigDialog.svelte"
    import TypeTabs from "../common/TypeTabs.svelte"
    import TypeCard from "../common/TypeCard.svelte"
    import InfoPopover from "../common/InfoPopover.svelte"
    import CalculateBar from "../calcbar/CalculateBar.svelte"
    import ThemeToggle from "../header/ThemeToggle.svelte"
    import LanguageSwitch from "../header/LanguageSwitch.svelte"
    import { client } from "../../client.js"
    import { createTripConfigRequest } from "lux-shared"
    import { t, tf, type LabelKey } from "../../i18n/labels"
    import { langState } from "../../i18n/lang.svelte"
    import { fmt1 } from "../../format.js"
    import { allControls } from "../../company"
    import type { CompanyControl, CompanyResponse } from "lux-shared"
    import type { ResultsView } from "../../resultsUi"

    let {
        dataset,
        gcId,
        payload,
        chartSelection,
        results = null,
        busy = false,
        staged = 0,
        onback,
        onpick,
        onedit,
        onprices,
        onrun,
    }: {
        dataset: string
        gcId: string
        /** Which charts the board offers, resolved by App from the project's options. */
        chartSelection: ResolvedChartSelection
        /** the bulk results payload — used only as a re-fetch trigger (its identity changes per recompute) */
        payload: unknown
        /**
         * THE CHARTS OF THIS CONNECTION, and no second read to get them: the portal only opens for a connection
         * the map has selected, so App's `resultsRequest` is already `{kind:'gc', id}` for exactly this one and
         * `results` is its `ResultsData`.
         */
        results?: ResultsView | null
        /** The year is running. The controls are disabled meanwhile, as on the main screen. */
        busy?: boolean
        /**
         * App's count of changes the charts have not been through a run with — this screen's and the main
         * screen's together, because one press runs the year for both.
         */
        staged?: number
        onback: () => void
        /** switch to another connection of the same owner (cb_selectGC) */
        onpick?: (id: string) => void
        /** a change reached the model; `key` names it, so App counts it until the next run */
        onedit?: (key: string) => void
        /** a price of this company changed: the charts follow without a new run */
        onprices?: () => void
        /** run the year: App's own run, the one the main screen's button does */
        onrun?: () => Promise<void> | void
    } = $props()

    let doc = $state<CompanyResponse | null>(null)
    let err = $state<string | null>(null)
    let rejected = $state<string | null>(null) // the engine refused a value (e.g. contract > physical)
    let loading = $state(false)
    let tripPosting = $state(false)
    /** control id -> knob position while the user drags (the server is the truth after each POST) */
    let values = $state<Record<string, number>>({})
    let seq = 0

    const live = $derived<readonly CompanyControl[]>(
        allControls(doc).filter((c) => c.served),
    )
    // Only the controls this panel can actually render as an input; the live buttons/composites are chrome
    // (back, simulate-year, error-OK) and are drawn as the screen's own affordances, not as rows.
    // G5-B3: `radio` joined the list the moment the scenario and heating radios stopped being blocked. A control
    // that is served but has no affordance on screen is the worst of both worlds — it reads as working and does
    // nothing — so anything the server marks served is rendered here or drawn as its own affordance below.
    const INPUT_KINDS = new Set(["slider", "checkbox", "radio"])
    const liveInputs = $derived<readonly CompanyControl[]>(
        live.filter((c) => INPUT_KINDS.has(c.kind)),
    )
    const byId = $derived.by(() => {
        const m = new Map<string, CompanyControl>()
        for (const c of liveInputs) {
            m.set(c.id, c)
        }
        return m
    })

    /** One control by its source id — used only by the screen's own affordances (buttons, the dialog). */
    function ctl(id: string): CompanyControl | undefined {
        return allControls(doc).find((c) => c.id === id)
    }
    const simulateCtl = $derived(ctl("gr_simulateYearToCalculateKPIs"))
    const okCtl = $derived(ctl("button_errorOK"))
    const tripOpenCtls = $derived(
        allControls(doc).filter(
            (c) =>
                c.id.startsWith("button_openVehicleTripsConfigurationMenu_")
                && c.served,
        ),
    )
    const tripResetCtl = $derived(ctl("button_configureVehicleTrips_reset"))

    // ── The ORIGINAL's left-rail order ─────────────────────────────────────────────────────────────────────────
    // Read straight off chrome_Elv7YV692v.png: WARMTE (besparing, then the five heating options), ELEKTRICITEIT
    // (besparing, the two contract capacities, batterij, PV, curtailment) and TRANSPORT (besparing, slim laden,
    // then Auto's / Busjes / Trucks, each with Elektrisch / Waterstof / Fossiele brandstof and its own
    // "Configureer rijtijden" button). Note what this fixes: the original's ELEKTRICITEIT stack mixes two SERVER
    // groups (`electricity` and `grid`), which is exactly why the order has to be written out by control id
    // rather than taken from the groups. Ids that are not in this table still render (see restControls).
    interface VehicleBlock {
        readonly labelKey: LabelKey
        readonly type: string
        readonly ids: readonly string[]
    }
    interface RailStack {
        readonly id: string
        readonly labelKey: LabelKey
        /** A `TypeIcon` id. Warmte, Elektriciteit and Transport use the main screen's own glyphs. */
        readonly icon: "warmte" | "electricity" | "mobility" | "connection"
        readonly ids: readonly string[]
        readonly vehicles?: readonly VehicleBlock[]
    }
    const STACKS: readonly RailStack[] = [
        {
            id: "elektriciteit",
            labelKey: "company.stack.electricity",
            icon: "electricity",
            ids: [
                "sl_electricityDemandCompanyReduction",
                "sl_batteryCompany",
                "sl_rooftopPVCompany",
            ],
        },
        {
            id: "warmte",
            labelKey: "company.stack.heat",
            icon: "warmte",
            ids: ["sl_heatDemandCompanyReduction", "rb_heatingTypePrivateUI"],
        },
        {
            id: "transport",
            labelKey: "company.stack.transport",
            icon: "mobility",
            ids: [
                "sl_mobilityDemandCompanyReduction",
                "cb_smartChargingCompany",
            ],
            vehicles: [
                {
                    labelKey: "company.vehicles.cars",
                    type: "CAR",
                    ids: [
                        "sl_electricCarsCompany",
                        "sl_hydrogenCarsCompany",
                        "sl_petroleumFuelCarsCompany",
                    ],
                },
                {
                    labelKey: "company.vehicles.vans",
                    type: "VAN",
                    ids: [
                        "sl_electricVansCompany",
                        "sl_hydrogenVansCompany",
                        "sl_petroleumFuelVansCompany",
                    ],
                },
                {
                    labelKey: "company.vehicles.trucks",
                    type: "TRUCK",
                    ids: [
                        "sl_electricTrucksCompany",
                        "sl_hydrogenTrucksCompany",
                        "sl_petroleumFuelTrucksCompany",
                    ],
                },
            ],
        },
        // The connection's own three controls, which used to sit at the top of ELEKTRICITEIT. They are the
        // server's own `grid` group (CompanyMapper: "Aansluiting"), and they are what the two lines of the
        // capacity table further up describe — so they read as one thing, not as an electricity setting.
        {
            id: "aansluiting",
            labelKey: "company.stack.connection",
            icon: "connection",
            ids: [
                "sl_GCCapacityCompany",
                "sl_GCCapacityCompany_Feedin",
                "cb_curtailmentCompany",
            ],
        },
    ]
    const SCENARIO_ID = "rb_scenariosPrivateUI"
    const RAIL_IDS = new Set<string>([
        SCENARIO_ID,
        ...STACKS.flatMap((s) => [
            ...s.ids,
            ...(s.vehicles ?? []).flatMap((v) => v.ids),
        ]),
    ])

    // ── The rail FOLDS (issue #197) ────────────────────────────────────────────────────────────────────────────
    // The original showed all 43 controls at once, which for a company with no vehicles is nine empty rows of
    // nothing. The two cards that are NOT one of the four types — the connection you picked and its scenario —
    // fold; both start open, because they are what the portal opens on.
    //
    // The four STACKS do not fold any more: they are the main screen's four TYPE BUTTONS with one tab page
    // under them (see `stackTabs` below), so exactly one of them is on screen at a time and the rail is as
    // short as the main screen's left column.
    //
    // Folding is never colour: the header is a button carrying `aria-expanded` and a chevron that turns, and
    // the body is simply not there when it is shut.
    let openCards = $state<Set<string>>(new Set(["connection", "scenario"]))
    const isOpen = (id: string): boolean => openCards.has(id)
    function toggleCard(id: string): void {
        const next = new Set(openCards)
        if (!next.delete(id)) {
            next.add(id)
        }
        openCards = next
    }

    /** The served controls of one id list, in the list's order; ids the server did not send are skipped. */
    function pick(ids: readonly string[]): CompanyControl[] {
        const out: CompanyControl[] = []
        for (const id of ids) {
            const c = byId.get(id)
            if (c) {
                out.push(c)
            }
        }
        return out
    }
    const scenarioCtl = $derived(byId.get(SCENARIO_ID))

    /** The served ⓘ text of one scenario option, in the language on screen. */
    function scenarioInfo(index: number): string | undefined {
        const texts =
            langState.current === "en"
                ? scenarioCtl?.optionInfosEnglishArray
                : scenarioCtl?.optionInfosDutchArray
        return texts?.[index]
    }

    /** A control's label in the language on screen. */
    const labelOf = (c: CompanyControl): string =>
        langState.current === "en" ? c.labelEnglish : c.labelDutch
    /** A control's served ⓘ text in the language on screen; undefined when it has none. */
    const infoOf = (c: CompanyControl): string | undefined =>
        (langState.current === "en" ? c.infoEnglish : c.infoDutch) ?? undefined

    // ── The four TYPE TABS ──────────────────────────────────────────────────────────────────────────────────
    // Elektriciteit · Warmte · Transport · Aansluiting, drawn by the main screen's own TypeTabs/TypeCard, so
    // this rail picks a subject the way the main screen does — right down to the tint of the page and the
    // colour of the button. The fourth slot is the main screen's E-hub slot. Here it holds the connection's own
    // three controls, so it has that slot's colours, but its own word and icon.
    //
    // A stack the server serves nothing for is not offered: an empty page explains nothing. That is the same
    // filter the folded version used to decide whether to draw the card at all.
    const shownStacks = $derived(
        STACKS.filter(
            (st) =>
                pick(st.ids).length
                || (st.vehicles ?? []).some((v) => pick(v.ids).length),
        ),
    )
    const stackTabs = $derived(
        shownStacks.map((st) => ({
            id: st.id,
            type: st.icon,
            label: t(st.labelKey),
        })),
    )
    let activeStack = $state<string>(STACKS[0].id)
    // Keep the open tab valid: which stacks have controls depends on the connection, and picking another
    // company must not leave the rail pointing at a page that is no longer offered.
    $effect(() => {
        if (!shownStacks.some((st) => st.id === activeStack)) {
            activeStack = shownStacks[0]?.id ?? STACKS[0].id
        }
    })
    const activeStackDef = $derived(
        shownStacks.find((st) => st.id === activeStack) ?? null,
    )
    /** Everything the order above does not name — rendered at the bottom so nothing can silently vanish. */
    const restControls = $derived(liveInputs.filter((c) => !RAIL_IDS.has(c.id)))
    /** "Auto's — Elektrisch" inside a block already titled "Auto's" reads as just "Elektrisch". */
    function shortLabel(label: string): string {
        const i = label.indexOf("\u2014")
        return i >= 0 ? label.slice(i + 1).trim() : label
    }
    const capStatus = (v: number | null | undefined): string =>
        t(
            typeof v === "number" && Number.isFinite(v)
                ? "company.cap.known"
                : "company.cap.unknown",
        )
    const hasOwnName = $derived(
        doc != null && doc.owner != null && doc.owner !== gcId,
    )

    /** The knobs, from the server's own numbers. */
    function syncValues(d: CompanyResponse | null) {
        const v: Record<string, number> = {}
        for (const c of [...allControls(d), ...(d?.tariffsArray ?? [])]) {
            if (c.served && typeof c.value === "number") {
                v[c.id] = c.value
            }
        }
        values = v
    }

    /** Which connection the catalogue on screen belongs to. Not `$state`: only the effect below reads it. */
    let docGc = ""
    $effect(() => {
        const ds = dataset
        const id = gcId
        void payload // re-read after every recompute: the catalogue's values moved with it
        err = null
        rejected = null
        // BLANK ONLY WHEN THE CONNECTION CHANGES. A recompute re-reads the same catalogue for the same
        // connection, and dropping `doc` for the length of that read tore the whole screen down and built it
        // again — which threw away the arrangement of the chart board and every fold in the rail, on every
        // slider move. The `seq` guard below already keeps an overtaken read from landing.
        if (docGc !== id) {
            doc = null
            docGc = id
        }
        if (!ds || !id) {
            return
        }
        const my = ++seq
        loading = true
        send(() => client.fetchCompany(ds, id))
            .then((c: CompanyResponse) => {
                if (my !== seq) {
                    return
                }
                doc = c
                syncValues(c)
            })
            .catch((e: unknown) => {
                if (my === seq) {
                    err = e instanceof Error ? e.message : String(e)
                }
            })
            .finally(() => {
                if (my === seq) {
                    loading = false
                }
            })
    })

    // --- EVERY CHANGE GOES TO THE ENGINE AT ONCE ---------------------------------------------------------------
    // A slider when it is let go, a checkbox or radio when it is clicked: each change is applied on its own,
    // and the server answers with the re-read catalogue, so linked numbers (the other vehicle sliders of a
    // class, the capacity table) follow at once. The year is not run — that stays behind the run button,
    // whose count App keeps for both screens.
    //
    // `sent` is the last request on its way. Each change waits for the one before it, and a run waits for
    // the last one, so the run includes every change made before it was pressed. A re-read of the catalogue
    // waits in the same line, so an older answer cannot land after a newer one.
    let sent: Promise<unknown> = Promise.resolve()

    function send<T>(request: () => Promise<T>): Promise<T> {
        const answer = sent.then(request)
        sent = answer.catch(() => {})
        return answer
    }

    /** Redraw from a catalogue the server just sent, if it is still the connection on screen. */
    function show(gc: string, c: CompanyResponse | undefined) {
        if (c && gc === gcId) {
            doc = c
            syncValues(c)
        }
    }

    /**
     * The engine refused a change (a contract above the physical capacity, say). Nothing was applied, so the
     * knobs go back to what the model holds, and a pop-up says why.
     */
    async function refused(gc: string, e: unknown) {
        rejected = e instanceof Error ? e.message : String(e)
        try {
            show(gc, await client.fetchCompany(dataset, gc))
        } catch {
            /* keep what we have */
        }
    }

    /** The pop-up hangs from the page itself, so it lies above the whole screen. */
    function portal(node: HTMLElement) {
        document.body.appendChild(node)
        return { destroy: () => node.remove() }
    }

    function focusOnMount(node: HTMLElement) {
        node.focus()
    }

    function onControlInput(id: string, value: number) {
        values = { ...values, [id]: value }
    }

    async function onControlCommit(id: string, value: number) {
        values = { ...values, [id]: value }
        const gc = gcId
        onedit?.(`${gc}:${id}`)
        try {
            const res = await send(() =>
                client.applyCompanyValue(dataset, gc, id, value),
            )
            show(gc, res.company)
        } catch (e: unknown) {
            await refused(gc, e)
        }
    }

    // --- THE PRICES OF THIS COMPANY ----------------------------------------------------------------------------
    // The server sends them next to the groups of the screen, and only the ones this company has a use for. A
    // price is no input of the year run: a change needs no new run, so it is not counted for the run button
    // and the charts are read again at once.
    const tariffRows = $derived<readonly CompanyControl[]>(
        (doc?.tariffsArray ?? []).filter((c) => c.served),
    )

    async function onPriceCommit(id: string, value: number) {
        values = { ...values, [id]: value }
        const gc = gcId
        try {
            const res = await send(() =>
                client.applyCompanyValue(dataset, gc, id, value),
            )
            show(gc, res.company)
            onprices?.()
        } catch (e: unknown) {
            await refused(gc, e)
        }
    }

    /**
     * G5-B3 — gr_simulateYearToCalculateKPIs: the year, run once for every change made on either screen.
     * When it lands, the `payload` effect above re-reads this catalogue and the charts refresh.
     */
    async function runYear() {
        if (busy) {
            return
        }
        rejected = null
        await sent
        await onrun?.()
    }

    // ── G5-B5: the trip configurator dialog ──────────────────────────────────────────────────────────────────
    // The AnyLogic screen paints a 7x24 grid of buttons plus a weekly distance. The engine work behind it
    // (f_confirmVehicleTripsConfiguration and the reset) rides on POST /company's `tripConfig` key.
    let tripOpen = $state<string | null>(null) // the vehicle class whose panel is open
    let tripMsg = $state<string | null>(null)
    /** The panel's own box, for the outside-click below. */
    let tripEl = $state<HTMLElement | undefined>(undefined)

    /**
     * CLICKING AWAY CLOSES IT. The configurator hangs over the board, next to the button that opened it, and
     * it has no backdrop to dismiss — so until now the only way out was its own ✕, and a panel that ignores
     * every click around it reads as stuck. Escape closes it too, which is what a layer over the screen owes
     * a keyboard.
     *
     * `pointerdown` and not `click`, and the same guard the results bar uses: the press decides, so a drag
     * that starts inside the week grid and ends outside it cannot close the panel out from under the hand
     * painting it.
     */
    $effect(() => {
        if (!tripOpen) {
            return
        }
        const onDown = (e: PointerEvent): void => {
            if (
                tripEl
                && e.target instanceof Node
                && tripEl.contains(e.target)
            ) {
                return
            }
            tripOpen = null
            tripMsg = null
        }
        const onKey = (e: KeyboardEvent): void => {
            if (e.key === "Escape") {
                tripOpen = null
                tripMsg = null
            }
        }
        document.addEventListener("pointerdown", onDown)
        document.addEventListener("keydown", onKey)
        return () => {
            document.removeEventListener("pointerdown", onDown)
            document.removeEventListener("keydown", onKey)
        }
    })

    function openTrips(control: CompanyControl) {
        tripOpen = control.vehicleType ?? "CAR"
        tripMsg = null
    }

    /**
     * The week the panel drew, on its way to the engine as one change like any other: `tripConfig` rides on
     * POST /company, and the year is not run.
     */
    async function confirmTrips(payload: {
        matrix: boolean[][]
        weeklyTravelDistance_km: number
        dailyDistinction: boolean
        activeDays: string[]
    }) {
        if (!tripOpen) {
            return
        }
        const gc = gcId
        const vehicleType = tripOpen
        tripPosting = true
        tripMsg = null
        onedit?.(`${gc}:trips:${vehicleType}`)
        try {
            const res = await send(() =>
                client.applyCompanyTripConfigRequest(
                    dataset,
                    gc,
                    createTripConfigRequest({ vehicleType, ...payload }),
                ),
            )
            show(gc, res.company)
            tripMsg = tf("company.trip.applied", {
                n: res.appliedTripConfig?.vehiclesChanged ?? 0,
            })
        } catch (e: unknown) {
            tripMsg = e instanceof Error ? e.message : String(e)
        } finally {
            tripPosting = false
        }
    }

    async function resetTrips() {
        const gc = gcId
        tripPosting = true
        tripMsg = null
        onedit?.(`${gc}:trips`)
        try {
            const res = await send(() =>
                client.applyCompanyTripConfigRequest(
                    dataset,
                    gc,
                    createTripConfigRequest({ reset: true }),
                ),
            )
            show(gc, res.company)
            tripMsg = tf("company.trip.reset", {
                n: res.appliedTripConfig?.vehiclesChanged ?? 0,
            })
        } catch (e: unknown) {
            tripMsg = e instanceof Error ? e.message : String(e)
        } finally {
            tripPosting = false
        }
    }
</script>

{#snippet scenarioInfoBtn(opt: { value: number; label: string })}
    <!-- The ⓘ per scenario row, exactly as ControlPanel places it: inside the segment's own box, so it stays
       with the row it explains. -->
    <InfoPopover
        title={opt.label}
        info={{
            what:
                scenarioInfo(opt.value)
                ?? tf("controls.info.scenario", { name: opt.label }),
        }}
    />
{/snippet}

{#snippet chevron(open: boolean)}
    <!-- The one thing the first round of this design was missing: a mark that says the card folds. `>` when
       shut, `v` when open — the same two glyphs a <details> triangle draws, but turned by CSS so the change
       is a movement and not a swap. -->
    <span class="fold__chev" class:is-open={open} aria-hidden="true">
        <svg
            viewBox="0 0 24 24"
            width="13"
            height="13"
            fill="none"
            stroke="currentColor"
            stroke-width="2.4"
            stroke-linecap="round"
            stroke-linejoin="round"
        >
            <path d="m9 5 7 7-7 7" />
        </svg>
    </span>
{/snippet}

<!-- One foldable card header: chevron · name. The whole row is the button, so the hit target is the header
     and not a 13 px glyph, and `aria-expanded` carries the state for anyone not looking at it. The type icon
     that used to ride along here left with the stacks — those are TypeTabs now, and carry their own. -->
{#snippet foldHead(id: string, label: string)}
    <button
        type="button"
        class="fold__head"
        aria-expanded={isOpen(id)}
        data-testid="company-fold"
        data-card={id}
        onclick={() => toggleCard(id)}
    >
        {@render chevron(isOpen(id))}
        <span class="fold__name">{label}</span>
    </button>
{/snippet}

<div class="portal" data-testid="company-panel">
    <!-- ── De kop: alleen wie dit is ──────────────────────────────────────────────────────────────────────────
       Het origineel (en de eerste ontwerpronde) zette hier ook de capaciteitstabel, de aansluitingskeuze en
       de terugknop. Die zijn alle drie naar de kaart "Geselecteerde aansluiting" in de linkerkolom verhuisd:
       ze horen bij de aansluiting die je gekozen hebt, niet bij de titel van het scherm. Wat overblijft is
       een dunne balk — de smalle bovenbalk van variant Overlay, die Auke's voorkeur had. -->
    <header class="portal__top">
        <!-- LINKS, DRIE REGELS, RECHT OP DE PETROL. Geen witte kaart eromheen: de balk IS de kop.
         t_companyName = p_companyName = GC.p_ownerID (UI_company:1338). Voor de BAG-afgeleide bedrijven IS
         die eigenaar-id gelijk aan de aansluitings-id; die twee keer tonen is ruis, dus dan staat het adres
         boven. De twaalf enquête-bedrijven hebben wel een echte naam ("Demo bedrijf A") en tonen die. -->
        <div class="who">
            <p class="who__kicker">{t("company.title")}</p>
            <h2
                class="who__name"
                class:who__name--plain={!hasOwnName}
                data-testid="company-owner"
            >
                {hasOwnName ? doc?.owner : (doc?.address ?? gcId)}
            </h2>
            <!-- Op één regel leest "adres · adres · id" als een fout. Een aansluiting ZONDER eigen eigenaarsnaam
           draagt het adres al als naam hierboven, dus dan blijft hier alleen de id over. -->
            <p class="who__addr" data-testid="company-address">
                {#if hasOwnName}{doc?.address ?? "—"} · {gcId}{:else}{gcId}{/if}
            </p>
        </div>

        <!-- MIDDEN: doorrekenen — LETTERLIJK dezelfde module als op het hoofdscherm (components/calcbar/),
         alleen zonder zijn eigen dok: dit scherm heeft zijn eigen midden. Dus dezelfde vier standen
         (rust / te rekenen / bezig / gedaan ✓), dezelfde woorden uit `rc.calc.*`, dezelfde pil met het
         aantal erin — en dat aantal telt beide schermen bij elkaar op, want één druk rekent ze samen door.
         Hij verschijnt zodra er iets te rekenen is en gaat na de run vanzelf weer weg.
         Bron: gr_simulateYearToCalculateKPIs. -->
        <div class="portal__run">
            {#if simulateCtl?.served}
                <CalculateBar inline {busy} {staged} onrun={runYear} />
            {/if}
        </div>

        <!-- RECHTS: donker/licht en NL/EN, en dan de weg terug.
         Dit scherm ligt OVER de app-header heen — dat is wat het een scherm maakt — en nam die twee
         schakelaars daarmee van tafel: wie hier binnenkomt kon niet meer van thema of taal wisselen zonder
         eerst het portaal te verlaten. Het zijn dezelfde twee componenten als in de header, niet een kopie
         ervan, dus ze schakelen dezelfde stand en zien er hetzelfde uit. -->
        <div class="portal__tools">
            <ThemeToggle />
            <LanguageSwitch />
        </div>

        <!-- En dan de weg terug, helemaal aan het eind van de balk. -->
        <button
            type="button"
            onclick={onback}
            class="lux-btn lux-btn--secondary portal__back"
            data-testid="company-back"
        >
            <svg
                viewBox="0 0 24 24"
                width="13"
                height="13"
                fill="none"
                stroke="currentColor"
                stroke-width="2.5"
                stroke-linecap="round"
                stroke-linejoin="round"
                aria-hidden="true"
            >
                <path d="M19 12H5M12 19l-7-7 7-7" />
            </svg>
            {t("company.back")}
        </button>
    </header>

    {#if rejected}
        <!-- A refused change is told in the middle of the screen, with its reason, like a failed scenario save on
         the main screen. G5-B3: button_errorOK is the server's OK button; it is drawn even without it, since it
         is the only way out of the pop-up. -->
        <div class="portal__alert-scrim" role="presentation" use:portal>
            <div
                class="portal__alert"
                role="alertdialog"
                aria-modal="true"
                aria-labelledby="company-rejected-title"
                aria-describedby="company-rejected-text"
                data-testid="company-rejected"
            >
                <p class="portal__alert-title" id="company-rejected-title">
                    {t("company.rejected")}
                </p>
                <p class="portal__alert-text" id="company-rejected-text">
                    {rejected}
                </p>
                <div class="portal__alert-actions">
                    <button
                        type="button"
                        class="lux-btn lux-btn--sm lux-btn--primary"
                        data-testid="company-error-ok"
                        use:focusOnMount
                        onclick={() => (rejected = null)}
                    >
                        {okCtl ? labelOf(okCtl) : t("common.ok")}
                    </button>
                </div>
            </div>
        </div>
    {/if}

    <!-- ── Het scherm zelf: links de schuifstapels, rechts de twee resultatenpanelen ─────────────────────────── -->
    <div class="portal__body">
        {#if loading && !doc}
            <aside class="portal__rail lux-panel lux-scroll">
                <Skeleton h="1.1rem" w="45%" />
                <div class="mt-4 space-y-4">
                    {#each Array(6) as _, i (i)}<div class="space-y-2">
                            <Skeleton h="0.7rem" w="45%" /><Skeleton
                                h="0.5rem"
                                w="100%"
                                rounded="rounded-full"
                            />
                        </div>{/each}
                </div>
            </aside>
            <div class="portal__results">
                <div class="portal__col lux-panel p-4">
                    <Skeleton h="11rem" w="100%" />
                </div>
                <div class="portal__col lux-panel p-4">
                    <Skeleton h="11rem" w="100%" />
                </div>
            </div>
        {:else if err}
            <section class="portal__wide lux-panel p-4">
                <p class="text-sm text-danger-fg">{err}</p>
                <p class="mt-1 text-xs text-muted">
                    {t("company.loadErrorNote")}
                </p>
            </section>
        {:else if doc && doc.type !== "GCUtility"}
            <section class="portal__wide lux-panel p-4">
                <p class="text-sm text-text">{t("company.notACompany")}</p>
            </section>
        {:else if doc}
            <!-- ── LINKS: de gekozen aansluiting, het scenario, en de schuifstapels in de volgorde van het origineel ── -->
            <aside class="portal__rail lux-scroll">
                <!-- GESELECTEERDE AANSLUITING — de kaart die het portaal opent.
             Hier staat alles wat over DEZE aansluiting gaat en niet over een instelling ervan: welke
             aansluiting je bekijkt (cb_selectGC), de weg terug, en de tabel met de fysieke en de
             gecontracteerde grenzen waar de twee schuiven van de stapel "Aansluiting" tegenaan lopen.
             Alle drie stonden eerder in de blauwe bovenbalk; die is nu de titel en niets meer.

             cb_selectGC wordt ALTIJD getoond, ook met één optie: gemeten op 2026-07-25 heeft in het
             bedrijventerrein ELKE van de 221 bedrijfsaansluitingen precies één aansluiting per eigenaar, dus
             deze keuzelijst is wél bedraad maar wordt door deze dataset nooit verder gevuld. Verbergen zou
             dat gat onzichtbaar maken. -->
                <section
                    class="lux-panel fold"
                    data-testid="company-connection-card"
                >
                    {@render foldHead(
                        "connection",
                        t("company.module.connection"),
                    )}
                    {#if isOpen("connection")}
                        <div class="fold__body">
                            <!-- The card's own header already names this list, so a visible label under it would print
                   "Geselecteerde aansluiting" twice; the row stays as the select's accessible name. -->
                            <select
                                id="company-gc-select"
                                class="w-full rounded-md border border-border bg-surface px-3 py-2 text-sm text-text"
                                aria-label={t("company.selectConnection")}
                                data-testid="company-gc-select"
                                value={gcId}
                                onchange={(e) =>
                                    onpick?.(
                                        (e.currentTarget as HTMLSelectElement)
                                            .value,
                                    )}
                            >
                                {#each doc.ownedConnectionsArray as o (o.id)}
                                    <option value={o.id}>{o.label}</option>
                                {/each}
                            </select>

                            <div class="mt-3">
                                <CompanyCapacityTable {doc} />
                            </div>
                        </div>
                    {/if}
                </section>

                <!-- SCENARIO — dezelfde vorm als op het hoofdscherm (ControlPanel z1-radios): één keuze per regel,
             volle breedte, met de ⓘ van die regel ernaast in dezelfde doos. Het is dezelfde keuze, dus het
             is dezelfde knop. Wat het origineel hier heeft is een radiolijst; wat de app hier had was een
             strip van pillen. -->
                {#if scenarioCtl}
                    <section
                        class="lux-panel fold"
                        data-testid="company-scenario"
                    >
                        {@render foldHead(
                            "scenario",
                            t("company.selectScenario"),
                        )}
                        {#if isOpen("scenario")}
                            <div class="fold__body">
                                <SegmentedControl
                                    as="radio"
                                    layout="column"
                                    ariaLabel={labelOf(scenarioCtl)}
                                    testid="company-radio"
                                    value={values[scenarioCtl.id]
                                        ?? scenarioCtl.value
                                        ?? 0}
                                    disabled={busy}
                                    onselect={(v) =>
                                        onControlCommit(scenarioCtl.id, v)}
                                    options={scenarioCtl.optionsArray.map(
                                        (o, i) => ({
                                            value: i,
                                            label: o,
                                            disabled:
                                                scenarioCtl.disabledOptionsArray.includes(
                                                    i,
                                                ),
                                            testid: "company-radio-option",
                                        }),
                                    )}
                                    after={scenarioInfoBtn}
                                />
                                {#if scenarioCtl.scenarioTracked === false}
                                    <p class="mt-1 text-xs text-faint">
                                        {t("company.customScenarioNote")}
                                    </p>
                                {/if}
                            </div>
                        {/if}
                    </section>
                {/if}

                <!-- ELEKTRICITEIT · WARMTE · TRANSPORT · AANSLUITING — de vier typeknoppen van het hoofdscherm, met
             daaronder de tabpagina in de kleur van het gekozen type. Letterlijk dezelfde componenten
             (TypeTabs/TypeCard), dus letterlijk dezelfde knoppen: waar hier vier inklapbare kaarten onder
             elkaar stonden, kies je nu één onderwerp, precies zoals links op het hoofdscherm. De inhoud van
             elke pagina is onveranderd — alleen de manier waarop je hem opent. -->
                {#if activeStackDef}
                    {@const st = activeStackDef}
                    {@const rows = pick(st.ids)}
                    <div class="types">
                        <TypeTabs
                            tabs={stackTabs}
                            active={activeStack}
                            ariaLabel={t("controls.typeAria")}
                            idPrefix="company-type"
                            controls="company-stack-panel"
                            testid="company-types"
                            onpick={(id) => (activeStack = id)}
                        />
                        <TypeCard
                            id="company-stack-panel"
                            labelledBy={`company-type-${st.id}`}
                            type={st.icon}
                            page={st.id}
                            title={t(st.labelKey)}
                            testid="company-stack"
                            tight
                            {busy}
                        >
                            <div class="space-y-4">
                                {#each rows as c (c.id)}
                                    <CompanyControlRow
                                        control={c}
                                        label={labelOf(c)}
                                        infoText={infoOf(c)}
                                        value={values[c.id] ?? c.value ?? 0}
                                        disabled={busy}
                                        oninput={onControlInput}
                                        oncommit={onControlCommit}
                                    />
                                {/each}
                            </div>

                            {#each st.vehicles ?? [] as v (v.type)}
                                {@const vrows = pick(v.ids)}
                                {@const openCtl = tripOpenCtls.find(
                                    (c) => c.vehicleType === v.type,
                                )}
                                {#if vrows.length}
                                    <div
                                        class="veh"
                                        data-testid="company-vehicle-block"
                                        data-vehicle={v.type}
                                    >
                                        <div class="veh__head">
                                            <h4 class="veh__title">
                                                {t(v.labelKey)}
                                            </h4>
                                            {#if openCtl}
                                                <button
                                                    type="button"
                                                    class="lux-btn lux-btn--sm {tripOpen
                                                    === v.type
                                                        ? 'lux-btn--primary'
                                                        : 'lux-btn--secondary'}"
                                                    data-testid="company-trip-open"
                                                    data-vehicle={v.type}
                                                    disabled={(openCtl.vehicleCount
                                                        ?? 0) === 0}
                                                    title={(openCtl.vehicleCount
                                                        ?? 0) === 0
                                                        ? t(
                                                              "company.trip.noVehicles",
                                                          )
                                                        : labelOf(openCtl)}
                                                    onclick={() =>
                                                        openTrips(openCtl)}
                                                >
                                                    {tf(
                                                        "company.trip.configure",
                                                        {
                                                            n:
                                                                openCtl.vehicleCount
                                                                ?? 0,
                                                        },
                                                    )}{#if openCtl.stored}
                                                        ·{/if}
                                                </button>
                                            {/if}
                                        </div>
                                        <div class="mt-2 space-y-3">
                                            {#each vrows as c (c.id)}
                                                <CompanyControlRow
                                                    control={c}
                                                    label={shortLabel(
                                                        labelOf(c),
                                                    )}
                                                    infoText={infoOf(c)}
                                                    value={values[c.id]
                                                        ?? c.value
                                                        ?? 0}
                                                    disabled={busy}
                                                    oninput={onControlInput}
                                                    oncommit={onControlCommit}
                                                />
                                            {/each}
                                        </div>
                                    </div>
                                {/if}
                            {/each}
                        </TypeCard>
                    </div>
                {/if}

                <!-- TARIEVEN — the prices this company pays for its energy. Folded at the start: the four types
             above are what the screen opens on. -->
                {#if tariffRows.length}
                    <section
                        class="lux-panel fold"
                        data-testid="company-tariffs"
                    >
                        {@render foldHead("tariffs", t("company.tariffs"))}
                        {#if isOpen("tariffs")}
                            <div class="fold__body">
                                <div class="space-y-4">
                                    {#each tariffRows as c (c.id)}
                                        <CompanyControlRow
                                            control={c}
                                            label={labelOf(c)}
                                            infoText={infoOf(c)}
                                            value={values[c.id] ?? c.value ?? 0}
                                            disabled={busy}
                                            oninput={onControlInput}
                                            oncommit={onPriceCommit}
                                        />
                                    {/each}
                                </div>
                            </div>
                        {/if}
                    </section>
                {/if}
            </aside>

            <!-- DE RIJTIJDEN-CONFIGURATOR, NAAST DE RAIL. Het 7x24-weekrooster IS het besturingselement: elk
           vakje is een uur, en je verft een reeks door met ingedrukte muisknop over de vakjes te slepen.
           Hij stond ONDER de Transport-stapel, waar hij de halve kolom wegduwde en zelf onder de vouw viel;
           hij hoort naast de knop die hem opent, over het bord heen — zoals het origineel hem ook los van
           de schuiven zet. Het paneel tekent zichzelf; dit bestand zegt alleen waar het hangt. -->
            {#if tripOpen}
                <div class="tripwrap" bind:this={tripEl}>
                    <TripConfigDialog
                        vehicleType={tripOpen}
                        stored={tripOpenCtls.find(
                            (c) => c.vehicleType === tripOpen,
                        )?.stored}
                        resetAvailable={!!(
                            tripResetCtl?.served && tripResetCtl.value
                        )}
                        resetLabel={tripResetCtl ? labelOf(tripResetCtl) : ""}
                        working={busy || tripPosting}
                        message={tripMsg}
                        onconfirm={confirmTrips}
                        onreset={resetTrips}
                        onclose={() => {
                            tripOpen = null
                            tripMsg = null
                        }}
                    />
                </div>
            {/if}

            <!-- ── RECHTS: HET GRAFIEKBORD ────────────────────────────────────────────────────────────────────────
           Waar het origineel twee vaste resultatenpanelen had, staat nu een bord: net zoveel grafieken als je
           wilt, waar je ze wilt, elk met eigen grafiek, drager en periode. Twee kaarten naast elkaar ZIJN die
           twee panelen — het plafond is weg, en de tweede is niet langer een lege plek met een zin erin.

           De grafieken zelf komen uit `results`: dat is de ResultsData van DEZE aansluiting, die App al leest
           zodra je er een aanklikt (`resultsRequest`), dus het bord haalt niets extra's op. Zolang die er niet
           is (de eerste lezing is nog onderweg) blijft het bord weg in plaats van
           een leeg raster te tekenen. -->
            {#if results}
                <ChartBoard data={results} {busy} {chartSelection} />
            {:else}
                <div class="portal__col lux-panel p-4">
                    <Skeleton h="11rem" w="100%" />
                </div>
            {/if}
        {/if}
    </div>
</div>

<style>
    /* ── THE PORTAL IS A SCREEN ────────────────────────────────────────────────────────────────────────────────
     In the original the bedrijvenportaal takes the whole window: left rail of sliders, and TWO result panels
     next to each other. Neither fits in the 440 px right rail this component used to live in, so from `lg` up
     it lifts out of that rail and covers the working canvas — starting at --lux-header-offset, so the app
     header AND the top strip (with its clock) stay visible above it, and closing again through the same
     "Terug naar hoofdscherm" button the original has.

     This is CSS only: App.svelte still renders <CompanyPanel> in the right rail and still owns when it exists
     (`rightView === 'company'`), so nothing about the click chain moved. Below `lg` the fixed layer is off and
     everything stacks in document order, exactly like the rest of the app.

     THE PETROL IS NOW ONLY THE TOP BAR. It used to be the whole canvas (the original's own portal
     background, --lux-canvas-petrol measured from chrome_UEpn2RBwXJ.png), which made the screen one big
     slab of colour behind cards that carry the actual content — and it put every word that is not on a
     card onto a background where only --lux-canvas-petrol-ink is AA. The screen now stands on the app's
     own page background (--lux-bg: near-white in the light theme, near-black in the dark one) and the
     petrol is the bar across the top, where the connection's name is. Two things follow from that:
     the cards read as cards again, and the board's own grey lines (the hint, the chart count) sit on
     the background those muted tokens were measured against. */
    .portal {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-3);
        min-height: 0;
    }
    @media (min-width: 1024px) {
        /* THE WHOLE WINDOW, app header included. The portal used to start at --lux-header-offset and leave the
       header showing above it, which made it read as a panel inside the app; it is a screen of its own and
       now says so. `--lux-z-drawer` (60) is above the header's own z-30. The way back is the button at the
       right of its top bar — the same one the original has, and the only way out. */
        .portal {
            position: fixed;
            inset: 0;
            z-index: var(--lux-z-drawer);
            padding: var(--lux-space-3);
            background: var(--lux-bg);
            overflow: hidden;
        }
    }

    /* DE BOVENBALK IS DE PETROL. Hij DRAAGT die kleur nu zelf, in plaats van erop te liggen: drie regels
     links, doorrekenen in het midden, de weg terug rechts, op een balk die van rand tot rand loopt.
     --lux-canvas-petrol-ink is de enige kleur die AA haalt op deze petrol (7.58:1) — muted en faint niet —
     dus alle drie de regels dragen die ene inkt en verschillen in grootte en gewicht, niet in kleur. */
    .portal__top {
        display: flex;
        align-items: center;
        gap: var(--lux-space-3);
        flex: none;
        padding: var(--lux-space-1_5) var(--lux-space-2) var(--lux-space-3);
        background: var(--lux-canvas-petrol);
        /* --lux-text, not --lux-canvas-petrol-ink: the ink token is deliberately NOT flipped for the dark
       theme (lux-tokens.css says so at the dark petrol) and would be near-invisible on it. --lux-text is
       the right answer in both — 7.58:1 on the light petrol, 12.86:1 on the dark one. The three lines
       differ in size and weight, never in colour, because muted and faint do not clear AA on the light
       petrol at all. */
        color: var(--lux-text);
    }
    /* Van rand tot rand: het scherm heeft --lux-space-3 padding, dus de balk trekt die er weer af en telt
     hem bij zijn eigen padding op. Zonder dit is de balk een blok met een witte rand eromheen — een kaart,
     geen balk. Alleen vanaf `lg`, want daaronder heeft het scherm die padding niet. */
    @media (min-width: 1024px) {
        .portal__top {
            margin: calc(-1 * var(--lux-space-3)) calc(-1 * var(--lux-space-3))
                0;
            padding: calc(var(--lux-space-1_5) + var(--lux-space-3))
                calc(var(--lux-space-2) + var(--lux-space-3)) var(--lux-space-3);
        }
    }
    .who {
        min-width: 0;
        flex: 0 1 auto;
    }
    .portal__run {
        flex: 1 1 auto;
        display: flex;
        justify-content: center;
        min-width: 0;
    }
    .portal__back {
        flex: none;
    }
    .portal__tools {
        display: flex;
        align-items: center;
        gap: var(--lux-space-2);
        flex: none;
    }

    .who__kicker {
        font-size: var(--lux-text-xs);
        font-weight: 700;
        letter-spacing: 0.14em;
        text-transform: uppercase;
    }
    /* The blocky display face is the original's own heading font for the company name (HolonBLOCK2CAPS is a
     caps-only face, hence the uppercase). A connection WITHOUT a real owner name shows its address here, and
     an address full of lowercase and digits reads badly in a caps face — so that case uses the body font. */
    .who__name {
        margin: 0;
        font-family: var(--lux-font-display);
        font-size: var(--lux-text-xl);
        line-height: 1.15;
        text-transform: uppercase;
        word-break: break-word;
    }
    .who__name--plain {
        font-family: var(--lux-font-heading);
        font-size: var(--lux-text-base);
        font-weight: 600;
        text-transform: none;
    }
    .who__addr {
        font-size: var(--lux-text-xs);
        word-break: break-word;
    }

    /* ── EEN INKLAPBARE KAART ───────────────────────────────────────────────────────────────────────────────
     Kop = knop. De hele regel is het doel, niet het chevron van 13 px, en `aria-expanded` draagt de stand
     voor wie het scherm niet ziet. Het chevron draait van > naar v; dat is een beweging en geen wissel, dus
     hij leest ook als je hem niet aan ziet komen. */
    /* `flex: none` is load-bearing, not tidiness. The rail is a flex COLUMN, and a flex item with
     `overflow: hidden` loses its automatic minimum size — so in an overflowing rail these cards would
     shrink to their borders while the two that have no `overflow` keep their height. The overflow is what
     clips the header's hover fill at the rounded corners, so the answer is to refuse the shrink. */
    .fold {
        padding: 0;
        overflow: hidden;
        flex: none;
    }
    .fold__head {
        display: flex;
        align-items: center;
        gap: var(--lux-space-2);
        width: 100%;
        padding: var(--lux-space-2) var(--lux-space-3);
        background: none;
        border: 0;
        text-align: left;
        cursor: pointer;
        color: inherit;
    }
    .fold__head:hover {
        background: var(--lux-surface-2);
    }
    .fold__head:focus-visible {
        outline: 2px solid var(--lux-focus);
        outline-offset: -3px;
    }
    .fold__chev {
        display: inline-flex;
        flex: none;
        color: var(--lux-text-muted);
        transition: transform var(--lux-transition);
    }
    .fold__chev.is-open {
        transform: rotate(90deg);
    }
    .fold__name {
        min-width: 0;
        font-family: var(--lux-font-display);
        font-size: var(--lux-text-lg);
        line-height: 1.1;
        text-transform: uppercase;
        color: var(--lux-text);
    }
    .fold__body {
        padding: 0 var(--lux-space-3) var(--lux-space-3);
    }

    /* De vier typeknoppen plus hun tabpagina zijn samen één blok in de rail. `flex: none` om dezelfde reden
     als bij `.fold`: de rail is een flexkolom die kan overlopen, en een item dat mag krimpen wordt in een
     volle rail platgedrukt in plaats van weggescrold. */
    .types {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-3);
        flex: none;
    }

    /* Het scherm: links de rail, rechts de twee panelen. Onder lg stapelt alles. */
    .portal__body {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-3);
        min-height: 0;
    }
    .portal__results {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-3);
        min-height: 0;
    }
    .portal__rail {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-3);
        min-height: 0;
    }
    .portal__col {
        display: flex;
        flex-direction: column;
        min-height: 0;
    }
    .portal__wide {
        padding: var(--lux-space-4);
    }

    /* DE RIJTIJDEN-CONFIGURATOR. Hij hangt naast de rail, over het bord heen: de knop die hem opent staat in
     de Transport-stapel links, dus daar moet hij ook opengaan. Onder `lg` is er geen rail om naast te
     hangen en valt hij terug in de kolom, waar alles stapelt. */
    @media (min-width: 1024px) {
        .tripwrap {
            position: absolute;
            left: calc(var(--lux-rail-left-w) + var(--lux-space-3));
            top: 0;
            z-index: 2;
            width: min(
                560px,
                calc(100% - var(--lux-rail-left-w) - var(--lux-space-4))
            );
            max-height: 100%;
            display: flex;
            filter: drop-shadow(0 8px 24px rgb(0 0 0 / 0.35));
        }
    }

    @media (min-width: 1024px) {
        .portal__body {
            position: relative;
            display: grid;
            grid-template-columns: var(--lux-rail-left-w) minmax(0, 1fr);
            gap: var(--lux-space-3);
            flex: 1 1 auto;
        }
        .portal__rail {
            overflow-y: auto;
            padding-right: var(--lux-space-1);
        }
        .portal__results {
            display: grid;
            grid-template-columns: 1fr 1fr;
            gap: var(--lux-space-3);
        }
        .portal__wide {
            grid-column: 1 / -1;
        }
    }

    /* Auto's / Busjes / Trucks: een blok binnen de Transport-stapel, met zijn eigen rijtijden-knop. */
    .veh {
        margin-top: var(--lux-space-4);
        padding-top: var(--lux-space-2);
        border-top: 1px solid var(--lux-border);
    }
    .veh__head {
        display: flex;
        flex-wrap: wrap;
        align-items: center;
        justify-content: space-between;
        gap: var(--lux-space-2);
    }
    .veh__title {
        font-family: var(--lux-font-display);
        font-size: var(--lux-text-base);
        text-transform: uppercase;
        line-height: 1.1;
    }

    /* The pop-up for a refused change: the same warning card as a failed scenario save on the main screen. */
    .portal__alert-scrim {
        position: fixed;
        inset: 0;
        z-index: var(--lux-z-drawer);
        display: grid;
        place-items: center;
        padding: var(--lux-space-4);
        background: color-mix(in srgb, var(--lux-bg) 45%, transparent);
    }
    .portal__alert {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-2);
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
    .portal__alert-title {
        margin: 0;
        font-size: var(--lux-text-sm);
        font-weight: 700;
        line-height: 1.4;
        color: var(--lux-warning-dialog-fg);
    }
    .portal__alert-text {
        margin: 0;
        font-size: var(--lux-text-sm);
        line-height: 1.4;
        color: var(--lux-warning-dialog-fg);
    }
    .portal__alert-actions {
        display: flex;
        justify-content: flex-end;
        margin-top: var(--lux-space-1);
    }
</style>
