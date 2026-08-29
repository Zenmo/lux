# Kengetallen — vier ontwerpen × twee plekken (issue #150)

Deze branch (`FrontendUIfixes_kengetallen`) laat het kengetallen-blok bij de grafieken in **acht**
uitvoeringen zien, zodat er gekozen kan worden voordat er iets in `main` landt. Er verandert niets aan de
getallen zelf: elke uitvoering leest exact dezelfde rijen uit `ResultsPanel`, dus wat je vergelijkt is puur
vorm en plek.

> **De klacht die dit oplost** (issue #150): *"in certain views and graphs, there is a list of key
> figures/kengetallen. However, I feel like I need to search for them or I do not notice them immediately
> when I open a chart/view."* Het blok ontbreekt dus niet — het is te licht om op te vallen.

## Twee losse keuzes

**Vorm** (vier ontwerpen) en **plek** (boven of onder de grafiek) staan los van elkaar. Dat is met opzet:
boven-of-onder geldt voor álle vier de ontwerpen, dus het hoort geen eigenschap van één ervan te zijn. Elke
combinatie is te bekijken, en de schakelaar heeft er twee knoppenrijen voor.

| Vorm | As | Wat het doet |
|---|---|---|
| **Huidig** | — | Zoals het nu in `main` staat: dunne regels in twee kolommen. De controle. |
| **Paneel** | *gewicht* | Zelfde regels, maar op een eigen vlak met rand en accentstreep — het blok wordt een object in plaats van tekst. |
| **Kaarten** | *vorm* | Elk kengetal een eigen kaartje met groot cijfer, zoals `KpiCard` in het scope-paneel. |
| **Balk** | *dichtheid* | Eén lage band, label boven getal, naast elkaar in plaats van onder elkaar. |

| Plek | Wat het doet |
|---|---|
| **Onder** | Waar het blok vandaag staat: je leest het nadat je de grafiek hebt gezien. |
| **Boven** | De getallen liggen op de route die je toch al aflegt, dus je hoeft er niet naar te zoeken. |

## Kijken

Start de app zoals altijd en zet `?kf=<vorm>-<plek>` achter het adres. De poort hangt af van hoe je start:
**5175** via `start-lux.bat`, **5173** via `npm run dev`.

```
http://localhost:5175/?kf=current-below     de controle
http://localhost:5175/?kf=current-above
http://localhost:5175/?kf=panel-below
http://localhost:5175/?kf=panel-above
http://localhost:5175/?kf=cards-below
http://localhost:5175/?kf=cards-above
http://localhost:5175/?kf=strip-below
http://localhost:5175/?kf=strip-above
```

Er zit ook een schakelaar linksonder over de kaart, met een rij **Vorm** en een rij **Plek**: daarmee wissel
je **zonder herladen**, op dezelfde grafiek en dezelfde getallen. Dat is de eerlijkste vergelijking die er
is — twee tabbladen naast elkaar tonen twee verschillende momenten van de app, deze knoppen tonen hetzelfde
moment in een ander jasje. Elke wissel schrijft `?kf=<vorm>-<plek>` in de adresbalk, dus het adres in de
balk is altijd de deelbare link.

De keuze blijft in `localStorage` staan, maar een `?kf=` in de URL wint daar altijd van — anders opent een
gedeelde vergelijkings-link bij de ontvanger in de verkeerde stand. De korte namen uit de eerste ronde
(`?kf=cards`, `?kf=strip`, …) blijven werken en wijzen naar de combinatie die ze toen betekenden.

**Waar je het blok ziet.** Niet elke grafiek levert kengetallen; `kfRows` in `ResultsPanel` vult ze per
grafiek. De rijkste vullingen zitten bij **Profielen → Import/Export**, **Profielen → Verbruik/Productie**,
**Net → Duurkromme** en de twee kostengrafieken. Een grafiek zonder kengetallen tekent, in elke uitvoering,
niets — dat is geen fout.

## Wat het aan hoogte kost

Gemeten in de rechterrail (410 px binnenwerk), dark theme, op twee grafieken: **Profielen →
Verbruik/Productie** (4 kengetallen, korte namen) en **Net → Duurkromme** (8 kengetallen, lange namen).
De verticale ruimte is de echte prijs van dit ontwerp — de rail is de schaarste in dit scherm. De plek
verandert de hoogte niet, alleen de leesvolgorde, dus deze tabel geldt voor allebei.

| Vorm | 4 kengetallen | 8 kengetallen |
|---|---:|---:|
| Huidig | 70 px | 142 px |
| Balk | 76 px | 143 px |
| Paneel | 102 px | 198 px |
| Kaarten | 147 px | 258 px |

Twee dingen om te zien in die tabel. **Balk** kost bijna niets extra ten opzichte van nu, en boven de
grafiek staat hij toch als eerste in beeld — de goedkoopste ingreep van de drie. En **Kaarten** kost op de
duurkromme 116 px meer dan nu; dat is ongeveer een kwart van een grafiekhoogte die de gebruiker moet
scrollen, en boven de grafiek duwt het de grafiek even ver naar beneden.

Op de duurkromme (8 lange labels naast elkaar) breken de labels in **Balk** naar twee regels. Dat is waarom
die rij daar bijna gelijk uitkomt met Huidig: de band is op zijn best bij een handvol korte namen en wordt
op een kengetal-rijke grafiek gewoon een tweede blok. Meeweegpunt, geen fout.

## De leesknoppen blijven bij de grafieken (#166)

Staande regel: **de analyseknoppen (aflezen / zoomen / verschuiven) horen bij de grafieken zelf.** #166
regelt dat door ze uit de flow te tillen en op de titelregel van de eerste grafiek te zetten, maar alleen
als `.rc-body` met een grafiekpaneel begint:

```css
.rc-canvas:has(> .rc-body > .rc-panelblock:first-child) > .rc-tools { position: absolute; … }
```

**Daarom hangt het blok op plek `above` bóven `.rc-canvas`, niet als eerste kind van `.rc-body`.** Die
tweede opzet leek logisch en was fout: `.rc-body` opende dan niet meer met een paneel, de `:has()` matchte
niet, en de knoppen vielen terug naar een eigen regel *boven* de kengetallen — los van de grafieken waar ze
bij horen. Eén niveau hoger opgehangen klopt alles: de kengetallen staan bovenaan, de canvas eronder begint
weer met een paneel, en de knoppen zitten op de titelregel van de eerste grafiek — onder de kengetallen.

De volgorde in de kolom is daarmee op élke plek dezelfde en klopt met de regel:

| plek | volgorde in de resultatenkolom |
|---|---|
| `below` | grafiektitel → **leesknoppen op de eerste grafiek** → grafieken → kengetallen |
| `above` | grafiektitel → kengetallen → **leesknoppen op de eerste grafiek** → grafieken |

Gemeten in de draaiende app: in alle acht de combinaties staat `.rc-tools` op de titelregel van de eerste
`.rc-panelblock`, en op `above` begint hij precies 10 px (de gap van `.rc-result`) onder het kengetallen-blok.

## Eén combinatie naar `main`

```bash
bash tools/kf-promote.sh cards-above
```

Dat maakt branch `FrontendUIfixes_kengetallen-cards-above` met **alleen** dat ontwerp op die plek: het
ontwerp-bestand wordt `KeyFigures.svelte` met de plek in zijn `homePlace`-default gebakken, en de map `kf/`,
de registry, de schakelaar en deze notitie verdwijnen. Eén commit, klaar om te pushen en te mergen.
`bash tools/kf-promote.sh --list` toont alle acht namen.

`ResultsPanel` wordt daarbij **niet** aangeraakt — ook niet voor een combinatie die boven de grafiek staat.
Dat is de reden dat de plek een prop is en geen tak in `ResultsPanel`: het blok wordt op beide plekken
aangeroepen en de component tekent alleen in de zijne. Een promotie is daardoor een verplaatsing van
bestanden plus één gewijzigde default, niet een herschrijving van de grafiekcomponent.

## Wat waar staat

| Bestand | Rol | Overleeft promotie? |
|---|---|---|
| `frontend/src/lib/components/output/keyFigures.ts` | `KfRow` en `KfPlace` — de vorm van een kengetal | ja |
| `frontend/src/lib/components/output/KeyFigures.svelte` | de wissel; ná promotie het gekozen ontwerp zelf | ja (vervangen) |
| `frontend/src/lib/components/output/kf/Kf*.svelte` | de vier ontwerpen, elk met eigen markup en CSS | nee |
| `frontend/src/lib/kfVariant.svelte.ts` | registry + `?kf=`-afhandeling | nee |
| `frontend/src/lib/components/output/KfVariantSwitcher.svelte` | de zwevende schakelaar | nee |
| `tools/kf-promote.sh` | draait één combinatie uit naar een eigen branch | nee (blijft op deze branch) |

Het oude ontwerp stond als `.rc-kf` in het stijlblok van `ResultsPanel`. Dat kón daar niet blijven: Svelte
scopeert CSS per component, dus stijl in de ouder raakt de markup van het kind niet meer. Hij staat nu
ongewijzigd — tot en met de 14 px kolomruimte die niet op de 4 px-schaal ligt — in `kf/KfCurrent.svelte`.
Dat is expres: een vergelijking waarin ook de controle "even opgeknapt" is, meet niets.

Alle vier blijven binnen de huisstijl (`lux-tokens.css`): alleen `var(--lux-*)`, de huishoek
(rechtsboven vierkant), niets kleiner dan 12 px, en kleur nooit als enige betekenisdrager.

## Wat hier niet in zit

Het kengetallen-blok van de **grafieken** is aangepakt, want daar gaat de klacht over. De `KpiCard`-rasters
in `ScopePanel` en `CompanyPanel` zijn ongemoeid gelaten: die vallen al op (grote cijfers op eigen kaarten)
en vormen juist het ijkpunt waar de vorm *Kaarten* naartoe beweegt. Als na de keuze blijkt dat die twee
panelen mee moeten bewegen, is dat een tweede, kleinere stap.

Een vijfde ontwerp, **Uitgelicht** (het eerste kengetal groot, de rest compact ernaast), stond in de eerste
ronde in deze lijst en is er op verzoek uit gehaald. Het staat nog in de geschiedenis van deze branch.
