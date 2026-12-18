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

public class PublicChargerV2GCapabilitySlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen welk aandeel van de publieke laadpalen V2G ondersteunen.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set what share of the public charging points supports V2G.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                MobilitySliderIds.HOUSEHOLD_CHARGERS_V2G_PCT,
                "Laadpalen met V2G",
                "Charging points with V2G",
                "mob_households2",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> chargerV2GCapable_pct(getPublicChargers(gcs)),
                (m, v, gcs) -> setV2GChargerCapabilities_pct(
                        m,
                        v,
                        getPublicChargers(gcs),
                        m.orderedCollections.orderedV2GChargers
                ),
                null
        ).withShown((m, gcs) -> PublicChargerV2GActivationCheckbox.v2gActiveChargers(getPublicChargers(gcs)) == 1.0);
    }

    // Reader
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

    // Effect
    /**
     * f_setV2GChargerCapabilities (tabMobility/Functions.java:1632) — VERBATIM. As
     * {@link PublicChargerV1GCapabilitySlider#setV1GChargerCapabilities_pct} but for V2G capability, mutating
     * {@code orderedV2GChargers}.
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
}
