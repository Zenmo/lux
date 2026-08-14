package energy.lux.loader.gridconnectionbuilders;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

import com.anylogic.engine.*;
import energy.lux.engine.*;
import energy.lux.engine.actors.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.gis.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.optionlists.*;
import energy.lux.loader.HeadlessLoader;
import energy.lux.loader.SubScope;
import energy.lux.loader.datarecords.*;
import java.util.*;

/**
 * The generic (anonymous) company GridConnection branch of the loader, extracted from {@link HeadlessLoader}:
 * one {@link GCUtility} per remaining BUILDINGS address, then its energy assets from the RemainingTotals pools.
 *
 * <p><b>ORDER:</b> {@code HeadlessLoader.createCompanies()} runs the SURVEY branch ({@link ZormCompanyBuilder})
 * FIRST — it removes the matched buildings from {@code db.c_companyBuilding_data} — and only then calls
 * {@link #f_createGenericCompanies()}, which consumes the remainder. A survey building not removed first would
 * be double-counted as a generic company.
 *
 * <p>The shared machinery (GIS building link, electricity-demand profile, the annual-gas heat leaf, the heat
 * and PV asset creators, the RemainingTotals manager) stays on the loader and is reached through the
 * {@link #loader} back-reference, so the ported bodies keep their original semantics and their AnyLogic line
 * references.
 *
 * <p><i>PORT-DOC (bucket B) — written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class GenericCompanyBuilder {

    private final HeadlessLoader loader;

    public GenericCompanyBuilder(HeadlessLoader loader) {
        this.loader = loader;
    }

    /**
     * f_createGenericCompanies (Functions.java:777): TWO-PHASE. Phase 1 creates one GCUtility per address_id
     * (dedupe), accumulates per-GC floor area and the RemainingTotals bookkeeping; then
     * finalizeRemainingTotalsDistributionCompanies(); Phase 2 attaches assets via f_iEAGenericCompanies. GIS
     * building creation/styling stripped. Faithful bug: {@code p_floorSurfaceArea_m2 += ...} is OUTSIDE the
     * new-GC block (accumulates per building row), while the RemainingTotals floor uses only the first row.
     */
    public void f_createGenericCompanies() {
        List<GCUtility> generic_company_GCs = new ArrayList<>();
        List<BuildingData> buildingDataGenericCompanies = SubScope.f_getBuildingsInSubScope(loader.db.c_companyBuilding_data);
        for (BuildingData genericCompany : buildingDataGenericCompanies) {
            GCUtility companyGC = findFirst(generic_company_GCs, GC -> GC.p_gridConnectionID.equals(genericCompany.address_id()));
            if (companyGC == null) {
                companyGC = loader.energyModel.add_UtilityConnections();
                companyGC.energyModel = loader.energyModel;
                companyGC.onCreate();
                generic_company_GCs.add(companyGC);
                companyGC.p_gridConnectionID = genericCompany.address_id();
                companyGC.p_energyLabel = genericCompany.energy_label() != null ? genericCompany.energy_label() : OL_GridConnectionEnergyLabel.UNKNOWN;
                companyGC.p_insulationLabel = genericCompany.insulation_label() != null ? genericCompany.insulation_label() : OL_GridConnectionInsulationLabel.UNKNOWN;
                if (genericCompany.contracted_capacity_kw() == null || genericCompany.contracted_capacity_kw() < 0) {
                    companyGC.v_liveConnectionMetaData.setCapacities_kW(loader.avgc_data.p_avgUtilityConnectionCapacity_kW, loader.avgc_data.p_avgUtilityConnectionCapacity_kW, loader.avgc_data.p_avgUtilityConnectionCapacity_kW);
                    companyGC.v_liveConnectionMetaData.setCapacitiesKnown(false, false, false);
                } else {
                    companyGC.v_liveConnectionMetaData.setCapacities_kW(genericCompany.contracted_capacity_kw(), genericCompany.contracted_capacity_kw(), genericCompany.contracted_capacity_kw());
                    companyGC.v_liveConnectionMetaData.setCapacitiesKnown(true, false, false);
                }
                companyGC.p_address = new J_Address(genericCompany.streetname(), genericCompany.house_number(),
                        genericCompany.house_letter(), genericCompany.house_addition(), genericCompany.postalcode(), genericCompany.city());
                companyGC.p_latitude = genericCompany.latitude();
                companyGC.p_longitude = genericCompany.longitude();
                companyGC.v_liveAssetsMetaData.initialPV_kW = genericCompany.pv_installed_kwp() != null ? genericCompany.pv_installed_kwp() : 0;
                companyGC.v_liveAssetsMetaData.PVPotential_kW = genericCompany.pv_potential_kwp();
                companyGC.v_liveAssetsMetaData.PVOrientation = genericCompany.pv_orientation() != null ? genericCompany.pv_orientation() : loader.avgc_data.p_defaultPVOrientation;
                // Update remaining totals AFTER lat/lon set (getNBHIdOfGC uses them).
                loader.p_remainingTotals.adjustTotalNumberOfAnonymousCompanies(companyGC, 1);
                loader.p_remainingTotals.adjustTotalFloorSurfaceAnonymousCompanies_m2(companyGC, genericCompany.address_floor_surface_m2());
                companyGC.p_parentNodeElectricID = genericCompany.gridnode_id();
                ConnectionOwner COC = loader.energyModel.add_pop_connectionOwners();
                COC.energyModel = loader.energyModel;
                COC.onCreate();
                COC.p_actorID = genericCompany.address_id();
                COC.p_detailedCompany = false;
                COC.b_dataSharingAgreed = true;
                companyGC.p_owner = COC;
                companyGC.p_ownerID = COC.p_actorID;
            }
            // GIS-building link (Functions.java:858-873), now source-verbatim: new pand -> f_createGISBuilding
            // (roof/floor per :915/:918) + roof accumulation on the GC (:864); shared pand ->
            // f_connectGCToExistingBuilding (:872) which REDISTRIBUTES the pand roof over its GCs — load-bearing
            // for multi-address panden (Woonwijk pand 0450100000002744 holds 11 houses + 1 utility; the utility
            // must join the roof split or every house in it gets roof/11 instead of roof/12). Styling stripped.
            GIS_Building existingBuilding = findFirst(loader.energyModel.pop_GIS_Buildings,
                    gb -> gb.p_id != null && gb.p_id.equals(genericCompany.building_id()));
            if (existingBuilding == null) {
                GIS_Building b = loader.gisBuilder.f_createGISBuilding(genericCompany, companyGC);
                companyGC.p_roofSurfaceArea_m2 += b.p_roofSurfaceArea_m2;
            } else {
                loader.gisBuilder.f_connectGCToExistingBuilding(companyGC, existingBuilding, genericCompany);
            }
            companyGC.p_floorSurfaceArea_m2 += genericCompany.address_floor_surface_m2();
        }
        loader.p_remainingTotals.finalizeRemainingTotalsDistributionCompanies();
        for (GridConnection GCcompany : generic_company_GCs) {
            f_iEAGenericCompanies(GCcompany);
        }
    }

    /** f_iEAGenericCompanies (Functions.java:1428): base electricity load + PV. The company gas-heat block is
     *  kept as an EXPLICIT gate (Step 2) — a faithful ZERO for both demos (no company gas total → gate false);
     *  the three petroleum-vehicle blocks are short-circuited; scenario-list/zero_Interface state is stripped
     *  (client-side). */
    public void f_iEAGenericCompanies(GridConnection companyGC) {
        OL_GridNodeProfileLoaderType gridNodeProfileLoaderType = OL_GridNodeProfileLoaderType.NO_PROFILE;
        if (companyGC.p_parentNodeElectricID != null) {
            GridNode gn = findFirst(loader.energyModel.pop_gridNodes, GN -> GN.p_gridNodeID.equals(companyGC.p_parentNodeElectricID));
            if (gn != null) {
                gridNodeProfileLoaderType = gn.p_profileType;
            }
        }
        // Scenario parameter lists (Functions.java:1439-1455) — PHASE 2: build Current/Future from already-loaded
        // live meta-data; Future requested == Current (no plan data on generic companies). Pure map population.
        J_scenario_Current current_scenario_list = new J_scenario_Current();
        loader.energyModel.c_scenarioMap_Current.put(companyGC.p_uid, current_scenario_list);
        J_scenario_Future future_scenario_list = new J_scenario_Future();
        loader.energyModel.c_scenarioMap_Future.put(companyGC.p_uid, future_scenario_list);
        current_scenario_list.setParentAgent(companyGC);
        future_scenario_list.setParentAgent(companyGC);
        current_scenario_list.setCurrentContractDeliveryCapacity_kW(companyGC.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW());
        future_scenario_list.setRequestedContractDeliveryCapacity_kW(companyGC.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW());
        current_scenario_list.setCurrentContractFeedinCapacity_kW(companyGC.v_liveConnectionMetaData.getContractedFeedinCapacity_kW());
        future_scenario_list.setRequestedContractFeedinCapacity_kW(companyGC.v_liveConnectionMetaData.getContractedFeedinCapacity_kW());
        current_scenario_list.setCurrentPhysicalConnectionCapacity_kW(companyGC.v_liveConnectionMetaData.getPhysicalCapacity_kW());
        future_scenario_list.setRequestedPhysicalConnectionCapacity_kW(companyGC.v_liveConnectionMetaData.getPhysicalCapacity_kW());
        if (companyGC.p_floorSurfaceArea_m2 > 0) {
            if (loader.p_remainingTotals.getRemainingElectricityDeliveryCompanies_kWh(companyGC) > 0 && gridNodeProfileLoaderType == OL_GridNodeProfileLoaderType.NO_PROFILE) {
                double Remaining_electricity_demand_kWh_p_m2_yr = loader.p_remainingTotals.getElectricityDeliveryOfAnonymousCompanies_kWhpm2(companyGC);
                double yearlyElectricityDemand_kWh = Remaining_electricity_demand_kWh_p_m2_yr * companyGC.p_floorSurfaceArea_m2;
                loader.energyAssetCreator.f_addElectricityDemandProfile(companyGC, yearlyElectricityDemand_kWh, null, false, "default_office_electricity_demand_fr");
            }
            // Company gas-heat (Functions.java:1468-1483), purely heating. BUSINESSPARK supplies total_gas = 1e6
            // m3 (alp DefaultValue), distributed over generic companies by floor area -> company HEAT demand via a
            // gas burner. Woonwijk's company gas total is null -> pool 0 -> gate false (its gas is house-side).
            // Scenario-list / zero_Interface UI lines (Functions.java:1481-1482) stripped per convention.
            // SURVEY-COUPLING CAVEAT: real model subtracts survey-company gas from the pool via the detailedCompany
            // branch in f_createHeatProfileFromAnnualGasTotal; the survey pieces (P2-P6) are not yet ported, so the
            // pool is never reduced and per-generic-company gas OVER-counts. Aggregate stays ~correct
            // (~9 770 MWh METHANE input). Left as-is deliberately — NO clamping/scaling to compensate.
            if (loader.p_remainingTotals.getRemainingGasDeliveryCompanies_m3(companyGC) > 0) {
                double Remaining_gas_demand_m3_p_m2_yr = loader.p_remainingTotals.getGasDeliveryOfAnonymousCompanies_m3pm2(companyGC);
                double yearlyGasDemand_m3 = Remaining_gas_demand_m3_p_m2_yr * companyGC.p_floorSurfaceArea_m2;
                double ratioGasUsedForHeating = 1;
                OL_GridConnectionHeatingType heatingType = loader.avgc_data.p_avgCompanyHeatingMethod;
                double maxHeatOutputPower_kW = loader.energyAssetCreator.f_createHeatProfileFromAnnualGasTotal(companyGC, heatingType, yearlyGasDemand_m3, ratioGasUsedForHeating);
                loader.energyAssetCreator.f_addHeatAsset(companyGC, heatingType, maxHeatOutputPower_kW);
                companyGC.f_addHeatManagement(heatingType, false);
                // Set scenario heating type (Functions.java:1481-1482)
                current_scenario_list.setCurrentHeatingType(heatingType);
                future_scenario_list.setPlannedHeatingType(heatingType);
            }
        }
        // Production asset (PV): initialPV_kW is 0 for demo companies, so no PV is attached.
        Double pv_installed_kwp = companyGC.v_liveAssetsMetaData.initialPV_kW;
        if (gridNodeProfileLoaderType == OL_GridNodeProfileLoaderType.INCLUDE_PV || gridNodeProfileLoaderType == OL_GridNodeProfileLoaderType.NET_LOAD) {
            pv_installed_kwp = 0.0;
        }
        if (pv_installed_kwp != null && pv_installed_kwp > 0) {
            loader.energyAssetCreator.f_addPVProductionAsset(companyGC, "Rooftop Solar", pv_installed_kwp, companyGC.v_liveAssetsMetaData.PVOrientation);
            // Scenario PV (Functions.java:1495-1498) — Current == Future (no PV plan on generic companies).
            current_scenario_list.setCurrentPV_kW(Utilities.roundToInt(pv_installed_kwp));
            current_scenario_list.setCurrentPV_orientation(companyGC.v_liveAssetsMetaData.PVOrientation);
            future_scenario_list.setPlannedPV_kW(Utilities.roundToInt(pv_installed_kwp));
            future_scenario_list.setPlannedPV_orientation(companyGC.v_liveAssetsMetaData.PVOrientation);
        }
        // Scenario battery (Functions.java:1503-1506): generic companies have no battery -> current == future == 0.
        current_scenario_list.setCurrentBatteryPower_kW(0f);
        current_scenario_list.setCurrentBatteryCapacity_kWh(0f);
        future_scenario_list.setPlannedBatteryPower_kW(0f);
        future_scenario_list.setPlannedBatteryCapacity_kWh(0f);
        // Transport (Functions.java:1509-1566): the source petroleum-vehicle blocks are gated on
        // p_remainingTotals.getRemainingNumberOfVehiclesCompanies(...) > 0; for BOTH demos the NEIGHBOURHOODS
        // TOTAL_NR_COMP_CARS/VANS/TRUCKS are NULL (never seeded), so the gate is always false -> the creation loops
        // AND their scenario setters (setCurrentPetroleumFuel*/setPlannedEV*) never fire. Left short-circuited
        // (verbatim no-op); the transport scenario fields stay at their DTO defaults, exactly as source produces.
    }
}
