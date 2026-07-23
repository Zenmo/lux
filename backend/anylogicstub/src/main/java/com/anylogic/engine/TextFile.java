package com.anylogic.engine;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * anylogic-compat: AnyLogic {@code TextFile} — the delimited text reader the loader's activity trackers use
 * (household/truck trip patterns, cooking patterns from data_Generic/*.csv).
 *
 * <p>Backed by a real reader now (was a stub). The API surface + semantics are pinned by the ONLY consumer,
 * {@code J_ActivityTrackerTrips}/{@code J_ActivityTrackerCooking}, which read a row like this:
 * <pre>
 *   tripsCSV.close();            // (1) REWIND to the start — the ctor reads from the top afterwards
 *   tripsCSV.canReadMore();
 *   tripsCSV.readLine();         // (2) skip the header line
 *   while (roundToInt(readDouble()) != rowIndex &amp;&amp; canReadMore()) readLine();  // (3) scan the ID column
 *   int nb = readInt();          // (4) the nbTrips column of the matched line
 *   for (i&lt;nb) new TripRecord(readDouble()/60, readDouble()/60, readDouble()); // (5) dep,arr,dist triples
 * </pre>
 * So: {@code close()} REWINDS (AnyLogic closes the stream and the next read re-opens from the top);
 * {@code readDouble()}/{@code readInt()} read the next comma-separated token WITHIN the current line (they do
 * not cross a newline — line advance is {@code readLine()}'s job); {@code readLine()} consumes to end-of-line.
 * The file (e.g. AlbatrossProcessedVehicleTrips.csv) is comma-delimited with a header row and a UTF-8 BOM.
 */
public class TextFile {

    private final String content;  // whole file, BOM-stripped; '\n'-separated
    private int pos;
    private int lineNumber;

    /** Empty file (serialization / absent-resource fallback: canReadMore()==false). */
    public TextFile() { this.content = ""; }

    /** Open a delimited text file for reading. */
    public TextFile(String path) {
        String c;
        try {
            c = new String(Files.readAllBytes(Path.of(path)), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("TextFile cannot read: " + path, e);
        }
        // Strip a leading UTF-8 BOM (U+FEFF). Compared numerically, not as a char literal, so the source stays
        // pure ASCII — the build script reads sources as cp1252 (no -encoding), where a literal BOM glyph breaks.
        if (!c.isEmpty() && c.charAt(0) == 0xFEFF) c = c.substring(1);
        this.content = c;
    }

    public boolean canReadMore() { return pos < content.length(); }

    /** AnyLogic: close() then a subsequent read starts again from the top. Modelled as a rewind. */
    public void close() { pos = 0; lineNumber = 0; }

    /** Read to (and consume) the next end-of-line; return the line content without its EOL. */
    public String readLine() {
        int start = pos;
        while (pos < content.length() && content.charAt(pos) != '\n') pos++;
        String line = content.substring(start, pos);
        if (pos < content.length()) pos++;           // consume the '\n'
        lineNumber++;
        if (line.endsWith("\r")) line = line.substring(0, line.length() - 1);
        return line;
    }

    public double readDouble() { return Double.parseDouble(readToken()); }
    public int readInt() { return (int) Math.round(Double.parseDouble(readToken())); }
    public String readString() { return readToken(); }
    public int getLineNumber() { return lineNumber; }

    /**
     * Read the next delimiter-separated token on the current line. Skips leading in-line separators
     * (comma / space / tab / CR) but NOT the newline, and stops at the next separator or newline — so tokens
     * never cross a line boundary (matching how the trackers interleave readDouble/readInt with readLine).
     */
    private String readToken() {
        while (pos < content.length()) {
            char ch = content.charAt(pos);
            if (ch == ',' || ch == ' ' || ch == '\t' || ch == '\r') pos++; else break;
        }
        int start = pos;
        while (pos < content.length()) {
            char ch = content.charAt(pos);
            if (ch == ',' || ch == ' ' || ch == '\t' || ch == '\r' || ch == '\n') break;
            pos++;
        }
        return content.substring(start, pos);
    }
}
