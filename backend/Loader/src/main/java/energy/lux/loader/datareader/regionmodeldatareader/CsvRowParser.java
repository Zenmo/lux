package energy.lux.loader.datareader.regionmodeldatareader;

import java.util.Set;

public interface CsvRowParser<T> {

	void initColumns(String[] header);

	T parseRow(String[] row);

	/** Buurtcode of this row, or null when the source has no buurtcode concept at all. */
	String extractBuurtcode(String[] row);

	/** Columns always expected to exist; a missing one is reported once per load instead of silently parsing as 0. */
	String[] requiredColumns();

	/**
	 * Default: a row without a buurtcode loads regardless of the gemeente selection. Only correct for
	 * sources that never carry a buurtcode (see TransformerRowParser); a source where the buurtcode is
	 * merely unmatched must override this and check its own gemeentecode column instead.
	 */
	default boolean passesGmFilter(String[] row, Set<String> gmFilter) {
		if (gmFilter == null) return true;
		String buurtcode = extractBuurtcode(row);
		if (buurtcode == null) return true;
		String digits = buurtcode.replaceAll("[^0-9]", "");
		if (digits.length() < 4) return false;
		return gmFilter.contains(digits.substring(0, 4));
	}
}
