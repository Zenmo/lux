package energy.lux.loader.gridconnectionbuilders;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

import com.anylogic.engine.*;
import energy.lux.engine.*;
import energy.lux.engine.actors.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gis.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.optionlists.*;
import energy.lux.loader.EnergyAssetCreator;
import energy.lux.loader.GISBuilder;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.loader.utils.PBLUtil;
import energy.lux.loader.datarecords.*;
import java.util.*;

/**
 * The house GridConnection branch of the loader: one {@link GCHouse} per c_houseBuilding_data row with its
 * electricity, residential heat/DHW/cooking, PV and car assets.
 *
 * <p><b>RNG:</b> the house chain is the heaviest loader-side draw consumer (gas fallback, residents, cooking,
 * heating preferences, building model, the leftover-car Bernoulli and every car's trip tracker). Source draw
 * order is elec → heat → PV → cars and must not be reordered.
 *
 * <p>The shared machinery (GIS building link, electricity-demand profile, building heat model, hot-water and
 * cooking assets, the heat-asset and vehicle creators) is handed in by the loader as arguments and threaded
 * down to the helpers, so the ported bodies keep their original semantics and their AnyLogic line references.
 *
 * <p><b>NOT PORTED (PBL residential demand):</b> {@code f_getPBLObject_spaceHeatingAndResidents},
 * {@code f_getSpaceHeatingDemand_PBL_kWh}, {@code f_getNumberOfResidents_PBL} and
 * {@code f_getPBLObject_DHWAndCooking} have no headless implementation — Woonwijk hardcodes
 * {@code use_pbl_data=false}, so {@code house.p_PBLParameters} is always null and the PBL branch in
 * {@link #f_addHeatAssetsToHouses} throws instead of computing. They are deferred with the PBL run; the throw
 * in that branch is where they would be called.
 *
 * <p><i>PORT-DOC (bucket B) — written for the lux2 port, not AnyLogic-era text.</i>
 */
public class HouseBuilder {

    //Counters for debugging and tuning
    private double totalSpaceHeatDemand_kwhpa;

    // f_calculateProbabilitiesForAdditionalCar outputs (Zero_Loader.Variables): the per-house leftover-car
    // probabilities, precomputed once over all house buildings, then read per-house by f_addCarsToHouses.
    private double v_probabilityForAdditionalCar_privateParking;
    private double v_probabilityForAdditionalCar_publicParking;

    public HouseBuilder() {
    }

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
    public void f_createHouses(List<BuildingData> buildingDataHouses, EnergyModel energyModel,
                               EnergyAssetCreator energyAssetCreator, GISBuilder gisBuilder,
                               J_AVGC_data avgc_data, LoaderRandom random,
                               List<PBLSpaceHeatingAndResidentsData> spaceHeatingAndResidentsLookupTablePBL,
                               List<PBLDHWAndCookingData> DHWAndCookingLookupTablePBL, Map<Integer, List<DHWProfileData>> map_nrOfResidentsToDHWProfiles_data) {
        int i = 0;

        if (buildingDataHouses.size() > 0) {
            // zero_Interface legend add stripped (client-side).
            f_calculateProbabilitiesForAdditionalCar(buildingDataHouses, avgc_data);   // precompute leftover-car probs
        }

        for (BuildingData houseBuildingData : buildingDataHouses) {
            GCHouse GCH = energyModel.add_Houses();
            GCH.energyModel = energyModel;
            GCH.onCreate();                                                 // self-registers into c_gridConnections
            ConnectionOwner COH = energyModel.add_pop_connectionOwners();
            COH.energyModel = energyModel;
            COH.onCreate();

            GCH.p_gridConnectionID = houseBuildingData.address_id();
            GCH.p_annotation = houseBuildingData.annotation();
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
            // (heat-only fields; the PBLUtil enum-map is deferred with the heat run), so the else-branch fires:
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
            double gridConnectionCapacity_kW = gridConnectionCapacityKnown ? houseBuildingData.contracted_capacity_kw() : avgc_data.avgHouseConnectionCapacity_kW();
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
            GCH.v_scenarioMetaData.heatNodeID = houseBuildingData.heatnode_id();

            COH.p_actorID = GCH.p_ownerID;
            COH.p_detailedCompany = false;
            GCH.p_owner = COH;

            // GIS building branch per source f_createHouses (Functions.java:3469-3483): first house in a pand
            // creates the GIS_Building and takes the full roof; every next house in the SAME pand routes through
            // f_connectGCToExistingBuilding, which redistributes the pand roof to roof/n over all its GCs. The
            // earlier headless strip ("no pop_GIS_Buildings") gave every shared-pand house the FULL roof ->
            // exactly n x too much PV after the backfill (+735.084945 MWh on Woonwijk-Huidige, 13 houses in 5
            // panden). Styling (source :3476-3479) stays stripped — presentation only.
            GIS_Building existingHouseBuilding = findFirst(energyModel.pop_GIS_Buildings,
                    gisBuilding -> gisBuilding.p_id != null && gisBuilding.p_id.equals(houseBuildingData.building_id()));
            if (existingHouseBuilding == null) {
                gisBuilder.f_createGISBuilding(houseBuildingData, GCH, energyModel);
                GCH.p_roofSurfaceArea_m2 = houseBuildingData.polygon_area_m2();
            } else {
                gisBuilder.f_connectGCToExistingBuilding(GCH, existingHouseBuilding, houseBuildingData);
            }

            GCH.p_floorSurfaceArea_m2 = houseBuildingData.address_floor_surface_m2();

            // PV metadata. Woonwijk leaves pv_installed_kwp/pv_potential_kwp null (builder comments them out) ->
            // initialPV_kW = 0, PVPotential_kW = null (backfilled below). No house PV asset is created.
            GCH.v_scenarioMetaData.initialPV_kW = houseBuildingData.pv_installed_kwp() != null ? houseBuildingData.pv_installed_kwp() : 0;
            GCH.v_scenarioMetaData.PVPotential_kW = GCH.v_scenarioMetaData.initialPV_kW > 0
                    ? GCH.v_scenarioMetaData.initialPV_kW : houseBuildingData.pv_potential_kwp();
            GCH.v_scenarioMetaData.PVOrientation = houseBuildingData.pv_orientation() != null
                    ? houseBuildingData.pv_orientation() : avgc_data.defaultPVOrientation();

            f_addEnergyAssetsToHouses(GCH, houseBuildingData.electricity_consumption_kwhpa(),
                    houseBuildingData.gas_consumption_m3pa(), houseBuildingData.heating_type(), houseBuildingData.cooking_type(),
                    energyModel, energyAssetCreator, avgc_data, random,
                    spaceHeatingAndResidentsLookupTablePBL, DHWAndCookingLookupTablePBL, map_nrOfResidentsToDHWProfiles_data);

            i++;
        }

        // PV-potential backfill (after all houses built, so roof surface is distributed correctly).
        for (GCHouse GCH : energyModel.Houses) {
            if (GCH.v_scenarioMetaData.PVPotential_kW == null) {
                GCH.v_scenarioMetaData.PVPotential_kW =
                        GCH.p_roofSurfaceArea_m2 * avgc_data.avgRatioRoofPotentialPV() * avgc_data.avgPVPower_kWpm2();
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
    protected void f_addEnergyAssetsToHouses(GCHouse house, Double electricityDemand_kwhpa, Double gasDemand_m3pa,
                                          OL_GridConnectionHeatingType heatingType, OL_HouseholdCookingMethod cookingType,
                                          EnergyModel energyModel, EnergyAssetCreator energyAssetCreator,
                                          J_AVGC_data avgc_data, LoaderRandom random,
                                          List<PBLSpaceHeatingAndResidentsData> spaceHeatingAndResidentsLookupTablePBL,
                                          List<PBLDHWAndCookingData> DHWAndCookingLookupTablePBL, Map<Integer, List<DHWProfileData>> map_nrOfResidentsToDHWProfiles_data) {
        GridNode gn = findFirst(energyModel.pop_gridNodes, x -> x.p_gridNodeID.equals(house.p_parentNodeElectricID));
        if (gn.p_profileType == OL_GridNodeProfileLoaderType.NO_PROFILE) {
            if (electricityDemand_kwhpa == null) {
                double electricityOffset_kWhpa = Math.min(avgc_data.maxAvgHouseElectricityConsumptionOffset_kWhpa(), avgc_data.avgHouseElectricityConsumption_kWh_yr());
                electricityDemand_kwhpa = random.uniform(avgc_data.avgHouseElectricityConsumption_kWh_yr() - electricityOffset_kWhpa, avgc_data.avgHouseElectricityConsumption_kWh_yr() + electricityOffset_kWhpa);
            }
            energyAssetCreator.f_addElectricityDemandProfile(house, electricityDemand_kwhpa, null, false, "default_house_electricity_demand_fr", energyModel);
        }

        // Add heating assets: spaceheating, DHW and cooking (Phase 2b — un-short-circuited). This draws MANY
        // LoaderRandom values (residents + heating preferences, plus conditional cooking/insulation) BEFORE the
        // car chain, in the RNG-correct source position (elec -> heat -> PV -> cars, Functions.java:3506-3526),
        // which shifts the seeded EV/car allocation vs the old electricity-only run: self-consistent + balance-
        // closing, but not yet AnyLogic-bit-equal (manifest replay waits on the golden master).
        f_addHeatAssetsToHouses(house, gasDemand_m3pa, heatingType, cookingType, energyModel, energyAssetCreator, avgc_data, random, spaceHeatingAndResidentsLookupTablePBL, DHWAndCookingLookupTablePBL, map_nrOfResidentsToDHWProfiles_data);

        f_addPVToHouses(house, gn, energyModel, energyAssetCreator);

        f_addCarsToHouses(house, energyModel, energyAssetCreator, avgc_data, random);
    }

    /** f_addPVToHouses (Functions.java:5144). Woonwijk houses have initialPV_kW = 0 (no installed PV), so no PV
     *  asset is created; ported faithfully (the INCLUDE_PV/NET_LOAD zero-out never bites — NO_PROFILE nodes). */
    protected void f_addPVToHouses(GCHouse house, GridNode gn, EnergyModel energyModel, EnergyAssetCreator energyAssetCreator) {
        double installedRooftopSolar_kW = house.v_scenarioMetaData.initialPV_kW != null ? house.v_scenarioMetaData.initialPV_kW : 0;
        OL_PVOrientation pvOrientation = house.v_scenarioMetaData.PVOrientation;
        if (gn.p_profileType == OL_GridNodeProfileLoaderType.INCLUDE_PV || gn.p_profileType == OL_GridNodeProfileLoaderType.NET_LOAD) {
            installedRooftopSolar_kW = 0;
        }
        if (installedRooftopSolar_kW > 0) {
            energyAssetCreator.f_addPVProductionAsset(house, "Residential Solar", installedRooftopSolar_kW, pvOrientation, energyModel);
        }
    }

    /**
     * f_addCarsToHouses (Functions.java:4419). amountOfOwnedCars = floor(avgCars=1.1) + leftover-car Bernoulli;
     * per car, EV iff (private parking AND randomTrue(p_ratioEVHousePersonalCars=0.05)) else petroleum. EVs get
     * SIMPLE charging management. Both car types create an engine-side trip tracker (uniform_discr(0,200) +
     * rejection loop) from the household-trips CSV. Only reached when
     * Petroleum cars add NO electric load (PETROLEUM carrier).
     */
    protected void f_addCarsToHouses(GCHouse house, EnergyModel energyModel, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgc_data,
                                   LoaderRandom random) {
        double probabilityForLeftOverCar = house.p_eigenOprit ? v_probabilityForAdditionalCar_privateParking : v_probabilityForAdditionalCar_publicParking;
        int amountOfOwnedCars = (int) Math.floor(avgc_data.avgNrOfCarsPerHouse()) + (random.randomTrue(probabilityForLeftOverCar) ? 1 : 0);

        for (int i = 0; i < amountOfOwnedCars; i++) {
            double tripTrackerScaling = 1;
            if (i > 0) {                                                    // 2+ cars: smaller avg travel distance
                tripTrackerScaling *= avgc_data.avgAnnualTravelDistanceSecondVSFirstCar_fr();
            }
            if (house.p_eigenOprit) {                                      // oprit -> chance to start with EV
                if (random.randomTrue(avgc_data.ratioEVHousePersonalCars())) { // = agent p_shareOfElectricVehicleOwnership
                    J_EAEV ev = energyAssetCreator.f_addElectricVehicle(house, OL_VehicleType.CAR, true, 0, 0, energyModel, avgc_data);
                    ev.getTripTracker().setAnnualDistance_km(ev.getTripTracker().getAnnualDistance_km() * tripTrackerScaling);
                    if (house.f_getCurrentChargingType() == OL_ChargingAttitude.NONE) {
                        house.f_addChargingManagement(OL_ChargingAttitude.SIMPLE);
                    }
                } else {
                    J_EAFuelVehicle petroleumFuelVehicle = energyAssetCreator.f_addFuelVehicle(house, OL_VehicleType.CAR, true, 0, OL_EnergyCarriers.PETROLEUM_FUEL, energyModel, avgc_data, random);
                    petroleumFuelVehicle.getTripTracker().setAnnualDistance_km(petroleumFuelVehicle.getTripTracker().getAnnualDistance_km() * tripTrackerScaling);
                }
            } else {
                J_EAFuelVehicle petroleumFuelVehicle = energyAssetCreator.f_addFuelVehicle(house, OL_VehicleType.CAR, true, 0, OL_EnergyCarriers.PETROLEUM_FUEL, energyModel, avgc_data, random);
                petroleumFuelVehicle.getTripTracker().setAnnualDistance_km(petroleumFuelVehicle.getTripTracker().getAnnualDistance_km() * tripTrackerScaling);
            }
        }
    }

    /**
     * f_calculateProbabilitiesForAdditionalCar (Functions.java:4453): the two leftover-car probabilities
     * (private/public parking), precomputed once over all house buildings. FAITHFUL BUG kept: on an empty
     * private- or public-parking category the division is by zero -> NaN (not guarded). For Woonwijk both
     * categories are non-empty (mixed PRIVATE_PARKING), so the NaN case does not arise here.
     */
    protected void f_calculateProbabilitiesForAdditionalCar(List<BuildingData> buildingDataHouses, J_AVGC_data avgc_data) {
        int totalNumberOfHouses = 0;
        int numberOfHousesPrivateParking = 0;
        for (BuildingData houseBuildingData : buildingDataHouses) {
            totalNumberOfHouses++;
            if (houseBuildingData.has_private_parking() != null && houseBuildingData.has_private_parking()) {
                numberOfHousesPrivateParking++;
            }
        }
        int totalCars = Utilities.roundToInt(avgc_data.avgNrOfCarsPerHouse() * totalNumberOfHouses);
        int numberOfHousesPublicParking = totalNumberOfHouses - numberOfHousesPrivateParking;
        int baseCars = (int) Math.floor(avgc_data.avgNrOfCarsPerHouse());
        int leftOverCars = totalCars - baseCars * totalNumberOfHouses;
        int leftOverForPrivateParking = Math.min(leftOverCars, numberOfHousesPrivateParking);
        int leftOverForPublicParking = Math.max(0, leftOverCars - leftOverForPrivateParking);
        v_probabilityForAdditionalCar_privateParking = ((double) leftOverForPrivateParking) / numberOfHousesPrivateParking;
        v_probabilityForAdditionalCar_publicParking = ((double) leftOverForPublicParking) / numberOfHousesPublicParking;
    }

    protected OL_GridConnectionEnergyLabel f_estimateEnergyLabel(int constructionYear) {
        if (constructionYear < 1980) {
            return OL_GridConnectionEnergyLabel.D;
        } else if (constructionYear < 1996) {
            return OL_GridConnectionEnergyLabel.C;
        } else if (constructionYear < 2008) {
            return OL_GridConnectionEnergyLabel.B;
        } else {
            return OL_GridConnectionEnergyLabel.A;
        }
    }

    protected void f_addHeatAssetsToHouses(GCHouse house, Double gasDemand_m3pa, OL_GridConnectionHeatingType heatingType,
                                         OL_HouseholdCookingMethod cookingType, EnergyModel energyModel, EnergyAssetCreator energyAssetCreator,
                                         J_AVGC_data avgc_data, LoaderRandom random, List<PBLSpaceHeatingAndResidentsData> spaceHeatingAndResidentsLookupTablePBL,  List<PBLDHWAndCookingData> DHWAndCookingLookupTablePBL, Map<Integer, List<DHWProfileData>> map_nrOfResidentsToDHWProfiles_data) {
        // Add building heat model and asset
        double annualNaturalGasConsumption_kwhpa;
        if (gasDemand_m3pa != null) {
            annualNaturalGasConsumption_kwhpa = gasDemand_m3pa * avgc_data.gas_kWhpm3();
        } else {
            double gasOffset_m3pa = Math.min(avgc_data.maxAvgHouseGasConsumptionOffset_m3pa(), avgc_data.avgHouseGasConsumption_m3_yr());
            annualNaturalGasConsumption_kwhpa = random.uniform(avgc_data.avgHouseGasConsumption_m3_yr() - gasOffset_m3pa, avgc_data.avgHouseGasConsumption_m3_yr() + gasOffset_m3pa) * avgc_data.gas_kWhpm3();
        }

        double spaceHeatingDemand_kwhpa;
        double hotWaterDemand_kWhpa;
        double cookingDemand_kWhpa;
        int numberOfResidents = 0;
        if (house.p_PBLParameters != null) {
            PBLSpaceHeatingAndResidentsData spaceHeatingDataObject = f_getPBLObject_spaceHeatingAndResidents(house.p_PBLParameters.getDwellingType(), house.p_buildYear, house.p_PBLParameters.getOwnershipType(), house.p_insulationLabel, spaceHeatingAndResidentsLookupTablePBL);
            spaceHeatingDemand_kwhpa = f_getSpaceHeatingDemand_PBL_kWh(house.p_floorSurfaceArea_m2, spaceHeatingDataObject, house.p_PBLParameters.getLocalFactor(), house.p_PBLParameters.getRegionalClimateCorrectionFactor(), avgc_data);
            
            numberOfResidents = f_getNumberOfResidents_PBL(spaceHeatingDataObject, house.p_floorSurfaceArea_m2);
            
            PBLDHWAndCookingData DHWAndCookingDataObject = f_getPBLObject_DHWAndCooking(house.p_buildYear, house.p_floorSurfaceArea_m2, numberOfResidents, DHWAndCookingLookupTablePBL);
            hotWaterDemand_kWhpa = DHWAndCookingDataObject.dhw_gas_demand_m3pa() * avgc_data.gas_kWhpm3();
            cookingDemand_kWhpa = DHWAndCookingDataObject.cooking_gas_demand_m3pa() * avgc_data.gas_kWhpm3();
        } else {
            numberOfResidents = f_estimateHouseNmbrResidents(random);

            spaceHeatingDemand_kwhpa = annualNaturalGasConsumption_kwhpa * avgc_data.avgSpaceHeatingTotalGasConsumptionShare_fr();
            hotWaterDemand_kWhpa = annualNaturalGasConsumption_kwhpa * avgc_data.avgDHWTotalGasConsumptionShare_fr();
            cookingDemand_kWhpa = annualNaturalGasConsumption_kwhpa * avgc_data.avgCookingTotalGasConsumptionShare_fr();

            if (cookingDemand_kWhpa <= 0) { // If still 0 -> no gas consumption in house, make estimation for cooking
                cookingDemand_kWhpa = f_estimateHouseCookingDemand_kWh(random);
            }
        }

        // Get the house heating preferences
        J_HeatingPreferences heatingPreferences = f_getHouseHeatingPreferences(random);

        energyAssetCreator.f_addBuildingHeatModel(house, house.p_floorSurfaceArea_m2, spaceHeatingDemand_kwhpa, heatingPreferences, energyModel, avgc_data, random);

        // Add hot water demand
        double maxHotWaterDemand_kW = 0;
        if (hotWaterDemand_kWhpa > 0) {
            maxHotWaterDemand_kW = energyAssetCreator.f_addHotWaterDemand(house, hotWaterDemand_kWhpa, numberOfResidents, energyModel, random, map_nrOfResidentsToDHWProfiles_data);
        }

        // Add cooking demand
        if (cookingType == null || cookingType == OL_HouseholdCookingMethod.UNKNOWN) {
            cookingType = avgc_data.avgHouseCookingMethod();
        }
        energyAssetCreator.f_addCookingAsset(house, cookingType, cookingDemand_kWhpa, energyModel);

        // Determine required heating capacity for the heating asset
        double maximalTemperatureDifference_K = 30.0; // Approximation
        double maxHeatOutputPower_kW = house.p_BuildingThermalAsset.getLossFactor_WpK() * maximalTemperatureDifference_K / 1000 + maxHotWaterDemand_kW;

        // Check if heating type is known: Else: take avgc
        if (heatingType == null || heatingType == OL_GridConnectionHeatingType.UNKNOWN) {
            heatingType = avgc_data.avgHouseHeatingMethod();
        }
        house.v_scenarioMetaData.initialHeatingType = heatingType;
        if (heatingType == OL_GridConnectionHeatingType.DISTRICTHEAT
                || heatingType == OL_GridConnectionHeatingType.LT_DISTRICTHEAT) {
            house.p_parentNodeHeatID = house.v_scenarioMetaData.heatNodeID;
        }

        // Add heating asset
        energyAssetCreator.f_addHeatAsset(house, heatingType, maxHeatOutputPower_kW, energyModel, avgc_data);

        // Add heating management and set the heating preferences
        house.f_addHeatManagement(heatingType, false);
        house.f_setHeatingPreferences(heatingPreferences);

        // For calibrating AVG data PBL loss factor
        totalSpaceHeatDemand_kwhpa += spaceHeatingDemand_kwhpa;
    }


    //PBL functions
    protected PBLSpaceHeatingAndResidentsData f_getPBLObject_spaceHeatingAndResidents(OL_PBL_DwellingType dwellingType, int buildYear, OL_PBL_OwnershipType ownershipType, OL_GridConnectionInsulationLabel insulationLabel, List<PBLSpaceHeatingAndResidentsData> spaceHeatingAndResidentsLookupTablePBL){
        int constructionPeriod = PBLUtil.getConstructionPeriodOption_spaceHeatingAndResidents(buildYear);
        int regressionPopulation = PBLUtil.getPBLRegressionPopulation(insulationLabel, dwellingType);

        PBLSpaceHeatingAndResidentsData PBLObject_spaceHeatingAndResidents = findFirst(spaceHeatingAndResidentsLookupTablePBL, pbl -> pbl.dwelling_type() == dwellingType &&
                                                                                                    pbl.construction_period() == constructionPeriod &&
                                                                                                    pbl.ownership_type() == ownershipType &&
                                                                                                    pbl.insulation_label() == insulationLabel &&
                                                                                                    pbl.regression_population() == regressionPopulation
                                                                                                    );

        // Check for no matching pbl object found
        if (PBLObject_spaceHeatingAndResidents == null) {
            System.out.println("Error: no matching pbl object found for spaceheating with conditions:");
            System.out.println(" dwellingType = " + dwellingType);
            System.out.println(" constructionPeriod = " + constructionPeriod);
            System.out.println(" ownershipType = " + ownershipType);
            System.out.println(" insulationLabel = " + insulationLabel);
            System.out.println(" regressionPopulation = " + regressionPopulation);
            throw new RuntimeException("No matching PBL object found!");
        }

        return PBLObject_spaceHeatingAndResidents;
    }

    protected double f_getSpaceHeatingDemand_PBL_kWh(double floorSurfaceArea_m2, PBLSpaceHeatingAndResidentsData spaceHeatingObjectPBL, double localFactor, double regionalClimateCorrectionFactor, J_AVGC_data avgc_data){
        //Get the slope and constant from the PBL data
        double slope_m3pm2pa = spaceHeatingObjectPBL.slope_space_heating_gas_m3pm2a();
        double constant_m3pa = spaceHeatingObjectPBL.constant_space_heating_gas_m3pa();

        //Determine the space heating gas demand based on the floor surface
        double functionalSpaceHeatingDemand_m3pa = floorSurfaceArea_m2 * slope_m3pm2pa + constant_m3pa;

        //Convert to kwh and multiply by the local and climate factors
        double functionalSpaceHeatingDemand_kWh = functionalSpaceHeatingDemand_m3pa * avgc_data.gas_kWhpm3() * localFactor * regionalClimateCorrectionFactor ;
        return functionalSpaceHeatingDemand_kWh;
    }

    protected int f_getNumberOfResidents_PBL(PBLSpaceHeatingAndResidentsData spaceHeatingObjectPBL, double floorSurfaceArea_m2){
        // Determine the number of residents
        int numberOfResidents = (int) Math.round(floorSurfaceArea_m2 * spaceHeatingObjectPBL.slope_residents() + spaceHeatingObjectPBL.constant_residents());
        if(numberOfResidents < 1){
            numberOfResidents = 1;
        }
        else if(numberOfResidents > 5){	
            System.out.println("House found with more than 5 residents -> number of residents is capped to 5! Number of residents found: " + numberOfResidents + ", floorSurfaceArea_m2: " + floorSurfaceArea_m2);
            numberOfResidents = 5;
        }
        return numberOfResidents;
    }

    protected PBLDHWAndCookingData f_getPBLObject_DHWAndCooking(int buildYear, double floorSurfaceArea_m2, int householdSize, List<PBLDHWAndCookingData> DHWAndCookingLookupTablePBL){
        int constructionPeriod = PBLUtil.getConstructionPeriodOption_DHWAndCooking(buildYear);
        int surfaceCode = PBLUtil.getTNOFloorSurfaceCode(floorSurfaceArea_m2);

        PBLDHWAndCookingData PBLObject_DHWAndCooking = findFirst(DHWAndCookingLookupTablePBL, pbl -> pbl.construction_period() == constructionPeriod &&
                                                                                                        pbl.surface_code() == surfaceCode &&
                                                                                                        pbl.household_size() == householdSize);
                                                                                                        
        // Check for no matches
        if (PBLObject_DHWAndCooking == null) {
            System.out.println("Error: no matching PBL object found for PBL DHW and Cooking demand with conditions:");
            System.out.println("  constructionPeriod = " + constructionPeriod);
            System.out.println("  floorSurfaceArea_m2 = " + floorSurfaceArea_m2);
            System.out.println("  surfaceCode = " + surfaceCode);
            System.out.println("  householdSize = " + householdSize);
            throw new RuntimeException("No matching PBL object found!"); // Misschien wat een te harde error? 
                                                                // Hij kan altijd nog terug vallen op de backup toch?
        }

        return PBLObject_DHWAndCooking;
    }












    protected int f_estimateHouseNmbrResidents(LoaderRandom random) {
        return random.uniformDiscr(1, 5);
    }

    protected double f_estimateHouseCookingDemand_kWh(LoaderRandom random) {
        return random.uniformDiscr(70, 130);
    }


    protected J_HeatingPreferences f_getHouseHeatingPreferences(LoaderRandom random) {
        double nightTimeSetPoint_degC = 18;
        double dayTimeSetPoint_degC = 20;
        double startOfDayTime_h = 8;
        double startOfNightTime_h = 23;

        if (random.randomTrue(0.5)) { // 50% kans op ochtend ritme
            nightTimeSetPoint_degC = random.uniformDiscr(12, 18);
            dayTimeSetPoint_degC = random.uniformDiscr(18, 24);
            startOfDayTime_h = random.uniformDiscr(5, 10) + random.uniformDiscr(0, 4) / 4.0;
            startOfNightTime_h = random.uniformDiscr(21, 23);
        } else if (random.randomTrue(0.5)) { // 25% kans op hele dag aan
            nightTimeSetPoint_degC = random.uniformDiscr(18, 21);
            dayTimeSetPoint_degC = nightTimeSetPoint_degC;
            startOfDayTime_h = -1;
            startOfNightTime_h = 25;
        } else { // 25% kans op smiddags/savonds aan
            nightTimeSetPoint_degC = random.uniformDiscr(14, 18);
            dayTimeSetPoint_degC = random.uniformDiscr(18, 24);
            startOfDayTime_h = random.uniformDiscr(14, 16) + random.uniformDiscr(0, 4) / 4.0;
            startOfNightTime_h = random.uniformDiscr(21, 23);
        }

        double maxComfortTemperature_degC = dayTimeSetPoint_degC + 2;
        double windowOpenSetpoint_degC = maxComfortTemperature_degC + 1; // Hardcoded offset of +1, prevents OffPeakHeating extra ventilation
        double minComfortTemperature_degC = dayTimeSetPoint_degC - 2;

        return new J_HeatingPreferences(startOfDayTime_h, startOfNightTime_h, dayTimeSetPoint_degC, nightTimeSetPoint_degC, maxComfortTemperature_degC, minComfortTemperature_degC, windowOpenSetpoint_degC);
    }
}
