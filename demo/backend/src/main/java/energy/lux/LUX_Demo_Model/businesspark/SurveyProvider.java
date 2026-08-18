package energy.lux.LUX_Demo_Model.businesspark;

import energy.lux.loader.temporary.RepoRoot;

import com.zenmo.zummon.JsonDecodeSettingsKt;
import com.zenmo.zummon.companysurvey.Survey;
import java.nio.file.*;
import java.util.*;
import kotlinx.serialization.KSerializer;
import kotlinx.serialization.builtins.BuiltinSerializersKt;
import kotlinx.serialization.json.Json;

/**
 * Supplies the BUSINESSPARK ZORM survey data to the headless loader from a deterministic, local
 * fixture (captured once by tools/fixture/capture_survey_fixture.ps1 via the live Vallum API).
 *
 * <p>Decoding uses the SAME kotlinx.serialization {@code Json} that the Vallum client uses to decode
 * the API response ({@link JsonDecodeSettingsKt#getJsonDecoder()}), so the {@link Survey} object graph
 * the loader consumes is byte-for-byte what AnyLogic's {@code f_getSurveys} would receive.
 *
 * <p>If the fixture is absent (Woonwijk always), this returns an EMPTY list and the survey branch
 * no-ops — leaving the generic-only behaviour unchanged and the build/parity green. The fixture is
 * DEMO data (synthetic "Demo bedrijf A..K"; no real client data) and is committed in-repo under
 * {@code spike/fixtures/} (see {@link #DEFAULT_FIXTURE}).
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class SurveyProvider {

    /** Default fixture path — DEMO survey data, committed in-repo (resolved via {@link RepoRoot}). */
    public static final String DEFAULT_FIXTURE =
            RepoRoot.get() + "/demo/backend/data/Demo_Bedrijventerrein-main/Demo_Bedrijventerrein-main/data_Demo_Bedrijventerrein/survey_fixture_businesspark.json";

    private SurveyProvider() {}

    /** Load surveys from the fixture, or an empty list if the fixture is absent/unreadable. */
    public static List<Survey> loadSurveys(String fixturePath) {
        Path p = Paths.get(fixturePath == null || fixturePath.isBlank() ? DEFAULT_FIXTURE : fixturePath);
        try {
            if (!Files.exists(p)) {
                System.out.println("[SurveyProvider] no fixture at " + p + " -> 0 surveys (survey branch skipped)");
                return Collections.emptyList();
            }
            String content = Files.readString(p);
            Json json = JsonDecodeSettingsKt.getJsonDecoder();
            KSerializer<Survey> surveySer = Survey.Companion.serializer();
            KSerializer<List<Survey>> listSer = BuiltinSerializersKt.ListSerializer(surveySer);
            List<Survey> surveys = json.decodeFromString(listSer, content);
            System.out.println("[SurveyProvider] loaded " + surveys.size() + " surveys from fixture " + p);
            return surveys;
        } catch (Exception e) {
            System.out.println("[SurveyProvider] fixture load FAILED (" + e + ") -> 0 surveys");
            return Collections.emptyList();
        }
    }

    /** Convenience: load from the default fixture path. */
    public static List<Survey> loadSurveys() {
        return loadSurveys(DEFAULT_FIXTURE);
    }

    /**
     * Fail with a pointed message when the fixture is missing, instead of letting a fixture-less run masquerade
     * as an anchor regression. {@link #loadSurveys} deliberately returns an EMPTY list when the fixture is absent
     * (Woonwijk always) — which for BUSINESSPARK silently no-ops the survey branch: 223 grid connections instead
     * of 225, and every anchor shifts. Anchor tests call this first so the cause is named, not hunted.
     */
    public static void assertFixture() {
        Path p = Path.of(DEFAULT_FIXTURE);
        if (!Files.isReadable(p)) {
            throw new AssertionError("survey fixture missing at " + p.toAbsolutePath()
                    + " — the BUSINESSPARK anchors need it (13 surveys / 225 grid connections; without it the model"
                    + " loads 223 and every anchor shifts). Restore it before reading anything into a red anchor.");
        }
    }
}
