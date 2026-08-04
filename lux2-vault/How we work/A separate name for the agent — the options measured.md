# A separate name for the agent — the options measured

*Measured 2 August 2026. The team asked to be able to see when a change or a comment came from Auke and when it came from the machine. Card **A-59** on [[Auke's board]] tracks the decision.*

## Where it stands today

`C:\Users\auke\.gitconfig` holds one identity, `Auke Hoekstra <auke@aukehoekstra.nl>`, and nothing overrides it anywhere. So:

- **All 579 saved points on this branch name Auke as both the writer and the one who saved them.** There is no marker of any kind.
- **Both long comments under issue #14 — 2,717 and 8,609 characters — are machine-written and signed AukeHoekstra**, with no footer, no signature, nothing.
- Twelve of the twenty pull requests in the repository are under Auke's name and were all machine-produced.
- Nothing in `.github/` or `tools/` branches on who wrote a commit, and there is no `CODEOWNERS` file, so changing the writer's name breaks no check.

## The marker that already half exists

46 of the last 50 saved points carry a line `Co-Authored-By: Claude Opus 5 <noreply@anthropic.com>`. Three non-merge points missed it, a rate of about 6%, because it is an instruction the model follows rather than a mechanism.

That address resolves to a real GitHub account: `gh api users/claude` returns login `claude`, id 81847, company `@anthropics`. GitHub's own data shows both authors on the commit. So on branch pages there is already a second linked face.

**It survives into `main` at 0%.** The single flattened point `ff328df` carries no such line, because Erik hand-wrote the message when he folded the work in. `gh api repos/Zenmo/lux2/contributors` returns only `Erikvv | 9` and `AukeHoekstra | 1`. On `main`, the agent does not exist.

The repository's own setting `squash_merge_commit_message` is `COMMIT_MESSAGES`, which would have kept the lines. The erasure was a human edit at fold-in time, not a setting.

## The options, costed

### A · Change only the writer, keep Auke as the one who saves

`git log` reads *Author: Claude (LUX agent), Commit: Auke Hoekstra*. `git blame`, which shows the **writer** per line, flips to the agent. `git shortlog` splits the two cleanly. GitHub's commit header reads "Claude authored and AukeHoekstra committed" — Auke's sign-off stays visibly on every one.

**The mechanism, and it is the recommendation:** four lines in `C:\dev\lux2\.claude\settings.json`.

```json
"env": {
  "GIT_AUTHOR_NAME": "Claude (LUX agent)",
  "GIT_AUTHOR_EMAIL": "noreply@anthropic.com"
}
```

Documented behaviour is that these reach every process the session starts, and git is such a process. **Only Auke can make this edit** — that file forbids the agent to write to it. Verify with one commit: `git log -1 --format='%an <%ae> | %cn <%ce>'`.

Its best property: it scopes by **session**, not by folder. Auke committing from a terminal in the same folder stays Auke. A repository-local `git config user.name` cannot do that, because the folder is shared.

*Unverified: that the `env` block reaches the git process in this build. It is the documented contract; the test is one commit.*

For the address, a Zenmo-controlled one shows a grey face and no link; `noreply@anthropic.com` gives a real linked account today but is Anthropic's, not Zenmo's.

### B · The trailer alone

Already in place, 94% covered, 0% survival into `main`. Costs nothing to leave in, cannot be the answer on its own. Do **not** try to harden it with the `attribution` setting — seven open reports upstream say it is not applied reliably.

### C · A real GitHub machine account

**Costs nothing in money.** The Zenmo organisation is on the free plan with unlimited collaborators on private repositories. Roughly half an hour of Auke's hands: create the account, invite it to `lux2` as an outside collaborator, generate a token, and set that token per session.

It is the only option that fixes **both** halves — the saved points *and* the conversation on GitHub, each with its own face and its own clickable profile. It also makes a machine-made pull request into something a human genuinely has to approve.

Two real costs: the token is a long-lived secret that must live in `.claude/settings.local.json`, which is untracked and does not yet exist; and pushing collides with the Windows credential store, so it needs the token in the environment rather than the cached credential.

### D · A GitHub App, rendering as `lux-agent[bot]`

The clearest possible signal, and GitHub leaves `[bot]` accounts out of the contributor statistics. But its access tokens expire after one hour, and sessions here routinely run longer, and it needs organisation-owner rights plus a private key. Revisit only if Zenmo wants one agent identity across several repositories.

### E · Convention only

- A commit-message prefix dies at fold-in like everything else in a message.
- **A branch-name prefix `claude/*` is the only marker measured to survive**, because it is not part of any saved point.
- **A one-line signature under every machine-written issue or pull-request comment** is the only cheap fix for the fact that all 8,609 characters under issue #14 read as Auke.

## Recommendation

A + E, about ten minutes, nothing in money. C if the team wants it airtight. Skip D.

**Two sequencing points.** Decide before the branch is folded into `main`, or the flattening erases it a second time. And adopt the comment signature before the outstanding issue answers are written, not after.

## Two loose ends found alongside

- **`core.hooksPath` is unset** in every scope, so `.githooks\pre-push` (which refuses a push straight to `main`) and `.githooks\post-commit` (which warns about files left behind) **have never run on this machine**, contrary to what [[Workflow]] states.
- **`.githooks/pre-push` is not on `main` at all**, so a fresh copy of the project has no push guard even after that is fixed.

---

*Related: [[Auke's board]] card A-59 · [[How to Git]] · [[State of play — everything open on LUX2]] · [[Index - how we work]]*
