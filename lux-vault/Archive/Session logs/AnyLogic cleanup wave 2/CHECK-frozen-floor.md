# Frozen floor — independent check across the whole night

*Run by the orchestrating session at 00:20 on 26 Jul 2026, not by any of the units it checks. Part of [[Run plan — wave 2, unattended overnight]]. One file per record, so concurrent lanes never conflict.*

## The question

Five files in `energy/lux/model` import `java.lang.reflect`: **`Actor`, `EnergyModel`, `GIS_Object`, `GridConnection`, `GridNode`**. Jackson reads their **declared field order** back through `getDeclaredFields()`, so in those five files the order of members is part of the model's **output**, not its layout. Frozen floor **F5**. `EnergyModel` and `GridConnection` additionally hold the collection-creation order that once shifted production **4,835 → 3,539 MWh (−27 %)**.

U2 proved these five untouched **inside its own run**. That is the weaker claim. This is the wider one: are they still untouched across **U2 and U3 together**, from the census sha to the current tip?

## The measurement

Instrument checked first, so a green result means something:

```
python tools/order_check.py --self-test
  -> 10/10 self-test cases behaved as specified
     (including the four "want FAIL" cases: a swapped call pair,
      a literal changed 1e-9 -> 1e-8, a statement deleted)
```

Then the five files extracted at both ends and compared:

```
pre  = git show 6096357:<path>        (the U0 census commit)
post = git show origin/main:<path>    (current tip, after U2 #48 and U3 #49)

python tools/order_check.py <pre-dir> <post-dir>
  files compared : 5
  passed         : 5
  failed         : 0
```

`order_check` compares enum sequences, **field sequences**, per-method complete body token sequences and the token multiset — the field sequence being exactly the thing Jackson follows.

**Verdict: the frozen floor held across the whole night.**

## A false alarm, recorded on purpose

Before running the instrument, this session tried a quicker check of its own: grep each file for declaration lines anchored to the start of a line, extract the identifier names in order, and hash the sequence. That reported **four of the five as CHANGED**.

It was wrong. Reformatting rewraps lines, so a declaration that used to begin a line may no longer do so — a `^`-anchored regex therefore sees a **different set of declarations**, not a different **order** of the same ones. The crude check was measuring the formatter's line breaks and calling them member moves.

This is written down rather than deleted for two reasons: so nobody re-derives the same false positive later and believes it, and because it is a working example of the project's own rule — *judgement by instruments, not by code that looks right*. A self-tested tool that compares the actual sequences beat a plausible-looking one-liner, and the one-liner would have raised a false alarm about the most dangerous files in the codebase.

## What this does NOT cover

- It checks the **five reflective files only**. The other 159 in-scope files are covered by each unit's own `order_check` run, not by this one.
- It compares `6096357` to the tip at 00:20. **U4 and U6 are still running**; anything they land is outside this check and needs its own.
- It proves member **order** is unchanged. It does not prove the files are otherwise identical — they are deliberately reformatted, which is the whole point.
