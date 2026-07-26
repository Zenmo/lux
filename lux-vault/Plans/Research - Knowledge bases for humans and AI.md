# Research - Knowledge bases for humans and AI

*Written 26 Jul 2026, on Auke's question: providing context to LLMs looks like the old "knowledge base for new employees" idea — what carries over from that research, how far is LLM-maintained knowledge studied, and where does Obsidian sit in the landscape? Produced by a 15-agent research swarm: 6 research lenses, each fact-checked against the live web by an adversarial verifier, plus a completeness critic and 2 gap-fill agents (~1.29M tokens, 366 web fetches/searches). Start here; the detail lives in three companion notes:*

- *[[Research - Lessons from knowledge management research]] — what 30 years of knowledge-management, onboarding and Wikipedia research established*
- *[[Research - Measured evidence on AI memory and AI-maintained notes]] — what is actually measured about LLM memory, LLM-written docs, and the token economics*
- *[[Research - Obsidian and the markdown tool landscape]] — the timeline of who built what, the file conventions, and the competing tools*

## Summary

The employee-onboarding analogy is sound and has become the organizing idea of a whole field. Company knowledge bases historically failed at an estimated 50–70% rate, and the causes were maintenance cost, staleness and misaligned incentives — not technology. Those are exactly the costs LLMs collapse: the model can now write and reorganize the notes. What the measured evidence adds: the *writing* cost is gone, but the *curation* cost is not — the one controlled study of context files found human-curated minimal files help while LLM-generated verbose ones hurt, and every successful production system (OpenAI, Anthropic, Devin) keeps a human review gate. Between 2023 and 2026 the research and practitioner worlds converged, largely independently, on the same shape: a small, always-loaded index; detail in linked, dated, atomic notes loaded on demand; consolidation done offline from ground truth rather than by summarizing summaries; hard rules in hooks and CI gates, not prose. Plain markdown in a git repository is the format this converges on, Obsidian is its most-used human window, and the practice is officially embraced by Obsidian itself (agent skills Jan 2026, agent CLI Feb 2026). The deepest precedent for humans and automated agents co-editing one knowledge base is Wikipedia, which has 20 years of measured governance experience that maps almost one-to-one onto a git vault. The least-charted corner of the whole field is precisely a multi-human team vault run with parallel agent sessions — the closest published patterns are from 2026 and single-author.

## The three questions, answered short

**1. What carries over from knowledge-base / onboarding research?** A lot, and the mapping is now made explicitly in the literature (Ethan Mollick's "On-boarding your AI Intern", Jun 2023; Anthropic's own "describe your tool as you would to a new hire", 2025; a formal framework paper, Mar 2026). What transfers: role clarity is the strongest onboarding lever (its agent equivalent is the working agreement); teams run on an *index* of who-knows-what, not on shared full knowledge, so a good cockpit note is a map, not an encyclopedia; documentation decays as a rule (measured since 2003) so decay management must be scheduled; and Google's docs-as-code fix (owner, git, one canonical place, doc bugs) is the strongest transferable success pattern. What does not transfer: the social half of onboarding, and knowledge that resists being written down at all (Polanyi's tacit knowledge — the standing limit on every written KB, LLM-era included). Detail: [[Research - Lessons from knowledge management research]].

**2. How far is LLM-created-and-maintained knowledge researched, and what does it say?** The field is young but busy, and it validates the vault shape specifically: linked atomic notes maintained by the model (A-MEM, NeurIPS 2025 — explicitly a Zettelkasten); offline consolidation passes measurably help (+13–18% accuracy, ~5× compute saving — Letta/Berkeley 2025); file-based memory a coding agent can grep beat a vector database 72.5% vs 48.5% on the newest benchmark (May 2026). The failure modes are equally measured: iterative re-summarizing distorts facts ("broken telephone", ACL 2025), grounded summarization still errs ~2–4% per pass even for the best models, and agent memory can be poisoned by planted text (80–95% attack success in lab settings). Every working production system therefore lands on the same pattern: model proposes, human disposes — review at write time for anything externally sourced or high-stakes, spot-checks at consolidation, and a scheduled "is this still true?" pass. Token cost itself is now trivial (prompt caching makes even a large always-loaded file cost cents to a few dollars per day); the scarce resource is model attention and human editorial judgment. Detail: [[Research - Measured evidence on AI memory and AI-maintained notes]].

**3. Where does Obsidian sit, and what competes?** The Obsidian-vault-shared-with-AI pattern has three documented waves: AI plugins inside Obsidian (2022–2023, now million-download scale), MCP servers connecting external LLMs to vaults (from Nov 2024, four days after MCP shipped), and coding agents pointed at vaults with a CLAUDE.md at the root (2025→genre by 2026). Obsidian's CEO has made plain-text-for-agents the official position and shipped agent tooling. The market splits into three camps — plain files (Obsidian, git repos, Basic Memory), cloud databases (Notion, Tana, …), and memory-as-a-service (Mem0, Zep, built-in memories) — and teams that pair humans with coding agents are converging on the first: markdown in the repo, commit/PR review, Obsidian as the human viewer. That is the architecture this vault already runs. Detail: [[Research - Obsidian and the markdown tool landscape]].

## The best practices, distilled

Each tagged: **[measured]** = controlled study or hard telemetry · **[consensus]** = converged practitioner/vendor practice · **[folklore]** = widely repeated, no direct measurement.

**Shape of the knowledge base**

1. **Small always-loaded index, detail on demand.** A focused ~300-token prompt beat the same content inside ~113k tokens; a curated ~1.8k-token memory beat 26k-token full context on accuracy *and* cost. **[measured]** (Chroma 2025; Mem0 2025 — vendor-run)
2. **The index is a map, not an encyclopedia.** Pointers to where knowledge lives (a repo map, a "start here") — the transactive-memory finding from team research, reinvented by every agent framework. **[measured in teams, consensus for agents]**
3. **Lead with role clarity.** The strongest lever in the onboarding meta-analysis (70 samples); its agent form is a working agreement stating role, boundaries, definition of done. **[measured for humans, consensus for agents]**
4. **Atomic, linked, dated notes; new information updates old notes instead of only appending.** Academically validated as agent memory (A-MEM, NeurIPS 2025). **[measured]**
5. **Separate the types: stable agreements/facts · episodic log · procedural runbooks.** Converged taxonomy of the 2025-26 memory literature; procedural runbooks are the part proven to transfer between models. **[measured]**
6. **Timestamp every fact; supersede rather than silently delete.** Temporal questions are the single biggest measured memory failure; Claude Code now stamps ISO dates on memory writes for this reason. **[measured]**

**Maintaining it**

7. **Treat context files as code:** git, a named owner, one canonical location, prune when behavior drifts, test edits by observing behavior. Google's documented fix for docs decay, inherited for free by a vault in a repo. **[consensus, strong pedigree]**
8. **The deletion test, per line:** "would removing this cause mistakes?" Bloated always-loaded files measurably cost money (+20% inference cost, no success gain in the one controlled study) and are widely reported to dilute instruction-following. **[measured cost; effectiveness folklore]**
9. **Length rules of thumb — ~200 lines for the always-loaded file, ~50 for handoffs — are folklore**, anchored indirectly to real context-rot measurements but never directly tested. Useful defaults, not laws. **[folklore]**
10. **Append during work; consolidate in a separate offline pass that re-derives from ground truth** (code, transcripts, commits) — never summarize summaries. Iterative regeneration measurably distorts; offline consolidation measurably helps. **[measured]**
11. **Schedule a staleness pass** ("is this still true?", monthly-ish) — a stale instruction file actively misleads an agent that follows it with perfect compliance. **[consensus; no longitudinal data exists yet]**
12. **Human review concentrates at three points:** at write time for externally-sourced or high-stakes facts; spot-checks at consolidation (the ~2–4% per-pass error floor); the calendar sweep. The human role shifts from author to editor — that shift *is* the cost reduction. **[triangulated; no study measures the residual review-hours]**

**Governance (from Wikipedia's 20 years of humans + bots)**

13. **Approve tasks, not agents:** a standing mandate per task type, granted after a supervised trial. **[measured at Wikipedia scale]**
14. **Label agent activity so humans can filter it; keep reverts cheap; honor per-page opt-outs; keep a kill switch; no mass cosmetic edits.** All directly transplantable to commit conventions, git revert, frontmatter flags, revocable mandates. **[measured at Wikipedia scale]**
15. **When an agent rejects or rewrites a human's contribution, it must explain and open a discussion path.** Silent automated rejection is the best-supported cause of Wikipedia's post-2007 editor decline. **[measured]**
16. **Hard rules go in deterministic mechanisms (hooks, CI gates), not prose** — markdown instructions are advisory. **[consensus, vendor-stated]**

## This vault, held against those practices

Facts first: the vault already implements most of the list — 1–3 ([[Start here]], [[Repo map]], [[Workflow]]), 5 (fixed places: agreements / [[Log]] / tool prods), 7 (vault in git, commits ride with the work), 13–15 (per-task mandates after trial, `board:`/`[skip ci]` labeling, personal-area demarcation, "measured on `<sha>`" provenance), 16 (gate scripts, hooks, CI). It was built from the working agreement, not from this literature — the convergence is itself a data point that these patterns are attractors.

Gaps against the list, stated as observations (nothing here needs an answer; if any is wanted, say so):

| Practice | Where the vault stands today |
|---|---|
| 6 · dated facts | Code numbers carry "measured on `<sha>`"; prose notes mostly carry no date-of-truth. A one-line `*checked: 2026-07-26*` habit on load-bearing claims would close it. |
| 8–9 · deletion test | [[Workflow]] is always-loaded and has grown by accretion (the growth mode the Agent-READMEs study measured in 69.9% of real context files). It has never had a pruning pass. |
| 11 · staleness pass | No scheduled "is this still true?" sweep exists for the always-loaded notes. |
| 12 · write-time review | External facts (web research, like this note) enter the vault unmarked; a "source: external, unreviewed" tag is the cheap version of the poisoning hygiene the security literature converges on. |

## Where the evidence is thin — read the confident sentences above with this in mind

- The central "human-curated beats LLM-generated" number comes from **one unreplicated preprint** (ETH Zurich, Feb 2026, one benchmark family).
- **Every headline memory-improvement figure is vendor-run** (OpenAI, Anthropic, Mem0), and the field's own benchmark disputes show scores swing ~25 points on evaluation choices alone.
- Nearly all measured evidence is **coding agents on software repos**; a mostly-prose team vault like this one is measured almost nowhere.
- **No longitudinal study of context-file decay exists** — how fast a CLAUDE.md rots is unknown; the pruning advice is KM analogy.
- The security numbers (80–95% poisoning success) are **lab attacks on vector/graph memory stores**; nobody has assessed the threat model of a git-mediated, human-reviewed markdown vault.
- **Concurrency is unresearched**: parallel agent sessions plus multiple humans writing one file-based KB appears in no study found; the prompt-commit / single-writer-path / lock conventions this repo uses are ahead of the published literature, and unvalidated by it.
