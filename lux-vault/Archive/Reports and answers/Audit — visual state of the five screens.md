# Audit — visual state of the five screens

*Unit **E0** of [[Plan — visual redesign of the five screens]] · read-only: **0 code files changed**, this note is the only output · Written 26 Jul 2026 by the E0 session*

**Measured on `4ef16bd`** (working tree of `C:\dev\lux2`, `frontend\` clean at the time of measurement). While the audit ran, another overnight session moved `main` on to `71a7f41` and then `06af018`; `git diff --stat 4ef16bd 06af018 -- frontend/` is **empty**, so every number below is equally true of both later shas. Nothing here was measured in a running browser — this is a static read of `C:\dev\lux2\frontend\src` (25 Svelte files: `App.svelte` + 24 components). Anything needing the live app is marked **unverified**.

---

## 1. Headline numbers

| What | Count | Where it lives |
|---|---:|---|
| **Hardcoded colour literals** | **163** on **112 lines** in **13 files** | §2, §3 |
| — of which **chrome** (UI furniture → needs a token) | **25** on **23 lines** | §2.1 |
| — of which **chrome, already token-backed** (a `var(x, #hex)` / `tok(x, '#hex')` fallback) | **28** on **24 lines** | §2.2 |
| — of which **data-paint** (map/chart data colours → dataviz token) | **106** on **61 lines** | §2.3 |
| — of which **inherent, stays** | **4** on **4 lines** | §2.4 |
| **SVG-inherent colours** | **0** | §2.4 — all 36 inline SVGs already use `currentColor` or `var(--lux-*)` |
| `rgba()` colour literals (on top of the 163) | **13** on 13 lines | §2.5 |
| **Inline `style="` attributes** | **51** in 9 files | §2.6 |
| **Off-scale px/rem values** | **261** | §4 |
| — type off the 12/13/15/18/24/34/48 scale | **92** | §4.1 |
| — spacing off the 4-px scale | **169** | §4.2 |
| **Text values below the token file's own 12 px floor** | **86** | §4.1 |
| **Distinct panel-title sizes across the five screens** | **5** (10 / 11 / 12 / 13 / 18 px) | §5.1 |
| **Distinct "sits below the header" offsets** | **4** (64 / 72 / 76 px, and a 4th via `top-16`) | §5.3 |
| **Focus-indicator variants** | **6**, of which 2 fail WCAG | §6 |
| Interactive/focusable elements with the focus ring **removed and not replaced** | **15** | §6.2 |
| Focus rings measuring **below the 3:1 non-text minimum** | **13** (2.22–2.60:1) | §6.2 |
| **Colour-only meanings** (colour is the sole carrier) | **11** | §7 |
| Token pairs **failing WCAG AA** (4.5:1 normal text) | **6** | §6.1 |
| Body font that never loads | **1** (`Mulish`) | §8 |

**The one-line summary.** The token layer is in better shape than the raw grep suggested: of 112 hex lines, only **23 are true chrome violations** and **15 of those 23 sit in one file** (`Onboarding.svelte`). The real damage is elsewhere — **92 off-scale type values**, **169 off-scale spacing values**, a light theme in which `--lux-text-faint` fails AA at every one of its **208 use sites**, **13 focus rings below the WCAG minimum**, and **11 places where colour alone carries meaning**.

---

## 2. The three-bucket classification

Buckets, as unit E0 was asked to produce them:

- **chrome** — UI furniture (buttons, panels, text, borders). Goes to a `--lux-*` token.
- **data-paint** — map layer and chart data colours. Goes to `dataviz-tokens.css`, paired with a non-colour cue.
- **SVG-inherent (stays)** — a literal that has to stay literal.

Two things the raw grep counted that are **not** violations, kept apart here so E1–E5 don't waste time on them:

- **`tok(...)` / `var(x, #hex)` fallbacks** — the value already comes from a token; the hex is only the second argument. Listed as *chrome, already token-backed* (§2.2). Fix = tidy, not re-plumb.
- **Comment text.** `C:\dev\lux2\frontend\src\lib\charts.ts` shows 3 hex matches on lines 172, 173 and 929 — all inside comments (line 929 is the PR reference `#309`, not a colour). `charts.ts` has **0 hardcoded colours in code**; every chart colour already goes through `cssVar('--dv-*')` / `cssVar('--lux-*')`. It is excluded from all counts above.

### 2.1 chrome — 25 literals on 23 lines (these need tokens)

All paths relative to `C:\dev\lux2\frontend\`.

| File | Lines | What | Fix |
|---|---|---|---|
| `src\lib\components\Onboarding.svelte` | 61, 62, 76, 78, 81, 91, 92, 94, 95, 98, 99, 100, 103 (×2), 106, 107 | The whole welcome screen is hand-painted: gradient `#0b3538`→`#0c0e11`, text `#eef3f3` / `#cfe0e0` / `#c4d4d4` / `#8fa6a6` / `#fff`, wordmark `#ffd23f`, bullet `#00b4be`, CTA `#06231f` on `#ffd23f` | Whole-file re-tokenise (E2). **None of these 15 lines respond to `data-theme`** — the splash is dark in light mode too. `#ffd23f` is also *not* the brand yellow: `--lux-brand-yellow` is `#fcc200`. |
| `src\lib\components\CustomButton.svelte` | 100, 105 | `color: #ffffff` on the accent fill | → new token, see below |
| `src\lib\components\FilterPanel.svelte` | 276, 297 | `color: #fff` on the accent fill | → new token |
| `src\lib\components\EHubPanel.svelte` | 282 | `color: #fff` on the accent fill | → new token |
| `src\lib\components\CapacitySharingModal.svelte` | 225 | `color: #fff` on the accent fill | → new token |
| `src\lib\components\GcPicker.svelte` | 119 | `color: #fff` on the accent fill | → new token |
| `src\lib\components\MapOverlayStrip.svelte` | 202 | `color: #fff` on the accent fill | → new token |

**Token gap #1 — `--lux-on-accent`.** "White text on the accent fill" is written out literally in **11 places**: the 8 component lines above, plus `src\lux\lux-components.css` lines 16 (`.lux-btn--primary`), 38 (`.lux-seg button.is-active`) and 49 (the toggle knob). The plan's E1 rule is "only tokens ≥ 2 components need" — this one is needed by 6 components and the shared CSS. It is also the only colour in the set whose correct value could change per theme.

### 2.2 chrome, already token-backed — 28 literals on 24 lines (tidy, don't re-plumb)

| File | Lines | Pattern | Note |
|---|---|---|---|
| `src\lib\components\MapView.svelte` | 86, 221, 227, 232, 246, 281, 568, 587, 593, 600, 609, 620, 629, 690, 713, 714 | `tok('--lux-accent-fill', '#007e84')` and 5 siblings | MapLibre needs a resolved string, so a fallback is defensible. But 3 of the fallbacks **do not match the token**: `tok('--lux-text-muted', '#8a8a8a')` — the token is `#b9b7b0` (dark) / `#5d5b55` (light); and `tok('--lux-accent-strong', '#00575b')` on line 86 — the token is `#6cc5c9` (dark) / `#007e84` (light). If a fallback ever fires, the map paints a colour that exists nowhere in LUX. |
| `src\lib\components\EHubPanel.svelte` | 283 (×2), 309, 310 | `var(--lux-danger-fg, #dc2626)` | Fallback can never fire — the token is defined unconditionally. Drop the second argument. |
| `src\lib\components\FilterPanel.svelte` | 315, 328 | `var(--lux-danger-fg, #dc2626)` | idem |
| `src\lib\components\CompanyPanel.svelte` | 464 | `bg-[var(--lux-accent,#3b82f6)]` | The fallback `#3b82f6` is Tailwind's default blue — not a LUX colour at all. |
| `src\lib\components\ChartPanel.svelte` | 53 | `cssVar('--lux-surface') \|\| (dark ? '#16181d' : '#ffffff')` | `#16181d` matches no LUX surface (`--lux-surface` dark is `#1d1d1b`). Only affects the PNG export background. |
| `src\lib\map\roofs.js` | 44 | `new THREE.Color(kleur \|\| '#007e84')` | Caller passes `tok('--lux-accent-fill', …)`; fallback is a duplicate of the same value. |

### 2.3 data-paint — 106 literals on 61 lines (these go to `dataviz-tokens.css`)

| File | Lines | Palette | Notes |
|---|---|---|---|
| `src\lib\components\MapView.svelte` | 41–50 | `VCLASS` — 10 voltage classes | **Already correctly paired** — colour + line width + dash pattern all carry the voltage. Keep the pairing when tokenising. |
| | 54–60, 70 | `STATION` — 7 station types + fallback | Colour + radius. Two pairs collide, see §7. |
| | 76 | `KNEL_COLORS` — 5 transformer-load classes | Green→yellow→amber→red ramp. See §7. |
| | 204 | `OVERLAY_UNKNOWN` `#6b7280` | Duplicate of `overlays.ts:196`. |
| | 319 | attach-bridge line `#9a9a94` | Duplicate of `VCLASS[0]`. |
| | 363, 364 | `CONG_COLORS` + fallback | Same 4-step ramp as `KNEL_COLORS`, different literals. |
| | 404, 418 | `storColor` (3 steps) + outline | |
| | 438, 439 | `FEEDER_COLORS` LV/MS/HV + fallback | **Duplicated verbatim in `App.svelte:47`.** |
| | 468 | feeder highlight `#f8fafc` | |
| | 510, 511 | charger dot `#a855f7` + white halo | |
| | 817, 832, 851 | read-out dots (congestion, outages, load) | Re-derive the map ramps by hand in the markup — a fourth copy. |
| `src\App.svelte` | 47 | `FEEDER_COLORS` | **Copy of `MapView.svelte:438`.** One of the two must go. |
| | 1111–1118, 1122–1126, 1132–1135, 1140–1142, 1152 | 21 legend swatches, one literal each | Hand-copied from MapView's palettes. Every one of these is a *fifth* copy of a map colour. |
| `src\lib\overlays.ts` | 187, 189, 191, 193, 196, 282 | `VIRIDIS_5`, `VIRIDIS_3`, `CONGESTION_COLORS`, `OKABE_ITO`, `OVERLAY_UNKNOWN_COLOR`, `VIRIDIS_7` — 28 literals | The **best-behaved** file in the set: the palettes are documented as CVD-safe, and `OverlayBucket` already carries `lineWidth` as the non-colour cue. Move as-is; do not "improve" the ramps. |

**The duplication is the real finding here.** The congestion/load ramp exists in **4 independent copies** (`MapView.svelte:76`, `MapView.svelte:363`, `MapView.svelte:817`/`851`, `App.svelte:1122–1126`+`1132–1135`) and `overlays.ts:191` holds a fifth. `FEEDER_COLORS` exists twice. Consolidating these is most of E3's colour work.

### 2.4 inherent — 4 literals on 4 lines (stays)

`src\lib\components\MapView.svelte` lines **31, 32, 33, 34** — the `bg:` colour of each raster basemap (`#0a0d12` dark, `#dfe4ea` light, `#e8e5dd` PDOK grey, `#c2c6b6` aerial). These are matched to third-party tile imagery, not to the LUX palette; forcing them to a token would make the map flash the wrong colour under the PDOK and aerial basemaps. **Leave them, with a comment saying why.**

**SVG-inherent: nothing.** All 36 inline `<svg>` elements across 13 components already use `stroke="currentColor"`, `fill="none"` or `var(--lux-*)` — **0 literal colours in SVG markup**. The bucket the plan expected to be significant is empty.

### 2.5 `rgba()` literals — 13, not counted in the 163

- `src\lib\components\Onboarding.svelte` lines 60, 67, 75, 76, 78, 81, 99, 104, 105 — 9 literals, all **chrome**, all part of the same un-tokenised splash screen.
- `src\lib\components\MapView.svelte` lines 186 (`rgba(12,16,22,0.62)` hatch), 328 (`rgba(6,10,15,0.85)` station ring) — **data-paint**; lines 404, 618 (`rgba(0,0,0,0)`) — **stays**, MapLibre's transparent sentinel.

### 2.6 Inline `style="` attributes — 51 in 9 files

| File | Count | Classification |
|---|---:|---|
| `src\App.svelte` 1111–1118, 1122–1126, 1132–1135, 1140–1142, 1147, 1148, 1152 | 23 | **data-paint** — legend swatch colour + size. 21 carry a literal hex; 2 carry `FEEDER_COLORS[…]`. |
| `src\App.svelte` 1154, 1155 | 2 | **chrome** — already `var(--lux-*)`, but inline. Should be swatch classes. |
| `src\lib\components\ResultsPanel.svelte` 406, 407, 409 (×2), 467 (×2), 525, 526 | 8 | **data-paint**, already tokenised (`color:var(--dv-*)`) — the prose that keys chart series. Leave the tokens, move to classes. |
| `src\lib\components\MapView.svelte` 823, 824, 832, 841, 851 | 5 | **data-paint** — read-out dots, values computed per row. Legitimately dynamic; the *palette* should still come from the dataviz tokens. |
| `src\lib\components\MapOverlayStrip.svelte` 114, 123, 124, 130 | 4 | **data-paint** — driven by `OverlayBucket.color` / `.lineWidth`. Legitimately dynamic; **leave**. |
| `src\lib\components\Logo.svelte` 14, 15, 18 | 3 | **chrome** — font sizes computed from a `height` prop. Colour/family parts should be a class; the computed size stays. |
| `src\lib\components\Onboarding.svelte` 44, 45, 46 | 3 | `--i:0/1/2` animation index — **not a style value; stays**. |
| `src\lib\components\Skeleton.svelte` 7 · `InfoPopover.svelte` 75 · `ChartPanel.svelte` 66 | 3 | Computed height/width/position — **stays**. |

So of 51 inline styles: **23 data-paint legend (App)**, **17 data-paint elsewhere**, **5 chrome**, **6 dynamic/stays**. Only the 23 App legend swatches are a real cleanup target, and they disappear with §2.3's consolidation.

---

## 3. MapView, called out — the split that sizes unit E3

The plan flagged MapView's 53 hex lines as the thing that decides E3's real size. **The 53 split three ways, and the chrome part is zero.**

| Bucket | Lines | Literals | Which lines |
|---|---:|---:|---|
| **chrome, already token-backed** (`tok(name, fallback)`) | **16** | 18 | 86, 221, 227, 232, 246, 281, 568, 587, 593, 600, 609, 620, 629, 690, 713, 714 |
| **data-paint** (map layer colours) | **33** | 54 | 41–50, 54–60, 70, 76, 204, 319, 363, 364, 404, 418, 438, 439, 468, 510, 511, 817, 832, 851 |
| **inherent — basemap-pinned, stays** | **4** | 4 | 31, 32, 33, 34 |
| **chrome needing a new token** | **0** | 0 | — |

**What this means for E3.** The plan's risk row *"MapView's 53 hex are mostly data-paint and the sweep would wreck the map"* is confirmed: **62 % of the 53 are data-paint (33 lines), 30 % are already tokenised (16 lines), 8 % must not move (4 lines), and 0 % are the blind-sweep chrome the raw count implied.** E3's colour job is therefore:

1. Move **33 lines / 54 literals** into `dataviz-tokens.css` — but as **~7 named palettes, not 54 tokens**, because the 54 literals are only ~24 distinct colours spread over 5 duplicate copies of the same ramps (§2.3).
2. Tidy **16 fallback literals**, and fix the **3 fallbacks that don't match their token** (§2.2).
3. Add a one-line comment to the **4 basemap values** so a later sweep leaves them alone.
4. The colour-blind work (§7) is the larger half of E3, not the token work.

`MapView.svelte` is also the *cleanest* file in the set on the other axes: **1** off-scale spacing declaration, **0** raw `font-size`, **0** literal SVG colours, **5** inline styles (all legitimately dynamic).

---

## 4. Off-scale values

The scales, from `C:\dev\lux2\frontend\src\lux\lux-tokens.css`:
**spacing** 4 · 8 · 12 · 16 · 24 · 32 · 40 · 56 px ("don't invent in-between values", line 41) · **type** 12 · 13 · 15 · 18 · 24 · 34 · 48 px ("**never smaller than 12 px**", line 33).

### 4.1 Type — 92 off-scale values, 86 of them below the 12 px floor

| Source | Off-scale | Detail |
|---|---:|---|
| Raw `font-size: Npx` in Svelte `<style>` blocks | **46** | of 51 total; sizes 9 px ×2, 10 px ×26, 11 px ×17, 14 px ×1 (only the 5 × 12 px are on-scale) |
| Tailwind `text-[Npx]` | **24** | 11 px ×15, 10 px ×8, 9 px ×1 |
| ECharts `fontSize:` in `src\lib\charts.ts` | **17** | 10 ×3, 11 ×14 (the 24 × `fontSize: 12` are on-scale) |
| `rem` font sizes in `Onboarding.svelte` | **5** | 3.2rem, 1rem, 0.95rem, 0.9rem, 0.75rem — off the px scale entirely |

**Per file** (raw `font-size` px): `EHubPanel.svelte` 16 · `FilterPanel.svelte` 14 · `CapacitySharingModal.svelte` 11 · `MapOverlayStrip.svelte` 7 · `GcPicker.svelte` 3. Every one of these five files is a panel on screens 2, 3 or 5.

**The effective type ladder in the five screens is 9 · 10 · 11 · 12 · 13 · 14 · 15 · 18 px — eight sizes, of which four are tokens.** The top three steps of the scale (`--lux-text-xl` 24, `--lux-text-2xl` 34, `--lux-text-3xl` 48) are used **0 times** in component markup; only `lux-components.css` touches them. `--lux-font-display` is used in exactly **2** places (`Logo.svelte`, `Onboarding.svelte`).

The **86 values below 12 px** are the accessibility half of this: 9 px and 10 px body text, at `--lux-text-faint`, on a translucent panel over a moving map. See §6.1.

### 4.2 Spacing — 169 off-scale values

| Source | Off-scale | On-scale / tokenised |
|---|---:|---:|
| Raw px in `padding` / `margin` / `gap` inside `<style>` blocks | **67** | 59 |
| Tailwind spacing utilities | **102** (+4 harmless `-0` resets) | 326 |

Tailwind off-scale breakdown: `gap-1.5` ×44 (6 px), `py-1.5` ×18 (6 px), `mt-0.5` ×16 (2 px), `my-0.5` ×5, `py-0.5` ×4, `px-1.5` ×3, `mt-1.5` ×3, `pt-0.5` ×2, plus one each of `gap-5`/`mt-5`/`space-y-5` (20 px) and `px-2.5`/`py-2.5`/`gap-y-2.5` (10 px) and `gap-0.5`.

**Per file** (raw px in style blocks, off-scale / on-scale): `EHubPanel` 17/12 · `FilterPanel` 17/11 · `MapOverlayStrip` 9/7 · `CapacitySharingModal` 8/8 · `Onboarding` 7/4 · `GcPicker` 5/4 · `CustomButton` 2/3 · `Slider` 2/2 · `MapView` 1/0 · `App` 0/3.

`gap-1.5` (6 px) at 44 uses is by far the biggest single off-scale value — it is the de-facto "tight gap" of the app and has no token. **Token gap #2: either add a 6 px step (`--lux-space-1_5`) or move all 44 to 4 px or 8 px.** Whichever E1 picks, one of them, not both.

### 4.3 Geometry (recorded, not counted as a defect)

Fixed widths in play: 216, 300, 320, 336, 360, 440, 464, 520, 560, 584 px, plus break points 1024 and 1600. Several deliberately mirror the remake spec (the plan names slider widths 355–360 px and 92.5×92.5 rects), so E3/E4 should check these against [[REMAKE_SPEC - UI_EnergyHub + UI_company + UI_Tabs + tabArea]] before changing any of them. **The one clear defect in this group is §5.3's header offset.**

---

## 5. Spacing and heading scale across the five screens

The five screens, per the PRs the plan names: **1 main shell** ([#17](https://github.com/Zenmo/lux2/pull/17)) · **2 map** ([#25](https://github.com/Zenmo/lux2/pull/25)) · **3 filter** ([#37](https://github.com/Zenmo/lux2/pull/37)) · **4 company** ([#38](https://github.com/Zenmo/lux2/pull/38)) · **5 hub configurator** ([#40](https://github.com/Zenmo/lux2/pull/40)).

### 5.1 Panel titles — five screens, five sizes, three weights, four letter-spacings

| Screen | Component | Selector | Size | Weight | Letter-spacing | Font |
|---|---|---|---:|---:|---|---|
| 1 main shell · 4 company | `Panel.svelte` → `lux-components.css:83` | `.lux-panel-title` | **18 px** (`--lux-text-lg`) | 600 | 0.01em | HOLONline |
| 2 map — GC picker | `GcPicker.svelte:4` | `.gc-picker__title` | **13 px** (`--lux-text-sm`) | 700 | — | HOLONline |
| 5 hub | `EHubPanel.svelte:23` | `.eh__title` | **12 px** | 800 | 0.06em | HOLONline |
| 5 hub — NFATO modal | `CapacitySharingModal.svelte:24` | `.cs__title` | **12 px** | 800 | 0.05em | HOLONline |
| 3 filter | `FilterPanel.svelte:23` | `.fp__title` | **11 px** | 800 | 0.06em | HOLONline |
| 2 map — overlay strip | `MapOverlayStrip.svelte:182` | `.ovl-legend__title` | **10 px** | 700 | 0.08em | HOLONline |

Sub-headings are equally scattered: `.fp__sub` 10 px / 0.05em, `.eh__sub` 10 px / 0.05em, `.ovl-legend__sub` 10 px / no tracking, `.gc-picker__status` 12 px, `.lux-sectionlabel` 11 px / 0.09em / uppercase — and `.lux-sectionlabel` is used **0 times** in any component.

**Only screens 1 and 4 use the shared `Panel.svelte` header.** Screens 2, 3 and 5 each re-implement it. `.lux-panel-head` and `.lux-panel-title` have exactly one consumer between them (`Panel.svelte`). That is the "one consistent panel header pattern" E4 is asked for.

### 5.2 Panel container styling — five screens, five recipes

| Screen | Component | Padding | Internal gap | Radius | Surface |
|---|---|---|---|---|---|
| 1 · 4 | `Panel.svelte` / `.lux-panel` | 16 px head + 16 px body | — | `radius-lg` 14 px | opaque `--lux-surface` |
| 1 header | `App.svelte:990` | `px-4 py-3` (16/12) | `gap-3` → `gap-4` at lg | — | `bg-surface/90` + `backdrop-blur-md` |
| 2 overlay strip | `MapOverlayStrip.svelte:145` | **8 px** | 8 px | `radius-md` 10 px | **92 %** surface + `blur(8px)` |
| 2 GC picker | `GcPicker.svelte:3` | **12 px** | 8 px | inherits `.lux-panel` 14 px | opaque |
| 3 filter | `FilterPanel.svelte:244` | **12 px** | **6 px** | `radius-md` 10 px | **95 %** surface + `blur(8px)` |
| 5 hub | `EHubPanel.svelte:217` | **12 px** | **6 px** | `radius-md` 10 px | **95 %** surface + `blur(8px)` |
| 5 NFATO modal | `CapacitySharingModal.svelte:158` | **12 px** | **6 px** | `radius-md` 10 px | **97 %** surface + `blur(8px)` |
| welcome | `Onboarding.svelte:56` | **24 px** | 8 px | CTA 10 px literal, close 9999 px | own gradient, **ignores the theme** |

Four surface opacities (90 / 92 / 95 / 97 %), two radii (10 / 14 px), four paddings (8 / 12 / 16 / 24 px), and an internal gap that is 6 px on three screens and 8 px on two.

### 5.3 The header offset — four values for one relationship

| Value | Where |
|---:|---|
| **64 px** | `App.svelte:1375` `.panel-dock { top: 64px }` — the two docked panels |
| **64 px** (`top-16`) | `MapView.svelte:805` — the map read-out card |
| **72 px** | `App.svelte` lines 1175, 1186, 1204, 1224, 1236, 1303 — 6 floating chips/cards |
| **76 px** | `App.svelte:1267` (error card), `FilterPanel.svelte:244`, `EHubPanel.svelte:217`, `CapacitySharingModal.svelte:158` |

The header itself is `px-4 py-3` around `h-8` controls → **≈ 57 px** including its 1 px border, but it is `flex-wrap`, so on a narrow window it grows and all four numbers become wrong at once. **Token gap #3: one `--lux-header-offset`, set once, used by all 11 sites.** Panel side gutters are already consistent (12 px left/right, `left: 360px` at ≥1024 px in all three left-hand panels) — only the vertical offset drifts.

### 5.4 Section spacing inside the right-hand panels

`ResultsPanel`, `ScopePanel` and `CompanyPanel` all open with `flex h-full flex-col gap-3` (12 px) — consistent. `ControlPanel` uses `gap-4` and `gap-5` (16 px and **20 px**, the latter off-scale). KPI grids: `gap-2` (8 px) in `ResultsPanel:377`, `gap-3` (12 px) in `ScopePanel:207`/`225` and `CompanyPanel:318` — same component, two gaps.

---

## 6. Contrast and focus-state gaps

### 6.1 Contrast — 6 token pairs below WCAG AA

Computed from the token values in `lux-tokens.css` (sRGB relative luminance, WCAG 2.x formula). AA = **4.5:1** for normal text, **3:1** for large text and non-text.

| Ratio | Pair | Verdict |
|---:|---|---|
| **3.01** | LIGHT `--lux-text-faint` `#8b8983` on `--lux-surface-2` `#efeeea` | **fails AA** |
| **3.21** | LIGHT `--lux-text-faint` on `--lux-bg` `#f6f5f2` | **fails AA** |
| **3.50** | LIGHT `--lux-text-faint` on `--lux-surface` `#ffffff` | **fails AA** |
| **3.79** | LIGHT `--lux-highlight` `#a87c00` on `--lux-surface` | **fails AA** |
| **4.00** | DARK `--lux-text-faint` on `--lux-overlay` `#2c2c29` | **fails AA** |
| **4.34** | DARK `--lux-text-faint` on `--lux-surface-2` `#262623` | **fails AA** |
| 4.83 | DARK `--lux-text-faint` on `--lux-surface` | passes, thin margin |
| 4.86 | `#ffffff` on `--lux-accent-fill` `#007e84` (both themes) | passes, thin margin |
| 6.20 / 6.29 | `--lux-accent` on `--lux-surface` (dark / light) | passes |
| 6.79 / 8.41 | `--lux-text-muted` on `--lux-surface` (light / dark) | passes |
| 8.42 / 4.86 | `--lux-focus` on `--lux-surface` (dark / light) | passes 3:1 non-text |
| 15.22 / 16.88 | `--lux-text` on `--lux-surface` (dark / light) | passes |
| 7.52–14.17 | every `Onboarding.svelte` pair (hint, pitch, wordmark, CTA, bullet, close) | passes — the splash's hand-picked colours are contrast-safe, they are just off-token and theme-deaf |

**`--lux-text-faint` is the problem, and it is the most-used colour in the app after `--lux-text`: 208 use sites** (133 Tailwind `text-faint`, 35 `var(--lux-text-faint)`, 40 `cssVar('--lux-text-faint')` in `charts.ts`). In the light theme it fails AA on all three surfaces. It also carries most of the **86 sub-12-px text values** from §4.1 — 10 px at 3.01:1 is the worst combination in the app, and it appears in `FilterPanel`, `EHubPanel`, `CapacitySharingModal`, `MapOverlayStrip` and all 40 chart axis/legend labels.

Two caveats, both **unverified without the running app**: (a) the four floating panels sit on a 92–97 % surface over the live map, so their real background is slightly worse than the token value and varies with the chosen basemap; (b) ECharts renders to canvas, so the chart label ratios are computed, not sampled.

**Fix direction (E1):** either darken `--lux-text-faint` in the light theme to ≥ 4.5:1 (roughly `#6a6862`), or stop using it for text and reserve it for borders/icons. Not both, and not per-component.

### 6.2 Focus states — 6 variants, 2 of which fail

`lux-tokens.css:182` states the rule: *"Focus — visible on EVERY interactive element, do not remove"*, `outline: 2px solid var(--lux-focus)` + 2 px offset. What actually ships:

| # | Variant | Count | Status |
|---:|---|---:|---|
| 1 | the global token rule (`lux-tokens.css:182`) | baseline | correct — 8.42:1 dark, 4.86:1 light |
| 2 | component CSS repeating it verbatim (2 px offset) | 8 | correct but duplicated (`CustomButton:95`, `EHubPanel:262`/`281`, `FilterPanel:296`, `GcPicker:105`/`117`, `MapOverlayStrip:169`/`203`) |
| 3 | same, **1 px offset** | 2 | `FilterPanel:284`, `CapacitySharingModal:190` — inconsistent |
| 4 | `outline: 2px solid var(--lux-accent)`, 1 px offset | 1 | `Dropdown.svelte:62` — **wrong token** (`--lux-accent`, not `--lux-focus`) |
| 5 | `focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50` | **13** | **fails WCAG 1.4.11** — see below |
| 6 | `focus-visible:outline-none` with **nothing** in its place | **15** | **fails WCAG 2.4.7** |

**Variant 5 measured.** The ring is the accent at 50 % alpha, so its effective colour is the blend with whatever is behind it:

| Ratio | Where | Needs |
|---:|---|---:|
| **2.51** | dark, over `--lux-surface` (effective `#2c6466`) | 3.00 |
| **2.60** | dark, over `--lux-bg` (effective `#266062`) | 3.00 |
| **2.28** | light, over `--lux-surface` (effective `#80b5b8`) | 3.00 |
| **2.22** | light, over `--lux-bg` (effective `#7bb0b1`) | 3.00 |

So in **13 places the app removes a compliant 4.9–8.4:1 focus indicator and replaces it with a 2.2–2.6:1 one.** Sites: `App.svelte` 1018, 1076, 1089, 1101, 1165, 1243 · `ChartPanel.svelte:72` · `ControlPanel.svelte` 94, 99 · `InfoPopover.svelte` 63, 79 · `ScopePanel.svelte` 190, 197. The one-line fix is `ring-accent` instead of `ring-accent/50`, or dropping `outline-none` and letting the token rule stand.

**Variant 6 sites (15).** Twelve are `role="tabpanel" tabindex="0"` containers — focusable by keyboard, with no visible indicator at all: `ResultsPanel` 394, 438, 544, 591, 636, 671, 701 · `ScopePanel` 261, 345, 400 · `CompanyPanel:581` · `ControlPanel:75`. One is the popover container `InfoPopover:76`. The remaining two are the worst, because they replace the focus ring with **colour alone**:

- `ResultsPanel.svelte:480` — the connections search box: `focus-visible:border-accent focus-visible:outline-none`. Focus is signalled purely by the border changing colour.
- `ResultsPanel.svelte:501` — the sortable table-header buttons: `focus-visible:text-text focus-visible:outline-none`. Focus is signalled purely by the label text changing colour.

Both are also §7 entries: they are focus states a colourblind user cannot see.

---

## 7. Colour-only meanings — 11 defects

Guard rail from the plan: *colour never carries meaning alone; every state pairs colour with shape/icon/label.* Each row below is a place where removing colour removes the meaning.

| # | Where | What colour alone says | Suggested companion cue |
|---:|---|---|---|
| 1 | **Transformer load on the map** — `MapView.svelte:76` `KNEL_COLORS` (5 classes) applied to `net-stations` circles; radius is fixed per station type, so load changes **only** the fill | "roomy / 60–80 % / tight / overloaded / unknown" | Under deuteranopia the **60–80 % (`#eab308`) and 80–100 % (`#f59e0b`) classes collapse: sRGB distance 13.2, luminance difference 0.059.** Under protanopia, distance 21.4. Add a ring thickness step or a fill pattern per class. |
| 2 | **Congestion choropleth** — `MapView.svelte:363` `CONG_COLORS` (4 classes); `congOpacity` only distinguishes *unknown* | "roomy / limited / full / queue" | Same collapse as #1 (the same two hues). Needs hatching or a per-class outline weight — `overlays.ts` already proves the pattern with `lineWidth`. |
| 3 | **Outage choropleth** — `MapView.svelte:404` `storColor` (3 classes) | "1–4 / 5–9 / 10+ outages" | Survives CVD (closest pair 79.1) but has **no second cue at all**; a count label or density hatch would make it readable at a glance. |
| 4 | **Station types** — `MapView.svelte:54–60`; radius carries only part of it | 7 types | Two pairs are **indistinguishable**: `Transportverdeelstation` `#fbbf24` vs `Distributieverdeelstation` `#f59e0b` (deuteranopia distance **28.6**, *identical radius 4.0*), and `Netstation` `#34d399` vs `Klantstation` `#9ca3af` (distance **34.1**). `Klantstation` and `Klantstation met medegebruik` share **both** colour and radius, so they are identical to every viewer. Give the major types distinct marker shapes. |
| 5 | **Feeder levels** — `FEEDER_COLORS` in `MapView.svelte:438` and `App.svelte:47` | LV / MS / HV service areas | LV `#0ea5e9` vs MS `#8b5cf6` collapse under deuteranopia (distance **35.9**). Mitigated in practice because only one level renders at a time and the legend names it — **but the legend swatch itself is colour-only**. |
| 6 | **`KpiCard` "good" flag** — `KpiCard.svelte:17` `class:text-success-fg={good}` | "this number is good" | The KPI value turns green and nothing else changes. 5 call sites: `ResultsPanel` 390, 724 · `ScopePanel` 365, 371, 372. Add a glyph (✓ / !) or a worded suffix. The component's own comment already says the delta line is deliberately neutral "because more export is not universally good" — the `good` flag contradicts that reasoning. |
| 7 | **Focus on the connections search box** — `ResultsPanel.svelte:480` | "this field has keyboard focus" | Border colour only. Restore the outline. |
| 8 | **Focus on sortable table headers** — `ResultsPanel.svelte:501` | "this header has keyboard focus" | Text colour only. Restore the outline. |
| 9 | **Bar and pie chart series** — `charts.ts` 605, 619, 725–726, 776–777, 810, 896–897, 998–999, 1065–1066, 1097–1098 | which stack band / pie slice is which series | The line charts are **already correct** (solid vs dashed, per the file's own header comment). The bar, stacked-bar, pie and Sankey series carry the distinction in the legend swatch colour only. Direct labels or per-series hatching. |
| 10 | **Legend swatches in `App.svelte`** 1122–1126, 1132–1135, 1140–1142 | the load / congestion / outage classes | The legend rows *do* have text labels, so the legend itself reads — but every swatch is a 9×9 px dot of a single colour, so the legend cannot teach the map. Fixing #1–#3 fixes these automatically. |
| 11 | **Company trip grid** — `CompanyPanel.svelte:464` | "this hour is selected" | `bg-[var(--lux-accent…)]` vs `bg-transparent` on a 12×12 px cell. Filled-vs-empty *is* a lightness cue and `aria-pressed` is correct for screen readers, so this is **borderline** — **unverified at 12 px on screen**; worth a look in sitting 2. |

**What is already right, and should be copied rather than re-invented:**

- `CustomButton.svelte` — selected state = accent fill **+ check-mark glyph + 2 px inset ring + weight 600→800**. Three non-colour cues; the file says so in a comment.
- `DemoBadge.svelte` — dashed outline + warning triangle + the literal word; colour is decoration only.
- `overlays.ts` — `OverlayBucket` carries `lineWidth` and a numeric `rank`; `MapOverlayStrip` renders rank number + swatch + width bar + range label per row.
- `MapView.svelte` `VCLASS` — voltage rides on colour **and** line width **and** dash pattern (measured: the two deuteranopia collapses in that ramp, 50 kV/110 kV at 27.2 and 50 kV/380 kV at 37.8, are both rescued by different widths and dash arrays).
- `App.svelte` status pill (`.lux-status`) — icon + word + colour.
- The `--on` states in `FilterPanel`, `EHubPanel`, `CapacitySharingModal`, `MapOverlayStrip` and `GcPicker` all pair the accent fill with `font-weight: 700/800` and a border change.

---

## 8. Fonts — the state the plan's letter F2 has to change

Confirmed on `4ef16bd`, and it matches §2 of the plan:

- `HolonBLOCK.otf` (16,960 B) and `HOLONline.otf` (35,956 B) exist in `C:\dev\lux2\frontend\src\lux\fonts\`, with `@font-face` declarations at `lux-tokens.css:12` and `:17`. Both resolve.
- **`Mulish` is named in 3 tokens** (`lux-tokens.css` lines 28, 29, 30) **and exists nowhere else**: 0 `@font-face`, 0 font files, 0 links in `C:\dev\lux2\frontend\index.html` (which loads no fonts at all). So `--lux-font-body` falls through to `Segoe UI` today, for every line of body text in all five screens.
- Under **F2** (Auke, §11 of the plan) `Mulish` leaves the token set and body text becomes `HOLONline2`. E1 therefore edits all three font tokens, not just `--lux-font-body`.
- `HolonBLOCK2.otf` / `HOLONline2.otf` are **not on this machine** as of this measurement — no `.otf` anywhere in `C:\dev\lux2` besides the two above. The parallel extraction agent owns that.
- `--lux-font-display` has **2 consumers** (`Logo.svelte:14`, `Onboarding.svelte:91`). If the `*2` swap changes display metrics, those two are the only places to check.

---

## 9. What E1 should take from this

Three token gaps, each needed by ≥ 2 components (the plan's own bar):

1. **`--lux-on-accent`** — 11 sites write `#fff`/`#ffffff` on the accent fill (§2.1).
2. **A 6 px spacing step, or a decision to drop it** — `gap-1.5` alone has 44 uses, and 3 panels use `gap: 6px` (§4.2).
3. **`--lux-header-offset`** — 11 sites hardcode 64/72/76 px for the same relationship (§5.3).

And two token *values* to revisit, not add:

4. **`--lux-text-faint` in the light theme** fails AA at all 208 of its use sites (§6.1).
5. **The focus contract** — pick one indicator. `ring-accent/50` measures 2.22–2.60:1 in 13 places (§6.2).

For the dataviz side, the map palettes to move are **~7 named ramps**, not 54 tokens, because the 54 data-paint literals in MapView are ~24 distinct colours in 5 duplicate copies (§2.3, §3).

## 10. Scope this audit did not touch

Per the plan's §10 and the E0 brief: **0 code files changed**; no string in `src\lib\i18n\labels.ts` or `charts.ts` was read for content or counted (A-19 ground); no engine number; no build, test or gate was run (another overnight run owns the build); [[Task board]], [[Auke's board]] and [[Log]] untouched. Everything above is a static read.

## 11. How to reproduce every number

Run from `C:\dev\lux2\frontend`, on a checkout at `4ef16bd` (or `71a7f41` / `06af018` — `frontend\` is identical at all three):

- hex lines/literals: `grep -rn -E '#[0-9a-fA-F]{3,8}\b' src --include=*.svelte --include=*.ts --include=*.js`, then subtract the 3 comment matches in `charts.ts` (lines 172, 173, 929).
- inline styles: `grep -rn -oE 'style="' src --include=*.svelte`
- raw type: `grep -rn -E 'font-size:\s*[0-9]' src --include=*.svelte` · `grep -rn -oE 'text-\[[0-9]+px\]' src --include=*.svelte` · `grep -o -E 'fontSize:\s*[0-9]+' src/lib/charts.ts`
- Tailwind spacing: `grep -rh -oE '\b(p|px|py|pt|pb|pl|pr|m|mx|my|mt|mb|ml|mr|gap|gap-x|gap-y|space-x|space-y)-[0-9.]+' src --include=*.svelte`, scored against n ∈ {1,2,3,4,6,8,10,14}
- focus: `grep -rn "focus-visible:outline-none" src --include=*.svelte`, split on whether the same line also has `focus-visible:ring`
- contrast and the CVD collapse distances: WCAG 2.x relative-luminance formula, and the Viénot 1999 dichromat simulation in linear RGB, over the token and palette values quoted above.
