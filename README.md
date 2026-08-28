LUX Energy Twin v2
===

Energy system simulation tool.

Website: [lux.energy](https://lux.energy)

Documentation: [docs.lux.energy](https://docs.lux.energy)

Project structure
---

- [demo](./demo): Demo project of a business park and a residential neighborhood.
    - [backend](./demo/backend): Project-specific data and backend bootstrap code. (TODO)
    - [frontend](./demo/frontend): Project-specific frontend components, data and bootstrap code.
- [frontend](./frontend): Frontend components shared by all simulation models. This is a Svelte NPM library.
- [backend](./backend): Gradle project.
    - [anylogicstub](./backend/anylogicstub): Cleanroom implementation of some AnyLogic functionality. This is a holdover of LUX v1.
    - [Engine](./backend/Engine): core of the simulation which does the calculations.
    - [Loader](./backend/Loader): logic to load different data sources into the simulation model.
    - [UIService](./backend/UIService): API server which exposes functionality via HTTP
    - [shared](./backend/shared): Kotlin dataclasses to share between the Java backend and JavaScript frontend.
    - [LUX_Demo](./backend/LUX_Demo): Data and bootstrap code specific to the Neighborhood and Business park model.
- [lux-vault](./lux-vault): Documentation vault (plain markdown, best viewed in [Obsidian](https://obsidian.md)). Home for plans, logs and AI-produced docs — see [About this vault](./lux-vault/About%20this%20vault.md) for what it is and why. Can be relocated or removed if the team prefers; nothing in the codebase depends on it.

Run locally
---

### One command (Windows)

Double-click [`start-lux.bat`](./start-lux.bat) in the repository root, or run it from a terminal:

```bat
start-lux.bat
```

It checks the prerequisites below, compiles the backend — always, and it stops on a compile error
instead of running an older build — starts backend and frontend each in its own window, waits until
both really answer, and only then opens <http://localhost:5201/>. Press Ctrl-C in the start window to
stop both again. Expect roughly a minute before the browser opens; most of that is the engine loading
the demo data set, and the first run also installs the frontend packages.

Options: `-NoBrowser`; `-BackendPort 8090` / `-FrontendPort 5190` (or the `LUX_BACKEND_PORT` and
`LUX_FRONTEND_PORT` environment variables) if those ports are taken; `-Stop` to stop servers left
running from an earlier start; `-TimeoutSeconds 600` on a slow first run. On Linux and macOS, use the
manual steps below.

The manual instructions that follow are the same thing by hand, and stay the reference for anyone who
wants the two halves separately.

### Prerequisites

- Java 17 or higher
    - This is just to run Gradle. Gradle will download the required OpenJDK versions.
- Node.js and NPM

#### Windows Instructions

You can install the prequisites on Windows using winget:

```
winget install Node.js
winget install Microsoft.OpenJDK.26
```

Open a new terminal after installation.

Allow script execution if you have never run scripts before. Run as admin:

```
Set-ExecutionPolicy -ExecutionPolicy Unrestricted
```

### Start backend

Linux / Mac OS:

```bash
cd demo/backend
./gradlew :runCatalogServer
```

Windows:

```bat
cd demo\backend
.\gradlew.bat :runCatalogServer
```

### Start frontend

Keep the backend process running and open a new terminal:

```bash
npm install --include=dev
npm run dev
```

Navigate to [http://localhost:5201/](http://localhost:5201/)

Comparing the three GridNode pop-up designs (issue #151)
---

Clicking a grid node on the map opens a pop-up listing what hangs **directly** under it: the netlussen
(MS-rings, node type `SUBMV`) in their own group, then the transformers and stations, then the grid
connections. This branch carries **three designs of that pop-up** so they can be compared in a running
app rather than in screenshots:

| Design | What it tries | URL |
| --- | --- | --- |
| **A — Lijst** | The building address-picker's own shape, applied to a node. Familiar, smallest. | <http://localhost:5201/> |
| **B — Belastingkaarten** | A load bar per child, collapsible groups, a search box on long lists. | <http://localhost:5202/> |
| **C — Schema** | One hop of the grid drawn instead of listed; connections as chips. | <http://localhost:5203/> |

Start the engine as described above, then all three dev servers at once:

```bash
npm run dev:variants
```

Ctrl-C stops all three. `node tools/dev-variants.mjs a c` starts a subset. Every URL also accepts
`?nodepicker=a|b|c`, and the strip under the pop-up switches design in place — so one port is enough
when comparing two designs on the same click.

### Lifting the winning design into its own branch

The three designs, the switch, the query parameter, the `.env.variant-*` files and the dev runner all
belong to this comparison branch. One command removes everything but the chosen design:

```bash
node tools/pick-node-picker-variant.mjs b
```

What is left is one component at the same path with the same props, so `App.svelte` is untouched and
the diff against `main` is just the feature. The full flow:

```bash
git switch -c FrontendUIfixes_151_variantB FrontendUIfixes_151_gridnode_downstream_list
```

Then run the pick command above, `node tools/i18n/generate-i18n-docs.mjs`, `npm run check`, delete
this README section, and commit. The pick command also prunes the label rows and the frozen-Dutch
manifest, so there is no `freeze-nl.mjs --write` step. Add `--dry-run` to see the file list without
touching anything.

Run containerized
---

There is no container setup yet: `start-lux.bat` above is the supported way to run everything at
once, and a Docker/compose image is the remaining follow-up on issue #6.
