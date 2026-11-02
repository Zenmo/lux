package energy.lux.dataassembler.capacitymap;

import energy.lux.dataassembler.CsvSource;
import energy.lux.dataassembler.SelectedRegions;
import org.locationtech.jts.coverage.CoverageSimplifier;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.prep.PreparedGeometry;
import org.locationtech.jts.geom.prep.PreparedGeometryFactory;
import org.locationtech.jts.geom.util.GeometryFixer;
import org.locationtech.jts.io.ParseException;
import org.locationtech.jts.io.WKTReader;
import org.locationtech.jts.io.geojson.GeoJsonReader;
import org.locationtech.jts.io.geojson.GeoJsonWriter;
import org.locationtech.jts.operation.overlayng.OverlayNGRobust;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

@lombok.experimental.SuperBuilder
@lombok.Getter
@lombok.experimental.Accessors(fluent = true)
public class CapacityMapDataAssembler {

	//Sources
	@lombok.Builder.Default protected String capacityMapDownloadUrl = "https://capaciteitskaart.netbeheernederland.nl/api/download/";
	@lombok.Builder.Default protected String postcode6ItemsUrl = "https://api.pdok.nl/cbs/postcode6/ogc/v1/collections/postcode6/items";
	@lombok.Builder.Default protected int postcode6Year = 2024;
	@lombok.Builder.Default protected Path neighbourhoodDir = Path.of("backend", "DataAssembler", "data", "Regions");
	@lombok.Builder.Default protected String neighbourhoodFileFormat = "kerncijfers_buurten_%d_met_geometrie.csv";

	//Output
	@lombok.Builder.Default protected String targetFileFormat = "%s.congestie.geojson";
	@lombok.Builder.Default protected double simplifyTolerance_deg = 0.0001;
	@lombok.Builder.Default protected int coordinateDecimals = 6;

	private static final int UNKNOWN_COLOUR = -1;
	private static final List<String> COLOUR_KEYS = List.of("afname", "opwek", "rnb_afname", "rnb_opwek", "tennet_afname", "tennet_opwek", "totaal_afname", "totaal_opwek");
	private static final JsonMapper JSON = JsonMapper.builder().build();
	private static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build();
	private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory();

	private record Postcode(String postcode, String areaId, String areaName, String tennetId, String gridOperator, String municipalityCode, int offtakeColour, int feedinColour) {}

	private record TennetStation(String tennetId, String offtakeArea, String feedinArea, int offtakeColour, int feedinColour) {}

	private record AreaFigures(Double year, String gridOperator, String info, String url, Double capacityOfftake_MW, Double requiredOfftake_MW, Double queueOfftake_MW, Double requestsOfftake, Double solvedYearOfftake, Double capacityFeedin_MW, Double requiredFeedin_MW, Double queueFeedin_MW, Double requestsFeedin, Double solvedYearFeedin) {}

	private record Patch(String areaId, String tennetId, int offtakeColour, int feedinColour) {}

	private record Selection(PreparedGeometry area, Envelope envelope, Map<String, Envelope> municipalityEnvelopes) {}

	public Path targetFile(Path frontendTargetDir, String projectName) {
		return frontendTargetDir.resolve(String.format(targetFileFormat, projectName));
	}

	public void assembleData(int year, Path frontendTargetDir, String projectName, SelectedRegions selectedRegions) {
		Path targetFile = targetFile(frontendTargetDir, projectName);
		Set<String> municipalityCodes = municipalityCodesOf(selectedRegions);
		Set<String> neighbourhoodCodes = neighbourhoodCodesOf(selectedRegions);
		if (municipalityCodes.isEmpty() && neighbourhoodCodes.isEmpty()) {
			System.out.println("[CapacityMapDataAssembler] no regions selected, " + targetFile + " left as it is");
			return;
		}
		try {
			Selection selection = readSelection(neighbourhoodDir.resolve(String.format(neighbourhoodFileFormat, year)), municipalityCodes, neighbourhoodCodes);
			Map<String, Postcode> postcodes = readPostcodes();
			Map<String, TennetStation> tennetStations = readTennetStations();
			Map<String, AreaFigures> areaFigures = readAreaFigures("voedingsgebieden.csv", "voedingsgebied_id");
			Map<String, AreaFigures> tennetFigures = readAreaFigures("tennetgebieden.csv", "congestiegebied");

			Map<String, Geometry> geometries = fetchPostcodeGeometries(selection.envelope(), null);
			Set<String> areaIds = new HashSet<>();
			for (Map.Entry<String, Geometry> entry : geometries.entrySet()) {
				Postcode postcode = postcodes.get(entry.getKey());
				if (postcode != null && selection.area().contains(entry.getValue().getInteriorPoint())) {
					areaIds.add(postcode.areaId());
				}
			}
			Set<String> wanted = new HashSet<>();
			Set<String> municipalitiesToFetch = new HashSet<>();
			for (Postcode postcode : postcodes.values()) {
				if (areaIds.contains(postcode.areaId())) {
					wanted.add(postcode.postcode());
					if (!geometries.containsKey(postcode.postcode())) {
						municipalitiesToFetch.add(postcode.municipalityCode());
					}
				}
			}
			geometries.keySet().retainAll(wanted);
			for (String municipalityCode : municipalitiesToFetch) {
				Envelope envelope = selection.municipalityEnvelopes().get(municipalityCode);
				if (envelope == null) {
					System.out.println("[CapacityMapDataAssembler] no outline for municipality " + municipalityCode + ", its postcodes are left out");
					continue;
				}
				geometries.putAll(fetchPostcodeGeometries(envelope, wanted));
			}
			System.out.println("[CapacityMapDataAssembler] " + areaIds.size() + " supply areas, " + geometries.size() + " of " + wanted.size() + " postcodes have an outline");

			Map<Patch, List<Geometry>> patches = new TreeMap<>(Comparator.comparing(Patch::areaId).thenComparing(Patch::tennetId).thenComparingInt(Patch::offtakeColour).thenComparingInt(Patch::feedinColour));
			for (Map.Entry<String, Geometry> entry : geometries.entrySet()) {
				Postcode postcode = postcodes.get(entry.getKey());
				patches.computeIfAbsent(new Patch(postcode.areaId(), postcode.tennetId(), postcode.offtakeColour(), postcode.feedinColour()), k -> new ArrayList<>()).add(entry.getValue());
			}
			Map<String, String> areaNames = new HashMap<>();
			Map<String, String> postcodeGridOperators = new HashMap<>();
			for (Postcode postcode : postcodes.values()) {
				if (areaIds.contains(postcode.areaId())) {
					areaNames.putIfAbsent(postcode.areaId(), postcode.areaName());
					postcodeGridOperators.putIfAbsent(postcode.areaId(), postcode.gridOperator());
				}
			}

			GeoJsonWriter geoJsonWriter = new GeoJsonWriter(coordinateDecimals);
			geoJsonWriter.setEncodeCRS(false);
			ObjectNode collection = JSON.createObjectNode();
			collection.put("type", "FeatureCollection");
			ArrayNode features = collection.putArray("features");
			List<Patch> patchOrder = new ArrayList<>(patches.keySet());
			Geometry[] coverage = new Geometry[patchOrder.size()];
			for (int i = 0; i < coverage.length; i++) {
				coverage[i] = union(patches.get(patchOrder.get(i)));
			}
			Geometry[] simplified = CoverageSimplifier.simplify(coverage, simplifyTolerance_deg);
			Map<String, List<Geometry>> areaShapes = new TreeMap<>();
			Map<String, List<ObjectNode>> areaPatchProperties = new HashMap<>();
			for (int i = 0; i < simplified.length; i++) {
				Patch patch = patchOrder.get(i);
				ObjectNode properties = propertiesOf(patch, areaNames.get(patch.areaId()), postcodeGridOperators.get(patch.areaId()), areaFigures.get(patch.areaId()), tennetStations.get(patch.tennetId()), tennetFigures);
				properties.put("kind", "patch");
				ObjectNode feature = features.addObject();
				feature.put("type", "Feature");
				feature.set("properties", properties);
				feature.set("geometry", JSON.readTree(geoJsonWriter.write(simplified[i])));
				areaShapes.computeIfAbsent(patch.areaId(), k -> new ArrayList<>()).add(simplified[i]);
				areaPatchProperties.computeIfAbsent(patch.areaId(), k -> new ArrayList<>()).add(properties);
			}
			for (Map.Entry<String, List<Geometry>> entry : areaShapes.entrySet()) {
				ObjectNode feature = features.addObject();
				feature.put("type", "Feature");
				feature.set("properties", areaPropertiesOf(entry.getKey(), areaPatchProperties.get(entry.getKey())));
				feature.set("geometry", JSON.readTree(geoJsonWriter.write(union(entry.getValue()))));
			}
			Files.createDirectories(targetFile.getParent());
			JSON.writeValue(targetFile.toFile(), collection);
			System.out.println("[CapacityMapDataAssembler] " + targetFile + ": " + patches.size() + " coloured pieces, " + areaShapes.size() + " area outlines, " + Files.size(targetFile) / 1024 + " KB");
		} catch (IOException | ParseException e) {
			System.out.println("[CapacityMapDataAssembler] skipped, " + targetFile + " left as it is: " + e.getMessage());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new RuntimeException("assembleData() interrupted writing " + targetFile, e);
		}
	}

	//Selection
	protected Set<String> municipalityCodesOf(SelectedRegions selectedRegions) {
		Set<String> codes = new HashSet<>();
		if (selectedRegions == null || selectedRegions.selectedMunicipalityCodes() == null) {
			return codes;
		}
		for (String code : selectedRegions.selectedMunicipalityCodes()) {
			String key = CsvSource.normalizeMunicipalityCode(code);
			if (!key.isEmpty()) {
				codes.add(key);
			}
		}
		return codes;
	}

	protected Set<String> neighbourhoodCodesOf(SelectedRegions selectedRegions) {
		Set<String> codes = new HashSet<>();
		if (selectedRegions == null || selectedRegions.selectedNeighbourhoodCodes() == null) {
			return codes;
		}
		for (String code : selectedRegions.selectedNeighbourhoodCodes()) {
			String key = CsvSource.normalizeNeighbourhoodCode(code);
			if (!key.isEmpty()) {
				codes.add(key);
			}
		}
		return codes;
	}

	private Selection readSelection(Path neighbourhoodFile, Set<String> municipalityCodes, Set<String> neighbourhoodCodes) throws IOException, ParseException {
		WKTReader wktReader = new WKTReader();
		List<Geometry> selected = new ArrayList<>();
		Map<String, Envelope> municipalityEnvelopes = new HashMap<>();
		try (CsvSource r = CsvSource.open(neighbourhoodFile)) {
			while (r.next()) {
				String wkt = r.raw("wkt_geometry");
				if (wkt == null) {
					continue;
				}
				String neighbourhoodCode = CsvSource.normalizeNeighbourhoodCode(r.raw("codering"));
				String municipalityCode = CsvSource.normalizeMunicipalityCode(r.raw("codering"));
				Geometry geometry = GeometryFixer.fix(wktReader.read(wkt));
				municipalityEnvelopes.computeIfAbsent(municipalityCode, k -> new Envelope()).expandToInclude(geometry.getEnvelopeInternal());
				if (neighbourhoodCodes.contains(neighbourhoodCode) || municipalityCodes.contains(municipalityCode)) {
					selected.add(geometry);
				}
			}
		}
		if (selected.isEmpty()) {
			throw new IOException("None of the selected regions is in " + neighbourhoodFile);
		}
		Geometry area = union(selected);
		System.out.println("[CapacityMapDataAssembler] " + selected.size() + " neighbourhoods selected from " + neighbourhoodFile);
		return new Selection(PreparedGeometryFactory.prepare(area), area.getEnvelopeInternal(), municipalityEnvelopes);
	}

	//Capacity map sources
	private Map<String, Postcode> readPostcodes() throws IOException, InterruptedException {
		Map<String, Postcode> postcodes = new HashMap<>();
		Path file = download("congestie_pc6.csv");
		try (CsvSource r = CsvSource.open(file)) {
			while (r.next()) {
				String postcode = r.text("postcode");
				String areaId = r.text("voedingsgebied_id");
				if (postcode == null || areaId == null) {
					continue;
				}
				Double municipalityNumber = r.number("Gemeentecode");
				String municipalityCode = municipalityNumber == null ? "" : String.format(Locale.ROOT, "GM%04d", municipalityNumber.intValue());
				String tennetId = r.text("tennet_id");
				postcodes.put(postcode, new Postcode(postcode, areaId, r.text("voedingsgebied_naam"), tennetId == null ? "" : tennetId, r.text("RNB_postcode"), municipalityCode, colourOf(r, "afname"), colourOf(r, "opwek")));
			}
		} finally {
			Files.deleteIfExists(file);
		}
		return postcodes;
	}

	private Map<String, TennetStation> readTennetStations() throws IOException, InterruptedException {
		Map<String, TennetStation> stations = new HashMap<>();
		Path file = download("tennetcongestie.csv");
		try (CsvSource r = CsvSource.open(file)) {
			while (r.next()) {
				String tennetId = r.text("tennet_id");
				if (tennetId == null) {
					continue;
				}
				stations.put(tennetId, new TennetStation(tennetId, r.text("congestiegebied_afname"), r.text("congestiegebied_opwek"), colourOf(r, "afname"), colourOf(r, "opwek")));
			}
		} finally {
			Files.deleteIfExists(file);
		}
		return stations;
	}

	private Map<String, AreaFigures> readAreaFigures(String fileName, String keyColumn) throws IOException, InterruptedException {
		Map<String, AreaFigures> figures = new HashMap<>();
		Path file = download(fileName);
		try (CsvSource r = CsvSource.open(file)) {
			while (r.next()) {
				String key = r.text(keyColumn);
				if (key == null) {
					continue;
				}
				figures.put(key, new AreaFigures(r.number("jaar"), r.text("RNB"), r.text("info"), r.text("congestie_url"), r.number("aanwezige_transportcapaciteit_afname"), r.number("benodigde_transportcapaciteit_afname"), r.number("wachtrij_afname"), r.number("unieke_verzoeken_afname"), r.number("jaartal_opgelost_afname"), r.number("aanwezige_transportcapaciteit_invoeding"), r.number("benodigde_transportcapaciteit_invoeding"), r.number("wachtrij_invoeding"), r.number("unieke_verzoeken_invoeding"), r.number("jaartal_opgelost_invoeding")));
			}
		} finally {
			Files.deleteIfExists(file);
		}
		return figures;
	}

	private static int colourOf(CsvSource r, String column) {
		Double colour = r.number(column);
		return colour == null ? UNKNOWN_COLOUR : colour.intValue();
	}

	private static Geometry union(List<Geometry> geometries) {
		return OverlayNGRobust.union(GEOMETRY_FACTORY.buildGeometry(geometries));
	}

	private Path download(String fileName) throws IOException, InterruptedException {
		Path file = Files.createTempFile("capacitymap-", "-" + fileName);
		HttpResponse<Path> response = HTTP.send(HttpRequest.newBuilder(URI.create(capacityMapDownloadUrl + fileName)).GET().build(), HttpResponse.BodyHandlers.ofFile(file));
		if (response.statusCode() != 200) {
			Files.deleteIfExists(file);
			throw new IOException("HTTP " + response.statusCode() + " downloading " + capacityMapDownloadUrl + fileName);
		}
		return file;
	}

	//Postcode outlines
	protected Map<String, Geometry> fetchPostcodeGeometries(Envelope envelope, Set<String> keep) throws IOException, InterruptedException, ParseException {
		GeoJsonReader geoJsonReader = new GeoJsonReader();
		Map<String, Geometry> geometries = new HashMap<>();
		String url = String.format(Locale.ROOT, "%s?f=json&limit=1000&jaarcode=%d&bbox=%f,%f,%f,%f", postcode6ItemsUrl, postcode6Year, envelope.getMinX(), envelope.getMinY(), envelope.getMaxX(), envelope.getMaxY());
		while (url != null) {
			HttpResponse<String> response = HTTP.send(HttpRequest.newBuilder(URI.create(url)).GET().build(), HttpResponse.BodyHandlers.ofString());
			if (response.statusCode() != 200) {
				throw new IOException("HTTP " + response.statusCode() + " fetching " + url);
			}
			JsonNode page = JSON.readTree(response.body());
			for (JsonNode feature : page.path("features")) {
				String postcode = feature.path("properties").path("postcode6").asString(null);
				if (postcode == null || feature.path("geometry").isNull() || (keep != null && !keep.contains(postcode))) {
					continue;
				}
				geometries.put(postcode, GeometryFixer.fix(geoJsonReader.read(feature.path("geometry").toString())));
			}
			url = null;
			for (JsonNode link : page.path("links")) {
				if ("next".equals(link.path("rel").asString(null))) {
					url = link.path("href").asString(null);
				}
			}
		}
		return geometries;
	}

	//Feature properties
	private ObjectNode propertiesOf(Patch patch, String areaName, String postcodeGridOperator, AreaFigures area, TennetStation station, Map<String, AreaFigures> tennetFigures) {
		int tennetOfftakeColour = station == null ? UNKNOWN_COLOUR : station.offtakeColour();
		int tennetFeedinColour = station == null ? UNKNOWN_COLOUR : station.feedinColour();
		ObjectNode properties = JSON.createObjectNode();
		properties.put("vg", patch.areaId());
		put(properties, "naam", areaName);
		put(properties, "rnb", area != null && area.gridOperator() != null ? area.gridOperator() : postcodeGridOperator);
		put(properties, "jaar", area == null ? null : area.year());
		properties.put("afname", Math.max(patch.offtakeColour(), tennetOfftakeColour));
		properties.put("opwek", Math.max(patch.feedinColour(), tennetFeedinColour));
		properties.put("rnb_afname", patch.offtakeColour());
		properties.put("rnb_opwek", patch.feedinColour());
		properties.put("tennet_afname", tennetOfftakeColour);
		properties.put("tennet_opwek", tennetFeedinColour);
		properties.put("totaal_afname", Math.max(patch.offtakeColour(), tennetOfftakeColour));
		properties.put("totaal_opwek", Math.max(patch.feedinColour(), tennetFeedinColour));
		putFigures(properties, "", area);
		if (station != null) {
			properties.put("tennet_station", station.tennetId());
			put(properties, "tennet_gebied_af", station.offtakeArea());
			put(properties, "tennet_gebied_op", station.feedinArea());
			putOfftakeFigures(properties, "tennet_", station.offtakeArea() == null ? null : tennetFigures.get(station.offtakeArea()));
			putFeedinFigures(properties, "tennet_", station.feedinArea() == null ? null : tennetFigures.get(station.feedinArea()));
		}
		return properties;
	}

	private ObjectNode areaPropertiesOf(String areaId, List<ObjectNode> patchProperties) {
		ObjectNode first = patchProperties.get(0);
		ObjectNode properties = JSON.createObjectNode();
		properties.put("kind", "area");
		properties.put("vg", areaId);
		for (String key : List.of("naam", "rnb", "jaar")) {
			if (first.has(key)) {
				properties.set(key, first.get(key));
			}
		}
		for (String key : COLOUR_KEYS) {
			int worst = UNKNOWN_COLOUR;
			for (ObjectNode patch : patchProperties) {
				worst = Math.max(worst, patch.path(key).asInt(UNKNOWN_COLOUR));
			}
			properties.put(key, worst);
		}
		return properties;
	}

	private static void putFigures(ObjectNode properties, String prefix, AreaFigures figures) {
		putOfftakeFigures(properties, prefix, figures);
		putFeedinFigures(properties, prefix, figures);
		if (figures != null) {
			put(properties, prefix + "info", figures.info());
			put(properties, prefix + "url", figures.url());
		}
	}

	private static void putOfftakeFigures(ObjectNode properties, String prefix, AreaFigures figures) {
		if (figures == null) {
			return;
		}
		put(properties, prefix + "cap_af", figures.capacityOfftake_MW());
		put(properties, prefix + "ben_af", figures.requiredOfftake_MW());
		put(properties, prefix + "wacht_af", figures.queueOfftake_MW());
		put(properties, prefix + "verzoeken_af", figures.requestsOfftake());
		put(properties, prefix + "opgelost_af", figures.solvedYearOfftake());
	}

	private static void putFeedinFigures(ObjectNode properties, String prefix, AreaFigures figures) {
		if (figures == null) {
			return;
		}
		put(properties, prefix + "cap_op", figures.capacityFeedin_MW());
		put(properties, prefix + "ben_op", figures.requiredFeedin_MW());
		put(properties, prefix + "wacht_op", figures.queueFeedin_MW());
		put(properties, prefix + "verzoeken_op", figures.requestsFeedin());
		put(properties, prefix + "opgelost_op", figures.solvedYearFeedin());
	}

	private static void put(ObjectNode properties, String key, String value) {
		if (value != null) {
			properties.put(key, value);
		}
	}

	private static void put(ObjectNode properties, String key, Double value) {
		if (value == null) {
			return;
		}
		if (value == Math.rint(value) && !value.isInfinite()) {
			properties.put(key, value.longValue());
		} else {
			properties.put(key, value);
		}
	}
}
