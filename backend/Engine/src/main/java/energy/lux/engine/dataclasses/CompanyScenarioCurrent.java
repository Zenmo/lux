package energy.lux.engine.dataclasses;
import com.anylogic.engine.Agent;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.NullUtil;
import java.io.Serializable;
import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

/**
 * Class.CompanyScenarioCurrent.java — VERBATIM port (field-for-field + setters/getters incl. the
 * null-guard on {@code getCurrentPV_kW}). The AnyLogic @Json* annotations are dropped (headless has
 * no serialization). Holds one company GC's CURRENT (Huidige) plan; keyed by {@code
 * GridConnection.uid} in {@link EnergyModel#scenarioMapCurrent}. Populated (PHASE 2) from
 * already-loaded state; read (PHASE 3+) by the per-company scenario apply. Part of the in-progress
 * BP-Future port — see docs/handoffs/BP_FUTURE_MACHINERY_BLUEPRINT.md. Dormant until the
 * apply/dispatch land.
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class CompanyScenarioCurrent implements Serializable {
    private static final long serialVersionUID = 1L;
    private Agent parentAgent;
    private boolean isCurrentlyActive = true;
    private Double currentContractDeliveryCapacity_kW = 0.0;
    private Double currentContractFeedinCapacity_kW = 0.0;
    private Double currentPhysicalConnectionCapacity_kW = 0.0;
    private Integer currentPV_kW = 0;
    private OL_PVOrientation currentPVOrientation;
    private Float currentWind_kW = 0f;
    private Float currentBatteryPower_kW = 0f;
    private Float currentBatteryCapacity_kWh = 0f;
    private OL_GridConnectionHeatingType currentHeatingType = OL_GridConnectionHeatingType.NONE;
    private Integer currentPetroleumFuelCars = 0;
    private Integer currentPetroleumFuelVans = 0;
    private Integer currentPetroleumFuelTrucks = 0;
    private Integer currentHydrogenCars = 0;
    private Integer currentHydrogenVans = 0;
    private Integer currentHydrogenTrucks = 0;
    private Integer currentElectricCars = 0;
    private Integer currentElectricVans = 0;
    private Integer currentElectricTrucks = 0;
    private Double currentElectricCarChargePower_kW = 0.0;
    private Double currentElectricVanChargePower_kW = 0.0;
    private Double currentElectricTruckChargePower_kW = 0.0;

    public CompanyScenarioCurrent() {
    }

    public void setIsCurrentlyActive(boolean isCurrentlyActive) {
        this.isCurrentlyActive = isCurrentlyActive;
    }

    public void setCurrentContractDeliveryCapacity_kW(Double currentContractDeliveryCapacity_kW) {
        this.currentContractDeliveryCapacity_kW = currentContractDeliveryCapacity_kW;
    }

    public void setCurrentContractFeedinCapacity_kW(Double currentContractFeedinCapacity_kW) {
        this.currentContractFeedinCapacity_kW = currentContractFeedinCapacity_kW;
    }

    public void setCurrentPhysicalConnectionCapacity_kW(Double currentPhysicalConnectionCapacity_kW) {
        this.currentPhysicalConnectionCapacity_kW = currentPhysicalConnectionCapacity_kW;
    }

    public void setCurrentPV_kW(int currentPV_kW) {
        this.currentPV_kW = currentPV_kW;
    }

    public void setCurrentPVOrientation(OL_PVOrientation currentPVOrientation) {
        this.currentPVOrientation = currentPVOrientation;
    }

    public void setCurrentWind_kW(Float currentWind_kW) {
        this.currentWind_kW = currentWind_kW;
    }

    public void setCurrentBatteryPower_kW(Float currentBatteryPower_kW) {
        this.currentBatteryPower_kW = currentBatteryPower_kW;
    }

    public void setCurrentBatteryCapacity_kWh(Float currentBatteryCapacity_kWh) {
        this.currentBatteryCapacity_kWh = currentBatteryCapacity_kWh;
    }

    public void setCurrentHeatingType(OL_GridConnectionHeatingType currentHeatingType) {
        this.currentHeatingType = currentHeatingType;
    }

    public void setCurrentPetroleumFuelCars(Integer currentPetroleumFuelCars) {
        this.currentPetroleumFuelCars = currentPetroleumFuelCars;
    }

    public void setCurrentPetroleumFuelVans(Integer currentPetroleumFuelVans) {
        this.currentPetroleumFuelVans = currentPetroleumFuelVans;
    }

    public void setCurrentPetroleumFuelTrucks(Integer currentPetroleumFuelTrucks) {
        this.currentPetroleumFuelTrucks = currentPetroleumFuelTrucks;
    }

    public void setCurrentHydrogenCars(Integer currentHydrogenCars) {
        this.currentHydrogenCars = currentHydrogenCars;
    }

    public void setCurrentHydrogenVans(Integer currentHydrogenVans) {
        this.currentHydrogenVans = currentHydrogenVans;
    }

    public void setCurrentHydrogenTrucks(Integer currentHydrogenTrucks) {
        this.currentHydrogenTrucks = currentHydrogenTrucks;
    }

    public void setCurrentElectricCars(Integer currentElectricCars) {
        this.currentElectricCars = currentElectricCars;
    }

    public void setCurrentElectricVans(Integer currentElectricVans) {
        this.currentElectricVans = currentElectricVans;
    }

    public void setCurrentElectricTrucks(Integer currentElectricTrucks) {
        this.currentElectricTrucks = currentElectricTrucks;
    }

    public void setCurrentElectricCarChargePower_kW(Double currentElectricCarChargePower_kW) {
        this.currentElectricCarChargePower_kW = currentElectricCarChargePower_kW;
    }

    public void setCurrentElectricVanChargePower_kW(Double currentElectricVanChargePower_kW) {
        this.currentElectricVanChargePower_kW = currentElectricVanChargePower_kW;
    }

    public void setCurrentElectricTruckChargePower_kW(Double currentElectricTruckChargePower_kW) {
        this.currentElectricTruckChargePower_kW = currentElectricTruckChargePower_kW;
    }

    public boolean getIsCurrentlyActive() {
        return isCurrentlyActive;
    }

    public Double getCurrentContractDeliveryCapacity_kW() {
        return currentContractDeliveryCapacity_kW;
    }

    public Double getCurrentContractFeedinCapacity_kW() {
        return currentContractFeedinCapacity_kW;
    }

    public Double getCurrentPhysicalConnectionCapacity_kW() {
        return currentPhysicalConnectionCapacity_kW;
    }

    public Integer getCurrentPV_kW() {
        return NullUtil.zeroIfNull(currentPV_kW);
    }

    public OL_PVOrientation getCurrentPVOrientation() {
        return this.currentPVOrientation;
    }

    public Float getCurrentWind_kW() {
        return currentWind_kW;
    }

    public Float getCurrentBatteryPower_kW() {
        return currentBatteryPower_kW;
    }

    public Float getCurrentBatteryCapacity_kWh() {
        return currentBatteryCapacity_kWh;
    }

    public OL_GridConnectionHeatingType getCurrentHeatingType() {
        return currentHeatingType;
    }

    public Integer getCurrentPetroleumFuelCars() {
        return currentPetroleumFuelCars;
    }

    public Integer getCurrentPetroleumFuelVans() {
        return currentPetroleumFuelVans;
    }

    public Integer getCurrentPetroleumFuelTrucks() {
        return currentPetroleumFuelTrucks;
    }

    public Integer getCurrentHydrogenCars() {
        return currentHydrogenCars;
    }

    public Integer getCurrentHydrogenVans() {
        return currentHydrogenVans;
    }

    public Integer getCurrentHydrogenTrucks() {
        return currentHydrogenTrucks;
    }

    public Integer getCurrentElectricCars() {
        return currentElectricCars;
    }

    public Integer getCurrentElectricVans() {
        return currentElectricVans;
    }

    public Integer getCurrentElectricTrucks() {
        return currentElectricTrucks;
    }

    public Double getCurrentElectricCarChargePower_kW() {
        return currentElectricCarChargePower_kW;
    }

    public Double getCurrentElectricVanChargePower_kW() {
        return currentElectricVanChargePower_kW;
    }

    public Double getCurrentElectricTruckChargePower_kW() {
        return currentElectricTruckChargePower_kW;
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
