# "This picture is outdated"

The results column, saying that its charts are older than the settings on the left.

## What it is for

Moving a slider changes the **model state**, not the **picture**. The charts on the right keep
drawing the last simulated year until _Jaar simuleren_ is pressed; only the map (View Live) follows
along. A user who does not know that reads those charts as if they belong to the new settings.

Issue #160 (PR #164/#166) built the half of this that sits at the **input**: the Calculate bar under
the header, and `unrunIds` in `App.svelte` — the set of edits the picture has not been through a
year run with, emptied only by a completed run. That set is the honest source, because `staged`
cannot answer the question: `onSliderCommit` sends a released slider to the engine and un-stages it
in the same breath, so `staged` is back to 0 the instant you let go while the charts still show the
old year.

This module is the other half, at the **output**:

|                          | says                                                              | sits                             |
| ------------------------ | ----------------------------------------------------------------- | -------------------------------- |
| the Calculate bar (#160) | about the **input**: "there is something to simulate"             | top of the screen, at the button |
| this module (#213)       | about the **picture**: "what you are reading is from before that" | on the charts themselves         |

Both read the same `unrun`, so they can never disagree about how much is outstanding.

## The design

Issue #140 asked for the statement to be **subtle but clear, and to block nothing**. PR #167 built
five candidates side by side; issue #213 picked two of them and put one behind the other:

- **at rest — PR #167's veil.** The result card is desaturated and slightly dimmed, with one pill
  over it naming the problem and how many edits are behind it. Desaturating rather than only dimming
  is the point: the series colours are what a reader recognises a fresh chart by.
- **under the pointer, or with the keyboard anywhere inside — PR #167's badge.** The picture comes
  back completely sharp and the quieter signal takes over: an amber border on the card, and a
  _Verouderd_ / _Outdated_ label on its top edge. **Centred**, where PR #167 had it right-aligned;
  that was the change #213 asked for. The pill goes at the same moment — by then it has been read,
  and it would only stand in front of the chart it is talking about.

The old charts stay fully readable, clickable, zoomable and pannable throughout. Nothing is covered,
disabled or taken away, and both overlays are `pointer-events: none`, so neither can swallow a click.

`:focus-within` is not a nicety: someone stepping through the chart buttons with the keyboard has no
pointer to lift the veil with.

## The files

| file                    | what it is                                                                                                        |
| ----------------------- | ----------------------------------------------------------------------------------------------------------------- |
| `StaleChrome.svelte`    | the module: reads `unrun`, decides whether there is anything to say, and is the only thing `ResultsPanel` touches |
| `StaleVeilBadge.svelte` | the face: the veil, the pill and the badge, and the CSS that reaches `.rc-result`                                 |

The split is the one `components/calcbar/` already uses: the module resolves the state, the face
turns it into pixels and decides nothing. The face hangs its rules off
`.stale-host[data-stale='yes']`, which is why `ResultsPanel` needs no styling of its own — it wraps
its `.rc-result` and passes `unrun` and `busy`, nothing else.

The screen-reader message lives once in `StaleChrome` rather than in the face, because colour and
sharpness are nothing to a screen reader.

Why this sits under `components/output/` and not next to `calcbar/`: the Calculate bar was cut loose
from the results column and now floats free, while this decorates that column — its CSS aims at
`.rc-result`. It belongs with what it dresses.

## Seeing it

The engine has to be running (`.\start-lux.ps1`); without it the app falls back to the static
snapshot, where nothing can go stale. Then **move a slider and let go without simulating**: the
column dims and desaturates. Move the pointer over it, or tab into it, and it goes sharp with the
badge on the edge. Press _Jaar simuleren_ and both are gone the moment the run completes — only a
completed run clears `unrunIds`.
