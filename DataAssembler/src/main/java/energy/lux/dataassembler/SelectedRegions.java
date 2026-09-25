package energy.lux.dataassembler;

import java.util.List;

/**
 * Which slice of the Netherlands a project models. A project states this about itself, rather than it being
 * inferred from the User: what a user is allowed to see and what a project is built out of are two different
 * questions, and using the access list for the second one made every project with a region model need a user
 * with restricted access.
 *
 * Both lists default to empty, which means "no selection stated" and every source row qualifies. A project
 * without a region model leaves them that way.
 */
@lombok.Builder
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class SelectedRegions {

	@lombok.Builder.Default List<String> selectedMunicipalityCodes = List.of();
	@lombok.Builder.Default List<String> selectedNeighbourhoodCodes = List.of();

	public static SelectedRegions none() { return SelectedRegions.builder().build(); }
}
