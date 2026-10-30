package energy.lux.dataassembler.region;

import energy.lux.dataassembler.CsvSource;
import energy.lux.dataassembler.SelectedRegions;
import energy.lux.dataassembler.capacitymap.CapacityMapDataAssembler;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Extracts the selected neighbourhoods out of the NL-wide region sources and writes the per-project CSVs the
 * region model reads, so that narrowing happens once here instead of on every model load.
 *
 * Built through its Lombok builder, so a caller changes what it needs and inherits the rest:
 * RegionDataAssembler.builder().sourceDir(somewhere).build(), or swap in its own step with
 * .windFarmAssembler(new WindFarmDataAssembler("windturbines_2024.csv", "Windfarms_%s.csv")). Each creator owns
 * the names of the file it reads and the file it writes; where they are written is assembleData()'s argument.
 *
 * This module deliberately depends on neither the engine nor the loader. Its only contract with them is the
 * header it writes: each file's columns are the field names of the record that will be read back from it,
 * lowercased. Nothing checks that at compile time, so a renamed field on either side is caught only by
 * reading the file.
 */
@lombok.experimental.SuperBuilder
@lombok.Getter
@lombok.experimental.Accessors(fluent = true)
public class RegionDataAssembler {

	//Where the NL-wide sources live: this module's own data folder, not a project's. Resolved against the repo
	//root, which is the working directory every runX task sets. Each assembler owns its own file names; hand
	//one a constructor argument to point it somewhere else.
	@lombok.Builder.Default protected Path sourceDir = Path.of("backend", "DataAssembler", "data", "Regions");

	//Which slice of the source to write
	@lombok.Builder.Default protected int gridnodeForecastYear = 2026;

	//Swap one of these for a project-specific subclass instead of overriding this whole class
	@lombok.Builder.Default protected GCNeighbourhoodDataAssembler neighbourhoodAssembler = new GCNeighbourhoodDataAssembler();
	@lombok.Builder.Default protected GCNeighbourhoodScenarioDataAssembler neighbourhoodScenarioAssembler = new GCNeighbourhoodScenarioDataAssembler();
	@lombok.Builder.Default protected SolarFarmDataAssembler solarFarmAssembler = new SolarFarmDataAssembler();
	@lombok.Builder.Default protected WindFarmDataAssembler windFarmAssembler = new WindFarmDataAssembler();
	@lombok.Builder.Default protected GridNodeDataAssembler gridNodeAssembler = new GridNodeDataAssembler();
	@lombok.Builder.Default protected CapacityMapDataAssembler capacityMapAssembler = CapacityMapDataAssembler.builder().build();

	/**
	 * Writes one file per creator into targetDir for exactly the neighbourhoods the project selects. Each file is
	 * named Prefix_projectName.csv, the same shape DataReader resolves a project's own inputs with, so the
	 * result drops straight into a project data folder. The selection is never open: a project that states no
	 * neighbourhoods gets empty files, not the whole country.
	 */
	public void assembleData(int year, Path backendTargetDir, Path frontendTargetDir, String projectName, SelectedRegions selectedRegions) {
		Set<String> selection = resolveNeighbourhoodCodes(selectedRegions);
		System.out.println("[RegionDataAssembler] " + selection.size() + " neighbourhoods from " + sourceDir + " -> " + backendTargetDir);
		try {
			neighbourhoodAssembler.assembleData(sourceDir, backendTargetDir, year, projectName, selection);
			neighbourhoodScenarioAssembler.assembleData(sourceDir, backendTargetDir, year, projectName, selection);
			solarFarmAssembler.assembleData(sourceDir, backendTargetDir, year, projectName, selection);
			windFarmAssembler.assembleData(sourceDir, backendTargetDir, year, projectName, selection);
			gridNodeAssembler.assembleData(neighbourhoodAssembler.sourceFile(sourceDir, year), sourceDir, backendTargetDir, projectName, selection, gridnodeForecastYear);
		} catch (IOException e) {
			throw new RuntimeException("assembleData() failed writing from " + sourceDir + " to " + backendTargetDir, e);
		}
		capacityMapAssembler.assembleData(year, frontendTargetDir, projectName, selectedRegions);
	}

	/**
	 * The neighbourhood codes a project's selection comes down to. For now that is only the neighbourhoods it
	 * lists: a municipality is not yet resolved to the neighbourhoods inside it. The lookup belongs here once it
	 * exists, which is why this is an instance method: it will need sourceDir to read the neighbourhoods file that
	 * carries the municipality code.
	 *
	 * A project that states nothing selects nothing: no SelectedRegions, or one with no neighbourhoods in it,
	 * gives an empty set and writes empty files. There is no spelling of "no selection" that means the whole
	 * country -- extracting all 14574 neighbourhoods is never what a project wants, and it should not be reachable
	 * by leaving a list unset.
	 */
	protected Set<String> resolveNeighbourhoodCodes(SelectedRegions selectedRegions) {
		if (selectedRegions == null) return Set.of();
		if (selectedRegions.selectedMunicipalityCodes() != null && !selectedRegions.selectedMunicipalityCodes().isEmpty()) {
			System.out.println("[RegionDataAssembler] ignoring selectedMunicipalityCodes " + selectedRegions.selectedMunicipalityCodes() + " for now; a municipality-to-neighbourhood lookup comes later, until then only selectedNeighbourhoodCodes narrows the selection");
		}
		return normalise(selectedRegions.selectedNeighbourhoodCodes());
	}

	//A missing source yields no file rather than an error, the same rule the loader applies to its own inputs.
	protected static boolean present(Path file) {
		if (java.nio.file.Files.exists(file)) return true;
		System.out.println("[RegionDataAssembler] skipped, no such source: " + file);
		return false;
	}

	/** The selection in one canonical spelling, so "BU05050101", "05050101" and "bu 0505 0101" all match the same row. Empty stays empty. */
	protected static Set<String> normalise(Collection<String> nbhCodes) {
		if (nbhCodes == null) return Set.of();
		Set<String> selection = new LinkedHashSet<>();
		for (String code : nbhCodes) {
			String key = CsvSource.normalizeNeighbourhoodCode(code);
			if (!key.isEmpty()) selection.add(key);
		}
		return selection;
	}

	/** Whether a row belongs to the selection. Nothing qualifies when the selection is empty. */
	public static boolean inSelection(Set<String> selection, String neighbourhoodCode) {
		return selection != null && selection.contains(CsvSource.normalizeNeighbourhoodCode(neighbourhoodCode));
	}
}
