package energy.lux.engine.dataclasses;
import com.anylogic.engine.Agent;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.*;
import java.io.Serializable;
import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

/**
 * Class.J_scenario_Future.java — VERBATIM port (field-for-field + setters/getters incl. the
 * null-guards on {@code getPlannedPV_kW}/{@code getPlannedBatteryPower_kW}/{@code
 * getPlannedBatteryCapacity_kWh}). The AnyLogic @Json* annotations are dropped (headless has no
 * serialization). Holds one company GC's FUTURE (Toekomstplannen) plan; keyed by {@code
 * GridConnection.p_uid} in {@link EnergyModel#c_scenarioMap_Future}. NB (verified repo-wide):
 * {@code plannedHeatSavings_pct}/{@code plannedElectricitySavings_pct}/ {@code
 * plannedTransportSavings_pct}/{@code plannedCurtailment}/{@code plannedHeatingType} are DEFINED
 * but NEVER set -> always 0/false/NONE (bug-compat: do NOT wire them). Part of the in-progress
 * BP-Future port — see docs/handoffs/BP_FUTURE_MACHINERY_BLUEPRINT.md. Dormant until the
 * apply/dispatch land.
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class J_scenario_Future implements Serializable {
    private static final long serialVersionUID = 1L;
    private Agent parentAgent;
    private boolean isActiveInFuture = true;
    // Boolean used to see if gc is active in future scenario
    private Double requestedContractDeliveryCapacity_kW = 0.0;
    private Double requestedContractFeedinCapacity_kW = 0.0;
    private Double requestedPhysicalConnectionCapacity_kW = 0.0;
    private double plannedHeatSavings_pct = 0;
    private OL_GridConnectionHeatingType plannedHeatingType = OL_GridConnectionHeatingType.NONE;
    private double plannedElectricitySavings_pct = 0;
    private boolean plannedCurtailment = false;
    private Integer plannedPV_kW = 0;
    private Integer plannedPV_year;
    private OL_PVOrientation plannedPV_orientation;
    private Float plannedWind_kW = 0f;
    private Float plannedBatteryPower_kW = 0f;
    private Float plannedBatteryCapacity_kWh = 0f;
    // Integer plannedWind_year;
    private double plannedTransportSavings_pct = 0;
    private Integer plannedEVCars = 0;
    private Integer plannedEVVans = 0;
    private Integer plannedEVTrucks = 0;
    private Integer plannedHydrogenCars = 0;
    private Integer plannedHydrogenVans = 0;
    private Integer plannedHydrogenTrucks = 0;

    public J_scenario_Future() {
    }

    public void setIsActiveInFuture(boolean isActiveInFuture) {
        this.isActiveInFuture = isActiveInFuture;
    }

    public void setRequestedContractDeliveryCapacity_kW(Double requestedContractDeliveryCapacity_kW) {
        this.requestedContractDeliveryCapacity_kW = requestedContractDeliveryCapacity_kW;
    }

    public void setRequestedContractFeedinCapacity_kW(Double requestedContractFeedinCapacity_kW) {
        this.requestedContractFeedinCapacity_kW = requestedContractFeedinCapacity_kW;
    }

    public void setRequestedPhysicalConnectionCapacity_kW(Double requestedPhysicalConnectionCapacity_kW) {
        this.requestedPhysicalConnectionCapacity_kW = requestedPhysicalConnectionCapacity_kW;
    }

    public void setPlannedHeatSavings_pct(double plannedHeatSavings_pct) {
        this.plannedHeatSavings_pct = plannedHeatSavings_pct;
    }

    public void setPlannedHeatingType(OL_GridConnectionHeatingType plannedHeatingType) {
        this.plannedHeatingType = plannedHeatingType;
    }

    public void setPlannedElectricitySavings_pct(double plannedElectricitySavings_pct) {
        this.plannedElectricitySavings_pct = plannedElectricitySavings_pct;
    }

    public void setPlannedCurtailment(boolean plannedCurtailment) {
        this.plannedCurtailment = plannedCurtailment;
    }

    public void setPlannedPV_kW(Integer plannedPV_kW) {
        this.plannedPV_kW = plannedPV_kW;
    }

    public void setPlannedPV_year(Integer plannedPV_year) {
        this.plannedPV_year = plannedPV_year;
    }

    public void setPlannedPV_orientation(OL_PVOrientation plannedPV_orientation) {
        this.plannedPV_orientation = plannedPV_orientation;
    }

    public void setPlannedWind_kW(Float plannedWind_kW) {
        this.plannedWind_kW = plannedWind_kW;
    }

    public void setPlannedBatteryPower_kW(Float plannedBatteryPower_kW) {
        this.plannedBatteryPower_kW = plannedBatteryPower_kW;
    }

    public void setPlannedBatteryCapacity_kWh(Float plannedBatteryCapacity_kWh) {
        this.plannedBatteryCapacity_kWh = plannedBatteryCapacity_kWh;
    }

    public void setPlannedTransportSavings_pct(double plannedTransportSavings_pct) {
        this.plannedTransportSavings_pct = plannedTransportSavings_pct;
    }

    public void setPlannedEVCars(Integer plannedEVCars) {
        this.plannedEVCars = plannedEVCars;
    }

    public void setPlannedEVVans(Integer plannedEVVans) {
        this.plannedEVVans = plannedEVVans;
    }

    public void setPlannedEVTrucks(Integer plannedEVTrucks) {
        this.plannedEVTrucks = plannedEVTrucks;
    }

    public void setPlannedHydrogenCars(Integer plannedHydrogenCars) {
        this.plannedHydrogenCars = plannedHydrogenCars;
    }

    public void setPlannedHydrogenVans(Integer plannedHydrogenVans) {
        this.plannedHydrogenVans = plannedHydrogenVans;
    }

    public void setPlannedHydrogenTrucks(Integer plannedHydrogenTrucks) {
        this.plannedHydrogenTrucks = plannedHydrogenTrucks;
    }

    public boolean getIsActiveInFuture() {
        return isActiveInFuture;
    }

    public Double getRequestedContractDeliveryCapacity_kW() {
        return requestedContractDeliveryCapacity_kW;
    }

    public Double getRequestedContractFeedinCapacity_kW() {
        return requestedContractFeedinCapacity_kW;
    }

    public Double getRequestedPhysicalConnectionCapacity_kW() {
        return requestedPhysicalConnectionCapacity_kW;
    }

    public double getPlannedHeatSavings_pct() {
        return plannedHeatSavings_pct;
    }

    public OL_GridConnectionHeatingType getPlannedHeatingType() {
        return plannedHeatingType;
    }

    public double getPlannedElectricitySavings_pct() {
        return plannedElectricitySavings_pct;
    }

    public boolean getPlannedCurtailment() {
        return plannedCurtailment;
    }

    public Integer getPlannedPV_kW() {
        if (plannedPV_kW == null) {
            return 0;
        }
        return plannedPV_kW;
    }

    public Integer getPlannedPV_year() {
        return plannedPV_year;
    }

    public OL_PVOrientation getPlannedPV_orientation() {
        return this.plannedPV_orientation;
    }

    public Float getPlannedWind_kW() {
        return plannedWind_kW;
    }

    public Float getPlannedBatteryPower_kW() {
        if (plannedBatteryPower_kW == null) {
            return 0f;
        }
        return plannedBatteryPower_kW;
    }

    public Float getPlannedBatteryCapacity_kWh() {
        if (plannedBatteryCapacity_kWh == null) {
            return 0f;
        }
        return plannedBatteryCapacity_kWh;
    }

    public double getPlannedTransportSavings_pct() {
        return plannedTransportSavings_pct;
    }

    public Integer getPlannedEVCars() {
        return plannedEVCars;
    }

    public Integer getPlannedEVVans() {
        return plannedEVVans;
    }

    public Integer getPlannedEVTrucks() {
        return plannedEVTrucks;
    }

    public Integer getPlannedHydrogenCars() {
        return plannedHydrogenCars;
    }

    public Integer getPlannedHydrogenVans() {
        return plannedHydrogenVans;
    }

    public Integer getPlannedHydrogenTrucks() {
        return plannedHydrogenTrucks;
    }

    @Override
    public String toString() {
        return super.toString();
    }

    // Setters
    public void setParentAgent(Agent parentAgent) {
        this.parentAgent = parentAgent;
    }

    // Getters
    public Agent getParentAgent() {
        return parentAgent;
    }
}
