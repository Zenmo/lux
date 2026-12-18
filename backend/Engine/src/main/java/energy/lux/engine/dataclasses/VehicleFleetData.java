package energy.lux.engine.dataclasses;

import energy.lux.engine.utils.NullUtil;

@lombok.Builder
@lombok.AllArgsConstructor(access = lombok.AccessLevel.PRIVATE)
@lombok.NoArgsConstructor(access = lombok.AccessLevel.PRIVATE, force = true)
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class VehicleFleetData {

	//Vehicles per fuel type
	Integer nbOfElectric;
	Integer nbOfHydrogen;
	Integer nbOfGasoline;
	Integer nbOfDiesel;
	Integer nbOfHybrid;

	//Derived
	public int total() { return NullUtil.zeroIfNull(nbOfElectric) + NullUtil.zeroIfNull(nbOfHydrogen) + NullUtil.zeroIfNull(nbOfGasoline) + NullUtil.zeroIfNull(nbOfDiesel) + NullUtil.zeroIfNull(nbOfHybrid); }

}
