# "Dit beeld is verouderd" — vijf ontwerpen naast elkaar (issue #140)

## Waar dit over gaat

Wie een schuif in de linkerkolom verzet, verandert de **modelstaat**, maar niet het **beeld**. De
grafieken rechts blijven het laatst gesimuleerde jaar tekenen tot *Jaar simuleren* is ingedrukt; alleen
het kaartbeeld (View Live) loopt meteen mee. Een gebruiker die dat niet weet, leest die oude grafieken
alsof ze bij de nieuwe standen horen.

## Wat #160 al doet, en wat er dan nog over is

Issue #160 (PR #164/#166) heeft de rekenknop uit de resultatenkolom gehaald en er een eigen module van
gemaakt: [`../../calcbar/`](../../calcbar/), bovenaan het scherm, zichtbaar zodra er iets te simuleren
valt. Diezelfde PR heeft ook de **detectie** rechtgezet — `unrunIds` in `App.svelte`, de verzameling
bewerkingen waar het beeld nog geen jaarrun mee heeft gehad, die alleen door een voltooide run wordt
geleegd. Dat is nodig omdat `staged` de vraag niet kán beantwoorden: `onSliderCommit` stuurt een
losgelaten schuif meteen naar de motor en haalt hem in dezelfde beweging uit `stagedValues`, dus die
teller staat weer op 0 zodra je de knop loslaat.

Die twee dingen hoeven hier dus niet nog eens te gebeuren, en gebeuren hier ook niet. Wat overblijft is
de andere helft van dezelfde waarheid:

| | zegt | staat |
| --- | --- | --- |
| de rekenbalk (#160) | over de **invoer**: "er valt iets te simuleren" | boven in beeld, bij de knop |
| deze module (#140) | over het **beeld**: "wat je leest is van daarvóór" | op de grafieken zelf |

Beide lezen dezelfde `unrun` uit `App.svelte`, dus ze kunnen nooit iets anders zeggen over hoeveel er
open staat.

Wat in **alle vijf** hetzelfde blijft: de oude grafieken blijven volledig leesbaar, klikbaar, zoombaar
en verschuifbaar. Geen enkel ontwerp schermt iets af.

## De vijf ontwerpen

Start de app (`.\start-lux.ps1`) en hang `?stalechrome=<id>` aan de URL. Linksonder staat een picker die
live wisselt en de URL meeschrijft — de adresbalk is dus altijd de link die je doorstuurt.

| # | id | URL | wat het doet |
| - | --- | --- | --- |
| 0 | `baseline` | <http://localhost:5173/?stalechrome=baseline> | Nulmeting: niets op de grafieken, alleen de rekenbalk van #160. Zet de rest hiertegen af. |
| 1 | `badge` | <http://localhost:5173/?stalechrome=badge> | Amber label *Niet gesimuleerd* op de rand van de kaart, plus een amber randlijn. Het rustigste. |
| 2 | `veil` | <http://localhost:5173/?stalechrome=veil> | Het beeld wordt ontkleurd en gedempt; muis erover (of toetsfocus) maakt het weer scherp. |
| 3 | `banner` | <http://localhost:5173/?stalechrome=banner> | Amber strook boven de grafiek met de reden en een eigen *Jaar simuleren*-knop. Het luidste. |
| 4 | `watermark` | <http://localhost:5173/?stalechrome=watermark> | Schuine *VEROUDERD*-tekst over de grafiek, op 8 % dekking en klik-doorlatend. |
| 5 | `frame` | <http://localhost:5173/?stalechrome=frame> | Streepjeskader met een vlaggetje. Leunt op **vorm**, niet op kleur. |

Een onbekend id valt terug op `baseline` in plaats van de app te laten struikelen.

**Zo zie je het verschil:** open twee tabbladen met verschillende `?stalechrome=`, verzet in allebei
dezelfde schuif, en laat hem los zonder te simuleren.

### Waarop te letten bij het kiezen

- **`badge`** raakt niets aan de grafiek. Ook het makkelijkst te missen op een grote monitor.
- **`veil`** is van een afstand het duidelijkst en herstelt zichzelf zodra je kijkt — maar `filter` over
  een hele resultaatkolom is de duurste van de vijf om te tekenen.
- **`banner`** is niet te missen, duwt de grafiek ~44 px omlaag, en is het **enige** dat een tweede
  *Jaar simuleren*-knop toevoegt naast die van #160. Wie dit kiest, kiest daar dus voor.
- **`watermark`** verdwijnt bijna op druk gekleurde grafieken (Sankey, heatmap); daarom heeft dat
  ontwerp ook de amber randlijn.
- **`frame`** werkt als enige nog in grijstinten en op een beamer, en is daarmee de veiligste keus voor
  toegankelijkheid — maar zegt zonder het vlaggetje niet *waarom*.

## De bouw

Dezelfde driedeling als `components/calcbar/`, en om dezelfde reden: **module + contract + face**.

| bestand | wat het is |
| --- | --- |
| `StaleChrome.svelte` | de module: leest `unrun`, beslist of er iets te melden valt, en is het enige raakvlak met ResultsPanel |
| `types.ts` | het contract dat een face invult — `count`, `onrun`, en niets meer |
| `*Variant.svelte` | de vijf faces: markup en eigen CSS, één ontwerp per bestand |
| `variants.svelte.ts` | het lab: de registry, `?stalechrome=`, `FORCED_FACE` |
| `StaleChromePicker.svelte` | het lab: de keuzelijst linksonder |

`ResultsPanel` wikkelt zijn `.rc-result` in `StaleChrome` en geeft alleen `unrun`, `busy` en `onrun`
door — het weet niet welk ontwerp aanstaat en hoe dat eruitziet. Elk ontwerp hangt zijn eigen regels aan
`.stale-host[data-stale-face='<id>'][data-stale='yes']`, dus twee ontwerpen kunnen elkaar niet raken.

De schermlezer-melding staat één keer in `StaleChrome`, niet vijf keer: sluier, watermerk en kader
dragen hun signaal in vorm en kleur, en dat is voor een schermlezer niets.

Waarom dit onder `components/output/` staat en niet naast `calcbar/`: de rekenbalk is losgemaakt van de
resultatenkolom en zweeft nu vrij, terwijl dit juist die kolom versiert — de CSS mikt op `.rc-result`.
Het hoort dus bij wat het aankleedt.

## Eén ontwerp oogsten voor main

```bash
node tools/stalechrome-pick.mjs veil
```

Zelfde script en zelfde stappen als `tools/calcbar-pick.mjs` had. Het maakt de tak
`FrontendUIfixes_stale-veil`, zet `FORCED_FACE` op `'veil'`, gooit de andere vier faces en hun
registry-rijen weg, haalt de picker uit `App.svelte` en verwijdert zichzelf. Wat blijft: het gekozen
face, `types.ts`, `StaleChrome.svelte` en een registry met één rij.

Opties: `--branch <naam>` voor een eigen taknaam, `--no-branch` om alleen te bewerken, `--list` om te
zien wat er te kiezen valt. Het script weigert te draaien met een vuile werkmap.

Daarna:

```bash
npm run check --workspace frontend
```

> Let op: `CompanyPanel.svelte` (2×`oncommit`) en `EHubCard.svelte` (5× ongebruikte CSS) melden al
> fouten op `main`. Die staan los van deze tak.

Met de hand is het dezelfde ingreep: elk stuk dat het script aanraakt staat op zijn eigen regel met een
merk (`face-import:`, `face-row:`, `stalechrome:picker`), dus grep erop en gooi weg wat je niet kiest.
