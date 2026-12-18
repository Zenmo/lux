package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_VehicleType;
import energy.lux.loader.temporary.LoaderRandom;
import static energy.lux.uiservices.inputs.GridConnectionFilters.*;
import energy.lux.uiservices.engineinterfaces.mobility.VehicleMixUtil;
import energy.lux.uiservices.engineinterfaces.mobility.companies.*;
import energy.lux.uiservices.engineinterfaces.mobility.households.*;
import energy.lux.uiservices.engineinterfaces.mobility.region.*;
import java.util.ArrayList;
import java.util.List;

public class MobilityInputsFactory {
    private static final long PRIVATE_PARKING_RNG_SEED = 20240701L;

    public MobilityInputs create(EnergyModel em) {
        // Created per call: the factory is reused across sessions, the RNG must not be.
        LoaderRandom privateParkingSliderRng = em.Houses.isEmpty() ? null : new LoaderRandom.Seeded(PRIVATE_PARKING_RNG_SEED);
        List<GridConnection> all = em.f_getAllGridConnections();

        List<InputDefDefault> inputObjects = new ArrayList<>();
        if (!getHouses(all).isEmpty()) {
            inputObjects.addAll(createHouseholdInputObjects(em, privateParkingSliderRng));
        }
        if (!getCompanies(all).isEmpty()) {
            inputObjects.addAll(createCompanyInputObjects());
        }
        if (!getNeighborhoods(all).isEmpty()) {
            inputObjects.addAll(createRegionInputObjects());
        }
        return new MobilityInputs(inputObjects);
    }

    protected List<InputDefDefault> createRegionInputObjects() {
        List<InputDefDefault> inputObjects = new ArrayList<>();
        inputObjects.add(new RegionHouseholdMobilitySavingsSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionHouseholdElectricCarsSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionHouseholdFossilCarsSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionCompanyMobilitySavingsSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionCompanyElectricVehiclesSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionCompanyHydrogenVehiclesSlider().getInputDefWithDescriptions());
        inputObjects.add(new RegionCompanyFossilVehiclesSlider().getInputDefWithDescriptions());
        return inputObjects;
    }

    protected List<InputDefDefault> createHouseholdInputObjects(EnergyModel em, LoaderRandom privateParkingSliderRng) {
        List<InputDefDefault> inputObjects = new ArrayList<>();
        List<GridConnection> all = em.f_getAllGridConnections();
        // The whole "Privé geparkeerde autos" page hangs on driveway houses that actually own a car: without
        // them the private-parking fleet is empty, so all four rows would read 0 % over an empty denominator
        // with nothing to convert either way.
        if (hasPrivateParkedCars(getHouses(all))) {
            inputObjects.add(new HouseholdPrivateEVSlider(privateParkingSliderRng).getInputDefWithDescriptions());
            inputObjects.add(new HouseholdPrivateEVChargingAttitudeDropdown().getInputDefWithDescriptions());
            inputObjects.add(new HouseholdPrivateEVV2GActivationCheckbox().getInputDefWithDescriptions());
            inputObjects.add(new HouseholdPrivateEVV2GCapabilitySlider().getInputDefWithDescriptions());
        }
        // Gated like the vehicle-class sliders below: no chargers in the dataset means no "Publieke
        // laadpalen" page, rather than a page of controls that cannot move anything.
        if (!getPublicChargers(all).isEmpty()) {
            inputObjects.addAll(createPublicChargerInputObjects());
        }
        return inputObjects;
    }

    /// The "Publieke laadpalen" page (mob_households2). The whole charger pool is read, active and paused
    /// alike: the first slider below is what decides which of them are active, and the other four count over
    /// the active subset.
    protected List<InputDefDefault> createPublicChargerInputObjects() {
        List<InputDefDefault> inputObjects = new ArrayList<>();
        inputObjects.add(new PublicChargerSlider().getInputDefWithDescriptions());
        inputObjects.add(new PublicChargerChargingAttitudeDropdown().getInputDefWithDescriptions());
        inputObjects.add(new PublicChargerV1GCapabilitySlider().getInputDefWithDescriptions());
        inputObjects.add(new PublicChargerV2GActivationCheckbox().getInputDefWithDescriptions());
        inputObjects.add(new PublicChargerV2GCapabilitySlider().getInputDefWithDescriptions());
        return inputObjects;
    }

    // Always created, because a company dashboard can add vehicles later. A page only shows while the companies
    // in scope own vehicles it can act on.
    protected List<InputDefDefault> createCompanyInputObjects() {
        List<InputDefDefault> inputObjects = new ArrayList<>();
        inputObjects.add(shownWithFleet(new CompanySmartChargingCheckbox().getInputDefWithDescriptions(), null));
        inputObjects.add(shownWithFleet(new CompanyMobilityReductionSlider().getInputDefWithDescriptions(), null));
        for (InputDefDefault d : createCompanyCarSliders()) {
            inputObjects.add(shownWithFleet(d, OL_VehicleType.CAR));
        }
        for (InputDefDefault d : createCompanyVanSliders()) {
            inputObjects.add(shownWithFleet(d, OL_VehicleType.VAN));
        }
        for (InputDefDefault d : createCompanyTruckSliders()) {
            inputObjects.add(shownWithFleet(d, OL_VehicleType.TRUCK));
        }
        return inputObjects;
    }

    protected static InputDefDefault shownWithFleet(InputDefDefault d, OL_VehicleType type) {
        return d.withShown((m, gcs) -> VehicleMixUtil.fleetSize(m, getActiveCompanies(gcs), type) > 0);
    }

    protected List<InputDefDefault> createCompanyCarSliders() {
        List<InputDefDefault> sliders = new ArrayList<>();
        sliders.add(new CompanyPetroleumCarSlider().getInputDefWithDescriptions());
        sliders.add(new CompanyElectricCarSlider().getInputDefWithDescriptions());
        sliders.add(new CompanyHydrogenCarSlider().getInputDefWithDescriptions());
        return sliders;
    }

    protected List<InputDefDefault> createCompanyVanSliders() {
        List<InputDefDefault> sliders = new ArrayList<>();
        sliders.add(new CompanyPetroleumVanSlider().getInputDefWithDescriptions());
        sliders.add(new CompanyElectricVanSlider().getInputDefWithDescriptions());
        return sliders;
    }

    protected List<InputDefDefault> createCompanyTruckSliders() {
        List<InputDefDefault> sliders = new ArrayList<>();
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
}
