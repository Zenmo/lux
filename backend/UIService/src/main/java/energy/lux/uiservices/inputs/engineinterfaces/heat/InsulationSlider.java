package energy.lux.uiservices.inputs.engineinterfaces.heat;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.optionlists.OL_GridConnectionInsulationLabel;
import java.util.List;
import static com.anylogic.engine.Utilities.roundToInt;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

public class InsulationSlider {
    // Reader
    public static double houseInsulation_pct(List<GCHouse> houses) {
        long nbNonA = houses
            .stream()
            .filter(x -> x.p_insulationLabel != OL_GridConnectionInsulationLabel.A)
            .count();
        if (nbNonA == 0) {
            return 0;
        }
        long improved = houses
            .stream()
            .filter(x -> x.p_insulationLabel != OL_GridConnectionInsulationLabel.A
                    && x.p_BuildingThermalAsset.getLossScalingFactor_fr() < 1)
            .count();
        return 100.0 * improved / nbNonA;
    }

    // Effect
    /**
     * f_householdInsulation (tabHeating/Functions.java:434) — VERBATIM. Deterministic (order-stable, NO RNG):
     * brings the fraction of NON-A-label houses whose building shell is extra-insulated
     * ({@code lossScalingFactor_fr < 1}) to {@code roundToInt(houses_pct/100 * nbNonAHouses)}, always picking the
     * next house via {@code findFirst} over {@code housesGCList}. Raising sets a not-yet-insulated non-A house's
     * {@code lossScalingFactor_fr} to {@code 0.7} (30% shell-loss reductie); lowering resets an insulated one back
     * to {@code 1}. A-label houses are excluded from numerator and denominator (never touched). No null-guard on
     * {@code p_BuildingThermalAsset} — bug-faithful (source dereferences directly). Only the trailing UI staart
     * (f_setScenarioToCustom + f_resetSettings) is stripped; the server batches one recompute.
     */
    public static void setHouseholdInsulation(EnergyModel em, double houses_pct, List<GCHouse> housesGCList) {
        // AnyLogic count(coll, pred) -> stream count (identical semantics; count() is not in the compat shim).
        int nbHouses =
                (int) housesGCList
            .stream()
            .filter(x -> x.p_insulationLabel != OL_GridConnectionInsulationLabel.A)
            .count();
        int nbHousesWithImprovedInsulation = (int) housesGCList
            .stream()
            .filter(x -> x.p_BuildingThermalAsset.getLossScalingFactor_fr() < 1
                    && x.p_insulationLabel != OL_GridConnectionInsulationLabel.A)
            .count();
        int targetNbHousesWithImprovedInsulation = roundToInt(houses_pct / 100.0 * nbHouses);

        while (nbHousesWithImprovedInsulation < targetNbHousesWithImprovedInsulation) {
            GCHouse house = findFirst(housesGCList, x -> x.p_BuildingThermalAsset.getLossScalingFactor_fr() >= 1
                    && x.p_insulationLabel != OL_GridConnectionInsulationLabel.A);
            if (house != null) {
                house.p_BuildingThermalAsset.setLossScalingFactor_fr(0.7);
                nbHousesWithImprovedInsulation++;
            } else {
                throw new RuntimeException("Unable to find house that does not yet have additional insulation");
            }
        }
        while (nbHousesWithImprovedInsulation > targetNbHousesWithImprovedInsulation) {
            GCHouse house = findFirst(housesGCList, x -> x.p_BuildingThermalAsset.getLossScalingFactor_fr() < 1
                    && x.p_insulationLabel != OL_GridConnectionInsulationLabel.A);
            if (house != null) {
                house.p_BuildingThermalAsset.setLossScalingFactor_fr(1);
                nbHousesWithImprovedInsulation--;
            } else {
                throw new RuntimeException("Unable to find house that has additional insulation");
            }
        }
        // (stripped: f_setScenarioToCustom + f_resetSettings — server does one batched f_runRapidSimulation)
    }
}
