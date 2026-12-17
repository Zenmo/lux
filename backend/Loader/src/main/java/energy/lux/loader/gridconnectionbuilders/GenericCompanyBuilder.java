package energy.lux.loader.gridconnectionbuilders;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

import com.anylogic.engine.*;
import energy.lux.engine.*;
import energy.lux.engine.actors.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.gis.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.optionlists.*;
import energy.lux.loader.EnergyAssetCreator;
import energy.lux.loader.GISBuilder;
import energy.lux.loader.RemainingTotalsManager;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.loader.datarecords.*;
import java.util.*;

public class GenericCompanyBuilder {


    public GenericCompanyBuilder() {
    }

    /**
     * f_createGenericCompanies (Functions.java:777): TWO-PHASE. Phase 1 creates one GCUtility per address_id
     * (dedupe), accumulates per-GC floor area and the RemainingTotals bookkeeping; then
     * finalizeRemainingTotalsDistributionCompanies(); Phase 2 attaches assets via f_iEAGenericCompanies. GIS
     * building creation/styling stripped. Faithful bug: {@code p_floorSurfaceArea_m2 += ...} is OUTSIDE the
     * new-GC block (accumulates per building row), while the RemainingTotals floor uses only the first row.
     */
    public RemainingTotalsManager f_createGenericCompanies(EnergyModel energyModel, List<BuildingData> c_companyBuilding_data, GISBuilder gisBuilder, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgc_data, RemainingTotalsManager remainingTotals, LoaderRandom random) {
        List<GCUtility> generic_company_GCs = new ArrayList<>();
        // Below a grid node whose measured load is spread, a company gets the shares of all its building rows
        Map<GridConnection, Double> map_electricityDemand_kwhpa = new HashMap<>();
        Map<GridConnection, String> map_consumptionProfilePointerID = new HashMap<>();
        List<BuildingData> buildingDataGenericCompanies = c_companyBuilding_data;
        for (BuildingData genericCompany : buildingDataGenericCompanies) {
            GCUtility companyGC = findFirst(generic_company_GCs, GC -> GC.p_gridConnectionID.equals(genericCompany.address_id()));
            if (companyGC == null) {
                companyGC = energyModel.add_UtilityConnections();
                companyGC.energyModel = energyModel;
                companyGC.onCreate();
                generic_company_GCs.add(companyGC);
                companyGC.p_gridConnectionID = genericCompany.address_id();
                companyGC.p_annotation = genericCompany.annotation();
                companyGC.p_energyLabel = genericCompany.energy_label() != null ? genericCompany.energy_label() : OL_GridConnectionEnergyLabel.UNKNOWN;
                companyGC.p_insulationLabel = genericCompany.insulation_label() != null ? genericCompany.insulation_label() : OL_GridConnectionInsulationLabel.UNKNOWN;
                if (genericCompany.contracted_capacity_kw() == null || genericCompany.contracted_capacity_kw() < 0) {
                    companyGC.v_liveConnectionMetaData.setCapacities_kW(avgc_data.avgUtilityConnectionCapacity_kW(), avgc_data.avgUtilityConnectionCapacity_kW(), avgc_data.avgUtilityConnectionCapacity_kW());
                    companyGC.v_liveConnectionMetaData.setCapacitiesKnown(false, false, false);
                } else {
                    companyGC.v_liveConnectionMetaData.setCapacities_kW(genericCompany.contracted_capacity_kw(), genericCompany.contracted_capacity_kw(), genericCompany.contracted_capacity_kw());
                    companyGC.v_liveConnectionMetaData.setCapacitiesKnown(true, false, false);
                }
                companyGC.p_address = new J_Address(genericCompany.streetname(), genericCompany.house_number(),
                        genericCompany.house_letter(), genericCompany.house_addition(), genericCompany.postalcode(), genericCompany.city());
                companyGC.p_latitude = genericCompany.latitude();
                companyGC.p_longitude = genericCompany.longitude();
                companyGC.v_scenarioMetaData.initialPV_kW = genericCompany.pv_installed_kwp() != null ? genericCompany.pv_installed_kwp() : 0;
                companyGC.v_scenarioMetaData.PVPotential_kW = genericCompany.pv_potential_kwp();
                companyGC.v_scenarioMetaData.PVOrientation = genericCompany.pv_orientation() != null ? genericCompany.pv_orientation() : avgc_data.defaultPVOrientation();
                // Update remaining totals AFTER lat/lon set (getNBHIdOfGC uses them).
                remainingTotals.adjustTotalNumberOfAnonymousCompanies(companyGC, 1);
                remainingTotals.adjustTotalFloorSurfaceAnonymousCompanies_m2(companyGC, genericCompany.address_floor_surface_m2());
                companyGC.p_parentNodeElectricID = genericCompany.gridnode_id();
                companyGC.v_scenarioMetaData.heatNodeID = genericCompany.heatnode_id();
                ConnectionOwner COC = energyModel.add_pop_connectionOwners();
                COC.energyModel = energyModel;
                COC.onCreate();
                COC.p_actorID = genericCompany.address_id();
                COC.p_detailedCompany = false;
                COC.b_dataSharingAgreed = true;
                companyGC.p_owner = COC;
                companyGC.p_ownerID = COC.p_actorID;
            }

            GIS_Building existingBuilding = findFirst(energyModel.pop_GIS_Buildings,
                    gb -> gb.p_id != null && gb.p_id.equals(genericCompany.building_id()));
            if (existingBuilding == null) {
                GIS_Building b = gisBuilder.f_createGISBuilding(genericCompany, companyGC, energyModel);
                companyGC.p_roofSurfaceArea_m2 += b.p_roofSurfaceArea_m2;
            } else {
                gisBuilder.f_connectGCToExistingBuilding(companyGC, existingBuilding, genericCompany);
            }
            companyGC.p_floorSurfaceArea_m2 += genericCompany.address_floor_surface_m2();
            // Bouwjaar, OLDEST wins — same rule as ZormCompanyBuilder applies to its survey panden, and 0 is
            // "unset" so it only ever loses. Sits OUTSIDE the new-GC block on purpose, next to the floor-area
            // accumulator: this loop runs once per building row and several rows can share one connection
            // (the findFirst dedupe above), so the year has to be combined per row rather than set once at
            // creation.
            Integer bouwjaar = genericCompany.build_year();
            if (bouwjaar != null && bouwjaar > 0
                    && (companyGC.p_buildYear <= 0 || bouwjaar < companyGC.p_buildYear)) {
                companyGC.p_buildYear = bouwjaar;
            }
            if (genericCompany.consumption_profile_pointer_id() != null) {
                map_electricityDemand_kwhpa.merge(companyGC, genericCompany.electricity_consumption_kwhpa(), Double::sum);
                map_consumptionProfilePointerID.put(companyGC, genericCompany.consumption_profile_pointer_id());
            }
        }
        remainingTotals.finalizeRemainingTotalsDistributionCompanies();
        for (GridConnection GCcompany : generic_company_GCs) {
            f_iEAGenericCompanies(GCcompany, energyModel, energyAssetCreator, remainingTotals, avgc_data, random,
                    map_electricityDemand_kwhpa.get(GCcompany), map_consumptionProfilePointerID.get(GCcompany));
        }
        
        //Return updated remaining totals (although no other class uses it after the companies anymore)
        return remainingTotals;
    }

    public void f_iEAGenericCompanies(GridConnection companyGC, EnergyModel energyModel, EnergyAssetCreator energyAssetCreator,RemainingTotalsManager remainingTotals, J_AVGC_data avgc_data, LoaderRandom random,
                                      Double electricityDemand_kwhpa, String consumptionProfilePointerID) {
        OL_GridNodeProfileLoaderType gridNodeProfileLoaderType = OL_GridNodeProfileLoaderType.NO_PROFILE;
        if (companyGC.p_parentNodeElectricID != null) {
            GridNode gn = findFirst(energyModel.pop_gridNodes, GN -> GN.p_gridNodeID.equals(companyGC.p_parentNodeElectricID));
            if (gn != null) {
                gridNodeProfileLoaderType = gn.p_profileType;
            }
        }

        J_scenario_Current current_scenario_list = new J_scenario_Current();
        energyModel.c_scenarioMap_Current.put(companyGC.p_uid, current_scenario_list);
        J_scenario_Future future_scenario_list = new J_scenario_Future();
        energyModel.c_scenarioMap_Future.put(companyGC.p_uid, future_scenario_list);
        current_scenario_list.setParentAgent(companyGC);
        future_scenario_list.setParentAgent(companyGC);
        current_scenario_list.setCurrentContractDeliveryCapacity_kW(companyGC.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW());
        future_scenario_list.setRequestedContractDeliveryCapacity_kW(companyGC.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW());
        current_scenario_list.setCurrentContractFeedinCapacity_kW(companyGC.v_liveConnectionMetaData.getContractedFeedinCapacity_kW());
        future_scenario_list.setRequestedContractFeedinCapacity_kW(companyGC.v_liveConnectionMetaData.getContractedFeedinCapacity_kW());
        current_scenario_list.setCurrentPhysicalConnectionCapacity_kW(companyGC.v_liveConnectionMetaData.getPhysicalCapacity_kW());
        future_scenario_list.setRequestedPhysicalConnectionCapacity_kW(companyGC.v_liveConnectionMetaData.getPhysicalCapacity_kW());
        if (gridNodeProfileLoaderType == OL_GridNodeProfileLoaderType.PREPROCESSED_LOAD_DISTRIBUTED_OVER_GCS) {
            // The company's share of the measured use of its grid node
            energyAssetCreator.f_addElectricityDemandProfile(companyGC, electricityDemand_kwhpa, null, false, consumptionProfilePointerID, energyModel);
        }
        if (companyGC.p_floorSurfaceArea_m2 > 0) {
            if (remainingTotals.getRemainingElectricityDeliveryCompanies_kWh(companyGC) > 0 && gridNodeProfileLoaderType == OL_GridNodeProfileLoaderType.NO_PROFILE) {
                double Remaining_electricity_demand_kWh_p_m2_yr = remainingTotals.getElectricityDeliveryOfAnonymousCompanies_kWhpm2(companyGC);
                double yearlyElectricityDemand_kWh = Remaining_electricity_demand_kWh_p_m2_yr * companyGC.p_floorSurfaceArea_m2;
                energyAssetCreator.f_addElectricityDemandProfile(companyGC, yearlyElectricityDemand_kWh, null, false, "default_office_electricity_demand_fr", energyModel);
            }

            if (remainingTotals.getRemainingGasDeliveryCompanies_m3(companyGC) > 0) {
                double Remaining_gas_demand_m3_p_m2_yr = remainingTotals.getGasDeliveryOfAnonymousCompanies_m3pm2(companyGC);
                double yearlyGasDemand_m3 = Remaining_gas_demand_m3_p_m2_yr * companyGC.p_floorSurfaceArea_m2;
                double ratioGasUsedForHeating = 1;
                OL_GridConnectionHeatingType heatingType = avgc_data.avgCompanyHeatingMethod();
                companyGC.v_scenarioMetaData.initialHeatingType = heatingType;
                if (heatingType == OL_GridConnectionHeatingType.DISTRICTHEAT
                        || heatingType == OL_GridConnectionHeatingType.LT_DISTRICTHEAT) {
                    companyGC.p_parentNodeHeatID = companyGC.v_scenarioMetaData.heatNodeID;
                }
                // NO gas-pool subtraction here: the source gates it on p_owner.p_detailedCompany, which every
                // generic company sets false (line 65) and nothing ever flips -> only ZormCompanyBuilder's survey
                // companies (p_detailedCompany = true) give their gas back to the pool.
                double maxHeatOutputPower_kW = energyAssetCreator.f_createHeatProfileFromAnnualGasTotal(companyGC, heatingType, yearlyGasDemand_m3, ratioGasUsedForHeating, energyModel, avgc_data);
                energyAssetCreator.f_addHeatAsset(companyGC, heatingType, maxHeatOutputPower_kW, energyModel, avgc_data);
                companyGC.f_addHeatManagement(heatingType, false);

                // Set scenario heating type (Functions.java:1481-1482)
                current_scenario_list.setCurrentHeatingType(heatingType);
                future_scenario_list.setPlannedHeatingType(heatingType);
            }
        }

        // Production asset (PV): initialPV_kW is 0 for demo companies, so no PV is attached.
        Double pv_installed_kwp = companyGC.v_scenarioMetaData.initialPV_kW;
        if (gridNodeProfileLoaderType == OL_GridNodeProfileLoaderType.PREPROCESSED_LOAD_ON_VIRTUAL_GC || gridNodeProfileLoaderType == OL_GridNodeProfileLoaderType.NET_LOAD_ON_VIRTUAL_GC) {
            pv_installed_kwp = 0.0;
        }
        if (pv_installed_kwp != null && pv_installed_kwp > 0) {
            energyAssetCreator.f_addPVProductionAsset(companyGC, "Rooftop Solar", pv_installed_kwp, companyGC.v_scenarioMetaData.PVOrientation, energyModel);
            // Scenario PV (Functions.java:1495-1498) — Current == Future (no PV plan on generic companies).
            current_scenario_list.setCurrentPV_kW(Utilities.roundToInt(pv_installed_kwp));
            current_scenario_list.setCurrentPV_orientation(companyGC.v_scenarioMetaData.PVOrientation);
            future_scenario_list.setPlannedPV_kW(Utilities.roundToInt(pv_installed_kwp));
            future_scenario_list.setPlannedPV_orientation(companyGC.v_scenarioMetaData.PVOrientation);
        }

        // Scenario battery (Functions.java:1503-1506): generic companies have no battery -> current == future == 0.
        current_scenario_list.setCurrentBatteryPower_kW(0f);
        current_scenario_list.setCurrentBatteryCapacity_kWh(0f);
        future_scenario_list.setPlannedBatteryPower_kW(0f);
        future_scenario_list.setPlannedBatteryCapacity_kWh(0f);

        //Transport (total remaining cars, vans and trucks (total as defined in project selection - survey company usage)

        //Cars
        if(remainingTotals.getRemainingNumberOfVehiclesCompanies(companyGC, OL_VehicleType.CAR) > 0){
            int nbCars = 0;
            int ceiledRemainingNumberOfCarsPerCompany = remainingTotals.getCeiledRemainingNumberOfVehiclesPerCompany(companyGC, OL_VehicleType.CAR);
            for (int k = 0; k < ceiledRemainingNumberOfCarsPerCompany; k++){
                energyAssetCreator.f_addFuelVehicle(companyGC, OL_VehicleType.CAR, true, 0, OL_EnergyCarriers.PETROLEUM_FUEL, energyModel, avgc_data, random);
                remainingTotals.adjustRemainingNumberOfVehiclesCompanies(companyGC, OL_VehicleType.CAR, - 1);
                nbCars++;
            }
            
            //Reduce remaining number of anonymous companies that still can get vehicles
            remainingTotals.adjustRemainingNumberOfAnonymousCompaniesForVehicleType(companyGC, OL_VehicleType.CAR, - 1);
            
            //Set current scenario cars
            current_scenario_list.setCurrentPetroleumFuelCars(nbCars);
            //Set planned scenario cars
            future_scenario_list.setPlannedEVCars(0);
        }

        //Vans
        if(remainingTotals.getRemainingNumberOfVehiclesCompanies(companyGC, OL_VehicleType.VAN) > 0){
            int nbVans = 0;
            int ceiledRemainingNumberOfVansPerCompany = remainingTotals.getCeiledRemainingNumberOfVehiclesPerCompany(companyGC, OL_VehicleType.VAN);
            for (int k = 0; k< ceiledRemainingNumberOfVansPerCompany; k++){
                energyAssetCreator.f_addFuelVehicle(companyGC, OL_VehicleType.VAN, true, 0, OL_EnergyCarriers.PETROLEUM_FUEL, energyModel, avgc_data, random);
                remainingTotals.adjustRemainingNumberOfVehiclesCompanies(companyGC, OL_VehicleType.VAN, - 1);
                nbVans++;
            }
            
            //Reduce remaining number of anonymous companies that still can get vehicles
            remainingTotals.adjustRemainingNumberOfAnonymousCompaniesForVehicleType(companyGC, OL_VehicleType.VAN, - 1);
            
            //Set current scenario vans
            current_scenario_list.setCurrentPetroleumFuelVans(nbVans);
            //Set planned scenario vans
            future_scenario_list.setPlannedEVVans(0);
        }

        //Trucks
        if (remainingTotals.getRemainingNumberOfVehiclesCompanies(companyGC, OL_VehicleType.TRUCK) > 0){
            int nbTrucks= 0;
            int ceiledRemainingNumberOfTrucksPerCompany = remainingTotals.getCeiledRemainingNumberOfVehiclesPerCompany(companyGC, OL_VehicleType.TRUCK);
            for (int k = 0; k< ceiledRemainingNumberOfTrucksPerCompany; k++){
                energyAssetCreator.f_addFuelVehicle(companyGC, OL_VehicleType.TRUCK, true, 0, OL_EnergyCarriers.PETROLEUM_FUEL, energyModel, avgc_data, random);
                remainingTotals.adjustRemainingNumberOfVehiclesCompanies(companyGC, OL_VehicleType.TRUCK, - 1);
                nbTrucks++;
            }
            
            //Reduce remaining number of anonymous companies that still can get vehicles
            remainingTotals.adjustRemainingNumberOfAnonymousCompaniesForVehicleType(companyGC, OL_VehicleType.TRUCK, - 1);
                
            //Set current scenario trucks
            current_scenario_list.setCurrentPetroleumFuelTrucks(nbTrucks);
            //Set planned scenario trucks
            future_scenario_list.setPlannedEVTrucks(0);
        }
    }
}
