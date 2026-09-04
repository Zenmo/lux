package energy.lux.uiservices.inputs.engineinterfaces.electricity;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAConversionAirConditioner;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.loader.temporary.LoaderRandom;

import java.util.List;

import static com.anylogic.engine.Utilities.roundToDecimal;
import static com.anylogic.engine.Utilities.roundToInt;

public class HouseholdAircoSlider {
    // Reader
    public static double houseAirco_pct(List<GCHouse> houses) {
        int nb = houses.size();
        if (nb == 0) return 0;
        long withAirco = houses.stream().filter(x -> x.p_airco != null).count();
        return 100.0 * withAirco / nb;
    }

    // Effect
    public static void setAircos(EnergyModel em, List<GCHouse> gcListHouses, double airco_pct, LoaderRandom rng) {
        double desiredShare = airco_pct / 100.0; // Level.level.xml:1344 deelt op de call-site door 100
        double nbHousesWithAirco = (double) gcListHouses.stream().filter(x -> x.p_airco != null).count();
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

}
