// Content-register voor het ⓘ-info-systeem (docs/ui STAP 3). Drie niveaus per grafiek/kaart:
//   what   — één zin: WAT de grafiek toont.
//   read   — HOE je hem leest (assen, tekens, definities).
//   source — HERKOMST + GETROUWHEID: welke AnyLogic Chart*-agent, en wat faithful vs. gereconstrueerd is.
//
// De teksten zijn bewust CONSERVATIEF en verifieerbaar: ze beschrijven wat de code mechanisch doet en waar de
// data vandaan komt (uit spike/PHASE2_RESULTS.md + docs/ui/STAGE1_VERTICAL_SLICE.md), en verzinnen GEEN
// fysica-interpretaties. Concept ter review door Auke — pas de copy gerust aan; de structuur (3 niveaus) staat los.

export interface ChartInfo {
  readonly what: string
  readonly read: string
  readonly source: string
}

export const CHART_INFO: Readonly<Record<string, ChartInfo>> = {
  kpiSummary: {
    what: 'De kerngetallen van de doorgerekende situatie: totale productie en verbruik, import en export over de gebiedsgrens, en twee dekkingsmaten.',
    read: 'Zelfconsumptie = welk deel van de eigen opwek direct in het gebied wordt gebruikt. Zelfvoorziening = welk deel van het verbruik door eigen opwek wordt gedekt, over ALLE energiedragers (dezelfde maat als de AnyLogic-kaart Zelfvoorzienendheid); Productie en Verbruik hierboven zijn alleen elektriciteit, Import en Export alle dragers — zie het dossier "Verbruik definitie". Balanssluiting is een controle: import + productie − (export + verbruik + Δopslag) hoort ≈ 0 te zijn.',
    source: 'AnyLogic ChartKPISummary. Faithful: dezelfde getallen en dezelfde balansformule die de parity-harness tegen de golden master controleert (tolerantie 1e-6).',
  },
  balans: {
    what: 'De netto-elektriciteitsstroom over de gebiedsgrens, per kwartier over het hele jaar (35.040 stappen).',
    read: 'Onder nul = teruglevering aan het net (overschot). Boven nul = afname van het net (tekort). De jaarintegraal van de kromme is gelijk aan export − import.',
    source: 'AnyLogic ChartBalans. Faithful: de ruwe kwartier-balansreeks uit de engine; in de grafiek per 3 uur gebucket op de grootste |waarde|, zodat de piekrichting behouden blijft.',
  },
  profielen: {
    what: 'Productie versus verbruik over een representatieve zomer- en winterweek (672 kwartieren per week), desgewenst ingezoomd op één dag.',
    read: 'Doorgetrokken lijn = productie, streeplijn = verbruik. Het zijn dezelfde week-slices die de AnyLogic-UI toont, zodat zomer- en winterpatroon vergelijkbaar zijn. Zet Resolutie op Dag om één van de 7 dagen te zien: dat is dezelfde reeks, 96 kwartieren in plaats van 672 — geen gemiddelde en geen herberekening. De dag wordt geteld vanaf het begin van de slice; de payload noemt de kalenderdatum van die week niet, dus staat er "Dag 1..7" en geen weekdagnaam.',
    source: 'AnyLogic ChartProfielen. Faithful: de kwartier-reeksen komen rechtstreeks uit de engine; de dag-inzoom is zuivere herindexering van die reeks. Nog NIET gebouwd: "Alle energiedragers" — gemeten in de payload heeft alleen elektriciteit een tijdreeks, de andere dragers hebben alleen jaartotalen en maandwaarden, dus er is niets per kwartier om per drager te stapelen.',
  },
  apparaten: {
    what: 'De elektriciteitsstromen uitgesplitst per apparaat: het jaartotaal (MWh) van elk actief elektrisch apparaat, gesplitst in verbruik en opwek/teruglevering.',
    read: 'Elke staaf is het jaartotaal van één apparaatstroom (bv. basisverbruik, opladen EVs, opwek zon/wind). Links de verbruikers, aparte kleur voor opwek/teruglevering. Alleen elektrische stromen — net als de elektriciteits-uitsplitsing van het origineel.',
    source: 'AnyLogic ChartProfielen (f_addElectricityFlows_Year). Faithful: de jaartotalen komen uit de per-apparaat-accumulatoren van de engine (am_assetFlowsAccumulators_kW); de labels en de verbruik/opwek-indeling zijn de UI_Results-constanten verbatim. Kleuren zijn het LUX-palet.',
  },
  aansluitingen: {
    what: 'Per grid-aansluiting (GridConnection): productie, verbruik, import en export over het jaar, met de piekvermogens.',
    read: 'Klik een kolomkop om te sorteren; filter op naam of type; exporteer als CSV. Let op: import/export is hier de BRUTO-stroom per aansluiting — de som is groter dan het gebied-totaal, want dat is de genette grensstroom. Boven de tabel staan de import- en exportstaven van het gebied; die kunnen ook per periode worden gesplitst (zomer-/winterweek, dag/nacht, week/weekend). Die splitsing bestaat alleen voor elektriciteit — zie de bronregel. De tabel zelf splitst niet mee: die blijft over het hele jaar.',
    source: 'AnyLogic ChartBars. Faithful: de per-aansluiting KPI’s uit de engine, alleen over de actieve aansluitingen — net als de golden-master-dump (gepauzeerde GC’s tellen niet mee). De periode-splitsing is client-side uit de jaarreeks van de grensstroom gesneden; dat dat mag is gemeten en niet aangenomen: de positieve kwartieren tellen exact op tot het importgetal en de negatieve exact tot het exportgetal van de Jaar-weergave, en de periodegrenzen (dag = 06:15 t/m 18:00, weekend = zaterdag en zondag, piekweek = 168 uur rond het jaarextreem) zijn teruggemeten uit de duurkrommes die de engine zelf levert. Voor gas, diesel & benzine, warmte en waterstof bestaat geen tijdreeks, dus wordt daar geen splitsing getoond in plaats van een geschatte verdeling.',
  },
  netbelasting: {
    what: 'De belastingduurkromme van het gebied: alle kwartierwaarden gesorteerd van piekafname (links) naar piekteruglevering (rechts).',
    read: 'Kies de periode (jaar / seizoen / dag-nacht / week). De rode lijn is de gecontracteerde capaciteitsgrens (gestreept = geschat). Hoe vlakker de kromme, hoe gelijkmatiger de belasting over de tijd.',
    source: 'AnyLogic ChartNetbelasting. Faithful: dezelfde ELECTRICITY-balansreeks als de jaarbalans, via de geporte J_LoadDurationCurves; ≤2000 punten met behoud van de eindpunten (de pieken).',
  },
  batteries: {
    what: 'De laadtoestand (SOC) van alle batterijen in het gebied samen: over het jaar en in de piekweken, met de totale capaciteit, het aantal laadcycli en een geschatte levensduur.',
    read: 'SOC = opgeslagen energie gedeeld door de totale batterijcapaciteit (0–100%). De week-weergaven tonen de week rond de hoogste invoedingspiek (zomer) resp. afnamepiek (winter), met het netto vermogen en de capaciteitsgrens van de aansluiting. Cycli = geladen energie ÷ capaciteit. Zonder batterijen in het scenario is deze kaart leeg — dat is correct.',
    source: 'AnyLogic ChartBatteries. Faithful: SOC-reeksen, piekweek-keuze, cycli en het datumlabel zijn exacte engine-waarden/-logica; de levensduur is de rainflow-berekening verbatim geport, inclusief de bewuste bug-compatibiliteit (deling door de rainflow-cyclustelling, niet door de jaarcycli). Kleuren zijn het LUX-palet.',
  },
  co2: {
    what: 'De CO₂-uitstoot die het gebied veroorzaakt door energie-import: per maand en per energiedrager, met het jaartotaal in ton.',
    read: 'Kies een drager of “Totaal”. Alleen import telt (teruglevering vermindert de uitstoot niet). Elektriciteit gebruikt het uurlijkse emissieprofiel van de stroommix; de andere dragers een vaste life-cycle-factor per kWh (bv. gas 0,244 kg/kWh). Bij “Totaal” kan de maandweergave gewisseld worden naar de verdeling over de dragers.',
    source: 'AnyLogic ChartCO2. Faithful: de maand-bucketing, de import-only-regel en de factoren (life-cycle-catalogus + uurprofiel) zijn verbatim geport; warmte telt alleen mee bij echte warmtenet-levering. Niet geport: de vergelijkpijlen met de vorige run (headless is er geen vorige run) en de “custom CO₂”-toevoegingen (in de demo’s altijd leeg). Kleuren zijn het LUX-palet, in dezelfde drager-toewijzing als de sankey.',
  },
  energyCosts: {
    what: 'De energiekosten van het gebied per jaar en per maand: importkosten, exportopbrengst en het netto verschil, per energiedrager of als totaal.',
    read: 'Kies een drager of “Totaal”. Import kost geld (day-ahead-stroomprijs of catalogusprijs per drager, plús energiebelasting en btw); export levert de kale energieprijs op (zonder belasting en btw — zoals het origineel rekent). De lijn is het netto maandbedrag op de rechteras.',
    source: 'AnyLogic ChartEnergyCosts. Faithful: de maandberekening is verbatim geport — energiebelasting één keer per drager uit de jaarimport (de staffel/bracket van de L4-catalogus), elektriciteit per kwartier tegen de day-ahead-prijs, btw alleen op import. De vaste belastingvermindering (€ 524,95/jaar) past het origineel nergens toe — hier dus ook niet. Kleuren zijn het LUX-palet.',
  },
  capexOpex: {
    what: 'De investerings- (CAPEX) en exploitatiekosten (OPEX) van de energie-assets in het gebied, per jaar en over de levensduur.',
    read: 'Kies een asset-type of “Totaal”. CAPEX per jaar = aanschafkosten gedeeld door de catalogus-levensduur; OPEX per jaar = onderhoud per kW plus per stuk. Bij “Totaal” rekent alles met een vaste levensduur van 20 jaar, zodat de totalen over dezelfde periode gaan — een bewuste keuze van het origineel.',
    source: 'AnyLogic ChartCAPEXAndOPEX. Faithful: de formules en de kostencatalogus (CAPEX/OPEX/levensduur per asset-type, L4.2 token-identiek aan de bron) zijn verbatim; btw wordt — net als in het origineel — niet toegepast. Geen grafiek in het origineel, alleen deze kengetallen.',
  },
  connectionCosts: {
    what: 'De netbeheerkosten van één aansluiting per jaar: fysieke aansluiting, vast contract, transportkosten en maandpiek-kosten, volgens het ENEXIS-tariefblad 2025.',
    read: 'Klik eerst een aansluiting op de kaart — deze grafiek bestaat (net als in het origineel) alleen op aansluiting-niveau. Transport rekent alleen over geleverde kWh (teruglevering is gratis transport); de piekkosten gaan over het maandmaximum van de afname. In de maandgrafiek zijn fysiek en contract het jaarbedrag gedeeld door 12.',
    source: 'AnyLogic ChartConnectionCosts. Faithful: de tariefmotor is de byte-identieke J_GridOperatorTariffsEnexis_2025 (L4.1); de maand-bucketing en componenten zijn verbatim. Woonwijk (LIANDER) heeft géén tariefblad — de grafiek wordt daar, exact als in het origineel, niet ondersteund. Kleuren zijn het LUX-palet.',
  },
  totalCosts: {
    what: 'Het totale kostenplaatje van één aansluiting per jaar: energiekosten + netaansluitingskosten + CAPEX & OPEX, met de verdeling als taartdiagram.',
    read: 'Klik eerst een aansluiting op de kaart. De drie posten zijn dezelfde berekeningen als de andere drie kosten-grafieken, maar dan voor die ene aansluiting; het taartdiagram toont hun aandeel in het totaal.',
    source: 'AnyLogic ChartTotalCosts. Faithful: de sommatie (inclusief volgorde) is verbatim; vereist het ENEXIS-tariefblad, dus niet beschikbaar in de woonwijk (LIANDER) — zoals het origineel. Kleuren zijn het LUX-palet in plaats van mediumSeaGreen/deepPink/darkOrange.',
  },
  // Z2 (Svelte-in-de-AnyLogic-volgorde): het origineel zet naast ELKE grafiektitel een ⓘ. Deze twee kaarten
  // hadden er nog geen; de tekst hieronder zegt alleen wat de code aantoonbaar doet (bron: de registerregels in
  // lib/results.ts en de geporte functies die daar genoemd staan) — er wordt niets bijverzonnen.
  gto: {
    what: 'Hoeveel transportcapaciteit het gebied als ÉÉN groep nodig heeft (de groepstransportopgave, GTO), naast de som van de losse pieken, de gelijktijdige piek en de gecontracteerde capaciteit — voor afname en voor teruglevering.',
    read: 'De GTO is de opgave die uit de duurkromme van de groep volgt. Het verschil met “som losse pieken” is de winst door gelijktijdigheid: niet iedereen piekt op hetzelfde moment, dus de groep heeft minder aansluitvermogen nodig dan de leden bij elkaar opgeteld.',
    source: 'AnyLogic ChartGTO (f_setGTOBarChart_noOriginalRapidRun). Faithful: de negen getallen komen uit het /results.gto-blok van de engine, in de model-scope waarin het gebied één groep is. Er is op modelniveau geen baseline-run, dus de vergelijking met een “originele” run die het origineel dan toont, bestaat hier niet — precies het geval dat deze grafiek tekent.',
  },
  gelijktijdigheid: {
    what: 'De elektriciteitsbalans over het jaar: opwek, import en export naast elkaar — hoeveel van de eigen opwek gelijktijdig in het gebied zelf terechtkomt en hoeveel het net op gaat.',
    read: 'Vergelijk de opwek-staaf met de export-staaf: wat niet geëxporteerd wordt, is in het gebied zelf gebruikt op het moment dat het werd opgewekt. Klantlevering staat getrouw op 0 — zie de bronregel hieronder.',
    source: 'AnyLogic ChartGelijktijdigheid (f_setElectricityBalanceChartYear). Faithful: de vier jaartotalen en de batterij-vlag komen uit het /results.gelijktijdigheid-blok. De teller “klantlevering” vult de engine alleen in het live-stappad en nooit in de jaarloop (EnergyCoop.java:793); die 0 is bewaard brongedrag, geen ontbrekende meting.',
  },
  sankey: {
    what: 'De jaarlijkse energiestromen van bron naar verbruik per drager: zelfconsumptie, import per drager en export.',
    read: 'Elke band is dikte-evenredig aan de stroom in MWh. Alleen stromen boven 0,001 MWh worden getekend (dezelfde drempel als AnyLogic).',
    source: 'AnyLogic ChartSankey. Faithful: de stroom-waarden zijn exacte engine-getters met dezelfde drempel en dezelfde actieve-drager-guards. De kleuren zijn het LUX-palet (niet de oorspronkelijke AnyLogic-kleuren) — alleen de vorm/kleur is anders, de waarden zijn faithful.',
  },
}
