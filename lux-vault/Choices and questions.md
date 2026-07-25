# Choices and questions

Everything that needs a decision from Auke. Answers may go straight into this note (type after **Answer:**) or just in the chat; ticking the box, moving the card and logging I do. Send one line in the chat when you've filled something in and I'll pick it up.

## Open

- [ ] **B. What is v2 for?** Being answered by the strategy note (in the making, 25 Jul, from the `lux-refactor` docs study + the GitHub issues). Sign off the strategy note and this closes.
	- Answer: 
- [ ] **C. UI language.** The project language is English, but the frontend's visible strings and code comments are Dutch (`Bedrijventerrein`, `Woonwijk`, comments in `App.svelte`). Leave as is, translate, or make it properly multilingual? *Note: issue #14 asks for a port of the Dutch AnyLogic UI-remake, so the answer decides what the ported UI says on screen.*
	- Answer: 
- [ ] **E. What carries over from `lux-refactor`?** Being answered by the docs study (25 Jul); the strategy note will name what carries over and what stays archive. Sign off there and this closes.
	- Answer: 

## Answered

- [x] **A. Where does the vault live?** — **Answered 25 July: in the repo.** Explain to the team what it is and that it can be removed if they don't like it; Auke finds it a good way to keep track of Claude and structure the interaction, and Naud uses something similar with Claude projects. The vault is where everybody finds documentation (esp. Claude-produced markdown). Personal planning is demarcated in `Personal (Auke)\` — in git so it works on the laptop too, clearly marked as Auke-only, team-relevant items graduate to GitHub issues. Done: [[About this vault]] written for the team, personal area created, README section added, telling-Erik is on Auke's to-do.
- [x] **D. Division of labour / mandate.** — **Answered 25 July by Auke's mandate statement**: once a plan has cleared its review rounds, Claude has full mandate to execute it without per-step approval; Auke is only interrupted for genuinely meaningful decisions. Committing and merging are never such decisions — prompt commit + merge is a standing instruction (see [[Workflow]]). Work happens on branches with immediate merges, so parallel sessions see the way is clear.
