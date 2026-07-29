# What must never be claimed about this port

*Six sentences that may not be said about LUX2 — in a summary, a demo, a PR body or a chat reply — and what is true instead. Verbatim from [[Monday debrief — input for Fable]] §9, whose section numbers the list refers to.*

- **Not "the port is finished."** See [[Port completeness register]].
- **Not "parity with AnyLogic."** The anchors make us **self-consistent**, not AnyLogic-equal. The seed fix removed build-order dependence; it did not establish AnyLogic equality, which still needs a pinned-randomness manifest.
- **Not "the RNG problem is solved."** The build-order half is, measured (§5b). The remaining live exposure — two datasets sharing one static stream — is dossier (i) and has never been measured. The vault's *own* previous claim about slider-added hobs turned out not to hold; the dossier, the code comment and [[Log]] are all corrected.
- **Not human-time equivalents for AI work.** No "this would have taken a team months".
- **Not "213 controls ported."** See §6.2.
- **Nothing that contradicts a merged PR.** That is the acceptance criterion for the whole package: if a sentence in the summary and a PR body disagree, the PR wins and the sentence goes.
