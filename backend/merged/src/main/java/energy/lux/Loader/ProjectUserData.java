package energy.lux.Loader;

import energy.lux.Engine.OptionLists.OL_UserNBHAccessType;

/**
 * PHASE 2 Stage B: the loader-side {@code Project_data} and {@code User} value objects, synthesized headless
 * from the AnyLogic Simulation experiment / Main-agent parameters (they are agent params in AnyLogic, supplied
 * to {@code f_startUpLoader_default} — not read from the DB). Only the fields the demand loader actually reads
 * are modelled. For BUSINESSPARK "Huidige situatie" the concrete values come from
 * {@code LUX_Demo_Bedrijventerrein.alp}:
 * <ul>
 *   <li>{@code total_electricity_consumption_companies_kWh_p_yr} default = <b>10 000 000.0</b> (alp:1877) —
 *       the project total distributed over the anonymous companies by floor area (see
 *       {@link J_RemainingTotalsManager}). This is THE value that gates the entire company electricity load.</li>
 *   <li>{@code p_userNBHAccessType} default = <b>FULL</b> (alp:2424) — required for the project total to take
 *       effect in {@code initializeModelTotals} (else companies get zero demand).</li>
 *   <li>{@code total_gas_consumption_companies_m3_p_yr} default = <b>1 000 000.0</b> (alp:1942-1944; the
 *       Simulation param entry alp:3501-3503 has no override → inherits the agent DefaultValue) — distributed
 *       over the anonymous companies by floor area and converted to company HEAT demand (gas burner).</li>
 *   <li>the vehicle company totals have no {@code DefaultValue} in the .alp → {@code null} (they only
 *       feed the petroleum-vehicle blocks, which are short-circuited for the electricity+heat run).</li>
 * </ul>
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
final class ProjectUserData {
    private ProjectUserData() {}
}

/** Subset of Class.User.java read by the loader (only the NBH access level matters here). */
record User(OL_UserNBHAccessType NBHAccessType) {
    static User businesspark() { return new User(OL_UserNBHAccessType.FULL); }

    /** Demo_Woonwijk: p_userNBHAccessType default = FULL (LUX_Demo_Woonwijk.alp:2652). */
    static User woonwijk() { return new User(OL_UserNBHAccessType.FULL); }
}
