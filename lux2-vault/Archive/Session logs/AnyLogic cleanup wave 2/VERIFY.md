# Wave 2 — the verification verdict

*Written 26 Jul 2026, after the unattended wave-2 run. **Five independent read-only checkers** were each given one claim that was merged to `main` tonight and told to **refute** it — not to confirm it. They ran their own tools against committed blobs (`git show <sha>:<path>`), never against a working tree someone could have edited. This note is the verdict. Every number below is one a checker measured for himself.*

---

## 0. The verdict table

| unit | the claim it was given | verdict | what the checker measured himself |
|---|---|---|---|
| **U0** | the census: how much tab-indented and over-long code is left, and how much dead code | **confirmed** | 26 agent files / 6,330 lines / 2,255 tab-indented lines in 12 files; carve-outs 832 lines; 41 unused imports in 24 files; 9 duplicate imports; 4 unused private members — all exact |
| **U2** | the 26 agent files were reformatted without changing a single instruction | **confirmed** | 2,255 tab-indented lines → 0; 277 trailing-space lines → 0; 774 over-long → 110; **26 of 26 files token-identical** after formatting |
| **U7** | 40 files of documentation were added and **no code line was touched** | **partly confirmed** | 0 of 33 changed Java files differ in code; 64,772 code tokens compared; **but the marker sits on 39 files, not 33** (see §1) |
| **U9** | the port still matches what AnyLogic itself generates | **confirmed** | 151 of 151 identical against the export; 136 of 138 against the port; 209 of 212 agent methods identical; 36 of 38 option lists |
| **anchors** | the model still produces exactly the same energy numbers | **confirmed** | 34 tests, 0 failures; all four reference totals reproduce digit for digit (see §2) |

**Nothing was refuted.** Not one claim collapsed under attack. One unit came back *partly* confirmed, and that is a wrong number in how the claim was *restated* to the checker, not a wrong number in the record. Details in §1, because that is the part you should read.

---

## 1. Everything that did not come back clean — at the top, on purpose

### 1a. U7: "the marker is on 33 files" — measured, it is on 39

**What was claimed:** the `PORT-DOC (bucket B)` comment marker was added to exactly **33** Java files.

**What was measured:** at merge sha `6c1b3e5`, the marker is on **39** Java files — the 33 pre-existing classes *plus* the 6 brand-new `package-info.java` files. (A 40th hit exists, but it is the marker quoted inside the U7 note itself.)

**Why it does not damage anything:** the U7 note's own §3 says **39**, correctly. The 33 is a different, also-correct figure from the same note ("33 of 34 bucket-B files marked"). The two got mixed up when the claim was written down for the checker. The checker also verified the marker appears exactly once per file (40 occurrences over 40 files) and **zero times outside bucket B**.

**The load-bearing part of U7 survived intact:** the checker wrote his own comment-stripper, *self-tested it first* (it correctly spots a `1`→`2` change and a `public`→`protected` change, and does not get fooled by `//` inside a string), then compared 64,772 code tokens across all 33 modified files. **0 files differ.** The whole diff removes exactly 2 lines, both one-line comments.

### 1b. U0: the "longest line" number is wrong

The U0 note says the longest line in the 138 formatted files is 159 columns. Measured: the longest is **319 columns** (`J_ActorData.java` line 42, a commented-out block of old AnyLogic code). 159 is the longest *text-string* line. Cosmetic — it changes none of the counts the unit was judged on.

### 1c. U0: one explanation is backwards

U0 justifies "all remaining tabs are inside comments" by saying its tool would have counted a tab inside a text string as code. It would not — the tool blanks out text strings exactly the way it blanks out comments, so a string tab would have been lumped in with the comment tabs. **The conclusion is still right**, because the checker wrote a stricter tool that keeps code, strings and comments as three separate things and got: code **0**, strings **0**, comments **112**. Right answer, wrong reason given for it.

### 1d. U2: "to 0" is true under one ruler, not under a stricter one

The headline "2,255 tab-indented lines → **0**", the commit title and the PR title all say *0* without qualification. That holds under the repo's standing measure (a line that *starts* with a tab). Under a stricter measure (a tab anywhere in the leading whitespace) the count is **2,255 → 452**, in 8 of 26 files. The checker classified all 452 and every one sits **inside a block comment** — commented-out AnyLogic code that the formatter deliberately leaves alone. So **0 remain in live code**, which is the thing that matters. The U2 note discloses this in its §5; the headline, the commit title and the PR title do not.

### 1e. U9: two headline sentences overreach

- **"136 of 138 files where both sides have a file"** is false as worded. **202** generated files have a counterpart in our code, not 138. The 138 is a narrower, defensible group (the AnyLogic-exported classes, minus 13 with no counterpart), and it leaves out the 26 agent files and 38 option lists — both of which differ 100% at file level, for reasons the note explains elsewhere. The method is sound and the note's own tables show the breakdown; the one-line summary is what overreaches.
- **"the port carries 256 of the 1,687 methods AnyLogic generates"** is not a subset relation. 44 of our 256 methods do not exist in the generated output at all (the checker verified they appear 0 times there). The real overlap is **212**, and 209 of those 212 are identical.
- **"1,687 methods"** is itself an artifact of the counting tool: 1,692 were detected, 5 lost because the tool keys methods by name-and-count-of-arguments, which collapses overloaded constructors. No effect on the 209-of-212 figure — our side had zero such collisions.

### 1f. Three things nobody could check read-only

- **U7's "34 tests, 0 failures" and its balance residue `1.4551915228366852E-11`** could not be reproduced by that checker, because running the tests writes build output into the repo and he was read-only. They are corroborated by CI being green and — separately — by the anchors checker, who *did* run the suite (§2).
- **U2's "0 refusals in the reorder pass"** is a line the tool prints while writing files. Re-running it would have written files. Not checkable; the outcome is at least consistent with it (all 21 offered files are accounted for as 6 reordered + 15 unchanged, none skipped).
- **U9's "identical"** means *identical after ignoring the `package` and `import` lines at the top*. Those genuinely differ: 14,321 import lines on the generated side against 278 on ours. The U9 note states this plainly; it is a real limit on what "identical" buys you.

---

## 2. The anchors, digit for digit

Run by an independent checker in a throwaway copy of the repo at `origin/main` sha `bb00e4bd647086fdcd507163f1bf9076785839ce`, 26 Jul 00:33.

| | value |
|---|---:|
| BUSINESSPARK consumed | **47786.55129723124** MWh |
| BUSINESSPARK produced | **37983.879497671085** MWh |
| WOONWIJK consumed | **16923.768896245** MWh |
| WOONWIJK produced | **4797.0246915259695** MWh |
| BUSINESSPARK balance closure | **−7.2760e−11** MWh (13.7× inside the 1e−9 limit) |
| WOONWIJK balance closure | **+1.4552e−11** MWh (68.7× inside the 1e−9 limit) |
| tests | **34 run, 0 failed, 0 errors, 0 skipped**, 11 test classes, build successful in 6m |

Four things the checker did beyond just reading a green light:

1. **He read the assertions, not just the result.** The four numbers above are hard-coded in the test files and compared with no tolerance at all — bit-for-bit. Nobody quietly loosened the gate.
2. **He proved the run was real, not a cached green.** The build file explicitly forbids caching and up-to-date skipping; the result files were written 28 seconds before he read them; the per-test wall times are real (115.4 s, 87.7 s, 18.5 s).
3. **He confirmed the input data was there** — 13 surveys, 225 grid connections, 1,491 energy assets — so BUSINESSPARK is a real measurement and not the reduced fallback.
4. **Order-independence still holds**: building BUSINESSPARK *after* a WOONWIJK build lands on exactly the same two numbers.

---

## 3. What this verification does **NOT** cover

Read this before treating tonight as fully audited.

- **Two of tonight's units were not verified at all.** [[U3]] (the interface refusal fix and its 29-file re-run) and [[U10]] (`order_check --provenance`) got no independent checker. Their numbers stand on their own notes and on CI, nothing more. The same goes for [[CHECK-frozen-floor]], which is itself a check but was not re-checked by anyone.
- **This verifies claims, not quality.** Every checker asked "is this number true?" — none asked "was this the right thing to do?", "is the code better?", or "will this break something next week".
- **It is not a test run.** Only the anchors checker executed the model. The other four read files and counted. A file can be perfectly formatted, perfectly documented, and still be wrong; formatting checks cannot see that.
- **It is a snapshot of specific commits.** Anchors were measured at `bb00e4b`; U0 at `0106662`; U2 at `2bdff20`; U7 at `6c1b3e5`; U9 at `5f2cd44`. Commits landed after those shas while the checking was running (main is now further along, and PRs #53, #52, #50, #42, #39 were open at the time). **No verdict here speaks for anything merged after its own sha.**
- **Nobody re-ran the tools that produced the work.** Re-running the formatter or the reorder tool writes files, and the checkers were read-only by design. So we verified the *output* is what it claims to be; we did not re-derive it from scratch.
- **The "did nothing change?" checks compare code tokens, not behaviour.** Two files with identical tokens do behave identically. But that guarantee only covers the files each checker looked at — it says nothing about whether the *set* of files chosen was the right set.
- **CI's green is CI's.** Three of the four merge checks were read out of GitHub rather than re-run locally. If CI itself is misconfigured, this note inherits that.
- **Nothing here checks the user interface.** No screenshot, no click, no visual comparison. Tonight was engine-side cleanup and the verification matches that scope.

---

## 4. One line, if you read nothing else

Five attempts to break tonight's claims, and **none of them broke**: the model still produces exactly the same four energy totals to the last digit, the reformatted code is provably the same code, and the documentation pass provably touched no code. What did turn up is six places where a headline sentence claims slightly more than its own note supports — listed in §1, all cosmetic, none of them changing a measured value. The real gap is not error but coverage: two units of tonight's work (U3, U10) nobody independently checked at all.
