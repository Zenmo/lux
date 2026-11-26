package energy.lux.engine.dataclasses;

/**
 * The summed electric power, in GW, of each kind of flex asset in the whole country. The ISIE aggregator uses these
 * while it has no J_MarketFeedbackWeights: the fleet it plans then stands for the national fleet, so the whole fleet at
 * full power moves the price as much as these national powers would.
 *
 * The constants are the four stock families of ISIE/Pockets_to_archetypes for 2050, from the ETM scenario Koersvaste
 * Middenweg and its variants. That data counts assets, not power, apart from home batteries (4.42 kW each). The counts
 * are multiplied by the power per asset of the ISIE scenario 10 ESDL, about 50 houses of one neighbourhood, so these
 * are rough:
 * - a full heat pump draws 2.98 kW and a hybrid 1.66 kW (thermal power divided by 3.0, as the loader does);
 *   electric boilers are left out
 * - every one of the 8.53 million EVs has an 11 kW charger
 *
 * @param heatPumps_GW full and hybrid heat pumps, as the aggregator plans both
 * @param evs_GW       charging of every EV, with or without V2G
 * @param v2gEVs_GW    the EVs that take part in V2G, for what V2G adds to their charging
 * @param batteries_GW home and neighbourhood batteries
 */
public record J_NationalFlexPowers(
        double heatPumps_GW,
        double evs_GW,
        double v2gEVs_GW,
        double batteries_GW
) {
    // 4.84 million full and 2.13 million hybrid heat pumps, 14.3% V2G, 1.90 million batteries.
    public static final J_NationalFlexPowers KOERSVASTE_MIDDENWEG_2050 = new J_NationalFlexPowers(18.0, 93.8, 13.4, 8.4);
    // Koersvaste Middenweg with 7.9% V2G and 0.95 million batteries.
    public static final J_NationalFlexPowers MINDER_FLEX_2050 = new J_NationalFlexPowers(18.0, 93.8, 7.4, 4.2);
    // Koersvaste Middenweg with 30.1% V2G and 3.36 million batteries.
    public static final J_NationalFlexPowers MEER_FLEX_2050 = new J_NationalFlexPowers(18.0, 93.8, 28.2, 14.9);
    // Meer flex with 2.43 million full and 4.83 million hybrid heat pumps.
    public static final J_NationalFlexPowers MEER_FLEX_MINDER_ELEKTRIFICATIE_2050 =
            new J_NationalFlexPowers(15.3, 93.8, 28.2, 14.9);

    public J_NationalFlexPowers {
        assertValidPower("heat pumps", heatPumps_GW);
        assertValidPower("EVs", evs_GW);
        assertValidPower("V2G EVs", v2gEVs_GW);
        assertValidPower("batteries", batteries_GW);
    }

    private static void assertValidPower(String kind, double power_GW) {
        if (!Double.isFinite(power_GW) || power_GW < 0) {
            throw new IllegalArgumentException(
                    "The national power of " + kind + " must be a finite number of at least 0 GW, got " + power_GW
            );
        }
    }
}
