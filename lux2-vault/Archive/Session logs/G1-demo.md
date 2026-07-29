# G1-demo — session log

## 2026-07-25 — G1 demo delta map complete
- Cloned Zenmo/Demo_Bedrijventerrein@UI_remake (82c901f, 1 commit ahead of main c474e39) into scratchpad.
- .alp: no new library refs; Settings contract −2 params (p_showKPISummary, p_selectedResultsUIRadioButton) +4 collections (3× resultsUISelectedChartTypes_* + c_selectedMapOverlayTypes ExcludeFromBuild=true); interface param contract +3 map_mapOverlay* / −2 b_inEnergyHub*; 6 functions changed, f_initializeScenarioInformation(+_Demo) new (J_InfoText v_infoText.scenario1..5); no Levels delta.
- db.script vs C:\dev\lux2\backend\merged baseline: 1 raw line (SET FILES CHECK), normalized byte-identical (11106=11106 lines). Zero real differences; nothing to adopt.
- Cache files confirmed GIS tile caches, irrelevant.
- Note written: lux2-vault/Plans/REMAKE_DELTA - demo.md
