package energy.lux.dataassembler;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Writes a ';'-separated file whose header is the target record's field names, lowercased. */
public final class CsvTarget implements AutoCloseable {

	private final BufferedWriter writer;
	private final List<String> columns;
	private int rowsWritten;

	private CsvTarget(Path file, List<String> columns) throws IOException {
		Files.createDirectories(file.getParent());
		this.writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8);
		this.columns = columns;
		writer.write(String.join(";", columns));
		writer.newLine();
	}

	public static CsvTarget open(Path file, List<String> columns) throws IOException { return new CsvTarget(file, columns); }

	public void write(Map<String, String> row) throws IOException {
		StringBuilder line = new StringBuilder();
		for (int i = 0; i < columns.size(); i++) {
			if (i > 0) line.append(';');
			line.append(escape(row.get(columns.get(i))));
		}
		writer.write(line.toString());
		writer.newLine();
		rowsWritten++;
	}

	public int rowsWritten() { return rowsWritten; }

	public static Map<String, String> row() { return new LinkedHashMap<>(); }

	private static String escape(String v) {
		if (v == null) return "";
		return (v.indexOf(';') >= 0 || v.indexOf('"') >= 0 || v.indexOf('\n') >= 0) ? '"' + v.replace("\"", "\"\"") + '"' : v;
	}

	@Override
	public void close() throws IOException { writer.close(); }
}
