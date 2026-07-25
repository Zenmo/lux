# Choices and questions

Everything that needs a decision from Auke. Answers may go straight into this note (type after **Answer:**) or just in the chat; ticking the box, moving the card and logging I do. Send one line in the chat when you've filled something in and I'll pick it up.

## Open

- [ ] **A. Where does the vault live?** It now sits in the shared repo as `lux-vault\`, which means Erik sees it (and the `CLAUDE.md` hook) on his next pull. Alternatives: keep it on disk but git-ignored, or give it its own repo. *Recommendation: keep it in the repo — the whole point is that plans and code move together — but say so to Erik rather than let him find it.*
	- Answer: 
- [ ] **B. What is v2 for?** What does this rebuild have to do that `C:\dev\lux-refactor` didn't? Everything downstream (scope, plans, what counts as done) hangs off this one answer.
	- Answer: 
- [ ] **C. UI language.** The project language is English, but the frontend's visible strings and code comments are Dutch (`Bedrijventerrein`, `Woonwijk`, comments in `App.svelte`). Leave as is, translate, or make it properly multilingual?
	- Answer: 
- [ ] **D. Division of labour with Erik.** All seven commits so far are his. Which parts may I change autonomously, which are review-only, and do I work on `main` or on branches? *In `lux-refactor` the rule was: new repos = wide autonomy, engine = review-based.*
	- Answer: 
- [ ] **E. What carries over from `lux-refactor`?** That repo holds a constitution, a `docs\` tree, a golden master and a parity harness. Reuse, migrate, or leave it as an archive to consult? *For now I carried over exactly two rules into [[Workflow]]: commit discipline and the AT/HT/lead-time notation.*
	- Answer: 

## Answered

*(nothing yet)*
