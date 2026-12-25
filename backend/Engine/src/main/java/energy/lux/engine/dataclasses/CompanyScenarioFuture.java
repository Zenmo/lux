package energy.lux.engine.dataclasses;
import com.anylogic.engine.Agent;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.NullUtil;
import java.io.Serializable;
import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

/**
 * Class.CompanyScenarioFuture.java — VERBATIM port (field-for-field + setters/getters incl. the
 * null-guards on {@code getPlannedPV_kW}/{@code getPlannedBatteryPower_kW}/{@code
 * getPlannedBatteryCapacity_kWh}). The AnyLogic @Json* annotations are dropped (headless has no
 * serialization). Holds one company GC's FUTURE (Toekomstplannen) plan; keyed by {@code
 * GridConnection.uid} in {@link EnergyModel#scenarioMapFuture}. NB (verified repo-wide):
 * {@code plannedHeatSavings_pct}/{@code plannedElectricitySavings_pct}/ {@code
 * plannedTransportSavings_pct}/{@code plannedCurtailment}/{@code plannedHeatingType} are DEFINED
 * but NEVER set -> always 0/false/NONE (bug-compat: do NOT wire them). Part of the in-progress
 * BP-Future port — see docs/handoffs/BP_FUTURE_MACHINERY_BLUEPRINT.md. Dormant until the
 * apply/dispatch land.
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class CompanyScenarioFuture implements Serializable {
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
    private Integer plannedPVYear;
    private OL_PVOrientation plannedPVOrientation;
    private Float plannedWind_kW = 0f;
    private Float plannedBatteryPower_kW = 0f;
    private Float plannedBatteryCapacity_kWh = 0f;
    // Integer plannedWind_year;
    private double plannedTransportSavings_pct = 0;
    private Integer plannedElectricCars = 0;
    private Integer plannedElectricVans = 0;
    private Integer plannedElectricTrucks = 0;
    private Integer plannedHydrogenCars = 0;
    private Integer plannedHydrogenVans = 0;
    private Integer plannedHydrogenTrucks = 0;

    public CompanyScenarioFuture() {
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

    public void setPlannedPVYear(Integer plannedPVYear) {
        this.plannedPVYear = plannedPVYear;
    }

    public void setPlannedPVOrientation(OL_PVOrientation plannedPVOrientation) {
        this.plannedPVOrientation = plannedPVOrientation;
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

    public void setPlannedElectricCars(Integer plannedElectricCars) {
        this.plannedElectricCars = plannedElectricCars;
    }

    public void setPlannedElectricVans(Integer plannedElectricVans) {
        this.plannedElectricVans = plannedElectricVans;
    }

    public void setPlannedElectricTrucks(Integer plannedElectricTrucks) {
        this.plannedElectricTrucks = plannedElectricTrucks;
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
        return NullUtil.zeroIfNull(plannedPV_kW);
    }

    public Integer getPlannedPVYear() {
        return plannedPVYear;
    }

    public OL_PVOrientation getPlannedPVOrientation() {
        return this.plannedPVOrientation;
    }

    public Float getPlannedWind_kW() {
        return plannedWind_kW;
    }

    public Float getPlannedBatteryPower_kW() {
        return NullUtil.zeroIfNull(plannedBatteryPower_kW);
    }

    public Float getPlannedBatteryCapacity_kWh() {
        return NullUtil.zeroIfNull(plannedBatteryCapacity_kWh);
    }

    public double getPlannedTransportSavings_pct() {
        return plannedTransportSavings_pct;
    }

    public Integer getPlannedElectricCars() {
        return plannedElectricCars;
    }

    public Integer getPlannedElectricVans() {
        return plannedElectricVans;
    }

    public Integer getPlannedElectricTrucks() {
        return plannedElectricTrucks;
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
