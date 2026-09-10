package energy.lux.uiservices.inputs.engineinterfaces.heat;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAConversionAirConditioner;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.loader.temporary.LoaderRandom;
import java.util.List;
import java.util.function.Predicate;
import static com.anylogic.engine.Utilities.roundToDecimal;
import static com.anylogic.engine.Utilities.roundToInt;
import static com.anylogic.engine.UtilitiesCollection.findAll;

public class HouseholdAircoSlider {
    // Reader
    public static double houseAirco_pct(List<GCHouse> houses) {
        int nb = houses.size();
        if (nb == 0) {
            return 0;
        }
        long withAirco = houses.stream().filter(x -> x.p_airco != null).count();
        return 100.0 * withAirco / nb;
    }

    // Effect
    public static void setAircos(EnergyModel em, double airco_pct, List<GCHouse> gcListHouses, LoaderRandom rng) {
        // Level.level.xml:1344 deelt op de call-site door 100
        double desiredShare = airco_pct / 100.0;
        double nbHousesWithAirco = (double) gcListHouses
            .stream()
            .filter(x -> x.p_airco != null)
            .count();
        double nbHouses = gcListHouses.size();

        while (roundToInt(nbHouses * desiredShare) > nbHousesWithAirco) {
            GCHouse house = randomWhere(gcListHouses, x -> x.p_airco == null, rng);
            double aircoPower_kW = roundToDecimal(rng.uniform(3, 6), 1);
            new J_EAConversionAirConditioner(house, aircoPower_kW, em.p_timeParameters, house.p_BuildingThermalAsset);
            nbHousesWithAirco++;
        }
        while (roundToInt(nbHouses * desiredShare) < nbHousesWithAirco) {
            GCHouse house = randomWhere(gcListHouses, x -> x.p_airco != null, rng);
            house.p_airco.removeEnergyAsset();
            nbHousesWithAirco--;
        }
        em.f_updateActiveAssetsMetaData();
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
