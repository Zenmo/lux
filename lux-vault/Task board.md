# Task board

*What still needs doing, what's in progress, what waits on Auke, what's done. Move a card and I process it at the start of the next turn.*

## To do

- **Verify the build on this machine** — start the backend (`.\gradlew.bat :merged:runCatalogServer`, port 8080) and the frontend (`npm run dev`, port 5175), open the app, one screenshot into `assets\`. Result to [[Log]]. Nothing about the build has been measured yet.
- **Write down what v2 is for** — the goal and the scope that decide everything after it. First note in [[Plans]].
- **Decide what `:shared` is for** — it is still the generated Kotlin-Multiplatform template (`Greeting.kt`), while the root `package.json` already wires its JS output into the frontend workspace. Either fill it with the real shared dataclasses or drop the bridge.
- **`Run containerized` in the README says `(todo)`** — decide whether that is on the list at all.

## In progress

*(empty)*

## Waiting on Auke

- **[[Choices and questions]] A–E** — A (does the vault live in this shared repo?) blocks nothing but is worth answering first, because it decides where everything below gets written.
- **Sign off on [[Workflow]]** — the working agreement loaded into every session. Read once, say yes or adjust.

## Done

- **Vault set up** (25 July) — `lux-vault\` with the fixed places, the `CLAUDE.md` loading hook, the Obsidian config and two `.gitignore` lines. See [[Log]] and [[Delivered]].
- **[[Repo map]] written** — the code tree measured and described: 243 Java files, 7 API endpoints, 16 Svelte components, and the two loose ends (`:shared` still a template, UI strings still Dutch).
