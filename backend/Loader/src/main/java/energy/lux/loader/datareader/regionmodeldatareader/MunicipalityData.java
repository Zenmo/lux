package energy.lux.loader.datareader.regionmodeldatareader;

/**
 * MunicipalityData
 */
@lombok.Builder
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class MunicipalityData {

		//Identity & geometry
		String municipalityCode;
		String municipalityName;
		String province;
		String provinceCode;
		String resRegion;
		String resRegionCode;
		double latitude;
		double longitude;

		//PV potential
		double pvPotentieDak_TJ;
		double pvPotentieVeldLbg4_TJ;
		double pvPotentieVeldLbg10_TJ;
		double pvPotentieVeldLbg100_TJ;
		double pvPotentieWater_TJ;
		double pvPotentieTotaal_TJ;
		double pvPotentieTotaal_GWh;
		String pvKans2030;

		//Wind potential
		double windPotentieLandAantal;
		double windPotentieLand_TJ;
		double windPotentieWaterAantal;
		double windPotentieWater_TJ;
		double windPotentieTotaal_TJ;
		double windPotentieTotaal_GWh;
		double windVermogenPerTurbine_kW;

		//Energy demand totals
		double electricityDemandTotal_kWh;
		double gasDemandTotal_m3;
		String electricityDemandUnit;
		String gasDemandUnit;

		//Sector electricity demand
		double electricityDemandSectorA_kWh;
		double electricityDemandSectorBF_kWh;
		double electricityDemandSectorGI_kWh;
		double electricityDemandSectorHJ_kWh;
		double electricityDemandSectorKL_kWh;
		double electricityDemandSectorMN_kWh;
		double electricityDemandSectorOQ_kWh;
		double electricityDemandSectorRU_kWh;

		//Sector gas demand
		double gasDemandSectorA_m3;
		double gasDemandSectorBF_m3;
		double gasDemandSectorGI_m3;
		double gasDemandSectorHJ_m3;
		double gasDemandSectorKL_m3;
		double gasDemandSectorMN_m3;
		double gasDemandSectorOQ_m3;
		double gasDemandSectorRU_m3;

		//Vehicles
		int bestelautosTotal;
		int vrachtautosTotal;
}
