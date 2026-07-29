# Monday debrief — input for Fable

*Everything the Monday summary needs, measured and linked, so the debrief can be **written** rather than re-derived. Auke's call, 25 Jul: the framing half of Monday's package is Fable's job, not the executing thread's — writing it here would be the session grading its own weekend. Index: [[Plans]] · Cockpit: [[Start here]] · Auke's items: [[Auke's board]]*

**How to use this note.** §2–§5 are facts with links; take them as given, they were verified against merged PRs and CI runs, not against session claims. §6–§8 are the framing decisions — that is the part that needs an independent voice. §9 is what must **not** be claimed.

**If nobody gets to it**: this note is deliberately written so it can be read aloud as the summary. It is complete, just not shaped for an audience.

---

## 1. The audience, in one line each

- **Erik van Velzen** — wrote the repo's original 7 commits, owns issues #1 (project modules) and #2 (API design), and owns the architectural say that Track K research feeds. Wants the Kotlin middle layer readable and writable by Java-fluent modelers. His own `anylogic-compiler` was validated this weekend — that is a compliment worth landing precisely, not vaguely.
- **Ate** — wrote issue #10 (loader split) and issue #14 (the UI remake spec), assigned #13 (diagram). Touched **0** of the repo's code commits, which matters for §7. He asked the one open architectural question of the weekend (§6.3) and answered half of it himself.
- **Auke** — presenting. His stated frame: this was a weekend of AI-executed work under his direction, and the deviations are his decisions to put up for ratification, not faits accomplis.

## 2. The measured record (all links resolve to merged PRs or CI runs)

| Instrument | Number | Where it comes from |
|---|---:|---|
| Commits on `main` since GO (Sat 11:31:59) | **139** | `git log --since` on `origin/main` |
| Pull requests merged | **25** | `gh pr list --state merged` |
| Reverts | **0** | — |
| Red merges to `main` | **0** | every merge has a green CI run |
| Backend tests | **12 → 24** | `backend\gradlew.bat :merged:test` |
| Remake screens delivered | **5 of 5** on issue #14's list | PRs [#17](https://github.com/Zenmo/lux2/pull/17) · [#25](https://github.com/Zenmo/lux2/pull/25) · [#37](https://github.com/Zenmo/lux2/pull/37) · [#38](https://github.com/Zenmo/lux2/pull/38) · [#40](https://github.com/Zenmo/lux2/pull/40) |
| Labels through the word list | **238 rows**, 0 hardcoded strings | `frontend\src\lib\i18n\labels.ts` + i18n-lint |
| Java files reformatted to the readable template | **138** (+ 10 in the trial) | [PR #41](https://github.com/Zenmo/lux2/pull/41) · [PR #34](https://github.com/Zenmo/lux2/pull/34) |
| `order_check` across the whole formatter run | **210 compared, 210 passed, 0 failed** | re-run independently of Track C's session, `32a576f^` vs `main` |
| Loader split | `HeadlessLoader` **3,721 → 876 lines**, 7 classes, **139/139 members byte-identical** | [PR #39](https://github.com/Zenmo/lux2/pull/39), open for Ate |
| AVGC sources restored | **74/74 URLs + 95/95 descriptions** (issue #11 closed) | [PR #32](https://github.com/Zenmo/lux2/pull/32) |
| Comments lost in the ported Classes | **0** | [PR #35](https://github.com/Zenmo/lux2/pull/35) / [#36](https://github.com/Zenmo/lux2/pull/36), census tool `tools\comment_census.py --attribute` |
| One-command start | `start-lux.bat`, 9 prereq checks, cold start **42 s** | [PR #33](https://github.com/Zenmo/lux2/pull/33), issue #6 closed |
| Engine result spread from build order alone | **0.35 % → 0** | RNG reset per model load, §5b below |

**The four anchors, bit-exact on every code merge**: BUSINESSPARK consumed `47786.55129723124` / produced `37983.879497671085`; WOONWIJK `16923.768896245` / `4797.0246915259695`. Energy balance closes at ~1.5e-11 MWh against a 1e-9 sentinel. CI = two jobs (compile + fast tests ~3 min; anchors ~5–7 min), **both proven able to go red** — that proof matters more than the green.

## 3. AT / HT / lead time — the split, honestly

- **Lead time: 4 h 51 and running** — GO at Saturday 11:31:59, last merge at 16:22. That is the hard number and the only one measured to the second.
- **AT (AI build time): estimated 15–25 h**, method stated so it can be challenged: up to **6 executor sessions ran concurrently** (measured — a Claude Code process restart killed exactly six background workers at ~14:20 and all six were resumed from transcript), across a 4 h 51 window, at less than full occupancy. Per-session wall-clocks are in `lux2-vault\Log-sessions\*.md` if someone wants the sum instead of the range. **Do not convert this to human-equivalent months** — the project's own notation rule forbids it, and it is the fastest way to lose Erik and Ate.
- **HT (Auke's real work): estimated 1.5–2.5 h**, all of it direction and sign-off — 11 review-checklist answers, the GO, the L9.2 parity sign-off, the [[Workflow]] sign-off, two confirmed readings, the machine-2 setup. **Zero HT was spent on code.**
- **The point to make with the split**: the calendar number is small because the human was never the queue. That is the transferable claim, not the token count.

## 4. Faithful vs reconstructed — the distinction Erik and Ate will care about most

Two very different kinds of work landed this weekend and calling them both "ported" would be dishonest.

**Faithful (bit-exact or byte-identical, machine-verified):**
- The two upstream engine deltas — asset-flow categories appended, the `OL_GridNodeType` HVHV mid-insert with 4 inertness measurements.
- The comment restoration — 0 comments lost, AVGC sources back, 4 upstream-wrong comments carrying explicit `PORT NOTE:` corrections rather than silent fixes.
- The formatter run — **layout only**, proven by `order_check` 210/210 with its own 10/10 self-test (including "want FAIL" cases: a swapped call pair, `1e-9`→`1e-8`, a deleted statement).
- The loader split — 139/139 members byte-identical.

**Reconstructed (new code written against extracted specs, not ported line-by-line):**
- All five screens. The remake is **new AnyLogic code that was never ported**; the specs were extracted from `_alp` sources by one agent and independently re-derived by a verifier agent (reader ≠ writer), which **found and fixed 14 extractor errors in place**. That verification method is the reason to trust the screens, and it is worth stating explicitly.
- The new API surface: `/company` (the server's first GC-addressed write), `GET/POST /capacity-sharing` (validate-first, engine refusals passed through verbatim as 400/422).
- `start-lux.bat`.

## 5. What is still open, stated before anyone asks

- **[[Port completeness register]]** — the honest done/partial/missing inventory. *(Being written now; slot its summary table in here.)*
- **Issue #14 coverage** — *(the census is being written now; the line must read "X of 213" with the overlap treatment stated, plus the second number: coverage of the remake's own control set. Do not state a point estimate if the evidence only supports a range.)*
- **Four deviation dossiers**, each with Auke's pre-select: [[Dossier — post-load RNG stream sharing]] · [[Dossier — Verbruik KPI scope-mix]] · [[Dossier - setCapacities_kW writes before validate]] · [[Dossier - getTotalProduction_kWh guard + inert asset-flow categories]]. **Every one of them concludes that no engine number moves under any option** — they are governance calls, not physics. That single sentence is the most reassuring thing in the whole package; lead the dossier section with it.
- **[[Design note — recreating the project file (issues 3 + 7)]]** — a conversation piece, no code, ending in questions for Erik rather than a recommendation.
- **A-16 bilingual** — in flight as this note is written; Auke checks the translations himself, which is the stated last step.

## 5b. The RNG order-dependence — write it out, do not just link the dossier

*Auke's instruction, 25 Jul: this one gets described in the handover, because it is the kind of thing a customer can hit and he is the one who has to explain it. Three parts, all measured; the options live in [[Dossier — post-load RNG stream sharing]].*

**What it was.** The AnyLogic-compat stub held **one random-number stream for the whole running process** — `Random(20240101L)`, created once and never restarted. The loader makes thousands of small random choices while building a model (which charging profile a vehicle gets, which load-pattern row a building gets), and each choice takes the next number off that stream. So a model loaded *second* in a process picked up where the first one stopped and made different choices, and got a different answer. Measured on BUSINESSPARK `consumed_MWh`, same code, same data, same machine: **47786.55129723124** as the first model in a fresh process · **47665.876366483215** after an earlier BUSINESSPARK load · **47954.4487810076** after an earlier WOONWIJK load — a **0.35 % spread from execution order alone**. WOONWIJK gained and lost a whole energy asset the same way (4429 ↔ 4430).

**Why it mattered.** 0.35 % is small next to the model's own uncertainty — nobody was making a wrong decision because of it. The problem was **reproducibility**: `CatalogServer` stays up and loads dataset after dataset, so the same customer asking for the same scenario could get a different number depending on how long the server had been running and what had been asked before. No bug to point at, no way to reproduce the customer's screenshot. That is the failure this fix was bought to prevent.

**What we did.** The stream now restarts at its fixed starting number at the beginning of every model load, at the single point every model build passes through. Every load therefore behaves like the first load in a fresh process. Gate `:merged:test` green; the new test `RngResetOrderIndependenceTest` builds **three models in ONE process** (BP, WW, BP) and all three land on their anchors bit-exact. **Red-proofed and reverted**: with the fix switched off, build 2 dropped back to `16909.606163049913` against the WOONWIJK anchor `16923.768896245` (−0.084 %) with 4430 assets — the pre-fix number reproduced on demand. **Rollback is one word** (`Agent.RESET_RNG_PER_MODEL_LOAD`), deliberately, because changing what numbers come out is a product decision the team may want to take differently.

**What is still open.** It is still *one* stream shared by every thread, and the server serializes per dataset, not globally — so two datasets served at the same time would interleave their draws. Read from the code, **never measured**; the dossier's recommended option (one stream per thread) closes it without changing any number. And this is reproducibility, **not** AnyLogic parity — see §9.

**One correction to carry**: the first write-up of this fix (in the code comment and in [[Log]]) also said post-load slider effects kept consuming the stream. A call-site census showed that does not hold — both have been corrected. Worth a sentence in the summary only if the dossier is discussed; worth knowing either way, because it is the sort of thing Ate will check.

## 6. The four things that must be said, and why each is delicate

### 6.1 The self-merge deviation — Auke's decision, presented for ratification
**Fact**: sessions self-merged their own PRs on green CI all weekend; nobody reviewed anybody. That is a deliberate departure from normal practice, taken by Auke because the team was away and a merge queue with no reviewers is a stall, not a safeguard.
**How it must be framed**: as *his* process decision, put to Erik and Ate for ratification — not as something the AI did and is now reporting. The supporting facts are strong: 0 reverts, 0 red merges, every merge gated on 4 bit-exact anchors, and Ate's review of the weekend's code starts Monday as a new iteration with its own issue. The one red event ([PR #39](https://github.com/Zenmo/lux2/pull/39)) never reached `main` — CI caught it in 92 seconds.
**Do not**: bury it, or present it as obviously correct. It is the item most likely to cost trust if it looks like it was slipped through.

### 6.2 Coverage honesty
**Fact**: the old model had 213 controls; **51** were ported before this weekend. The five new screens are the *remake's* design on top of that baseline, not the closing of the remaining 162. Each screen declared its own coverage in its PR body — screen ④ ships **13 of 43** controls live with **30 disabled and the reason shown on screen**, screen ③ has 5 of 10 filter values live with the missing field named.
**How it must be framed**: state the number before anyone discovers it. "Blocked-honest" — a control that is served as data, rendered, and disabled with its reason visible — is a deliberate design choice and should be presented as one, because it is the opposite of a demo that hides its gaps.

### 6.3 The Svelte question — Ate asked it, and half-answered it himself
**Verbatim, from issue #14** (he wrote it in Dutch, addressed to Erik): he asks whether Auke should take anything on board about whether or not to use Svelte, says he thought Erik might have had something different in mind, and asks whether Erik had thought about how it should all work. Then his own edit: from his own research it seems to fit the architecture they want, so that is at least good — though he notes he does not oversee everything.
**How it must be framed**: acknowledge the question was asked *and* that he did his own homework and came back positive. Do not treat it as settled by his edit — the answer belongs to Erik, and Track K is exactly where that architectural say lands. The honest position: Svelte is what the pre-existing lux-refactor frontend already used, so this weekend inherited it rather than chose it.

### 6.4 Credit — Bas & Kofi, by name
**Fact**: the UI remake is **Bas & Kofi's design work** — `zero_Interface-Loader@main_UI-remake` (95 commits / 77 files), `zero_results_UI@main_UI-remake` (34 / 64). The five screens are their design, re-implemented in Svelte.
**How it must be framed**: name them early, not in a footnote. And note for Kofi specifically: he does not speak Dutch, and A-16 — the bilingual interface — is being delivered this weekend partly for him. That connection is worth making out loud.

## 7. Two things to hand over, and one attribution to get right

- **[PR #39](https://github.com/Zenmo/lux2/pull/39) → Ate.** Loader split into 7 thematic classes, `HeadlessLoader` −76%, 139/139 members byte-identical, **both CI jobs now green** (compile 3 m 11 s, anchors 7 m 22 s). It is his to review, rename and merge; nobody else touched that branch. The formatter run deliberately excluded all loader files so his diff stays clean — say that, it is a courtesy he can verify.
- **One small note for Ate alongside #39**: the overnight documentation unit ([PR #47](https://github.com/Zenmo/lux2/pull/47), merged) stamped 33 of the 34 ported scaffolding files with a one-line origin marker (`PORT-DOC (bucket B)` — it says who wrote the file's text, so port-session notes can't be mistaken for AnyLogic originals) and added the repo's first 6 package docs; **existing javadoc was left untouched and no code line changed**. The one unstamped file is his `HeadlessLoader.java` — deliberately skipped because #39 owns it; the marker and the loader package doc land right after he merges (folded into U5 of [[Run plan — wave 2, unattended overnight]]). Auke reviewed and retired this 25 Jul (card A-25).
- **[[Kotlin middleware — Track K research]] → Erik.** Recommendation is a **split**: the typed-DTO contract half is sound and already Zenmo production reality (`lux-data-portal` runs KMP → typed npm + JVM jars; 302 of 394 commits are Erik's; one such jar is already on lux2's classpath). The state/service half is his #2 design. Neither was implemented this weekend — that is Auke's A-04 call.
- **The attribution to get right**: the one red PR was **a Claude session's error**, not Ate's and not Erik's. Repo-wide the commit ledger reads 146 Auke / 7 Erik / **0 Ate**. If the red event comes up, whose it was should be stated plainly and without drama.

## 8. Two gifts for Erik, both small and both precise

- **His `anylogic-compiler` was validated against the port** — his own tool converted the `.alp`, and a spot-check came out **token-identical** to what the weekend's codemod produced. Evidence: `lux2-vault\Log-sessions\track-c.md` §"The `anylogic-compiler` spike". One honest refinement to offer him: his tool emits explicit single-type imports (94 lines in `DoubleCompare.java`) where the codemod keeps AnyLogic's 7-line wildcard prelude for traceability against `_alp` — and Google Java Style §3.3.1 forbids wildcards, so **his tool does the right thing and ours does the traceable thing**. If the toolchain moves to his compiler, that deviation should be revisited.
- **`:shared` described honestly**: it is still the generated Kotlin-Multiplatform **template — 45 lines total** (`Greeting.kt` 11, `GreetingUtil.kt` 3, `Platform.kt` 6, `Platform.js.kt` 14, `SharedLogicCommonTest.kt` 11), re-counted for this note. The root npm workspace already wires its JS output into the frontend. Saying "we have a shared Kotlin module" without that number would be the single most overclaimable sentence in the package.

## 9. What must NOT be claimed

*The same list as a standing rule, outside this debrief: [[What must never be claimed about this port]].*

- **Not "the port is finished."** See [[Port completeness register]].
- **Not "parity with AnyLogic."** The anchors make us **self-consistent**, not AnyLogic-equal. The seed fix removed build-order dependence; it did not establish AnyLogic equality, which still needs a pinned-randomness manifest.
- **Not "the RNG problem is solved."** The build-order half is, measured (§5b). The remaining live exposure — two datasets sharing one static stream — is dossier (i) and has never been measured. The vault's *own* previous claim about slider-added hobs turned out not to hold; the dossier, the code comment and [[Log]] are all corrected.
- **Not human-time equivalents for AI work.** No "this would have taken a team months".
- **Not "213 controls ported."** See §6.2.
- **Nothing that contradicts a merged PR.** That is the acceptance criterion for the whole package: if a sentence in the summary and a PR body disagree, the PR wins and the sentence goes.

## 10. Demo tip, from screen ⑤

Capacity-sharing **only moves totals when a connection is capacity-bound**. If you demo it on a connection with headroom, nothing visibly happens and it looks broken. Pick one whose battery clips. The mechanism is named in `lux2-vault\Log-sessions\g4-5-ehub.md`.
