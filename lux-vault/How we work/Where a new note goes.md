# Where a new note goes

*Five questions, in this order. The first "yes" is the answer — that is the whole rule.*

| # | Ask | If yes, the note goes to |
|---|---|---|
| 1 | Is it Auke's own — his planning, his voice, binding nobody? | `Personal (Auke)\` |
| 2 | Is it about the app or the repository, for someone who writes code? | `About the code\` |
| 3 | Is it being worked on, or waiting for an answer? | `Working now\` |
| 4 | Does it orient a person or an AI session on how we run this project? | `How we work\` |
| 5 | Is it finished — nothing left to do, nobody waiting on it? | `Archive\` |

The order matters. A plan that is running is *working now*, even though it is also about the code. A rule that is still being argued about is *working now*, even though it is also about how we work. Ask the questions top to bottom and stop at the first yes.

Three notes stay in the vault root and are not sorted: [[Start here]], [[Workflow]] and [[About this vault]].

## A note cools by being MOVED, never renamed

When something is finished, **move the file to `Archive\` and leave its name exactly as it is.** Do not add "old", "done", "v1" or a date to the name.

The name is what every link, every log entry and every AI session's memory points at. Rename it and those pointers break silently; move it and they all keep working, because a link here is written by name only and never carries a folder. Renaming also destroys the one thing the archive is for: being able to look up the note a number was measured in, under the name it was measured under.

## The eight fixed names never change

These eight are referred to by name from everywhere — chat, logs, the working agreement, other notes, and the memory of every AI session. **Their names are fixed, whichever folder they sit in, and they may be moved but never renamed:**

[[Start here]] · [[Auke's board]] · [[Task board]] · [[Plans]] · [[Delivered]] · [[Log]] · [[Repo map]] · [[Decision archive]]

One extra rule on top, for one file only: **`Workflow.md` must also stay in the vault root.** Every AI session loads it from that exact path through the repo's `CLAUDE.md`, so moving it does not break a link — it stops the working agreement from reaching the session at all.
