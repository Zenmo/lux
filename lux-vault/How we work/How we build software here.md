# How we build software here

**IFR — Instrument Flight Rules.** A specification-led method in which AI-written implementations are directed and judged through tests, gates, measurements and other observable evidence, rather than through inspection of the source code.

In aviation, IFR lets a pilot fly on instruments, procedures and external control rather than by judging the aircraft's position through the window. That is the metaphor. The person directing the work does not read the source. The work is judged through instruments: specifications, automated tests, test benches, builds, frozen expected outputs, numerical checks, screenshots, probes, logs and acceptance gates.

Flying by sight means the work looks like it is going in the right direction, so you keep going. Flying on instruments means success is decided by evidence agreed in advance and visible to anyone.

- The human sets the destination, the operating limits, the expected behaviour and the acceptance criteria.
- The machine produces and changes the implementation.
- The implementation is accepted only when the instruments give the required evidence.

---

## The six rules

**1 — Behaviour is specified in ordinary words, before it is built.** The words come first and the words are the durable property. Not the code: the contract — the frozen expected outputs, the property tests, the probes, and the specification.

**2 — The code is a build artefact.** Necessary, versioned, and unread — the same standing as a compiled binary.

**3 — Judgement is by instruments.** An instrument is a test, a gate, a build that compiles, a balance that closes, a screenshot of the running app, a count. *"The code looks right"* is not a result.

**4 — Expectations are written down before the numbers are seen.** State what would count as success first, so the target cannot be moved afterwards. These are **probes**: one plain sentence each, answered by a number. A probe the model contradicts stays on display, failing, until someone decides who is right.

**5 — An instrument is never weakened quietly.** For someone who does not read the source, a quietly weakened test is indistinguishable from fraud. A frozen expected output may move, but only with a written justification of **every number that moved**.

**6 — Everything durable lives in the notes.** Instructions, the prompts themselves, the benches and their results, architecture, patterns, decisions, and a dated log of what happened and how it was checked. The chat is forgettable by design; this vault is not. [[Research - Knowledge bases for humans and AI]] is why a vault and not something else.

---

## Which instruments are installed today

Numbers measured in this repository.

**The regression net — thin in count, load-bearing in kind.** 35 test methods across 12 classes (11 Java, 1 Kotlin) under `C:\dev\lux2\backend\merged\src\test\java\energy\lux\`. Three of them carry the weight: two anchor tests requiring the simulation totals to come out **bit-identical** to the original, and one proving the random-number draw order does not depend on the order things are set up. The frontend has no test runner; `svelte-check` is its gate.

**Four checks on every push** (`C:\dev\lux2\.github\workflows\ci.yml`):

- compile plus the fast tests;
- the full suite, with the four headline totals pinned in the workflow file itself and the balance required to close to 1e-9 MWh;
- a type check that treats a *missing* completion line as failing, so a broken tool cannot pass as passing;
- a fixed-point job that re-runs the code formatter over 164 files and requires zero difference, so the cleanup cannot rot.

**A second, independent workflow for the interface words** (`ui-strings.yml`): regenerate both word lists and fail on any drift, check every Dutch string still matches its frozen fingerprint, check key parity in both directions.

**Gates run by hand, before a pull request** (`C:\dev\lux2\tools\`): `gate-commit.sh` compiles the tree **as committed**, in a throwaway copy — 3 s passing, 6 s failing, measured — because a check run against open files says nothing about what was pushed. `gate-chain.sh` compiles after *every* commit in a chain. `wait-for-ci.sh` prints the verdict per job **with the commit it ran on**, so a count of green checks can be audited. Details: [[Proposal - gate the commit, not the desk]] and [[What the tooling taught us - lessons from the build]].

**Rules the machine enforces so prose does not have to**: a hook refusing a push straight to the shared branch, a hook naming source files left behind after a commit, and a permission list denying the destructive commands outright.

**Six independent windows on the work**, each with what it proves and what it cannot: [[Watching the work - a director's guide]].

### The fuller panel, in the sibling project

`C:\dev\flex-lab` runs the same method with more instruments built:

- **One gate list, in a register rather than in prose** — eleven named checks in `config\contracts.json`, one runner. Among them: conservation checked bit-for-bit; a **perfusion** test that lifts one part out, replays it alone against its recorded surroundings and requires the identical contribution; a **replay** gate proving the controller adds no physics, carrying a coverage assertion so a *vacuous* pass is impossible; a **freeze** gate requiring that saving and reloading a scenario is byte-identical and that a scrambled file is rejected; and a gate on the gates, which fails the whole run if a check reads a file it did not declare.
- **A few dozen probes in plain language**, two of them deliberately failing and kept visible. (The source list counts 33 and the last written report counts 45; which is current is unverified.)
- **Emulators carry a passport** — origin, version, settings, the sealed exam they were scored against, and the envelope of inputs they are valid in. Outside that envelope inputs are clamped and the clamped share is printed: "11% clamped" says the scenario left the region the emulator knows.
- **The engine was rebuilt in a different programming language from the written specification alone**, and accepted only on a **bit-identical** comparison across 73 year-long simulations and roughly 11,000 numbers. If the words are enough to rebuild the engine in another language, the words are the asset and the language is a detail.

---

## The roles

The human holds the ordered backlog, writes what the software must do, and accepts or rejects the result on something demonstrable. That is the product owner's job as the [Scrum Guide](https://scrumguides.org/scrum-guide.html) defines it, and it nowhere requires reading source code — value is inspected on a working increment.

The clause on the other side of that table is missing here. In a real team the developers are accountable for quality and hold each other to it; that is what lets a product owner decline to read code. Here the person writing the definition of done, the person judging it, and quality assurance are the same person, and the machine does not push back — [measured sycophancy](https://arxiv.org/html/2502.08177v4) runs across every current model. Nobody is advocating for maintainability. This is a real gap and it is not covered by any instrument on the bench.

---

## Where the method comes from

**Executable specifications.** [Dan North's Behaviour-Driven Development](https://dannorth.net/blog/introducing-bdd/) (2006) turned acceptance criteria into specifications a non-technical stakeholder can read and a machine can run. Gojko Adzic's [*Specification by Example*](https://gojko.net/books/specification-by-example/) made them living documentation. Ward Cunningham's [FIT](https://fitnesse.org/FitNesse/UserGuide/WritingAcceptanceTests/FitFramework.html) (2002) had the customer writing the tables of examples directly.

**Prose as the primary artefact.** Knuth's [literate programming](https://www-cs-faculty.stanford.edu/~knuth/lp.html) (1984): the document is written for a person, the code is generated from it.

**Properties and frozen outputs.** [QuickCheck](https://www.cis.upenn.edu/~bcpierce/courses/552-2008/resources/icfp-quickcheck.pdf) (2000) — state a property and let the machine find the cases nobody thought of. [Approval testing](https://approvaltests.com/resources/) — approve behaviour by looking at output, never at code.

**Hardware verification.** In chip design a specialist who does not write the implementation writes the testbench that decides whether the implementation is correct. That division of labour is thirty years old and uncontroversial.

**The current wave, which arrived at the same place.** [GitHub Spec Kit](https://github.com/github/spec-kit) and its [launch post](https://github.blog/ai-and-ml/generative-ai/spec-driven-development-with-ai-get-started-with-a-new-open-source-toolkit/) treat markdown specifications as living, executable artefacts. [AWS Kiro](https://kiro.dev/docs/specs/) forces requirements, then design, then tasks, before any code. Sean Grove of OpenAI, ["The New Code"](https://www.youtube.com/watch?v=8rABwKRsec4): the versioned specification is the durable artefact and prompts are disposable. Simon Willison's ["Vibe engineering"](https://simonwillison.net/2025/Oct/7/vibe-engineering/) lists the practices that make machine-written code hold up, and the list is this one.

**The instrument loop, documented by the vendor.** Anthropic's [Claude Code best practices](https://code.claude.com/docs/en/best-practices) carries a section titled *"Give Claude a way to verify its work"*, escalating from a request in the prompt to a hook that blocks the turn until a check passes, and names the failure mode: if you cannot verify it, do not ship it. The [Agent SDK post](https://claude.com/blog/building-agents-with-the-claude-agent-sdk) defines the loop as gather context, act, **verify**, repeat, and ranks rules-based checks above a model judging itself.

**Teams that shipped this way.** Cloudflare's [workers-oauth-provider](https://github.com/cloudflare/workers-oauth-provider) keeps the prompt in each commit message; an independent [reading of all the commits](https://maxemitchell.com/writings/i-read-all-of-cloudflares-claude-generated-commits/) counts over 95% of the code machine-written across two months. Simon Willison's [tools colophon](https://tools.simonwillison.net/colophon) lists 224 tools, each linked to the transcript that produced it.

---

## What the instruments do not catch

A passing instrument does not prove that every possible problem has been covered. The quality of the result still depends on the quality and completeness of the specification and of the instruments themselves.

**A specification that is wrong or silent.** Gates check the software against what was asked for. They never check whether what was asked for was safe. The documented case: a [security review](https://neilmadden.blog/2025/06/06/a-look-at-cloudflares-ai-coded-oauth-library/) of Cloudflare's machine-written OAuth library found permissive cross-origin rules, missing security headers, a deprecated grant type and biased random token generation — with a passing test suite.

**Maintainability.** [GitClear's analysis](https://www.gitclear.com/ai_assistant_code_quality_2025_research) of 211 million changed lines: duplicated code rose from 8.3% to 12.3% while refactoring fell from 25% to under 10% of changed lines. No instrument here measures this.

**Your own sense of speed.** [METR's randomised trial](https://metr.org/blog/2025-07-10-early-2025-ai-experienced-os-dev-study/) — 16 developers, 246 tasks — measured them **19% slower** with AI while they believed they were 20% faster. Any unmeasured claim about how fast this goes is worth nothing. Split it: AI time, human time, lead time.

**Which part lied.** There are no property tests inside the engines — zero, in both projects. All judging happens at the gate, after assembly, so a failure says the whole is wrong without saying which piece caused it.

**Whether the numbers are true of the world.** No domain expert has signed off the parameters and nothing has been hindcast against measured data. The instruments prove the software does what was specified, not that the specification matches reality.

**Requirement to test.** There is no mechanical link from a written requirement to the check that proves it. That link exists in intent, not in software.

**More than one director.** Nobody but Auke has yet driven work this way here.

---

## The name, for the team to choose

The name in use is **IFR for Software — Instrument Flight Rules**. It supports the phrases "we work IFR", "IFR-rated", and "fly the instruments, not the vibes". These are the candidates on the table:

| # | Name | Why it fits |
|---|---|---|
| 1 | **IFR for Software — Instrument Flight Rules** | The strongest overall metaphor. The work is directed and judged through instruments rather than by visually inspecting the code. Memorable, and it becomes an adjective for free. |
| 2 | Instrument-Guided Development | A clear descriptive name. The work is steered and evaluated through tests, measurements, builds, probes and screenshots. |
| 3 | Evidence-Gated Development | Emphasises that a change is accepted only when it produces predefined evidence. Disciplined without claiming correctness has been proven. |
| 4 | Prose-Directed Engineering | Accurately describes the human role: directing implementation through written specifications, instructions, constraints and acceptance criteria. |
| 5 | Contract-Guided Development | Treats the behavioural contract as the durable asset. The code is one implementation of that contract, not the source of truth. |
| 6 | Acceptance-Led Engineering | The definition of acceptable behaviour leads the process instead of being added after implementation. |
| 7 | Instrumented AI Development | Acknowledges the use of AI while clearly distinguishing the method from casual AI-assisted coding. |
| 8 | Behaviour-First Engineering | Centres the process on externally observable behaviour rather than the internal structure of the source. |
| 9 | Testbench-Guided Development | Connects the method to established engineering practice, where a separate testbench decides whether an implementation behaves correctly. |
| 10 | Outcome-Gated Development | Work proceeds only when the required observable outcomes have passed their defined gates. |
| 11 | Specification-to-Evidence Engineering | Describes the whole path: begin with a written specification, finish with evidence that the implementation satisfies it. |
| 12 | Evidence-First Delivery | The deliverable is not merely working code, but credible and inspectable evidence that the required behaviour was achieved. |
| 13 | Observable Development | Everything important must become externally observable — tests, counts, builds, reports, screenshots. |
| 14 | Measured Software Development | Decisions rest on measured results rather than on confidence, intuition or the appearance of the generated code. |
| 15 | Acceptance-Controlled Development | The human keeps control by defining the conditions under which an AI-written implementation may be accepted. |
| 16 | Gate-Driven Development | Highlights the machinery: automated and manual gates decide whether work may proceed. |
| 17 | Behavioural Contract Engineering | Positions the written description of required behaviour as the central engineered artefact. |
| 18 | Prose-to-Evidence Development | A compact description of the workflow: written intentions in, observable evidence out. |
| 19 | Instrument-Checked Development | Cautious and accurate. The implementation has been checked through defined instruments, with no claim of complete proof or formal verification. |
| 20 | PAVE — Prose, Acceptance, Verification, Evidence | Four central elements in one acronym: behaviour described in prose, acceptance defined in advance, implementation verified through instruments, evidence retained. |

Two facts worth having before voting. **IFR is free in software** — no methodology, framework, book or tool carries the name; the unrelated uses are the International Federation of Robotics, a Dynamics 365 reseller and a memory block in some microcontrollers. And **four of the candidates sit close to names that are already taken**: *spec-driven development* is an established movement, *evidence-based software engineering* is a long-standing academic term, *behaviour-driven development* is Dan North's, and *harness engineering* is in circulation — so numbers 3, 8 and 9 will each be heard as a near-miss of something else.

---

*[[Workflow]] is the working agreement · [[Watching the work - a director's guide]] is the operating manual for the instruments · [[Strategy - LUX v2]] carries the iron rules · [[Money meeting - what the rebuild proves]] is the one-pager for people outside the project · [[Colour never carries meaning alone]] is why no instrument here reports in colour alone.*
