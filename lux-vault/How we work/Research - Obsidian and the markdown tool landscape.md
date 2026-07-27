# Research - Obsidian and the markdown tool landscape

*Companion to [[Research - Knowledge bases for humans and AI]]. The lay of the land: who built what and when around markdown knowledge bases shared by humans and AI, which file conventions exist, and how the competing tools compare. Dates and counts fact-checked against the live web 26 Jul 2026; unverified items are marked.*

## Summary

The idea of a plain-markdown vault read and written by both humans and AI arrived in three documented waves: AI plugins inside Obsidian (2022–2023, now at million-download scale), MCP servers connecting outside LLMs to vaults (from November 2024, four days after MCP itself shipped), and coding agents pointed at vaults with a context file at the root (2025, a full genre by early 2026). Obsidian made it official policy: its CEO argues plain local files are "ideal for LLMs", shipped agent skills (Jan 2026, 43k+ GitHub stars) and an agent CLI (Feb 2026), while keeping the app itself AI-free. In parallel, the coding-agent world grew its own file conventions — CONVENTIONS.md, .cursorrules, llms.txt, Memory Bank, CLAUDE.md, AGENTS.md, Skills — which converged on the same rules from a different direction. The tool market splits into three camps: plain files (Obsidian, git repos, Basic Memory), cloud databases (Notion, Tana, and kin — agent-reachable only through APIs, with lossy exports), and memory-as-a-service (Mem0, Zep, the built-in memories of ChatGPT and Claude — complements, not substitutes). Teams pairing humans with coding agents are converging on markdown in the git repository with Obsidian as the human window — and the specific configuration of a *multi-human team* vault co-run with parallel agent sessions is the least-documented corner of the field; the closest published patterns date from 2026 and are single-author setups.

## The timeline — who got here, and when

**Roots (pre-agent):**
- Ward Cunningham's WikiWikiWeb (1995) — the shared human-editable knowledge base itself.
- Docs-as-code movement (~2015–2017) — documentation in git, reviewed like code.
- Dan Shipper, "The End of Organizing" (Jan 2023) — the earliest clear "stop organizing notes; LLMs will tag, link and resurface them."
- Steph Ango (kepano, Obsidian CEO), "File over app" (1 Jul 2023) — plain files outlast apps; the essay contains no mention of AI; its AI reading was added later, by him among others.

**Wave 1 — AI inside Obsidian (2022–2023):** Text Generator (Feb 2022); Smart Connections (Brian Petro, Jan 2023; ~1.06M downloads); Copilot for Obsidian (Logan Yang, Mar 2023; 1M+ downloads); Khoj (roots 2021, YC S23); later Smart Composer (Nov 2024).

**Wave 2 — MCP opens the vault to outside LLMs (from Nov 2024):** MCP ships 25 Nov 2024; the first Obsidian MCP server appears 29 Nov 2024 (on coddingtonbear's pre-existing Local REST API plugin); dozens follow.

**Wave 3 — coding agents in the vault (2025–2026):** Claude Desktop writing into a vault via MCP for real work (Greg Baugues, Apr 2025); by late 2025/early 2026 "run Claude Code inside the vault with a CLAUDE.md at the root" is a genre (Reitz, Imhoff, Crist, packaged skills).

**Official embrace (2025–2026):** kepano states plain-text vaults are "ideal for LLMs" and cloud-app agents will lag agents that work on your files (Sep 2025); obsidian-skills repo (created 2 Jan 2026; 43.3k stars by Jul 2026); Obsidian CLI for agents in v1.12 early access (10 Feb 2026).

**Mainstreaming (2026):** Andrej Karpathy's "LLM wiki" (X post 3 Apr, gist 4 Apr 2026; 16M+ views): raw sources / an LLM-maintained interlinked wiki / a schema file, with ingest–query–lint operations; "unlike RAG, the wiki is a persistent, compounding artifact." Replications and Obsidian-specific frameworks followed within weeks.

**Team-shaped precedents (the thinnest layer):** Steve Phelps, "A Shared Memory for Claude Code" (25 Feb 2026) — a git-backed vault as shared memory across sessions and engineers; Basic Memory (repo Dec 2024; "structured Markdown files that humans and LLMs both read and write", markdown + SQLite index + MCP, Obsidian-compatible; free local, $15/seat cloud); Mercari's monorepo practice (Oct 2025) including agents that patch the rule files from merged PRs (cited in several sources; not independently verified); multi-agent shared-vault writeups (Jun–Jul 2026). Published multi-human + multi-agent team vaults: essentially none found — that corner is where this vault operates.

## The context-file conventions, one line each

| Convention | Origin | Status / evidence |
|---|---|---|
| CONVENTIONS.md (Aider) | Paul Gauthier, 2024 | Earliest mainstream conventions file; loaded read-only each chat |
| .cursorrules → `.cursor/rules/*.mdc` | Cursor community, 2024 → 2025 | Composable scoped rules; official guidance: ≤500 lines per rule |
| llms.txt | Jeremy Howard, 3 Sep 2024 | Widely published, rarely read: 97% of files across 137,210 domains got zero named-AI requests (Ahrefs, Jun 2026); coding agents are the only real consumers, Claude Code the #2 fetcher |
| Memory Bank (Cline) | Nick Baumann, 6 Feb 2025 | Six markdown files the agent reads at start and updates after work — the earliest widely-copied "agent maintains its own KB" recipe |
| CLAUDE.md | Anthropic, best-practices post 18 Apr 2025 | Short, pruned, git-committed, tested like code; "bloated files cause Claude to ignore your actual instructions" |
| "Context engineering" | named Jun 2025 (Lütke, Karpathy, Willison) | The discipline's name; Anthropic's Sep 2025 essay: context is a finite attention budget |
| AGENTS.md | OpenAI + Amp/Jules/Cursor/Factory, Aug 2025 | Cross-tool standard, 60k+ repos (self-reported), Linux Foundation since Dec 2025. Claude Code reads CLAUDE.md, not AGENTS.md — bridging is one `@AGENTS.md` import line |
| Agent Skills | Anthropic, Oct 2025 (open standard Dec 2025) | Progressive disclosure: names/descriptions preloaded, bodies on demand |
| spec-kit / spec-driven development | GitHub, releases from Aug 2025 | Gated Specify→Plan→Tasks→Implement in markdown artifacts; contested for small tasks |
| Handoff files | practitioner consensus 2025–2026 | ≤~50 lines, file-and-value specific, overwrite not append — the pattern of starting each session from a distilled note |

## The live controversies

- **Always-inline vs load-on-demand.** Anthropic's guidance pushes rarely-needed knowledge out to skills; Vercel's eval found the opposite on their corpus — a compressed 8KB index inline scored 100% vs 79% for skills, because agents skipped invoking the skill in 56% of cases. Emerging synthesis: inline a compressed index, progressive-disclose the bulk, and verify with your own evals. (Single-corpus evidence on both sides.)
- **Flat files vs a retrieval layer.** File/runbook memory beat RAG 72.5% vs 48.5% on LongMemEval-V2 (May 2026); the counter-essay "Stop Calling It Memory" (Mar 2026) argues flat markdown stops scaling past a few hundred notes without an index. Both can be right at different scales; the crossover is unmeasured. Details in [[Research - Measured evidence on AI memory and AI-maintained notes]].
- **Whether plain files scale at all — the Logseq datapoint.** Logseq, the second markdown PKM tool, pivoted to a SQLite "DB version" (beta 13 Jul 2026) after file-based graphs over ~2,000 pages took minutes to load; the two formats don't interoperate, and markdown sync is "planned". A cautionary tale about the file thesis at scale — and about database pivots: the split cost it its plain-file story.

## The tool landscape in three camps

**Camp 1 — plain files (agent-native):**
- **Obsidian** — free for commercial use since Feb 2025 (Sync $4/user/mo); vault = folder of .md; official agent skills + CLI; the least locked-in GUI tool surveyed.
- **Git repo as the KB** — AGENTS.md/CLAUDE.md plus a docs or vault folder, PR-reviewed; the "repository replaces the wiki" thesis (TechEmpower, Jun 2026) with CI gates flagging code changes that lack doc updates.
- **Basic Memory** — the productized human+AI shared markdown KB (see timeline).
- **Foam** (alive, low momentum) · **Dendron** (maintenance mode since Feb 2023) · **Logseq OG** (markdown fork of the split product).

**Camp 2 — cloud databases (agent-reachable, lossy exports, no git review):** Notion (strongest: hosted MCP, custom agents at $10 per 1,000 credits since May 2026; markdown export drops views/formulas/history) · Tana · Capacities · Anytype (local-first, E2E, official API+MCP) · Heptabase · Reflect · Mem 2.0 · Roam (legacy, $15/mo) · Microsoft Loop (no public API, PDF-only export — least agent-accessible surveyed) · NotebookLM (read-only grounding tool, not a read/write KB).

**Camp 3 — memory-as-a-service (complements, not substitutes):** Mem0 (~$24M Series A), Zep, OpenAI's Dreaming memory, Claude's auto-memory. These solve per-agent conversational recall in mostly-opaque stores; a team KB needs the human-readable layer regardless. Claude Code's variant is notable for being markdown-on-disk — the same paradigm as a vault.

## What teams pairing humans with coding agents converge on

Stated as the practitioner consensus of 2026, with its evidence being adoption and essays rather than controlled studies: **markdown in the git repository the agents already work in** — context files as the entry point, notes colocated with code, agent edits reviewed as commits/PRs, CI as the enforcement layer — **with Obsidian as the optional human-friendly window over the same files**. Cloud databases win only where non-technical consumers dominate and git review doesn't matter. This is the architecture this vault has run since 25 Jul 2026; the field's own name for the missing evidence is in [[Research - Knowledge bases for humans and AI]] § "Where the evidence is thin".
