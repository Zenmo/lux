package energy.lux.loader.dataclasses;

import energy.lux.loader.datarecords.PBLDHWAndCookingData;
import java.util.HashMap;
import java.util.Map;

/**
 * The PBL table for the hot water and cooking demand of a house, looked up by construction period, floor surface
 * code and household size.
 */
public class PBLDHWAndCookingLookupTable {

    private record Key(Integer constructionPeriod, Integer surfaceCode, Integer householdSize) {}

    private final Map<Key, PBLDHWAndCookingData> rows = new HashMap<>();

    /** Adds a row. When an earlier row has the same key, the earlier row is kept. */
    public void add(PBLDHWAndCookingData row) {
        rows.putIfAbsent(new Key(row.construction_period(), row.surface_code(), row.household_size()), row);
    }

    public PBLDHWAndCookingData get(int constructionPeriod, int surfaceCode, int householdSize) {
        PBLDHWAndCookingData row = rows.get(new Key(constructionPeriod, surfaceCode, householdSize));
        if (row == null) {
            throw new RuntimeException("No matching PBL object found for DHW and cooking with constructionPeriod = " + constructionPeriod
                    + ", surfaceCode = " + surfaceCode + ", householdSize = " + householdSize);
        }
        return row;
    }
}
