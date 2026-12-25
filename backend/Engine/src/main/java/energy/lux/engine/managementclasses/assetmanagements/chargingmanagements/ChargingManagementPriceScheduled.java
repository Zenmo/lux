package energy.lux.engine.managementclasses.assetmanagements.chargingmanagements;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_ChargingAttitude;
import energy.lux.engine.utils.DoubleCompare;
import java.util.*;
import zeroPackage.*;

/**
 * ChargingManagementPriceScheduled
 */
public class ChargingManagementPriceScheduled implements I_ChargingManagement {
    private GridConnection gc;
    private TimeParameters timeParameters;
    private OL_ChargingAttitude activeChargingType = OL_ChargingAttitude.PRICE_MARKET_FEEDBACK;
    private double marketFeedback_eurpMWhpkW = 40;
    // PLACEHOLDER VALUE!
    // This management does not support V2G
    private boolean v2gActive = false;
    // These two lists always hold the same charging requests: the ones that already have a schedule.
    private List<I_ChargingRequest> previousChargingRequests = new ArrayList<>();
    private List<ActiveSession> activeSessions = new ArrayList<>();
    // Restore the live simulation state after a rapid run
    private List<I_ChargingRequest> previousChargingRequestsStored;
    private List<ActiveSession> activeSessionsStored;

    /**
     * Default constructor
     */
    public ChargingManagementPriceScheduled(GridConnection gc, TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
    }

    public OL_ChargingAttitude getCurrentChargingType() {
        return activeChargingType;
    }

    public double getMarketFeedback_eurpMWhpkW() {
        return marketFeedback_eurpMWhpkW;
    }

    public void setMarketFeedback_eurpMWhpkW(double marketFeedback_eurpMWhpkW) {
        this.marketFeedback_eurpMWhpkW = marketFeedback_eurpMWhpkW;
    }

    public void abortSession(I_ChargingRequest chargingRequest) {
        previousChargingRequests.remove(chargingRequest);
        ActiveSession session = findFirst(activeSessions, x -> x.chargingRequest == chargingRequest);
        activeSessions.remove(session);
    }

    public void setV2GActive(boolean activateV2G) {
        throw new RuntimeException("ChargingManagementPriceScheduled does not support V2G charging!");
    }

    public boolean getV2GActive() {
        return this.v2gActive;
    }

    public boolean supportsV2G() {
        return false;
    }

    public void restoreStates() {
        previousChargingRequests = previousChargingRequestsStored;
        activeSessions = activeSessionsStored;
    }

    @Override
    public String toString() {
        return "Active charging type: " + this.activeChargingType;
    }

    /**
     * This charging strategy creates a charging schedule that is quasi-cost-optimal, and allows the
     * inclusion of a market feedback mechanism to reduce excessive charging spikes during minimal
     * price differences.
     */
    public void manageCharging(ChargePoint chargePoint, TimeVariables timeVariables) {
        double time_h = timeVariables.getTime_h();
        double timeStep_h = this.timeParameters.getTimeStep_h();
        List<I_ChargingRequest> currentChargingRequests = chargePoint.getCurrentActiveChargingRequests();
        abortSessionsWithChangedLeaveTime(currentChargingRequests);
        for (I_ChargingRequest chargingRequest : currentChargingRequests) {
            if (!previousChargingRequests.contains(chargingRequest)) {
                double duration_h = chargingRequest.getLeaveTime_h() - time_h;
                if (duration_h <= 0) {
                    traceln("ChargingRequest starting after endtime! Duration_h: %s", duration_h);
                }
                int length = (int) ceil(duration_h / timeParameters.getTimeStep_h());
                // Can be negative if recharging is not needed for next trip!
                double chargeNeedForNextTrip_kWh =
                        chargingRequest.getStorageCapacity_kWh() - chargingRequest.getCurrentStateOfCharge_kWh();
                double maximumChargePower_kW = chargePoint.getMaximumChargingCapacity_kW(chargingRequest);
                // getValue repeats the year, for a departure after the last price
                double[] priceCurve = new double[length];
                for (int i = 0; i < length; i++) {
                    priceCurve[i] = gc.energyModel.dayAheadElectricityPricingProfilePointer_eurpMWh.getValue(time_h + i * timeStep_h);
                }

                // The last three Market arguments are zero: no self consumption saving and no congestion.
                Market market = new Market(priceCurve, marketFeedback_eurpMWhpkW, 0, 0, 0);
                FlexConsumptionAsset asset = new FlexConsumptionAsset(
                        maximumChargePower_kW,
                        20,
                        timeStep_h,
                        length * timeStep_h,
                        null
                );

                chargeNeedForNextTrip_kWh = max(
                        0,
                        min(chargeNeedForNextTrip_kWh, maximumChargePower_kW * length * timeStep_h)
                );

                double[] chargeProfile_kW = new double[length];
                if (chargeNeedForNextTrip_kWh > 0) {
                    chargeProfile_kW = FlexAssetScheduler.scheduleWrapper(
                            chargeProfile_kW,
                            asset,
                            chargeNeedForNextTrip_kWh,
                            market,
                            timeParameters.getTimeStep_h(),
                            false
                    );
                }

                previousChargingRequests.add(chargingRequest);
                activeSessions.add(new ActiveSession(chargingRequest, chargeProfile_kW));
            }
        }
        // Execute charging of active sessions
        for (ActiveSession session : activeSessions) {
            if (!currentChargingRequests.contains(session.chargingRequest)) {
                traceln(
                        "Warning! ChargingSession was prematurely aborted! Ignore this warning if it occurs after "
                        + "changing EV-sliders during live-sim."
                );
                session.isFinished = true;
                previousChargingRequests.remove(session.chargingRequest);
            } else if (session.chargeProfile_kW.length > 0) {
                session.charge(chargePoint, gc, timeVariables);
                if (session.isFinished) {
                    previousChargingRequests.remove(session.chargingRequest);
                }
            }
        }

        // Must be outside of the for-loop over this collection
        activeSessions.removeIf(session -> session.isFinished);
    }

    // A schedule no longer fits when the leave time changes, for example because the live simulation loops.
    private void abortSessionsWithChangedLeaveTime(List<I_ChargingRequest> currentChargingRequests) {
        for (ActiveSession session : new ArrayList<>(activeSessions)) {
            if (currentChargingRequests.contains(session.chargingRequest)
                    && session.chargingRequest.getLeaveTime_h() != session.leaveTime_h) {
                abortSession(session.chargingRequest);
            }
        }
    }

    // Get parentagent
    public Agent getParentAgent() {
        return this.gc;
    }

    // Store and reset states
    public void storeStatesAndReset() {
        previousChargingRequestsStored = previousChargingRequests;
        activeSessionsStored = activeSessions;
        // Don't use clear()! It will also clear the 'stored' list; as it's not a
        previousChargingRequests = new ArrayList<>();
        // copy, just a pointer to the same list!
        activeSessions = new ArrayList<>();
    }

    // The schedule of one charging request, executed one timestep per call to charge.
    private static class ActiveSession {
        public final I_ChargingRequest chargingRequest;
        public final double leaveTime_h;
        public double[] chargeProfile_kW;
        public boolean isFinished = false;
        private int currentIndex = 0;

        public ActiveSession(I_ChargingRequest chargingRequest, double[] chargeProfile_kW) {
            this.chargingRequest = chargingRequest;
            this.leaveTime_h = chargingRequest.getLeaveTime_h();
            this.chargeProfile_kW = chargeProfile_kW;
        }

        public void charge(ChargePoint chargePoint, GridConnection gc, TimeVariables timeVariables) {
            chargePoint.charge(this.chargingRequest, this.chargeProfile_kW[currentIndex], timeVariables, gc);
            currentIndex++;
            if (this.chargeProfile_kW.length == currentIndex) {
                this.isFinished = true;
            }
        }
    }
}
