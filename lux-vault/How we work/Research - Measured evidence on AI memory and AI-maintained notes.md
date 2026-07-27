# Research - Measured evidence on AI memory and AI-maintained notes

*Companion to [[Research - Knowledge bases for humans and AI]]. What is actually measured (2023–2026) about LLM memory, LLMs writing and maintaining knowledge bases, and the token economics of always-loaded context. Numbers cite their sources; vendor-run figures are marked as such. Fact-checked against the live web 26 Jul 2026.*

## Summary

The measured case for a curated external knowledge base — instead of "just use a bigger context window" — is strong and replicated: models use long contexts non-uniformly and degrade well below their advertised limits. The academic memory field converged on architectures that look like a vault: linked, atomic, dated notes that the model itself updates, plus an offline consolidation pass; the newest benchmark has file-based memory a coding agent can grep beating a vector-database approach 72.5% to 48.5%. On LLMs *maintaining* the knowledge: offline consolidation measurably helps (vendor and academic numbers), while the failure modes are equally measured — iterative re-summarizing distorts facts, grounded summarization has a ~2–4% per-pass error floor, and planted text can poison agent memory in lab settings. Production systems all converge on model-proposes-human-disposes. On cost: prompt caching has made always-loaded context nearly free in dollars (cents to a few dollars per day even for a large file); the scarce resources are model attention and human review, and the one randomized trial of AI-assisted work (METR 2025: developers 19% slower while believing themselves 20% faster) says to distrust self-reported savings throughout this field.

## Why bigger context windows don't remove the need

- **Lost in the Middle** (Liu et al., 2023): the U-curve — models use the start and end of a long context well, the middle badly. The most-replicated position effect; the reason important material goes at the top.
- **RULER** (NVIDIA, 2024): of 17 models claiming 32K+ tokens, only about half held the 85%-score passing grade at 32K. Advertised windows overstate usable ones.
- **NoLiMa** (Adobe, ICML 2025): remove literal word overlap between question and stored fact, and GPT-4o falls from 99.3% to 69.7% at 32K; most tested models fall below half their short-context baseline. Paraphrase-level recall — what a knowledge base needs — fails first.
- **Context rot** (Chroma, Jul 2025; 18 models incl. Claude 4, GPT-4.1, Gemini 2.5): performance degrades non-uniformly with input length even on trivial tasks; a focused ~300-token prompt beat the same content inside a ~113k-token prompt. Industry report with open replication toolkit.
- **RAG vs long context** (Google DeepMind, EMNLP 2024 Industry): full context wins on quality when affordable; a hybrid that retrieves by default and escalates matches it at a fraction of the cost — which is what a human curating "which notes enter this session" approximates by hand.

## The memory architectures that won — and their shape is a vault

- **Generative Agents** (Stanford, Apr 2023): memory stream + periodic **reflection** — the model compresses its own log into higher-level notes. Ancestor of every "LLM maintains its own notes" design.
- **MemGPT** (Berkeley, Oct 2023 → Letta): the LLM self-edits a two-tier memory (in-window core + on-disk archive) via function calls — the design that context-file tooling operationalizes.
- **A-MEM** (NeurIPS 2025): explicitly a **Zettelkasten** — atomic notes with tags and links, where new memories trigger updates to old ones. Beat state-of-the-art baselines across six foundation models. The closest peer-reviewed analogue of an Obsidian vault as agent memory.
- **Zep/Graphiti** (2025): every fact carries validity intervals; superseded facts are invalidated, not deleted — the systematic answer to staleness. (Vendor numbers, later disputed — see benchmark note below.)
- **Typed memory** is the converged taxonomy (2025-26 surveys): stable facts, episodic history, procedural runbooks — and **Memp** (2025) showed the procedural runbooks are the part that transfers from a stronger model to a weaker one.
- **LongMemEval-V2** (May 2026, 451 curated questions): framed as building an "experienced colleague"; an off-the-shelf coding agent operating over stored files scored 69.3%, a runbook method 72.5%, versus **48.5% for the RAG baseline**. The nearest peer-reviewed data point to "a grep-able markdown vault beats a vector database for project memory."
- The counter-position exists and is argued, not measured: flat markdown lacks querying, schema and concurrency, and past a few hundred notes needs an index layer (SQLite/embeddings) — the design hedge Basic Memory and Khoj already ship. At this vault's current scale (~40 notes), the grep side of the argument holds; the crossover point is unmeasured.

## Evidence that the model can maintain the notes

- **Offline consolidation ("sleep-time compute", Letta + Berkeley, Apr 2025):** a second agent reorganizing memory during idle time gave **+13–18% accuracy** and **~5× less test-time compute** for equal accuracy. The strongest quantitative support for append-then-consolidate.
- **OpenAI "Dreaming"** (production, 2024→2026): background memory consolidation; vendor-published recall rising **41.5% → 82.8%** across three generations (V3 rollout from 4 Jun 2026). Vendor-run, unaudited.
- **Anthropic memory tool + context editing** (Sep 2025): **+39%** on an agentic search eval, **−84% tokens** on a 100-turn workflow. Vendor-run.
- **Claude Code auto-memory** (v2.1.59, Feb 2026) is a production blueprint of the pattern: a MEMORY.md index (only the first 200 lines / 25KB load), topic files on demand, ISO-8601 timestamps on writes (since v2.1.214), a `/doctor` that proposes trims, and a consolidate-memory skill (merge duplicates, fix stale facts, prune the index).
- **RL-trained memory managers** (Mem-alpha, Memory-R1, 2025) beat hand-written memory rules — "how to curate" is itself learnable.
- Reconciling this with the finding that LLM-*generated* context files hurt (see [[Research - Lessons from knowledge management research]]): the two bodies of evidence differ in mode. One-shot verbose generation of overview prose measurably hurts; iterative consolidation that re-derives from ground truth under review measurably helps. The variable is curation quality, not authorship.

## The failure modes — equally measured

- **Broken telephone** (ACL 2025): iterative LLM re-generation chains cumulatively distort factuality; mitigations slow but don't stop it. The experimental analogue of summarizing summaries.
- **Model collapse** (Shumailov et al., Nature, Jul 2024): recursive self-consumption first accumulates distributional error, then permanently loses rare facts. The theoretical warning against ever letting derived text replace ground truth.
- **Hallucination floor in grounded summarization** (Vectara leaderboard, May 2026): best models **1.8–3.3%** error per pass; the harder-document refresh pushed several frontier reasoning models **above 10%**. Every consolidation pass carries this floor.
- **The most-studied real domain — clinical notes:** ~1–3% hallucination rates in the best framework studies, but a five-platform simulation measured a **mean 26.3% error rate** including fabricated examinations; universal human review remains the standard where individual errors are costly.
- **Structured generation with a verifier beats one-shot** (DocAgent, ACL 2025): dependency-ordered context building plus an explicit verification agent significantly outperforms a single summarize call.

## Memory as an attack surface

Lab attacks plant false memories that persist across sessions: **AgentPoison** (NeurIPS 2024) ≥80% success with under 0.1% poison rate; **MINJA** (2025) ~98% via ordinary queries; **MemGhost** (Jul 2026 preprint) 87.5% against one agent stack and 71.4% against Claude Code SDK agents via a single email. Defenses converge on the same controls good hygiene wants anyway: provenance on writes, audit logs, confirmation gates for anything from untrusted sources. Caveat that matters here: these are attacks on vector/graph memory stores with silent auto-writes; nobody has assessed a git-mediated vault where a human reads the diff. The transferable rule is narrower: externally-sourced text (web research, incoming mail) should enter the vault marked as such, and never as silent instruction.

## The economics — what "discipline becomes tokens" looks like measured

- **Prompt caching** (Anthropic Aug 2024: reads at 0.1× input price; OpenAI Oct 2024: automatic, 50%→90% discounts; Gemini: ~90% + cheap explicit storage). List-price arithmetic: a 2,000-line (~25K-token) always-loaded file across a heavy ~300-request day ≈ **$6/day** cached (vs ~$37.50 uncached) at Opus-tier prices; a 200-line file ≈ **$0.60/day**. Raw token cost of context discipline is a rounding error next to anyone's time.
- **The behavioral cost is the real one:** the single controlled study of repo context files (ETH Zurich, Feb 2026, unreplicated) measured **>+20% total inference cost** with no general success gain — the file changes agent behavior, not just the token bill. Explicit instructions helped; overview prose didn't.
- **Human hours saved by LLM-maintained docs: essentially unmeasured.** The quantified fragments: DeepWiki generated wikis for ~30,000+ repos for a reported ~$300K of compute (≈$10/repo — creation cost, not hours saved); Swimm's best case study (4.5 h/week/developer) is vendor-reported and pre-dates its LLM features; Devin's Knowledge ships suggest-then-approve plus a weekly agent-run dedup sweep, with no published numbers.
- **The standing caution — METR RCT (Jul 2025):** 16 experienced maintainers, 246 real issues; AI-assisted developers were **19% slower** while believing they were **20% faster**. Any self-reported "the AI saved us N hours" carries a demonstrated ~40-point perception bias.
- Net: the cost did not disappear, it moved — from writing the notes to deciding what stays in the always-loaded window and reviewing what the model wrote.

## A note on benchmark trustworthiness

The public Zep-vs-Mem0 dispute moved one headline score 84% → 58.44% → 75.14% purely on evaluation choices, and the standard LoCoMo judge was shown to accept ~63% of deliberately wrong-but-topical answers. Treat any single memory-system score as ±15 points, and vendor-run numbers (Dreaming, +39%, Mem0's 66.9%) as directional, not settled.
