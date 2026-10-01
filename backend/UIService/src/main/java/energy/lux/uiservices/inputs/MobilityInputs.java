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
import energy.lux.inputs.MobilitySliderIds;
import energy.lux.loader.temporary.LoaderRandom;
import static energy.lux.uiservices.inputs.GridConnectionFilters.*;
import energy.lux.uiservices.engineinterfaces.mobility.HouseholdPrivateEVSlider;
import energy.lux.uiservices.engineinterfaces.mobility.MobilityReductionIncreaseSlider;
import energy.lux.uiservices.engineinterfaces.mobility.PublicChargerSlider;
import energy.lux.uiservices.engineinterfaces.mobility.RegionCompanyVehiclesSlider;
import energy.lux.uiservices.engineinterfaces.mobility.RegionMobilitySavingsSlider;
import energy.lux.uiservices.engineinterfaces.mobility.RegionPersonalCarsSlider;
import energy.lux.uiservices.engineinterfaces.mobility.SmartChargingInput;
import energy.lux.uiservices.engineinterfaces.mobility.V2GInputs;
import energy.lux.uiservices.engineinterfaces.mobility.VehicleMixSliders;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MobilityInputs {
    /// List of Input Objects
    private List<InputDef> inputObjects;
    private static final long PRIVATE_PARKING_RNG_SEED = 20240701L;
    LoaderRandom privateParkingSliderRng;
    private static final List<String> CHARGING_OPTIONS = List.of(
            "Niet slim laden",
            "Slim laden: Prijs gestuurd",
            "Slim laden: Prijs marktfeedback",
            "Slim laden: Netbewust"
    );

    public MobilityInputs() {
    }

    public void initialize(EnergyModel em) {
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
        // The page gate, asked once of the loaded model — see ElectricityInputs.
        List<GridConnection> all = em.f_getAllGridConnections();
        if (!getHouses(all).isEmpty()) {
            inputObjects.addAll(createHouseholdInputObjects(em));
        }
        if (!getCompanies(all).isEmpty()) {
            inputObjects.addAll(createCompanyInputObjects(em));
        }
        if (!getNeighborhoods(all).isEmpty()) {
            inputObjects.addAll(createRegionInputObjects());
        }

        return inputObjects;
    }

    //Region
    private List<InputDef> createRegionInputObjects() {
        List<InputDef> inputObjects = new ArrayList<>();
        inputObjects.add(createRegionHouseholdMobilitySavingsSlider());
        inputObjects.add(createRegionPersonalCarsSlider(
                MobilitySliderIds.REGION_HOUSEHOLD_CARS_ELECTRIC_PCT,
                "Elektrisch",
                RegionPersonalCarsSlider.ELECTRIC_SLIDER_INDEX
        ));
        inputObjects.add(createRegionPersonalCarsSlider(
                MobilitySliderIds.REGION_HOUSEHOLD_CARS_FOSSIL_PCT,
                "Fossiele brandstof",
                RegionPersonalCarsSlider.FOSSIL_FUEL_SLIDER_INDEX
        ));
        inputObjects.add(createRegionCompanyMobilitySavingsSlider());
        inputObjects.add(createRegionCompanyVehiclesSlider(
                MobilitySliderIds.REGION_COMPANY_VEHICLES_ELECTRIC_PCT,
                "Elektrisch",
                OL_EnergyCarriers.ELECTRICITY,
                RegionCompanyVehiclesSlider.ELECTRIC_SLIDER_INDEX
        ));
        inputObjects.add(createRegionCompanyVehiclesSlider(
                MobilitySliderIds.REGION_COMPANY_VEHICLES_HYDROGEN_PCT,
                "Waterstof",
                OL_EnergyCarriers.HYDROGEN,
                RegionCompanyVehiclesSlider.HYDROGEN_SLIDER_INDEX
        ));
        inputObjects.add(createRegionCompanyVehiclesSlider(
                MobilitySliderIds.REGION_COMPANY_VEHICLES_FOSSIL_PCT,
                "Fossiele brandstof",
                OL_EnergyCarriers.PETROLEUM_FUEL,
                RegionCompanyVehiclesSlider.FOSSIL_FUEL_SLIDER_INDEX
        ));
        return inputObjects;
    }

    private InputDef createRegionHouseholdMobilitySavingsSlider() {
        return new InputDef(
                MobilitySliderIds.REGION_HOUSEHOLD_MOBILITY_SAVINGS_PCT,
                "Mobiliteitskilometers",
                "mob_region_households",
                0,
                50,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> RegionMobilitySavingsSlider.householdMobilitySavings_pct(getActiveNeighborhoods(gcs)),
                (m, v, gcs) -> RegionMobilitySavingsSlider.setHouseholdMobilitySavings_pct(
                        m,
                        v,
                        getActiveNeighborhoods(gcs)
                ),
                null
        );
    }

    private InputDef createRegionPersonalCarsSlider(String id, String label, int sliderIndex) {
        return new InputDef(
                id,
                label,
                "mob_region_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> sliderIndex == RegionPersonalCarsSlider.ELECTRIC_SLIDER_INDEX ? RegionPersonalCarsSlider.electricCars_pct(
                        getActiveNeighborhoods(gcs)) : RegionPersonalCarsSlider.fossilFuelCars_pct(
                        getActiveNeighborhoods(gcs)),
                (m, v, gcs) -> RegionPersonalCarsSlider.setVehiclesPersonalCars(
                        m,
                        sliderIndex,
                        v,
                        getActiveNeighborhoods(gcs)
                ),
                null
        );
    }

    private InputDef createRegionCompanyMobilitySavingsSlider() {
        return new InputDef(
                MobilitySliderIds.REGION_COMPANY_MOBILITY_SAVINGS_PCT,
                "Transportkilometers",
                "mob_region_companies",
                0,
                50,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> RegionMobilitySavingsSlider.companyMobilitySavings_pct(getActiveNeighborhoods(gcs)),
                (m, v, gcs) -> RegionMobilitySavingsSlider.setCompanyMobilitySavings_pct(
                        m,
                        v,
                        getActiveNeighborhoods(gcs)
                ),
                null
        );
    }

    private InputDef createRegionCompanyVehiclesSlider(
            String id,
            String label,
            OL_EnergyCarriers fuelType,
            int sliderIndex
    ) {
        return new InputDef(
                id,
                label,
                "mob_region_companies",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> RegionCompanyVehiclesSlider.companyVehicles_pct(
                        fuelType,
                        getActiveNeighborhoods(gcs)
                ),
                (m, v, gcs) -> RegionCompanyVehiclesSlider.setVehiclesCompanies(
                        m,
                        sliderIndex,
                        v,
                        getActiveNeighborhoods(gcs)
                ),
                null
        );
    }

    private List<InputDef> createHouseholdInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        List<GridConnection> all = em.f_getAllGridConnections();
        // The whole "Privé geparkeerde autos" page hangs on driveway houses that actually own a car: without
        // them the private-parking fleet is empty, so all four rows would read 0 % over an empty denominator
        // with nothing to convert either way.
        if (hasPrivateParkedCars(getHouses(all))) {
            inputObjects.add(createHouseholdPrivateEVSlider());
            inputObjects.add(createHouseholdPrivateEVChargingAttitude());
            inputObjects.add(createHouseholdPrivateEVV2GCapabilitySlider());
            inputObjects.add(createHouseholdPrivateEVV2GActivationCheckbox());
        }
        // Gated like the vehicle-class sliders below: no chargers in the dataset means no "Publieke
        // laadpalen" page, rather than a page of controls that cannot move anything.
        if (!getPublicChargers(all).isEmpty()) {
            inputObjects.addAll(createPublicChargerInputObjects(em));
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
                (m, gcs) -> HouseholdPrivateEVSlider.housePrivateEV_pct(getActiveHouses(gcs)),
                (m, v, gcs) -> HouseholdPrivateEVSlider.setVehiclesPrivateParking_pct(
                        m,
                        v,
                        getActiveHouses(gcs),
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
                (m, gcs) -> SmartChargingInput.chargingStrategyIndexHouseholdPrivateParking(
                        getActiveHouses(gcs),
                        CHARGING_OPTIONS
                ),
                (m, v, gcs) -> SmartChargingInput.setChargingAttitude(
                        m,
                        attitudeForIndex((int) v, false),
                        getActiveHouses(gcs)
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
                (m, gcs) -> V2GInputs.evV2GCapable_pct(getActiveHouses(gcs)),
                (m, v, gcs) -> V2GInputs.setV2GEVCapabilities_pct(
                        m,
                        v,
                        getActiveHouses(gcs),
                        m.orderedCollections.orderedVehiclesPrivateParking
                ),
                null
        );
    }

    private InputDef createHouseholdPrivateEVV2GActivationCheckbox() {
        return new InputDef("household_v2g_private_active", "Activeer V2G", "mob_households1", 0, InputType.CHECKBOX, (m, gcs) -> V2GInputs.v2gActivePrivateParking(getActiveHouses(gcs)), (m, v, gcs) -> V2GInputs.activateV2G(m, v != 0, getActiveHouses(gcs)));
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
                (m, gcs) -> PublicChargerSlider.publicChargerActive_pct(getPublicChargers(gcs)),
                (m, v, gcs) -> PublicChargerSlider.setPublicChargers_pct(
                        m,
                        v,
                        getPublicChargers(gcs),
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
                (m, gcs) -> SmartChargingInput.chargingStrategyIndexPublicChargers(
                        getPublicChargers(gcs),
                        CHARGING_OPTIONS
                ),
                    (m, v, gcs) -> {
                        // The reader reports the sentinel index for "Gevarieerd", a state you can read but not set;
                        // attitudeForIndex maps it to null and f_addChargingManagement would throw on it.
                        OL_ChargingAttitude attitude = attitudeForIndex((int) v, true);
                        if (attitude != null) {
                            SmartChargingInput.setChargingAttitude(m, attitude, getPublicChargers(gcs));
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
                (m, gcs) -> V2GInputs.chargerV1GCapable_pct(getPublicChargers(gcs)),
                (m, v, gcs) -> V2GInputs.setV1GChargerCapabilities_pct(
                        m,
                        v,
                        getPublicChargers(gcs),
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
                (m, gcs) -> V2GInputs.chargerV2GCapable_pct(getPublicChargers(gcs)),
                (m, v, gcs) -> V2GInputs.setV2GChargerCapabilities_pct(
                        m,
                        v,
                        getPublicChargers(gcs),
                        m.orderedCollections.orderedV2GChargers
                ),
                null
        );
    }

    private InputDef createPublicChargerV2GActivationCheckbox() {
        return new InputDef("household_v2g_chargers_active", "Activeer V2G", "mob_households2", 0, InputType.CHECKBOX, (m, gcs) -> V2GInputs.v2gActiveChargers(getPublicChargers(gcs)), // Over ALL chargers, not just the active ones: the source reads f_getAll... here where the two
        // capability sliders above read f_getActive...
        (m, v, gcs) -> V2GInputs.activateV2G(m, v != 0, getPublicChargers(gcs)));
    }

    private List<InputDef> createCompanyInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        List<InputDef> companyVehicleTypeSliders = createCompanyVehicleTypeSliders(em);
        inputObjects.addAll(companyVehicleTypeSliders);
        return inputObjects;
    }

    private List<InputDef> createCompanyVehicleTypeSliders(EnergyModel em) {
        // One vehicle class, one condition: a project whose companies own no truck serves no truck sliders.
        List<GCUtility> all = getCompanies(em.f_getAllGridConnections());
        List<InputDef> sliders = new ArrayList<>();
        if (hasCompanyVehicles(all, OL_VehicleType.CAR)) {
            sliders.addAll(createCompanyCarSliders());
        }
        if (hasCompanyVehicles(all, OL_VehicleType.VAN)) {
            sliders.addAll(createCompanyVanSliders());
        }
        if (hasCompanyVehicles(all, OL_VehicleType.TRUCK)) {
            sliders.addAll(createCompanyTruckSliders());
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
                (m, gcs) -> VehicleMixSliders.vehicleMix_pct(
                        m,
                        getActiveCompanies(gcs),
                        OL_VehicleType.CAR,
                        OL_EnergyCarriers.PETROLEUM_FUEL
                ),
                (m, v, gcs) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        getActiveCompanies(gcs),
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
                (m, gcs) -> VehicleMixSliders.vehicleMix_pct(
                        m,
                        getActiveCompanies(gcs),
                        OL_VehicleType.CAR,
                        OL_EnergyCarriers.ELECTRICITY
                ),
                (m, v, gcs) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        getActiveCompanies(gcs),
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
                (m, gcs) -> VehicleMixSliders.vehicleMix_pct(
                        m,
                        getActiveCompanies(gcs),
                        OL_VehicleType.CAR,
                        OL_EnergyCarriers.HYDROGEN
                ),
                (m, v, gcs) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        getActiveCompanies(gcs),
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
                (m, gcs) -> VehicleMixSliders.vehicleMix_pct(
                        m,
                        getActiveCompanies(gcs),
                        OL_VehicleType.VAN,
                        OL_EnergyCarriers.PETROLEUM_FUEL
                ),
                (m, v, gcs) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        getActiveCompanies(gcs),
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
                (m, gcs) -> VehicleMixSliders.vehicleMix_pct(
                        m,
                        getActiveCompanies(gcs),
                        OL_VehicleType.VAN,
                        OL_EnergyCarriers.ELECTRICITY
                ),
                (m, v, gcs) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        getActiveCompanies(gcs),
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
                (m, gcs) -> VehicleMixSliders.vehicleMix_pct(
                        m,
                        getActiveCompanies(gcs),
                        OL_VehicleType.TRUCK,
                        OL_EnergyCarriers.PETROLEUM_FUEL
                ),
                (m, v, gcs) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        getActiveCompanies(gcs),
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
                (m, gcs) -> VehicleMixSliders.vehicleMix_pct(
                        m,
                        getActiveCompanies(gcs),
                        OL_VehicleType.TRUCK,
                        OL_EnergyCarriers.ELECTRICITY
                ),
                (m, v, gcs) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        getActiveCompanies(gcs),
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
                (m, gcs) -> VehicleMixSliders.vehicleMix_pct(
                        m,
                        getActiveCompanies(gcs),
                        OL_VehicleType.TRUCK,
                        OL_EnergyCarriers.HYDROGEN
                ),
                (m, v, gcs) -> VehicleMixSliders.setVehicleMix_pct(
                        m,
                        v,
                        getActiveCompanies(gcs),
                        OL_VehicleType.TRUCK,
                        OL_EnergyCarriers.HYDROGEN
                ),
                null
        );
    }

    public InputDef createCompanySmartChargingCheckbox() {
        return new InputDef("company_spread_charging", "Slim laden bedrijfs-EVs", "mob_companies1", 0, InputType.CHECKBOX, (m, gcs) -> SmartChargingInput.companySmartChargingOn(getActiveCompanies(gcs)), (m, v, gcs) -> SmartChargingInput.setChargingAttitude(
                m,
                v != 0 ? OL_ChargingAttitude.MAX_POWER : OL_ChargingAttitude.SIMPLE,
                getActiveCompanies(gcs)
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
                (m, gcs) -> MobilityReductionIncreaseSlider.transportSavings_pct(getActiveCompanies(gcs)),
                (m, v, gcs) -> MobilityReductionIncreaseSlider.setMobilityDemandReduction_pct(
                        m,
                        v,
                        getActiveCompanies(gcs)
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
