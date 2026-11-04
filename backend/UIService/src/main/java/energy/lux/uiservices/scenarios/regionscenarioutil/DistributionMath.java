package energy.lux.uiservices.scenarios.regionscenarioutil;

import static com.anylogic.engine.UtilitiesCollection.sum;

import energy.lux.engine.gridconnections.GCNeighborhood;

//New JavaClass to add to the .alp, same folder as ScenarioProducer.
//
//PMIEK and SA-Stedin both turn a municipality- or region-level ETM capacity number (MW) into
//a per-neighborhood one (kW) with the same "this neighborhood's share of the group's total
//potential" math -- PMIEK against mun.getNeighborhoods(), SA-Stedin against
//c_neighborhoods.values(). The two were previously near-duplicated (one inlined
//sum(...)-division per producer); this factors it into one method both call, parameterized by
//group (ScenarioContext.distributionScope) instead of forked by class.
public final class DistributionMath {

	private DistributionMath() {
	}

	/**
	 * This neighborhood's fraction (0-1) of the group's total, by an arbitrary per-neighborhood
	 * metric (e.g. J_Neighborhood::getRooftopSolarPotentialSmallScale_kW). Returns 0 if the
	 * group's total is 0 (matches today's behavior of leaving the *_kW field at its
	 * ScenarioSettingsInput default rather than dividing by zero).
	 */
	public static double shareOf(GCNeighborhood neighborhoodData, java.util.Collection<GCNeighborhood> scope,
			java.util.function.Function<GCNeighborhood, Double> metric) {
		double total = sum(scope, metric::apply);
		return total > 0 ? metric.apply(neighborhoodData) / total : 0;
	}

	/**
	 * Distributes a group-level value (already converted to the target unit, e.g. ETM MW * 1000
	 * for kW) down to this neighborhood, proportional to shareOf(...).
	 */
	public static double distribute(GCNeighborhood neighborhoodData, java.util.Collection<GCNeighborhood> scope,
			java.util.function.Function<GCNeighborhood, Double> shareMetric, double groupTotalValue) {
		return shareOf(neighborhoodData, scope, shareMetric) * groupTotalValue;
	}
}
