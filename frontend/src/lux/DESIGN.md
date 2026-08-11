# LUX Design System — werkinstructie voor Claude Code

> **Lees dit bestand vóór elke UI-wijziging.** Dit is de bron van waarheid voor styling,
> interactie en toegankelijkheid van alle LUX-interfaces (kaartviewers, agent-dashboards,
> databron-pagina's). De levende referentie met visuele voorbeelden staat in
> `LUX Stijlgids.dc.html`. Bij twijfel: volg dit document, niet bestaande code —
> oudere schermen zijn nog niet gemigreerd.
>
> **`C:\dev\luxnl\styleguide\` is sinds 11-8-2026 de enige bron.** De kopieën in
> `C:\dev\lux2\frontend\src\lux\`, `C:\dev\holonstudie-finishing-touches\styleguide\` en
> `C:\dev\p2p\reference\holonstudie-styleguide\` worden hiervandaan bijgewerkt met
> `node tools/stijlbron.js --verspreid`, en `verify\stijlbron-gate.js` wordt rood zodra een
> kopie afwijkt. Wijzig dus hier, nooit in een kopie. Wat er op 11 augustus is samengevoegd en
> waarom staat in `docs\bronnen\advies\stijlgids-verschillenregister.md`.

## De conflictregel — wat wint als bronnen botsen

**Deze stijlgids eerst, dan de defaults van het framework waar de stijlgids zwijgt, dan de
functionaliteit — niet de opmaak — van de oude UI.** Van een bestaand scherm neem je dus over
*wat* het doet, niet *hoe* het eruitziet.

Botst dit bestand met het teamdossier `C:\lore\kennis\huisstijl.md`, dan wint het teamdossier
voor merkzaken (wat Zenmo is, welke kleuren het merk voert) en wint dit bestand voor
LUX-specifieke waarden (tokens, schalen, bestandspaden).

**Het model kiest zelf geen kleur en geen lettertype.** Ontbreekt er een, dan is dat een vraag
aan Auke of een rij in `lux-tokens.css` met de meting erbij — nooit een greep uit de lucht.

## Meetdoctrine — een waarde zonder meting is een mening

Elke kleur die tekst draagt krijgt zijn **gemeten WCAG-contrastverhouding** als commentaar naast
het token, en elk datapalet zijn **gemeten kleurenblind-afstand** (euclidisch over sRGB na
Vienot-1999-dichromaatsimulatie), met de methode erbij. Reden: zonder dat getal kan de volgende
wijziging niet zien wat er te verliezen valt — en precies zo zakte `--lux-text-faint` maandenlang
onder AA zonder dat iemand het merkte.

`verify\stijlbron-gate.js` rekent die verhoudingen na en wordt rood als een tekstkleur onder
4,5:1 zakt of de focusring onder 3:1. De getallen in het commentaar zijn dus geen decoratie.

## 0. Harde regels (MUST / NEVER)

1. **MUST** alle kleuren, maten, radii, schaduwen en fonts via `var(--lux-*)` uit
   `lux-tokens.css`. **NEVER** hex-codes, px-groottes of font-namen hardcoden in
   componentcode. Ontbreekt een token → voeg 'm toe aan `lux-tokens.css` (beide thema's!)
   en documenteer hier.
2. **MUST** elk scherm werken in dark én light. Thema = `data-theme="dark|light"` op `<html>`
   **of op een container**, zodat een lichte rapportweergave binnen een donkere app kan.
   **NEVER** `class="lux-root"` op een element dat óók onder een `data-theme` valt: `.lux-root`
   betekent in `lux-tokens.css` onvoorwaardelijk *donker* en drukt het lichte thema weg. De twee
   mechanismen zijn alternatieven, niet stapelbaar. Nieuwe UI altijd in beide thema's controleren.
3. **NEVER** betekenis met alléén kleur communiceren (de hoofdontwikkelaar is
   kleurenblind). Combineer altijd met: lijndikte/dash (kaart), icoon + tekst (status),
   vorm (symbolen), of label. Test: is het te begrijpen in grijswaarden?
4. **MUST** accent = Lux green (`--lux-accent*`). **NEVER** Zenmo red `#e4005b` in
   LUX-UI (huisstijlregel). Energy yellow alleen als spaarzame highlight.
5. **MUST** datakleuren uit `lux-dataviz.json`. **NEVER** ad-hoc kleuren voor lagen,
   categorieën of grafieken verzinnen; nieuwe categorie → daar toevoegen.
6. **MUST** elk informatief element een `ⓘ` geven volgens het info-systeem (§6);
   documentatieteksten staan in `docs-content.json`-registers, **NEVER** hardcoded in UI.
7. **MUST** elke aanwijsbare kaart-feature (lijn/punt/vlak) een hover-popup +
   klik-pin geven (§7). Elke grafiekserie een hover-tooltip (§8).
8. **MUST** interactieve elementen: zichtbare hover-state, `:focus-visible`-ring
   (zit in tokens.css — niet overriden), cursor `pointer`, hit-target ≥ 24×24 px
   (kaartlijnen: onzichtbare hit-lijn ≥ 12 px breed).
9. **MUST** spacing uit de 4px-schaal (`--lux-space-*`); geen tussenwaarden verzinnen.
   Tekst nooit kleiner dan 12px, met precies **twee** opgeschreven uitzonderingen, allebei
   berekend uit `--lux-text-xs` zodat ze meebewegen: `.lux-sectionlabel` (11px caps, de enige
   toegestane uppercase-stijl) en `.z1-type` (11px, omdat "Elektriciteit" op 12px het tekstvak
   van 64px brak). Een derde uitzondering schrijf je hier eerst op, niet in een scherm.
10. **MUST** AA-contrast (≥ 4.5:1 voor tekst). De tokens zijn hierop gekozen; wees
    extra alert bij tekst op `--lux-accent-subtle` of gekleurde vlakken.
11. Geen emoji's in UI-tekst (huisstijl). Toon: professioneel, niet té serieus,
    technische termen mogen.

## 1. Bestanden

| Bestand | Rol |
|---|---|
| `lux-tokens.css` | Design tokens: kleuren (dark+light), typo, spacing, radii, focus, scrollbars |
| `lux-components.css` | Herbruikbare componentklassen (`.lux-btn`, `.lux-row`, `.lux-popover`, …) |
| `lux-dataviz.json` | Datakleuren als **register**: categorisch, netbeheerders (kleur+symbool), spanningsklassen (kleur+dikte+dash), ramps |
| `dataviz-tokens.css` | Datakleuren als **CSS**: de `--dv-*`-laag die het register ontsluit, met gemeten kleurenblind-afstanden |
| `docs-content.example.json` | Vorm van het documentatieregister voor het ⓘ-systeem |
| `fonts/` | HolonBLOCK2CAPS (display), HOLONline2 (koppen), Source Sans 3 (body) — alle drie **zelf gehost, geen CDN**; herkomst en licenties in `fonts/PROVENANCE.txt` |
| `icons/` | 24 SVG-pictogrammen in de gedeelde vormtaal; de generator staat in `C:\dev\holonstudie-finishing-touches\styleguide\_vormtaal.py` |
| `support.js` | Hulpcode van de levende stijlgidspagina |
| `LUX Stijlgids.dc.html` | Levende stijlgids met werkende voorbeelden van alles hieronder |

Laad-volgorde: tokens → dataviz-tokens → components → app-css. App-specifieke CSS mag componenten
*aanvullen*, niet overschrijven; nieuwe generieke componenten horen in `lux-components.css`.

## 2. Thema's & tokens — spiekbriefje

Semantische rollen (waarden verschillen per thema, namen niet):

- Vlakken: `--lux-bg` (pagina) → `--lux-surface` (paneel) → `--lux-surface-2`
  (verhoogd/hover) → `--lux-overlay` (popover/menu)
- Randen: `--lux-border`, `--lux-border-strong`
- Tekst: `--lux-text`, `--lux-text-muted`, `--lux-text-faint` (alleen metadata)
- Accent: `--lux-accent` (tekst/links), `--lux-accent-fill` (knopvulling, witte tekst),
  `--lux-accent-subtle` (selectie-bg), `--lux-accent-border`
- Status: `--lux-{success,warning,danger,info}-{fg,bg}` — altijd met icoon/label (§0.3)
- Inkt óp accent: `--lux-on-accent` — de ene plek waar wit-op-accentvulling wordt beslist.
  **NEVER** `#ffffff` met de hand op een accentvlak.
- Merkvorm: `--lux-radius-brand: 6px 6px 6px 20px` = rechthoek met één brede afgeronde hoek
  linksonder (Zenmo-vormtaal). **Wél** voor callouts, info-popovers en uitgelichte tekstblokken.
  **Niet** voor gewone chips, knoppen, kaarten en panelen — die gebruiken de uniforme trappen
  `sm` 6px, `md` 10px, `lg` 14px — en **niet** op een doos die aan een buur geplakt zit, want de
  gedeelde rand moet recht blijven.

Groepeer met **witruimte in plaats van randen**; max één border-niveau per paneel.

## 3. Typografie

Er zijn precies **drie** families, en dat aantal is een besluit (Auke, 27-7-2026).

- `--lux-font-display` (HolonBLOCK2CAPS): alléén grote titels van 3–5 woorden
  (paginakop, hero, sectiestart). Nooit voor lopende tekst of UI-labels.
- `--lux-font-heading` (HOLONline2): paneel- en sectiekoppen, KPI-getallen.
- `--lux-font-body` (Source Sans 3): al het andere. Getallen in tabellen/KPI's:
  `font-variant-numeric: tabular-nums`.
- Schaal, met waarvoor elke trap is: `xs` 12px (badges, assen), `sm` 13px (secundaire regels,
  metadata), `base` 15px (standaard UI), `lg` 18px (paneelkoppen), `xl` 24px (paginakoppen),
  `2xl` 34px (titels), `3xl` 48px (hero). Geen tussenwaarden.
- Sectielabels: `.lux-sectionlabel` (11px caps) — de enige toegestane uppercase-stijl, en één
  van de twee opgeschreven uitzonderingen op de 12px-ondergrens (§0.9).
- `--lux-font-mono` (`ui-monospace`, Cascadia Code, JetBrains Mono): alleen voor paden,
  bestandsnamen, code, hashes en sleutels. Niet voor getallen — die krijgen `tabular-nums`
  in het bodylettertype.

## 4. Kleur & kleurenblindheid

- UI-kleur ≠ datakleur. UI = neutralen + Lux green. Data = paletten uit
  `lux-dataviz.json` (Tol Vibrant, viridis, BrBG).
- Kaartlijnen: spanning/klasse codeert PRIMAIR via dikte + dash (zie JSON),
  kleur secundair. Symbolen op punten: vorm varieert per netbeheerder.
- Status: pil `.lux-status--*` bevat altijd icoon + woord ("⚠ congestie"), nooit
  alleen een gekleurde stip.
- Verifieer bij twijfel met DevTools → Rendering → Emulate vision deficiencies
  (deuteranopia + tritanopia) en één keer in grijswaarden.

## 5. Componentrecepten (exacte markup)

Knop: `<button class="lux-btn lux-btn--primary">Bereken</button>`
(varianten: `--secondary`, `--ghost`, extra `--sm`; max één primary per paneel/sectie).

Laag-rij (kaartviewer, lijst van lagen):
```html
<div class="lux-row">
  <label class="lux-toggle"><input type="checkbox" checked><span class="track"></span></label>
  <div>
    <div class="lux-row-title">MS-net — lijnen</div>
    <div class="lux-row-sub">Liander · 80.040 segmenten</div>
  </div>
  <div class="lux-row-actions">
    <span class="lux-badge">lijn</span>
    <button class="lux-info" aria-label="Uitleg: MS-net" data-doc="ms-net">i</button>
  </div>
</div>
```
Groepskop erboven: `<div class="lux-sectionlabel">Liander <span class="lux-badge--count">3 aan</span></div>`.

Overig: input `.lux-input`, segmented `.lux-seg` (knoppen met `.is-active`),
KPI `.lux-panel > .lux-kpi` met `.lux-kpi-label` (incl. ⓘ) + `.lux-kpi-value`,
legenda `.lux-legend-row` (lijnsample-SVG + label + aantal).

## 6. Info-systeem (ⓘ) — drie niveaus

Doel: tutorial en bronnen zitten áchter de interface, context-gevoelig bereikbaar.

- **Niveau 1 — tooltip** (hover, ~0.4s delay): alleen de titel/naam. Voor iconen
  zonder tekstlabel. Klasse `.lux-maptip`.
- **Niveau 2 — popover** (klik op `ⓘ`): `docs.kort` (max ~220 tekens) + knop
  "Volledige uitleg →" + sluitkruis. Klasse `.lux-popover` (merkradius). Eén
  popover tegelijk; sluit op Esc, klik-buiten en scroll van het achterliggende paneel.
- **Niveau 3 — drawer** (klik "Volledige uitleg"): `.lux-drawer` rechts, met
  `docs.lang` (markdown gerenderd), bronnenlijst, en links naar `gerelateerd`
  (die in dezelfde drawer laden — geschiedenis met ←-terug).

Implementatie-eisen:
- Content ALTIJD uit een register (`docs-content.json`-vorm, zie example). Eén
  gedeelde loader; UI verwijst met `data-doc="<id>"`. Ontbrekend id → console.warn
  + ⓘ verbergen, nooit een lege popover.
- Elke `ⓘ`: `aria-label="Uitleg: <onderwerp>"`, `aria-expanded`, popover
  `role="dialog"` met focus-trap in de drawer.
- Herbruik dezelfde popover/drawer-componenten óók voor kaart- en grafiekpopups
  (§7/§8): één systeem, overal hetzelfde gedrag.

## 7. Kaart-interactie (MapLibre)

Elke feature-laag is aanwijsbaar:
1. **Hit-area**: voeg per lijnlaag een onzichtbare hit-laag toe (zelfde source,
   `line-width: 12`, `line-opacity: 0`). Cursor wordt `pointer` boven features.
2. **Hover** (mousemove op hit-laag): `.lux-maptip` naast de cursor met
   naam/klasse + beheerder + 1 kerngetal. Ook de feature zelf highlighten
   (feature-state → dikkere lijn + halo, niet alleen kleurverandering).
3. **Klik = pin**: popup blijft staan als `.lux-popover` met "Volledige uitleg →"
   naar de drawer (doc-id van de laag) en evt. "Zoom naar feature". Esc/kruis sluit.
4. Popupvelden per laagtype gedefinieerd in de laag-config (niet in code):
   `popup: { titel: "{naam}", regels: ["{spanning} kV", "{beheerder}"], doc: "ms-net" }`.
5. Legenda toont lijnsamples met échte dikte+dash uit `lux-dataviz.json`;
   legenda-rij klikken = laag aan/uit, hover = laag highlighten.

## 8. Grafieken

- Hover: verticale cursorlijn + `.lux-maptip` met waarde(n) + eenheid + tijdstip;
  dichtstbijzijnde punt krijgt een marker. Klik pint de tooltip (zelfde als kaart).
- Elke grafiektitel krijgt een `ⓘ` (doc-id) die uitlegt wat er getoond wordt en
  hoe het berekend is.
- Series-kleuren uit `lux-dataviz.json → grafiek`; series verschillen óók in
  vorm (lijn/vlak/stippel of markervorm), niet alleen kleur.
- Assen: labels 12px `--lux-text-faint`, gridlijnen `--lux-border`, eenheid in de
  astitel, capaciteitsgrens = rode stippellijn + tekstlabel.

## 9. Definition of Done — check bij ELKE UI-wijziging

- [ ] Geen hardcoded kleuren/maten/fonts (grep op `#[0-9a-f]{3,6}` in gewijzigde files, uitgezonderd dataviz-config)
- [ ] Werkt en gecheckt in dark én light (screenshot beide)
- [ ] Begrijpelijk zonder kleur (grijswaarden-check; dikte/dash/icoon/label aanwezig)
- [ ] Alle interactieve elementen: hover + focus-visible + pointer + hit-target ≥ 24px
- [ ] Nieuwe begrippen/lagen/grafieken hebben een ⓘ met registervermelding (kort + lang + bronnen)
- [ ] Kaartlagen: hover-popup, klik-pin, legenda met dikte/dash-sample
- [ ] Teksten: NL, geen emoji, jargon alleen met ⓘ-uitleg
- [ ] Contrast AA op nieuwe combinaties

## 10. Snippet voor CLAUDE.md van de app-repo

```
## Design
Alle UI volgt styleguide/DESIGN.md — lees dat bestand vóór UI-werk.
Tokens: styleguide/lux-tokens.css (nooit hex hardcoden), componenten:
styleguide/lux-components.css, datakleuren: styleguide/lux-dataviz.json,
documentatieteksten: docs-content.json-registers (nooit inline).
Na elke UI-wijziging: doorloop de Definition of Done in DESIGN.md §9,
maak screenshots in dark + light en controleer op kleuronafhankelijke leesbaarheid.
```
