# Start here

*The cockpit: where do we stand right now? One screen, always current. Details live in the notes below.*

## The project

**LUX Energy Twin v2** (`C:\dev\lux2`) — an energy system simulation tool. Load a dataset (a business park or a residential neighbourhood), turn sliders for sun, wind, batteries, electric cars, and see what happens to the energy balance, the grid and the charts, on a map of the real area. Website: [lux.energy](https://lux.energy) · docs: [docs.lux.energy](https://docs.lux.energy).

A Java/Kotlin Gradle backend serves a JSON API; a Svelte 5 SPA is the screen. Full layout: [[Repo map]].

- **Plans**: [[Plans]] · **Decisions**: [[Choices and questions]] · **Work**: [[Task board]]

## Where we stand (25 July 2026)

- **The repo is young and clean.** Seven commits, all on 23 July 2026, all by Erik van Velzen. Backend (`:shared`, `:merged`, `:anylogicstub`) and frontend are both in place; the README documents how to start them.
- **This vault was just set up** (25 July) as the place where all documentation, plans and to-dos for this project live. Nothing else in the repo was touched except a `CLAUDE.md` loading hook and two lines in `.gitignore`. See [[Log]].
- **Nothing has been built or measured by me yet.** The backend and frontend have not been run on this machine in this session, so no claim is made that they work here — that is the first card on the [[Task board]].

## What's waiting on you

1. **[[Choices and questions]]** — five questions, of which A is the pressing one: does this vault live in the shared repo (where Erik sees it), or somewhere of its own?
2. **[[Workflow]]** — read the working agreement once and say whether it stands. It is the note that is loaded into every session, so it is worth ten minutes.

## Next

Once A is answered: verify the build actually starts here (backend on 8080, frontend on 5175, one screenshot of the running app), then write down what this v2 is *for* — the goal that decides everything after it — as the first note in [[Plans]].
