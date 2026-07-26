# Research - Lessons from knowledge management research

*Companion to [[Research - Knowledge bases for humans and AI]]. What the older literatures — corporate knowledge management (KM), employee onboarding, software documentation, and Wikipedia's humans-plus-bots — established, and which of it transfers to giving LLMs context. Sources fact-checked against the live web 26 Jul 2026; anything unverified is marked.*

## Summary

Corporate knowledge bases failed at an estimated 50–70% rate, for reasons that were human, not technical: maintenance cost, content going stale within months, and the person doing the documenting not being the person who benefits (Grudin's classic incentive result, 1988). The LLM setting structurally weakens exactly those failure drivers — the writer and the beneficiary become the same person, and the writing itself can be delegated — which is the strongest argument that this generation of knowledge bases can succeed where the 1990s–2000s wave failed. The standing limits also transfer: part of what makes a team productive can never be written down (tacit knowledge), teams run on an index of who-knows-what rather than shared content (transactive memory), and role clarity — not document volume — is what makes a newcomer productive (onboarding meta-analysis). The single richest and least-cited precedent is Wikipedia: twenty years of humans and automated agents co-editing one knowledge base, with a measured governance stack (per-task approval with trials, error budgets, opt-out marks, kill switches, labeled bot identity) that maps almost line-by-line onto a git-mediated vault.

## Why company knowledge bases failed — the numbers

- Commonly cited failure estimates for KM initiatives: **50–70%** (synthesis: Frost 2014; estimate-grade, not a measured rate — the 70% means "did not accomplish objectives").
- The "KM is dead" debate is real: Wilson's "The nonsense of knowledge management" (2002) argued only information and work practices can be managed, not knowledge; Davenport declared KM "gasping for breath" (WSJ, 24 Jun 2015); Nakash & Bouhnik (2021) counter that it changed form rather than died. What survived is the information-and-work-practices layer — which is exactly what a context file encodes.
- **Grudin (CSCW 1988):** groupware fails when those doing the extra work are not those reaping the benefit. Measured at scale in GitHub's 2017 Open Source Survey (5,500+ respondents): **93%** hit incomplete or outdated docs, **60%** rarely or never write any.
- Empirical KMS-resistance work attributes non-adoption to status-quo bias and inertia, not tool quality (Li et al. 2017; attribution not independently re-verified).

The LLM-era change, stated plainly: the two historically binding constraints were gathering time and discipline. Delegating authorship to the model attacks the first directly. The second shrinks but does not vanish — see the curation evidence in [[Research - Measured evidence on AI memory and AI-maintained notes]].

## The standing limit: knowledge that can't be written down

Polanyi (1966): "we can know more than we can tell." Nonaka & Takeuchi's SECI model (1995) makes externalization — turning tacit into explicit knowledge — one costly step in a cycle, and Collins' refinement splits tacit knowledge into a documentable-at-a-cost part and a part (somatic, collective) that resists documentation entirely. This limit applies to LLM context files exactly as it did to binders. Two recent developments: LLM interview-agents that iteratively draw undocumented knowledge out of employees have been demonstrated (Zuin et al., IJCNN 2025), and a "GenAI SECI" framework paper appeared in 2026 — i.e., LLMs lower the cost of the externalization step, which is the academic form of "the model writes the notes while you talk."

## Teams run on an index, not an encyclopedia

Transactive memory systems research (Wegner 1987; Lewis 2003, validated scale): team performance tracks a shared *directory* of who knows what — specialization plus knowing where to look — not shared full knowledge. The transfer is direct: a cockpit note ([[Start here]], [[Repo map]]) works as that directory. The 2025-26 multi-agent LLM literature is importing the same concept for fleets of agents.

## What onboarding research actually found

- **Bauer et al. meta-analysis (J. Applied Psychology 2007, 70 samples):** newcomer productivity is mediated by role clarity, self-efficacy, and social acceptance — and role clarity is the strongest lever. Only role clarity transfers to an agent; its form is the working agreement (role, boundaries, definition of done).
- **Microsoft field studies:** new developers are blocked by missing institutional context and unanswered questions, not by technical setup (Begel & Simon, ICER 2008 — 8 developers, 85 observation hours); question-asking dominates successful remote onboarding (Rodeghero et al., ICSE-SEIP 2021 — 267 hires).
- The matching agent finding: onboarding happens by iteration, not document dump — sessions surface corrections, and the corrections get codified back into the context file. Real context files are observed to grow exactly that way (frequent small additions — the 2,303-file study below).

The onboarding analogy itself has a dated history: Ethan Mollick, "On-boarding your AI Intern" (Jun 2023) → Anthropic institutionalizes it ("describe your tool as you would to a new hire"; a skill is "an onboarding guide for a new hire", Sep–Oct 2025) → a formal KM-theoretic treatment unifying Polanyi/Nonaka/Szulanski with agent context (Bakal, "Knowledge Activation", Mar 2026 — cited widely, not independently verified in this pass).

## Documentation decays — measured, and the fix that worked

- Lethbridge, Singer & Forward (IEEE Software 2003): documentation is frequently out of date, often too voluminous, partly untrusted — yet still useful. Decay is the rule, not an exception.
- Google's fix (Software Engineering at Google, ch. 10): docs became the #1 internal developer complaint; the remedy was **docs-as-code** — version control, a named owner, one canonical location, doc bugs. A vault inside the repo inherits this pattern for free.
- The first large study of agent context files (**2,303 CLAUDE.md/AGENTS.md files from 1,925 repos**, Nov 2025): they behave like config code, grow through frequent small additions, and systematically omit non-functional guardrails — only **14.5%** mention security, **14.5%** performance.
- Controlled experiments on context files (Jan–Feb 2026, one group, unreplicated): developer-written minimal files helped modestly (~+4% success in one experiment; "no general improvement" in the fuller analysis); **LLM-generated verbose files hurt** (~−3% success, >+20% inference cost). The robust split: explicit instructions get followed; repository-overview prose is dead weight. A second mining study measured AGENTS.md presence cutting median runtime −28.6% and output tokens −16.6% at comparable completion.

## The deep precedent: Wikipedia's humans and bots

Twenty years of humans and automated agents co-maintaining one knowledge base, with governance that was measured, litigated and refined. The stack (English Wikipedia bot policy, in force since the mid-2000s):

- separate **bot accounts** with a named, accountable human operator;
- **per-task approval** by the Bot Approvals Group, typically via a supervised trial;
- default **rate cap** (20 edits/min), page-level **opt-out** templates (`{{nobots}}`), mandatory **stop mechanisms**, and a **ban on mass cosmetic edits**.

The measured results:

- **ClueBot NG (2010)** was approved against an explicit **false-positive budget** (0.25%, later 0.1%), knowingly trading recall (~55% → ~40% of vandalism caught): the community chose the error budget, not an accuracy score.
- **"When the Levee Breaks" (WikiSym 2013):** during bot outages, median time-to-revert roughly doubled but the same fraction of damage was eventually reverted — automation buys speed; humans provide resilience.
- **"Even good bots fight" (PLOS ONE 2017)** counted bots reverting each other 105 times per pair (vs 3 for humans) — and the 2017 replication (Geiger & Halfaker, CSCW) showed **~94%** of those bot-bot reverts were routine cooperative work mislabeled by metrics designed for humans. Lesson: don't read agent activity with human-conflict metrics.
- **"The Rise and Decline" (2013):** the sharpest warning. Automated rejection of good-faith newcomers — tool users entered discussion only **~7%** of the time vs **~60%** for manual reverters — is the best-supported cause of Wikipedia's post-2007 editor decline. Efficient at vandalism, corrosive to contributors.
- **ORES (deployed 2015, paper CSCW 2020):** "participatory machine learning" — the model emits scores, each community sets its own action thresholds, and standing false-positive report pages feed errors back. Model proposes, community disposes.

Transfer table (assessment, marked as such — the mapping is analogical; no study yet measures LLM agents against these baselines):

| Wikipedia pattern | Git-vault equivalent |
|---|---|
| Bot account + accountable operator | Distinct agent identity in commit metadata |
| Per-task approval after trial | Standing mandate per task type, granted after supervised runs (this repo's commit/merge mandate followed that shape) |
| `{{nobots}}` opt-out | Frontmatter flag / demarcated areas agents don't touch |
| Bot flag + rate limit | Commit-message labels (`board:`, `[skip ci]`) so humans can filter agent noise |
| Kill switch | Revocable mandate |
| Cosmetic-edit ban | No mass reformatting commits |
| ORES thresholds | Humans set the confidence line between "act autonomously" and "propose" |

One structural difference favors the vault: Wikipedia's single live page forces after-the-fact reverts; git allows review *before* merge. The Rise-and-Decline lesson still binds wherever an agent rewrites a human's note: explain, and leave a discussion path.

## Corporate wikis: the scarce role LLMs now fill

The largest corporate-wiki survey (Majchrzak, Wagner & Yates, WikiSym 2006, n=168) found wikis sustainable when tied to immediate work (81% contributed for work relevance) and credible sources — and split contributors into **"adders"** (new content) and **"synthesizers"** (integrating and reorganizing others' content). Synthesis was the scarce, bottleneck activity: reorganizing scored 2.82/7 in frequency. Grudin & Poole (WikiSym 2010, Microsoft) found thriving wikis were a minority of the thousands examined. The synthesizer is precisely the role an LLM can now staff cheaply — under the revert/opt-out/explain rules above.

## What does not transfer

- The social and motivational half of onboarding (self-efficacy, social acceptance) has no agent-side equivalent.
- Collective tacit knowledge — the part of team competence that never lands in markdown — remains outside any written KB, LLM-maintained or not.
- Wiki-era adoption incentives (reputation, exhortation) are moot for agents; what replaces them is mandate design and review gates.
