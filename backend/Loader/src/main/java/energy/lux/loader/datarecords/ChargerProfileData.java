package energy.lux.loader.datarecords;

import java.util.List;

/**
 * ChargerProfileData
 */
@lombok.Builder
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class ChargerProfileData {
	String chargerProfileID;
	List<String> valuesList;

}
