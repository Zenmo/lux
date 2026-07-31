package energy.lux.Engine.OptionLists;

/**
 * OL_UserNBHAccessType — the user's neighbourhood-access level (from the AnyLogic User agent).
 * PHASE2B: ported for the demand loader. The RemainingTotals manager only allows project-level company
 * energy totals to take effect when access is {@link #FULL} (all NBH loaded), else the distribution would be
 * skewed. BUSINESSPARK "Huidige situatie" uses FULL (LUX_Demo_Bedrijventerrein.alp p_userNBHAccessType default).
 */
public enum OL_UserNBHAccessType {
    FULL,
    SPECIFIED
}
