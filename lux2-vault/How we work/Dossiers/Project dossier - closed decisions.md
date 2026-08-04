# Project dossier — closed decisions and standing answers

*Read when a question comes back that already has an answer. Everything here is settled; if a session finds itself re-opening one of these, the answer is "no, this is closed". State as of 4 August 2026.*

## Parity with AnyLogic is signed off, and never re-raised

L9.2 — the formal parity sign-off of the AnyLogic→Java migration — was signed off by Auke, the named domain authority, on 25 July 2026, with Ate concurring on first look. The record, with its evidence, is in [[Decision archive]]. **Standing rule for every session:** no note, plan, question or agenda treats pre-weekend parity or L9.2 as open or pending. Parity work on code written after 25 July (anchors, harness, anchor-continuity checks, Ate's new review) is legitimate and always opens as a **new issue about new code** — never as a continuation of, or a pointer back to, the migration sign-off.

Related and equally standing: the six things that may never be claimed about this port are in [[What must never be claimed about this port]]. Check any summary, pull-request body or demo text against that list before it reaches anyone.

## What needs permission, and what does not

The permission gate is about **customer-facing surfaces**: a published text, a live production UI, anything an audience sees. Those are never changed without explicit permission. Internal files and pre-production code are free — the vault, and LUX2's own code until it ships. So once a piece of work is approved, no fresh permission is sought for each edit to pre-production code; the gate returns the moment a surface becomes customer-facing.

The rule descends from an incident in another project, where text in a book about to be published was changed silently. That is what the gate is for: stopping silent changes from reaching an audience, not slowing internal iteration.

## The project runs in English

Notes, plans, commit messages, code comments and chat are English, and stay English when Auke writes Dutch. Two reasons that still hold: the repo is shared with a developer who writes English, and the predecessor repo was Dutch, which makes mixed-language carry-over a live risk.

**Known and deliberate exceptions**, not defects to fix unasked: Dutch KPI names (GTO, netbelasting, gelijktijdigheid) are domain terms and stay as identifiers; the Java packages and classes keep the older *Zero* name. The interface itself was taken to English (the count of the day is in [[Start here]]), but code comments and a handful of labels the engine sends are still Dutch — those are a job of their own, not something to translate in passing.

## Where this came from

Distilled on 4 August 2026 from the session memory that used to sit outside this repo in `C:\Users\auke\.claude\projects\C--dev-lux2\memory\` (the files `parity-signoff-closed.md`, `customer-facing-gated-internal-free.md` and `project-language-english.md`) and from the "committing and merging" section of [[Workflow]] as it read before that date. The originals are in `C:\quarantaine\claude-reset-2026-08-04\`.
