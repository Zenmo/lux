package energy.lux.loader.datareader.regionmodeldatareader;

public final class CsvUtils {

	//Sentinel the data_loader pipeline writes for "onbekend" in a numeric column
	public static final double UNKNOWN_SENTINEL = -99999.0;

	private CsvUtils() {}

	public static int col(String[] header, String name) {
		for (int i = 0; i < header.length; i++) {
			if (header[i].trim().equalsIgnoreCase(name)) return i;
		}
		return -1;
	}

	public static int colPrefix(String[] header, String prefix) {
		for (int i = 0; i < header.length; i++) {
			if (header[i].trim().toLowerCase().startsWith(prefix.toLowerCase())) return i;
		}
		return -1;
	}

	public static String raw(String[] row, int idx) {
		if (idx < 0 || row == null || idx >= row.length || row[idx] == null) return "";
		return row[idx].trim();
	}

	public static String getString(String[] row, int idx) {
		String s = raw(row, idx);
		return s.equalsIgnoreCase("n.a.") ? "" : s;
	}

	public static boolean isMissing(String[] row, int idx) {
		String s = raw(row, idx);
		if (s.isEmpty() || s.equalsIgnoreCase("n.a.")) return true;
		Double v = parse(s);
		return v != null && v == UNKNOWN_SENTINEL;
	}

	public static double asDouble(String[] row, int idx) {
		if (isMissing(row, idx)) return 0.0;
		Double v = parse(raw(row, idx));
		return v == null ? 0.0 : v;
	}

	public static int asInt(String[] row, int idx) {
		return (int) Math.round(asDouble(row, idx));
	}

	public static boolean asBoolean(String[] row, int idx) {
		String s = raw(row, idx);
		return s.equalsIgnoreCase("true") || s.equals("1") || s.equalsIgnoreCase("yes");
	}

	public static String[] splitLine(String line) {
		return line.split(";", -1);
	}

	/** Canonical join key for a buurtcode: "BU05050101", "05050101" and "bu 0505 0101" all become "BU05050101". */
	public static String normalizeBuurtcode(String buurtcode) {
		if (buurtcode == null) return "";
		String digits = buurtcode.replaceAll("[^0-9]", "");
		return digits.isEmpty() ? "" : "BU" + digits;
	}

	private static Double parse(String s) {
		if (s.isEmpty()) return null;
		try {
			return Double.parseDouble(s.replace(",", "."));
		} catch (NumberFormatException e) {
			return null;
		}
	}
}
