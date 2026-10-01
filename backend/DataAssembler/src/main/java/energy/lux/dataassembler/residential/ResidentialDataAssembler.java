package energy.lux.dataassembler.residential;

import energy.lux.dataassembler.SelectedRegions;

import java.nio.file.Path;

/**
 * Assembles the per-project CSVs a residential model reads, out of whatever sources that takes.
 *
 * Empty on purpose: the shape is here so the work has somewhere to land, in the same place and under the
 * same name as the region one. See RegionDataAssembler for how the region set is put together.
 */
public class ResidentialDataAssembler {

	public void assembleData(int year, Path targetDir, String projectName, SelectedRegions selectedRegions) {
	}
}
