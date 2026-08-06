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
both really answer, and only then opens <http://localhost:5175/>. Press Ctrl-C in the start window to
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
winget install Microsoft.OpenJDK.25
```

Open a new terminal after installation.

Allow script execution if you have never run scripts before. Run as admin:

```
Set-ExecutionPolicy -ExecutionPolicy Unrestricted
```

### Start backend

Linux / Mac OS:

```bash
cd backend
./gradlew :LUX_Demo:runCatalogServer
```

Windows:

```bat
cd backend
.\gradlew.bat :LUX_Demo:runCatalogServer
```

### Start frontend

Keep the backend process running and open a new terminal:

```bash
cd demo/frontend
npm install --include=dev
npm run dev
```

Navigate to [http://localhost:5175/](http://localhost:5175/)

Run containerized
---

There is no container setup yet: `start-lux.bat` above is the supported way to run everything at
once, and a Docker/compose image is the remaining follow-up on issue #6.
