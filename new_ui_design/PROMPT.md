We are bringing a finished UI/UX design into the lux2 frontend.
The design can be found in the folder: 'new_ui_design'.

//CHECKEN MET LUC
Start by reading `new_ui_design/BRIEF.md` end to end. It has the file map, what transfers
literally, the seven traps that do not transfer, what the new API skeleton actually provides today,
the acceptance criteria with measured numbers, and five decisions to put to me.


Then run the design and look at it before planning anything:
    new_ui_design/start.bat
It serves on http://localhost:5184/?v=v22&solo=1 and is fully self-contained.


Main task:
Rebuild the right-hand results column (frontend/src/lib/components/ResultsPanel.svelte and its neighbours) to match
the new design. Its fine to use the old api if the endpoints you need do not exist in the new api yet. If they do not exist at all then you are allowed to make a new endpoint for the new api.


House rules for this task: colours are tokens only, never hex outside currentColor in
SVG; no user-visible string outside frontend/src/lib/i18n/labels.ts, and the Dutch
column is frozen for rows marked "remake"; screens are registry-driven, never hardcoded
markup. Report what you MEASURED, not what you assume — and note that the preview
browser here does not composite frames, so screenshots fail and you must verify by
driving the DOM. BRIEF.md §9 has the details. You can never touch the backend, other than adding endpoints. The Engine may not be adjusted. You can never use git.


Finally, if you almost run out of tokens and context: 
Make a state-transfer prompt so another AI can pick up right where you left off.