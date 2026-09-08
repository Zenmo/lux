package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_ChargingAttitude;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_VehicleType;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.uiservices.inputs.engineinterfaces.mobility.HouseholdPrivateEVSlider;
import energy.lux.uiservices.inputs.engineinterfaces.mobility.MobilityReductionIncreaseSlider;
import energy.lux.uiservices.inputs.engineinterfaces.mobility.SmartChargingInput;
import energy.lux.uiservices.inputs.engineinterfaces.mobility.VehicleMixSliders;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MobilityInputs {
    /// Ordered Lists for Input Consistency. Mutated in place by the effects. TODO: Also some things are seeded instead now?
    // ?
    private List<I_Vehicle> orderedVehiclesPrivateParking;
    private static final long PRIVATE_PARKING_RNG_SEED = 20240701L;
    LoaderRandom privateParkingSliderRng;

    private static final List<String> CHARGING_OPTIONS = List.of(
            "Niet slim laden",
            "Slim laden: Prijs gestuurd",
            "Slim laden: Prijs marktfeedback",
            "Slim laden: Netbewust"
    );

    MobilityInputs(EnergyModel em) {
        // Ordered Collections must be created before the Input Objects!
        createOrderedCollections(em);
        createDefaultInputObjects(em);
    }

    public void createOrderedCollections(EnergyModel em) {
        if (!em.Houses.isEmpty()) {
            this.privateParkingSliderRng = new LoaderRandom.Seeded(PRIVATE_PARKING_RNG_SEED);
            this.orderedVehiclesPrivateParking = buildOrderedVehiclesPrivateParking(em, privateParkingSliderRng);
        }
        if (!em.UtilityConnections.isEmpty()) {
            //
        }
    }

    /// Input Def Constructors
    public List<InputDef> createDefaultInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        List<InputDef> householdInputs = createHouseholdInputObjects(em);
        inputObjects.addAll(householdInputs);
        List<InputDef> companyInputs = createCompanyInputObjects(em);
        inputObjects.addAll(companyInputs);

        return inputObjects;
    }

    private List<InputDef> createHouseholdInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        List<GCHouse> houses = activeHouses(em);
        InputDef privateEVSlider = createHouseholdPrivateEVSlider(houses);
        inputObjects.add(privateEVSlider);
        InputDef privateEVChargingAttitude = createHouseholdPrivateEVChargingAttitude(houses);
        inputObjects.add(privateEVChargingAttitude);
        return inputObjects;
    }

    private InputDef createHouseholdPrivateEVSlider(List<GCHouse> houses) {
        return new InputDef(
                "household_private_ev_pct",
                "Aandeel Elektrisch",
                "mob_households1",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> HouseholdPrivateEVSlider.housePrivateEV_pct(houses),
                (m, v) -> HouseholdPrivateEVSlider.setVehiclesPrivateParking_pct(m, v, houses, this.orderedVehiclesPrivateParking, this.privateParkingSliderRng),
                null
        );
    }
    private InputDef createHouseholdPrivateEVChargingAttitude(List<GCHouse> houses) {
        return new InputDef(
                "household_private_charging_strategy",
                "Laad strategie",
                "mob_households1",
                0,
                InputType.ENUM,
                m -> SmartChargingInput.chargingStrategyIndexHouseholdPrivateParking(houses, CHARGING_OPTIONS),
                (m, v) -> SmartChargingInput.setChargingAttitude(m, attitudeForIndex((int)v, false), houses),
                CHARGING_OPTIONS
        );
    }

    private List<InputDef> createCompanyInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        List<GCUtility> companies = activeCompanies(em);
        List<InputDef> companyVehicleTypeSliders = createCompanyVehicleTypeSliders(em, companies);
        inputObjects.addAll(companyVehicleTypeSliders);
        return inputObjects;
    }

    private List<InputDef> createCompanyVehicleTypeSliders(EnergyModel em, List<GCUtility> companies) {
        List<InputDef> sliders = new ArrayList<>();
        if (hasCompanyVehicles(em, OL_VehicleType.CAR)) {
            List<InputDef> companyCarSliders = createCompanyCarSliders(companies);
            sliders.addAll(companyCarSliders);
        }
        if (hasCompanyVehicles(em, OL_VehicleType.VAN)) {
            List<InputDef> companyVanSliders = createCompanyVanSliders(companies);
            sliders.addAll(companyVanSliders);
        }
        if (hasCompanyVehicles(em, OL_VehicleType.TRUCK)) {
            List<InputDef> companyTruckSliders = createCompanyTruckSliders(companies);
            sliders.addAll(companyTruckSliders);
        }
        return sliders;
    }

    private List<InputDef> createCompanyCarSliders(List<GCUtility> companies) {
        List<InputDef> sliders = new ArrayList<>();
        InputDef petroleumSlider = createCompanyPetroleumCarSlider(companies);
        sliders.add(petroleumSlider);
        InputDef electricSlider = createCompanyElectricCarSlider(companies);
        sliders.add(electricSlider);
        InputDef hydrogenSlider = createCompanyHydrogenCarSlider(companies);
        sliders.add(hydrogenSlider);
        return sliders;
    }

    private InputDef createCompanyPetroleumCarSlider(List<GCUtility> companies) {
        return new InputDef(
                "company_cars_petroleum_pct",
                "Auto's - Fossiele brandstof",
                "mob_companies2",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> VehicleMixSliders.vehicleMix_pct(m, companies, OL_VehicleType.CAR, OL_EnergyCarriers.PETROLEUM_FUEL),
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(m, v, companies, OL_VehicleType.CAR, OL_EnergyCarriers.PETROLEUM_FUEL),
                null
        );
    }
    private InputDef createCompanyElectricCarSlider(List<GCUtility> companies) {
        return new InputDef(
                "company_cars_electric_pct",
                "Auto's - Elektrisch",
                "mob_companies2",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> VehicleMixSliders.vehicleMix_pct(m, companies, OL_VehicleType.CAR, OL_EnergyCarriers.ELECTRICITY),
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(m, v, companies, OL_VehicleType.CAR, OL_EnergyCarriers.ELECTRICITY),
                null
        );
    }
    private InputDef createCompanyHydrogenCarSlider(List<GCUtility> companies) {
        return new InputDef(
                "company_cars_hydrogen_pct",
                "Auto's - Waterstof",
                "mob_companies2",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> VehicleMixSliders.vehicleMix_pct(m, companies, OL_VehicleType.CAR, OL_EnergyCarriers.HYDROGEN),
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(m, v, companies, OL_VehicleType.CAR, OL_EnergyCarriers.HYDROGEN),
                null
        );
    }

    private List<InputDef> createCompanyVanSliders(List<GCUtility> companies) {
        List<InputDef> sliders = new ArrayList<>();
        InputDef petroleumSlider = createCompanyPetroleumVanSlider(companies);
        sliders.add(petroleumSlider);
        InputDef electricSlider = createCompanyElectricVanSlider(companies);
        sliders.add(electricSlider);
        return sliders;
    }

    private InputDef createCompanyPetroleumVanSlider(List<GCUtility> companies) {
        return new InputDef(
                "company_vans_petroleum_pct",
                "Busjes - Fossiele brandstof",
                "mob_companies2",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> VehicleMixSliders.vehicleMix_pct(m, companies, OL_VehicleType.VAN, OL_EnergyCarriers.PETROLEUM_FUEL),
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(m, v, companies, OL_VehicleType.VAN, OL_EnergyCarriers.PETROLEUM_FUEL),
                null
        );
    }
    private InputDef createCompanyElectricVanSlider(List<GCUtility> companies) {
        return new InputDef(
                "company_vans_electric_pct",
                "Busjes - Elektrisch",
                "mob_companies2",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> VehicleMixSliders.vehicleMix_pct(m, companies, OL_VehicleType.VAN, OL_EnergyCarriers.ELECTRICITY),
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(m, v, companies, OL_VehicleType.VAN, OL_EnergyCarriers.ELECTRICITY),
                null
        );
    }

    private List<InputDef> createCompanyTruckSliders(List<GCUtility> companies) {
        List<InputDef> sliders = new ArrayList<>();
        InputDef petroleumSlider = createCompanyPetroleumTruckSlider(companies);
        sliders.add(petroleumSlider);
        InputDef electricSlider = createCompanyElectricTruckSlider(companies);
        sliders.add(electricSlider);
        InputDef hydrogenSlider = createCompanyHydrogenTruckSlider(companies);
        sliders.add(hydrogenSlider);
        return sliders;
    }

    private InputDef createCompanyPetroleumTruckSlider(List<GCUtility> companies) {
        return new InputDef(
                "company_trucks_petroleum_pct",
                "Vrachtwagens - Fossiele brandstof",
                "mob_companies3",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> VehicleMixSliders.vehicleMix_pct(m, companies, OL_VehicleType.TRUCK, OL_EnergyCarriers.PETROLEUM_FUEL),
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(m, v, companies, OL_VehicleType.TRUCK, OL_EnergyCarriers.PETROLEUM_FUEL),
                null
        );
    }
    private InputDef createCompanyElectricTruckSlider(List<GCUtility> companies) {
        return new InputDef(
                "company_trucks_electric_pct",
                "Vrachtwagens - Elektrisch",
                "mob_companies3",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> VehicleMixSliders.vehicleMix_pct(m, companies, OL_VehicleType.TRUCK, OL_EnergyCarriers.ELECTRICITY),
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(m, v, companies, OL_VehicleType.TRUCK, OL_EnergyCarriers.ELECTRICITY),
                null
        );
    }
    private InputDef createCompanyHydrogenTruckSlider(List<GCUtility> companies) {
        return new InputDef(
                "company_trucks_hydrogen_pct",
                "Vrachtwagens - Waterstof",
                "mob_companies3",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> VehicleMixSliders.vehicleMix_pct(m, companies, OL_VehicleType.TRUCK, OL_EnergyCarriers.HYDROGEN),
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(m, v, companies, OL_VehicleType.TRUCK, OL_EnergyCarriers.HYDROGEN),
                null
        );
    }

    public InputDef createCompanySmartChargingCheckbox(List<GCUtility> companies) {
        return new InputDef(
                "company_spread_charging",
                "Slim laden bedrijfs-EVs",
                "mob_companies1",
                0,
                InputType.CHECKBOX,
                m -> SmartChargingInput.companySmartChargingOn(companies),
                (m, v) -> SmartChargingInput.setChargingAttitude(m, v != 0 ? OL_ChargingAttitude.MAX_POWER : OL_ChargingAttitude.SIMPLE, companies)
        );
    }

    public InputDef createCompanyDemandReductionSlider(List<GCUtility> companies) {
        return new InputDef(
                "company_mobility_demand_reduction_pct",
                "Besparing transport",
                "mob_companies1",
                -50,
                50,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> MobilityReductionIncreaseSlider.transportSavings_pct(companies),
                (m, v) -> MobilityReductionIncreaseSlider.setMobilityDemandReduction_pct(m, v, companies),
                null
        );
    }

    /// Ordered Collection Builders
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

    /// Helper Functions
    /**
     * f_shuffleListWithFixedSeed (Zero_Interface:3759) — verbatim: a running-selection shuffle driven by
     * {@code randomTrue(1/(remaining slots))}. Here it draws from the dedicated seeded slider {@code rng} so the
     * order is deterministic per session (the source's "fixed seed" intent), though not AnyLogic-bit-equal.
     */
    private static void shuffleListWithFixedSeed(List<?> list, LoaderRandom rng) {
        for (int i = list.size() - 1; i > 0; i--) {
            int j = 0;
            for (int k = 0; k <= i; k++) {
                if (rng.randomTrue(1.0 / (i - k + 1))) {
                    j = k;
                    break;
                }
            }
            Collections.swap(list, i, j);
        }
    }

    private static List<GCHouse> activeHouses(EnergyModel em) {
        List<GCHouse> houses = new ArrayList<>();
        for (GCHouse h : em.Houses) if (h.f_isActive()) houses.add(h);
        return houses;
    }

    private static List<GCUtility> activeCompanies(EnergyModel em) {
        List<GCUtility> out = new ArrayList<>();
        for (GCUtility gc : em.UtilityConnections) if (gc.v_isActive) out.add(gc);
        return out;
    }

    private static boolean hasCompanyVehicles(EnergyModel em, OL_VehicleType type) {
        for (GCUtility gc : em.UtilityConnections) for (I_Vehicle v : gc.c_vehicleAssets) if (v.getVehicleType() == type) return true;
        return false;
    }

    private static OL_ChargingAttitude attitudeForIndex(int idx, boolean isPublic) {
        switch (idx) {
            case 0: return OL_ChargingAttitude.SIMPLE;
            case 1: return OL_ChargingAttitude.PRICE;
            case 2: return OL_ChargingAttitude.PRICE_MARKET_FEEDBACK;
            case 3: return isPublic ? OL_ChargingAttitude.BALANCE_GRID : OL_ChargingAttitude.BALANCE_LOCAL;
            default: return null;
        }
    }

}
