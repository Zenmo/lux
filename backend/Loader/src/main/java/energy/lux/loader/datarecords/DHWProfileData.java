package energy.lux.loader.datarecords;

import java.util.List;

import energy.lux.engine.optionlists.OL_ProfileUnits;

/**
 * DHWProfileData
 */
@lombok.Builder
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class DHWProfileData {
	String DHWProfileID;
	List<Double> arguments_hr;
	List<Double> valuesList;
	OL_ProfileUnits profileUnits;

	public double[] getArgumentsArray() {
		return arguments_hr.stream().mapToDouble(Double::doubleValue).toArray();
	}
	public double[] getValuesArray() {
		return valuesList.stream().mapToDouble(Double::doubleValue).toArray();
	}

}
