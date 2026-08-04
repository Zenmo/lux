---
description: Lux2-verbijzondering van het team-huisstijldossier - kleuren, fonts, thema's en datakleuren, met per bewering het bronbestand
datum: 2026-08-04
bron: frontend\src\lux\lux-tokens.css, lux-dataviz.json en dataviz-tokens.css; C:\dev\holonstudie-finishing-touches\styleguide\DESIGN.md; C:\lore\kennis\huisstijl.md
houdbaar_tot: 2027-08-04
---

# Huisstijl lux2

Dit is de lux2-verbijzondering van het teamdossier `C:\lore\kennis\huisstijl.md`. Bij tegenspraak
wint het teamdossier voor merkzaken (wat Zenmo is, welke kleuren het merk voert) en wint dit
bestand voor lux2-specifieke waarden (tokens, schalen, bestandspaden).

## De conflictregel

**Styleguide eerst, dan de defaults van het framework waar de styleguide zwijgt, dan de
functionaliteit - niet de opmaak - van de oude UI.** (Teamdossier, sectie "De conflictregel".)

## Kleuren

Bron van waarheid is `frontend\src\lux\lux-tokens.css`. Alles via `var(--lux-*)`, nooit hex in
componentstijlen; ontbreekt een token, voeg hem daar toe (in beide thema's) en documenteer hem.

De merkkleuren (thema-onafhankelijk, lux-tokens.css regel 168-173):

| Kleur | Hex | Token |
|---|---|---|
| Lux green (het accent) | `#007e84` | `--lux-brand-teal` |
| Energy yellow (spaarzaam, highlights) | `#fcc200` | `--lux-brand-yellow` |
| New black | `#1d1d1b` | `--lux-brand-black` |

Zenmo-rood `#e4005b` bestaat, maar is **verboden in de LUX-UI**: LUX is onderdeel van Zenmo, niet
andersom (commentaar in lux-tokens.css). Accent is altijd Lux green, per thema afgestemd via de
`--lux-accent-*`-tokens.

## Lettertypen

Sinds 27 juli 2026 zijn er precies drie families (Auke: "er zijn maar drie fonts"; lux-tokens.css):

- **HolonBLOCK2CAPS** (`--lux-font-display`): alleen grote titels van 3-5 woorden.
- **HOLONline2** (`--lux-font-heading`): sectiekoppen.
- **Source Sans 3** (`--lux-font-body`): alle body- en UI-tekst; Adobes variabele release,
  SIL OFL 1.1, self-hosted uit `fonts/`, geen CDN. Mulish is 26 juli verwijderd en komt niet terug.

Mono-stack: `ui-monospace, 'Cascadia Code', 'JetBrains Mono', monospace`.

Typeschaal: xs 12px (badges, assen), sm 13px, base 15px (standaard UI), lg 18px (paneelkoppen),
xl 24px (paginakoppen), 2xl 34px (titels), 3xl 48px (hero). Nooit kleiner dan 12px, met twee
bekende 11px-gevallen: `.z1-type` in ControlPanel.svelte (de in lux-tokens.css gedocumenteerde
uitzondering, omdat "Elektriciteit" op 12px het 64px-tekstvak brak) en `.lux-sectionlabel`
(vaste 11px-caps-componentstijl in lux-components.css, de enige toegestane uppercase-stijl).

## Twee thema's, en kleur draagt nooit alleen

Elk scherm werkt verplicht in dark en light. Thema wisselen gaat via het `data-theme`-attribuut
(`data-theme="dark|light"` op `html` of een container); `.lux-root` zonder attribuut is dark, de
default voor de kaart-app; light is voor rapporten en dashboards (lux-tokens.css, kop).

Auke is kleurenblind: **kleur is nooit de enige betekenisdrager.** Vaste companion cues:
lijndikte of dash-patroon, icoon plus tekstlabel, symboolvorm, of het getal zelf - en controleer
het resultaat in grijswaarden (DESIGN.md sectie 0.3; regel 1 bovenin lux-dataviz.json).

## Datakleuren

Datakleuren komen uitsluitend uit `frontend\src\lux\lux-dataviz.json`, aangesproken via de
`--dv-*`-tokens in `frontend\src\lux\dataviz-tokens.css`; die laag is bevroren na
redesign-eenheid E1. UI-kleur en datakleur zijn gescheiden werelden. De zes regels bovenin
lux-dataviz.json (het `$regels`-blok) zijn de wet: kleur nooit als enige drager, merkkleuren zijn
geen datakleuren, categorisch palet in vaste volgorde met maximaal 7, spanningsklasse primair op
lijndikte plus dash, choropleten altijd viridis of BrBG, en elke aanwijsbare lijn of vlak krijgt
een hover-popup.

## De merkvorm

`--lux-radius-brand: 6px 6px 6px 20px` - een rechthoek met een brede afgeronde hoek linksonder,
de Zenmo-vormtaal; als utility `rounded-brand`. Wel voor callouts, info-popovers en uitgelichte
tekstblokken. Niet voor gewone chips, knoppen, kaarten en panelen (die gebruiken de uniforme
trappen sm 6px, md 10px, lg 14px) en niet op dozen die aan een buur geplakt zitten, want de
gedeelde rand moet recht blijven (lux-tokens.css, radii-blok).

## Verwijzingen

- **DESIGN.md**: `C:\dev\holonstudie-finishing-touches\styleguide\DESIGN.md` - de volledige
  styleguide. Kanttekening: de fontsectie daar is verouderd (noemt nog Mulish); voor fonts wint
  lux-tokens.css.
- **Definition of Done** bij elke UI-wijziging: DESIGN.md sectie 9 - geen hardcoded
  kleuren/maten/fonts, screenshot in dark en light, begrijpelijk zonder kleur, hover plus
  focus-visible plus hit-target vanaf 24px, nieuwe begrippen met een i-register, contrast AA,
  teksten Nederlands zonder emoji.
- **Het meetwerk**: het palet van de oorspronkelijke AnyLogic-app is gemeten uit 88 screenshots
  (26 juli, blok "THE ORIGINAL APP'S OWN PALETTE" in lux-tokens.css); eenheid R6 gaf 30 van de
  60 tokens een donker tegenstuk. Contrastratio's (WCAG) en kleurenblind-afstanden (Vienot
  1999-simulatie) staan als commentaar bij de tokens in lux-tokens.css en dataviz-tokens.css.

## Wat hier bewust niet staat

- **Grafiekopbouw**: hoe series, assen en tooltips gebouwd worden staat in
  `frontend\src\lib\charts.ts` en DESIGN.md, niet hier.
- **Componentanatomie**: de klassen (`.lux-btn`, `.lux-panel`, `.lux-popover`, `.lux-drawer`
  enzovoort) staan in `frontend\src\lux\lux-components.css`; hun gedragsregels, inclusief het
  drietraps info-systeem, in DESIGN.md sectie 2-8.
