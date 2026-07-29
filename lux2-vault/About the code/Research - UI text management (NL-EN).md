# Research - UI text management (NL-EN)

*Auke's questions (25 Jul): should **all** terms live in one editable table? How does an edit in a note become production, without magic? How do you know which text belongs to which button, especially when the same word appears twice — how does the industry solve this? And is any of this a job for the Kotlin server?*

Method: four research agents (25 Jul 2026) — translator-context practice, formats & repo workflows, client-vs-server string ownership, and a read-only inventory of our own code. Every repo number below was **measured on `53a4278`** (branch `a16/bilingual`, [PR #42](https://github.com/Zenmo/lux2/pull/42)); web claims carry their source inline; anything unverified says so.

---

## 1. Where we stand, measured

**What exists and works:**

- One table, `frontend\src\lib\i18n\labels.ts` — **238 rows**, semantic dot-keys (`results.chart.balans`), columns `nl` + `en`, read via `t()`/`tf()` at **185 call sites in 10 components**. The NL/EN switch re-renders in place. 12 rows have en = nl on purpose (verified 12/12).
- The editing chain since today: `labels.ts` (master) → `TRANSLATIONS.md` (mirror in the production folder) → **[[Worksheet - UI terms NL-EN]]** (the vault sheet you type in; its top states the ingest workflow).
- Duplicate words are already disambiguated by design: **5 Dutch values are shared by 11 keys** (`Nog niet beschikbaar` ×3, `Afname`/`Teruglevering`/`Beide` ×2, `Handmatige selectie` ×2) — each occurrence is its own row, so each can get its own English.

**The holes, measured on the same commit:**

- **≥ 345 user-visible strings are hardcoded OUTSIDE the table** (lower bound, systematic sweep with stated blind spots). The known "17 of 68 on the opening screen" massively understates it. Where they sit: `charts.ts` ≥ 100 (series/axis/legend names, Dutch month arrays, asset/carrier name maps), `App.svelte` ≈ 55 (status pills, Lagen/Legenda popovers, selected-building card), `ResultsPanel.svelte` ≥ 45 (sub-mode tabs, explainers, CSV headers), `chartInfo.ts` 39 (the info-popover paragraphs), `ScopePanel.svelte` ≥ 35, `results.ts` 26 (the **panel headings** bypass the table — its `labelKey` only feeds the small slot buttons), `CompanyPanel` ≥ 16, `Onboarding` 8, rest smaller. Consequence: with EN active, whole chart interiors and panels stay Dutch.
- **A class the frontend table can never fix: Dutch sent by the server.** `/catalog` scenario names ("Huidige situatie", "2030: Oplossing"…), tab/group/slider labels and dropdown options, `/company` owner/groups, raw engine error messages — all rendered verbatim. Sharpest finding: `App.svelte:741` does `r.scenario === 'Huidige situatie'` to pick the KPI-delta baseline, and `ResultsPanel.svelte:525` names scenarios inside a hint — **translating or renaming that server string silently breaks behaviour**, language table or not.
- **The loop is currently held together by discipline, not machinery**: `TRANSLATIONS.md` says "generated from labels.ts" but **no generator script is committed anywhere**; no CI job looks at the frontend table (the svelte-check job type-checks, nothing more); `translationCoverage()` exists in `labels.ts` and **is called by nothing**. Sheet and table can drift and nothing red appears.

---

## 2. Should *all* terms be in one table? (question 1)

**Facts.** Our own standing rule already says yes — "every label goes through the string-extraction table, zero hardcoded UI strings outside the table" (marathon plan, Track G4) — and the measurement above says the rule is violated ≥ 345 times, mostly by chart internals that predate the rule's enforcement. Externalised string tables with semantic keys are the industry default position, and the guidance is explicit: *never reuse a key* even for identical text, because identical source words can need different translations per place ([locize key-naming guide](https://www.locize.com/blog/guide-to-i18n-key-naming), [Lokalise](https://lokalise.com/blog/translation-keys-naming-and-organizing/)). Our table already conforms.

**The three string classes, because "all terms" means three different jobs:**

| Class | Size (measured) | Fix |
|---|---|---|
| Frontend chrome outside the table | ≥ 345 strings | Mechanical: move into `labels.ts`, same shape as the G4-① job (39 labels) and PR #42 (238). Chunkable per file. |
| Chart-internal text (axes, series, months, tooltips) | the ~100+ inside `charts.ts` | Same table; only wrinkle is text inside ECharts formatter callbacks. |
| Server-sent vocabulary | 9 endpoint/field groups | **Not fixable in the frontend table.** Needs stable codes on the wire (see §5). |

**What speaks for one table**: the EN switch becomes honest (today it translates the chrome and leaves chart interiors Dutch); one review surface for you; the lint/coverage counter becomes meaningful. **What speaks against**: the sheet grows to ~600 rows (scrolling, review effort); chart rows are semi-technical ("MWh/jaar" stays as is); and none of it helps the server-sent class. **Unknown**: nothing fundamental — at this scale (hundreds, not tens of thousands) no source found a reason to split tables.

---

## 3. How an edit becomes production (question 2)

Your instinct — "not an Obsidian note that magically updates production" — matches what the tooling world does: **the surface you edit and the master the app reads are different artifacts, joined by a validated import step.** The live version of that loop is on the worksheet itself ([[Worksheet - UI terms NL-EN]] §"How a change becomes production"): diff the sheet against its stamp → apply to `labels.ts` → shape-check → build → regenerate mirrors → commit.

What research adds — the loop should be **machine-checked, not discipline-checked** (all proposal, nothing built):

- **A committed generator script** (`labels.ts` → sheet/mirror), replacing the current by-hand generation. The header names the generator, standard practice for generated files ([thoughtbot](https://thoughtbot.com/blog/github-diff-supression)).
- **A validating importer** with the check list that Weblate — the de-facto reference — runs on every translation ([checks docs](https://docs.weblate.org/en/latest/user/checks.html)): placeholder parity, leading/trailing-space parity (our `␣`), newline/ellipsis parity, double spaces, NBSP, en-identical-to-nl flagging. Plus one check no vendor has because it is ours: a **frozen-NL hash guard** — refuse any import where a *remake* row's Dutch changed, so the parity claim is protected mechanically.
- **CI regenerate-and-diff**: regenerate the mirror from `labels.ts`, `git diff --exit-code`; any drift is red. Same philosophy as A-18: gate the commit, not the desk.
- Known markdown-table pitfalls, all bounded and checkable ([GFM spec](https://github.github.com/gfm/#tables-extension-)): `|` needs escaping; tables **cannot carry leading/trailing spaces** (why the `␣` encoding exists — it is the correct industry answer); cells can't hold newlines; NBSPs are invisible. One genuine reassurance: **Obsidian does not auto-curl quotes** (only opt-in plugins do — [forum](https://forum.obsidian.md/t/toggle-for-smart-quotes/3924)), so it is a *safer* editing surface than Word/Excel, which corrupt quotes silently. Worth checking once that your Obsidian has no typography plugin installed.
- A **key-parity check** (every `t('…')` key exists in the table and vice versa) — a grep-level script; the hardcoded-string *lint* story for Svelte is weaker (the reference ESLint rule [documents JSX/Vue only](https://github.com/edvardchen/eslint-plugin-i18next); Svelte-markup coverage unverified), so a periodic sweep like today's inventory is the honest fallback.

Precedent that the shape works: markdown-table-as-editing-surface specifically has **no found precedent** (nearest documented relative: the Google-Sheets round-trip genre, e.g. [sync-wording](https://github.com/BeTomorrow/sync-wording), where the sheet is explicit master and generated files are never hand-edited), but non-programmers reviewing translation *PR diffs* is a documented, working practice ([UX-writer case](https://www.elisatrippetti.com/merging-pull-requests/)). Treat our first real ingest as the test that proves the checks.

---

## 4. Which text belongs to which button? (question 3)

Industry practice comes in **three tiers of rising infrastructure**:

1. **Metadata travelling with the key** — semantic dot-keys (`screen.widget.element`) and per-key developer notes. Every serious format has a dedicated channel for such notes (XLIFF `<note>`, gettext `#.`, Fluent `#`, ARB `@description` — [Weblate formats](https://docs.weblate.org/en/latest/formats.html)). *We have the keys; a `note` column costs minutes and only where ambiguity exists.*
2. **Screenshots linked to keys** — what you wished for ("preferably a picture of the screen"). Every TMS sells it: upload a screenshot, mark regions, OCR auto-matches visible text to keys (Lokalise, Crowdin, Phrase, Weblate). Two deflating facts: the linking machinery lives in the vendor's editor, not in anything markdown; and **Lokalise's OCR does not support Dutch as a base language** and is plan-gated ([docs](https://docs.lokalise.com/en/articles/2045882-screenshots)).
3. **In-context editing** — reviewer edits text on the running app (Crowdin In-Context, Phrase ICE, Tolgee). Under the hood all three do the same trick: **the app renders key identifiers instead of text** in a special pseudo-language, and a script overlays an editor (Tolgee does it with invisible zero-width Unicode watermarks — [blog](https://tolgee.io/blog/using-invisible-text-for-better-localization)). Best reviewer experience in the industry; costs a vendor account, a JS snippet, and a staging URL, and replaces the markdown review entirely.

**The vendor-free version of the whole stack, and the concrete proposal for us:** tier 3's trick without the vendor is a **key-display mode** — a third position on our language switch that makes `t()` return the key itself, so every button on the live app announces its own row (`results.chart.balans` sits on the Balans button). i18next ships exactly this as `cimode` ([config docs](https://www.i18next.com/overview/configuration-options)); in our homegrown `t()` it is a few lines. Then tier 2 without the vendor: **screenshot every screen once in key-display mode** — the screenshot is *self-annotating* (the key is the visible text; the picture answers "which button is this row" with zero OCR, zero tagging) — and embed those images in the vault next to the table sections (`lux2-vault\assets\`, kept out of git per vault convention). Cost estimate: the mode ~1–2 h AT; a capture pass ~1 h per UI revision (estimates, unverified). This is the achievable version of your "picture of the screen" — not hard at all once the mode exists.

And the duplicate-button worry specifically: **already solved by construction** — same text, different widget = different key (the 5 shared Dutch values across 11 keys each have their own row), and the worksheet's key + section headers say which is which even before any screenshot exists.

---

## 5. Is this something for the Kotlin server? (question 4)

**For the UI chrome: no — and the consensus is unusually clear.** SPA strings are authored, versioned and shipped with the frontend (i18next docs, production write-ups: [Toast](https://technology.toasttab.com/entry/front-end-application-internationalization-with-i18next/)). Server-delivered translations exist for three drivers — multi-client products, hot copy updates without app-store redeploys, CMS-edited copy — and lux2 scores zero on all three (one web client, redeploys in minutes, and your copy channel is this vault). A server keyed on `Accept-Language` wouldn't even see our header toggle without extra plumbing.

**The KMP variant specifically** ("the shared module owns the table, server and frontend both read it"): **no production case study found** (absence of evidence, marked as such — but the silence after targeted searching is itself informative). JetBrains calls `@JsExport` experimental with enterprise-hostile constraints ([May 2025](https://blog.jetbrains.com/kotlin/2025/05/present-and-future-kotlin-for-web/)); the best public KMP→JS attempt (Doist) hit a 4× gzipped bundle penalty and interop walls ([write-up](https://www.doist.dev/filterist-kotlin-multiplatform-javascript-exploration/)); and our `backend/shared` **targets only JS today — no JVM target** — so it couldn't even serve the pattern without build work. It would also insert a Gradle build between every copy edit and the UI, where today Vite hot-reloads. Verdict aligned with [[Kotlin middleware — Track K research]]: `:shared` is a *logic* candidate, not a strings home.

**Where the server genuinely enters: the vocabulary it emits.** The consensus pattern for server-originated enums/names is **stable locale-neutral codes on the wire, client maps code → label in its own table** ([api-craft thread](https://groups.google.com/g/api-craft/c/1c3O05Q_LFw), [IBM guidance](https://www.ibm.com/support/pages/localization-problem-common-code-values-codeshortdescription-and-codelongdescription)). For us that means: `/catalog` sends `scenario.current` instead of (or alongside) `"Huidige situatie"`, and the frontend table carries the words. That is an **API-shape decision that belongs with Erik** (issue [#2](https://github.com/Zenmo/lux2/issues/2) is his API description) — and it would also defuse the measured booby-trap of `App.svelte:741` comparing against the literal Dutch string. If a Kotlin middleware ever lands, it should *pass codes through*, never own chrome strings.

**Future-proofing that costs one sentence**: keep `labels.ts` pure serialisable data (no functions, no computed values — it already is). Then the day a second surface appears (server-rendered PDF, email), a ~20-line script emits JSON for the JVM and the table still has one home. Everything more is YAGNI until that surface exists.

**A TMS (hosted or self-hosted)?** Not at this scale: 238–600 strings, one reviewer, two languages. Self-hosted Weblate/Tolgee are the credible no-subscription options if contributors or languages ever multiply — and Weblate's own FAQ documents the cost they'd import: a second concurrent writer to the repo and its merge conflicts ([FAQ](https://docs.weblate.org/en/latest/faq.html)).

---

## 6. The options, side by side

| | Option | AT (estimate, unverified) | What it buys | What it costs / risks |
|---|---|---|---|---|
| **A** | Worksheet + manual ingest — **live today** | 0 (done) | You edit in Obsidian now; PR #42's check can proceed | Discipline-held: drift and shape errors only caught by the session doing the ingest carefully |
| **B** | Harden the loop: committed generator + validating importer (Weblate check list + frozen-NL hash) + CI regenerate-and-diff + key-parity check | ~2–4 h | The loop stops depending on discipline; drift turns red in CI; parity claim mechanically guarded | A little more tooling to own; none of it user-facing |
| **C** | Key-display mode on the switch + one self-annotating screenshot pass into the vault | ~1–2 h + ~1 h/UI revision | "Which button is this row" answered by pointing at a picture; duplicate ambiguity gone for good | Screenshots age as screens change (regenerate per revision); assets stay out of git |
| **D** | Finish the tableization: move the ≥ 345 hardcoded strings (incl. chart interiors) into the table | ~4–8 h, chunkable per file | EN mode becomes honest instead of chrome-only; one review surface for everything | Sheet grows to ~600 rows; ECharts formatter strings are the fiddly tail; grows PR #42's successor, not PR #42 |
| **E** | Stable codes for server-sent vocabulary at the API boundary | design talk, not a coding unit | Unbreaks the untranslatable class; defuses the `'Huidige situatie'` logic coupling | API shape is Erik's terrain (issue #2) — needs his buy-in Monday, not a weekend fait accompli |

**My recommendation (opinion, not a decision):** B and C as the next small units — they make the loop trustworthy and answer your which-button question permanently, for roughly an afternoon of AT. D as its own reviewable unit (or a few, per file) after PR #42 merges, so the 238 reviewed rows aren't mixed with 345 new ones. E goes to Erik in Monday's debrief alongside the Track K note. A TMS and any Kotlin/KMP string-ownership: no.

## 7. The question, in plain words

The app shows Dutch or English; every English word lives in one list you edit in Obsidian. That works today and stays, whatever you answer. **Which extras do you want built? (any letters)**

- **B** — machine checks on the word list, so a typo or a lost row turns red automatically instead of depending on a careful human (~2–4 h machine time) — *recommended*
- **C** — "which button is this?" pictures: a hidden mode shows every text's row-name on the real screen, one screenshot per screen (~1–2 h) — *recommended*
- **D** — put the ≥ 345 texts still outside the list (mostly chart interiors) into it, so English mode stops being half-Dutch (~4–8 h, after PR #42 merges) — *recommended*
- **E** — ask Erik on Monday to make the server send code-names instead of Dutch words, so those become translatable too (a conversation, not code) — *recommended*

"BCDE" = the recommended path. Nothing typed = nothing extra; today's setup stays.

**Answer:** **BCDE** (Auke, 25 Jul 2026, in chat: "I choose BCDE" — execution explicitly approved, no further asks). Execution: **B** and **C** launched 25 Jul as units A-19-B and A-19-C, branched from PR #42's head (main lacks the filled EN column and the switch); their PRs land when #42 merges. **D** queued as its own unit after #42 merges ([[Task board]]). **E** on Monday's debrief agenda (card A-05, issue #2).
