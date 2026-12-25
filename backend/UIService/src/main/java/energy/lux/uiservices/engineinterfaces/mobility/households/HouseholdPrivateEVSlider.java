package energy.lux.uiservices.engineinterfaces.mobility.households;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.activitytrackers.ActivityTrackerTrips;
import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.energyassets.EAElectricVehicle;
import energy.lux.engine.energyassets.EAFuelVehicle;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_ChargingAttitude;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_VehicleType;
import energy.lux.inputs.MobilitySliderIds;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import static com.anylogic.engine.Utilities.roundToInt;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveHouses;

public class HouseholdPrivateEVSlider implements I_InputDefImplementation {
    private final LoaderRandom rng;

    public HouseholdPrivateEVSlider(LoaderRandom rng) {
        this.rng = rng;
    }

    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen welk aandeel huizen met een eigen oprit een EV heeft.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set what share of the homes with their own driveway has an EV.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                MobilitySliderIds.HOUSEHOLD_PRIVATE_EV_PCT,
                "Aandeel Elektrisch",
                "Share electric",
                "mob_households1",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> housePrivateEV_pct(getActiveHouses(gcs)),
                (m, v, gcs) -> setVehiclesPrivateParking_pct(
                        m,
                        v,
                        getActiveHouses(gcs),
                        m.orderedCollections.orderedVehiclesPrivateParking,
                        this.rng
                ),
                null
        );
    }

    // Reader
    public static double housePrivateEV_pct(List<GCHouse> houses) {
        List<I_Vehicle> privateParkedCars = new ArrayList<>();
        for (GCHouse h : houses) {
            if (h.isActive && h.eigenOprit) {
                privateParkedCars.addAll(h.vehicleAssets);
            }
        }
        if (privateParkedCars.isEmpty()) {
            return 0;
        }
        long nbPrivateEVs = privateParkedCars
            .stream()
            .filter(x -> x instanceof EAElectricVehicle)
            .count();
        return 100.0 * nbPrivateEVs / privateParkedCars.size();
    }

    // Effect
    /**
     * f_setVehiclesPrivateParking (tabMobility/Functions.java:1662) — the HOUSEHOLD private-parked car slider
     * (bound to {@code sl_householdPrivateEVs_pct} in Level.level.xml, NOT {@code f_setElectricCars} which is the
     * companies effect). Converts petroleum &harr; electric cars among the private-parked (driveway) fleet to hit
     * {@code roundToInt(pct/100 * privateFleet.size())} EVs, using the shuffled {@code orderedVehiclesPrivateParking}
     * (headless stand-in for {@code zero_Interface.orderedCollections.orderedVehiclesPrivateParking}). Consumption is SCALED by
     * {@code ratioEVToPetroleumFuelConsumption} (not read from AVGC) to preserve the car's "size", verbatim.
     *
     * <p><b>RNG (reconstruction, flagged).</b> petroleum&rarr;EV sizes the new EV with random draws — charge power
     * {@code randomTrue(0.6) ? (randomTrue(0.4) ? 3.2 : 5.6) : 11.0} kW and storage {@code uniform_discr(65,90)} kWh.
     * The AnyLogic source draws from the interface agent's default RNG; the headless catalog layer has no such
     * stream, so {@code rng} is a DEDICATED seeded {@link LoaderRandom} (deterministic per session, NOT
     * AnyLogic-bit-equal — consistent with the deferred pinned-randomness manifest). The balance closes regardless;
     * only which exact EV size each car gets is affected. Because sizing is randomized, the slider is NOT
     * bit-reversible (EV&rarr;petroleum&rarr;EV yields a differently-sized EV) — faithful to the source.
     */
    public static void setVehiclesPrivateParking_pct(
            EnergyModel em,
            double privateParkingEV_pct,
            List<GCHouse> gcListHouses,
            List<I_Vehicle> orderedVehiclesPrivateParking,
            LoaderRandom rng
    ) {
        List<I_Vehicle> gcListOrderedVehiclesPrivateParking = orderedVehiclesPrivateParking
            .stream()
            .filter(h -> gcListHouses.contains(h.getOwner()))
            .collect(Collectors.toCollection(ArrayList::new));

        int nbOfPrivateParkedEV =
                (int) gcListHouses
            .stream()
            .filter(gc -> gc.eigenOprit)
            .mapToLong(x -> x.electricVehicles.size())
            .sum();
        int desiredNbOfPrivateParkedEV =
                roundToInt(privateParkingEV_pct / 100 * gcListOrderedVehiclesPrivateParking.size());
        // We scale the consumption instead of getting the petroleumFuel/EV parameter from avgc data to represent the 'size' of the car
        double ratioEVToPetroleumFuelConsumption =
                em.averageGCData.averageElectricVehicleEnergyConsumptionCar_kWhpkm() / em.averageGCData.averageGasolineConsumptionCar_kWhpkm();

        while (nbOfPrivateParkedEV > desiredNbOfPrivateParkedEV) {
            EAElectricVehicle j_ea = (EAElectricVehicle) findFirst(gcListOrderedVehiclesPrivateParking, h -> h instanceof EAElectricVehicle);
            if (j_ea.getVehicleScaling_fr() != 1) {
                throw new RuntimeException(
                        "f_setVehiclesPrivateParking does not work with vehicles that have a vehicleScaling other than 1"
                );
            }
            ActivityTrackerTrips triptracker = j_ea.getTripTracker();
            boolean availability = j_ea.getAvailability();
            double energyConsumption_kWhpkm = j_ea.getEnergyConsumption_kWhpkm() / ratioEVToPetroleumFuelConsumption;
            j_ea.removeEnergyAsset();
            gcListOrderedVehiclesPrivateParking.remove(j_ea);
            orderedVehiclesPrivateParking.remove(j_ea);
            EAFuelVehicle petroleumFuelCar = new EAFuelVehicle(
                    j_ea.getOwner(),
                    energyConsumption_kWhpkm,
                    em.timeParameters,
                    1,
                    OL_VehicleType.CAR,
                    triptracker,
                    OL_EnergyCarriers.PETROLEUM_FUEL,
                    availability
            );
            gcListOrderedVehiclesPrivateParking.add(petroleumFuelCar);
            orderedVehiclesPrivateParking.add(petroleumFuelCar);
            nbOfPrivateParkedEV--;
        }
        while (nbOfPrivateParkedEV < desiredNbOfPrivateParkedEV) {
            EAFuelVehicle petroleumFuelVehicle = (EAFuelVehicle) findFirst(gcListOrderedVehiclesPrivateParking, h -> h.getEAType() == OL_EnergyAssetType.PETROLEUM_FUEL_VEHICLE);
            if (petroleumFuelVehicle.getVehicleScaling_fr() != 1) {
                throw new RuntimeException(
                        "f_setVehiclesPrivateParking does not work with vehicles that have a vehicleScaling other than 1"
                );
            }
            ActivityTrackerTrips triptracker = petroleumFuelVehicle.getTripTracker();
            boolean availability = petroleumFuelVehicle.getAvailability();
            double energyConsumption_kWhpkm =
                    petroleumFuelVehicle.getEnergyConsumption_kWhpkm() * ratioEVToPetroleumFuelConsumption;
            petroleumFuelVehicle.removeEnergyAsset();
            gcListOrderedVehiclesPrivateParking.remove(petroleumFuelVehicle);
            orderedVehiclesPrivateParking.remove(petroleumFuelVehicle);
            double capacityElectricity_kW = rng.randomTrue(0.6) ? (rng.randomTrue(0.4) ? 3.2 : 5.6) : 11.0;
            double storageCapacity_kWh = rng.uniformDiscr(65, 90);
            EAElectricVehicle ev = new EAElectricVehicle(
                    petroleumFuelVehicle.getOwner(),
                    capacityElectricity_kW,
                    storageCapacity_kWh,
                    1,
                    em.timeParameters,
                    energyConsumption_kWhpkm,
                    1,
                    OL_VehicleType.CAR,
                    triptracker,
                    availability
            );
            // Check if charging management is present if not: add default management
            if (((GridConnection) petroleumFuelVehicle.getOwner()).getCurrentChargingType() == OL_ChargingAttitude.NONE) {
                ((GridConnection) petroleumFuelVehicle.getOwner()).addChargingManagement(OL_ChargingAttitude.SIMPLE);
            }

            gcListOrderedVehiclesPrivateParking.add(ev);
            orderedVehiclesPrivateParking.add(ev);
            nbOfPrivateParkedEV++;
        }
        // (stripped: V2G-capable slider update, f_setScenarioToCustom + f_resetSettings)
    }
}
