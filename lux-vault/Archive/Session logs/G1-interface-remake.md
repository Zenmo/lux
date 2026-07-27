# Session log — G1 delta-mapper, zero_Interface-Loader (main_UI-remake)

## 2026-07-25
- Cloned `Zenmo/zero_Interface-Loader@main_UI-remake` (shallow) into scratchpad; baseline = `C:\dev\lux-refactor\zero_Interface-Loader-main\...\_alp`.
- Raw diffs are ~2x inflated by CRLF; all reported numbers CR-stripped.
- Extracted shape inventories (XML parse, Group-recursive), per-function body hashes (ALCODESTART blocks), variable name sets, page add-orders, ModelResources/icon deltas, Classes deltas.
- Wrote `Plans/REMAKE_DELTA - interface.md`: per-agent LEVELS/CODE/VARIABLES deltas, tabArea inventory (base class + 2 guide lines, first Levels file ever), J_InfoText (+scenario1..6, −Serializable), Settings (−showKPISummary, +resultsUISelectedChartTypes_Sustainability), icon table (34 PNGs, 7 unregistered), loader-side AVGC bounds params.
- Key findings: OL_UIMode state machine replaces boolean map-click routing; CustomButton + 4 enums imported from digital_twin_results (results-UI remake) — hard cross-repo dependency; f_initializeResultsUI 2→4 args; custom-GC creation feature in tabElectricity (18 new functions, 10 new controls); kWh→MWh unit rename trap; tabHeating/UI_Battery/UI_Hydrogen behavior-unchanged.
- Status: COMPLETE. Note committed.
