package energy.lux.loader.dataclasses.gridoperatortariffs;

import java.util.Map;

import energy.lux.engine.dataclasses.I_GridOperatorTariffs;
import energy.lux.engine.dataclasses.J_ConnectionMetaData;
import energy.lux.engine.optionlists.OL_ConnectionSizeType;

/**
 * GridOperatorTariffsStedin_2025
 */
public class GridOperatorTariffsStedin_2025 implements I_GridOperatorTariffs {
	//Data source: https://www.acm.nl/system/files/documents/tarievenblad-stedin-elektriciteit-2025.xlsx   (Bijlage 2a + 2b bij Tarievenbesluit Elektriciteit 2025 Stedin)
	//			&&	https://www.stedin.net/-/media/project/online/files/tarieven/tarieven-2025/tarieven-2025-elektriciteit-kleinverbruik.pdf   (kleinverbruik, incl. metertarief)

	//Additional Info:
	/*
		Opbouw kleinverbruiktarief (Stedin voorbeeldberekening, tabel 5):
		vastrecht transport + capaciteitstarief transport + periodieke aansluitvergoeding + meettarief.
		Dat is precies de opsplitsing die deze klasse aanhoudt:
			periodicalPhyscialConnectionCapacityCosts	= periodieke aansluitvergoeding + meettarief
			transportCostsTable_smallConnections		= capaciteitstarief transport
			transportCostsVastRecht_smallConnections	= vastrecht transport

		Stedin tariefblad kleinverbruik: "Bij afnemers die uitsluitend terug leveren over hun aansluiting
		brengt Stedin geen capaciteitstarief in rekening." -> zelfde systematiek als Enexis.

		Verschillen t.o.v. Enexis (deelmarktgrenzen, bijlage 2b):
		- Stedin kent GEEN aparte MS-Transport deelmarkt ("NVT" in bijlage 2b), waar Enexis MS-Transport
		  en MS-Distributie apart tarifeert. Stedin heeft één MS deelmarkt.
		- Stedin kent geen HS deelmarkt ("NVT").
		- De grenzen liggen anders: Trafo MS/LS t/m 150 kW (Enexis 125 kW).
	*/

	double vat_fr = 0.21; // 21% BTW

	//Meettarief: staat NIET in het ACM tariefblad, wel in het Stedin kleinverbruik tariefblad (tabel 4 Metertarieven).
	double measurementServiceCostSmallConnection_eurpday = 37.06/365;
	double transportCostsVastRecht_smallConnections_eurpday = 18.0/365;	//Vastrecht transportdienst t/m 3*80A op LS. Assumed as contract capacity costs for small consumers.

	//Periodieke aansluitvergoeding (PAV). Kleinverbruik incl. meettarief.
	//NOTE: onbemeten aansluitingen worden niet apart gemodelleerd - alles telt als bemeten, net als bij Enexis.
	Map<String, Double> periodicalPhyscialConnectionCapacityCostsTable_eurpyr = Map.ofEntries(
			//Small
			Map.entry("t/m 1 x 6 A (geschakeld)", 17.30 + 37.06),
			Map.entry("t/m 1 x 10 A", 44.50 + 37.06),
			Map.entry("> 1 x 10 A t/m 3 x 25 A", 44.50 + 37.06),
			Map.entry("> 3 x 25 A t/m 3 x 35 A", 74.44 + 37.06),
			Map.entry("> 3 x 35 A t/m 3 x 50 A", 74.44 + 37.06),
			Map.entry("> 3 x 50 A t/m 3 x 63 A", 74.44 + 37.06),
			Map.entry("> 3 x 63 A t/m 3 x 80 A", 74.44 + 37.06),

			//Large
			Map.entry("> 3 x 80 A t/m 175 kVA", 164.3),
			Map.entry("> 175 kVA t/m 1.750 kVA", 1455.5),
			Map.entry("> 1.750 kVA t/m 5 MVA", 3642.0),
			Map.entry("> 5 MVA t/m 10 MVA", 16950.0),
			Map.entry("> 10 MVA", 16950.0) //MAATWERK -> assumed same as 5-10 MVA.
			);

	//Capaciteitstarief transportdienst kleinverbruik. Stedin: kW tarief 73.00 EUR/rekencapaciteit/jaar.
	Map<String, Double> transportCostsTable_smallConnections_eurpday = Map.ofEntries(
			//Small
			Map.entry("t/m 1 x 6 A (geschakeld)", 3.65/365),
			Map.entry("t/m 1 x 10 A", 36.5/365),
			Map.entry("> 1 x 10 A t/m 3 x 25 A", 292.0/365),
			Map.entry("> 3 x 25 A t/m 3 x 35 A", 1460.0/365),
			Map.entry("> 3 x 35 A t/m 3 x 50 A", 2190.0/365),
			Map.entry("> 3 x 50 A t/m 3 x 63 A", 2920.0/365),
			Map.entry("> 3 x 63 A t/m 3 x 80 A", 3650.0/365)
			);

	Map<String, Double> transportCostsTable_largeConnections_normalTarif_eurpkWh = Map.ofEntries(
			//Large
			Map.entry("LS (contract vermogen t/m 50 kW)", 0.075),
			Map.entry("Trafo MS/LS (contract vermogen meer dan 50 kW t/m 150 kW)", 0.0198),
			Map.entry("MS (contract vermogen meer dan 150 kW t/m 1500 kW)", 0.0198),
			Map.entry("Trafo HS+TS/MS > 1500 kW", 0.0),
			Map.entry("TS > 1500 kW", 0.0)
			);
	Map<String, Double> transportCostsTable_largeConnections_lowTarif_eurpkWh = Map.ofEntries( //Between 23:00 and 7:00
			//Large
			Map.entry("LS (contract vermogen t/m 50 kW)", 0.046),
			Map.entry("Trafo MS/LS (contract vermogen meer dan 50 kW t/m 150 kW)", 0.0198),
			Map.entry("MS (contract vermogen meer dan 150 kW t/m 1500 kW)", 0.0198),
			Map.entry("Trafo HS+TS/MS > 1500 kW", 0.0),
			Map.entry("TS > 1500 kW", 0.0)
			);

	Map<String, Double> maxPeakPowerCostsTable_eurpkWpmonth = Map.ofEntries(
			//Large
			Map.entry("LS (contract vermogen t/m 50 kW)", 0.0),	//ACM kent geen "kW max per maand" op LS.
			Map.entry("Trafo MS/LS (contract vermogen meer dan 50 kW t/m 150 kW)", 3.1),
			Map.entry("MS (contract vermogen meer dan 150 kW t/m 1500 kW)", 3.1),
			Map.entry("Trafo HS+TS/MS > 1500 kW", 5.3),
			Map.entry("TS > 1500 kW", 4.15)
			);
	Map<String, Double> contractCapacityCostsTable_eurpkWpyr = Map.ofEntries(
			//Large
			Map.entry("LS (contract vermogen t/m 50 kW)", 18.6),
			Map.entry("Trafo MS/LS (contract vermogen meer dan 50 kW t/m 150 kW)", 47.22),
			Map.entry("MS (contract vermogen meer dan 150 kW t/m 1500 kW)", 24.3),
			Map.entry("Trafo HS+TS/MS > 1500 kW", 45.5),
			Map.entry("TS > 1500 kW", 37.54)
			);
	Map<String, Double> baseContractCapacityCostsTable_eurpyr = Map.ofEntries(
			//Large
			Map.entry("LS (contract vermogen t/m 50 kW)", 18.0),
			Map.entry("Trafo MS/LS (contract vermogen meer dan 50 kW t/m 150 kW)", 441.0),
			Map.entry("MS (contract vermogen meer dan 150 kW t/m 1500 kW)", 441.0),
			Map.entry("Trafo HS+TS/MS > 1500 kW", 2760.0),
			Map.entry("TS > 1500 kW", 2760.0)
			);
	/**
     * Default constructor
     */
    public GridOperatorTariffsStedin_2025() {
    }

    public double getPhysicalCapacityCost_eurpyr(J_ConnectionMetaData connectionMetaData){
    	if(connectionMetaData.getPhysicalCapacity_kW() <= 0) {
    		return 0;
    	}
    	else {
        	return periodicalPhyscialConnectionCapacityCostsTable_eurpyr.get(getPhysicalConnectionKey(connectionMetaData));
    	}
    }

    public double getContractCapacityCost_eurpyr(J_ConnectionMetaData connectionMetaData){
    	if(connectionMetaData.getConnectionSizeType() == OL_ConnectionSizeType.SMALL_CONNECTION) {
    		return 365 * transportCostsVastRecht_smallConnections_eurpday;
    	}
    	else {
    		String keyString = getLargeConnectionContractKey(connectionMetaData);
    		double baseContractCapacityCosts_eurpyr = baseContractCapacityCostsTable_eurpyr.get(keyString);
    		double contractCapacityUsedForCalculation_kW =0;
    		if(connectionMetaData.getContractedDeliveryCapacity_kW() > 0) {
    			contractCapacityUsedForCalculation_kW = connectionMetaData.getContractedDeliveryCapacity_kW(); //Stedin: bij uitsluitend teruglevering wordt geen capaciteitstarief in rekening gebracht.
    		}
    		else if(connectionMetaData.getContractedFeedinCapacity_kW() > 0){
    			contractCapacityUsedForCalculation_kW = connectionMetaData.getContractedFeedinCapacity_kW();
    		}
    		double contractSizeDependendContractCapacityCost = contractCapacityUsedForCalculation_kW * contractCapacityCostsTable_eurpkWpyr.get(keyString);
    		return baseContractCapacityCosts_eurpyr + contractSizeDependendContractCapacityCost;
    	}
    }

    public double getTransportCost_eur(J_ConnectionMetaData connectionMetaData, double transportedElectricity_kWh){
    	if(connectionMetaData.getConnectionSizeType() == OL_ConnectionSizeType.SMALL_CONNECTION) {
    		return 365 * transportCostsTable_smallConnections_eurpday.get(getPhysicalConnectionKey(connectionMetaData));
    	}
    	else { //NOTE: EVERYTHING IS COUNTED AS NORMAL TARIF FOR NOW: ONLY SMALLEST GROUP HAS DIFFERENCE IN COST
    		return transportedElectricity_kWh*transportCostsTable_largeConnections_normalTarif_eurpkWh.get(getLargeConnectionContractKey(connectionMetaData));
    	}
    }

    public double getMonthlyPeakCost_eur(J_ConnectionMetaData connectionMetaData, double monthlyPeakLoad_kW){
    	if(connectionMetaData.getConnectionSizeType() == OL_ConnectionSizeType.SMALL_CONNECTION) {
    		return 0;
    	}
    	else {
    		return monthlyPeakLoad_kW*maxPeakPowerCostsTable_eurpkWpmonth.get(getLargeConnectionContractKey(connectionMetaData));
    	}
    }
    
    public double getContractCapacityFixedCost_eurpyr(J_ConnectionMetaData connectionMetaData){
    	if(connectionMetaData.getConnectionSizeType() == OL_ConnectionSizeType.SMALL_CONNECTION) {
    		return 365 * transportCostsVastRecht_smallConnections_eurpday;
    	}
    	return baseContractCapacityCostsTable_eurpyr.get(getLargeConnectionContractKey(connectionMetaData));
    }
    
    public double getContractCapacityPrice_eurpkWpyr(J_ConnectionMetaData connectionMetaData){
    	if(connectionMetaData.getConnectionSizeType() == OL_ConnectionSizeType.SMALL_CONNECTION) {
    		return 0.0;
    	}
    	return contractCapacityCostsTable_eurpkWpyr.get(getLargeConnectionContractKey(connectionMetaData));
    }
    
    public double getContractCapacityCharged_kW(J_ConnectionMetaData connectionMetaData){
    	if(connectionMetaData.getContractedDeliveryCapacity_kW() > 0) {
    		return connectionMetaData.getContractedDeliveryCapacity_kW();
    	}
    	else if(connectionMetaData.getContractedFeedinCapacity_kW() > 0){
    		return connectionMetaData.getContractedFeedinCapacity_kW();
    	}
    	return 0.0;
    }
    
    public double getTransportPrice_eurpkWh(J_ConnectionMetaData connectionMetaData){
    	if(connectionMetaData.getConnectionSizeType() == OL_ConnectionSizeType.SMALL_CONNECTION) {
    		return 0.0;
    	}
    	return transportCostsTable_largeConnections_normalTarif_eurpkWh.get(getLargeConnectionContractKey(connectionMetaData));
    }
    
    public double getMonthlyPeakPrice_eurpkWpmonth(J_ConnectionMetaData connectionMetaData){
    	if(connectionMetaData.getConnectionSizeType() == OL_ConnectionSizeType.SMALL_CONNECTION) {
    		return 0.0;
    	}
    	return maxPeakPowerCostsTable_eurpkWpmonth.get(getLargeConnectionContractKey(connectionMetaData));
    }

    private String getPhysicalConnectionKey(J_ConnectionMetaData connectionMetaData) {
    	String keyString = null;
    	double physicalCapacity_kW = connectionMetaData.getPhysicalCapacity_kW();
    	if(physicalCapacity_kW <= 1.38) {
    		keyString = "t/m 1 x 6 A (geschakeld)";
    	}
    	else if(physicalCapacity_kW <= 2.3) {
    		keyString = "t/m 1 x 10 A";
    	}
    	else if(physicalCapacity_kW <= 17.25) {
    		keyString = "> 1 x 10 A t/m 3 x 25 A";
    	}
    	else if(physicalCapacity_kW <= 24.15) {
    		keyString = "> 3 x 25 A t/m 3 x 35 A";
    	}
    	else if(physicalCapacity_kW <= 34.5) {
    		keyString = "> 3 x 35 A t/m 3 x 50 A";
    	}
    	else if(physicalCapacity_kW <= 43.47) {
    		keyString = "> 3 x 50 A t/m 3 x 63 A";
    	}
    	else if(physicalCapacity_kW <= 55.2) {
    		keyString = "> 3 x 63 A t/m 3 x 80 A";
    	}
    	else if(physicalCapacity_kW <= 175) {
    		keyString = "> 3 x 80 A t/m 175 kVA";
    	}
    	else if(physicalCapacity_kW <= 1750) {
    		keyString = "> 175 kVA t/m 1.750 kVA";
    	}
    	else if(physicalCapacity_kW <= 5000) {
    		keyString = "> 1.750 kVA t/m 5 MVA";
    	}
    	else if(physicalCapacity_kW <= 10000) {
    		keyString = "> 5 MVA t/m 10 MVA";
    	}
    	else{// if(physicalCapacity_kW >10000) {
    		keyString = "> 10 MVA";
    	}
    	return keyString;
    }

    private String getLargeConnectionContractKey(J_ConnectionMetaData connectionMetaData) {
    	String keyString = null;

    	if(connectionMetaData.getConnectionSizeType() == OL_ConnectionSizeType.SMALL_CONNECTION) {
    		throw new RuntimeException("getLargeConnectionContractKey not useable for small connnection meta data.");
    	}

		double contractCapacityUsedForCalculation_kW = 0;
		if(connectionMetaData.getContractedDeliveryCapacity_kW() > 0) {
			contractCapacityUsedForCalculation_kW = connectionMetaData.getContractedDeliveryCapacity_kW();
		}
		else if(connectionMetaData.getContractedFeedinCapacity_kW() > 0){
			contractCapacityUsedForCalculation_kW = connectionMetaData.getContractedFeedinCapacity_kW();
		}
		double physicalCapacity_kW = connectionMetaData.getPhysicalCapacity_kW();

        if(contractCapacityUsedForCalculation_kW <= 50) {
    		keyString = "LS (contract vermogen t/m 50 kW)";
    	}
    	else if(contractCapacityUsedForCalculation_kW <= 150) {
    		keyString = "Trafo MS/LS (contract vermogen meer dan 50 kW t/m 150 kW)";
    	}
    	else if(contractCapacityUsedForCalculation_kW <= 1500) {
    		keyString = "MS (contract vermogen meer dan 150 kW t/m 1500 kW)";
    	}
    	//Boven 1,5 MW splitst de ACM op fysieke aansluitwijze (Trafo HS+TS/MS of TS). Benaderd met fysieke capaciteit:
    	else if(physicalCapacity_kW <= 100_000) {
    		keyString = "Trafo HS+TS/MS > 1500 kW";
    	}
    	else{// if(physicalCapacity_kW >100_000) {
    		keyString = "TS > 1500 kW";
    	}
    	return keyString;
    }



    @Override
	public String toString() {
		return super.toString();
	}

}
