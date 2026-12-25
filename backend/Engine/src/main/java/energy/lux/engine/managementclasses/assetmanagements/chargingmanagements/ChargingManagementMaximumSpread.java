package energy.lux.engine.managementclasses.assetmanagements.chargingmanagements;

import com.anylogic.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.*;


/**
 * ChargingManagementMaximumSpread
 */
public class ChargingManagementMaximumSpread implements I_ChargingManagement {

    private GridConnection gc;
    private TimeParameters timeParameters;
    private OL_ChargingAttitude activeChargingType = OL_ChargingAttitude.BALANCE_GRID;
    private boolean v2gActive = false;

    /**
     * Default constructor
     */
    public ChargingManagementMaximumSpread( GridConnection gc, TimeParameters timeParameters) {
    	this.gc = gc;
    	this.timeParameters = timeParameters;
    }
      
    public OL_ChargingAttitude getCurrentChargingType() {
    	return activeChargingType;
    }
    
    /**
     * One of the simplest charging algorithms.
     * 
     */
    public void manageCharging(ChargePoint chargePoint, TimeVariables timeVariables) {
    	double time_h = timeVariables.getTime_h();
    	
    	for (I_ChargingRequest chargeRequest : chargePoint.getCurrentActiveChargingRequests()) {
    		chargePoint.charge(chargeRequest, chargeRequest.getRemainingAverageChargingDemand_kW(time_h), timeVariables, gc);
    	}
    }
    
	public void setV2GActive(boolean activateV2G) {
		if(activateV2G) {
			throw new RuntimeException("Trying to Activate V2G for chargingManagement MaxSpread -> Not supported");
		}
	}
	
	public boolean getV2GActive() {
		return this.v2gActive;
	}

	public boolean supportsV2G() {
		return false;
	}
	
	
    //Get parentagent
    public Agent getParentAgent() {
    	return this.gc;
    }
    
    //Store and reset states
	public void storeStatesAndReset() {
		
	}
	public void restoreStates() {
		
	}
	
	
    @Override
	public String toString() {
		return "MaxSpreadCharging: Active charging type: MAX_SPREAD: " + this.activeChargingType;

	}
}