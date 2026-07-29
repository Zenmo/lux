# G1-results — session log

## 2026-07-25 — delta map produced

- Cloned `Zenmo/zero_results_UI` `main_UI-remake` (shallow) into scratchpad; fetched `main` for exact diff base. Confirmed via GitHub API: 34 ahead / 0 behind; git diff: 64 files, +27 353/−7 423.
- Note: the `C:\dev\lux-refactor\zero_results_UI-main` local baseline is STALE vs origin/main (raw dir-diff shows ~100 differing files vs git's 64) — all conclusions in the delta note use origin/main `32367a7` as base, not the local folder.
- Wrote [[REMAKE_DELTA - results]]: UI_Results header-button chart-selection mechanism (3 modes × ≤6 CustomButton slots, maps replace radio groups), Netbelasting + Profielen 288-tile heatmaps (new J_RapidRunData needs: `am_assetFlowsAccumulators_kW` full `getTimeSeries_kW()`, `connectionMetaData.getContractedDeliveryCapacity_kW()`), restyle-only status of the other 14 agents, 4 cross-repo API breaks, 6-entry defect ledger (KPISUMMARY fallthrough+unreachable, May-row typo, non-compiling dead Profielen trafo pair, traceln spam, dangling `v_selectedChartText`).
- Blocked-module exposure: Economic mode = tariffs/taxes/CAPEX-OPEX, Sustainability = CO2 factors; both gracefully absent if their settings lists stay empty. Heatmaps need no blocked module.
- No `f_initialize*Pages` in this repo — chart order truth = settings-list ADD-ORDER (documented in note §1c).
