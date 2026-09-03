package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.loader.temporary.LoaderRandom;

import java.util.ArrayList;
import java.util.List;

public class MobilityInputs {


    /**
     * f_initializePrivateAndPublicParkingCarsOrder (Zero_Interface:2798), private-parking part: the headless
     * {@code c_orderedVehiclesPrivateParking} = every vehicle of a driveway ({@code p_eigenOprit}) house, then
     * shuffled with {@link #shuffleListWithFixedSeed}. Mutated in place by the effect across POSTs (persists for
     * the catalog's session). (The public-charger assignment branch is out of scope — that is the public-charging
     * slider, not this one.)
     */
    private static List<I_Vehicle> buildOrderedVehiclesPrivateParking(EnergyModel em, LoaderRandom rng) {
        List<I_Vehicle> ordered = new ArrayList<>();
        for (GCHouse house : em.Houses) {
            if (house.p_eigenOprit) {
                ordered.addAll(house.c_vehicleAssets);
            }
        }
        shuffleListWithFixedSeed(ordered, rng);
        return ordered;
    }

}
