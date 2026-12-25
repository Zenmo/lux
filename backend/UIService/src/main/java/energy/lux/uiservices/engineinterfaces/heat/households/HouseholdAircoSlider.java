package energy.lux.uiservices.engineinterfaces.heat.households;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.EAConversionAirConditioner;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.inputs.HeatSliderIds;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import java.util.function.Predicate;
import static com.anylogic.engine.Utilities.roundToDecimal;
import static com.anylogic.engine.Utilities.roundToInt;
import static com.anylogic.engine.UtilitiesCollection.findAll;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveHouses;

public class HouseholdAircoSlider implements I_InputDefImplementation {
    private final LoaderRandom rng;

    public HouseholdAircoSlider(LoaderRandom rng) {
        this.rng = rng;
    }

    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen welk aandeel van de huizen een air conditioning unit hebben.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set what share of the homes has an air conditioning unit.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                HeatSliderIds.HOUSEHOLD_AIRCO_PCT,
                "Woningen met airco",
                "Homes with air conditioning",
                "wm_households",
                0,
                100,
                5,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> houseAirco_pct(getActiveHouses(gcs)),
                (m, v, gcs) -> setAircos(m, v, getActiveHouses(gcs), this.rng),
                null
        );
    }

    // Reader
    public static double houseAirco_pct(List<GCHouse> houses) {
        int nb = houses.size();
        if (nb == 0) {
            return 0;
        }
        long withAirco = houses.stream().filter(x -> x.airConditioner != null).count();
        return 100.0 * withAirco / nb;
    }

    // Effect
    public static void setAircos(EnergyModel em, double airco_pct, List<GCHouse> gcListHouses, LoaderRandom rng) {
        // Level.level.xml:1344 deelt op de call-site door 100
        double desiredShare = airco_pct / 100.0;
        double nbHousesWithAirco = (double) gcListHouses
            .stream()
            .filter(x -> x.airConditioner != null)
            .count();
        double nbHouses = gcListHouses.size();

        while (roundToInt(nbHouses * desiredShare) > nbHousesWithAirco) {
            GCHouse house = randomWhere(gcListHouses, x -> x.airConditioner == null, rng);
            double aircoPower_kW = roundToDecimal(rng.uniform(3, 6), 1);
            new EAConversionAirConditioner(house, aircoPower_kW, em.timeParameters, house.buildingThermalAsset);
            nbHousesWithAirco++;
        }
        while (roundToInt(nbHouses * desiredShare) < nbHousesWithAirco) {
            GCHouse house = randomWhere(gcListHouses, x -> x.airConditioner != null, rng);
            house.airConditioner.removeEnergyAsset();
            nbHousesWithAirco--;
        }
        em.updateActiveAssetsMetaData();
    }

    /**
     * Ported helper for the AnyLogic {@code randomWhere(coll, pred)} idiom (a uniform pick over the matching
     * elements, {@code null} when none match). The draw is routed through the injected {@link LoaderRandom}
     * ({@code uniformDiscr(0, n-1)}, inclusive) so cooking selection is reproducible but NOT AnyLogic-bit-equal.
     */
    private static <T> T randomWhere(List<T> list, Predicate<T> pred, LoaderRandom rng) {
        List<T> matches = findAll(list, pred);
        if (matches.isEmpty()) {
            return null;
        }
        return matches.get(rng.uniformDiscr(0, matches.size() - 1));
    }
}
