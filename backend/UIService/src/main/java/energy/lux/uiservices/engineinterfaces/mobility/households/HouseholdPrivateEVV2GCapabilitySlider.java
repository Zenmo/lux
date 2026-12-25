package energy.lux.uiservices.engineinterfaces.mobility.households;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.energyassets.EA;
import energy.lux.engine.energyassets.EAElectricVehicle;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.inputs.MobilitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import static com.anylogic.engine.Utilities.roundToInt;
import static com.anylogic.engine.UtilitiesCollection.findAll;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveHouses;

public class HouseholdPrivateEVV2GCapabilitySlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen welk aandeel van de EV's de mogelijkheid heeft om te ontladen (V2G).";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set what share of the EVs is able to discharge (V2G).";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                MobilitySliderIds.HOUSEHOLD_EVS_V2G_PCT,
                "EVs die V2G ondersteunen",
                "EVs that support V2G",
                "mob_households1",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> evV2GCapable_pct(getActiveHouses(gcs)),
                (m, v, gcs) -> setV2GEVCapabilities_pct(
                        m,
                        v,
                        getActiveHouses(gcs),
                        m.orderedCollections.orderedVehiclesPrivateParking
                ),
                null
        ).withShown((m, gcs) ->
                HouseholdPrivateEVV2GActivationCheckbox.v2gActivePrivateParking(getActiveHouses(gcs)) == 1.0);
    }

    // Reader
    /**
     * Current V2G-capable percentage of the private-parked EVs (denominator = nbPrivateEVs, source l.1404).
     */
    public static double evV2GCapable_pct(List<GCHouse> houses) {
        List<EAElectricVehicle> evs = new ArrayList<>();
        for (GCHouse h : houses) {
            if (h.v_isActive && h.p_eigenOprit) {
                for (I_Vehicle v : h.c_vehicleAssets) {
                    if (v instanceof EAElectricVehicle ev) {
                        evs.add(ev);
                    }
                }
            }
        }
        if (evs.isEmpty()) {
            return 0;
        }
        long n = evs.stream().filter(EAElectricVehicle::getV2GCapable).count();
        return 100.0 * n / evs.size();
    }

    // Effect
    /**
     * f_setV2GEVCapabilities (tabMobility/Functions.java:1728) — VERBATIM. Sets V2G-capable on {@code goal_pct}
     * of the private-parked EVs. Builds a FRESH local list out of the caller-owned {@code orderedVehiclesPrivateParking} per
     * call and MRU-reorders ONLY that local list — the source never writes it back, so the ordering does not
     * persist between calls. Faithful quirk, not an oversight. No RNG.
     */
    public static void setV2GEVCapabilities_pct(
            EnergyModel em,
            double goal_pct,
            List<GCHouse> gcListHouses,
            List<I_Vehicle> orderedVehiclesPrivateParking
    ) {
        List<I_Vehicle> all = findAll(orderedVehiclesPrivateParking, v -> gcListHouses.contains(((EA) v).getOwner())
                && v instanceof EAElectricVehicle
                && ((EAElectricVehicle) v).getEAType() == OL_EnergyAssetType.ELECTRIC_VEHICLE);
        List<EAElectricVehicle> evs = all
            .stream()
            .map(v -> (EAElectricVehicle) v)
            .collect(Collectors.toList());
        int totalNbEVs = evs.size();
        int currentNbEVsV2GCapable = (int) evs.stream().filter(EAElectricVehicle::getV2GCapable).count();
        int nbEVsV2GCapableGoal = roundToInt(goal_pct / 100.0 * totalNbEVs);
        while (currentNbEVsV2GCapable < nbEVsV2GCapableGoal) {
            EAElectricVehicle j_ea =
                    findFirst(evs, x -> x.getEAType() == OL_EnergyAssetType.ELECTRIC_VEHICLE && !x.getV2GCapable());
            j_ea.setV2GCapable(true);
            currentNbEVsV2GCapable++;
            evs.remove(j_ea);
            evs.add(0, j_ea);
        }
        while (currentNbEVsV2GCapable > nbEVsV2GCapableGoal) {
            EAElectricVehicle j_ea = findFirst(evs, x -> x.getEAType() == OL_EnergyAssetType.ELECTRIC_VEHICLE
                    && x.getV2GCapable());
            j_ea.setV2GCapable(false);
            currentNbEVsV2GCapable--;
            evs.remove(j_ea);
            evs.add(0, j_ea);
        }
        // (stripped UI staart)
        em.f_updateActiveAssetsMetaData();
    }
}
