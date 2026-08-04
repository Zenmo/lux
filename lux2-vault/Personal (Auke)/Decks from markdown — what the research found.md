# Decks from markdown — what the research found

*Your idea: the vault holds the material, Claude Code builds the PowerPoint. Eleven agents spent 39 minutes on it — six research probes, three competing designs, two critics tearing those designs apart. This note is what came back.*

**The short answer: the tooling question has a clean answer, and it is not the question that decides this.** Building a brand-compliant `.pptx` from markdown is solved — Python plus the PowerPoint you already own. But the research went looking at your actual presentations, and three of the four things the idea rests on are not true of your decks. That is the finding, not the tool comparison.

Related: `How we work\` → [[Research - Obsidian and the markdown tool landscape]]. The decision is card **A-57** on [[Auke's board]].

---

## Where the numbers come from

The agents read files on this machine, read-only: `Dropbox\`, `OneDrive - TU Eindhoven\`, `OneDrive\`, `Documents\`, `Downloads\`, `Desktop\`, and the Zotero database. Nothing was written, moved or uploaded. Worth knowing, because the interesting findings are all from folders nobody mentioned in the chat.

**Verified by hand afterwards** (I re-ran these myself, 29 Jul): the deck counts per drive, the theme of seven keynotes, the chart counts, the video sizes.
**Reported by the agents, not re-checked**: slide-reuse percentages, speaker-note counts, the Zotero total, and everything about how the Python libraries behave internally.

---

## Three premises that do not survive the measurement

### 1. There is no house style to enforce

Every design assumed a corporate template to obey. Seven of your recent keynotes carry the **same theme: "Kantoorthema", Century Gothic** — the stock Microsoft Office theme with one font swapped. Two variants of it, five decks on one and two on the other, and no third.

| Deck | Theme | Font | Native charts | Size | of which video |
|---|---|---|---|---|---|
| Presentatie aan Brabant | Kantoorthema | Century Gothic | 0 | 1 175 MB | **1 159 MB** |
| PowerSummit | Kantoorthema | Century Gothic | 4 | 826 MB | 760 MB |
| Holon masterclass | Kantoorthema | Century Gothic | 0 | 159 MB | 114 MB |
| Zaptec Masterclass | Kantoorthema | Century Gothic | 0 | 155 MB | 114 MB |
| Urgenda | Kantoorthema | Century Gothic | 0 | 151 MB | 114 MB |
| Annelies | Kantoorthema | Century Gothic | 0 | 151 MB | 114 MB |
| HOLON2 voortgangsoverleg | Kantoorthema | Century Gothic | 0 | 8 MB | 0 |

There is **no `.potx` anywhere on the machine** — the agents checked 77 PowerPoint files across every drive and found not one template file.

So the machinery all three designs built — a closed vocabulary of layout names, a ban on colour literals, a schema validator, a font gate, roughly 300 lines of bespoke checking per design — exists to protect *Century Gothic on the Office default*, which is already perfectly consistent because nothing ever varies it.

**And the real style problem is the opposite one.** Zaptec, Urgenda, HOLON, NEON, NGinfra, PowerSummit — you speak at other people's events, and those hosts send their own templates. "Put my storyline into whichever template arrived this month" is a genuine, recurring job. None of the three designs supports more than one template.

### 2. Video is not occasional — it is most of every deck

By slide count video is rare. By bytes it is the deck. Brabant is **1 159 MB of video out of 1 175 MB**. PowerSummit 760 of 826. And the *same 114 MB clip* sits inside Holon, Zaptec, Urgenda and Annelies — one file, stored four times.

This kills "regenerate the whole deck each time" as a default, which is the assumption all three designs lean on to avoid writing the hardest code. Rebuilding a deck means re-embedding a gigabyte. Nobody measured whether the Python library can even embed a 114 MB clip without producing a file PowerPoint refuses; its own author flags that function as experimental, and there is no published account anywhere of an agent successfully embedding video in a deck.

### 3. Obsidian is not an existing habit here

One vault is registered on this machine: `C:\dev\lux2\lux-vault`, first opened four days ago, 146 markdown files, **zero images**, 2 of 146 notes carrying properties. Your actual working surfaces are Dropbox, two OneDrives, and Zotero.

That is not an argument against Obsidian. It is an argument against treating it as load-bearing. What the pipeline genuinely needs is *a folder of markdown files, wikilinks, and inline image preview* — which is a folder plus any editor. Every design reads the files directly off disk; none uses a plugin. Saying that out loud changes the risk: "he stops opening the vault" becomes a visible failure mode instead of an assumption.

### The premise that does hold: PowerPoint, editable, is the right target

Two alternatives are measurably dead for you — no Google Drive on the machine, no bookmarks for Slides, Canva, Prezi, Pitch or Figma. And hosts who send a `.pptx` template expect one back. Tools that export slides as one flat picture per slide (Marp, Slidev, most HTML deck tools) are out for that reason alone.

---

## The tool question, settled

**pandoc cannot do it, and this is architectural, not a version gap.** An agent tested pandoc 3.8.3 — which is already installed here — and confirmed empirically: its PowerPoint writer chooses among exactly **seven hard-coded layout names**, defined as a fixed record in its source code. A `layout="Big Quote"` attribute on a heading is *silently ignored* and the slide falls back to "Title and Content". Quarto sits on top of pandoc and inherits the same ceiling. Both are therefore only usable if seven generic layouts are enough.

**What can do it:** `python-pptx` — it opens your own file, addresses any named layout, fills the placeholders the template defines, and writes native editable charts with an embedded spreadsheet. It is one `pip install` away; the rest of the Python stack it needs is already here. It is also dormant upstream (last release Aug 2024, 534 open issues), which is a stable frozen substrate rather than a growing product.

**The pleasant surprise:** `pywin32` is already installed and PowerPoint is registered for automation, so Python can drive the real PowerPoint directly. That gives three things nothing else does — it reads template files the Python library refuses, it renders slides with the true font stack rather than a substitute, and it measures **exact text overflow** (PowerPoint's own layout engine reporting how tall the text actually is, ~556 measurements per second). Text spilling out of its box is the number-one visible defect in generated decks, and on this machine it is exactly solvable. The catch: it needs a live desktop session, and it attaches to your running PowerPoint rather than starting a private one.

**The one structural idea worth keeping from all three designs:** the model writes markdown; a deterministic Python program writes the binary. No language model ever touches the file format. That means changing a number in a data table and re-running gives you the same deck with the new number, with no model in the loop.

---

## What the critics broke

Two adversarial agents attacked the three designs. Five findings were rated fatal:

- **Every generated slide would have no slide number, no footer and no date.** The library's slide-creation call skips those three placeholder types by design. All three designs' checkers assert things about shapes that *exist* — a missing shape produces no failure. So the deck would violate house style on 100% of slides and every check would report green.
- **Layout names are not unique.** `P2P.pptx` has 46 layouts across 4 masters with only 25 distinct names; "Two Content" appears three times. And the library only ever sees the *first* master's layouts. "Address the layout by name" — the foundation of all three designs — does not work on the only template you own.
- **The artifact that maps "this field goes in that placeholder" does not exist in any design**, and cannot be generated. Profiling a template mechanically yields positions and types; it never says that a takeaway line belongs in placeholder 13. That map is hand-written per layout, and it silently breaks the moment a designer edits the template.
- **Overflow detection with no remediation.** All three detect it exactly, then forbid every mechanism that could fix it automatically. A detected overflow has exactly one resolution: you rewrite the sentence, per slide, per build. That is the dominant per-deck labour and it is precisely the work you said you did not want.
- **Reuse — the best-evidenced requirement — has the thinnest coverage.** Across seven decks, 56% of media assets appear in more than one deck; across four talks, 167 text slides collapse to 81 unique, with 30 byte-identical in two to four decks *(agent-reported)*. **You already run a slide library. It is implemented as copy-paste.** No design has an asset identity, a version, or any way to answer "this IEA projection was superseded — which decks still show the old one?" That last question is plausibly the most valuable thing software could do here, and none of the three can do it.

---

## What nobody thought of at all

- **Your speaker notes are the asset you already own and no design used them as input.** 60–70% of slides in every recent keynote carry notes, and sampling shows full narrated prose, not cues — roughly 250 paragraphs of your own argumentation, already tied to the slide that proves it *(agent-reported)*. That is exactly the "claim note" every design asked you to write from scratch.
- **Zotero: 29 489 items, 1 369 collections** *(agent-reported)* — your actual evidence base, already structured and machine-readable. All three designs proposed you hand-write a `Sources\` folder next to it, which would immediately diverge.
- **Alt text and accessibility appear nowhere** in five probes and three designs. Sampling `P2P.pptx`: 43 of 96 pictures have a description, and the ones that exist are PowerPoint's auto-generated text or a raw source URL left in the field. You present to Urgenda, Provincie Brabant and municipalities; the moment one publishes your deck, EU accessibility rules apply. Writing one-sentence image descriptions is also the cheapest thing a language model does well, and nobody proposed it.
- **Dutch and English.** Your speaker notes are Dutch prose; your deck titles are both. Giving the same talk in two languages is the single most obvious payoff of a data-driven pipeline, and it has to be decided *before* the note format is fixed, not after 200 notes exist.
- **Nobody owns the migration, and it is the real bottleneck.** Every design opens with "build the template (2–3 h)" and then assumes the source library "accrues by writing decks". It does not. Deck one generated from an empty library is strictly worse than what you do today, which is: copy `PowerSummit.pptx`, delete slides, paste from `Urgenda`.

---

## Does it pay for itself?

By file date: roughly eight keynote-shaped decks in 2025, two in 2026 through April. The most ambitious of the three designs names its own disqualifier as *"fewer than roughly one deck a month"* — and then does not notice that your data sits at or below that line.

The counter-evidence matters as much: file count is not talk count. The 37% identical-slide overlap and the same clip in four decks say you **re-present heavily**. If you give forty talks from eight files, then the frequent operation is not "build a deck from notes" — it is "adapt an existing talk for this audience", and every design is aimed at the wrong event.

Nobody timed the baseline either. The honest comparison is not "pipeline versus nothing", it is "pipeline versus copy-and-delete-slides", and copy-and-delete-slides is fast.

---

## What I would do

**Not build any of the three designs yet.** Build the one experiment that settles the most for the least:

> **Take `Zaptec Masterclass.pptx` — 68 slides, 42 speaker notes, April 2026, the most recent real talk. Extract it read-only into markdown notes. Then rebuild that same deck from those notes, and put the two side by side.**

It is the right experiment because it invents nothing and has a ground truth to compare against — building a *new* deck can only be judged on taste. It forces the decisive question into the open (where do your charts come from — do you have the numbers, or is it someone else's figure you screenshotted?), it produces the migration tooling as a by-product, and it fails cheaply. Measure three numbers while doing it: wall clock, how many fix rounds, and how it compares to copy-and-delete.

Two facts settle the architecture and are an hour of read-only work each: **how many talks did you give last year versus how many new files did you make**, and **how much do you hand-edit after the first render** (testable by diffing `Annelies.pptx` against `Urgenda` — same size, five months apart, eight shared slides).

**On the ecosystem question you asked:** Obsidian is fine and reversible — it is a folder of markdown and an editor, and nothing in the pipeline depends on it. Python plus your own PowerPoint is the right renderer, and pandoc is not, for a measured reason. But the ecosystem is not what is uncertain here. What is uncertain is whether the material the pipeline needs will ever be in the vault, and whether "generate a deck" is even the job — as against "retarget my talk into the host's template" and "tell me which decks still show the stale number", neither of which any design addressed and both of which the evidence supports better.

## What it would cost

| | AT (machine) | HT (yours) |
|---|---|---|
| The Zaptec rebuild experiment | ~half a day | ~1 h reviewing the result |
| Cheapest working pipeline (seven generic layouts, pandoc) | ~0 | ~90 min polishing each deck by hand |
| Middle: Python builder, your own template, real checks | 3–4 days | ~5 h spread over template and first decks |
| Full-fidelity version | 4–6 days, 800–1 500 lines you own forever | as above, plus template design |

Nothing here has been built. This note is research and a recommendation.
