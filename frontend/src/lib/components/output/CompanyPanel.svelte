<script lang="ts">
    // Single-connection screen (GET/POST /company → CompanyCatalog). Per-connection results reuse the same
    // GET /scope chart builders and thresholds as the map-click detail panel — no second implementation.
    //
    // Registry-driven and honest: the server returns every control the original screen has. One it can serve
    // renders live; one it can't renders disabled with its reason, never hidden, so a coverage gap stays visible.
    //
    // Layout mirrors the original's own full-screen portal (not a side panel): capacity table, name/address and
    // a back button on top; scenario and slider stacks (heat, electricity, transport) on the left; two result
    // panels side by side on the right for comparison. Anything the server serves that isn't in a named stack
    // still renders, under "Other controls" — an unnamed control must never silently disappear.
    //
    // No simulation clock: this app computes a whole year in one request, so there's no run-in-progress to show.
    import KpiCard from './KpiCard.svelte'
    import ChartPanel from './ChartPanel.svelte'
    import Skeleton from '../common/Skeleton.svelte'
    import NotBuiltYet from '../common/NotBuiltYet.svelte'
    import CompanyResultTabs from './CompanyResultTabs.svelte'
    import SegmentedControl from '../common/SegmentedControl.svelte'
    import CapexConfigModal from '../input/CapexConfigModal.svelte'
    import StackIcon from './StackIcon.svelte'
    import CompanyCapacityTable from './CompanyCapacityTable.svelte'
    import CompanyControlRow from './CompanyControlRow.svelte'
    import CompanyBlockedControls from './CompanyBlockedControls.svelte'
    import TripConfigDialog from './TripConfigDialog.svelte'
    import {defaultIncludedAssets, filterCapexOpex, servedAssetKeys} from '../../capexAssets'
    import {getCompany, getScope, postCompany} from '../../api.js'
    import {type LabelKey, modeName, t, tf} from '../../i18n/labels'
    import {
        assetName,
        capexOpexKpis,
        connectionCostsOption,
        type CostsData,
        ecName,
        energyCostsOption,
        energyCostsTotals,
        type NetLoadData,
        type NetLoadMode,
        netLoadOption,
        type SankeyData,
        sankeyOption,
        totalCostsOption,
        weekOption,
        type WeekSlice,
    } from '../../charts.js'
    import {fmt1, fmtEur, fmtMWh} from '../../format.js'
    import {allControls, type CompanyControl, type CompanyDoc} from '../../company'
    import type {ResultsMode} from '../../results'

    let {dataset, gcId, payload, busy = false, onback, onpick, onresults}: {
        dataset: string
        gcId: string
        /** the bulk results payload — used only as a re-fetch trigger (its identity changes per recompute) */
        payload: unknown
        busy?: boolean
        onback: () => void
        /** switch to another connection under the same owner */
        onpick?: (id: string) => void
        /** hand a fresh whole-model payload back up after a company edit recomputed the year */
        onresults?: (results: unknown) => void
    } = $props()

    interface GcKpis {
        produced_MWh?: number | null;
        consumed_MWh?: number | null
        import_MWh?: number | null;
        export_MWh?: number | null
        peakDelivery_kW?: number | null;
        peakFeedin_kW?: number | null
        selfConsumed_MWh?: number | null;
        curtailed_MWh?: number | null
    }

    interface GcDetail {
        id: string;
        active?: boolean;
        type?: string | null
        kpis?: GcKpis | null;
        sankey?: SankeyData | null
        summerWeek?: WeekSlice | null;
        winterWeek?: WeekSlice | null;
        netLoad?: NetLoadData | null
        /** Per-connection cost block (energy + capexOpex + connection + total); feeds the Financial tab. */
        costs?: CostsData | null
    }

    let doc = $state<CompanyDoc | null>(null)
    let detail = $state<GcDetail | null>(null)
    let loadError = $state<string | null>(null)
    let rejected = $state<string | null>(null)   // the engine refused a value (e.g. contract > physical)
    let loading = $state(false)
    let posting = $state(false)
    let showSources = $state(false)
    /** control id -> knob position while the user drags (the server is the truth after each POST) */
    let values = $state<Record<string, number>>({})
    let requestSeq = 0

    const live = $derived<readonly CompanyControl[]>(allControls(doc).filter((control) => control.served))
    const blocked = $derived<readonly CompanyControl[]>(allControls(doc).filter((control) => !control.served))
    // Only the controls rendered as generic input rows; live buttons/composites (back, simulate-year, error-OK)
    // are drawn as their own affordances below. Anything the server marks served must render somewhere — a
    // served-but-unrendered control would look wired up while doing nothing.
    const INPUT_KINDS = new Set(['slider', 'checkbox', 'radio'])
    const liveInputs = $derived<readonly CompanyControl[]>(live.filter((control) => INPUT_KINDS.has(control.kind)))
    const byId = $derived.by(() => {
        const map = new Map<string, CompanyControl>()
        for (const control of liveInputs) map.set(control.id, control)
        return map
    })

    /** One control by its source id — used only by the screen's own affordances (buttons, the dialog). */
    function findControl(id: string): CompanyControl | undefined {
        return allControls(doc).find((control) => control.id === id)
    }

    const simulateControl = $derived(findControl('gr_simulateYearToCalculateKPIs'))
    const okControl = $derived(findControl('button_errorOK'))
    const pausedControl = $derived(findControl('gr_GCisPausedScreenText'))
    const tripOpenControls = $derived(allControls(doc)
        .filter((control) => control.id.startsWith('button_openVehicleTripsConfigurationMenu_') && control.served))
    const tripResetControl = $derived(findControl('button_configureVehicleTrips_reset'))

    // Rail order mirrors the original screen's three stacks (heat, electricity, transport with its vehicle
    // sub-blocks), not the server's own group order — the original's electricity stack spans two server groups
    // ("electricity" and "grid"), so the order has to be pinned by control id. Ids not listed here still render,
    // in restControls below.
    interface VehicleBlock {
        readonly labelKey: LabelKey;
        readonly type: string;
        readonly ids: readonly string[]
    }

    interface RailStack {
        readonly id: string
        readonly labelKey: LabelKey
        readonly icon: 'flame' | 'bolt' | 'car'
        readonly ids: readonly string[]
        readonly vehicles?: readonly VehicleBlock[]
    }

    const STACKS: readonly RailStack[] = [
        {
            id: 'warmte', labelKey: 'company.stack.heat', icon: 'flame',
            ids: ['sl_heatDemandCompanyReduction', 'rb_heatingTypePrivateUI'],
        },
        {
            id: 'elektriciteit', labelKey: 'company.stack.electricity', icon: 'bolt',
            ids: ['sl_electricityDemandCompanyReduction', 'sl_GCCapacityCompany', 'sl_GCCapacityCompany_Feedin',
                'sl_batteryCompany', 'sl_rooftopPVCompany', 'cb_curtailmentCompany'],
        },
        {
            id: 'transport', labelKey: 'company.stack.transport', icon: 'car',
            ids: ['sl_mobilityDemandCompanyReduction', 'cb_smartChargingCompany'],
            vehicles: [
                {
                    labelKey: 'company.vehicles.cars', type: 'CAR',
                    ids: ['sl_electricCarsCompany', 'sl_hydrogenCarsCompany', 'sl_petroleumFuelCarsCompany'],
                },
                {
                    labelKey: 'company.vehicles.vans', type: 'VAN',
                    ids: ['sl_electricVansCompany', 'sl_hydrogenVansCompany', 'sl_petroleumFuelVansCompany'],
                },
                {
                    labelKey: 'company.vehicles.trucks', type: 'TRUCK',
                    ids: ['sl_electricTrucksCompany', 'sl_hydrogenTrucksCompany', 'sl_petroleumFuelTrucksCompany'],
                },
            ],
        },
    ]
    const SCENARIO_ID = 'rb_scenariosPrivateUI'
    const RAIL_IDS = new Set<string>([SCENARIO_ID, ...STACKS.flatMap((stack) =>
        [...stack.ids, ...(stack.vehicles ?? []).flatMap((vehicle) => vehicle.ids)])])

    /** The served controls of one id list, in the list's order; ids the server did not send are skipped. */
    function pick(ids: readonly string[]): CompanyControl[] {
        const out: CompanyControl[] = []
        for (const id of ids) {
            const control = byId.get(id)
            if (control) out.push(control)
        }
        return out
    }

    const scenarioControl = $derived(byId.get(SCENARIO_ID))
    /** Everything the order above does not name — rendered at the bottom so nothing can silently vanish. */
    const restControls = $derived(liveInputs.filter((control) => !RAIL_IDS.has(control.id)))

    /** "Auto's — Elektrisch" inside a block already titled "Auto's" reads as just "Elektrisch". */
    function shortLabel(label: string): string {
        const dashIndex = label.indexOf('\u2014')
        return dashIndex >= 0 ? label.slice(dashIndex + 1).trim() : label
    }

    const hasOwnName = $derived(doc != null && doc.owner != null && doc.owner !== gcId)

    function syncValues(companyDoc: CompanyDoc | null) {
        const next: Record<string, number> = {}
        for (const control of allControls(companyDoc)) if (control.served && typeof control.value === 'number') next[control.id] = control.value
        values = next
    }

    $effect(() => {
        const capturedDataset = dataset
        const capturedGcId = gcId
        void payload // re-read after every recompute: the catalogue's values and the /scope accumulators moved
        doc = null
        detail = null
        loadError = null
        rejected = null
        if (!capturedDataset || !capturedGcId) return
        const myRequestSeq = ++requestSeq
        loading = true
        Promise.all([getCompany(capturedDataset, capturedGcId), getScope(capturedDataset, 'gc', capturedGcId)])
            .then(([companyDoc, scopeDetail]: [CompanyDoc, GcDetail]) => {
                if (myRequestSeq !== requestSeq) return
                doc = companyDoc
                detail = scopeDetail
                syncValues(companyDoc)
            })
            .catch((error: unknown) => {
                if (myRequestSeq === requestSeq) loadError = error instanceof Error ? error.message : String(error)
            })
            .finally(() => {
                if (myRequestSeq === requestSeq) loading = false
            })
    })

    // Debounced POST: absolute setters make resending idempotent, so several drags collapse into one run.
    let pending: Record<string, number> = {}
    let timer: ReturnType<typeof setTimeout> | null = null

    function onControlInput(id: string, value: number) {
        values = {...values, [id]: value}
        pending = {...pending, [id]: value}
        if (timer) clearTimeout(timer)
        timer = setTimeout(flush, 260)
    }

    async function flush() {
        const batch = pending
        pending = {}
        if (!Object.keys(batch).length) return
        posting = true
        rejected = null
        try {
            const response = await postCompany(dataset, gcId, batch)
            // The response IS the fresh whole-model payload plus the re-read company block, so one round trip
            // updates this panel and the area panels together.
            const updatedDoc = (response as { company?: CompanyDoc }).company
            if (updatedDoc) {
                doc = updatedDoc
                syncValues(updatedDoc)
            }
            onresults?.(response)
            detail = await getScope(dataset, 'gc', gcId)
        } catch (error: unknown) {
            // A 400 here is the server refusing an impossible value (all-or-nothing, nothing was applied).
            rejected = error instanceof Error ? error.message : String(error)
            try {
                const fallbackDoc = await getCompany(dataset, gcId)
                doc = fallbackDoc
                syncValues(fallbackDoc)
            } catch { /* keep what we have */
            }
        } finally {
            posting = false
        }
    }

    /** Recompute this connection's year and re-read everything. */
    async function simulateYear() {
        posting = true
        rejected = null
        try {
            const response = await postCompany(dataset, gcId, {})
            const updatedDoc = (response as { company?: CompanyDoc }).company
            if (updatedDoc) {
                doc = updatedDoc
                syncValues(updatedDoc)
            }
            onresults?.(response)
            detail = await getScope(dataset, 'gc', gcId)
        } catch (error: unknown) {
            rejected = error instanceof Error ? error.message : String(error)
        } finally {
            posting = false
        }
    }

    // Trip configurator (TripConfigDialog): a 7x24 hour grid plus a weekly distance, posted via
    // /company's tripConfig key. This just tracks which vehicle class is open and runs the POSTs;
    // the grid editing state lives in the dialog itself.
    let tripOpen = $state<string | null>(null)          // the vehicle class whose dialog is open
    let tripMsg = $state<string | null>(null)

    function openTrips(control: CompanyControl) {
        tripOpen = control.vehicleType ?? 'CAR'
        tripMsg = null
    }

    interface TripConfirmPayload {
        matrix: boolean[][]
        weeklyTravelDistance_km: number
        dailyDistinction: boolean
        activeDays: string[]
    }

    async function confirmTrips(payload: TripConfirmPayload) {
        if (!tripOpen) return
        posting = true
        tripMsg = null
        try {
            const response = await postCompany(dataset, gcId, {}, {vehicleType: tripOpen, ...payload})
            const applied = (response as { appliedTripConfig?: { vehiclesChanged?: number } }).appliedTripConfig
            const updatedDoc = (response as { company?: CompanyDoc }).company
            if (updatedDoc) {
                doc = updatedDoc
                syncValues(updatedDoc)
            }
            onresults?.(response)
            detail = await getScope(dataset, 'gc', gcId)
            tripMsg = tf('company.trip.applied', {n: applied?.vehiclesChanged ?? 0})
        } catch (error: unknown) {
            tripMsg = error instanceof Error ? error.message : String(error)
        } finally {
            posting = false
        }
    }

    async function resetTrips() {
        posting = true
        tripMsg = null
        try {
            const response = await postCompany(dataset, gcId, {}, {reset: true})
            const applied = (response as { appliedTripConfig?: { vehiclesChanged?: number } }).appliedTripConfig
            const updatedDoc = (response as { company?: CompanyDoc }).company
            if (updatedDoc) {
                doc = updatedDoc
                syncValues(updatedDoc)
            }
            onresults?.(response)
            detail = await getScope(dataset, 'gc', gcId)
            tripMsg = tf('company.trip.reset', {n: applied?.vehiclesChanged ?? 0})
            // tripOpenControls (derived from doc) now carries the reset `stored` blob; TripConfigDialog re-seeds
            // its grid from that prop automatically, no manual re-open needed.
        } catch (error: unknown) {
            tripMsg = error instanceof Error ? error.message : String(error)
        } finally {
            posting = false
        }
    }

    const NET_MODES = $derived<ReadonlyArray<{ id: NetLoadMode; label: string }>>([
        {id: 'jaar', label: t('common.year')},
        {id: 'seizoen', label: t('scope.net.season')},
        {id: 'dagnacht', label: t('scope.net.dayNight')},
        {id: 'week', label: t('common.week')},
    ])
    let netMode = $state<NetLoadMode>('jaar')
    const hasFlows = $derived<boolean>(
        !!detail?.sankey && Object.values(detail.sankey).some((value) => typeof value === 'number' && value > 0.001))
    const working = $derived(busy || posting)

    // Top-level modes (Energy/Financial/Sustainability) come from the shared results registry via
    // CompanyResultTabs; the sub-pill lists are this screen's own, distinct from the area screen's chart slots.
    const SUBS: Readonly<Record<ResultsMode, readonly { id: string; labelKey: LabelKey }[]>> = {
        energy: [
            {id: 'profielen', labelKey: 'results.chart.profielen'},
            {id: 'totalen', labelKey: 'results.chart.aansluitingen'},
            {id: 'netbelasting', labelKey: 'results.chart.netbelasting'},
            {id: 'stromen', labelKey: 'results.chart.sankey'},
        ],
        economic: [
            {id: 'energiekosten', labelKey: 'results.chart.energyCosts'},
            {id: 'aansluiting', labelKey: 'results.chart.connectionCosts'},
            {id: 'capex', labelKey: 'results.chart.capexOpex'},
            {id: 'totaal', labelKey: 'results.chart.totalCosts'},
        ],
        sustainability: [
            {id: 'co2', labelKey: 'results.chart.co2'},
        ],
    }
    let mode = $state<ResultsMode>('energy')
    let sub = $state<string>('profielen')

    function pickMode(nextMode: ResultsMode) {
        mode = nextMode
        sub = SUBS[nextMode][0].id
    }

    /** What the (not yet built) compare panel shows on its inert tab set — the mode the original opens on. */
    const COMPARE_MODE: ResultsMode = 'energy'
    const COMPARE_SUB = 'profielen'

    // All four Financial sub-pills read the same per-connection cost block as the map-click panel (/scope.costs)
    // with the same chart builders — no second cost implementation, and no invented zeros when a dataset has
    // no tariffs.
    const costs = $derived<CostsData | null>(detail?.costs ?? null)
    const tariffs = $derived(costs?.tariffsAvailable === true)
    const ecCarriers = $derived((costs?.energy?.carriers ?? [])
        .map((carrierEntry) => carrierEntry.carrier ?? '').filter((carrierName): carrierName is string => !!carrierName))
    let ecPick = $state<string>('ELECTRICITY')   // the original opens on Elektriciteit
    const ecSel = $derived(ecPick === 'Totaal' || ecCarriers.includes(ecPick) ? ecPick : 'Totaal')
    const ecTotals = $derived(energyCostsTotals(costs?.energy, ecSel))
    // capexIncluded is the config dialog's tick state (all assets on by default); assets is served ∩ ticked, so
    // un-ticking one removes it from the dropdown (falling back to "Total"); capexFiltered is the engine's cost
    // block minus the un-ticked entries, fed into capexOpexKpis unchanged.
    let capexIncluded = $state<string[]>(defaultIncludedAssets())
    const capexServed = $derived(servedAssetKeys(costs?.capexOpex?.assets))
    const assets = $derived((costs?.capexOpex?.assets ?? [])
        .filter((asset) => (asset.count ?? 0) > 0 && capexIncluded.includes(asset.asset ?? '')))
    let assetPick = $state<string>('Totaal')     // the original opens on "Geselecteerde asset: Totaal"
    const assetSel = $derived(assetPick === 'Totaal' || assets.some((asset) => asset.asset === assetPick) ? assetPick : 'Totaal')
    const capexFiltered = $derived(filterCapexOpex(costs?.capexOpex, capexIncluded))
    const capex = $derived(capexOpexKpis(capexFiltered, assetSel))
    /** The monthly connection-cost bars only mean something over a full simulated year (same guard as ScopePanel). */
    const fullYear = $derived.by(() => {
        const timeParameters = (payload as { timeParameters?: { steps?: number; timeStep_h?: number } } | null)?.timeParameters
        return (timeParameters?.steps ?? 0) * (timeParameters?.timeStep_h ?? 0) >= 8760
    })

    // Features the original has that this app doesn't yet get a placeholder panel in their exact click-chain
    // position ("Not built yet — coming: ...") rather than a missing button: the heatmap, the CAPEX/OPEX asset
    // dialog, and the whole second (compare) result panel.
    let heatmapOpen = $state(false)
    let capexConfigOpen = $state(false)
</script>

<div class="portal" data-testid="company-panel">
    <!-- Header: capacity table, name + address, back button. -->
    <header class="portal__top">
        <CompanyCapacityTable {doc}/>

        <section class="lux-panel who">
            <p class="who__kicker">{t('company.title')}</p>
            <!-- A connection without a real owner name has an owner id equal to its connection id — showing both
                 would be noise, so the address is shown instead. Named companies show their actual name. -->
            <h2 class="who__name" class:who__name--plain={!hasOwnName} data-testid="company-owner">
                {hasOwnName ? doc?.owner : (doc?.address ?? gcId)}
            </h2>
            <p class="who__addr" data-testid="company-address">
                {doc?.address ?? '—'} <span class="text-faint">· {gcId}</span>
            </p>
        </section>

        <div class="portal__back">
            {#if working}<span class="text-xs font-semibold text-accent">{t('company.recomputing')}</span>{/if}
            <button type="button" onclick={onback} class="lux-btn lux-btn--secondary" data-testid="company-back">
                <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2.5"
                     stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                    <path d="M19 12H5M12 19l-7-7 7-7"/>
                </svg>
                {t('company.back')}
            </button>
        </div>
    </header>

    {#if rejected}
        <div class="lux-panel flex items-start justify-between gap-2 px-3 py-2" role="alert"
             data-testid="company-rejected">
            <p class="text-xs text-danger-fg">{t('company.rejected')} — {rejected}</p>
            {#if okControl?.served}
                <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost shrink-0"
                        data-testid="company-error-ok" onclick={() => (rejected = null)}>{okControl.label}</button>
            {/if}
        </div>
    {/if}

    <!-- Left: slider stacks. Right: the two result panels. -->
    <div class="portal__body">
        {#if loading}
            <aside class="portal__rail lux-panel lux-scroll">
                <Skeleton h="1.1rem" w="45%"/>
                <div class="mt-4 space-y-4">
                    {#each Array(6) as _, index (index)}
                        <div class="space-y-2">
                            <Skeleton h="0.7rem" w="45%"/>
                            <Skeleton h="0.5rem" w="100%" rounded="rounded-full"/>
                        </div>
                    {/each}
                </div>
            </aside>
            <div class="portal__results">
                <div class="portal__col lux-panel p-4">
                    <Skeleton h="11rem" w="100%"/>
                </div>
                <div class="portal__col lux-panel p-4">
                    <Skeleton h="11rem" w="100%"/>
                </div>
            </div>
        {:else if loadError}
            <section class="portal__wide lux-panel p-4">
                <p class="text-sm text-danger-fg">{loadError}</p>
                <p class="mt-1 text-xs text-muted">{t('company.loadErrorNote')}</p>
            </section>
        {:else if doc && doc.type !== 'GCUtility'}
            <section class="portal__wide lux-panel p-4"><p class="text-sm text-text">{t('company.notACompany')}</p>
            </section>
        {:else if doc}
            <!-- Scenario, connection picker, then the three slider stacks. -->
            <aside class="portal__rail lux-scroll">
                {#if scenarioControl}
                    <section class="lux-panel stack" data-testid="company-scenario">
                        <h3 class="stack__title stack__title--plain">{t('company.selectScenario')}</h3>
                        <CompanyControlRow control={scenarioControl} label={scenarioControl.label}
                                           value={values[scenarioControl.id] ?? scenarioControl.value ?? 0} {showSources}
                                           oninput={onControlInput}/>
                        {#if scenarioControl.scenarioTracked === false}
                            <p class="mt-1 text-xs text-faint">{t('company.customScenarioNote')}</p>
                        {/if}
                    </section>
                {/if}

                <!-- Other connections under the same owner. Always shown, even with a single option — hiding the
                     picker when a dataset happens to have one connection per owner would make the wiring invisible. -->
                <section class="lux-panel stack">
                    <label class="stack__title stack__title--plain"
                           for="company-gc-select">{t('company.selectConnection')}</label>
                    <select id="company-gc-select"
                            class="w-full rounded-md border border-border bg-surface px-3 py-2 text-sm text-text"
                            data-testid="company-gc-select"
                            value={gcId}
                            onchange={(event) => onpick?.((event.currentTarget as HTMLSelectElement).value)}>
                        {#each doc.ownedConnections as connection (connection.id)}
                            <option value={connection.id}>{connection.label}</option>
                        {/each}
                    </select>
                    {#if doc.ownedConnections.length <= 1}
                        <p class="mt-1.5 text-xs leading-snug text-faint" data-testid="company-single-connection">
                            {t('company.singleConnection')}
                        </p>
                    {/if}
                    <div class="mt-3 flex flex-wrap items-center gap-2">
                        {#if simulateControl?.served}
                            <button type="button" class="lux-btn lux-btn--sm lux-btn--primary"
                                    data-testid="company-simulate"
                                    disabled={working} onclick={simulateYear}>{simulateControl.label}</button>
                        {/if}
                        {#if pausedControl?.served}
                            <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost"
                                    data-testid="company-toggle-active"
                                    disabled={working} aria-pressed={doc?.active ?? false}
                                    onclick={() => onControlInput('gr_GCisPausedScreenText', doc?.active ? 0 : 1)}>
                                {pausedControl.label}
                            </button>
                            <span class="text-xs text-faint" data-testid="company-active-state"
                            >{t(doc?.active ? 'company.active' : 'company.paused')}</span>
                        {/if}
                    </div>
                </section>

                <!-- Each stack heading carries an icon and a word — never colour alone. -->
                {#each STACKS as stack (stack.id)}
                    {@const rows = pick(stack.ids)}
                    {#if rows.length || (stack.vehicles ?? []).some((vehicle) => pick(vehicle.ids).length)}
                        <section class="lux-panel stack" data-testid="company-stack" data-stack={stack.id}>
                            <h3 class="stack__title">
                                <StackIcon kind={stack.icon}/>{t(stack.labelKey)}</h3>
                            <div class="space-y-4" class:opacity-60={working}>
                                {#each rows as control (control.id)}
                                    <CompanyControlRow {control} label={control.label} value={values[control.id] ?? control.value ?? 0}
                                                       {showSources} oninput={onControlInput}/>
                                {/each}
                            </div>

                            {#each stack.vehicles ?? [] as vehicle (vehicle.type)}
                                {@const vehicleRows = pick(vehicle.ids)}
                                {@const openControl = tripOpenControls.find((control) => control.vehicleType === vehicle.type)}
                                {#if vehicleRows.length}
                                    <div class="veh" data-testid="company-vehicle-block" data-vehicle={vehicle.type}>
                                        <div class="veh__head">
                                            <h4 class="veh__title">{t(vehicle.labelKey)}</h4>
                                            {#if openControl}
                                                <button type="button"
                                                        class="lux-btn lux-btn--sm {tripOpen === vehicle.type ? 'lux-btn--primary' : 'lux-btn--secondary'}"
                                                        data-testid="company-trip-open" data-vehicle={vehicle.type}
                                                        disabled={(openControl.vehicleCount ?? 0) === 0}
                                                        title={(openControl.vehicleCount ?? 0) === 0 ? t('company.trip.noVehicles') : openControl.label}
                                                        onclick={() => openTrips(openControl)}>
                                                    {tf('company.trip.configure', {n: openControl.vehicleCount ?? 0})}
                                                    {#if openControl.stored} ·{/if}
                                                </button>
                                            {/if}
                                        </div>
                                        <div class="mt-2 space-y-3" class:opacity-60={working}>
                                            {#each vehicleRows as control (control.id)}
                                                <CompanyControlRow {control} label={shortLabel(control.label)}
                                                                   value={values[control.id] ?? control.value ?? 0} {showSources}
                                                                   oninput={onControlInput}/>
                                            {/each}
                                        </div>
                                    </div>
                                {/if}
                            {/each}
                        </section>
                    {/if}
                {/each}

                {#if tripOpen}
                    <TripConfigDialog
                            vehicleType={tripOpen}
                            stored={tripOpenControls.find((control) => control.vehicleType === tripOpen)?.stored}
                            resetAvailable={!!(tripResetControl?.served && tripResetControl.value)}
                            resetLabel={tripResetControl?.label ?? ''}
                            {working}
                            message={tripMsg}
                            onconfirm={confirmTrips}
                            onreset={resetTrips}
                            onclose={() => { tripOpen = null; tripMsg = null }}/>
                {/if}

                <!-- Everything not named in the stacks above, so a control the server serves never silently
                     disappears. -->
                {#if restControls.length}
                    <section class="lux-panel stack" data-testid="company-rest">
                        <h3 class="stack__title stack__title--plain">{t('company.restHeading')}</h3>
                        <div class="space-y-3" class:opacity-60={working}>
                            {#each restControls as control (control.id)}
                                <CompanyControlRow {control} label={control.label} value={values[control.id] ?? control.value ?? 0}
                                                   {showSources} oninput={onControlInput}/>
                            {/each}
                        </div>
                    </section>
                {/if}

                <CompanyBlockedControls {blocked} {doc} {showSources}
                                        ontoggleSources={() => (showSources = !showSources)}/>
            </aside>

            <!-- Right: the two result panels, side by side. -->
            <div class="portal__results">
                <!-- Panel A: this connection's actual results, same /scope payload and chart builders as the
                     map-click detail panel — no second implementation. -->
                <section class="portal__col" data-testid="company-result-panel-a">
                    <CompanyResultTabs {mode} {sub} subs={SUBS[mode]} prefix="company-a" panelId="company-panel-a"
                                       onmode={pickMode} onsub={(nextSub) => (sub = nextSub)}/>
                    <div id="company-panel-a" class="portal__body-card lux-scroll" role="tabpanel"
                         aria-labelledby={`company-a-sub-${sub}`} tabindex="0">
                        {#if detail && !detail.kpis}
                            <p class="text-sm text-text">{t('company.inactive')}</p>
                        {:else if !detail}
                            <Skeleton h="11rem" w="100%"/>
                        {:else if mode === 'energy'}
                            {#if sub === 'profielen'}
                                <h3 class="res__title">{t('company.res.profiles')}</h3>
                                <div class="grid gap-3 sm:grid-cols-2" class:opacity-60={working}>
                                    <div>
                                        <p class="mb-1 text-xs text-faint">{t('results.prof.summerWeekPC')}</p>
                                        <ChartPanel build={() => weekOption(detail?.summerWeek)} height={150}
                                                    label={`${t('common.summerWeek')} ${gcId}`}/>
                                    </div>
                                    <div>
                                        <p class="mb-1 text-xs text-faint">{t('results.prof.winterWeekPC')}</p>
                                        <ChartPanel build={() => weekOption(detail?.winterWeek)} height={150}
                                                    label={`${t('common.winterWeek')} ${gcId}`}/>
                                    </div>
                                </div>
                            {:else if sub === 'totalen'}
                                <h3 class="res__title">{t('company.res.totals')}</h3>
                                <div class="grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-3"
                                     class:opacity-60={working} data-testid="company-kpis">
                                    <KpiCard label={t('common.production')} value={fmtMWh(detail?.kpis?.produced_MWh)}
                                             unit="MWh"/>
                                    <KpiCard label={t('common.consumption')} value={fmtMWh(detail?.kpis?.consumed_MWh)}
                                             unit="MWh"/>
                                    <KpiCard label={t('common.import')} value={fmtMWh(detail?.kpis?.import_MWh)}
                                             unit="MWh"/>
                                    <KpiCard label={t('common.export')} value={fmtMWh(detail?.kpis?.export_MWh)}
                                             unit="MWh"/>
                                    <KpiCard label={t('common.peakOfftake')} value={fmt1(detail?.kpis?.peakDelivery_kW)}
                                             unit="kW"/>
                                    <KpiCard label={t('common.peakFeedin')} value={fmt1(detail?.kpis?.peakFeedin_kW)}
                                             unit="kW"/>
                                    <KpiCard label={t('scope.kpi.selfConsumption')}
                                             value={fmtMWh(detail?.kpis?.selfConsumed_MWh)} unit="MWh"
                                             context={t('scope.kpi.selfConsumptionContext')}/>
                                    <KpiCard label={t('scope.kpi.curtailed')}
                                             value={fmtMWh(detail?.kpis?.curtailed_MWh)} unit="MWh"
                                             context={t('scope.kpi.curtailedContext')}/>
                                </div>
                            {:else if sub === 'netbelasting'}
                                <h3 class="res__title">{t('company.res.gridLoad')}</h3>
                                <div class="mb-2 flex flex-wrap items-center justify-between gap-2">
                                    <p class="text-xs text-faint">{t('scope.ldc.gc')}</p>
                                    <SegmentedControl
                                            size="sm"
                                            ariaLabel={t('common.period')}
                                            controls="company-netload-panel"
                                            idPrefix="company-net-tab-"
                                            value={netMode}
                                            onselect={(value) => (netMode = value)}
                                            options={NET_MODES.map((netModeOption) => ({ value: netModeOption.id, label: netModeOption.label }))}/>
                                </div>
                                <div id="company-netload-panel" role="tabpanel"
                                     aria-labelledby={`company-net-tab-${netMode}`} tabindex="0">
                                    <ChartPanel build={() => netLoadOption(detail?.netLoad ?? null, netMode)}
                                                height={200}
                                                label={`${t('results.chartTitle.netbelasting')} ${gcId} ${modeName(netMode)}`}/>
                                </div>
                                <!-- No per-connection heatmap yet — the button opens a placeholder panel instead of being
                                     missing. -->
                                <div class="mt-3 flex justify-end">
                                    <button type="button" class="lux-btn lux-btn--sm lux-btn--secondary"
                                            data-testid="company-heatmap-open" aria-expanded={heatmapOpen}
                                            onclick={() => (heatmapOpen = !heatmapOpen)}>{t('company.viewHeatmap')}</button>
                                </div>
                                {#if heatmapOpen}
                                    <!-- The area-wide heatmap exists; a per-connection one doesn't. -->
                                    <div class="mt-2">
                                        <NotBuiltYet block name={t('company.heatmapName')}
                                                     note={t('company.heatmapNote')}/>
                                    </div>
                                {/if}
                            {:else}
                                <h3 class="res__title">{t('company.res.flows')}</h3>
                                {#if hasFlows}
                                    <p class="mb-2 text-xs text-faint">{t('scope.sankey.gc')}</p>
                                    <ChartPanel build={() => sankeyOption(detail?.sankey)} height={220}
                                                label={`${t('results.chartTitle.sankey')} ${gcId}`}/>
                                {:else}
                                    <p class="text-sm text-muted">{t('company.noFlows')}</p>
                                {/if}
                            {/if}
                        {:else if mode === 'economic'}
                            {#if !tariffs}
                                <h3 class="res__title">{t('company.res.financial')}</h3>
                                <p class="text-sm text-muted">{tf('company.noTariffs', {field: 'tariffsAvailable'})}</p>
                            {:else if sub === 'energiekosten'}
                                <h3 class="res__title">{t('company.res.energyCosts')}</h3>
                                <label class="mb-2 flex flex-wrap items-center gap-2 text-xs text-text">
                                    {t('company.selectedCarrier')}
                                    <select class="rounded-md border border-border bg-surface px-2 py-1 text-sm text-text"
                                            data-testid="company-ec-select" value={ecSel}
                                            onchange={(event) => (ecPick = (event.currentTarget as HTMLSelectElement).value)}>
                                        {#each ecCarriers as carrier (carrier)}
                                            <option value={carrier}>{ecName(carrier)}</option>
                                        {/each}
                                        <option value="Totaal">{t('common.total')}</option>
                                    </select>
                                </label>
                                <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(140px,1fr))] gap-2"
                                     class:opacity-60={working}>
                                    <KpiCard label={t('results.costs.importCosts')} value={fmtEur(ecTotals.imp)}
                                             unit={t('results.unit.perYear')}/>
                                    <KpiCard label={t('company.exportRevenues')} value={fmtEur(ecTotals.exp)}
                                             unit={t('results.unit.perYear')}/>
                                    <KpiCard label={t('company.netCosts')} value={fmtEur(ecTotals.net)}
                                             unit={t('results.unit.perYear')}/>
                                </div>
                                <ChartPanel build={() => energyCostsOption(costs?.energy, ecSel)} height={200}
                                            label={`${t('results.chartTitle.energyCosts')} ${gcId} ${ecSel}`}/>
                            {:else if sub === 'aansluiting'}
                                <h3 class="res__title">{t('company.res.connectionCosts')}</h3>
                                <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(140px,1fr))] gap-2"
                                     class:opacity-60={working}>
                                    <KpiCard label={t('results.conn.physical')}
                                             value={fmtEur(costs?.connection?.physical_eurpyr)}
                                             unit={t('results.unit.perYear')}/>
                                    <KpiCard label={t('results.conn.fixedContract')}
                                             value={fmtEur(costs?.connection?.contract_eurpyr)}
                                             unit={t('results.unit.perYear')}/>
                                    <KpiCard label={t('results.conn.transport')}
                                             value={fmtEur(costs?.connection?.transport_eur)}
                                             unit={t('results.unit.perYear')}
                                             context={t('results.conn.transportContext')}/>
                                    <KpiCard label={t('results.conn.monthlyPeaks')}
                                             value={fmtEur(costs?.connection?.peak_eur)}
                                             unit={t('results.unit.perYear')}/>
                                    <KpiCard label={t('common.total')} value={fmtEur(costs?.connection?.total_eur)}
                                             unit={t('results.unit.perYear')}/>
                                </div>
                                {#if fullYear}
                                    <p class="mb-1 text-xs text-faint">{t('results.conn.monthlyCaption')}</p>
                                    <ChartPanel build={() => connectionCostsOption(costs?.connection)} height={200}
                                                label={`${t('results.chartTitle.connectionCosts')} ${gcId}`}/>
                                {:else}
                                    <p class="text-xs text-muted">{t('company.monthlyAfterYear')}</p>
                                {/if}
                            {:else if sub === 'capex'}
                                <h3 class="res__title">CAPEX &amp; OPEX</h3>
                                <label class="mb-2 flex flex-wrap items-center gap-2 text-xs text-text">
                                    {t('company.selectedAsset')}
                                    <select class="rounded-md border border-border bg-surface px-2 py-1 text-sm text-text"
                                            data-testid="company-asset-select" value={assetSel}
                                            onchange={(event) => (assetPick = (event.currentTarget as HTMLSelectElement).value)}>
                                        <option value="Totaal">{t('common.total')}</option>
                                        {#each assets as asset, index (asset.asset ?? index)}
                                            <option value={asset.asset}>{assetName(asset.asset ?? '')}</option>
                                        {/each}
                                    </select>
                                </label>
                                <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(140px,1fr))] gap-2"
                                     class:opacity-60={working}>
                                    <KpiCard label={t('common.lifetime')} value={fmt1(capex.lifetime_yr)}
                                             unit={t('results.unit.year')}/>
                                    <KpiCard label="CAPEX" value={fmtEur(capex.capex_eurpyr)}
                                             unit={t('results.unit.perYear')}/>
                                    <KpiCard label="OPEX" value={fmtEur(capex.opex_eurpyr)}
                                             unit={t('results.unit.perYear')}/>
                                    <KpiCard label={t('company.capexTotal')} value={fmtEur(capex.capexTotal_eur)}
                                             context={t('company.overLifetime')}/>
                                    <KpiCard label={t('company.opexTotal')} value={fmtEur(capex.opexTotal_eur)}
                                             context={t('company.overLifetime')}/>
                                </div>
                                <!-- Opens the same asset-selection dialog as the original: which assets count toward the
                                     CAPEX/OPEX total. -->
                                <button type="button" class="lux-btn lux-btn--sm lux-btn--secondary"
                                        data-testid="company-capex-config" aria-expanded={capexConfigOpen}
                                        onclick={() => (capexConfigOpen = !capexConfigOpen)}>
                                    {t('results.capex.configure')}
                                </button>
                                {#if assets.length < capexServed.length}
                                    <p class="mt-2 text-xs text-faint" data-testid="company-capex-filter-note">
                                        {tf('company.capexFilterNote', {
                                            on: assets.length,
                                            total: capexServed.length,
                                            off: capexServed.length - assets.length,
                                            verb: t(assets.length === 1 ? 'results.capex.verbCounts' : 'results.capex.verbCountsPlural'),
                                            verb2: t(capexServed.length - assets.length === 1 ? 'results.capex.verbStands' : 'results.capex.verbStandsPlural'),
                                        })}
                                    </p>
                                {/if}
                                <CapexConfigModal
                                        open={capexConfigOpen}
                                        assets={costs?.capexOpex?.assets}
                                        included={capexIncluded}
                                        scopeLabel={tf('company.capexScopeLabel', { id: gcId })}
                                        idPrefix="capexcfg-portal"
                                        onchange={(next) => (capexIncluded = next)}
                                        onclose={() => (capexConfigOpen = false)}/>
                            {:else}
                                <h3 class="res__title">{t('company.res.totalCosts')}</h3>
                                <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(140px,1fr))] gap-2"
                                     class:opacity-60={working}>
                                    <KpiCard label={t('chart.totalCosts.energy')}
                                             value={fmtEur(costs?.total?.energy_eurpyr)}
                                             unit={t('results.unit.perYear')}/>
                                    <KpiCard label={t('common.gridConnectionCosts')}
                                             value={fmtEur(costs?.total?.connection_eurpyr)}
                                             unit={t('results.unit.perYear')}/>
                                    <KpiCard label="CAPEX & OPEX" value={fmtEur(costs?.total?.capexOpex_eurpyr)}
                                             unit={t('results.unit.perYear')}/>
                                    <KpiCard label={t('common.totalCosts')} value={fmtEur(costs?.total?.total_eurpyr)}
                                             unit={t('results.unit.perYear')}/>
                                </div>
                                <ChartPanel build={() => totalCostsOption(costs?.total)} height={200}
                                            label={`${t('common.totalCosts')} ${gcId}`}/>
                            {/if}
                        {:else}
                            <!-- Sustainability: /scope has no per-connection CO2 block yet (only area-wide), so this is a
                                 placeholder. -->
                            <h3 class="res__title">{t('company.res.co2')}</h3>
                            <NotBuiltYet name={t('company.co2Name')} block/>
                            <p class="mt-2 text-xs text-faint">{tf('company.co2Note', {field: '/scope'})}</p>
                        {/if}
                    </div>
                </section>

                <!-- Panel B: the original shows a second, independent result set here for comparison. This app has
                     one result set per connection, so the tab set renders disabled with a placeholder. -->
                <section class="portal__col" data-testid="company-result-panel-b">
                    <CompanyResultTabs mode={COMPARE_MODE} sub={COMPARE_SUB} subs={SUBS.energy} disabled
                                       prefix="company-b" panelId="company-panel-b"
                                       onmode={() => {}} onsub={() => {}}/>
                    <div id="company-panel-b" class="portal__body-card lux-scroll">
                        <NotBuiltYet name={t('company.compareName')} block/>
                        <p class="mt-3 text-xs leading-snug text-faint">{t('company.compareNote')}</p>
                    </div>
                </section>
            </div>
        {/if}
    </div>
</div>

<style>
    /* This panel needs a full-window layout (a left rail plus two side-by-side result panels), which doesn't
       fit the 440px right rail it's normally placed in. From `lg` up it lifts out via `position: fixed` and
       covers the working canvas, leaving the app header visible above it; App.svelte still owns whether it
       renders at all (`rightView === 'company'`) and still places it in the right rail, so only its own layout
       is fixed, not its position in the component tree. Below `lg` it stacks normally.

       The petrol background is dark enough that only --lux-canvas-petrol-ink text is accessible on it directly,
       so every piece of text here sits on a white card instead. */
    .portal {
        display: flex;
        flex-direction: column;
        gap: var(--lux-space-3);
        min-height: 0;
    }

    @media (min-width: 1024px) {
        .portal {
            position: fixed;
            inset: var(--lux-header-offset) var(--lux-zone-gap) var(--lux-zone-gap);
            z-index: 30;
            padding: var(--lux-space-3);
            border-radius: var(--lux-radius-lg);
            background: var(--lux-canvas-petrol);
            box-shadow: var(--lux-shadow-3);
            overflow: hidden;
        }
    }

    /* Header: capacity table, name+address, back button. Wraps on narrow windows. */
    .portal__top {
        display: flex;
        flex-wrap: wrap;
        align-items: stretch;
        gap: var(--lux-space-3);
        flex: none;
    }

    .who {
        flex: 1 1 320px;
        min-width: 0;
        display: flex;
        flex-direction: column;
        justify-content: center;
        align-items: center;
        text-align: center;
        padding: var(--lux-space-2) var(--lux-space-3);
    }

    .who__kicker {
        font-size: var(--lux-text-xs);
        color: var(--lux-text-faint);
    }

    /* The display face (HolonBLOCK2CAPS) is caps-only, hence text-transform: uppercase. A connection without a
       real owner name shows its address here instead, and an address in a caps face reads badly, so that case
       falls back to the body font. */
    .who__name {
        font-family: var(--lux-font-display);
        font-size: var(--lux-text-xl);
        line-height: 1.15;
        text-transform: uppercase;
        word-break: break-word;
    }

    .who__name--plain {
        font-family: var(--lux-font-heading);
        font-size: var(--lux-text-lg);
        font-weight: 600;
        text-transform: none;
    }

    .who__addr {
        margin-top: 2px;
        font-size: var(--lux-text-xs);
        color: var(--lux-text-muted);
        word-break: break-word;
    }

    .portal__back {
        display: flex;
        flex-direction: column;
        align-items: flex-end;
        justify-content: center;
        gap: var(--lux-space-1_5);
    }

    /* Left: the rail. Right: the two panels. Stacks below lg. */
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

    @media (min-width: 1024px) {
        .portal__body {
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

    /* One slider stack = one card, with a heading that carries an icon and a word — never colour alone. */
    .stack {
        padding: var(--lux-space-3);
    }

    .stack__title {
        display: flex;
        align-items: center;
        gap: var(--lux-space-2);
        margin-bottom: var(--lux-space-2);
        font-family: var(--lux-font-display);
        font-size: var(--lux-text-lg);
        line-height: 1.1;
        text-transform: uppercase;
        color: var(--lux-text);
    }

    /* Non-stack headings (scenario, connection picker, trips, other) stay in the body font — the display face
       is reserved for the three main stacks. */
    .stack__title--plain {
        display: block;
        font-family: var(--lux-font-heading);
        font-size: var(--lux-text-sm);
        font-weight: 700;
        letter-spacing: 0.04em;
        text-transform: uppercase;
        color: var(--lux-text-muted);
    }

    /* Cars / vans / trucks: a sub-block inside the transport stack, each with its own trip-configurator button. */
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

    /* The panel area under a tab set — the card the selected chart renders on. */
    .portal__body-card {
        flex: 1 1 auto;
        min-height: 0;
        overflow-y: auto;
        padding: var(--lux-space-4);
        background: var(--lux-surface);
        border: 1px solid var(--lux-border);
        border-top: 0;
        /* House corner shape, written out explicitly (a 4-value token can't nest in a shorthand — see
           lux-tokens.css). This card hangs under the tab band, so its top corners are already square and
           there's no free top-right corner to round. */
        border-radius: 0 0 14px 14px;
        box-shadow: var(--lux-shadow-1);
    }

    .res__title {
        margin-bottom: var(--lux-space-2);
        font-family: var(--lux-font-display);
        font-size: var(--lux-text-lg);
        line-height: 1.1;
        text-transform: uppercase;
    }
</style>