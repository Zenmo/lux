package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_VehicleType;
import energy.lux.inputs.MobilitySliderIds;
import energy.lux.loader.temporary.LoaderRandom;
import static energy.lux.uiservices.inputs.GridConnectionFilters.*;
import energy.lux.uiservices.engineinterfaces.mobility.*;
import java.util.ArrayList;
import java.util.List;

public class MobilityInputs {
    /// List of Input Objects
    private List<InputDef> inputObjects;
    private static final long PRIVATE_PARKING_RNG_SEED = 20240701L;
    LoaderRandom privateParkingSliderRng;

    MobilityInputs(EnergyModel em) {
        if (!em.Houses.isEmpty()) {
            this.privateParkingSliderRng = new LoaderRandom.Seeded(PRIVATE_PARKING_RNG_SEED);
        }
        this.inputObjects = createDefaultInputObjects(em);
    }

    public List<InputDef> getInputObjects() {
        return this.inputObjects;
    }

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
            inputObjects.add(new HouseholdPrivateEVSlider(this.privateParkingSliderRng).getInputDefWithDescriptions());
            inputObjects.add(new HouseholdPrivateEVChargingAttitudeDropdown().getInputDefWithDescriptions());
            inputObjects.add(new HouseholdPrivateEVV2GCapabilitySlider().getInputDefWithDescriptions());
            inputObjects.add(new HouseholdPrivateEVV2GActivationCheckbox().getInputDefWithDescriptions());
        }
        // Gated like the vehicle-class sliders below: no chargers in the dataset means no "Publieke
        // laadpalen" page, rather than a page of controls that cannot move anything.
        if (!getPublicChargers(all).isEmpty()) {
            inputObjects.addAll(createPublicChargerInputObjects(em));
        }
        return inputObjects;
    }

    /// The "Publieke laadpalen" page (mob_households2). The whole charger pool is read, active and paused
    /// alike: the first slider below is what decides which of them are active, and the other four count over
    /// the active subset.
    private List<InputDef> createPublicChargerInputObjects(EnergyModel em) {
        List<InputDef> inputObjects = new ArrayList<>();
        inputObjects.add(new PublicChargerSlider().getInputDefWithDescriptions());
        inputObjects.add(new PublicChargerChargingAttitudeDropdown().getInputDefWithDescriptions());
        inputObjects.add(new PublicChargerV1GCapabilitySlider().getInputDefWithDescriptions());
        inputObjects.add(new PublicChargerV2GCapabilitySlider().getInputDefWithDescriptions());
        inputObjects.add(new PublicChargerV2GActivationCheckbox().getInputDefWithDescriptions());
        return inputObjects;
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
        sliders.add(new CompanyPetroleumCarSlider().getInputDefWithDescriptions());
        sliders.add(new CompanyElectricCarSlider().getInputDefWithDescriptions());
        sliders.add(new CompanyHydrogenCarSlider().getInputDefWithDescriptions());
        return sliders;
    }

    private List<InputDef> createCompanyVanSliders() {
        List<InputDef> sliders = new ArrayList<>();
        sliders.add(new CompanyPetroleumVanSlider().getInputDefWithDescriptions());
        sliders.add(new CompanyElectricVanSlider().getInputDefWithDescriptions());
        return sliders;
    }

    private List<InputDef> createCompanyTruckSliders() {
        List<InputDef> sliders = new ArrayList<>();
        sliders.add(new CompanyPetroleumTruckSlider().getInputDefWithDescriptions());
        sliders.add(new CompanyElectricTruckSlider().getInputDefWithDescriptions());
        sliders.add(new CompanyHydrogenTruckSlider().getInputDefWithDescriptions());
        return sliders;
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
}
