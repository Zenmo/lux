---
name: java-format
description: Use when formatting Java code in the LUX backend with the Prince of Space formatter via Spotless. Trigger on "format", "format this file", "format this directory", "spotless", "prince of space" for Java sources.
---

# Java formatting

The backend formats Java with [Prince of Space](https://github.com/agustafson/prince-of-space) through Spotless.

All Gradle commands below run from the `../../backend` directory using `./gradlew`
(Windows: `.\gradlew.bat`).

## Format a single file

Use Spotless's built-in fast single-file hook:

```bash
./gradlew spotlessApply -PspotlessIdeHook=/absolute/path/to/File.java
```

- The path must be absolute.
- To format several files at once, pass a comma-separated list of absolute paths.

## Format a directory

```bash
./gradlew spotlessApply -PspotlessPath=/absolute/path/to/dir
```

- The path must be absolute.
- Every `.java` file under the directory is formatted.
- Only the Gradle module containing the path is formatted; other modules no-op.

## Format a whole module

```bash
./gradlew :Engine:spotlessApply
```

## Check (dry-run, no changes)

```bash
./gradlew spotlessCheck
```

- `spotlessCheck` reports which files would change without modifying them. Use it to verify.

## Steps when asked to format a file or directory

1. Resolve the target to an absolute path. If the user gave a relative path, prefix the repository root.
2. Determine scope:
   - a single file -> `-PspotlessIdeHook=<abs file>`
   - a directory -> `-PspotlessPath=<abs dir>`
3. Run the matching `spotlessApply` command from `./backend`.
4. Optionally confirm with `spotlessCheck`.

## Notes

- Java modules are `Loader`, `Engine`, `UIService`, and `anylogicstub`. `shared` is Kotlin Multiplatform and is not formatted by this plugin.
