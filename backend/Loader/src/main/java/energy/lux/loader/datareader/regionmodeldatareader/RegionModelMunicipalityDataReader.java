package energy.lux.loader.datareader.regionmodeldatareader;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import energy.lux.loader.datareader.RowReader;

/**
 * Reads data_Generic/kerncijfers_gemeenten_{jaar}.csv into MunicipalityData — the gemeente-level
 * context for the buurten: RES region, renewable potential, sectoral energy demand, and the
 * bedrijfswagens totals DataReconciliationChecker checks the buurten against.
 *
 * Read this AFTER the neighbourhoods and pass their municipalityCode values as gmFilter, so only
 * the gemeenten the selection actually covers are loaded. A null gmFilter loads all of NL.
 *
 * The pv_potentie_bron / wind_potentie_bron / energie_bron columns and their _url twins are
 * deliberately not read: they document where the pipeline got a figure, not the figure itself.
 *
 * elec_verbruik_* / gas_verbruik_* carry a unit suffix (_kwh and _m3 in every export checked) and
 * are read by literal name, the same as in the buurten file.
 */
public class RegionModelMunicipalityDataReader {

	private static final String[] SECTOR_CODES = {"a", "bf", "gi", "hj", "kl", "mn", "oq", "ru"};

	public List<MunicipalityData> read(Path file, Set<String> gmFilter) throws IOException {
		List<MunicipalityData> municipalities = new ArrayList<>();

		try (RowReader r = RowReader.openIfPresent(file)) {
			while (r.next()) {
				if (!RegionModelDataReader.inGemeenteSelection(gmFilter, r.getString("gemeentecode"))) continue;
				municipalities.add(parseRow(r));
			}
		}
		return municipalities;
	}

	protected MunicipalityData parseRow(RowReader r) {
		double[] elec = new double[SECTOR_CODES.length];
		double[] gas = new double[SECTOR_CODES.length];
		for (int i = 0; i < SECTOR_CODES.length; i++) {
			elec[i] = r.getDouble("elec_verbruik_" + SECTOR_CODES[i] + "_kwh");
			gas[i] = r.getDouble("gas_verbruik_" + SECTOR_CODES[i] + "_m3");
		}

		return MunicipalityData.builder()
			.municipalityCode(r.getString("gemeentecode"))
			.municipalityName(r.getString("gemeentenaam"))
			.province(r.getString("province"))
			.provinceCode(r.getString("provinciecode"))
			.resRegion(r.getString("res_regio"))
			.resRegionCode(r.getString("res_regiocode"))
			.latitude(r.getDouble("latitude"))
			.longitude(r.getDouble("longitude"))

			.pvPotentieDak_TJ(r.getDouble("pv_potentie_dak_tj"))
			.pvPotentieVeldLbg4_TJ(r.getDouble("pv_potentie_veld_lbg4_tj"))
			.pvPotentieVeldLbg10_TJ(r.getDouble("pv_potentie_veld_lbg10_tj"))
			.pvPotentieVeldLbg100_TJ(r.getDouble("pv_potentie_veld_lbg100_tj"))
			.pvPotentieWater_TJ(r.getDouble("pv_potentie_water_tj"))
			.pvPotentieTotaal_TJ(r.getDouble("pv_potentie_totaal_tj"))
			.pvPotentieTotaal_GWh(r.getDouble("pv_potentie_totaal_gwh"))
			.pvKans2030(r.getString("pv_kans2030"))

			.windPotentieLandAantal(r.getDouble("wind_potentie_land_aantal"))
			.windPotentieLand_TJ(r.getDouble("wind_potentie_land_tj"))
			.windPotentieWaterAantal(r.getDouble("wind_potentie_water_aantal"))
			.windPotentieWater_TJ(r.getDouble("wind_potentie_water_tj"))
			.windPotentieTotaal_TJ(r.getDouble("wind_potentie_totaal_tj"))
			.windPotentieTotaal_GWh(r.getDouble("wind_potentie_totaal_gwh"))
			.windVermogenPerTurbine_kW(r.getDouble("wind_vermogen_per_turbine_kw"))

			.electricityDemandTotal_kWh(r.getDouble("elec_verbruik_totaal_kwh"))
			.gasDemandTotal_m3(r.getDouble("gas_verbruik_totaal_m3"))
			.electricityDemandUnit(r.getString("elec_eenheid"))
			.gasDemandUnit(r.getString("gas_eenheid"))

			.electricityDemandSectorA_kWh(elec[0])
			.electricityDemandSectorBF_kWh(elec[1])
			.electricityDemandSectorGI_kWh(elec[2])
			.electricityDemandSectorHJ_kWh(elec[3])
			.electricityDemandSectorKL_kWh(elec[4])
			.electricityDemandSectorMN_kWh(elec[5])
			.electricityDemandSectorOQ_kWh(elec[6])
			.electricityDemandSectorRU_kWh(elec[7])
			.gasDemandSectorA_m3(gas[0])
			.gasDemandSectorBF_m3(gas[1])
			.gasDemandSectorGI_m3(gas[2])
			.gasDemandSectorHJ_m3(gas[3])
			.gasDemandSectorKL_m3(gas[4])
			.gasDemandSectorMN_m3(gas[5])
			.gasDemandSectorOQ_m3(gas[6])
			.gasDemandSectorRU_m3(gas[7])

			//Opgeteld uit de buurt-schattingen door make_gemeenten_potentie_csv.py, dus direct vergelijkbaar met de som over de buurten
			.bestelautosTotal(r.getInt("bestelautos_totaal"))
			.vrachtautosTotal(r.getInt("vrachtautos_totaal"))
			.build();
	}
}
