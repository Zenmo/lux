package energy.lux.util;

import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Resolves the repository root for DEFAULT data/output paths, so worktrees and fresh clones work
 * without editing code. This only changes HOW the root is found; every default path below the root
 * stays verbatim (faithfulness: no physics, no defaults-behavior change).
 *
 * <p>Resolution order:
 * <ol>
 *   <li>system property {@code lux.repo.root} (pass {@code -Dlux.repo.root=...})</li>
 *   <li>environment variable {@code LUX_REPO_ROOT}</li>
 *   <li>walk up from this class's code-source location
 *       until a directory containing a {@code backend} subdirectory is found</li>
 *   <li>the historical hardcoded default {@code C:/dev/lux-refactor}</li>
 * </ol>
 *
 * @return forward-slash path without trailing slash, e.g. {@code C:/dev/lux-refactor}
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class RepoRoot {
    private RepoRoot() {}

    /** The pre-2026-07-14 hardcoded root; kept as the last-resort fallback (verbatim behavior). */
    private static final String FALLBACK = "C:/dev/lux-refactor";

    public static String get() {
        String p = System.getProperty("lux.repo.root");
        if (p == null || p.isBlank()) p = System.getenv("LUX_REPO_ROOT");
        if (p != null && !p.isBlank()) return norm(p);
        try {
            Path loc = Path.of(RepoRoot.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path dir = Files.isDirectory(loc) ? loc : loc.getParent();   // class dir, or the jar's folder
            for (Path q = dir; q != null; q = q.getParent()) {
                if (Files.isDirectory(q.resolve("backend"))) return norm(q.toString());
            }
        } catch (URISyntaxException | RuntimeException e) {
            // no resolvable code source (e.g. exotic classloader) -> historical default below
        }
        return FALLBACK;
    }

    private static String norm(String s) {
        String t = s.replace('\\', '/');
        return t.endsWith("/") ? t.substring(0, t.length() - 1) : t;
    }
}
