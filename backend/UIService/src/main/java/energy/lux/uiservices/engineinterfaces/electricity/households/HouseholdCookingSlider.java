package energy.lux.uiservices.engineinterfaces.electricity.households;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.J_ProfilePointer;
import energy.lux.engine.energyassets.J_EAConsumption;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_HouseholdCookingMethod;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import java.util.function.Predicate;
import static com.anylogic.engine.Utilities.roundToInt;
import static com.anylogic.engine.UtilitiesCollection.findAll;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveHouses;

public class HouseholdCookingSlider implements I_InputDefImplementation {
    private final LoaderRandom rng;

    public HouseholdCookingSlider(LoaderRandom rng) {
        this.rng = rng;
    }

    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen welk aandeel van de huizen elektrisch koken.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set what share of the homes cook with electricity.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                ElectricitySliderIds.HOUSEHOLD_ELECTRIC_COOKING_PCT,
                "Huizen met elektrisch koken",
                "Homes with electric cooking",
                "el_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> houseCooking_pct(getActiveHouses(gcs)),
                (m, v, gcs) -> setElectricCooking(m, v, getActiveHouses(gcs), this.rng),
                null
        );
    }

    // Reader
    public static double houseCooking_pct(List<GCHouse> houses) {
        int nb = houses.size();
        if (nb == 0) {
            return 0;
        }
        long electric = houses
            .stream()
            .filter(h -> h.p_cookingMethod == OL_HouseholdCookingMethod.ELECTRIC)
            .count();
        return 100.0 * electric / nb;
    }

    // Effect
    public static void setElectricCooking(
            EnergyModel em,
            double electricCookingGoal_pct,
            List<GCHouse> gcListHouses,
            LoaderRandom rng
    ) {
        int nbHousesWithElectricCooking =
                findAll(gcListHouses, x -> x.p_cookingMethod == OL_HouseholdCookingMethod.ELECTRIC).size();
        int nbHousesWithElectricCookingGoal = roundToInt(electricCookingGoal_pct / 100 * gcListHouses.size());
        while (nbHousesWithElectricCooking > nbHousesWithElectricCookingGoal) {
            // remove excess
            GCHouse house = randomWhere(gcListHouses, x -> x.p_cookingMethod == OL_HouseholdCookingMethod.ELECTRIC, rng);
            J_EAConsumption cookingAsset =
                    findFirst(house.c_consumptionAssets, p -> p.getEAType() == OL_EnergyAssetType.ELECTRIC_HOB);
            if (cookingAsset != null) {
                double yearlyCookingDemand_kWh = cookingAsset.getBaseConsumption_kWh();
                cookingAsset.removeEnergyAsset();
                J_ProfilePointer pp = em.f_findProfile("default_house_cooking_demand_fr");
                new J_EAConsumption(
                        house,
                        OL_EnergyAssetType.GAS_HOB,
                        "default_house_cooking_demand_fr",
                        yearlyCookingDemand_kWh,
                        OL_EnergyCarriers.METHANE,
                        em.p_timeParameters,
                        pp
                );
                house.p_cookingMethod = OL_HouseholdCookingMethod.GAS;
                nbHousesWithElectricCooking--;
            } else {
                throw new RuntimeException("Cant find cooking asset ... f_ElectricCooking");
            }
        }
        while (nbHousesWithElectricCooking < nbHousesWithElectricCookingGoal) {
            GCHouse house = randomWhere(gcListHouses, x -> x.p_cookingMethod == OL_HouseholdCookingMethod.GAS, rng);
            if (house == null) {
                throw new RuntimeException("No gridconnection without GAS cooking asset found! ...");
            } else {
                J_EAConsumption cookingAsset =
                        findFirst(house.c_consumptionAssets, p -> p.getEAType() == OL_EnergyAssetType.GAS_HOB);
                if (cookingAsset != null) {
                    double yearlyCookingDemand_kWh = cookingAsset.getBaseConsumption_kWh();
                    cookingAsset.removeEnergyAsset();
                    J_ProfilePointer pp = em.f_findProfile("default_house_cooking_demand_fr");
                    new J_EAConsumption(
                            house,
                            OL_EnergyAssetType.ELECTRIC_HOB,
                            "default_house_cooking_demand_fr",
                            yearlyCookingDemand_kWh,
                            OL_EnergyCarriers.ELECTRICITY,
                            em.p_timeParameters,
                            pp
                    );
                    house.p_cookingMethod = OL_HouseholdCookingMethod.ELECTRIC;
                    nbHousesWithElectricCooking++;
                } else {
                    throw new RuntimeException("Cant find cooking asset ... f_ElectricCooking");
                }
            }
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
