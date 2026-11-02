package energy.lux.LUX_Demo_Model.woonwijk;

import energy.lux.dataassembler.SelectedRegions;

import java.util.List;

public final class DataAssemblerRegionSelection {

    private static final List<String> NBH_CODES = List.of("BU04500003");

    private DataAssemblerRegionSelection() {}

    public static SelectedRegions getSelectedRegions() {
        return SelectedRegions.builder()
                .selectedNeighbourhoodCodes(NBH_CODES)
                .build();
    }
}
