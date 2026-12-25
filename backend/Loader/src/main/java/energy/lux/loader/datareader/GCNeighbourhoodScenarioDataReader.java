package energy.lux.loader.datareader;

import java.io.IOException;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import energy.lux.engine.dataclasses.RegionScenarioData;
import energy.lux.engine.dataclasses.VehicleFleetData;
import energy.lux.engine.optionlists.OL_VehicleType;
import energy.lux.loader.LoaderProjectSettings;

/**
 * Reads GCNeighbourhoodScenarios_{project} into one RegionScenarioData per buurt, keyed by nbhcode.
 *
 * Read whole and indexed up front rather than scanned per buurt: GCNeighbourhoodDataReader needs one lookup per
 * neighbourhood, so a scan would be O(buurten x rows) where a map is O(rows) once and O(1) each.
 *
 * Every field of the record is nullable and every cell is read with the nullable getters, so an empty cell
 * arrives as null and stays that way. Whole groups are empty today -- district heating, WEQ/RES planning and
 * the heat strategy have no source in the buurten CSV -- and null is how that is said.
 */
public class GCNeighbourhoodScenarioDataReader {

	protected static final String GCNEIGHBOURHOODSCENARIOS_DATA_FILE_NAME_PREFIX = "GCNeighbourhoodScenarios_";

	private static final String[] EV_PROJECTION_SCENARIOS = {"LOW", "MIDDLE", "HIGH"};
	private static final int[] EV_PROJECTION_YEARS = {2025, 2030, 2040, 2050};
	private static final String[] DWELLING_TYPES = {"apartments", "terraced_houses", "semi_detached_houses", "detached_houses"};
	private static final String[] CONSTRUCTION_PERIODS = {"before_1945", "1945_1964", "1965_1984", "1985_2004", "2005_present", "future"};

	/** nbhcode -> its scenario data. Absent from the map when the file has no row for that buurt. */
	public Map<String, RegionScenarioData> read(Path dataDir, LoaderProjectSettings project) throws IOException {
		Map<String, RegionScenarioData> byNeighbourhood = new HashMap<>();
		try (RowReader r = DataReader.openRowFile(dataDir, GCNEIGHBOURHOODSCENARIOS_DATA_FILE_NAME_PREFIX + project.project_name())) {
			while (r.next()) {
				String code = r.getString("nbhcode");
				if (code == null || code.isEmpty()) {
					continue;
				}
				byNeighbourhood.put(code, parseRow(r));
			}
		}
		return byNeighbourhood;
	}

	protected RegionScenarioData parseRow(RowReader r) {
		return RegionScenarioData.builder()
				.vehicleFleetProjection(fleetProjection(r))

				.percentageSingleFamilyHomes_pct(r.getDoubleN("percentagesinglefamilyhomes_pct"))
				.percentageRowHomes_pct(r.getDoubleN("percentagerowhomes_pct"))
				.percentageCornerHomes_pct(r.getDoubleN("percentagecornerhomes_pct"))
				.percentageSemiDetachedHomes_pct(r.getDoubleN("percentagesemidetachedhomes_pct"))
				.percentageDetachedHomes_pct(r.getDoubleN("percentagedetachedhomes_pct"))
				.percentageMultiFamilyHomes_pct(r.getDoubleN("percentagemultifamilyhomes_pct"))
				.percentageOwnerOccupied_pct(r.getDoubleN("percentageowneroccupied_pct"))
				.percentageRental_pct(r.getDoubleN("percentagerental_pct"))
				.percentageOwnedByHousingCorporation_pct(r.getDoubleN("percentageownedbyhousingcorporation_pct"))
				.percentageOwnedByOtherLandlords_pct(r.getDoubleN("percentageownedbyotherlandlords_pct"))
				.percentageOwnershipUnknown_pct(r.getDoubleN("percentageownershipunknown_pct"))
				.percentageBuiltBefore2000_pct(r.getDoubleN("percentagebuiltbefore2000_pct"))
				.percentageBuiltFrom2000_pct(r.getDoubleN("percentagebuiltfrom2000_pct"))
				.percentageDistrictHeatingCBS_pct(r.getDoubleN("percentagedistrictheatingcbs_pct"))

				.mostCommonPostcode(r.getString("mostcommonpostcode"))
				.coveragePercentageOfMostCommonPostcode(r.getDoubleN("coveragepercentageofmostcommonpostcode"))
				.addressDensity(r.getDoubleN("addressdensity"))
				.urbanityDegree(r.getIntN("urbanitydegree"))

				.averageElectricityFeedInHouseholds_kWhpHousehold(r.getDoubleN("avgelectricitfeedinhouseholds_kwhphousehold"))

				.rooftopSolarRemainingPotentialCompanies_kW(r.getDoubleN("rooftopsolarremainingpotentialcompanies_kw"))
				.rooftopSolarRemainingPotentialHouses_kW(r.getDoubleN("rooftopsolarremainingpotentialhouses_kw"))
				.numberOfSolarInstallations(r.getIntN("nbofsolarinstallations"))

				.districtHeatingPrivate_h35(r.getDoubleN("districtheatingprivate_h35"))
				.districtHeatingSocialHousing_h35(r.getDoubleN("districtheatingsocialhousing_h35"))
				.districtHeatingVve_h35(r.getDoubleN("districtheatingvve_h35"))
				.districtHeatingUtility_h35(r.getDoubleN("districtheatingutility_h35"))
				.districtHeatingTotal_h35(r.getDoubleN("districtheatingtotal_h35"))
				.districtHeatingPrivate_h50(r.getDoubleN("districtheatingprivate_h50"))
				.districtHeatingSocialHousing_h50(r.getDoubleN("districtheatingsocialhousing_h50"))
				.districtHeatingVve_h50(r.getDoubleN("districtheatingvve_h50"))
				.districtHeatingUtility_h50(r.getDoubleN("districtheatingutility_h50"))
				.districtHeatingTotal_h50(r.getDoubleN("districtheatingtotal_h50"))
				.districtHeatingPrivate_totalWEQ(r.getDoubleN("districtheatingprivate_totweq"))
				.districtHeatingSocialHousing_totalWEQ(r.getDoubleN("districtheatingsocialhousing_totweq"))
				.districtHeatingVve_totalWEQ(r.getDoubleN("districtheatingvve_totweq"))
				.districtHeatingUtility_totalWEQ(r.getDoubleN("districtheatingutility_totweq"))
				.districtHeatingTotal_totalWEQ(r.getDoubleN("districtheatingtotal_totweq"))

				.wtpActiedoelen(r.getString("wtpactiedoelen"))
				.wtpEnergiedragers(r.getString("wtpenergiedragers"))
				.wtpEnergiebronnenZOmz(r.getString("wtpenergiebronnenzomz"))
				.wtpWngCheck(r.getString("wtpwngcheck"))
				.wtpWngTypeWnet(r.getString("wtpwngtypewnet"))
				.wtpUtilCheck(r.getString("wtputilcheck"))

				.heatStrategy(r.getString("heatstrategy"))
				.heatStrategyChangeHistory(r.getString("heatstrategychangehistory"))
				.heatStrategyRealized(r.getBooleanN("heatstrategyrealized"))

				.districtHeatingPlanned_utility_WEQ(r.getDoubleN("districtheatingplanned_utility_weq"))
				.districtHeatingPlanned_households_WEQ(r.getDoubleN("districtheatingplanned_households_weq"))
				.total_utility_WEQ(r.getDoubleN("total_utility_weq"))
				.total_households_WEQ(r.getDoubleN("total_households_weq"))
				.RESPVPlanned_kW(r.getDoubleN("respvplanned_kw"))
				.RESWindPlanned_kW(r.getDoubleN("reswindplanned_kw"))

				.dwellingsPerTypeAndPeriod(typePeriodMatrix(r, "dwellings_"))
				.floorArea_m2PerTypeAndPeriod(typePeriodMatrix(r, "floorarea_m2_"))
				.build();
	}

	protected static double[][] typePeriodMatrix(RowReader r, String columnPrefix) {
		double[][] matrix = new double[DWELLING_TYPES.length][CONSTRUCTION_PERIODS.length];
		boolean hasValue = false;
		for (int t = 0; t < DWELLING_TYPES.length; t++) {
			for (int p = 0; p < CONSTRUCTION_PERIODS.length; p++) {
				Double value = r.getDoubleN(columnPrefix + DWELLING_TYPES[t] + "_" + CONSTRUCTION_PERIODS[p]);
				if (value != null) {
					matrix[t][p] = value;
					hasValue = true;
				}
			}
		}
		return hasValue ? matrix : null;
	}

	protected Map<String, Map<Integer, Map<OL_VehicleType, VehicleFleetData>>> fleetProjection(RowReader r) {
		Map<String, Map<Integer, Map<OL_VehicleType, VehicleFleetData>>> projection = new LinkedHashMap<>();
		for (String scenario : EV_PROJECTION_SCENARIOS) {
			Map<Integer, Map<OL_VehicleType, VehicleFleetData>> perYear = new LinkedHashMap<>();
			for (int year : EV_PROJECTION_YEARS) {
				Map<OL_VehicleType, VehicleFleetData> perVehicleType = new EnumMap<>(OL_VehicleType.class);
				for (OL_VehicleType vehicleType : new OL_VehicleType[]{OL_VehicleType.CAR, OL_VehicleType.VAN, OL_VehicleType.TRUCK}) {
					perVehicleType.put(vehicleType, fleet(r, scenario, year, vehicleType));
				}
				perYear.put(year, perVehicleType);
			}
			projection.put(scenario, perYear);
		}
		return projection;
	}

	protected static VehicleFleetData fleet(RowReader r, String scenario, int year, OL_VehicleType vehicleType) {
		String prefix = "vehiclefleetprojection_" + scenario.toLowerCase(Locale.ROOT) + "_" + year + "_" + vehicleType.name().toLowerCase(Locale.ROOT) + "_";
		return VehicleFleetData.builder()
				.numberOfElectric(r.getIntN(prefix + "nbofelectric"))
				.numberOfHydrogen(r.getIntN(prefix + "nbofhydrogen"))
				.numberOfGasoline(r.getIntN(prefix + "nbofgasoline"))
				.numberOfDiesel(r.getIntN(prefix + "nbofdiesel"))
				.numberOfHybrid(r.getIntN(prefix + "nbofhybrid"))
				.build();
	}
}
