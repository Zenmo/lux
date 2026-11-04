package energy.lux.uiservices.scenarios.regionscenarioutil;

import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gridconnections.GCNeighborhood;

//Convention (2026-10-05): a scenario's solarOnLandPower_kW / windPower_kW hold ONLY the extra
//capacity on top of what already exists. "What exists" is everything with isCurrentlyInstalled()
//== true -- SDE_elektra field PV, the windturbine registry, and the RES_plans rows with status
//"huidig" -- which f_createSolarfarms / f_createWindfarms already build into the engine at
//startup. f_setLargeScaleProductionScenario then adds the scenario value as an "Additional PV
//park" / extra windmill, so existing parks must never be counted again in a scenario value.
//
//Scenario sources that state a TOTAL target (ETM capacities, PMIEK's 475 MW) go through
//extraForTarget(...): extra = target - existing (never negative -- a scenario never removes
//existing parks), allocated to the planned RES projects first (at their own buurt, so the
//RES pipeline lands where it is actually planned), and only the remainder by land area (the
//old DistributionMath behaviour).
public final class LargeScaleGeneration {

	private LargeScaleGeneration() {
	}

	// ---- Per neighbourhood: existing (already in the engine) vs planned (RES pipeline) ----

	public static double existingSolarField_kW(GCNeighborhood nbh) {
		double total = 0;
		for (J_EAProduction x : nbh.existingSolarfarms) {
			total += x.getCapacityElectric_kW();
		}
		return total;
	}

	public static double plannedSolarField_kW(GCNeighborhood nbh) {
		return nbh.regionScenarioData.RESPVPlanned_kW();
	}

	public static double existingWind_kW(GCNeighborhood nbh) {
		double total = 0;
		for (J_EAProduction x : nbh.existingWindfarms) {
			total += x.getCapacityElectric_kW();
		}
		return total;
	}

	public static double plannedWind_kW(GCNeighborhood nbh) {
		return nbh.regionScenarioData.RESWindPlanned_kW();
	}

	public static double sumOver(java.util.Collection<GCNeighborhood> scope,
			java.util.function.Function<GCNeighborhood, Double> metric) {
		double total = 0;
		for (GCNeighborhood nbh : scope) total += metric.apply(nbh);
		return total;
	}

	// ---- Total target -> extra on top of existing ----

	/**
	 * Extra capacity [kW] for this neighbourhood so that the scope's total becomes
	 * targetTotal_kW. Planned projects are filled first (pro rata if the target doesn't cover
	 * all of them); whatever is left goes by land area. Returns 0 when the scope already has
	 * at least the target installed.
	 */
	public static double extraForTarget(GCNeighborhood nbh, java.util.Collection<GCNeighborhood> scope,
			double targetTotal_kW, java.util.function.Function<GCNeighborhood, Double> existing,
			java.util.function.Function<GCNeighborhood, Double> planned) {
		double extraScope_kW = targetTotal_kW - sumOver(scope, existing);
		if (extraScope_kW <= 0) return 0;

		double plannedScope_kW = sumOver(scope, planned);
		if (extraScope_kW <= plannedScope_kW) {
			return planned.apply(nbh) * extraScope_kW / plannedScope_kW;
		}
		return planned.apply(nbh) + DistributionMath.distribute(nbh, scope, x -> x.surfaceAreaLand_ha,
				extraScope_kW - plannedScope_kW);
	}

	public static double extraSolarField_kW(GCNeighborhood nbh, java.util.Collection<GCNeighborhood> scope,
			double targetTotal_kW) {
		return extraForTarget(nbh, scope, targetTotal_kW, LargeScaleGeneration::existingSolarField_kW,
				LargeScaleGeneration::plannedSolarField_kW);
	}

	public static double extraWind_kW(GCNeighborhood nbh, java.util.Collection<GCNeighborhood> scope,
			double targetTotal_kW) {
		return extraForTarget(nbh, scope, targetTotal_kW, LargeScaleGeneration::existingWind_kW,
				LargeScaleGeneration::plannedWind_kW);
	}

	/** The scope's total after extraForTarget(...): existing + max(0, target - existing). */
	public static double totalAfterTarget(java.util.Collection<GCNeighborhood> scope, double targetTotal_kW,
			java.util.function.Function<GCNeighborhood, Double> existing) {
		return Math.max(targetTotal_kW, sumOver(scope, existing));
	}

	/** Existing + planned field PV and wind in the scope -- the total for "existing + RES plans" scenarios. */
	public static double existingPlusPlanned_kW(java.util.Collection<GCNeighborhood> scope) {
		double total = 0;
		for (GCNeighborhood nbh : scope) {
			total += existingSolarField_kW(nbh) + plannedSolarField_kW(nbh) + existingWind_kW(nbh) + plannedWind_kW(nbh);
		}
		return total;
	}
}
