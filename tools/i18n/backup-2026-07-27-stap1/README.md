# Proof backup — the frozen word list, as it stood before STAP 1

This folder is a **frozen photocopy**, taken 27 July 2026 in the morning, of the Dutch/English
UI word list and the machinery that proves it never moved. Nothing here is read by the app, by
any build, or by any check. It exists to be looked at later.

## Why it exists

Auke authorised editing the frozen Dutch/English word list this morning (the STAP 1 renames).
Editing a *frozen* file destroys the very thing the freeze was for: the ability to show that the
Dutch column was byte-identical to what shipped. So before a single word changes, Auke asked for

> "a backup copy of that file to show our starting point was true"

That is this folder. After the renames land, anyone can compare the new word list against these
copies and see exactly what changed and what did not — without having to trust anybody's memory
or dig through git history.

## What is in here

All four files are **byte-identical copies** (verified by comparing git blob hashes, not by eye)
of the live files at the moment of the backup:

| File | What it is | Lines | Bytes |
| --- | --- | --: | --: |
| `labels.ts` | **The live word list itself** — the master table, one row per UI string, Dutch + English. Copied from `frontend/src/lib/i18n/labels.ts`. | 1409 | 169,899 |
| `nl-freeze.json` | **The proof.** One sha256 per Dutch string plus one digest over the whole column. Copied from `tools/i18n/nl-freeze.json`. | 1091 | 106,932 |
| `TRANSLATIONS.md` | The human-readable version of the same table, generated from `labels.ts`. Copied from `frontend/src/lib/i18n/TRANSLATIONS.md`. | 1139 | 145,137 |
| `known-orphans.json` | The agreed list of rows no code reads yet — the freeze of that debt. Copied from `tools/i18n/known-orphans.json`. | 127 | 6,847 |

## Where these came from (measured, not assumed)

Every one of the four files was last changed by the **same commit**, so the backup is one coherent
moment, not a mix of states:

- **Source commit: `a2ab144e975e9af01ce65be14d8ad3691f8c65a3`** (`a2ab144`, 27 Jul 2026 01:06)
  *"A-16 waiver executed: 818 Dutch strings moved into the word list, 1 frontend Dutch string left
  on the English screen"*
- Repository state when the copy was taken: `b510b7410f74aeaf99865b7f38df3d68370e81e9`
- The working tree was **clean** for all four paths at copy time — what is backed up here is exactly
  what was committed, with no unsaved edits mixed in.

Blob hashes, so each file can be checked individually:

| File | git blob sha |
| --- | --- |
| `labels.ts` | `ec8575a0f41d90d5443e6e0834424d540c826c74` |
| `nl-freeze.json` | `93feab6bea0406dc47d75082b2f8071e08f2f88d` |
| `TRANSLATIONS.md` | `15403db090690456a861cdfcd53c0a5c0481e1f6` |
| `known-orphans.json` | `c769d83c85dea5c582ec8bc6544fa2266227ea7d` |

## The starting point was true — checked, not claimed

Immediately before copying, the freeze guard was run against the live table. It passed:

```
$ node tools/i18n/freeze-nl.mjs --check
ok     frontend/src/lib/i18n/labels.ts — all 1079 Dutch texts match tools/i18n/nl-freeze.json
digest 1a1b340cec3578baedf3525d1076095cb36566b3ec96448550402998d1450a72
exit 0
```

So at the moment of this backup: **1079 rows, all 1079 Dutch texts matching their frozen hash,
whole-column digest `1a1b340cec3578baedf3525d1076095cb36566b3ec96448550402998d1450a72`.**
That digest is the single number to quote when someone asks what the starting point was.

## The machinery is not copied — it is pinned instead

The scripts that produce and check these files are unchanged code, so copying them would only
create a second copy to keep straight. They are pinned here by commit instead. All five come from
**`b4e25d412d569c47bce07d42616c4743f89bec65`** (`b4e25d4`, 26 Jul 2026 00:12, PR #50 — *"A-19 B:
the UI-string loop is now machine-checked"*):

`tools/i18n/freeze-nl.mjs` · `labels-lib.mjs` · `check-key-parity.mjs` ·
`generate-i18n-docs.mjs` · `import-worksheet.mjs`

## How to use this later

To see what STAP 1 actually changed:

```
git diff --no-index tools/i18n/backup-2026-07-27-stap1/labels.ts frontend/src/lib/i18n/labels.ts
```

To re-prove the old starting point from scratch, check out `a2ab144` and run
`node tools/i18n/freeze-nl.mjs --check` — it must print the same digest as above.

**Do not edit anything in this folder.** If it is ever wrong, it is worthless; the whole point is
that it is untouched. It is also deliberately outside `frontend/src`, so no build, type check or
key-parity scan ever reads it.
