/* ===========================================================================
   The lab's string table — NL first, EN beside it.

   WHY THIS FILE EXISTS AT ALL in a design study. Auke's answer to BRIEF.md §10
   question 5, on the previous round: "The UI should always be available in
   Dutch AND English. So also the new design should be made that way." A design
   that only ever runs in one language hides its own worst layout problem —
   Dutch compounds are long ("Aansluitcapaciteit", "Gelijktijdigheidsfactor"),
   English is short. Every variant here draws from this table and nothing else,
   and the language switch in the shell is the fastest way to break a layout on
   purpose before it ships.

   The Dutch column is the ORIGINAL's own wording wherever the original had a
   word for it: the control rows come verbatim from
   backend/UIService/.../catalog/CompanyCatalog.java, which took them off the
   AnyLogic screen. Words the original never had (the design adds things — the
   chart board, the compare columns) are marked NEW.

   Nothing outside this file may hold a user-visible string. A variant that
   needs a word adds a row here.
   =========================================================================== */

export const LANGS = ['nl', 'en']

const S = {
  // ── shell ────────────────────────────────────────────────────────────────
  'app.title':            ['LUX Energy Twin', 'LUX Energy Twin'],
  'lab.kicker':           ['Ontwerpstudie', 'Design study'],
  'lab.theme.light':      ['Licht', 'Light'],
  'lab.theme.dark':       ['Donker', 'Dark'],
  'lab.lang':             ['Taal', 'Language'],
  'lab.notes':            ['Ontwerpnotities', 'Design notes'],
  'lab.notes.close':      ['Sluiten', 'Close'],
  'lab.skeleton':         ['Skelet — niet gekoppeld aan de engine. Alle getallen zijn verzonnen.',
                           'Skeleton — not wired to the engine. Every number is invented.'],
  'lab.variants':         ['Varianten', 'Variants'],
  'lab.drive':            ['Bediening', 'How to drive it'],
  'lab.why':              ['Waarom', 'Why'],
  'lab.carries':          ['Wat het meeneemt', 'What it carries'],
  'lab.openInTab':        ['Open op eigen poort', 'Open on its own port'],

  // ── the portal's own chrome ──────────────────────────────────────────────
  'portal.title':         ['Bedrijfsportaal', 'Company portal'],
  'portal.back':          ['Terug naar hoofdscherm', 'Back to main screen'],
  'portal.close':         ['Portaal sluiten', 'Close portal'],
  'portal.expand':        ['Vergroten', 'Expand'],
  'portal.collapse':      ['Verkleinen', 'Collapse'],
  'portal.minimise':      ['Naar de balk', 'Send to the dock'],
  'portal.restore':       ['Openen', 'Open'],
  'portal.owner':         ['Eigenaar', 'Owner'],
  'portal.address':       ['Adres', 'Address'],
  'portal.connection':    ['Aansluiting', 'Connection'],
  'portal.selectGc':      ['Geselecteerde Aansluiting', 'Selected connection'],
  'portal.gcType':        ['Type aansluiting', 'Connection type'],
  'portal.settings':      ['Instellingen', 'Settings'],
  'portal.results':       ['Resultaten', 'Results'],
  'portal.paused':        ['Aansluiting is gepauzeerd', 'Connection is paused'],
  'portal.pause':         ['Aansluiting pauzeren', 'Pause connection'],
  'portal.activate':      ['Aansluiting activeren', 'Activate connection'],
  'portal.pausedBody':    ['Een gepauzeerde aansluiting rekent niet mee en al haar bedieningen staan uit.',
                           'A paused connection does not compute, and all of its controls are off.'],
  'portal.map':           ['Kaart', 'Map'],
  'portal.mapHint':       ['De kaart blijft klikbaar: kies een ander bedrijf zonder het portaal te sluiten.',
                           'The map stays clickable: pick another company without closing the portal.'],

  // ── capacity table (gr_TableConnectionCapacity + gr_table_nfato) ─────────
  'cap.title':            ['Aansluitcapaciteit', 'Connection capacity'],
  'cap.col.kind':         ['Soort', 'Kind'],
  'cap.col.delivery':     ['Afname', 'Delivery'],
  'cap.col.feedin':       ['Teruglevering', 'Feed-in'],
  'cap.row.physical':     ['Fysiek', 'Physical'],
  'cap.row.contracted':   ['Gecontracteerd', 'Contracted'],
  'cap.row.nfato':        ['NFATO (capaciteitsdeling)', 'NFATO (capacity sharing)'],
  'cap.nfato.none':       ['geen contract', 'no contract'],
  'cap.nfato.explain':    ['Non-firm ATO: capaciteit die deze aansluiting leent of uitleent. Plus is erbij, min is eraf.',
                           'Non-firm ATO: capacity this connection borrows or lends. Plus is added, minus is taken away.'],
  'cap.headroom':         ['Ruimte tot contract', 'Headroom to contract'],
  'cap.over':             ['Boven contract', 'Over contract'],
  'cap.owned':            ['Aansluitingen van deze eigenaar', 'Connections of this owner'],

  // ── control groups (CompanyCatalog's own group labels) ────────────────────
  'grp.identity':         ['Geselecteerde Aansluiting', 'Selected connection'],
  'grp.scenario':         ['Scenario', 'Scenario'],
  'grp.grid':             ['Aansluiting', 'Connection'],
  'grp.electricity':      ['Elektriciteit', 'Electricity'],
  'grp.heat':             ['Warmte', 'Heat'],
  'grp.mobility':         ['Transport', 'Transport'],
  'grp.tripconfig':       ['Rijtijden configureren', 'Configure driving times'],
  'grp.run':              ['Doorrekenen', 'Compute'],

  // ── controls, Dutch verbatim from CompanyCatalog.java ────────────────────
  'c.cb_selectGC':                        ['Geselecteerde Aansluiting:', 'Selected connection:'],
  'c.button_returnToMainUI':              ['Terug naar hoofdscherm', 'Back to main screen'],
  'c.button1':                            ['Ga naar aansluiting in de engine', 'Go to connection in the engine'],
  'c.button2':                            ['Ga naar pand in de engine', 'Go to building in the engine'],
  'c.button3':                            ['Ga naar eigenaar in de engine', 'Go to owner in the engine'],
  'c.rb_scenariosPrivateUI':              ['Selecteer een scenario', 'Select a scenario'],
  'c.sl_GCCapacityCompany':               ['Contr. capaciteit (af.)', 'Contracted capacity (delivery)'],
  'c.sl_GCCapacityCompany_Feedin':        ['Contr. capaciteit (te.)', 'Contracted capacity (feed-in)'],
  'c.cb_curtailmentCompany':              ['Curtailment opwek', 'Curtail generation'],
  'c.sl_rooftopPVCompany':                ['PV vermogen', 'PV capacity'],
  'c.sl_batteryCompany':                  ['Batterij capaciteit', 'Battery capacity'],
  'c.sl_electricityDemandCompanyReduction': ['Besparing elektriciteit', 'Electricity savings'],
  'c.rb_heatingTypePrivateUI':            ['Warmte', 'Heating'],
  'c.sl_heatDemandCompanyReduction':      ['Besparing warmte', 'Heat savings'],
  'c.sl_mobilityDemandCompanyReduction':  ['Besparing transport', 'Transport savings'],
  'c.cb_smartChargingCompany':            ['Slim laden', 'Smart charging'],
  'c.sl_electricCarsCompany':             ['Auto’s — Elektrisch', 'Cars — Electric'],
  'c.sl_hydrogenCarsCompany':             ['Auto’s — Waterstof', 'Cars — Hydrogen'],
  'c.sl_petroleumFuelCarsCompany':        ['Auto’s — Fossiele brandstof', 'Cars — Fossil fuel'],
  'c.sl_electricVansCompany':             ['Busjes — Elektrisch', 'Vans — Electric'],
  'c.sl_hydrogenVansCompany':             ['Busjes — Waterstof', 'Vans — Hydrogen'],
  'c.sl_petroleumFuelVansCompany':        ['Busjes — Fossiele brandstof', 'Vans — Fossil fuel'],
  'c.sl_electricTrucksCompany':           ['Trucks — Elektrisch', 'Trucks — Electric'],
  'c.sl_hydrogenTrucksCompany':           ['Trucks — Waterstof', 'Trucks — Hydrogen'],
  'c.sl_petroleumFuelTrucksCompany':      ['Trucks — Fossiele brandstof', 'Trucks — Fossil fuel'],
  'c.button_openVehicleTripsConfigurationMenu_car':   ['Configureer rijtijden (auto’s)', 'Configure driving times (cars)'],
  'c.button_openVehicleTripsConfigurationMenu_van':   ['Configureer rijtijden (busjes)', 'Configure driving times (vans)'],
  'c.button_openVehicleTripsConfigurationMenu_truck': ['Configureer rijtijden (trucks)', 'Configure driving times (trucks)'],
  'c.cb_configureVehicleTrips_dailyDistinction': ['Verschil per dag', 'Differentiate per day'],
  'c.cb_configureVehicleTripsMonday':     ['Maandag', 'Monday'],
  'c.cb_configureVehicleTripsTuesday':    ['Dinsdag', 'Tuesday'],
  'c.cb_configureVehicleTripsWednesday':  ['Woensdag', 'Wednesday'],
  'c.cb_configureVehicleTripsThursday':   ['Donderdag', 'Thursday'],
  'c.cb_configureVehicleTripsFriday':     ['Vrijdag', 'Friday'],
  'c.cb_configureVehicleTripsSaturday':   ['Zaterdag', 'Saturday'],
  'c.cb_configureVehicleTripsSunday':     ['Zondag', 'Sunday'],
  'c.button_confirm_configureVehicleTrips': ['Voltooi voertuig rijtijden configuratie', 'Finish driving-times configuration'],
  'c.button_cancel_configureVehicleTrips':  ['Annuleren', 'Cancel'],
  'c.button_configureVehicleTrips_reset':   ['Terugzetten', 'Reset values'],
  'c.eb_configureVehicleTrips_weeklyDistance_km': ['Weekafstand', 'Weekly distance'],
  'c.gr_simulateYearToCalculateKPIs':     ['Simuleer jaar voor KPI’s', 'Simulate the year for KPIs'],
  'c.button_errorOK':                     ['OK', 'OK'],
  'c.gr_GCisPausedScreenText':            ['Aansluiting pauzeren', 'Pause connection'],

  // ── option lists ─────────────────────────────────────────────────────────
  'opt.scenario.current': ['Huidige situatie', 'Current situation'],
  'opt.scenario.future':  ['Toekomstplannen', 'Future plans'],
  'opt.scenario.custom':  ['Custom', 'Custom'],
  'opt.heat.gas':         ['HR ketel aardgas', 'Condensing gas boiler'],
  'opt.heat.hybrid':      ['Hybride warmtepomp', 'Hybrid heat pump'],
  'opt.heat.electric':    ['Elek. warmtepomp', 'Electric heat pump'],
  'opt.heat.district':    ['Warmtenet', 'District heat'],
  'opt.heat.custom':      ['Custom', 'Custom'],

  // ── the three carrier stacks (the original's left column) ────────────────
  'stack.heat':           ['Warmte', 'Heat'],
  'stack.electricity':    ['Elektriciteit', 'Electricity'],
  'stack.transport':      ['Transport', 'Transport'],
  'veh.cars':             ['Auto’s', 'Cars'],
  'veh.vans':             ['Busjes', 'Vans'],
  'veh.trucks':           ['Trucks', 'Trucks'],
  'veh.count':            ['{n} in de vloot', '{n} in the fleet'],

  // ── result modes and charts (results.ts, the shared registry) ────────────
  'mode.energy':          ['Energie', 'Energy'],
  'mode.economic':        ['Financieel', 'Financial'],
  'mode.sustainability':  ['Duurzaamheid', 'Sustainability'],
  'chart.profielen':      ['Profielen', 'Profiles'],
  'chart.aansluitingen':  ['Totalen', 'Totals'],
  'chart.netbelasting':   ['Netbelasting', 'Grid load'],
  'chart.sankey':         ['Stromen', 'Flows'],
  'chart.batteries':      ['Opslag', 'Storage'],
  'chart.balans':         ['Balans', 'Balance'],
  'chart.apparaten':      ['Apparaten', 'Appliances'],
  'chart.gto':            ['GTO', 'GTO'],
  'chart.gelijktijdigheid': ['Gelijktijdigheid', 'Simultaneity'],
  'chart.energyCosts':    ['Energiekosten', 'Energy costs'],
  'chart.connectionCosts': ['Aansluitkosten', 'Connection costs'],
  'chart.capexOpex':      ['CAPEX & OPEX', 'CAPEX & OPEX'],
  'chart.totalCosts':     ['Totale kosten', 'Total costs'],
  'chart.co2':            ['CO₂', 'CO₂'],

  // ── chart one-liners, for the ⓘ affordance ───────────────────────────────
  'note.profielen':       ['Het kwartierprofiel van deze aansluiting over het gekozen venster.',
                           'The quarter-hour profile of this connection over the chosen window.'],
  'note.aansluitingen':   ['Verbruik en opwek per energiedrager, opgeteld over het venster.',
                           'Consumption and production per carrier, summed over the window.'],
  'note.netbelasting':    ['Belastingduurkromme: hoeveel uur de aansluiting boven een grens zit.',
                           'Load duration curve: how many hours the connection sits above a limit.'],
  'note.sankey':          ['Waar de energie vandaan komt en waar zij heen gaat.',
                           'Where the energy comes from and where it goes.'],
  'note.batteries':       ['Laadtoestand en in-/uitgaand vermogen van de batterij.',
                           'State of charge and in/out power of the battery.'],
  'note.balans':          ['Wat op elk moment door de aansluiting gaat, na eigen verbruik.',
                           'What crosses the connection at each moment, after self-consumption.'],
  'note.apparaten':       ['Het profiel uitgesplitst naar de installaties die het maken.',
                           'The profile split out over the installations that make it.'],
  'note.gto':             ['Groepstransportvermogen: de piek van de groep tegen die van de leden.',
                           'Group transport requirement: the group peak against its members.'],
  'note.gelijktijdigheid': ['Hoeveel van de individuele pieken tegelijk optreden.',
                           'How much of the individual peaks occur at the same time.'],
  'note.energyCosts':     ['Wat de energie zelf kost, per drager.',
                           'What the energy itself costs, per carrier.'],
  'note.connectionCosts': ['Vastrecht, transport en piektarief van de aansluiting.',
                           'Standing charge, transport and peak tariff of the connection.'],
  'note.capexOpex':       ['Investering en jaarlast van de installaties op deze aansluiting.',
                           'Investment and annual cost of the installations on this connection.'],
  'note.totalCosts':      ['Alle kostenposten bij elkaar, per jaar.',
                           'Every cost line added up, per year.'],
  'note.co2':             ['Uitstoot per energiedrager, en het verschil met de referentie.',
                           'Emissions per carrier, and the difference against the baseline.'],

  // ── views / periods / carriers ───────────────────────────────────────────
  'view.live':            ['Live', 'Live'],
  'view.impexp':          ['Import/Export', 'Import/export'],
  'view.consprod':        ['Verbruik/Opwek', 'Consumption/production'],
  'view.stack':           ['Gestapeld', 'Stacked'],
  'view.split':           ['Gesplitst', 'Split'],
  'period.year':          ['Jaar', 'Year'],
  'period.winter':        ['Winterweek', 'Winter week'],
  'period.summer':        ['Zomerweek', 'Summer week'],
  'period.day':           ['Dag', 'Day'],
  'carrier.electricity':  ['Elektriciteit', 'Electricity'],
  'carrier.heat':         ['Warmte', 'Heat'],
  'carrier.gas':          ['Gas', 'Gas'],
  'carrier.fuel':         ['Brandstof', 'Fuel'],
  'axis.power':           ['kW', 'kW'],
  'axis.hours':           ['uren', 'hours'],
  'sel.showing':          ['Getoond: {what}', 'Showing: {what}'],

  // ── legend / series names ────────────────────────────────────────────────
  'ser.import':           ['Import', 'Import'],
  'ser.export':           ['Export', 'Export'],
  'ser.pv':               ['Zon op dak', 'Rooftop solar'],
  'ser.demand':           ['Vraag', 'Demand'],
  'ser.battery':          ['Batterij', 'Battery'],
  'ser.ev':               ['Laden', 'Charging'],
  'ser.heatpump':         ['Warmtepomp', 'Heat pump'],
  'ser.contract':         ['Contract', 'Contract'],
  'ser.physical':         ['Fysiek', 'Physical'],
  'ser.own':              ['Eigen opwek', 'Own generation'],
  'ser.selfUsed':         ['Eigen gebruikt', 'Self-used'],
  'ser.grid':             ['Net', 'Grid'],

  // ── key figures ──────────────────────────────────────────────────────────
  'kpi.imported':         ['Geïmporteerd', 'Imported'],
  'kpi.exported':         ['Geëxporteerd', 'Exported'],
  'kpi.peakImport':       ['Piek afname', 'Peak delivery'],
  'kpi.peakExport':       ['Piek teruglevering', 'Peak feed-in'],
  'kpi.consumption':      ['Verbruik', 'Consumption'],
  'kpi.production':       ['Opwek', 'Production'],
  'kpi.selfConsumption':  ['Eigen verbruik', 'Self-consumption'],
  'kpi.selfSufficiency':  ['Zelfvoorziening', 'Self-sufficiency'],
  'kpi.overContract':     ['Boven contract', 'Over contract'],
  'kpi.co2':              ['CO₂-uitstoot', 'CO₂ emissions'],
  'kpi.totalCost':        ['Totale kosten', 'Total cost'],
  'kpi.title':            ['Kengetallen', 'Key figures'],
  'kpi.hide':             ['Kengetallen verbergen', 'Hide key figures'],
  'kpi.show':             ['Kengetallen tonen', 'Show key figures'],

  // ── the dynamic chart board — the issue's own ask ────────────────────────
  'board.add':            ['Grafiek toevoegen', 'Add a chart'],                                    // NEW
  'board.remove':         ['Grafiek verwijderen', 'Remove chart'],                                 // NEW
  'board.wider':          ['Breder', 'Wider'],                                                     // NEW
  'board.narrower':       ['Smaller', 'Narrower'],                                                 // NEW
  'board.moveLeft':       ['Naar links', 'Move left'],                                             // NEW
  'board.moveRight':      ['Naar rechts', 'Move right'],                                           // NEW
  'board.empty':          ['Nog geen grafieken op het bord. Voeg er een toe.', 'No charts on the board yet. Add one.'], // NEW
  'board.full':           ['Alle grafieken staan al op het bord.', 'Every chart is already on the board.'], // NEW
  'board.count':          ['{n} van {total} grafieken', '{n} of {total} charts'],                  // NEW
  'board.layout':         ['Indeling', 'Layout'],                                                  // NEW
  'board.layout.1':       ['1 kolom', '1 column'],
  'board.layout.2':       ['2 kolommen', '2 columns'],
  'board.layout.3':       ['3 kolommen', '3 columns'],
  'board.preset':         ['Werkset', 'Chart set'],                                                // NEW
  'board.preset.grid':    ['Netcongestie', 'Grid congestion'],                                     // NEW
  'board.preset.money':   ['Businesscase', 'Business case'],                                       // NEW
  'board.preset.green':   ['Verduurzaming', 'Decarbonisation'],                                    // NEW
  'board.preset.all':     ['Alles', 'Everything'],                                                 // NEW
  'board.shelf':          ['Grafiekenplank', 'Chart shelf'],                                       // NEW
  'board.onBoard':        ['Op het bord', 'On the board'],                                         // NEW
  'board.pin':            ['Vastzetten', 'Pin'],                                                   // NEW

  // ── compare ──────────────────────────────────────────────────────────────
  'cmp.title':            ['Vergelijken', 'Compare'],
  'cmp.addColumn':        ['Kolom toevoegen', 'Add a column'],
  'cmp.removeColumn':     ['Kolom verwijderen', 'Remove column'],
  'cmp.baseline':         ['Referentie', 'Baseline'],
  'cmp.snapshot':         ['Momentopname', 'Snapshot'],
  'cmp.takeSnapshot':     ['Momentopname maken', 'Take a snapshot'],
  'cmp.vsBaseline':       ['t.o.v. referentie', 'vs baseline'],
  'cmp.otherConnection':  ['Andere aansluiting', 'Another connection'],
  'cmp.pickSubject':      ['Wat zet je in deze kolom?', 'What goes in this column?'],
  'cmp.live':             ['Huidige instellingen', 'Current settings'],
  'cmp.liveBadge':        ['nu', 'now'],
  'cmp.row':              ['Rij', 'Row'],
  'cmp.addRow':           ['Rij toevoegen', 'Add a row'],

  // ── run / staleness ──────────────────────────────────────────────────────
  'run.stale':            ['Instellingen gewijzigd — deze resultaten zijn van vóór die wijziging.',
                           'Settings changed — these results predate that change.'],
  'run.fresh':            ['Resultaten horen bij de huidige instellingen.',
                           'Results match the current settings.'],
  'run.button':           ['Doorrekenen', 'Compute'],
  'run.busy':             ['Bezig met rekenen…', 'Computing…'],
  'run.changes':          ['{n} wijziging(en) nog niet doorgerekend', '{n} change(s) not yet computed'],
  'run.undo':             ['Wijzigingen terugdraaien', 'Undo changes'],

  // ── the error screen (gr_errorScreen / f_setErrorScreen / button_errorOK) ─
  'err.title':            ['De engine weigert deze instelling', 'The engine refuses this setting'],
  'err.zeroCapacity':     ['Contractcapaciteit voor afname staat op 0 kW. Deze aansluiting heeft vraag, ' +
                           'dus met 0 kW kan er niets doorgerekend worden. Zet de schuif hoger dan 0.',
                           'Contracted delivery capacity is 0 kW. This connection has demand, so nothing ' +
                           'can be computed at 0 kW. Move the slider above 0.'],

  // ── honesty ──────────────────────────────────────────────────────────────
  'honest.blocked':       ['Werkt nog niet', 'Not wired yet'],
  'honest.why':           ['Waarom niet', 'Why not'],
  'honest.filler':        ['Verzonnen getal', 'Invented number'],
  'honest.coverage':      ['{live} van de {total} bedieningen werken in LUX 2.0',
                           '{live} of the {total} controls work in LUX 2.0'],
  'honest.stub':          ['Skelet: deze bediening verandert geen model.',
                           'Skeleton: this control changes no model.'],

  // ── info / search ────────────────────────────────────────────────────────
  'info.open':            ['Toelichting', 'About this chart'],
  'search.placeholder':   ['Zoek een grafiek of instelling', 'Search a chart or setting'],
  'search.none':          ['Niets gevonden', 'Nothing found'],
  'a11y.modeTabs':        ['Resultaatsoort', 'Result kind'],
  'a11y.chartTabs':       ['Grafiek', 'Chart'],
  'a11y.boardRegion':     ['Grafiekbord', 'Chart board'],
}

let lang = 'nl'
const listeners = new Set()

export function setLang(l) {
  if (!LANGS.includes(l) || l === lang) return
  lang = l
  document.documentElement.setAttribute('lang', l)
  for (const fn of listeners) fn(l)
}
export function getLang() { return lang }
export function onLang(fn) { listeners.add(fn); return () => listeners.delete(fn) }

/** t('kpi.imported') -> 'Geïmporteerd'. An unknown key returns itself in brackets, and warns. */
export function t(key) {
  const row = S[key]
  if (!row) { console.warn('[i18n] missing key:', key); return '[' + key + ']' }
  return row[lang === 'en' ? 1 : 0]
}

/** tf('board.count', {n: 3, total: 14}) — the only interpolation form the table uses. */
export function tf(key, vars) {
  let s = t(key)
  for (const k of Object.keys(vars)) s = s.split('{' + k + '}').join(String(vars[k]))
  return s
}

export const KEYS = Object.keys(S)
