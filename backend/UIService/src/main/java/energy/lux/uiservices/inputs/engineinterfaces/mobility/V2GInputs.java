package energy.lux.uiservices.inputs.engineinterfaces.mobility;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.energyassets.J_EA;
import energy.lux.engine.energyassets.J_EAEV;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GCPublicCharger;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_ChargingAttitude;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import static com.anylogic.engine.Utilities.roundToInt;
import static com.anylogic.engine.UtilitiesCollection.findAll;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

/**
 * The bidirectional-charging inputs of tabMobility: which EVs and which public chargers CAN do V2G, and the two
 * checkboxes that switch it on. V1G (grid-aware one-way charging) sits here too — it is the same charge-point
 * capability field on the same MRU list, set by the same shape of effect.
 *
 * <p>Capability and activation are separate on purpose, exactly as in the source: making a charge point capable
 * does nothing until {@link #activateV2G} turns the mode on, and activation only reaches assets that are capable.
 */
public class V2GInputs {
    // ---------------------------------------------------------------- Readers
    /**
     * Current V2G-capable percentage of the private-parked EVs (denominator = nbPrivateEVs, source l.1404).
     */
    public static double evV2GCapable_pct(List<GCHouse> houses) {
        List<J_EAEV> evs = new ArrayList<>();
        for (GCHouse h : houses) {
            if (h.v_isActive && h.p_eigenOprit) {
                for (I_Vehicle v : h.c_vehicleAssets) {
                    if (v instanceof J_EAEV ev) {
                        evs.add(ev);
                    }
                }
            }
        }
        if (evs.isEmpty()) {
            return 0;
        }
        long n = evs.stream().filter(J_EAEV::getV2GCapable).count();
        return 100.0 * n / evs.size();
    }

    /**
     * Current V1G-capable percentage of the ACTIVE chargers (f_updateMobilitySliders_households:1478).
     */
    public static double chargerV1GCapable_pct(List<GCPublicCharger> chargers) {
        List<GCPublicCharger> active = PublicChargerSlider.activeChargers(chargers);
        if (active.isEmpty()) {
            return 0;
        }
        long n = active
            .stream()
            .filter(c -> c.f_getChargePoint().getV1GCapable())
            .count();
        return 100.0 * n / active.size();
    }

    /**
     * Current V2G-capable percentage of the ACTIVE chargers (f_updateMobilitySliders_households:1479).
     */
    public static double chargerV2GCapable_pct(List<GCPublicCharger> chargers) {
        List<GCPublicCharger> active = PublicChargerSlider.activeChargers(chargers);
        if (active.isEmpty()) {
            return 0;
        }
        long n = active
            .stream()
            .filter(c -> c.f_getChargePoint().getV2GCapable())
            .count();
        return 100.0 * n / active.size();
    }

    /**
     * Ticked iff at least one active driveway house owns an EV and EVERY such house has V2G active.
     */
    public static double v2gActivePrivateParking(List<GCHouse> houses) {
        boolean anyEv = false;
        for (GCHouse h : houses) {
            if (h.v_isActive && h.p_eigenOprit) {
                boolean hasEv = false;
                for (I_Vehicle v : h.c_vehicleAssets) {
                    if (v instanceof J_EAEV) {
                        hasEv = true;
                        break;
                    }
                }
                if (hasEv) {
                    anyEv = true;
                    if (!h.f_getV2GActive()) {
                        return 0.0;
                    }
                }
            }
        }
        return anyEv ? 1.0 : 0.0;
    }

    /**
     * Ticked iff active chargers exist and ALL of them have V2G active on their charging management.
     */
    public static double v2gActiveChargers(List<GCPublicCharger> chargers) {
        List<GCPublicCharger> active = PublicChargerSlider.activeChargers(chargers);
        if (active.isEmpty()) {
            return 0;
        }
        for (GCPublicCharger c : active) {
            if (c.f_getChargingManagement() == null || !c.f_getChargingManagement().getV2GActive()) {
                return 0.0;
            }
        }
        return 1.0;
    }

    // ---------------------------------------------------------------- Effects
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
        List<I_Vehicle> all = findAll(orderedVehiclesPrivateParking, v -> gcListHouses.contains(((J_EA) v).getOwner())
                && v instanceof J_EAEV
                && ((J_EAEV) v).getEAType() == OL_EnergyAssetType.ELECTRIC_VEHICLE);
        List<J_EAEV> evs = all
            .stream()
            .map(v -> (J_EAEV) v)
            .collect(Collectors.toList());
        int totalNbEVs = evs.size();
        int currentNbEVsV2GCapable = (int) evs.stream().filter(J_EAEV::getV2GCapable).count();
        int nbEVsV2GCapableGoal = roundToInt(goal_pct / 100.0 * totalNbEVs);
        while (currentNbEVsV2GCapable < nbEVsV2GCapableGoal) {
            J_EAEV j_ea =
                    findFirst(evs, x -> x.getEAType() == OL_EnergyAssetType.ELECTRIC_VEHICLE && !x.getV2GCapable());
            j_ea.setV2GCapable(true);
            currentNbEVsV2GCapable++;
            evs.remove(j_ea);
            evs.add(0, j_ea);
        }
        while (currentNbEVsV2GCapable > nbEVsV2GCapableGoal) {
            J_EAEV j_ea = findFirst(evs, x -> x.getEAType() == OL_EnergyAssetType.ELECTRIC_VEHICLE
                    && x.getV2GCapable());
            j_ea.setV2GCapable(false);
            currentNbEVsV2GCapable--;
            evs.remove(j_ea);
            evs.add(0, j_ea);
        }
        // (stripped UI staart)
        em.f_updateActiveAssetsMetaData();
    }

    /**
     * f_setV1GChargerCapabilities (tabMobility/Functions.java:1602) — VERBATIM. Sets V1G-capable on
     * {@code goal_pct} of the ACTIVE chargers through the caller-owned MRU list {@code orderedV1GChargers}
     * (toggle + move to index 0), the same shape as
     * {@link PublicChargerSlider#setPublicChargers_pct}. Deterministic, no RNG.
     *
     * <p>{@code chargers} is the WHOLE charger pool; the active subset is taken here rather than at the call
     * site, so the percentage always counts over the chargers that are active at the moment of the POST.
     */
    public static void setV1GChargerCapabilities_pct(
            EnergyModel em,
            double goal_pct,
            List<GCPublicCharger> chargers,
            List<GCPublicCharger> orderedV1GChargers
    ) {
        List<GCPublicCharger> gcListChargers = PublicChargerSlider.activeChargers(chargers);
        int totalNbChargers = gcListChargers.size();
        int currentNbChargers = (int) gcListChargers
            .stream()
            .filter(x -> x.f_getChargePoint().getV1GCapable())
            .count();
        int nbChargersGoal = roundToInt(goal_pct / 100.0 * totalNbChargers);
        while (currentNbChargers < nbChargersGoal) {
            GCPublicCharger charger =
                    findFirst(orderedV1GChargers, x -> gcListChargers.contains(x)
                    && !x.f_getChargePoint().getV1GCapable());
            charger.f_getChargePoint().setV1GCapability(true);
            currentNbChargers++;
            orderedV1GChargers.remove(charger);
            orderedV1GChargers.add(0, charger);
        }
        while (currentNbChargers > nbChargersGoal) {
            GCPublicCharger charger =
                    findFirst(orderedV1GChargers, x -> gcListChargers.contains(x)
                    && x.f_getChargePoint().getV1GCapable());
            charger.f_getChargePoint().setV1GCapability(false);
            currentNbChargers--;
            orderedV1GChargers.remove(charger);
            orderedV1GChargers.add(0, charger);
        }
        // (stripped UI staart)
        em.f_updateActiveAssetsMetaData();
    }

    /**
     * f_setV2GChargerCapabilities (tabMobility/Functions.java:1632) — VERBATIM. As
     * {@link #setV1GChargerCapabilities_pct} but for V2G capability, mutating {@code orderedV2GChargers}.
     */
    public static void setV2GChargerCapabilities_pct(
            EnergyModel em,
            double goal_pct,
            List<GCPublicCharger> chargers,
            List<GCPublicCharger> orderedV2GChargers
    ) {
        List<GCPublicCharger> gcListChargers = PublicChargerSlider.activeChargers(chargers);
        int totalNbChargers = gcListChargers.size();
        int currentNbChargers = (int) gcListChargers
            .stream()
            .filter(x -> x.f_getChargePoint().getV2GCapable())
            .count();
        int nbChargersGoal = roundToInt(goal_pct / 100.0 * totalNbChargers);
        while (currentNbChargers < nbChargersGoal) {
            GCPublicCharger charger =
                    findFirst(orderedV2GChargers, x -> gcListChargers.contains(x)
                    && !x.f_getChargePoint().getV2GCapable());
            charger.f_getChargePoint().setV2GCapability(true);
            currentNbChargers++;
            orderedV2GChargers.remove(charger);
            orderedV2GChargers.add(0, charger);
        }
        while (currentNbChargers > nbChargersGoal) {
            GCPublicCharger charger =
                    findFirst(orderedV2GChargers, x -> gcListChargers.contains(x)
                    && x.f_getChargePoint().getV2GCapable());
            charger.f_getChargePoint().setV2GCapability(false);
            currentNbChargers--;
            orderedV2GChargers.remove(charger);
            orderedV2GChargers.add(0, charger);
        }
        // (stripped UI staart)
        em.f_updateActiveAssetsMetaData();
    }

    /**
     * f_activateV2G (tabMobility/Functions.java:1765) — VERBATIM body, with one MARKED robustness deviation.
     * Switches V2G charging mode on or off on every GC in {@code gcList}. Drives both checkboxes: the private one
     * passes the houses, the public one passes the chargers.
     *
     * <p>GERECONSTRUEERD: AnyLogic only shows the activation checkbox when the charging strategy is V2G-capable
     * ({@code J_ChargingManagementSimple.setV2GActive(true)} THROWS, and NONE would NPE). Headless we SKIP the
     * SIMPLE/NONE-managed GCs when activating instead of crashing — the same outcome as the UI gate. Deactivating
     * is always allowed (Simple only throws on {@code true}).
     */
    public static void activateV2G(EnergyModel em, boolean activateV2G, List<? extends GridConnection> gcList) {
        for (GridConnection GC : gcList) {
            if (activateV2G) {
                OL_ChargingAttitude t = GC.f_getCurrentChargingType();
                if (t == OL_ChargingAttitude.SIMPLE || t == OL_ChargingAttitude.NONE) {
                    // GERECONSTRUEERD: niet-V2G-capabele strategie -> overslaan i.p.v. bron-throw/NPE
                    continue;
                }
            }
            GC.f_activateV2GChargingMode(activateV2G, em.p_timeParameters, em.p_timeVariables);
        }
        // (stripped UI staart)
        em.f_updateActiveAssetsMetaData();
    }
}
