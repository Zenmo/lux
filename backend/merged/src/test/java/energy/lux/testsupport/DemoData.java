package energy.lux.testsupport;

import energy.lux.Loader.SurveyProvider;
import energy.lux.util.RepoRoot;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Where the two committed demo datasets live, for the gate tests. The paths are the same defaults the
 * {@code energy.lux.app.Run*} entry points use, resolved through {@link RepoRoot} so worktrees and fresh
 * clones work without editing code. Each can be overridden with a system property, e.g.
 * {@code -Dlux.demo.businesspark.db=...}.
 *
 * <p><b>Fixture dependency (marathon plan 0.1).</b> The BUSINESSPARK anchors only reproduce with the survey
 * fixture present at {@link SurveyProvider#DEFAULT_FIXTURE} — 13 surveys, 225 grid connections. Without it the
 * survey branch no-ops and the model loads 223 grid connections with different totals. {@link #assertFixture()}
 * fails loudly instead of letting a fixture-less run masquerade as an anchor regression.
 */
public final class DemoData {

    private DemoData() {}

    public static String businessparkDb() {
        return System.getProperty("lux.demo.businesspark.db",
                RepoRoot.get() + "/backend/merged/data/Demo_Bedrijventerrein-main/Demo_Bedrijventerrein-main/database/db");
    }

    public static String woonwijkDb() {
        return System.getProperty("lux.demo.woonwijk.db",
                RepoRoot.get() + "/backend/merged/data/Demo_Woonwijk-main/Demo_Woonwijk-main/database/db");
    }

    /** Fail with a pointed message when the survey fixture is missing — 223 GCs instead of 225 is not a regression. */
    public static void assertFixture() {
        Path p = Path.of(SurveyProvider.DEFAULT_FIXTURE);
        if (!Files.isReadable(p)) {
            throw new AssertionError("survey fixture missing at " + p.toAbsolutePath()
                    + " — the BUSINESSPARK anchors need it (13 surveys / 225 grid connections; without it the model"
                    + " loads 223 and every anchor shifts). Restore it before reading anything into a red anchor.");
        }
    }
}
