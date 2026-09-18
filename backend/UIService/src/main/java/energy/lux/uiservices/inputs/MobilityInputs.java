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
import static energy.lux.uiservices.inputs.GridConnectionGetters.*;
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
    private static final long PRIVATE_PARKING_RNG_SEED = 20240701L;
    LoaderRandom privateParkingSliderRng;
    private static final List<String> CHARGING_OPTIONS = List.of(
            "Niet slim laden",
            "Slim laden: Prijs gestuurd",
            "Slim laden: Prijs marktfeedback",
            "Slim laden: Netbewust"
    );

    MobilityInputs(EnergyModel em, SliderScope scope) {
        this.scope = scope;
        if (!em.Houses.isEmpty()) {
            this.privateParkingSliderRng = new LoaderRandom.Seeded(PRIVATE_PARKING_RNG_SEED);
        }
        this.inputObjects = createDefaultInputObjects(em);
    }

    public List<InputDef> getInputObjects() {
        return this.inputObjects;
    }

    /// Input Def Constructors
    public List<InputDef> createDefaultInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        // The page gate, asked of the SCOPE: a group whose connections this set of sliders does not address
        // is not served at all. For the main screen that reads "this project has no houses"; for an energy
        // hub, "no house joined this hub" (f_initializeElectricityPages' hasHouses / hasCompanies).
        if (!this.scope.allHouses(em).isEmpty()) {
            List<InputDef> householdInputs = createHouseholdInputObjects(em);
            inputObjects.addAll(householdInputs);
        }
        if (!this.scope.allCompanies(em).isEmpty()) {
            List<InputDef> companyInputs = createCompanyInputObjects(em);
            inputObjects.addAll(companyInputs);
        }

        return inputObjects;
    }

    private List<InputDef> createHouseholdInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        // The whole "Privé geparkeerde autos" page hangs on driveway houses that actually own a car: without
        // them the private-parking fleet is empty, so all four rows would read 0 % over an empty denominator
        // with nothing to convert either way.
        if (hasPrivateParkedCars(this.scope.allHouses(em))) {
            InputDef privateEVSlider = createHouseholdPrivateEVSlider();
            inputObjects.add(privateEVSlider);
            InputDef privateEVChargingAttitude = createHouseholdPrivateEVChargingAttitude();
            inputObjects.add(privateEVChargingAttitude);
            InputDef privateEVV2GCapabilitySlider = createHouseholdPrivateEVV2GCapabilitySlider();
            inputObjects.add(privateEVV2GCapabilitySlider);
            InputDef privateEVV2GActivationCheckbox = createHouseholdPrivateEVV2GActivationCheckbox();
            inputObjects.add(privateEVV2GActivationCheckbox);
        }
        // Presence-gated like the vehicle-class sliders below: no chargers means no "Publieke laadpalen" page,
        // rather than a page of controls that cannot move anything.
        if (!this.scope.allPublicChargers(em).isEmpty()) {
            List<InputDef> publicChargerInputs = createPublicChargerInputObjects(em);
            inputObjects.addAll(publicChargerInputs);
        }
        return inputObjects;
    }

    private InputDef createHouseholdPrivateEVSlider() {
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
                m -> HouseholdPrivateEVSlider.housePrivateEV_pct(this.scope.activeHouses(m)),
                (m, v) -> HouseholdPrivateEVSlider.setVehiclesPrivateParking_pct(
                        m,
                        v,
                        this.scope.activeHouses(m),
                        m.orderedCollections.orderedVehiclesPrivateParking,
                        this.privateParkingSliderRng
                ),
                null
        );
    }

    private InputDef createHouseholdPrivateEVChargingAttitude() {
        return new InputDef(
                "household_private_charging_strategy",
                "Laad strategie",
                "mob_households1",
                0,
                InputType.ENUM,
                m -> SmartChargingInput.chargingStrategyIndexHouseholdPrivateParking(
                        this.scope.activeHouses(m),
                        CHARGING_OPTIONS
                ),
                (m, v) -> SmartChargingInput.setChargingAttitude(
                        m,
                        attitudeForIndex((int) v, false),
                        this.scope.activeHouses(m)
                ),
                CHARGING_OPTIONS
        );
    }

    private InputDef createHouseholdPrivateEVV2GCapabilitySlider() {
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
                m -> V2GInputs.evV2GCapable_pct(this.scope.activeHouses(m)),
                (m, v) -> V2GInputs.setV2GEVCapabilities_pct(
                        m,
                        v,
                        this.scope.activeHouses(m),
                        m.orderedCollections.orderedVehiclesPrivateParking
                ),
                null
        );
    }

    private InputDef createHouseholdPrivateEVV2GActivationCheckbox() {
        return new InputDef("household_v2g_private_active", "Activeer V2G", "mob_households1", 0, InputType.CHECKBOX, m -> V2GInputs.v2gActivePrivateParking(this.scope.activeHouses(
                m
        )), (m, v) -> V2GInputs.activateV2G(m, v != 0, this.scope.activeHouses(m)));
    }

    /// The "Publieke laadpalen" page (mob_households2). The whole charger pool is read, active and paused
    /// alike: the first slider below is what decides which of them are active, and the other four count over
    /// the active subset.
    private List<InputDef> createPublicChargerInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        InputDef activeChargersSlider = createPublicChargerActiveSlider();
        inputObjects.add(activeChargersSlider);
        InputDef chargingAttitude = createPublicChargerChargingAttitude();
        inputObjects.add(chargingAttitude);
        InputDef v1gCapabilitySlider = createPublicChargerV1GCapabilitySlider();
        inputObjects.add(v1gCapabilitySlider);
        InputDef v2gCapabilitySlider = createPublicChargerV2GCapabilitySlider();
        inputObjects.add(v2gCapabilitySlider);
        InputDef v2gActivationCheckbox = createPublicChargerV2GActivationCheckbox();
        inputObjects.add(v2gActivationCheckbox);
        return inputObjects;
    }

    private InputDef createPublicChargerActiveSlider() {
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
                m -> PublicChargerSlider.publicChargerActive_pct(this.scope.allPublicChargers(m)),
                (m, v) -> PublicChargerSlider.setPublicChargers_pct(
                        m,
                        v,
                        this.scope.allPublicChargers(m),
                        m.orderedCollections.orderedPublicChargers
                ),
                null
        );
    }

    private InputDef createPublicChargerChargingAttitude() {
        return new InputDef(
                "household_public_charging_strategy",
                "Laad strategie",
                "mob_households2",
                0,
                InputType.ENUM,
                m -> SmartChargingInput.chargingStrategyIndexPublicChargers(
                        this.scope.allPublicChargers(m),
                        CHARGING_OPTIONS
                ),
                    (m, v) -> {
                        // The reader reports the sentinel index for "Gevarieerd", a state you can read but not set;
                        // attitudeForIndex maps it to null and f_addChargingManagement would throw on it.
                        OL_ChargingAttitude attitude = attitudeForIndex((int) v, true);
                        if (attitude != null) {
                            SmartChargingInput.setChargingAttitude(m, attitude, this.scope.allPublicChargers(m));
                        }
                    },
                CHARGING_OPTIONS
        );
    }

    private InputDef createPublicChargerV1GCapabilitySlider() {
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
                m -> V2GInputs.chargerV1GCapable_pct(this.scope.allPublicChargers(m)),
                (m, v) -> V2GInputs.setV1GChargerCapabilities_pct(
                        m,
                        v,
                        this.scope.allPublicChargers(m),
                        m.orderedCollections.orderedV1GChargers
                ),
                null
        );
    }

    private InputDef createPublicChargerV2GCapabilitySlider() {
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
                m -> V2GInputs.chargerV2GCapable_pct(this.scope.allPublicChargers(m)),
                (m, v) -> V2GInputs.setV2GChargerCapabilities_pct(
                        m,
                        v,
                        this.scope.allPublicChargers(m),
                        m.orderedCollections.orderedV2GChargers
                ),
                null
        );
    }

    private InputDef createPublicChargerV2GActivationCheckbox() {
        return new InputDef("household_v2g_chargers_active", "Activeer V2G", "mob_households2", 0, InputType.CHECKBOX, m -> V2GInputs.v2gActiveChargers(this.scope.allPublicChargers(
                m
        )), // Over ALL chargers, not just the active ones: the source reads f_getAll... here where the two
        // capability sliders above read f_getActive...
        (m, v) -> V2GInputs.activateV2G(m, v != 0, this.scope.allPublicChargers(m)));
    }

    private List<InputDef> createCompanyInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        List<InputDef> companyVehicleTypeSliders = createCompanyVehicleTypeSliders(em);
        inputObjects.addAll(companyVehicleTypeSliders);
        return inputObjects;
    }

    private List<InputDef> createCompanyVehicleTypeSliders(EnergyModel em) {
        List<InputDef> sliders = new ArrayList<>();
        if (hasCompanyVehicles(this.scope.allCompanies(em), OL_VehicleType.CAR)) {
            List<InputDef> companyCarSliders = createCompanyCarSliders();
            sliders.addAll(companyCarSliders);
        }
        if (hasCompanyVehicles(this.scope.allCompanies(em), OL_VehicleType.VAN)) {
            List<InputDef> companyVanSliders = createCompanyVanSliders();
            sliders.addAll(companyVanSliders);
        }
        if (hasCompanyVehicles(this.scope.allCompanies(em), OL_VehicleType.TRUCK)) {
            List<InputDef> companyTruckSliders = createCompanyTruckSliders();
            sliders.addAll(companyTruckSliders);
        }
        return sliders;
    }

    private List<InputDef> createCompanyCarSliders() {
        List<InputDef> sliders = new ArrayList<>();
        InputDef petroleumSlider = createCompanyPetroleumCarSlider();
        sliders.add(petroleumSlider);
        InputDef electricSlider = createCompanyElectricCarSlider();
        sliders.add(electricSlider);
        InputDef hydrogenSlider = createCompanyHydrogenCarSlider();
        sliders.add(hydrogenSlider);
        return sliders;
    }

    private InputDef createCompanyPetroleumCarSlider() {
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
                        this.scope.activeCompanies(m),
                        OL_VehicleType.CAR,
                        OL_EnergyCarriers.PETROLEUM_FUEL
                ),
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        this.scope.activeCompanies(m),
                        OL_VehicleType.CAR,
                        OL_EnergyCarriers.PETROLEUM_FUEL
                ),
                null
        );
    }

    private InputDef createCompanyElectricCarSlider() {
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
                m -> VehicleMixSliders.vehicleMix_pct(
                        m,
                        this.scope.activeCompanies(m),
                        OL_VehicleType.CAR,
                        OL_EnergyCarriers.ELECTRICITY
                ),
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        this.scope.activeCompanies(m),
                        OL_VehicleType.CAR,
                        OL_EnergyCarriers.ELECTRICITY
                ),
                null
        );
    }

    private InputDef createCompanyHydrogenCarSlider() {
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
                m -> VehicleMixSliders.vehicleMix_pct(
                        m,
                        this.scope.activeCompanies(m),
                        OL_VehicleType.CAR,
                        OL_EnergyCarriers.HYDROGEN
                ),
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        this.scope.activeCompanies(m),
                        OL_VehicleType.CAR,
                        OL_EnergyCarriers.HYDROGEN
                ),
                null
        );
    }

    private List<InputDef> createCompanyVanSliders() {
        List<InputDef> sliders = new ArrayList<>();
        InputDef petroleumSlider = createCompanyPetroleumVanSlider();
        sliders.add(petroleumSlider);
        InputDef electricSlider = createCompanyElectricVanSlider();
        sliders.add(electricSlider);
        return sliders;
    }

    private InputDef createCompanyPetroleumVanSlider() {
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
                        this.scope.activeCompanies(m),
                        OL_VehicleType.VAN,
                        OL_EnergyCarriers.PETROLEUM_FUEL
                ),
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        this.scope.activeCompanies(m),
                        OL_VehicleType.VAN,
                        OL_EnergyCarriers.PETROLEUM_FUEL
                ),
                null
        );
    }

    private InputDef createCompanyElectricVanSlider() {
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
                m -> VehicleMixSliders.vehicleMix_pct(
                        m,
                        this.scope.activeCompanies(m),
                        OL_VehicleType.VAN,
                        OL_EnergyCarriers.ELECTRICITY
                ),
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        this.scope.activeCompanies(m),
                        OL_VehicleType.VAN,
                        OL_EnergyCarriers.ELECTRICITY
                ),
                null
        );
    }

    private List<InputDef> createCompanyTruckSliders() {
        List<InputDef> sliders = new ArrayList<>();
        InputDef petroleumSlider = createCompanyPetroleumTruckSlider();
        sliders.add(petroleumSlider);
        InputDef electricSlider = createCompanyElectricTruckSlider();
        sliders.add(electricSlider);
        InputDef hydrogenSlider = createCompanyHydrogenTruckSlider();
        sliders.add(hydrogenSlider);
        return sliders;
    }

    private InputDef createCompanyPetroleumTruckSlider() {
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
                        this.scope.activeCompanies(m),
                        OL_VehicleType.TRUCK,
                        OL_EnergyCarriers.PETROLEUM_FUEL
                ),
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        this.scope.activeCompanies(m),
                        OL_VehicleType.TRUCK,
                        OL_EnergyCarriers.PETROLEUM_FUEL
                ),
                null
        );
    }

    private InputDef createCompanyElectricTruckSlider() {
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
                m -> VehicleMixSliders.vehicleMix_pct(
                        m,
                        this.scope.activeCompanies(m),
                        OL_VehicleType.TRUCK,
                        OL_EnergyCarriers.ELECTRICITY
                ),
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        this.scope.activeCompanies(m),
                        OL_VehicleType.TRUCK,
                        OL_EnergyCarriers.ELECTRICITY
                ),
                null
        );
    }

    private InputDef createCompanyHydrogenTruckSlider() {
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
                m -> VehicleMixSliders.vehicleMix_pct(
                        m,
                        this.scope.activeCompanies(m),
                        OL_VehicleType.TRUCK,
                        OL_EnergyCarriers.HYDROGEN
                ),
                (m, v) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        this.scope.activeCompanies(m),
                        OL_VehicleType.TRUCK,
                        OL_EnergyCarriers.HYDROGEN
                ),
                null
        );
    }

    public InputDef createCompanySmartChargingCheckbox() {
        return new InputDef("company_spread_charging", "Slim laden bedrijfs-EVs", "mob_companies1", 0, InputType.CHECKBOX, m -> SmartChargingInput.companySmartChargingOn(this.scope.activeCompanies(
                m
        )), (m, v) -> SmartChargingInput.setChargingAttitude(
                m,
                v != 0 ? OL_ChargingAttitude.MAX_POWER : OL_ChargingAttitude.SIMPLE,
                this.scope.activeCompanies(m)
        ));
    }

    public InputDef createCompanyDemandReductionSlider() {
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
                m -> MobilityReductionIncreaseSlider.transportSavings_pct(this.scope.activeCompanies(m)),
                (m, v) -> MobilityReductionIncreaseSlider.setMobilityDemandReduction_pct(
                        m,
                        v,
                        this.scope.activeCompanies(m)
                ),
                null
        );
    }

    /// Helper Functions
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
