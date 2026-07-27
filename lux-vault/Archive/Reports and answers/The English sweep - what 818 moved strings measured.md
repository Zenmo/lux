# The English sweep — what 818 moved strings measured

**Closed, 27 July 2026.** The sweep that put every remaining Dutch interface text into the bilingual table, with the numbers it was signed off on.
The word lists themselves are [[Worksheet - UI terms NL-EN]] and [[Translations - all NL-EN pairs (best guess)]]; changing a word is [[How to change a word in the interface]].

## What is NOT in this table

Three kinds of Dutch survive on an English screen, and none of them is a missing row:

1. **Five texts the engine sends.** The sliders and scenarios arrive from the backend catalogue with Dutch
   names — measured on the running app: *Buurtbatterij*, *Bedrijven*, *Bedrijven met PV op dak*,
   *Besparing elektriciteitsverbruik*, *Curtailment opwek*. The frontend prints what it is handed; giving them
   an English name means the engine has to serve one. **Written engine request**, not a frontend gap.
2. **One line that is bilingual on purpose**: the language switch's own tooltip,
   *"Toon van elke tekst de rijnaam / show each text as its row name"* — it has to read in both languages,
   because it is the control you reach for when you are lost.
3. **Numbers keep their Dutch formatting** (1.234,5 rather than 1,234.5). That is a number-locale question, not
   a word question, and it was left alone on purpose — say the word and it becomes its own unit.

## The measurement

- Strings moved into the table by this sweep: **818**. Of those, **639** are read by files that already
  existed, **132** by files built tonight (the heatmap, the CAPEX dialog, the scenario slots, the sun clock),
  and **47** are read through a computed key.
- Dutch left visible with the switch on **EN**, counted by walking nine stops on the running app at
  localhost:5175 (main screen · layers popover · Grid load · Grid load ▸ Heatmap · Financial · Sustainability ·
  E-hub · scenario slots · welcome splash): **1 frontend string** — the bilingual tooltip above — plus the
  **5** engine-served names. 0 page exceptions on all nine stops.
- The Dutch column did not move: all 261 texts from PR #42 hash byte-for-byte to what they hashed before —
  0 changed, 0 removed, 818 added. One deliberate exception, below.
- Gates: `svelte-check` 179 files, **0 errors, 0 warnings**; `vite build` green; the hardening checks of
  PR #50 (both mirrors regenerate with no diff, frozen Dutch, key parity, worksheet import) all pass.

### The one Dutch character this sweep changed

The CO₂ chart's month strip spelled March **"Mar"** — a typo the AnyLogic remake carried (`c_monthsOfTheYear`,
with a code comment admitting it). All three month strips now read the same twelve rows, which spell it
**"Mrt"**. If you want the typo back, say so and it comes back.
