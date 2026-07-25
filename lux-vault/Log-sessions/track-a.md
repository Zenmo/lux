# Track A — comments back

*Session log. Scope per [[Marathon 25-26 July and week plan]] §Track A and `ORCH-claims.md`: reinstate the
modellers' original comments the port abridged. Phase 1 = the lux2 twins of `_alp\Classes\Class.*.java`,
minus `OL_*`, `J_EAFuelVehicle`, `J_AssetsMetaData`, `J_AVGC_data` (other tracks own those).*

## Phase 1 — the Classes: closed, 0 files edited, because nothing was abridged

**The premise did not hold, and that is the finding.** Track A phase 1 was budgeted to restore comments
the port dropped from the Class files. Measurement says the port dropped none of them.

Across the **135 in-scope pairs**, every comment of every `Class.*.java` original is present in its lux2
twin — same texts, same order, verbatim, Dutch and URLs and narrative asides included. Not one file
needed an edit, so no batch branches were opened and no comment PR was raised.

| measurement | result |
|---|---|
| in-scope pairs (`Class.*.java` with a lux2 twin, minus the four excluded sets) | **135** |
| files with any missing comment text | **0** |
| authored comment texts missing | **0** |
| comment-line count differing between original and twin | **0 files** |
| code identity, `comment_verifier.py provenance --batch` (all 138 incl. excluded) | 118 identical + 18 qualifier-rule-only + 1 declared (`J_AVGC_data`) + 1 real (`J_EAFuelVehicle`) |

Both numbers come from committed instruments, so anyone can re-run them:

```
python tools\comment_verifier.py --self-test                     # 7 cases, 0 failures
python tools\comment_census.py classes ^
    --exclude J_EAFuelVehicle.java --exclude J_AssetsMetaData.java --exclude J_AVGC_data.java ^
    --exclude-prefix OL_ ^
    C:\dev\lux-refactor\zero_engine-main\zero_engine-main\_alp\Classes ^
    backend\merged\src\main\java\energy\lux\model
```

`tools\comment_census.py` is this unit's one deliverable: the counterpart to the verifier. The verifier
asks *did the code survive*; the census asks *did the comments survive, and where did they not*. It never
writes a Java file.

**Anchors were not run and no backend file was touched.** The unit's whole diff is one new measuring
script plus this note. Burning a 6 GB anchor slot — the weekend's real mutex — to prove that a
documentation change did not move the physics would have cost another session its slot for nothing.

### Two honest footnotes

- **13 originals have no lux2 twin at all** — five `*Mixin.java`, `J_FlowsMapEnumMap`, and six
  `J_HeatingManagement*` variants (Building/Profile × Simple/HybridHeatPump/WithPTBufferSimple). They are
  unported classes, not stripped ones; nothing in lux2 references them. Restoring their comments would
  mean porting the classes, which is [[Port completeness register]] work, not Track A's.
- **`J_EAFuelVehicle` really is missing two comments** (two commented-out assignment lines) — and it is
  also the single file the provenance verifier reports as code-different. Both facts point at the same
  in-flight rework by the track that owns it. Left alone, as scoped.

## Where the comment loss actually is — a retarget map for phase 2

The abridgement the plan expected is real, but it happened in the **agents**, not the Classes. Same
census, `agents` layout, `_alp\Agents\<Name>\Code\*.java` against the single lux2 `<Name>.java`:

| agent | authored comments missing | lux2 code tokens vs original | reading |
|---|---|---|---|
| EnergyCoop | 54 | 83% | **comment work** |
| GCNeighborhood | 26 | 85% | **comment work** |
| ConnectionOwner | 22 | 73% | **comment work** |
| EnergyModel | 12 | 138% | **comment work** |
| GridConnection | 4 | 103% | **comment work** |
| GCIndustry | 75 | 1% | code never ported |
| GCDistrictHeating | 71 | 10% | code never ported |
| EnergyDataViewer | 56 | 1% | code never ported |
| UI_EnergyAsset | 6 | 4% | code never ported |
| GridNode, GridOperator, GIS_Object, EnergySupplier, NationalEnergyMarket, GCHouse, UI_GridNode, Actor | 0 | — | clean |

Two corrections that shrink the apparent backlog by three quarters, and both matter:

1. **A raw text-diff reports 820 missing comments; 494 of them are `/*ALCODESTART::<epoch-ms>*/` and
   `/*ALCODEEND*/`** — AnyLogic's own region delimiters, machine-written, carrying no modeller meaning.
   The port was right to drop them and restoring them would be vandalism. The census counts them in a
   separate `gen` column and never in the backlog.
2. **Of the 326 authored comments that remain, 208 sit on agents whose code was never ported** — a lux2
   twin at 1% of the original's token count is a stub, and its "missing" comments are missing because the
   functions they describe do not exist. That is register work, not comment work. The `tok%` column is
   what separates the two, which is why the census reports it beside every count.

**So phase 2's real target is 118 authored comments across five agent files.** Small, sharply located,
and worth doing — these are the narrative asides on code that *is* live.

**It is not launched, deliberately.** `EnergyModel.java`, `GridConnection.java` and `GridNode.java` are
exactly the files Track G3 is merging into this weekend, and the ownership map makes packages
A-xor-C-xor-F-xor-G3 four-way exclusive. Phase 2 needs an orchestrator assignment and a G3-quiet window,
not a session grabbing the files at the end of its own unit.

## Status

- Phase 1: **closed** — 135/135 files verified comment-complete, 0 edited, 0 verifier failures.
- Phase 2 (five agents, 118 comments): **scoped and measured, awaiting assignment** — needs the G3 window.
- Excluded throughout, as scoped: `OL_*`, `J_EAFuelVehicle`, `J_AssetsMetaData`, `J_AVGC_data`
  (the AVGC 74 URLs + 95 descriptions from the loader repo's `Variables.xml` remain that unit's work).
