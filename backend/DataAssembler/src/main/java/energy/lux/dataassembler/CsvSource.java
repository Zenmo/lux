package energy.lux.dataassembler;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Minimal ';'-separated reader. Deliberately not the Loader's RowReader: this module carries no
 * dependency on it, so it keeps its own copy rather than sharing one.
 */
public final class CsvSource implements AutoCloseable {

	public static final double MISSING_SENTINEL = -99999.0;
	private static final String NOT_AVAILABLE = "n.a.";

	private final BufferedReader reader;
	private final Map<String, Integer> headerIndex = new HashMap<>();
	private final char separator;
	private String[] currentRow;

	private CsvSource(Path file) throws IOException {
		reader = Files.newBufferedReader(file, StandardCharsets.UTF_8);
		String header = reader.readLine();
		if (header == null) throw new IOException("Empty CSV: " + file);
		if (header.startsWith("﻿")) header = header.substring(1);
		separator = header.chars().filter(c -> c == ';').count() >= header.chars().filter(c -> c == ',').count() ? ';' : ',';
		String[] headers = split(header);
		for (int i = 0; i < headers.length; i++) headerIndex.put(headers[i].trim(), i);
	}

	public static CsvSource open(Path file) throws IOException { return new CsvSource(file); }

	public boolean next() throws IOException {
		String line = reader.readLine();
		if (line == null) { currentRow = null; return false; }
		currentRow = split(line);
		return true;
	}

	public String raw(String column) {
		Integer idx = headerIndex.get(column);
		if (idx == null || currentRow == null || idx >= currentRow.length) return null;
		String v = currentRow[idx].trim();
		return v.isEmpty() ? null : v;
	}

	/** Null for a blank cell, an absent column and "n.a." alike: raw() for a value that is a name, not a number. */
	public String text(String column) {
		String s = raw(column);
		return (s == null || s.equalsIgnoreCase(NOT_AVAILABLE)) ? null : s;
	}

	/** Null for a blank cell, an absent column, "n.a." and the -99999 missing marker alike. */
	public Double number(String column) {
		String s = raw(column);
		if (s == null || s.equalsIgnoreCase(NOT_AVAILABLE)) return null;
		double value;
		try { value = Double.parseDouble(decimalNormalised(s)); } catch (NumberFormatException e) { return null; }
		return value == MISSING_SENTINEL ? null : value;
	}

	public double numberOrZero(String column) { Double v = number(column); return v == null ? 0.0 : v; }

	public boolean has(String column) { return headerIndex.containsKey(column); }

	private String decimalNormalised(String s) {
		if (separator != ';' || s.indexOf(',') < 0) return s;
		return s.indexOf('.') < 0 ? s.replace(',', '.') : s.replace(".", "").replace(',', '.');
	}

	private String[] split(String line) {
		java.util.List<String> out = new java.util.ArrayList<>();
		StringBuilder cell = new StringBuilder();
		boolean quoted = false;
		for (int i = 0; i < line.length(); i++) {
			char c = line.charAt(i);
			if (c == '"') { if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') { cell.append('"'); i++; } else quoted = !quoted; }
			else if (c == separator && !quoted) { out.add(cell.toString()); cell.setLength(0); }
			else cell.append(c);
		}
		out.add(cell.toString());
		return out.toArray(new String[0]);
	}

	/**
	 * Canonical join key for a neighbourhood code: "BU05050101", "05050101" and "bu 0505 0101" all become
	 * "BU05050101". Letters inside the code are part of it, not noise: Amsterdam spells 517 of its
	 * neighbourhoods "BU0363AA01" and up, and dropping the letters collapsed all 110 of the ...01 ones onto
	 * "BU036301", so selecting one of them selected every one.
	 */
	public static String normalizeNeighbourhoodCode(String neighbourhoodCode) {
		if (neighbourhoodCode == null) return "";
		String body = neighbourhoodCode.toUpperCase(Locale.ROOT).replaceAll("[^0-9A-Z]", "");
		if (body.startsWith("BU")) body = body.substring(2);
		return body.isEmpty() ? "" : "BU" + body;
	}

	/** Canonical join key for a municipality code: a neighbourhood code's leading digits become "GM0505". */
	public static String normalizeMunicipalityCode(String code) {
		String digits = (code == null) ? "" : code.replaceAll("[^0-9]", "");
		return digits.length() < 4 ? "" : "GM" + digits.substring(0, 4);
	}

	public static String format(Double v) { return v == null ? "" : (v == Math.rint(v) && !v.isInfinite() ? String.valueOf((long) (double) v) : String.format(Locale.ROOT, "%s", v)); }

	@Override
	public void close() throws IOException { reader.close(); }
}
