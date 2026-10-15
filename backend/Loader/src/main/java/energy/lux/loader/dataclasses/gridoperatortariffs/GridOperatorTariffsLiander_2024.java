package energy.lux.loader.dataclasses.gridoperatortariffs;

import java.util.Map;

import energy.lux.engine.dataclasses.I_GridOperatorTariffs;
import energy.lux.engine.dataclasses.J_ConnectionMetaData;
import energy.lux.engine.optionlists.OL_ConnectionSizeType;

/**
 * GridOperatorTariffsLiander_2024
 */
public class GridOperatorTariffsLiander_2024 implements I_GridOperatorTariffs {
	//Data source: https://www.acm.nl/system/files/documents/tarievenblad-liander-elektriciteit-2024.xlsx   (Bijlage 2a + 2b bij Tarievenbesluit Elektriciteit 2024 Liander)
	//			&& https://www.liander.nl/tarieven  (kleinverbruik tariefblad 2024, sectie Meetdienst)

	//Additional Info:
	/*
		Opbouw kleinverbruiktarief (Liander publiceert dit expliciet als 3 delen):
		aansluitdienst (periodieke aansluitvergoeding) + transportdienst (vastrecht + capaciteitstarief) + meetdienst.
		Dat is precies de opsplitsing die deze klasse aanhoudt:
			periodicalPhyscialConnectionCapacityCosts	= aansluitdienst + meetdienst
			transportCostsTable_smallConnections		= capaciteitstarief transport
			transportCostsVastRecht_smallConnections	= vastrecht transport

		Verschillen t.o.v. Enexis (deelmarktgrenzen, bijlage 2b):
		- Liander kent GEEN aparte MS-Transport deelmarkt ("nvt" in bijlage 2b), waar Enexis MS-Transport
		  en MS-Distributie apart tarifeert. Liander heeft één MS deelmarkt.
		- Liander kent WEL een eigen HS deelmarkt (110-150 kV), die bij Enexis "n.v.t. ingaande 2009" is.
		- De grenzen liggen anders: Trafo MS/LS t/m 136 kW (Enexis 125 kW) en MS t/m 2 MW (Enexis 1500 kW).
	*/

	double vat_fr = 0.21; // 21% BTW

	double measurementServiceCostSmallConnection_eurpday = 10.431/365;	//meetdienst 10.431 EUR/jaar
	double transportCostsVastRecht_smallConnections_eurpday = 18.0072/365;	//Vastrecht transportdienst t/m 3*80A op LS.

	Map<String, Double> periodicalPhyscialConnectionCapacityCostsTable_eurpyr = Map.ofEntries(
			Map.entry("t/m 1 x 6 A (geschakeld)", 12.1146 + 10.431),
			Map.entry("t/m 1 x 10 A", 30.5976 + 10.431),
			Map.entry("> 1 x 10 A t/m 3 x 25 A", 30.5976 + 10.431),
			Map.entry("> 3 x 25 A t/m 3 x 35 A", 41.175 + 10.431),
			Map.entry("> 3 x 35 A t/m 3 x 50 A", 41.175 + 10.431),
			Map.entry("> 3 x 50 A t/m 3 x 63 A", 47.6532 + 10.431),
			Map.entry("> 3 x 63 A t/m 3 x 80 A", 47.6532 + 10.431),
			Map.entry("> 3 x 80 A t/m 100 kVA", 200.04),
			Map.entry("> 100 kVA t/m 160 kVA", 223.32),
			Map.entry("> 160 kVA t/m 1.000 kVA", 798.12),
			Map.entry("> 1.000 kVA t/m 2 MVA", 1516.8),
			Map.entry("> 2 MVA t/m 5 MVA", 10092.0),
			Map.entry("> 5 MVA t/m 10 MVA", 12024.0),
			Map.entry("> 10 MVA", 12024.0)
			);

	Map<String, Double> transportCostsTable_smallConnections_eurpday = Map.ofEntries(
			Map.entry("t/m 1 x 6 A (geschakeld)", 3.4038/365),
			Map.entry("t/m 1 x 10 A", 34.038/365),
			Map.entry("> 1 x 10 A t/m 3 x 25 A", 272.304/365),
			Map.entry("> 3 x 25 A t/m 3 x 35 A", 1361.52/365),
			Map.entry("> 3 x 35 A t/m 3 x 50 A", 2042.28/365),
			Map.entry("> 3 x 50 A t/m 3 x 63 A", 2723.04/365),
			Map.entry("> 3 x 63 A t/m 3 x 80 A", 3403.8/365)
			);

	Map<String, Double> transportCostsTable_largeConnections_normalTarif_eurpkWh = Map.ofEntries(
			Map.entry("LS (contract vermogen t/m 50 kW)", 0.0677),
			Map.entry("Trafo MS/LS (contract vermogen meer dan 50 kW t/m 136 kW)", 0.0195),
			Map.entry("MS (contract vermogen meer dan 136 kW t/m 2 MW)", 0.0195),
			Map.entry("Trafo HS+TS/MS > 2 MW", 0.0),
			Map.entry("TS > 2 MW", 0.0),
			Map.entry("HS > 2 MW", 0.0)
			);
	Map<String, Double> transportCostsTable_largeConnections_lowTarif_eurpkWh = Map.ofEntries( //Between 23:00 and 7:00
			Map.entry("LS (contract vermogen t/m 50 kW)", 0.0359),
			Map.entry("Trafo MS/LS (contract vermogen meer dan 50 kW t/m 136 kW)", 0.0195),
			Map.entry("MS (contract vermogen meer dan 136 kW t/m 2 MW)", 0.0195),
			Map.entry("Trafo HS+TS/MS > 2 MW", 0.0),
			Map.entry("TS > 2 MW", 0.0),
			Map.entry("HS > 2 MW", 0.0)
			);
	Map<String, Double> maxPeakPowerCostsTable_eurpkWpmonth = Map.ofEntries(
			Map.entry("LS (contract vermogen t/m 50 kW)", 0.0),
			Map.entry("Trafo MS/LS (contract vermogen meer dan 50 kW t/m 136 kW)", 3.2),
			Map.entry("MS (contract vermogen meer dan 136 kW t/m 2 MW)", 3.2),
			Map.entry("Trafo HS+TS/MS > 2 MW", 5.06),
			Map.entry("TS > 2 MW", 4.57),
			Map.entry("HS > 2 MW", 2.33)
			);
	Map<String, Double> contractCapacityCostsTable_eurpkWpyr = Map.ofEntries(
			Map.entry("LS (contract vermogen t/m 50 kW)", 16.2),
			Map.entry("Trafo MS/LS (contract vermogen meer dan 50 kW t/m 136 kW)", 42.48),
			Map.entry("MS (contract vermogen meer dan 136 kW t/m 2 MW)", 26.76),
			Map.entry("Trafo HS+TS/MS > 2 MW", 43.8),
			Map.entry("TS > 2 MW", 43.32),
			Map.entry("HS > 2 MW", 22.44)
			);
	Map<String, Double> baseContractCapacityCostsTable_eurpyr = Map.ofEntries(
			Map.entry("LS (contract vermogen t/m 50 kW)", 18.0),
			Map.entry("Trafo MS/LS (contract vermogen meer dan 50 kW t/m 136 kW)", 441.0),
			Map.entry("MS (contract vermogen meer dan 136 kW t/m 2 MW)", 441.0),
			Map.entry("Trafo HS+TS/MS > 2 MW", 2760.0),
			Map.entry("TS > 2 MW", 2760.0),
			Map.entry("HS > 2 MW", 2760.0)
			);

	/**
     * Default constructor
     */
    public GridOperatorTariffsLiander_2024() {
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
    			contractCapacityUsedForCalculation_kW = connectionMetaData.getContractedDeliveryCapacity_kW(); //Bij zowel afname als teruglevering is de contractwaarde levering leidend.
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
    	if(physicalCapacity_kW <=1.38) {
    		keyString = "t/m 1 x 6 A (geschakeld)";
    	}
    	else if(physicalCapacity_kW <=2.3) {
    		keyString = "t/m 1 x 10 A";
    	}
    	else if(physicalCapacity_kW <=17.25) {
    		keyString = "> 1 x 10 A t/m 3 x 25 A";
    	}
    	else if(physicalCapacity_kW <=24.15) {
    		keyString = "> 3 x 25 A t/m 3 x 35 A";
    	}
    	else if(physicalCapacity_kW <=34.5) {
    		keyString = "> 3 x 35 A t/m 3 x 50 A";
    	}
    	else if(physicalCapacity_kW <=43.47) {
    		keyString = "> 3 x 50 A t/m 3 x 63 A";
    	}
    	else if(physicalCapacity_kW <=55.2) {
    		keyString = "> 3 x 63 A t/m 3 x 80 A";
    	}
    	else if(physicalCapacity_kW <=100) {
    		keyString = "> 3 x 80 A t/m 100 kVA";
    	}
    	else if(physicalCapacity_kW <=160) {
    		keyString = "> 100 kVA t/m 160 kVA";
    	}
    	else if(physicalCapacity_kW <=1000) {
    		keyString = "> 160 kVA t/m 1.000 kVA";
    	}
    	else if(physicalCapacity_kW <=2000) {
    		keyString = "> 1.000 kVA t/m 2 MVA";
    	}
    	else if(physicalCapacity_kW <=5000) {
    		keyString = "> 2 MVA t/m 5 MVA";
    	}
    	else if(physicalCapacity_kW <=10000) {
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

		double contractCapacityUsedForCalculation_kW =0;
		if(connectionMetaData.getContractedDeliveryCapacity_kW() > 0) {
			contractCapacityUsedForCalculation_kW = connectionMetaData.getContractedDeliveryCapacity_kW();
		}
		else if(connectionMetaData.getContractedFeedinCapacity_kW() > 0){
			contractCapacityUsedForCalculation_kW = connectionMetaData.getContractedFeedinCapacity_kW();
		}
		double physicalCapacity_kW = connectionMetaData.getPhysicalCapacity_kW();

        if(contractCapacityUsedForCalculation_kW <=50) {
    		keyString = "LS (contract vermogen t/m 50 kW)";
    	}
    	else if(contractCapacityUsedForCalculation_kW <=136) {
    		keyString = "Trafo MS/LS (contract vermogen meer dan 50 kW t/m 136 kW)";
    	}
    	else if(contractCapacityUsedForCalculation_kW <=2000) {
    		keyString = "MS (contract vermogen meer dan 136 kW t/m 2 MW)";
    	}
    	//Boven 2 MW splitst de ACM op fysieke aansluitwijze (1-25 kV / 25-50 kV / 110-150 kV). Benaderd met fysieke capaciteit:
    	else if(physicalCapacity_kW <=10_000) {	// t/m 10 MVA is de bovenste PAV-staffel van Liander -> aangesloten via trafo op MS.
    		keyString = "Trafo HS+TS/MS > 2 MW";
    	}
    	else if(physicalCapacity_kW <=100_000) {	
    		keyString = "TS > 2 MW";
    	}
    	else{
    		keyString = "HS > 2 MW";
    	}
    	return keyString;
    }



    @Override
	public String toString() {
		return super.toString();
	}

}
