package energy.lux.engine.dataclasses;

import energy.lux.engine.utils.NullUtil;

@lombok.Builder
@lombok.AllArgsConstructor(access = lombok.AccessLevel.PRIVATE)
@lombok.NoArgsConstructor(access = lombok.AccessLevel.PRIVATE, force = true)
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class VehicleFleetData {

	//Vehicles per fuel type
	Integer numberOfElectric;
	Integer numberOfHydrogen;
	Integer numberOfGasoline;
	Integer numberOfDiesel;
	Integer numberOfHybrid;

	//Derived
	public int total() { return NullUtil.zeroIfNull(numberOfElectric) + NullUtil.zeroIfNull(numberOfHydrogen) + NullUtil.zeroIfNull(numberOfGasoline) + NullUtil.zeroIfNull(numberOfDiesel) + NullUtil.zeroIfNull(numberOfHybrid); }

}
