# Kengetallen — vijf ontwerpen naast elkaar (issue #150)

Deze branch (`FrontendUIfixes_kengetallen`) laat het kengetallen-blok onder de grafieken in **vijf**
uitvoeringen zien, zodat er gekozen kan worden voordat er iets in `main` landt. Er verandert niets aan de
getallen zelf: elk ontwerp leest exact dezelfde rijen uit `ResultsPanel`, dus wat je vergelijkt is puur vorm.

> **De klacht die dit oplost** (issue #150): *"in certain views and graphs, there is a list of key
> figures/kengetallen. However, I feel like I need to search for them or I do not notice them immediately
> when I open a chart/view."* Het blok ontbreekt dus niet — het is te licht om op te vallen.

## Kijken

Start de app zoals altijd en zet `?kf=<ontwerp>` achter het adres. De poort hangt af van hoe je start:
**5175** via `start-lux.bat`, **5173** via `npm run dev` — hieronder staat 5175, pas hem aan als je de
tweede route neemt.

| Adres | Ontwerp | Wat het anders doet |
|---|---|---|
| <http://localhost:5175/?kf=current> | **Huidig** | Zoals het nu in `main` staat. De controle. |
| <http://localhost:5175/?kf=panel> | **Paneel** | *Gewicht* — zelfde regels, maar op een eigen vlak met rand en accentstreep. |
| <http://localhost:5175/?kf=cards> | **Kaarten** | *Vorm* — elk kengetal een eigen kaartje met groot cijfer, zoals `KpiCard` in het scope-paneel. |
| <http://localhost:5175/?kf=hero> | **Uitgelicht** | *Hiërarchie* — het eerste getal groot, de rest compact ernaast. |
| <http://localhost:5175/?kf=strip> | **Balk boven** | *Positie* — een band bóven de grafiek in plaats van tekst eronder. |

Er zit ook een schakelaar linksonder over de kaart: daarmee wissel je van ontwerp **zonder herladen**, op
dezelfde grafiek en dezelfde getallen. Dat is de eerlijkste vergelijking die er is — twee tabbladen naast
elkaar tonen twee verschillende momenten van de app, deze knop toont hetzelfde moment in een ander jasje.
Elke wissel schrijft `?kf=<id>` in de adresbalk, dus het adres in de balk is altijd de deelbare link.

De keuze blijft in `localStorage` staan, maar een `?kf=` in de URL wint daar altijd van — anders opent een
gedeelde vergelijkings-link bij de ontvanger in de verkeerde stand.

**Waar je het blok ziet.** Niet elke grafiek levert kengetallen; `kfRows` in `ResultsPanel` vult ze per
grafiek. De rijkste vullingen zitten bij **Profielen → Import/Export**, **Profielen → Verbruik/Productie**,
**Netbelasting → Duurkromme** en de twee kostengrafieken. Een grafiek zonder kengetallen tekent, in elke
variant, niets — dat is geen fout.

## De vier voorstellen vallen elk op een andere as aan

Dat is met opzet: vijf smaakverschillen leveren geen keuze op, vier verschillende *mechanismen* wel.

- **Paneel** — de kleinste ingreep. Het blok wordt een object in plaats van tekst die in de grafiek
  doorloopt. Geen enkele leesgewoonte verandert; ook de kleinste sprong in opvallendheid.
- **Kaarten** — de grootste sprong, en tegelijk de meest *consistente*: `ScopePanel` en `CompanyPanel` tonen
  hun kengetallen al zo, via `KpiCard`. Deze variant trekt het grafiekblok naar diezelfde vormtaal. Kost wel
  de meeste verticale ruimte.
- **Uitgelicht** — één groot getal trekt de blik en sleept de rest mee. Leest de bestaande, met de hand
  gekozen volgorde van `kfRows` als een rangorde, dus geen enkele grafiek hoeft iets aan te leveren.
- **Balk boven** — legt de getallen op de route die je toch al aflegt in plaats van ze zwaarder te maken. De
  meest directe lezing van *"I need to search for them"*, en de enige variant die de leesvolgorde verandert.

### Wat het aan hoogte kost

Gemeten in de rechterrail (410 px binnenwerk), dark theme, op twee grafieken: **Profielen →
Verbruik/Productie** (4 kengetallen, korte namen) en **Net → Duurkromme** (8 kengetallen, lange namen).
De verticale ruimte is de echte prijs van dit ontwerp — de rail is de schaarste in dit scherm.

| Ontwerp | 4 kengetallen | 8 kengetallen | Plek |
|---|---:|---:|---|
| Huidig | 70 px | 142 px | onder |
| Balk boven | 76 px | 143 px | **boven** |
| Paneel | 102 px | 198 px | onder |
| Uitgelicht | 108 px | 222 px | onder |
| Kaarten | 147 px | 258 px | onder |

Twee dingen om te zien in die tabel. **Balk boven** kost bijna niets extra en staat toch als eerste in
beeld — de goedkoopste ingreep van de vier. En **Kaarten** kost op de duurkromme 116 px meer dan nu; dat is
ongeveer een kwart van een grafiekhoogte die de gebruiker moet scrollen.

Op de duurkromme (8 lange labels naast elkaar) breken de labels in **Balk boven** naar twee regels. Dat is
waarom die kolom daar bijna gelijk uitkomt met Huidig: de band is op zijn best bij een handvol korte namen
en wordt op een kengetal-rijke grafiek gewoon een tweede blok. Meeweegpunt, geen fout.

Alle vijf blijven binnen de huisstijl (`lux-tokens.css`): alleen `var(--lux-*)`, de huishoek
(rechtsboven vierkant), niets kleiner dan 12 px, en kleur nooit als enige betekenisdrager.

## Eén ontwerp naar `main`

```bash
bash tools/kf-promote.sh cards
```

Dat maakt branch `FrontendUIfixes_kengetallen-cards` met **alleen** dat ontwerp: het variant-bestand wordt
`KeyFigures.svelte`, en de map `kf/`, de registry, de schakelaar en deze notitie verdwijnen. Eén commit,
klaar om te pushen en te mergen. `bash tools/kf-promote.sh --list` toont de namen.

`ResultsPanel` wordt daarbij **niet** aangeraakt — ook niet voor `strip`, die boven de grafiek gaat staan.
Dat is de reden dat de sleuf (`above` / `below`) een prop is en geen tak in `ResultsPanel`: het blok wordt op
beide plekken aangeroepen en elke variant tekent alleen in zijn eigen sleuf. Een promotie is daardoor een
verplaatsing van bestanden, niet een herschrijving van de grafiekcomponent.

## Wat waar staat

| Bestand | Rol | Overleeft promotie? |
|---|---|---|
| `frontend/src/lib/components/output/keyFigures.ts` | `KfRow` en `KfPlace` — de vorm van een kengetal | ja |
| `frontend/src/lib/components/output/KeyFigures.svelte` | de wissel; ná promotie het gekozen ontwerp zelf | ja (vervangen) |
| `frontend/src/lib/components/output/kf/Kf*.svelte` | de vijf ontwerpen, elk met eigen markup en CSS | nee |
| `frontend/src/lib/kfVariant.svelte.ts` | registry + `?kf=`-afhandeling | nee |
| `frontend/src/lib/components/output/KfVariantSwitcher.svelte` | de zwevende schakelaar | nee |
| `tools/kf-promote.sh` | draait één variant uit naar een eigen branch | nee (blijft op deze branch) |

Het oude ontwerp stond als `.rc-kf` in het stijlblok van `ResultsPanel`. Dat kón daar niet blijven: Svelte
scopeert CSS per component, dus stijl in de ouder raakt de markup van het kind niet meer. Hij staat nu
ongewijzigd — tot en met de 14 px kolomruimte die niet op de 4 px-schaal ligt — in `kf/KfCurrent.svelte`.
Dat is expres: een vergelijking waarin ook de controle "even opgeknapt" is, meet niets.

## Wat hier niet in zit

Het kengetallen-blok van de **grafieken** is aangepakt, want daar gaat de klacht over. De `KpiCard`-rasters
in `ScopePanel` en `CompanyPanel` zijn ongemoeid gelaten: die vallen al op (grote cijfers op eigen kaarten)
en vormen juist het ijkpunt waar variant *Kaarten* naartoe beweegt. Als na de keuze blijkt dat die twee
panelen mee moeten bewegen, is dat een tweede, kleinere stap.
