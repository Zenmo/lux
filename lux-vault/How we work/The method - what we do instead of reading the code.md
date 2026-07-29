# The method — what we do instead of reading the code

*Auke calls it "vibe coding" and coders wince. This note is what the method actually is, what it is called, what proves it works, who else works this way, and what it does not catch. Written to be handed to a sceptical engineer without an apology attached.*

The one-sentence version: **the behaviour is written down in ordinary words, the machine writes the code, and instruments — not a human reading the code — decide whether it is right.**

---

## The name

**Proposed: IFR — Instrument Flight Rules.** Plain sentence: *you fly the plane on the instruments instead of by looking out of the window.*

It works because it gives the whole argument in one line: **vibe coding is VFR — flying by eye, in good weather. This is IFR — flying by instruments, and it is a rating you earn.** Every engineer and every pilot already knows IFR is the harder discipline, not the lazier one, so the sneer has nowhere to land. It is one short acronym, it turns into an adjective for free ("we work IFR", "an IFR shop", "that change is not IFR-rated"), and it needs no colour to read.

It is also, checked, **free in software**: no methodology, framework, book or tool by that name. The unrelated uses are the International Federation of Robotics, a Dynamics 365 reseller, and a memory block in some microcontrollers. Nobody has used the flying-on-instruments frame for AI-written code.

The cost, stated honestly: it is borrowed, so we never own it, and every document has to expand it once.

**Runners-up, and why they lost**

| Name | The idea | Why not first |
|---|---|---|
| **Checkride** | The exam flight: an examiner, a real flight, a signature. | Names one *event*, not a way of working. US aviation vocabulary, and there is a registered CheckRide® in flight-sim software. Best used *inside* IFR: the gate run is the checkride. |
| **Testbench** | Chip verification already works exactly this way — a specialist who does *not* write the implementation writes the bench that decides correctness. | The strongest credibility play with hostile engineers, but it is a generic term of art we can only borrow, and it is flat as a banner. Best used *inside* IFR: the harness is the bench. |
| **SPINE** — Specification in Prose, INstrumented Evidence | The best pure acronym; the expansion is honest, not a backronym. | [Spine](https://en.esotericsoftware.com/) is well-known 2D animation software among exactly the developers we would present to. Half the room hears the wrong thing. |

**Names we must not take**, because they are already someone's: *harness engineering*, *spec-driven development*, *agentic engineering*, *context engineering*, *evidence-based/-driven*, *black box* (Cleanroom owns box-structure specification), *ground truth*, *Rig*, *telemetry*, *assay*, *Gauge*, *Proofcraft*, *Proofbench*.

**Taglines that fit:** "Fly the instruments, not the vibes." · "Prose in. Instruments out. Nothing on faith." · "The code is a detail. The evidence is the deliverable."

The name is not settled — it is card **A-51** on [[Auke's board]]. Everything below is true whatever it ends up being called.

---

## The six rules

**1 — Behaviour is specified in ordinary words, before it is built.** The words come first and they are the durable thing. In `C:\dev\flex-lab` this is written down as: *"the real property of the lab is never the kernel; it is the contract — the goldens, the property tests, the probes and a specification."*

**2 — The code is a build artefact.** Necessary, versioned, and unread — the same status as a compiled binary. This is not a confession of laziness; it is where the line is drawn.

**3 — Judgement is by instruments, never by code.** Already the standing rule here: [[Workflow]] says *"Auke reads instruments, not diffs. Report numbers first. 'The code looks right' is not a result."* An instrument is a test, a gate, a build that compiles, a balance that closes, a screenshot of the running app, a count.

**4 — Expectations are written down before the numbers are seen.** Borrowed from clinical trials and open science: state what would count as success *first*, so nobody can rearrange the target afterwards. In flex-lab these are called **probes**, and two of them are *deliberately failing and kept on display* — the model disagrees with a stated expectation, and the disagreement stays visible until someone decides who is right.

**5 — Weakening an instrument silently is the cardinal sin.** The most-repeated sentence across these projects: *for someone who does not read the source, a quietly weakened test is indistinguishable from fraud.* A frozen expected output ("golden") may move, but only with a written justification of **every number that moved**.

**6 — Everything durable lives in the notes, not in the chat.** Instructions, precise prompts, test benches and their results, architecture, patterns, decisions, and a dated log of what happened and how it was checked. The chat is forgettable by design; this vault is not. Why a vault and not something else: [[Research - Knowledge bases for humans and AI]].

---

## What is actually running here today

Numbers measured in this repository, not aspirations.

**The regression net — thin in count, load-bearing in kind.** 35 test methods across 12 classes (11 Java, 1 Kotlin) under `C:\dev\lux2\backend\merged\src\test\java\energy\lux\`. Three of them do the real work: two anchor tests that require the simulation totals to come out **bit-identical** to the original, and one that proves the random-number draw order does not depend on the order things are set up. The frontend has no test runner at all; `svelte-check` is its gate.

**Four checks on every push** (`C:\dev\lux2\.github\workflows\ci.yml`): compile + fast tests · the full test suite with the four headline totals pinned in the workflow file itself and a balance tolerance of 1e-9 MWh · a type check that treats a *missing* completion line as failing, so a broken tool cannot pass as passing · and a fixed-point job that re-runs the code formatter over 164 files and requires zero difference, so the cleanup can never rot.

**A second, independent workflow for the interface words** (`ui-strings.yml`): regenerate both word lists and fail on any drift, check every Dutch string still matches its frozen fingerprint, and check key parity in both directions.

**Gates you run by hand, before a pull request** (`C:\dev\lux2\tools\`): `gate-commit.sh` compiles the tree **as committed** in a throwaway copy (3 s passing, 6 s failing, measured) — because a check run against your open files proves nothing about what you pushed, which is how [PR #39](https://github.com/Zenmo/lux2/pull/39) went out broken. `gate-chain.sh` compiles after *every* commit in a chain. `wait-for-ci.sh` prints the verdict per job **with the commit it ran on**. Reasoning: [[Proposal - gate the commit, not the desk]]; the traps that cost us: [[What the tooling taught us - lessons from the build]].

**Rules the machine enforces so prose does not have to**: a hook that refuses to push straight to the shared branch, a hook that warns about source files left behind after a commit, and a permission list that denies Claude the destructive commands outright.

**Six independent windows on the work**, each with what it proves and what it cannot: [[Watching the work - a director's guide]].

### The sibling project, where the method is furthest developed

`C:\dev\flex-lab` runs the same method with more instruments, and is the reference implementation of it:

- **One gate list, in a register, not in prose** — eleven named checks in `config\contracts.json`, one runner. Among them: conservation checked bit-for-bit; a **perfusion** test that pulls one part out, replays it alone against its recorded surroundings, and requires the identical contribution; a **replay** gate proving the controller adds no physics, with a coverage assertion so a *vacuous* pass is impossible; a **freeze** gate requiring that saving and reloading a scenario is byte-identical *and* that a scrambled file is rejected; and a gate on the gate that fails the whole run if a check reads a file it did not declare.
- **Emulators carry a passport** — origin, version, settings, the sealed exam they were scored on, and the envelope of inputs they are valid in. Outside the envelope, inputs are clamped and the clamped fraction is *printed*: "11% clamped" says the scenario left the region the emulator knows, before a referee has to say it.
- **The proof that the code really is a detail**: the whole engine was rebuilt in a different programming language from the written specification alone, and accepted only on a **bit-identical** comparison across 73 year-long simulations and roughly 11,000 numbers. That is the load-bearing evidence for rule 1 and 2. If the words are enough to rebuild the engine in another language, the words are the asset.

---

## The metaphor: hands-on product owner

**Where it holds.** The [Scrum Guide](https://scrumguides.org/scrum-guide.html) puts the Product Owner in charge of the ordered backlog and of maximising the value of the product, and nowhere asks that person to read, review or approve source code. Value is inspected at the review, on a working increment — not on a diff. Four things map cleanly: specifying behaviour in prose, an ordered visible backlog ([[Task board]] and [[Auke's board]]), acceptance on something demonstrable, and accountability for value rather than for construction.

**Where it breaks, and this is the part to say out loud.** The same guide puts a clause on the *other* side of the table: the developers are accountable for quality and hold each other accountable as professionals. A real product owner can decline to read code because somebody else is on the hook for it. Remove that party and the product owner is not a product owner — he is the only accountable human on a team of one. Three roles collapse into the single participant who cannot inspect the artefact: the person who writes what "done" means, the person who judges it, and the person doing quality assurance are all Auke.

Two further cracks: an LLM does not push back — measured sycophancy across models is [documented](https://arxiv.org/html/2502.08177v4), and a team that never says "that requirement is incoherent" is not a team. And nobody is advocating for maintainability, so the long-term shape of the code has no owner.

**The recommendation: do not lead with the metaphor.** Lead with the specification and the instruments; bring the product-owner analogy second, with its limit stated in the same breath. Engineers do not object to a non-coder specifying behaviour. They object to *nobody* being accountable for the internals. "I am the product owner" answers the first objection and silently concedes the second. The sentence that actually converts a hostile engineer is roughly: *"I am the product owner and the acceptance authority. There is no engineer accountable for maintainability, and I know that is the real gap — here are the compensating controls."* Naming the gap is what works; a better analogy is not.

The competing metaphors, briefly: *junior developer you code-review* is familiar but requires the one thing we do not do, and reviewers of AI code are [measured](https://www.softwaremaxims.com/blog/reviewing-ai-code) to feel more confident while finding fewer defects. *Pair programmer* is [directly refuted](https://martinfowler.com/articles/exploring-gen-ai/05-not-your-pair-programmer.html) — pairing exists to spread knowledge through a team. *Conductor / orchestrator* is the [most common](https://addyosmani.com/blog/future-agentic-coding/) framing in practice but implies you can read the score. *Brooks' surgical team* is elegant and points the wrong way: there, the surgeon is the one who writes the code.

---

## Who else works this way

**The named movement.** [GitHub Spec Kit](https://github.com/github/spec-kit) and its [launch post](https://github.blog/ai-and-ml/generative-ai/spec-driven-development-with-ai-get-started-with-a-new-open-source-toolkit/) — markdown specifications as "living, executable artefacts", the agent implements. [AWS Kiro](https://kiro.dev/docs/specs/) forces requirements → design → tasks before code. Sean Grove of OpenAI, ["The New Code"](https://www.youtube.com/watch?v=8rABwKRsec4) — the versioned specification is the durable artefact; prompts are disposable. Simon Willison's ["Vibe engineering"](https://simonwillison.net/2025/Oct/7/vibe-engineering/) names the disciplined counterpart to vibe coding, and his list of what makes it work is almost exactly ours, minus the not-reading-code.

**The vendor documents the loop.** Anthropic's [Claude Code best practices](https://code.claude.com/docs/en/best-practices) has a section titled *"Give Claude a way to verify its work"*, escalating from a request in the prompt to a hook that blocks the turn until a check passes, and names *"the trust-then-verify gap"*: if you cannot verify it, do not ship it. The [Agent SDK post](https://claude.com/blog/building-agents-with-the-claude-agent-sdk) defines the loop as gather context → act → **verify** → repeat, and ranks rules-based checks above an LLM judging itself.

**People who shipped it.** Cloudflare's [workers-oauth-provider](https://github.com/cloudflare/workers-oauth-provider) keeps the prompts in the commit messages; an independent [read of all the commits](https://maxemitchell.com/writings/i-read-all-of-cloudflares-claude-generated-commits/) counts over 95% of the code machine-written across two months. Simon Willison's [tools colophon](https://tools.simonwillison.net/colophon) — 224 tools, each linked to the transcript that produced it.

**The ancestors that make it respectable.** [Dan North's BDD](https://dannorth.net/blog/introducing-bdd/) (2006): acceptance criteria as executable specifications a non-technical stakeholder can read. Gojko Adzic, [*Specification by Example*](https://gojko.net/books/specification-by-example/) — living documentation. Ward Cunningham's [FIT](https://fitnesse.org/FitNesse/UserGuide/WritingAcceptanceTests/FitFramework.html) (2002): the customer writes the tables of examples. Knuth's [literate programming](https://www-cs-faculty.stanford.edu/~knuth/lp.html) (1984): prose primary, code generated. [QuickCheck](https://www.cis.upenn.edu/~bcpierce/courses/552-2008/resources/icfp-quickcheck.pdf) (2000): state properties, let the machine find the cases you did not think of. [Approval testing](https://approvaltests.com/resources/): approve behaviour by looking at output, never at code. None of this is new; only the writer is.

---

## What a sceptic will say, and the honest answer

**"By the standard definition, this *is* vibe coding."** Correct. Simon Willison's line is [building software with an LLM without reviewing the code](https://simonwillison.net/2025/May/1/not-vibe-coding/), and by that definition this qualifies. Denying it loses the room. The answer is not "it isn't", it is *"yes, and here is what stands in for the review: eleven named gates, pinned totals, a bit-identical cross-language rebuild, and expectations written down before the numbers."*

**"The tests passed and the code was still wrong."** The strongest counter-case is real: a [security review](https://neilmadden.blog/2025/06/06/a-look-at-cloudflares-ai-coded-oauth-library/) of Cloudflare's machine-written OAuth library found permissive CORS, missing security headers, a deprecated grant type and biased random token generation — with a test suite that passed. **This is the class of defect our instruments cannot catch**: anything where the specification itself is wrong or silent. Gates check the thing against what we asked for. They never check whether what we asked for was safe.

**"You are probably slower than you think."** Also supported. [METR's randomised trial](https://metr.org/blog/2025-07-10-early-2025-ai-experienced-os-dev-study/) (16 developers, 246 tasks) measured developers **19% slower** with AI while they believed they were 20% faster. This argues *for* the method, not against it — but it also means any unmeasured claim we make about our own speed is probably wrong. Split time honestly, always: AI time, human time, lead time.

**"Nobody is looking after maintainability."** True, and [GitClear's analysis](https://www.gitclear.com/ai_assistant_code_quality_2025_research) of 211 million changed lines gives it numbers: duplicated code rose from 8.3% to 12.3% while refactoring fell from 25% to under 10% of changed lines. We have no instrument for this. It is the open hole.

---

## What is not covered — say this before someone finds it

- **No property tests in the engines themselves.** flex-lab's own backlog puts it bluntly: currently zero. All judging happens at the gate, after assembly — so when something fails, the gate cannot say which part lied.
- **No expert sign-off, and no hindcast against measured data.** flex-lab's own record says: *"not signed. This is a method prototype."*
- **The frontend here has no tests**, only a type check.
- **The specification is not one document.** It is spread across this vault, and there is no mechanical link from a written requirement to the test that proves it. That link exists in spirit, not in software.
- **Solo-proven, not team-proven.** Nobody but Auke has yet directed work this way here.
- **The method's own instruments are only partly built.** That sentence belongs in every presentation of it. A method that hides its blank panels is exactly the thing it claims to replace.

---

*Neighbours: [[Workflow]] is the agreement this describes · [[Watching the work - a director's guide]] is the operating manual for the instruments · [[What the tooling taught us - lessons from the build]] is what went wrong before the rules existed · [[Strategy - LUX v2]] carries the iron rules · [[Money meeting - what the rebuild proves]] is the outsider's one-pager · [[Colour never carries meaning alone]] is why no instrument here reports in colour alone.*

*One count is uncertain and marked as such: flex-lab's plain-language expectations number 33 in the source list and 45 in the last written report, and it has not been checked which is current. Everything else in "what is actually running here today" was read off this repository.*
