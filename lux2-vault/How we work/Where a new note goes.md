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

## Every note opens with a `# heading`, and that heading is its title

The first line of a note is `# Its title`. That heading is the only title the note has, and Obsidian's own "Show inline title" is off, so nothing else draws one.

The heading is inside the file, so it travels: it shows on GitHub, where the team reads the vault, and it shows in the text an AI session is handed. The inline title exists only inside Obsidian, and a note written to lean on it opens untitled everywhere else.

The heading and the filename may say different things. The filename is what links point at, so it stays short and stays put; the heading may carry a date, a status or a qualifier the filename has no room for. Where they can match, they match — but a filename cannot hold `#`, `/`, `\`, `:`, `?`, `*`, `<`, `>`, `"` or `|`, and Obsidian reads a `#` inside a link as a jump to a heading, so a title with one of those keeps the plain form in its name.

One exception: [[Auke's board]] is drawn by the Kanban plugin, which renders its own view and rewrites the file. It carries no `# heading`.

## A note cools by being MOVED, never renamed

When something is finished, **move the file to `Archive\` and leave its name exactly as it is.** Do not add "old", "done", "v1" or a date to the name.

The name is what every link, every log entry and every AI session's memory points at. Rename it and those pointers break silently; move it and they all keep working, because a link here is written by name only and never carries a folder. Renaming also destroys the one thing the archive is for: being able to look up the note a number was measured in, under the name it was measured under.

## The eight fixed names never change

These eight are referred to by name from everywhere — chat, logs, the working agreement, other notes, and the memory of every AI session. **Their names are fixed, whichever folder they sit in, and they may be moved but never renamed:**

[[Start here]] · [[Auke's board]] · [[Task board]] · [[Plans]] · [[Delivered]] · [[Log]] · [[Repo map]] · [[Decision archive]]

One extra rule on top, for one file only: **`Workflow.md` must also stay in the vault root.** Every AI session loads it from that exact path through the repo's `CLAUDE.md`, so moving it does not break a link — it stops the working agreement from reaching the session at all.
