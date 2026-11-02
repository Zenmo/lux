package energy.lux.LUX_Demo_Model.businesspark;

import energy.lux.dataassembler.SelectedRegions;

import java.util.List;

public final class DataAssemblerRegionSelection {

    private static final List<String> NBH_CODES = List.of("BU05051915", "BU05051917", "BU05051918");

    private DataAssemblerRegionSelection() {}

    public static SelectedRegions getSelectedRegions() {
        return SelectedRegions.builder()
                .selectedNeighbourhoodCodes(NBH_CODES)
                .build();
    }
}
