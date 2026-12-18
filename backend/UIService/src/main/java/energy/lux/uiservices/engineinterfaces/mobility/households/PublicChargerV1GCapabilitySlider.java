package energy.lux.uiservices.engineinterfaces.mobility.households;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCPublicCharger;
import energy.lux.inputs.MobilitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import static com.anylogic.engine.Utilities.roundToInt;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getPublicChargers;

public class PublicChargerV1GCapabilitySlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen welk aandeel van de publieke laadpalen V1G ondersteunen.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set what share of the public charging points supports V1G.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                MobilitySliderIds.HOUSEHOLD_CHARGERS_V1G_PCT,
                "Laadpalen met V1G",
                "Charging points with V1G",
                "mob_households2",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> chargerV1GCapable_pct(getPublicChargers(gcs)),
                (m, v, gcs) -> setV1GChargerCapabilities_pct(
                        m,
                        v,
                        getPublicChargers(gcs),
                        m.orderedCollections.orderedV1GChargers
                ),
                null
        );
    }

    // Reader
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

    // Effect
    /**
     * f_setV1GChargerCapabilities (tabMobility/Functions.java:1602) — VERBATIM. Sets V1G-capable on
     * {@code goal_pct} of the ACTIVE chargers through the caller-owned MRU list {@code orderedV1GChargers}
     * (toggle + move to index 0), the same shape as
     * {@link PublicChargerSlider#setNrOfPublicChargers}. Deterministic, no RNG.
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
}
