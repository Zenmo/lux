// Prettier code formatter configuration
//
// Format a single file using:
//   npx prettier --write <path-to-file>
//
// Examples (run from the directory containing this file):
//   npx prettier --write src/lib/results.ts
//   npx prettier --check src/lib/map/LegendBody.svelte

/** @type {import("prettier").Config} */
export default {
    tabWidth: 4,
    semi: false,
    experimentalOperatorPosition: "start",
    plugins: [
        "prettier-plugin-svelte",
        "prettier-plugin-curly",
    ],
    overrides: [
        {
            files: "*.svelte",
            options: {
                parser: "svelte",
                // Svelte trims whitespace
                htmlWhitespaceSensitivity: "ignore",
            }
        }
    ],
}
