package energy.lux.loader.datarecords;

import java.util.List;

import energy.lux.engine.optionlists.OL_ProfileUnits;

/**
 * CustomProfileData
 */
@lombok.Builder
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class CustomProfileData {
	String customProfileID;
	List<Double> argumentsList;
	List<Double> valuesList;
	OL_ProfileUnits profileUnits;

	public double[] getArgumentsArray() {
		return argumentsList.stream().mapToDouble(Double::doubleValue).toArray();
	}
	public double[] getValuesArray() {
		return valuesList.stream().mapToDouble(Double::doubleValue).toArray();
	}

}
