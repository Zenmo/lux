package energy.lux.loader;

import energy.lux.model.*;

import com.anylogic.engine.TextFile;
import com.anylogic.engine.Utilities;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static com.anylogic.engine.UtilitiesCollection.findAll;

import com.zenmo.zummon.companysurvey.Survey;
import com.zenmo.zummon.companysurvey.Address;
import com.zenmo.zummon.companysurvey.PandID;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

import energy.lux.model.*;
import org.apache.commons.lang3.tuple.Triple;

/**
 * House creation and the house electricity / PV / car chain: the {@code f_createHouses} block of the loader.
 * Lifted out of {@link HeadlessLoader} unchanged (issue #10).
 *
 * <p><b>Where the name comes from:</b> the AnyLogic function {@code f_createHouses}
 * (_alp/Agents/Zero_Loader/Code/Functions.xml) and the canvas group labelled "Create Houses"
 * (_alp/Agents/Zero_Loader/Levels/Level.level.xml).
 *
 * <p>Pure move: every member below is byte-identical to the text it had in {@code HeadlessLoader}, apart from
 * the {@code loader.} qualifier on state that stayed behind. Rename freely.
 */
final class CreateHouses {

    private final HeadlessLoader loader;

    CreateHouses(HeadlessLoader loader) {
        this.loader = loader;
    }

    // ------------------------------------------------------------------ houses (f_createHouses)

    /**
     * f_createHouses (Functions.java:3378), electricity-only. Iterates c_houseBuilding_data (empty for
     * BUSINESSPARK's 2-way split -> faithful no-op there; filled for Demo_Woonwijk's 3-way woonfunctie split).
     * Per house: build the GCHouse + owner ("Woonhuis"+i), the pand/PBL/label/connection/address/location/PV
     * metadata, then attach the electricity + PV + car assets via {@link #f_addEnergyAssetsToHouses}. A post-loop
     * PV-potential backfill fills the slider metadata from roof surface. GIS building creation/styling and the
     * zero_Interface legend are stripped (client-side); the {@code p_roofSurfaceArea_m2 = polygon_area_m2}
     * assignment is KEPT (the backfill needs it) — headless has no pop_GIS_Buildings so the source's
     * new-building branch always fires, making the assignment unconditional here (equivalent).
     */
    void createHouses() {
        List<Building_data> buildingDataHouses = loader.buildingsInSubScope(loader.db.c_houseBuilding_data);
        int i = 0;

        if (buildingDataHouses.size() > 0) {
            // zero_Interface legend add stripped (client-side).
            f_calculateProbabilitiesForAdditionalCar(buildingDataHouses);   // precompute leftover-car probs
        }

        for (Building_data houseBuildingData : buildingDataHouses) {
            GCHouse GCH = loader.energyModel.add_Houses();
            GCH.energyModel = loader.energyModel;
            GCH.onCreate();                                                 // self-registers into c_gridConnections
            ConnectionOwner COH = loader.energyModel.add_pop_connectionOwners();
            COH.energyModel = loader.energyModel;
            COH.onCreate();

            GCH.p_gridConnectionID = houseBuildingData.address_id();
            GCH.p_ownerID = "Woonhuis" + Integer.toString(i);              // aanname: huiseigenaar is eigenbaas
            GCH.p_purposeBAG = houseBuildingData.purpose();

            // pand gegevens
            GCH.p_buildYear = houseBuildingData.build_year();
            GCH.p_eigenOprit = houseBuildingData.has_private_parking() != null ? houseBuildingData.has_private_parking() : false;

            // PBL heating: use_pbl_data is hardcoded false in the Woonwijk builder, so this never fires; kept
            // for structure fidelity. It feeds ONLY the (skipped) heat path — no electricity impact.
            boolean dataAvailablePBL = houseBuildingData.dwelling_type() != OL_PBL_DwellingType.UNKNOWN
                    && houseBuildingData.ownership_type() != OL_PBL_OwnershipType.UNKNOWN
                    && houseBuildingData.local_factor() != null
                    && houseBuildingData.regional_climate_correction_factor() != null;
            if (houseBuildingData.use_pbl_data() && dataAvailablePBL) {
                GCH.p_PBLParameters = new J_PBLParameters(houseBuildingData.dwelling_type(),
                        houseBuildingData.ownership_type(), houseBuildingData.insulation_label(),
                        houseBuildingData.local_factor(), houseBuildingData.regional_climate_correction_factor());
            }

            // Energy/insulation label. For Woonwijk energy_label + insulation_label are left null in the ingest
            // (heat-only fields; the J_PBLUtil enum-map is deferred with the heat run), so the else-branch fires:
            // f_estimateEnergyLabel(buildYear). Labels feed ONLY the skipped heat assets -> zero electricity
            // impact (a faithful-for-electricity reconstruction).
            if (houseBuildingData.energy_label() != null) {
                GCH.p_energyLabel = houseBuildingData.energy_label();
                GCH.p_insulationLabel = houseBuildingData.insulation_label() != null
                        ? houseBuildingData.insulation_label()
                        : OL_GridConnectionInsulationLabel.valueOf(GCH.p_energyLabel.toString());
            } else if (houseBuildingData.insulation_label() != null) {
                GCH.p_insulationLabel = houseBuildingData.insulation_label();
                GCH.p_energyLabel = OL_GridConnectionEnergyLabel.valueOf(GCH.p_insulationLabel.toString());
            } else {
                GCH.p_energyLabel = f_estimateEnergyLabel(GCH.p_buildYear);
                GCH.p_insulationLabel = OL_GridConnectionInsulationLabel.valueOf(GCH.p_energyLabel.toString());
            }

            // Connection data (contracted_capacity_kw null for Woonwijk -> fallback to avg house capacity 17.25).
            boolean gridConnectionCapacityKnown = houseBuildingData.contracted_capacity_kw() != null && houseBuildingData.contracted_capacity_kw() > 0;
            double gridConnectionCapacity_kW = gridConnectionCapacityKnown ? houseBuildingData.contracted_capacity_kw() : loader.avgc_data.p_avgHouseConnectionCapacity_kW;
            GCH.v_liveConnectionMetaData.setCapacities_kW(gridConnectionCapacity_kW, gridConnectionCapacity_kW, gridConnectionCapacity_kW);
            GCH.v_liveConnectionMetaData.setCapacitiesKnown(gridConnectionCapacityKnown, gridConnectionCapacityKnown, gridConnectionCapacityKnown);

            // Address + location (setLatLon is a compat no-op headless; GIS positioning is client-side).
            GCH.p_address = new J_Address(houseBuildingData.streetname(), houseBuildingData.house_number(),
                    houseBuildingData.house_letter(), houseBuildingData.house_addition(),
                    houseBuildingData.postalcode(), houseBuildingData.city());
            GCH.p_longitude = houseBuildingData.longitude();
            GCH.p_latitude = houseBuildingData.latitude();
            GCH.setLatLon(GCH.p_latitude, GCH.p_longitude);

            GCH.p_parentNodeElectricID = houseBuildingData.gridnode_id();

            COH.p_actorID = GCH.p_ownerID;
            COH.p_detailedCompany = false;
            GCH.p_owner = COH;

            // GIS building branch per source f_createHouses (Functions.java:3469-3483): first house in a pand
            // creates the GIS_Building and takes the full roof; every next house in the SAME pand routes through
            // f_connectGCToExistingBuilding, which redistributes the pand roof to roof/n over all its GCs. The
            // earlier headless strip ("no pop_GIS_Buildings") gave every shared-pand house the FULL roof ->
            // exactly n x too much PV after the backfill (+735.084945 MWh on Woonwijk-Huidige, 13 houses in 5
            // panden). Styling (source :3476-3479) stays stripped — presentation only.
            GIS_Building existingHouseBuilding = findFirst(loader.energyModel.pop_GIS_Buildings,
                    gisBuilding -> gisBuilding.p_id != null && gisBuilding.p_id.equals(houseBuildingData.building_id()));
            if (existingHouseBuilding == null) {
                loader.surveyCompanies.f_createGISBuilding(houseBuildingData, GCH);
                GCH.p_roofSurfaceArea_m2 = houseBuildingData.polygon_area_m2();
            } else {
                loader.surveyCompanies.f_connectGCToExistingBuilding(GCH, existingHouseBuilding, houseBuildingData);
            }

            GCH.p_floorSurfaceArea_m2 = houseBuildingData.address_floor_surface_m2();

            // PV metadata. Woonwijk leaves pv_installed_kwp/pv_potential_kwp null (builder comments them out) ->
            // initialPV_kW = 0, PVPotential_kW = null (backfilled below). No house PV asset is created.
            GCH.v_liveAssetsMetaData.initialPV_kW = houseBuildingData.pv_installed_kwp() != null ? houseBuildingData.pv_installed_kwp() : 0;
            GCH.v_liveAssetsMetaData.PVPotential_kW = GCH.v_liveAssetsMetaData.initialPV_kW > 0
                    ? GCH.v_liveAssetsMetaData.initialPV_kW : houseBuildingData.pv_potential_kwp();
            GCH.v_liveAssetsMetaData.PVOrientation = houseBuildingData.pv_orientation() != null
                    ? houseBuildingData.pv_orientation() : loader.avgc_data.p_defaultPVOrientation;

            f_addEnergyAssetsToHouses(GCH, houseBuildingData.electricity_consumption_kwhpa(),
                    houseBuildingData.gas_consumption_m3pa(), houseBuildingData.heating_type(), houseBuildingData.cooking_type());

            i++;
        }

        // PV-potential backfill (after all houses built, so roof surface is distributed correctly).
        for (GCHouse GCH : loader.energyModel.Houses) {
            if (GCH.v_liveAssetsMetaData.PVPotential_kW == null) {
                GCH.v_liveAssetsMetaData.PVPotential_kW =
                        GCH.p_roofSurfaceArea_m2 * loader.avgc_data.p_avgRatioRoofPotentialPV * loader.avgc_data.p_avgPVPower_kWpm2;
            }
        }
    }

    /**
     * f_addEnergyAssetsToHouses (Functions.java:3504), full source order elec -&gt; heat -&gt; PV -&gt; cars.
     * Adds the base electricity demand profile (when the parent grid node has NO_PROFILE — true for all Woonwijk
     * nodes, HAS_PROFILE=false), then the heat/DHW/cooking attach (f_addHeatAssetsToHouses — Phase 2b), then PV
     * (KEEP), then cars (KEEP, gated on the household-trips CSV). For Woonwijk electricityDemand_kwhpa is
     * populated per-house from the DB, so the uniform(2479±1000) fallback is not hit (but is ported faithfully).
     */
    private void f_addEnergyAssetsToHouses(GCHouse house, Double electricityDemand_kwhpa, Double gasDemand_m3pa,
                                           OL_GridConnectionHeatingType heatingType, OL_HouseholdCookingMethod cookingType) {
        GridNode gn = findFirst(loader.energyModel.pop_gridNodes, x -> x.p_gridNodeID.equals(house.p_parentNodeElectricID));
        if (gn.p_profileType == OL_GridNodeProfileLoaderType.NO_PROFILE) {
            if (electricityDemand_kwhpa == null) {
                electricityDemand_kwhpa = loader.random.uniform(
                        loader.avgc_data.p_avgHouseElectricityConsumption_kWh_yr - loader.avgc_data.p_maxAvgHouseElectricityConsumptionOffset_kWhpa,
                        loader.avgc_data.p_avgHouseElectricityConsumption_kWh_yr + loader.avgc_data.p_maxAvgHouseElectricityConsumptionOffset_kWhpa);
            }
            loader.surveyCompanies.f_addElectricityDemandProfile(house, electricityDemand_kwhpa, null, false, "default_house_electricity_demand_fr");
        }

        // Add heating assets: spaceheating, DHW and cooking (Phase 2b — un-short-circuited). This draws MANY
        // LoaderRandom values (residents + heating preferences, plus conditional cooking/insulation) BEFORE the
        // car chain, in the RNG-correct source position (elec -> heat -> PV -> cars, Functions.java:3506-3526),
        // which shifts the seeded EV/car allocation vs the old electricity-only run: self-consistent + balance-
        // closing, but not yet AnyLogic-bit-equal (manifest replay waits on the golden master).
        loader.heatAssets.f_addHeatAssetsToHouses(house, gasDemand_m3pa, heatingType, cookingType);

        f_addPVToHouses(house, gn);

        if (loader.vehicleMobilityAvailable()) {
            f_addCarsToHouses(house);
        } else {
            // INPUT-DATA GAP (documented): the car chain creates per-vehicle trip trackers from the
            // household-trips CSV (data_Generic/AlbatrossProcessedVehicleTrips.csv), which is NOT in the
            // extracted repo (empty data_Generic; the compat TextFile is a stub). Without it the engine trip
            // tracker throws on empty trips, so vehicle creation is skipped for now: the house carries its base
            // electricity + PV load, but NO EV charging / petroleum mobility. See vehicleMobilityAvailable.
            loader.houseCarSkips++;
        }
    }

    /** f_addPVToHouses (Functions.java:5144). Woonwijk houses have initialPV_kW = 0 (no installed PV), so no PV
     *  asset is created; ported faithfully (the INCLUDE_PV/NET_LOAD zero-out never bites — NO_PROFILE nodes). */
    private void f_addPVToHouses(GCHouse house, GridNode gn) {
        double installedRooftopSolar_kW = house.v_liveAssetsMetaData.initialPV_kW != null ? house.v_liveAssetsMetaData.initialPV_kW : 0;
        OL_PVOrientation pvOrientation = house.v_liveAssetsMetaData.PVOrientation;
        if (gn.p_profileType == OL_GridNodeProfileLoaderType.INCLUDE_PV || gn.p_profileType == OL_GridNodeProfileLoaderType.NET_LOAD) {
            installedRooftopSolar_kW = 0;
        }
        if (installedRooftopSolar_kW > 0) {
            loader.addPVProductionAsset(house, "Residential Solar", installedRooftopSolar_kW, pvOrientation);
        }
    }

    /**
     * f_addCarsToHouses (Functions.java:4419). amountOfOwnedCars = floor(avgCars=1.1) + leftover-car Bernoulli;
     * per car, EV iff (private parking AND randomTrue(p_ratioEVHousePersonalCars=0.05)) else petroleum. EVs get
     * SIMPLE charging management. Both car types create an engine-side trip tracker (uniform_discr(0,200) +
     * rejection loop) from the household-trips CSV. Only reached when {@link #vehicleMobilityAvailable()} — see
     * the gap note in f_addEnergyAssetsToHouses. Petroleum cars add NO electric load (PETROLEUM carrier).
     */
    private void f_addCarsToHouses(GCHouse house) {
        double probabilityForLeftOverCar = house.p_eigenOprit ? loader.v_probabilityForAdditionalCar_privateParking : loader.v_probabilityForAdditionalCar_publicParking;
        int amountOfOwnedCars = (int) Math.floor(loader.avgc_data.p_avgNrOfCarsPerHouse) + (loader.random.randomTrue(probabilityForLeftOverCar) ? 1 : 0);

        for (int i = 0; i < amountOfOwnedCars; i++) {
            double tripTrackerScaling = 1;
            if (i > 0) {                                                    // 2+ cars: smaller avg travel distance
                tripTrackerScaling *= loader.avgc_data.p_avgAnnualTravelDistanceSecondVSFirstCar_fr;
            }
            if (house.p_eigenOprit) {                                      // oprit -> chance to start with EV
                if (loader.random.randomTrue(loader.avgc_data.p_ratioEVHousePersonalCars)) { // = agent p_shareOfElectricVehicleOwnership
                    J_EAEV ev = loader.chargingStations.f_addElectricVehicle(house, OL_VehicleType.CAR, true, 0, 0);
                    ev.getTripTracker().setAnnualDistance_km(ev.getTripTracker().getAnnualDistance_km() * tripTrackerScaling);
                    if (house.f_getCurrentChargingType() == OL_ChargingAttitude.NONE) {
                        house.f_addChargingManagement(OL_ChargingAttitude.SIMPLE);
                    }
                } else {
                    J_EAFuelVehicle petroleumFuelVehicle = f_addPetroleumFuelVehicle(house, OL_VehicleType.CAR, true, 0);
                    petroleumFuelVehicle.getTripTracker().setAnnualDistance_km(petroleumFuelVehicle.getTripTracker().getAnnualDistance_km() * tripTrackerScaling);
                }
            } else {
                J_EAFuelVehicle petroleumFuelVehicle = f_addPetroleumFuelVehicle(house, OL_VehicleType.CAR, true, 0);
                petroleumFuelVehicle.getTripTracker().setAnnualDistance_km(petroleumFuelVehicle.getTripTracker().getAnnualDistance_km() * tripTrackerScaling);
            }
        }
    }

    /** f_addPetroleumFuelVehicle (Functions.java:1352) -> J_EAFuelVehicle (PETROLEUM_FUEL carrier, no electric
     *  load). CAR consumption = roundToDecimal(uniform(0.7,1.3),2) * p_avgGasolineConsumptionCar_kWhpkm. */
    J_EAFuelVehicle f_addPetroleumFuelVehicle(GridConnection parentGC, OL_VehicleType vehicleType,
                                                      Boolean isDefaultVehicle, double annualTravelDistance_km) {
        double energyConsumption_kWhpkm = 0;
        double vehicleScaling = 1.0;
        switch (vehicleType) {
            case CAR:
                energyConsumption_kWhpkm = Utilities.roundToDecimal(loader.random.uniform(0.7, 1.3), 2) * loader.avgc_data.p_avgGasolineConsumptionCar_kWhpkm;
                break;
            case VAN:
                energyConsumption_kWhpkm = loader.avgc_data.p_avgDieselConsumptionVan_kWhpkm;
                break;
            case TRUCK:
                energyConsumption_kWhpkm = loader.avgc_data.p_avgDieselConsumptionTruck_kWhpkm;
                break;
            default:
                break;
        }
        J_EAFuelVehicle petroleumFuelVehicle = new J_EAFuelVehicle(parentGC, energyConsumption_kWhpkm,
                loader.energyModel.p_timeParameters, vehicleScaling, vehicleType, null, OL_EnergyCarriers.PETROLEUM_FUEL);
        if (!isDefaultVehicle && annualTravelDistance_km > loader.avgc_data.p_minAnnualTravelDistanceSurveyVehicle_km) {
            petroleumFuelVehicle.getTripTracker().setAnnualDistance_km(annualTravelDistance_km);
        } else if (vehicleType == OL_VehicleType.VAN) {
            petroleumFuelVehicle.getTripTracker().setAnnualDistance_km(loader.avgc_data.p_avgAnnualTravelDistanceVan_km);
        }
        return petroleumFuelVehicle;
    }

    /**
     * f_calculateProbabilitiesForAdditionalCar (Functions.java:4453): the two leftover-car probabilities
     * (private/public parking), precomputed once over all house buildings. FAITHFUL BUG kept: on an empty
     * private- or public-parking category the division is by zero -> NaN (not guarded). For Woonwijk both
     * categories are non-empty (mixed PRIVATE_PARKING), so the NaN case does not arise here.
     */
    private void f_calculateProbabilitiesForAdditionalCar(List<Building_data> buildingDataHouses) {
        int totalNumberOfHouses = 0;
        int numberOfHousesPrivateParking = 0;
        for (Building_data houseBuildingData : buildingDataHouses) {
            totalNumberOfHouses++;
            if (houseBuildingData.has_private_parking() != null && houseBuildingData.has_private_parking()) {
                numberOfHousesPrivateParking++;
            }
        }
        int totalCars = Utilities.roundToInt(loader.avgc_data.p_avgNrOfCarsPerHouse * totalNumberOfHouses);
        int numberOfHousesPublicParking = totalNumberOfHouses - numberOfHousesPrivateParking;
        int baseCars = (int) Math.floor(loader.avgc_data.p_avgNrOfCarsPerHouse);
        int leftOverCars = totalCars - baseCars * totalNumberOfHouses;
        int leftOverForPrivateParking = Math.min(leftOverCars, numberOfHousesPrivateParking);
        int leftOverForPublicParking = Math.max(0, leftOverCars - leftOverForPrivateParking);
        loader.v_probabilityForAdditionalCar_privateParking = ((double) leftOverForPrivateParking) / numberOfHousesPrivateParking;
        loader.v_probabilityForAdditionalCar_publicParking = ((double) leftOverForPublicParking) / numberOfHousesPublicParking;
    }

    /** f_estimateEnergyLabel (Functions.java:4976): buildYear -> label (&lt;1980 D, &lt;1996 C, &lt;2008 B, else A). */
    private OL_GridConnectionEnergyLabel f_estimateEnergyLabel(int constructionYear) {
        if (constructionYear < 1980) return OL_GridConnectionEnergyLabel.D;
        else if (constructionYear < 1996) return OL_GridConnectionEnergyLabel.C;
        else if (constructionYear < 2008) return OL_GridConnectionEnergyLabel.B;
        else return OL_GridConnectionEnergyLabel.A;
    }
}
