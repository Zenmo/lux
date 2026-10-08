package energy.lux.engine.dataclasses;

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
	public int total() { return orZero(nbOfElectric) + orZero(nbOfHydrogen) + orZero(nbOfGasoline) + orZero(nbOfDiesel) + orZero(nbOfHybrid); }

	private static int orZero(Integer v) { return v == null ? 0 : v; }

}
