# Analysis - deploying LUX2 on a Hetzner server

*Written 26 Jul 2026, answering Auke's question "what is needed to deploy this on one of our Hetzner Zenmo servers?". An answer, not a plan — nothing is deployed and nothing starts without a go. Repo facts measured on `c19d26f`; Hetzner-side facts are marked unknown where they cannot be seen from this machine.*

## What the app is, deployment-wise (facts from the repo)

- Two pieces: a **Java engine** (`CatalogServer` — plain JDK http server, port 8080, Java 25 in CI) and a **static web interface** (Vite/Svelte: `npm run build` → `frontend/dist`, plain files any web server can host; the build is green in 14.1 s).
- The interface finds the engine through **`VITE_ENGINE_API`**, baked in at build time (`frontend/src/lib/api.js` line 6; default `localhost:8080`).
- The engine's **CORS is deliberately wide open** (`Access-Control-Allow-Origin: *`, `CatalogServer.java:871` — its own comment says "localhost dev"). Fine on a laptop; on a public machine it must be closed, or avoided entirely by serving everything same-origin behind one proxy.
- Datasets ride in the repo (`backend\merged\data\...`). Measured on the dev machine: businesspark loads in ~10.6 s, a year run takes ~9.6 s — a small VM (2 vCPU / 4 GB) should carry it *(sizing is an estimate, unmeasured)*.
- **No container story yet**: the README's "Run containerized" section says `(todo)`; there is no Dockerfile in the repo.

## What a first internal deploy needs (the work)

1. **Engine as a service** — a Dockerfile (temurin-25 base, gradle build, run `CatalogServer`) or a systemd unit on a VM with JDK 25. Docker + compose is the recommended shape; it documents itself.
2. **Interface built and served** — `npm run build` with `VITE_ENGINE_API` pointing at the public engine URL; or better, one web server (Caddy or nginx) serving `dist/` **and** proxying `/api/*` to the engine, so everything is same-origin and the wide-open CORS can be shut.
3. **Reverse proxy + TLS** — Caddy (automatic certificates) or nginx + certbot, plus one DNS record (e.g. `lux2.zenmo.com`).
4. **A lock on the door — a compliance gate, not a nicety**: the architecture review (25 Jul) found the **woonwijk dataset holds address-level personal data**. A URL reachable by others therefore needs authentication *before it exists* — or the first deploy ships **businesspark only**. Minimum: basic-auth at the proxy; proper: whatever auth Zenmo already uses elsewhere.
5. **Supervision** — restart-on-boot (compose restart policy or systemd) and a health check; the engine's `/datasets` endpoint answers 200 in ~58 ms and is the natural probe.

## Unknowns (Erik most likely knows all of them)

- Which Hetzner server, what already runs on it, whether Docker / a reverse proxy / DNS conventions already exist there. **Zenmo runs lux-data-portal in production** (largely Erik's) — house conventions exist and should be copied, not reinvented.
- Who holds SSH access and who may create DNS records.
- For completeness: the engine contains no AnyLogic code (the port is AnyLogic-free), so no AnyLogic licence question is expected server-side.

## Cost if it happens (estimate, unverified)

- **AT ~2–4 h**: Dockerfile + compose + Caddy + basic-auth + a businesspark-only first deploy, assuming an ordinary VM with Docker.
- **HT ~15–30 min**: pick the server, provide access, say go. Aligning with Erik's conventions belongs in Monday's debrief anyway (it sits right next to his API territory, issue [#2](https://github.com/Zenmo/lux2/issues/2)).

One boundary worth restating: an internal team deploy stays in the free class (A-28), but the moment customers get the URL, the customer-facing permission gate returns.
