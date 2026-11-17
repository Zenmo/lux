package energy.lux.engine.dataclasses;

/**
 * How many assets of each kind in the country one asset of the simulated neighbourhood stands for: the national count
 * of a kind divided by the count of that kind in the neighbourhood, both counting only the assets an aggregator plans.
 * The price responds to the national demand, so the aggregator multiplies the flex it plans here by these weights to
 * find how far its plans move the price.
 *
 * Several neighbourhoods, each an archetype, together stand for the country. Their weights come from a national
 * scenario divided over those archetypes; the neighbourhood itself cannot know them.
 *
 * Neighbourhood batteries count as home batteries: the aggregator plans both the same way.
 *
 * @param heatPump       per full heat pump
 * @param hybridHeatPump per hybrid heat pump
 * @param ev             per EV, for the charging every EV needs, with or without V2G
 * @param v2gEV          per EV that takes part in V2G, for what V2G adds to that
 * @param battery        per battery
 */
public record J_MarketFeedbackWeights(
        double heatPump,
        double hybridHeatPump,
        double ev,
        double v2gEV,
        double battery
) {
    public J_MarketFeedbackWeights {
        assertValidWeight("heat pump", heatPump);
        assertValidWeight("hybrid heat pump", hybridHeatPump);
        assertValidWeight("EV", ev);
        assertValidWeight("V2G EV", v2gEV);
        assertValidWeight("battery", battery);
    }

    private static void assertValidWeight(String kind, double weight) {
        if (!Double.isFinite(weight) || weight < 0) {
            throw new IllegalArgumentException(
                    "The market feedback weight of a " + kind + " must be a finite number of at least 0, got " + weight
            );
        }
    }
}
