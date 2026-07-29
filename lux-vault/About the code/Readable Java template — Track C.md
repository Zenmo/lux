# Readable Java template — Track C

*Status: **authoritative for `lux2` backend Java, from 25 July 2026**. Written for issue [#12](https://github.com/Zenmo/lux2/issues/12) (Erik → Auke): "insert/remove line breaks and reorder properties and methods" on the AnyLogic-derived code. This note is the thing the formatter is measured against — every rule below is either mechanically enforced by the pipeline in §11, or stated as a rule a human reviewer can check in one pass. Companion notes: [[Format provenance — Track C]] (which files this applies to, and why), [[Marathon 25-26 July and week plan]] §Track C.*

**Read §1 first.** It is the part of this template that is not about taste.

---

## 0. What this template is, and what it is not

It is a **house style for the ported AnyLogic model code in `lux2`**, written so that:

- a modeler who knows the AnyLogic model can still recognise every file — the vocabulary does not change (§4);
- a Java developer who has never seen AnyLogic can read a file top-to-bottom and find things where he expects them (§3);
- the whole thing is **mechanically reproducible**: any file can be re-derived from its predecessor by rerunning §11, so the diff is auditable rather than trusted.

It is **not** a refactoring plan. Nothing in this template extracts a method, renames a field, changes a signature, or "simplifies" an expression. Fowler's own definition draws that line: refactoring is *"a change made to the internal structure of software to make it easier to understand and cheaper to modify without changing its observable behavior"* (Fowler, *Refactoring*, 2nd ed., 2018, ch. 2) — and even so, every one of his named refactorings (Extract Function, Slide Statements, Change Function Declaration) carries a "make sure there is no interference" step. This template deliberately stays on the side of the line where **no such step is needed**, because the observable behaviour of this codebase includes the low bits of a floating-point sum. §1 says why.

Two numbers frame the job. Over the 170 AnyLogic-derived files (25,434 lines — see [[Format provenance — Track C]]):

| Measured defect | Count |
|---|---|
| Lines indented with a **tab** | 9,974 |
| Lines indented with **four spaces** | 8,608 |
| Files that use **both** | **131 of 170** |
| Lines with trailing whitespace | 2,761 |
| Lines longer than 100 columns (tab = 4) | 2,506 |
| Runs of two or more consecutive blank lines | 232 |

This is not a style disagreement; it is the residue of an XML export. It is exactly the kind of thing a formatter should erase and a human should never spend an afternoon on.

---

## 1. The frozen floor — what never moves, and why

> **Rule F.** Enum literal order, field-initializer order, collection-creation order, and the statement order of a serial floating-point summation are **part of the model's output**, not part of its layout. No formatter, no linter, no IDE "organize members", no reviewer's tidy-up may change them. A change to any of the four is a **modelling decision**, made in its own commit, with its own measurement.

This is an engineering constraint with a price tag, not caution. The four sub-rules and the reason each exists:

### F1 — Enum literal order

`.ordinal()` is the literal's position in the declaration (JLS §8.9.1). Where an enum indexes an array, keys an `EnumMap`, or is persisted by ordinal, moving a literal silently re-labels data. This codebase carries **2,068 `OL_*` references** across the backend and two `values()`-sized arrays keyed by ordinal (`J_AssetFlowsAccumulatorMap`, `J_ValueMap`).

The canon agrees and goes further — *Effective Java* Item 35, "Use instance fields instead of ordinals": *"Never derive a value associated with an enum from its ordinal."* The JDK's own `Enum.ordinal()` javadoc says *"Most programmers will have no use for this method."* The correct long-term answer is to stop indexing on ordinals (Item 35); the correct answer **this weekend** is that the formatter does not touch enums at all.

**Two live cases that prove the rule is not theoretical:**

- **`OL_GridNodeType` carries a deliberate mid-insert.** `zero_engine@2c87d49` ("HVHV bij OL", 2026-07-10) inserted `HVHV` at **index 5**, shifting `HT` 5→6, `MT` 6→7, `LT` 7→8, `LT5thgen` 8→9. lux2 ported that verbatim in [PR #23](https://github.com/Zenmo/lux2/pull/23) so the file stays diff-clean against upstream, and merged it on **four inertness measurements** (0 `.ordinal()` uses; persistence is by name via `Enum.valueOf`; no ordinal-indexed array on this enum; neither demo database contains a shifted literal). **The anchors cannot see this change in either direction** — the four measurements are the proof, not the green gate. A formatter that "sorted the enum alphabetically", or that helpfully moved `HVHV` to the end where an append belongs, would destroy a deliberate, upstream-matching insert and no test in this repo would go red.
- **`OL_AssetFlowCategories` went 20 → 22 literals, appended** ([PR #22](https://github.com/Zenmo/lux2/pull/22)). Appends at the end are the only safe enum edit; that is why they are done by hand, in their own commit.

### F2 — Field-initializer order

Instance variable initializers and instance initializer blocks execute **in textual order** (JLS §12.5, step 4); class variable initializers and `static` blocks likewise (JLS §12.4.2, step 9). Reordering two fields where either carries an `= …` is a behaviour change, and JLS §8.3.3's forward-reference rules mean some reorderings do not even compile — which is the *lucky* case. The unlucky case is a field that reads `Math.random()`, a counter, or another field's value.

**The one relaxation this template allows, and its proof.** Static initialization (class-init phase) and instance initialization (construction phase) are two disjoint sequences. Partitioning a class body into *[all static fields, in their original relative order]* followed by *[all instance fields, in their original relative order]* therefore preserves both sequences exactly, and is semantics-preserving for every program. The pipeline does exactly this and nothing more; the order check in §11 verifies the two sequences separately, so the partition passes and any true reorder fails. **A static or instance *initializer block* freezes the whole field region** — the pipeline refuses to reorder fields in a class that has one.

### F3 — Collection-creation order

The codebase's own history is the citation. From [[Strategy — LUX v2]], carried over from the lux-refactor constitution:

> `c_gridConnections` creation order (**proven: reordering 8 chargers shifted production 4,835 → 3,539 MWh**), the `c_gridNodeExecutionListReverse` alias, field-initializer order, serial FP summation order. **Any formatter or refactor that reorders these changes physics.**

Eight objects moved in a list. **1,296 MWh — 27% of annual production — gone.** Not a rounding artifact: the model's dispatch walks the connection list in order, and who charges first decides who gets the surplus. This single measurement is why Track C is a formatter and not a refactorer, and it is the number to put in front of anyone who proposes "just let the IDE sort it".

### F4 — Serial floating-point summation order

IEEE 754 addition is **not associative**: `(a + b) + c ≠ a + (b + c)` in general (Goldberg, *What Every Computer Scientist Should Know About Floating-Point Arithmetic*, ACM Computing Surveys 23(1), 1991, §1.2; IEEE 754-2019). Java has made this fully deterministic and fully strict since JEP 306 (Java 17), which means the accumulation loops in `ZeroTimeSeries` and `ZeroAccumulator` produce a **repeatable** answer — and therefore that changing the order produces a repeatably *different* answer.

The gate is calibrated on that determinism: the four anchors are compared **bit-exact** —

```
BUSINESSPARK  consumed 47786.55129723124   produced 37983.879497671085
WOONWIJK      consumed 16923.768896245     produced  4797.0246915259695
```

— with a balance-closure sentinel at 1e-9 MWh (measured headroom 13.7×). A one-ULP change turns the gate red. That is the point: a formatter that is honest about F4 does not need to be trusted, it needs to be measured.

### F5 (corollary) — reflective member order

`Class#getDeclaredFields` documents that *"the elements in the returned array are not sorted and are not in any particular order"*, yet Jackson's property order in practice follows it. **Measured on this codebase:** the AnyLogic-derived types are annotated

```java
@JsonAutoDetect(
    fieldVisibility = Visibility.ANY,
    getterVisibility = Visibility.NONE,
    isGetterVisibility = Visibility.NONE, …)
```

so JSON property order derives from **field** order, which F2 freezes, and **not** from method order. Independently, the whole results path builds its JSON explicitly (`RapidRunSerializer` composes `LinkedHashMap` trees; `ParityHarness.buildHeadlessDoc` composes an `ObjectNode`; `CatalogServer` serialises explicit maps), so no model POJO is reflectively serialised at all. **That measurement is what licenses §3's method reordering** — and it is a measurement, so it is re-checked whenever the serialisation path changes. The five classes that do import `java.lang.reflect` (`Actor`, `EnergyModel`, `GIS_Object`, `GridConnection`, `GridNode` — all Agent-derived) are **excluded from method reordering** regardless (§10).

### F6 — What the floor costs, stated plainly

Erik asked for reordering of **properties and methods**. This template gives him methods (§3.4, licensed by F5) and refuses properties (F2), except for the provable static/instance partition. That is the honest trade: *fields do not move, and here is the 4,835 → 3,539 MWh reason; methods do move, and here is the `getterVisibility = NONE` reason.* A template that reordered everything would look more impressive for exactly as long as it took someone to run the anchors.

---

## 2. File structure and imports

**S1. One top-level class per file** (*Effective Java* Item 25; Google §3.4.1). Already true across all 265 backend files — no change.

**S2. Source file contents, in order** (Google §3): package statement → import statements → exactly one top-level class. No license header (this repo has none; do not invent one).

**S3. Import ordering** (Google §3.3.3): a single block of **static** imports, ASCII-sorted; one blank line; a single block of **non-static** imports, ASCII-sorted; no blank lines *within* a block. Imports affect name resolution only, at compile time (JLS §7.5) — reordering them is inert by construction, and the order check treats the import section as out of scope.

**S4. Wildcard imports stay.** Google §3.3.1 forbids them; this codebase keeps them, deliberately. The AnyLogic code generator emits a fixed prelude —

```java
import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;
```

— and the codemod reproduces it (`spike/tools/codemod_classes.py`) so that bare `traceln`, `roundToDecimal`, `min`, and every `OL_*` literal resolve exactly as they do inside AnyLogic. Expanding these to single-type imports would make the ported files stop matching their `_alp` originals, which is the property the provenance verifier depends on. **Declared deviation from Google §3.3.1, reason: byte-level traceability to the export.**

**S5. Duplicate imports are removed** (`RapidRunSerializer` imports `energy.lux.model.*` twice). Removing an unused or duplicated import is semantically inert; the formatter does it, the compiler proves it.

---

## 3. Member ordering — the template order

Google §3.4.2 declines to prescribe one: *"there is no single correct recipe … What is important is that each class uses some logical order, which its maintainer could explain if asked."* This note is that explanation. The order is chosen so a reader meets **what the class is** before **how it does it**, which is the same principle as *Effective Java* Item 15 (minimize accessibility) read as a layout rule: the widest-visibility members are the contract, and the contract goes first.

**M1 — the order, top to bottom:**

| # | Group | Internal order |
|---|---|---|
| 1 | `static final` constants | **frozen** — original relative order (F2) |
| 2 | Other static fields | **frozen** — original relative order (F2) |
| 3 | Instance fields | **frozen** — original relative order (F2) |
| 4 | Static / instance initializer blocks | **never moved; their presence freezes groups 1–3 in place** |
| 5 | Constructors | source order, shortest-arity-first only if already so |
| 6 | `public` methods | source order preserved (stable) |
| 7 | `protected` methods | source order preserved (stable) |
| 8 | package-private methods | source order preserved (stable) |
| 9 | `private` helpers | source order preserved (stable) |
| 10 | Nested types | source order preserved (stable) |

**M2 — the sort is stable, always.** Within each group, the original relative order is kept. The formatter never sorts alphabetically, never sorts by length, never "groups related methods". Stability is what makes the diff reviewable: every moved line moved for exactly one stated reason.

**M3 — overloads are never split** (Google §3.4.2.1). A group of same-named methods travels as one block, placed at the position of its *first* member. This overrides M1 when an overload set spans visibilities (rare here; measured 0 occurrences in the trial set).

**M4 — `@Override` methods stay with their visibility group.** They are not hoisted into a separate section. *Effective Java* Item 40 requires the annotation, not a location.

**M5 — a member's javadoc, block comment, and annotations travel with it.** A comment that sits on its own between two members (a section banner) is treated as belonging to the member that follows it. This is the one place where the pipeline can get it wrong, so it is also the one place the reviewer is asked to look.

**M6 — interfaces** follow the same order with groups 1–5 usually empty. Constants first, then methods in source order; interface members have no ordering semantics.

**M7 — enums are not reordered at all.** Not the literals (F1), not the members after them. Enum files are excluded from the pipeline entirely (§10).

---

## 4. Naming — the Hungarian heritage stays

> **Rule N.** `f_`, `v_`, `p_`, `c_`, `J_`, `I_`, `OL_`, `pop_`, `am_`, `acc_`, `fm_` and the unit suffixes are **the modelers' vocabulary**. They are not legacy, not debt, and not something the formatter has an opinion about. Nothing renames them. Ever.

This is a **declared, deliberate deviation from Google §5.1** ("Identifiers use only ASCII letters and digits, and, in a small number of cases noted below, underscores") and §5.2.5 (non-constant field names in `lowerCamelCase`). The reason is not sentiment; it is that these prefixes are the **shared index between the Java source and the AnyLogic model that Auke, Kofi, Bas and Naud still work in**. A modeler who reads `f_calculateHeatDemand` in `GCHouse.java` finds the same function in the AnyLogic Code tab. Rename it and the two artefacts stop being the same artefact — which is the exact failure mode the whole port was built to avoid.

Measured across the backend main source tree:

| Prefix | Occurrences | Means |
|---|---|---|
| `J_` | 2,290 | a plain Java class in the model (AnyLogic "Java class") |
| `OL_` | 2,068 | an AnyLogic OptionList → Java enum |
| `v_` | 2,008 | a variable (AnyLogic plain variable) |
| `p_` | 1,817 | a parameter (AnyLogic parameter) |
| `f_` | 1,640 | a function (AnyLogic function) |
| `c_` | 798 | a collection |
| `I_` | 467 | an interface |
| `am_`, `acc_`, `fm_` | 360 / 333 / 278 | asset-management, accumulator, flow-map members |
| `pop_`, `map_` | 115 / 153 | population, map |

And the **unit suffixes**, which are the codebase's best single readability feature and are worth defending loudly:

| Suffix | Occurrences | |
|---|---|---|
| `_kW` | 5,179 | power |
| `_h` | 1,845 | hours |
| `_kWh` | 1,370 | energy |
| `_MWh` | 974 | energy, model scale |
| `_fr` | 815 | fraction (0–1) |
| `_r` | 252 | ratio |
| `_pct` | 195 | percent |
| `_m3`, `_kg`, `_s`, `_MW`, `_C` | 49 / 17 / 12 / 10 / 1 | volume, mass, seconds, power, temperature |

A codebase where 10,000 identifiers carry their unit is *better* than Google's guide on the axis that matters for a physics model. Say so to anyone who calls it Hungarian notation: Simonyi's original "Apps Hungarian" encoded the *kind* of a quantity precisely so that a `_kW` could never be added to a `_kWh`, and that is what these are. The degenerate "Systems Hungarian" (`strName`, `lpszFoo`) that the industry rightly abandoned encoded the *machine type*, which the compiler already knows. This codebase does the good one.

**N1.** New code (Claude's or the team's) in `energy.lux.*` follows Google naming. Ported code keeps the model's naming. The package boundary is the seam: `energy.lux.model` and `zeroPackage` speak model; `energy.lux.server`, `energy.lux.catalog`, `energy.lux.results` speak Java.

**N2.** `static final` constants are the only place the two agree: `UPPER_SNAKE_CASE` (Google §5.2.4). Measured: 20 static fields across the 118-clean set; the formatter does not rename the ones that deviate, it only moves them to group 1.

---

## 5. Javadoc and comments

> **Rule C.** Comment text is **never** edited by the formatter — not reflowed for meaning, not translated, not "improved", not deleted as redundant. Only its *placement and wrapping* are normalised.

This is a second declared deviation, this time from Fowler, who lists comments as a code smell (*Refactoring* 2nd ed., ch. 3: "when you feel the need to write a comment, first try to refactor the code so that any comment becomes superfluous"). Here the comments are **the modelers' domain knowledge**, often the only written record of why a coefficient is what it is, and Track A exists precisely to put back the ones the port dropped. Deleting a "redundant" comment would destroy evidence. *Effective Java* Item 56 (doc comments for all exposed API elements) applies to new code only — this template never *adds* javadoc to ported code either, because an AI-written javadoc is indistinguishable from a modeler's and that ambiguity is worse than a missing comment.

**C1 — javadoc placement** (Google §7.1.1): immediately before the member, after any annotations? No — **before** the annotations, which is the JLS/Javadoc requirement and Google's illustrated form. `/** … */`, not `/* … */`, not a run of `//`.

**C2 — one-line javadoc.** A javadoc whose whole content fits on one line within the column limit is written on one line: `/** Default constructor for serialization */`. Google §7.1.1 allows this and google-java-format produces it. This is the single biggest vertical-space win in the ported files — the export writes every one-sentence javadoc as three lines.

**C3 — trailing comments** stay on their line if they fit, and are wrapped by the formatter if they do not. Where wrapping a very long trailing comment produces an ugly result (the formatter pushes the code up and the comment down), that is accepted rather than hand-fixed: hand-fixing is the thing this template exists to abolish.

**C4 — the `ALCODE*` markers** the AnyLogic exporter leaves behind are comments and stay comments. They are provenance.

**C5 — physics comments are load-bearing.** A comment that explains an ordering (`// order matters: the reverse list is an alias, not a copy`) is on the same footing as the code it guards. Rule F applies to it: the formatter may not separate it from its statement.

---

## 6. Line breaks — the discipline

**L1 — column limit 100** (Google §4.4). Not 80 (the unit suffixes and the `J_`/`OL_` prefixes make identifiers long, and 80 shreds them), not 120 (side-by-side diff on a laptop). 2,506 lines currently exceed 100.

**L2 — line-wrapping is the formatter's job, not the author's** (Google §4.5). The break goes at a higher syntactic level; continuation lines get +4 (Google §4.5.2, "at least +4"); a method's arguments either all fit on one line or each goes on its own line. The eight-parameter `J_EAStorage` constructor is the canonical case:

*before* (one 289-column line):
```java
    public J_EAStorage(I_AssetOwner owner,  OL_EnergyAssetType energyAssetType, OL_EnergyCarriers storageMedium, double chargeCapacity_kW, double storageCapacity_kWh, double roundTripEfficiency_fr, double initialStateOfCharge_fr, J_TimeParameters timeParameters ) {
```
*after*:
```java
  public J_EAStorage(
      I_AssetOwner owner,
      OL_EnergyAssetType energyAssetType,
      OL_EnergyCarriers storageMedium,
      double chargeCapacity_kW,
      double storageCapacity_kWh,
      double roundTripEfficiency_fr,
      double initialStateOfCharge_fr,
      J_TimeParameters timeParameters) {
```
Eight parameters is a design smell (*Effective Java* Item 51, "Design method signatures carefully" — aim for four or fewer); this template does **not** fix it, it makes it visible. That is the correct division of labour: the formatter surfaces the smell, a modeler decides whether the signature changes.

**L3 — braces: K&R** (Google §4.1.2): no line break before `{`, line break after `{`, line break before `}`. Empty blocks may be concise: `public J_EAStorage() {}`.

**L4 — braces are always used**, even for a one-statement `if` (Google §4.1.1). The formatter does not add them (that would be an AST edit); the reviewer flags the ones missing.

**L5 — one statement per line** (Google §4.6.1). The formatter does not split `a; b;` on one line (AST edit); it is a review item.

**L6 — no line break is ever inserted or removed *inside* a string literal or a numeric literal.** Trivially true of an AST-preserving formatter, and the order check's token comparison proves it per file.

---

## 7. Vertical whitespace — the rhythm

**V1 — exactly one blank line between consecutive members** (Google §4.6.1): between fields, between a field block and the first constructor, between methods. 232 runs of 2+ blank lines currently exist; all collapse to one.

**V2 — no blank line immediately after `{` of a class or method, and none immediately before `}`.**

**V3 — a blank line *inside* a method body is the author's** — the formatter collapses runs to one but never removes a single blank line. Those blanks are how a modeler separates the three phases of a dispatch step, and they are the cheapest structure in the file.

**V4 — no trailing whitespace anywhere** (2,761 lines today). This is the single most annoying property of the exported code: it makes every unrelated `git diff` noisy.

**V5 — file ends with exactly one newline, no blank line before it.**

**V6 — the target rhythm**, stated so it can be checked by eye:

```
package                      ← 1 line
                             ← blank
static imports               ← sorted block, no internal blanks
                             ← blank
imports                      ← sorted block, no internal blanks
                             ← blank
/** class javadoc */
public class X extends Y {
                             ← no blank here
  constants                  ← one blank between groups, none within
  fields
                             ← blank
  constructors               ← one blank between each
                             ← blank
  public methods
  protected methods
  private helpers
  nested types
}                            ← no blank before
```

---

## 8. Indentation and horizontal whitespace

**H1 — spaces only, never tabs** (Google §2.3.1). 9,974 tab-indented lines vs 8,608 space-indented, with **131 of 170 files mixing both** — this is the defect that makes the current code look untended at a glance, and it is 100% mechanical.

**H2 — block indent = +2** (Google §4.2). Deliberate, and it is the one visible break with the export's 4-space/tab habit. Reasons: (a) it is the reference implementation's default, so "run google-java-format" and "follow this template" are the same instruction and can never drift apart; (b) the model code nests deeply (dispatch loops inside carrier loops inside timestep loops) and 2-space indentation buys back roughly 30 columns at depth 6, which is what makes the 100-column limit workable without gratuitous wrapping. Continuation indent +4 (Google §4.5.2).

**H3 — no horizontal alignment** (Google §4.6.3): columns of `=` or of field names are not aligned. Alignment survives exactly until the next rename, and then produces a diff touching lines nobody edited.

**H4 — modifiers in JLS order** (Google §4.8.7): `public protected private abstract default static final transient volatile synchronized native strictfp`.

---

## 9. What the formatter must not do

A list, so it can be checked against a diff:

1. Not rename anything (§4).
2. Not add, delete or edit comment text (§5).
3. Not touch enums (F1, M7).
4. Not move a field relative to another field (F2).
5. Not reorder statements, ever — not even two adjacent independent ones. Fowler's *Slide Statements* is a refactoring with a side-effect check; this is a formatter with no check.
6. Not change a numeric literal's spelling (`1e-9` stays `1e-9`, `0.5` does not become `.5`).
7. Not introduce or remove `final`, `var`, `@Override`, or any other token.
8. Not split or merge files.
9. Not touch anything outside the target set of §10.
10. Not run without the §11 gate. A green build is not sufficient; the order check and the anchors are.

---

## 10. Target set and exclusions

Per the marathon plan's **assumed reading 2** (confirmed by Auke, 25 July): the aggressive treatment targets the **AnyLogic-derived ported model code**. Full per-file classification with counts is in [[Format provenance — Track C]]; the summary:

| Bucket | Files | Lines | In scope? |
|---|---|---|---|
| **A1** AnyLogic engine `_alp/Classes` → codemod | 138 | 17,643 | **yes**, minus the carve-outs below |
| **A3** Interface-Loader `_alp/Classes` → codemod | 6 | 1,507 | **yes** for the 3 in `model`; the 3 in `loader` are Track F's ground |
| **A2** AnyLogic engine `_alp/Agents` → `extract_agents.py` | 26 | 6,284 | fair game, **deferred to pass 2** (no `_alp` Java twin to verify against; 5 use `java.lang.reflect`) |
| **A4** `.alpx` OptionLists → `OL_*` enums | 41 | 525 | **no** — F1 |
| **B** Port scaffolding written during the port (`HeadlessLoader`, `SliderCatalog`, `SliderEffects`, `RapidRunSerializer`, `ParityHarness`, `CatalogServer`, …) | 27 | 11,445 | **no** — Claude's code (Erik's caveat) |
| **C** AnyLogic engine API stubs (`backend/anylogicstub/`) | 12 | 357 | **no** — hand-written compatibility surface |
| **D** The modelers' own Java library (`zeroPackage/`) | 6 | 994 | **no** — team-authored, pre-lux2 |
| **E** lux2-era tests | 9 | 593 | **no** — new-build |
| Erik's Gradle/build files, CI, frontend | — | — | **no** — team-authored (Auke's caveat) |
| | **265** | **39,348** | |

**Carve-outs inside the AnyLogic bucket:**

| Excluded | Count | Reason |
|---|---|---|
| `OL_*.java` | 41 | F1 — enum literal order is frozen; a formatter has nothing to gain and everything to lose |
| The 26 Agent classes (`EnergyModel`, `GridConnection`, `GridNode`, `Actor`, `GIS_Object`, …) | 26 | reconstructed by `extract_agents.py` from XML, not exported as Java: they cannot be provenance-verified against `_alp`, five of them use `java.lang.reflect` (F5), and they are the largest and most physics-central files. **Deferred to a second pass with its own measurement.** |
| `J_AVGC_data` | 1 | declared-different (two reconstructed fields); Track A's ground |
| `J_AssetsMetaData`, `J_EAFuelVehicle` | 2 | in flight elsewhere (`J_EAFuelVehicle` changed by PR #22 today) |

**Formattable set: 138 files, 17,843 lines** — see [[Format provenance — Track C]] for the exact per-file list. **Trial set: 10 files, 2,540 lines** (claimed in `Log-sessions\ORCH-claims.md` before any formatting commit, so Track A could exclude them).

---

## 11. The pipeline — how this template is applied and proved

**Erik's own 2-commit workflow** (issue #12), followed verbatim because following it is itself the deliverable:

- **Commit 1 — the mechanical baseline.** `google-java-format` only. No member moves. This is the commit where a reviewer's eye can skip every line, because the tool that produced it is an AST-preserving pretty-printer: it parses with javac's own parser and re-prints; it cannot reorder a declaration or alter a token.
- **Commit 2 — the template-driven reordering.** `tools/reorder_members.py`, implementing §3 and nothing else, followed by a second google-java-format pass to renormalise. **The PR diff then shows exactly the AI's hand**: commit 1 is the tool, commit 2 is the judgement.

**The exact commands** (pinned, so this reruns mechanically):

```
# stage 1 — google-java-format 1.28.0 (Google style: 2-space, 100 col, sorted imports)
java --add-exports jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED \
     --add-exports jdk.compiler/com.sun.tools.javac.file=ALL-UNNAMED \
     --add-exports jdk.compiler/com.sun.tools.javac.parser=ALL-UNNAMED \
     --add-exports jdk.compiler/com.sun.tools.javac.tree=ALL-UNNAMED \
     --add-exports jdk.compiler/com.sun.tools.javac.util=ALL-UNNAMED \
     -jar tools/google-java-format-1.28.0-all-deps.jar --replace @tools/format-targets.txt

# stage 2 — template member ordering (§3)
python tools/reorder_members.py --apply @tools/format-targets.txt
```

Both are wrapped by `tools/format_pipeline.py`, which also snapshots pre/post for the gate. The `--add-exports` flags are required on JDK 16+ (this repo is on JDK 25); they are not optional and not cosmetic.

**The gate — three instruments, in this order:**

1. **`python tools/order_check.py <pre-dir> <post-dir>`** — the static proof the anchors cannot give. Anchors only see code that *executes on the two demo datasets*; `OL_GridNodeType` is the standing proof that a real hazard can be invisible to them. The check extracts, from pre and post, and requires equality:
   - every **enum literal sequence** (per enum, in order);
   - every type's **static-initialized** and **instance-initialized** field sequences, including initializer blocks as positional entries (separate sequences — this is the declared F2 relaxation, and only that);
   - per method, the ordered sequence of **method-call names inside every loop body** (`for`, enhanced-`for`, `while`, `do`), and, more strictly, over the whole body;
   - the **multiset of all code tokens** in the file (comments and imports excluded) — which catches any token added, removed or altered anywhere.
   It ships with `--self-test`: a red-check that injects an enum swap, a field-initializer swap, a swapped call inside a loop, and a changed literal (all must go **red**), and a pure reformat, a method move, and a static/instance partition (all must go **green**). Repeatable proof rather than a claim in a log.
2. **`backend\gradlew.bat :merged:test`** — 11 tests, the four anchors bit-exact, the balance sentinel at 1e-9. ~95 s.
3. **CI on main** as referee; red on main = immediate revert, no debate.

**The comment verifier's gate mode does not apply here** and is deliberately not run: it requires token-identical streams before and after, which member reordering breaks by design. `order_check.py` is its counterpart for layout work — same philosophy (total, no whitelist, self-tested), different invariant.

**The price of that, measured on the trial and stated rather than discovered later.** Because reordering breaks token-stream identity, a formatted file also stops matching its `_alp` original under the verifier's **provenance** mode. Re-run after the 10-file trial:

```
identical           : 118 -> 108
really different    :   2 ->  12      (the 12 = J_AVGC_data, J_EAFuelVehicle, and the 10 trial files)
```

Nothing is broken by this — the ownership map already makes the Track A and Track C sets disjoint, and Track A's **gate** mode (a file self-diffed before and after its own edit) is untouched. But after the full run, ~138 files can no longer be diffed against the AnyLogic export by that tool. Two mitigations, neither done yet: (a) source a file's comments **before** formatting it, which A-xor-C exclusivity already enforces; (b) give `order_check.py` a `--provenance` mode — it already compares per-method bodies keyed by name+arity, so it is member-order-insensitive by construction and would be the natural home for the check.

---

## 12. Citations

- **Google Java Style Guide** — §2.3.1 whitespace, §3 file structure, §3.3.1 no wildcard imports *(declared deviation, S4)*, §3.3.3 import ordering, §3.4.2 member ordering *("no single correct recipe")*, §3.4.2.1 overloads never split, §4.1.1–4.1.2 braces, §4.2 +2 block indent, §4.4 100-column limit, §4.5 line-wrapping, §4.6.1 vertical whitespace, §4.6.3 no horizontal alignment, §4.8.2 one variable per declaration, §4.8.7 modifier order, §5.1 identifier characters *(declared deviation, §4)*, §5.2.4–5.2.5 naming, §7.1.1 javadoc form, §7.2 summary fragment, §7.3.1 self-explanatory members.
- **Bloch, *Effective Java*, 3rd ed. (2018)** — Item 15 (minimize accessibility → the layout principle in §3), Item 25 (one top-level class per file), Item 34 (enums over int constants), **Item 35 (instance fields, never ordinals → F1)**, Item 40 (`@Override`), Item 51 (design method signatures carefully → L2), Item 56 (doc comments for exposed API), Item 57 (minimize local-variable scope), Item 67 (optimize judiciously).
- **Fowler, *Refactoring*, 2nd ed. (2018)** — the definition of refactoring (ch. 2) as the line this template stays behind; *Slide Statements* (ch. 8) and its interference check as the reason statement order is untouchable; comments-as-smell (ch. 3) as a **declared deviation** (§5).
- **JLS (Java SE 21+)** — §7.5 import declarations, §8.3.3 forward references, §8.9.1 enum constants and `ordinal`, §12.4.2 step 9 class initialization order, §12.5 step 4 instance initialization order, §15.18.2 additive operators.
- **JEP 306**, *Restore Always-Strict Floating-Point Semantics* (Java 17) — why F4's non-associativity is repeatable, and therefore measurable.
- **Goldberg (1991)**, *What Every Computer Scientist Should Know About Floating-Point Arithmetic*, ACM Computing Surveys 23(1):5–48; **IEEE 754-2019** — F4.
- **`java.lang.Class#getDeclaredFields`** javadoc ("not in any particular order") and **`java.lang.Enum#ordinal`** javadoc ("most programmers will have no use for this method") — F5, F1.
- **This codebase's own measurements** — the 4,835 → 3,539 MWh charger-reorder incident ([[Strategy — LUX v2]]); PR #23's four inertness measurements on `OL_GridNodeType`; the `getterVisibility = NONE` annotation census; the four bit-exact anchors.
