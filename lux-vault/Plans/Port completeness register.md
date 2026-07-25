# Port completeness register

*Status: stub — produced Sunday during the marathon (Q1 deliverable). Index: [[Plans]] · Plan: [[Marathon 25-26 July and week plan]]*

The thorough list Auke asked for in round 1: everything still missing before the port counts as complete — the acknowledgement that identical calculations were only step one.

**First measured entry (K1 research, 25 Jul):** lux2's `SliderCatalog` carries **29 slider rows vs lux-refactor's 38** — nine sliders unported: company heat-pump / hybrid / gas-burner / e-boiler / district-heating / custom-heating, `company_spread_charging`, household HT + LT district heating. Evidence in [[Kotlin middleware - Track K research]] §9.

Will be synthesized from the measured gaps in the lux-refactor docs study, each line marked **done / partial / missing** with evidence: the ~37 unported loader functions in 7 subsystems, the 6 blocked engine modules (tariffs, taxes, CAPEX/OPEX, CO2 factors, EnergyCoop), 162 of 213 UI controls, missing goldens (3 BP-future scenarios), sessions/auth/deploy, the Excel ingest path (0 lines), project modularity (~50 scenario literals in 17 files), and whatever the marathon itself surfaces. Doubles as the backbone for the 14-issue disposition table and the week-after backlog.
