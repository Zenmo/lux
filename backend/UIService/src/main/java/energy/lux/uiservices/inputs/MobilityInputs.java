package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GCPublicCharger;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_ChargingAttitude;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_VehicleType;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.uiservices.inputs.engineinterfaces.mobility.HouseholdPrivateEVSlider;
import energy.lux.uiservices.inputs.engineinterfaces.mobility.MobilityReductionIncreaseSlider;
import energy.lux.uiservices.inputs.engineinterfaces.mobility.PublicChargerSlider;
import energy.lux.uiservices.inputs.engineinterfaces.mobility.SmartChargingInput;
import energy.lux.uiservices.inputs.engineinterfaces.mobility.V2GInputs;
import energy.lux.uiservices.inputs.engineinterfaces.mobility.VehicleMixSliders;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MobilityInputs {
    /// List of Input Objects
    private List<InputDef> inputObjects;
    /// Which connections these inputs address - the whole model, or one energy hub's members.
    private final SliderScope scope;
    /// Ordered Lists for Input Consistency. Mutated in place by the effects. TODO: Also some things are seeded instead now?
    // Every vehicle of a driveway (p_eigenOprit) house, shuffled. Mutated in place by the private-EV effect.
    private List<I_Vehicle> orderedVehiclesPrivateParking;
    // The MRU lists the three charger effects walk. Mutated in place: a toggled charger moves to index 0.
    private List<GCPublicCharger> orderedPublicChargers;
    private List<GCPublicCharger> orderedV1GChargers;
    private List<GCPublicCharger> orderedV2GChargers;
    private static final long PRIVATE_PARKING_RNG_SEED = 20240701L;
    LoaderRandom privateParkingSliderRng;
    /**
     * Own stream, not shared with the private-parking one: the charger order must come out the same whether or
     * not this project also has houses to shuffle.
     */
    private static final long CHARGER_ORDER_RNG_SEED = 20240701L;
    LoaderRandom chargerOrderRng;
    private static final List<String> CHARGING_OPTIONS = List.of(
            "Niet slim laden",
            "Slim laden: Prijs gestuurd",
            "Slim laden: Prijs marktfeedback",
            "Slim laden: Netbewust"
    );

    MobilityInputs(EnergyModel em, SliderScope scope) {
        this.scope = scope;
        // Ordered Collections must be created before the Input Objects!
        createOrderedCollections(em);
        this.inputObjects = createDefaultInputObjects(em);
    }

    /**
     * A second set of inputs over a narrower {@code scope}, SHARING {@code orderingSource}'s ordered
     * collections and seeded streams - see {@link ElectricityInputs} for why they are shared rather than
     * rebuilt.
     */
    MobilityInputs(EnergyModel em, SliderScope scope, MobilityInputs orderingSource) {
        this.scope = scope;
        this.orderedVehiclesPrivateParking = orderingSource.orderedVehiclesPrivateParking;
        this.orderedPublicChargers = orderingSource.orderedPublicChargers;
        this.orderedV1GChargers = orderingSource.orderedV1GChargers;
        this.orderedV2GChargers = orderingSource.orderedV2GChargers;
        this.privateParkingSliderRng = orderingSource.privateParkingSliderRng;
        this.chargerOrderRng = orderingSource.chargerOrderRng;
        this.inputObjects = createDefaultInputObjects(em);
    }

    public List<InputDef> getInputObjects() {
        return this.inputObjects;
    }

    /**
     * The orderings are MODEL-WIDE, never scope-wide, and gated on the model's own populations.
     */
    public void createOrderedCollections(EnergyModel em) {
        if (!em.Houses.isEmpty()) {
            this.privateParkingSliderRng = new LoaderRandom.Seeded(PRIVATE_PARKING_RNG_SEED);
            this.orderedVehiclesPrivateParking = buildOrderedVehiclesPrivateParking(em, privateParkingSliderRng);
        }
        if (!em.PublicChargers.isEmpty()) {
            this.chargerOrderRng = new LoaderRandom.Seeded(CHARGER_ORDER_RNG_SEED);
            this.orderedPublicChargers = buildOrderedPublicChargers(em, chargerOrderRng);
            this.orderedV1GChargers = buildOrderedCapabilityChargers(em, true);
            this.orderedV2GChargers = buildOrderedCapabilityChargers(em, false);
        }
        if (!em.UtilityConnections.isEmpty()) {
            //
        }
    }

    /// Input Def Constructors
    public List<InputDef> createDefaultInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        // The page gate: a group whose connections are not in scope is not served at all. For the main screen
        // that reads "this project has no houses", for an energy hub "no house joined this hub".
        if (!this.scope.houses().isEmpty()) {
            List<InputDef> householdInputs = createHouseholdInputObjects(em);
            inputObjects.addAll(householdInputs);
        }
        if (!this.scope.utilityConnections().isEmpty()) {
            List<InputDef> companyInputs = createCompanyInputObjects(em);
            inputObjects.addAll(companyInputs);
        }

        return inputObjects;
    }

    private List<InputDef> createHouseholdInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        List<GCHouse> houses = this.scope.activeHouses();
        // The whole "Privé geparkeerde autos" page hangs on driveway houses that actually own a car: without
        // them the private-parking fleet is empty, so all four rows would read 0 % over an empty denominator
        // with nothing to convert either way.
        if (hasPrivateParkedCars(this.scope.houses())) {
            InputDef privateEVSlider = createHouseholdPrivateEVSlider(houses);
            inputObjects.add(privateEVSlider);
            InputDef privateEVChargingAttitude = createHouseholdPrivateEVChargingAttitude(houses);
            inputObjects.add(privateEVChargingAttitude);
            InputDef privateEVV2GCapabilitySlider = createHouseholdPrivateEVV2GCapabilitySlider(houses);
            inputObjects.add(privateEVV2GCapabilitySlider);
            InputDef privateEVV2GActivationCheckbox = createHouseholdPrivateEVV2GActivationCheckbox(houses);
            inputObjects.add(privateEVV2GActivationCheckbox);
        }
        // Presence-gated like the vehicle-class sliders below: no chargers means no "Publieke laadpalen" page,
        // rather than a page of controls that cannot move anything.
        if (!this.scope.publicChargers().isEmpty()) {
            List<InputDef> publicChargerInputs = createPublicChargerInputObjects(em);
            inputObjects.addAll(publicChargerInputs);
        }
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
                (m, v) -> HouseholdPrivateEVSlider.setVehiclesPrivateParking_pct(
                        m,
                        v,
                        houses,
                        this.orderedVehiclesPrivateParking,
                        this.privateParkingSliderRng
                ),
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
                (m, v) -> SmartChargingInput.setChargingAttitude(m, attitudeForIndex((int) v, false), houses),
                CHARGING_OPTIONS
        );
    }

    private InputDef createHouseholdPrivateEVV2GCapabilitySlider(List<GCHouse> houses) {
        return new InputDef(
                "household_evs_v2g_pct",
                "EVs die V2G ondersteunen",
                "mob_households1",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> V2GInputs.evV2GCapable_pct(houses),
                (m, v) -> V2GInputs.setV2GEVCapabilities_pct(m, v, houses, this.orderedVehiclesPrivateParking),
                null
        );
    }

    private InputDef createHouseholdPrivateEVV2GActivationCheckbox(List<GCHouse> houses) {
        return new InputDef("household_v2g_private_active", "Activeer V2G", "mob_households1", 0, InputType.CHECKBOX, m -> V2GInputs.v2gActivePrivateParking(
                houses
        ), (m, v) -> V2GInputs.activateV2G(m, v != 0, houses));
    }

    /// The "Publieke laadpalen" page (mob_households2). The whole charger pool is captured, active and paused
    /// alike: the first slider below is what decides which of them are active, and the other four count over
    /// the active subset, which they take live rather than at build time.
    private List<InputDef> createPublicChargerInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        List<GCPublicCharger> chargers = new ArrayList<>(this.scope.publicChargers());
        InputDef activeChargersSlider = createPublicChargerActiveSlider(chargers);
        inputObjects.add(activeChargersSlider);
        InputDef chargingAttitude = createPublicChargerChargingAttitude(chargers);
        inputObjects.add(chargingAttitude);
        InputDef v1gCapabilitySlider = createPublicChargerV1GCapabilitySlider(chargers);
        inputObjects.add(v1gCapabilitySlider);
        InputDef v2gCapabilitySlider = createPublicChargerV2GCapabilitySlider(chargers);
        inputObjects.add(v2gCapabilitySlider);
        InputDef v2gActivationCheckbox = createPublicChargerV2GActivationCheckbox(chargers);
        inputObjects.add(v2gActivationCheckbox);
        return inputObjects;
    }

    private InputDef createPublicChargerActiveSlider(List<GCPublicCharger> chargers) {
        return new InputDef(
                "household_public_chargers_pct",
                "Actieve laadpalen in gebied",
                "mob_households2",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> PublicChargerSlider.publicChargerActive_pct(chargers),
                (m, v) -> PublicChargerSlider.setPublicChargers_pct(m, v, chargers, this.orderedPublicChargers),
                null
        );
    }

    private InputDef createPublicChargerChargingAttitude(List<GCPublicCharger> chargers) {
        return new InputDef(
                "household_public_charging_strategy",
                "Laad strategie",
                "mob_households2",
                0,
                InputType.ENUM,
                m -> SmartChargingInput.chargingStrategyIndexPublicChargers(chargers, CHARGING_OPTIONS),
                    (m, v) -> {
                        // The reader reports the sentinel index for "Gevarieerd", a state you can read but not set;
                        // attitudeForIndex maps it to null and f_addChargingManagement would throw on it.
                        OL_ChargingAttitude attitude = attitudeForIndex((int) v, true);
                        if (attitude != null) {
                            SmartChargingInput.setChargingAttitude(m, attitude, chargers);
                        }
                    },
                CHARGING_OPTIONS
        );
    }

    private InputDef createPublicChargerV1GCapabilitySlider(List<GCPublicCharger> chargers) {
        return new InputDef(
                "household_chargers_v1g_pct",
                "Laadpalen met V1G",
                "mob_households2",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> V2GInputs.chargerV1GCapable_pct(chargers),
                (m, v) -> V2GInputs.setV1GChargerCapabilities_pct(m, v, chargers, this.orderedV1GChargers),
                null
        );
    }

    private InputDef createPublicChargerV2GCapabilitySlider(List<GCPublicCharger> chargers) {
        return new InputDef(
                "household_chargers_v2g_pct",
                "Laadpalen met V2G",
                "mob_households2",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> V2GInputs.chargerV2GCapable_pct(chargers),
                (m, v) -> V2GInputs.setV2GChargerCapabilities_pct(m, v, chargers, this.orderedV2GChargers),
                null
        );
    }

    private InputDef createPublicChargerV2GActivationCheckbox(List<GCPublicCharger> chargers) {
        return new InputDef("household_v2g_chargers_active", "Activeer V2G", "mob_households2", 0, InputType.CHECKBOX, m -> V2GInputs.v2gActiveChargers(
                chargers
        ), // Over ALL chargers, not just the active ones: the source reads f_getAll... here where the two
        // capability sliders above read f_getActive...
        (m, v) -> V2GInputs.activateV2G(m, v != 0, chargers));
    }

    private List<InputDef> createCompanyInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        List<GCUtility> companies = this.scope.activeUtilityConnections();
        List<InputDef> companyVehicleTypeSliders = createCompanyVehicleTypeSliders(em, companies);
        inputObjects.addAll(companyVehicleTypeSliders);
        return inputObjects;
    }

    private List<InputDef> createCompanyVehicleTypeSliders(EnergyModel em, List<GCUtility> companies) {
        List<InputDef> sliders = new ArrayList<>();
        // Counted over the connections in SCOPE, so a hub without a single truck serves no truck page.
        List<GCUtility> inScope = this.scope.utilityConnections();
        if (hasCompanyVehicles(inScope, OL_VehicleType.CAR)) {
            List<InputDef> companyCarSliders = createCompanyCarSliders(companies);
            sliders.addAll(companyCarSliders);
        }
        if (hasCompanyVehicles(inScope, OL_VehicleType.VAN)) {
            List<InputDef> companyVanSliders = createCompanyVanSliders(companies);
            sliders.addAll(companyVanSliders);
        }
        if (hasCompanyVehicles(inScope, OL_VehicleType.TRUCK)) {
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
                m -> VehicleMixSliders.vehicleMix_pct(
                        m,
                        companies,
                        OL_VehicleType.CAR,
                        OL_EnergyCarriers.PETROLEUM_FUEL
                ),
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        companies,
                        OL_VehicleType.CAR,
                        OL_EnergyCarriers.PETROLEUM_FUEL
                ),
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
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        companies,
                        OL_VehicleType.CAR,
                        OL_EnergyCarriers.ELECTRICITY
                ),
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
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        companies,
                        OL_VehicleType.CAR,
                        OL_EnergyCarriers.HYDROGEN
                ),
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
                m -> VehicleMixSliders.vehicleMix_pct(
                        m,
                        companies,
                        OL_VehicleType.VAN,
                        OL_EnergyCarriers.PETROLEUM_FUEL
                ),
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        companies,
                        OL_VehicleType.VAN,
                        OL_EnergyCarriers.PETROLEUM_FUEL
                ),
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
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        companies,
                        OL_VehicleType.VAN,
                        OL_EnergyCarriers.ELECTRICITY
                ),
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
                m -> VehicleMixSliders.vehicleMix_pct(
                        m,
                        companies,
                        OL_VehicleType.TRUCK,
                        OL_EnergyCarriers.PETROLEUM_FUEL
                ),
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        companies,
                        OL_VehicleType.TRUCK,
                        OL_EnergyCarriers.PETROLEUM_FUEL
                ),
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
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        companies,
                        OL_VehicleType.TRUCK,
                        OL_EnergyCarriers.ELECTRICITY
                ),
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
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        companies,
                        OL_VehicleType.TRUCK,
                        OL_EnergyCarriers.HYDROGEN
                ),
                null
        );
    }

    public InputDef createCompanySmartChargingCheckbox(List<GCUtility> companies) {
        return new InputDef("company_spread_charging", "Slim laden bedrijfs-EVs", "mob_companies1", 0, InputType.CHECKBOX, m -> SmartChargingInput.companySmartChargingOn(
                companies
        ), (m, v) -> SmartChargingInput.setChargingAttitude(
                m,
                v != 0 ? OL_ChargingAttitude.MAX_POWER : OL_ChargingAttitude.SIMPLE,
                companies));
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
    /**
     * f_initialChargerOrder (Zero_Interface:1942), public-charger part: every public charger, shuffled with
     * {@link #shuffleListWithFixedSeed}. This is the MRU list the "actieve laadpalen" slider walks — a toggled
     * charger moves to index 0 — so it is mutated in place by the effect and persists for this session.
     *
     * <p>The loader shuffles its own copy of this list at load time to decide which cars are parked at which
     * charger (and which are removed): that is physics and stays there. This one only decides which charger the
     * slider reaches for next, so it draws from the dedicated seeded {@code rng} rather than the model's shared
     * stream — deterministic per session, not AnyLogic-bit-equal, the same declared line as every other seeded
     * ordering in this package.
     */
    private static List<GCPublicCharger> buildOrderedPublicChargers(EnergyModel em, LoaderRandom rng) {
        List<GCPublicCharger> ordered = new ArrayList<>(em.PublicChargers);
        shuffleListWithFixedSeed(ordered, rng);
        return ordered;
    }

    /**
     * f_initialChargerOrder (Zero_Interface:1942), capability part: chargers that ALREADY have the capability
     * go in front (they are the ones to take it away from first), the rest behind, and every INACTIVE charger
     * after both — the slider only counts over the active ones, so an inactive charger must never be the first
     * thing it grabs. Deterministic, no draws.
     *
     * @param v1g true for the V1G order, false for the V2G one.
     */
    private static List<GCPublicCharger> buildOrderedCapabilityChargers(EnergyModel em, boolean v1g) {
        List<GCPublicCharger> ordered = new ArrayList<>();
        List<GCPublicCharger> inactive = new ArrayList<>();
        for (GCPublicCharger gc : em.PublicChargers) {
            List<GCPublicCharger> target = gc.v_isActive ? ordered : inactive;
            boolean capable = v1g ? gc.f_getChargePoint().getV1GCapable() : gc.f_getChargePoint().getV2GCapable();
            if (capable) {
                target.add(0, gc);
            } else {
                target.add(gc);
            }
        }
        ordered.addAll(inactive);
        return ordered;
    }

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

    /**
     * True if any driveway ({@code p_eigenOprit}) house owns a vehicle — gates the private-parking page.
     */
    private static boolean hasPrivateParkedCars(List<GCHouse> houses) {
        for (GCHouse h : houses) {
            if (h.p_eigenOprit && !h.c_vehicleAssets.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasCompanyVehicles(List<GCUtility> companies, OL_VehicleType type) {
        for (GCUtility gc : companies) {
            for (I_Vehicle v : gc.c_vehicleAssets) {
                if (v.getVehicleType() == type) {
                    return true;
                }
            }
        }
        return false;
    }

    private static OL_ChargingAttitude attitudeForIndex(int idx, boolean isPublic) {
        switch (idx) {
            case 0:
                return OL_ChargingAttitude.SIMPLE;
            case 1:
                return OL_ChargingAttitude.PRICE;
            case 2:
                return OL_ChargingAttitude.PRICE_MARKET_FEEDBACK;
            case 3:
                return isPublic ? OL_ChargingAttitude.BALANCE_GRID : OL_ChargingAttitude.BALANCE_LOCAL;
            default:
                return null;
        }
    }
}
