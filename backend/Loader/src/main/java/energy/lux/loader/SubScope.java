package energy.lux.loader;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import energy.lux.loader.datarecords.BackupGeneratorData;
import energy.lux.loader.datarecords.BatteryData;
import energy.lux.loader.datarecords.BuildingData;
import energy.lux.loader.datarecords.ChargingstationData;
import energy.lux.loader.datarecords.DistrictHeatingStationData;
import energy.lux.loader.datarecords.ElectrolyserData;
import energy.lux.loader.datarecords.ParkingSpaceData;
import energy.lux.loader.datarecords.SolarfarmData;
import energy.lux.loader.datarecords.WindfarmData;
public final class SubScope {

    private SubScope() {}

    public static List<SolarfarmData> f_getSolarfarmsInSubScope(List<SolarfarmData> all, Set<String> GNIDsInScope, LoaderProjectSettings settings) {
        return f_filterOnGridNodesInSubScope(all, GNIDsInScope, settings, SolarfarmData::gridnode_id);
    }

    public static List<WindfarmData> f_getWindfarmsInSubScope(List<WindfarmData> all, Set<String> GNIDsInScope, LoaderProjectSettings settings) {
        return f_filterOnGridNodesInSubScope(all, GNIDsInScope, settings, WindfarmData::gridnode_id);
    }

    public static List<ChargingstationData> f_getChargingstationsInSubScope(List<ChargingstationData> all, Set<String> GNIDsInScope, LoaderProjectSettings settings) {
        return f_filterOnGridNodesInSubScope(all, GNIDsInScope, settings, ChargingstationData::gridnode_id);
    }

    public static List<ElectrolyserData> f_getElectrolysersInSubScope(List<ElectrolyserData> all, Set<String> GNIDsInScope, LoaderProjectSettings settings) {
        return f_filterOnGridNodesInSubScope(all, GNIDsInScope, settings, ElectrolyserData::gridnode_id);
    }

    public static List<BackupGeneratorData> f_getBackupGeneratorsInSubScope(List<BackupGeneratorData> all, Set<String> GNIDsInScope, LoaderProjectSettings settings) {
        return f_filterOnGridNodesInSubScope(all, GNIDsInScope, settings, BackupGeneratorData::gridnode_id);
    }

    public static List<DistrictHeatingStationData> f_getDistrictHeatingStationsInSubScope(List<DistrictHeatingStationData> all, Set<String> GNIDsInScope, LoaderProjectSettings settings) {
        return f_filterOnGridNodesInSubScope(all, GNIDsInScope, settings, data -> data.gridnode_id() != null ? data.gridnode_id() : data.heatnode_id());
    }

    public static List<BatteryData> f_getBatteriesInSubScope(List<BatteryData> all, Set<String> GNIDsInScope, LoaderProjectSettings settings) {
        return f_filterOnGridNodesInSubScope(all, GNIDsInScope, settings, BatteryData::gridnode_id);
    }

    public static List<ParkingSpaceData> f_getParkingSpacesInSubScope(List<ParkingSpaceData> all, Set<String> GNIDsInScope, LoaderProjectSettings settings) {
        return f_filterOnGridNodesInSubScope(all, GNIDsInScope, settings, ParkingSpaceData::gridnode_id);
    }

    public static List<BuildingData> f_getBuildingsInSubScope(List<BuildingData> all, Set<String> GNIDsInScope, LoaderProjectSettings settings) {
        return f_filterOnGridNodesInSubScope(all, GNIDsInScope, settings, BuildingData::gridnode_id);
    }

    // No subscope selected -> everything stays in, regardless of gridnode. Otherwise only what hangs off an in-scope gridnode.
    private static <T> List<T> f_filterOnGridNodesInSubScope(List<T> all, Set<String> GNIDsInScope, LoaderProjectSettings settings, Function<T, String> gridNodeIDOf) {
        List<T> scopedList = new ArrayList<>();
        if (settings.subscopesToSimulate() == null || settings.subscopesToSimulate().isEmpty()) {
            scopedList.addAll(all);
        } else {
            for (T data : all) {
                if (GNIDsInScope.contains(gridNodeIDOf.apply(data))) {
                    scopedList.add(data);
                }
            }
        }
        return scopedList;
    }
}
