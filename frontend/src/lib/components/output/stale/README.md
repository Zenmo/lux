# "Verouderd resultaat" — vijf ontwerpen naast elkaar (issue #140)

## Waar dit over gaat

Wie een schuif in de linkerkolom verzet, verandert de **modelstaat**, maar niet het **beeld**. De grafieken
rechts blijven het laatst doorgerekende jaar tekenen tot *Jaar doorrekenen* is ingedrukt; alleen het
kaartbeeld (View Live) loopt meteen mee. Een gebruiker die dat niet weet, leest die oude grafieken alsof ze bij
de nieuwe standen horen.

Deze tak doet twee dingen:

1. **De detectie klopt nu.** Zie hieronder — dit zat er echt naast, en het is de reden dat het probleem zo
   makkelijk te missen was.
2. **Vijf ontwerpen** die dat op verschillende manieren laten zien, elk op zijn eigen URL, zodat er iets te
   kiezen valt.

Wat in **alle vijf** hetzelfde blijft: de oude grafieken blijven volledig leesbaar, klikbaar, zoombaar en
verschuifbaar. Geen enkel ontwerp schermt iets af.

## Eerst de bug, want die deelt iedereen

`staged` — de teller in de rekenbalk — kon de vraag "is dit beeld nog van de huidige invoer?" niet
beantwoorden:

| moment                        | `staged` | modelstaat | beeld    | wat de rekenbalk zei                       |
| ----------------------------- | -------- | ---------- | -------- | ------------------------------------------ |
| schuif wordt **gesleept**     | 1        | oud        | oud      | "1 wijziging(en) nog niet doorgerekend" ✅ |
| schuif wordt **losgelaten**   | **0**    | **nieuw**  | **oud**  | "Toont het laatst doorgerekende resultaat" ❌ |
| na *Jaar doorrekenen*         | 0        | nieuw      | nieuw    | "Doorgerekend ✓"                            |

Die middelste rij is issue #140. `onSliderCommit` stuurt de losgelaten waarde meteen naar de motor
(`applyValues`, met `recompute=false`) en **haalt hem daarna uit `stagedValues`** — terecht, want hem nog eens
meesturen zou hem dubbel toepassen. Vanaf dat moment stond de teller weer op 0 en viel de rekenbalk terug op
zijn *ruststand*, die precies het tegenovergestelde suggereert van wat er aan de hand was.

`App.svelte` houdt die stand nu apart bij (`inputsChangedSinceRun`) en geeft hem als `stale` door aan
`ResultsPanel`. Uit gaat hij alleen bij een **verse volledige uitkomst**: *Jaar doorrekenen*, de twee
capaciteitsdeel-routes en het laden van een dataset. Er is ook een eigen zin voor die stand
(`rc.calc.staleApplied` — "Invoer gewijzigd, nog niet doorgerekend"), want zonder gestaagde wijzigingen valt er
niets meer te tellen.

Deze correctie zit in **elk** ontwerp, ook in de nulmeting.

## De vijf ontwerpen

Start de app (`.\start-lux.ps1`, of de dev-server op poort 5173) en hang `?variant=<id>` aan de URL.
Linksonder staat een schakelaar die live wisselt en de URL meeschrijft — de adresbalk is dus altijd de link
die je doorstuurt.

| # | id          | URL                                          | wat het doet                                                                 |
| - | ----------- | -------------------------------------------- | ---------------------------------------------------------------------------- |
| 0 | `baseline`  | <http://localhost:5173/?variant=baseline>    | Nulmeting: geen chrome, alleen de gecorrigeerde rekenbalk. Zet de rest hiertegen af. |
| 1 | `badge`     | <http://localhost:5173/?variant=badge>       | Amber label *Niet doorgerekend* op de rand van de kaart, plus een amber randlijn. Het rustigste. |
| 2 | `veil`      | <http://localhost:5173/?variant=veil>        | Het beeld wordt ontkleurd en gedempt; muis erover (of toetsfocus) maakt het weer scherp. |
| 3 | `banner`    | <http://localhost:5173/?variant=banner>      | Amber strook boven de grafiek met de reden en een eigen *Jaar doorrekenen*-knop. Het luidste. |
| 4 | `watermark` | <http://localhost:5173/?variant=watermark>   | Schuine *VEROUDERD*-tekst over de grafiek, op 8 % dekking en klik-doorlatend.  |
| 5 | `frame`     | <http://localhost:5173/?variant=frame>       | Streepjeskader met een vlaggetje. Leunt op **vorm**, niet op kleur.            |

Een onbekend id valt terug op `baseline` in plaats van de app te laten struikelen.

**Zo zie je het verschil:** open twee tabbladen met verschillende `?variant=`, verzet in allebei dezelfde
schuif, en laat hem los zonder door te rekenen.

### Waarop te letten bij het kiezen

- **`badge`** raakt niets aan de grafiek. Ook het makkelijkst te missen op een grote monitor.
- **`veil`** is van een afstand het duidelijkst en herstelt zichzelf zodra je kijkt — maar `filter` over een
  hele resultaatkolom is de duurste van de vijf om te tekenen.
- **`banner`** is niet te missen en duwt de grafiek ~44 px omlaag. Dat is de prijs.
- **`watermark`** verdwijnt bijna op druk gekleurde grafieken (Sankey, heatmap); daarom heeft die variant ook
  de amber randlijn.
- **`frame`** werkt als enige nog in grijstinten en op een beamer, en is daarmee de veiligste keus voor
  toegankelijkheid — maar zegt zonder het vlaggetje niet *waarom*.

## De bouw

```
frontend/src/lib/staleVariants.svelte.ts                     registry + ?variant= + FORCED_VARIANT
frontend/src/lib/components/output/stale/
    StaleChrome.svelte                                       het ENIGE raakvlak met ResultsPanel
    BadgeVariant.svelte  VeilVariant.svelte  BannerVariant.svelte
    WatermarkVariant.svelte  FrameVariant.svelte             één ontwerp per bestand, markup + eigen CSS
    StaleVariantSwitcher.svelte                              het harnas; gaat niet mee naar main
```

`ResultsPanel` wikkelt zijn `.rc-result` in `StaleChrome` en geeft alleen `stale`, `count` en `oncalculate`
door — het weet niet welk ontwerp aanstaat en hoe dat eruitziet. Elk ontwerp hangt zijn eigen regels aan
`.stale-host[data-stale-variant='<id>'][data-stale='yes']`, dus twee ontwerpen kunnen elkaar niet raken.

De schermlezer-melding staat één keer in `StaleChrome`, niet vijf keer: sluier, watermerk en kader dragen hun
signaal in vorm en kleur, en dat is voor een schermlezer niets.

## Eén ontwerp oogsten voor main

```bash
node tools/pick-stale-variant.mjs veil
```

Dat maakt de tak `FrontendUIfixes_stale-veil`, zet `FORCED_VARIANT` op `'veil'`, gooit de andere vier
componenten en hun registry-rijen weg, haalt de schakelaar uit `App.svelte` en verwijdert zichzelf. Wat blijft:
het gekozen ontwerp, `StaleChrome.svelte` en een registry met één rij.

Opties: `--branch <naam>` voor een eigen taknaam, `--no-branch` om alleen te bewerken, `--list` om te zien wat
er te kiezen valt. Het script weigert te draaien met een vuile werkmap.

Daarna:

```bash
npm run check --workspace frontend
```

> Let op: `CompanyPanel.svelte` (2×`oncommit`) en `EHubCard.svelte` (5× ongebruikte CSS) melden al fouten op
> `main`. Die staan los van deze tak.

Met de hand is het dezelfde ingreep: elk stuk dat het script aanraakt staat op zijn eigen regel met een merk
(`variant-import:`, `variant-row:`, `stale-variants:switcher`), dus grep erop en gooi weg wat je niet kiest.
