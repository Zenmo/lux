package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_VehicleType;
import energy.lux.loader.temporary.LoaderRandom;
import static energy.lux.uiservices.inputs.GridConnectionFilters.*;
import energy.lux.uiservices.engineinterfaces.mobility.companies.*;
import energy.lux.uiservices.engineinterfaces.mobility.households.*;
import energy.lux.uiservices.engineinterfaces.mobility.region.*;
import java.util.ArrayList;
import java.util.List;

public class MobilityInputs {
    /// List of Input Objects
    private List<InputDef> inputObjects;
    private static final long PRIVATE_PARKING_RNG_SEED = 20240701L;
    LoaderRandom privateParkingSliderRng;

    public MobilityInputs(EnergyModel em) {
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
        inputObjects.add(new RegionHouseholdMobilitySavingsSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionHouseholdElectricCarsSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionHouseholdFossilCarsSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionCompanyMobilitySavingsSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionCompanyElectricVehiclesSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionCompanyHydrogenVehiclesSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionCompanyFossilVehiclesSlider().getInputDefWithDescriptions());
        return inputObjects;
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
