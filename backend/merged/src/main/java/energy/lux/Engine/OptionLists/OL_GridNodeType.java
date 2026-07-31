package energy.lux.Engine.OptionLists;

import energy.lux.Engine.J_AssetFlowsAccumulatorMap;
import energy.lux.Engine.DataStructures.J_ValueMap;

/**
 * Generated from Zero_engine.alpx OptionList 'OL_GridNodeType'. Literal order preserved.
 */
public enum OL_GridNodeType {
    LVLV,
    MVLV,
    SUBMV,
    MVMV,
    HVMV,
    // INSERTED at index 5 by zero_engine@2c87d49 ("HVHV bij OL", Naud Loomans, 2026-07-10 — main's head,
    // direct to main, PR-less). This is a MID-INSERT, not an append: HT/MT/LT/LT5thgen shift 5/6/7/8 -> 6/7/8/9.
    // Ported verbatim so lux2 stays diff-clean against zero_engine, on four measurements that show the shift is
    // inert here (all re-measured on this tree — see the PR):
    //   1. `.ordinal()` on OL_GridNodeType: 0 occurrences in backend/.
    //   2. Persistence is by NAME: ZeroDatabase:170 enumOf(OL_GridNodeType.class, str(rs,"TYPE")) -> Enum.valueOf
    //      (ZeroDatabase:374); RapidRunSerializer and /geo emit p_nodeType.toString(); the frontend's
    //      NODE_TYPE_NL map is keyed on the name.
    //   3. No ordinal-indexed array is keyed on this enum (the only two values()-sized arrays in the backend,
    //      J_AssetFlowsAccumulatorMap and J_ValueMap, are keyed on OL_EnergyCarriers / OL_AssetFlowCategories).
    //   4. Neither demo database contains a shifted literal or HVHV: Bedrijventerrein has LVLV x3, MVLV x16,
    //      SUBMV x3, MVMV x15, HVMV x1; Woonwijk has MVLV x6, HVMV x1. HT/MT/LT/LT5thgen/HVHV: 0 rows in both.
    // BECAUSE of (4) the anchors CANNOT detect this change in either direction — green anchors are not proof
    // here, the four measurements are. HVHV stays worthless until a database actually carries an HV-to-HV node.
    HVHV,
    HT,
    MT,
    LT,
    LT5thgen
}
