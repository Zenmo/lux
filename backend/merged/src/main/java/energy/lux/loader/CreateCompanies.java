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
 * Company creation, generic branch: the {@code f_createCompanies} / {@code f_createGenericCompanies} block of
 * the loader. Lifted out of {@link HeadlessLoader} unchanged (issue #10).
 *
 * <p><b>Where the name comes from:</b> the AnyLogic function {@code f_createCompanies}
 * (_alp/Agents/Zero_Loader/Code/Functions.xml) and the canvas group labelled "Create Companies"
 * (_alp/Agents/Zero_Loader/Levels/Level.level.xml).
 *
 * <p>Pure move: every member below is byte-identical to the text it had in {@code HeadlessLoader}, apart from
 * the {@code loader.} qualifier on state that stayed behind. Rename freely.
 */
final class CreateCompanies {

    private final HeadlessLoader loader;

    CreateCompanies(HeadlessLoader loader) {
        this.loader = loader;
    }

    // ------------------------------------------------------------------ companies (f_createGenericCompanies)

    /**
     * f_createCompanies (Functions.java:1988): the SURVEY branch (ZORM) runs FIRST, then generic. The survey pass
     * mutates the shared building pool (removes matched buildings from db.c_companyBuilding_data), and generic then
     * consumes the remainder — so ordering is load-bearing (a survey building not removed first would be
     * double-counted as a generic company; see creation-order constraint #2).
     *
     * <p>Headless gates the survey branch on a NON-EMPTY injected survey list (SurveyProvider) rather than
     * project.survey_type() (ProjectConfig has no survey_type field — reality deviation). Equivalent in effect:
     * Woonwijk (survey_type NONE) and fixture-less BUSINESSPARK yield an empty list -> strict no-op, leaving the
     * generic-only build byte-identical.
     */
    void createCompanies() {
        switch (loader.project.survey_type()) {                 // ZORM for BUSINESSPARK, NONE for Woonwijk
            case ZORM:
                List<Survey> surveys = SurveyProvider.loadSurveys();
                if (!surveys.isEmpty()) {
                    loader.surveyCompanies.createSurveyCompanies_Zorm(surveys);
                }
                break;
            case EXCEL:
                // f_createSurveyCompanies_Excel — not ported (no EXCEL survey demo); faithful no-op stub.
                break;
            case NONE:
                // Do nothing.
                break;
        }
        createGenericCompanies();
    }

    /**
     * f_createGenericCompanies (Functions.java:777): TWO-PHASE. Phase 1 creates one GCUtility per address_id
     * (dedupe), accumulates per-GC floor area and the RemainingTotals bookkeeping; then
     * finalizeRemainingTotalsDistributionCompanies(); Phase 2 attaches assets via f_iEAGenericCompanies. GIS
     * building creation/styling stripped. Faithful bug: {@code p_floorSurfaceArea_m2 += ...} is OUTSIDE the
     * new-GC block (accumulates per building row), while the RemainingTotals floor uses only the first row.
     */
    private void createGenericCompanies() {
        List<GCUtility> generic_company_GCs = new ArrayList<>();
        List<Building_data> buildingDataGenericCompanies = loader.buildingsInSubScope(loader.db.c_companyBuilding_data);
        for (Building_data genericCompany : buildingDataGenericCompanies) {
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
                GIS_Building b = loader.surveyCompanies.f_createGISBuilding(genericCompany, companyGC);
                companyGC.p_roofSurfaceArea_m2 += b.p_roofSurfaceArea_m2;
            } else {
                loader.surveyCompanies.f_connectGCToExistingBuilding(companyGC, existingBuilding, genericCompany);
            }
            companyGC.p_floorSurfaceArea_m2 += genericCompany.address_floor_surface_m2();
        }
        loader.p_remainingTotals.finalizeRemainingTotalsDistributionCompanies();
        for (GridConnection GCcompany : generic_company_GCs) {
            loader.surveyCompanies.f_iEAGenericCompanies(GCcompany);
        }
    }
}
