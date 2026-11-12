import fs from "node:fs"
import path from "node:path"
import { defineConfig, type Plugin } from "vite"
import { svelte } from "@sveltejs/vite-plugin-svelte"
import tailwindcss from "@tailwindcss/vite"

/**
 * Emit a standalone `index.html` alongside the library entrypoint `index.js` and `style.css`
 * so the built frontend works both when dynamically imported by the orchestrator client library
 * and when opened directly in a browser.
 */
function standaloneIndexHtmlPlugin(): Plugin {
    return {
        name: "standalone-index-html",
        writeBundle(outputOptions) {
            const outputDirectory = outputOptions.dir ?? "dist"
            const sourceHtml = fs.readFileSync(path.resolve("index.html"), "utf-8")
            const builtHtml = sourceHtml.replace(
                '<script type="module" src="/src/main.ts"></script>',
                '<link rel="stylesheet" href="./style.css" />\n        <script type="module" src="./index.js"></script>',
            )
            fs.writeFileSync(path.join(outputDirectory, "index.html"), builtHtml, "utf-8")
        },
    }
}

// https://vite.dev/config/
export default defineConfig({
    base: "./",
    envDir: "../../frontend",
    plugins: [tailwindcss(), svelte(), standaloneIndexHtmlPlugin()],
    experimental: {
        renderBuiltUrl(filename, { hostType }) {
            if (hostType === "js") {
                return {
                    runtime: `new URL(${JSON.stringify("./" + filename)}, import.meta.url).href`,
                }
            }
            return { relative: true }
        },
    },
    build: {
        cssCodeSplit: false,
        rolldownOptions: {
            input: {
                index: "src/main.ts",
            },
            preserveEntrySignatures: "exports-only",
            output: {
                entryFileNames: "[name].js",
                chunkFileNames: "assets/[name]-[hash].js",
                assetFileNames: (assetInfo) => {
                    if (
                        assetInfo.names?.some((name) => name.endsWith(".css"))
                    ) {
                        return "style.css"
                    }
                    return "assets/[name]-[hash][extname]"
                },
            },
        },
    },
    resolve: {
        conditions: ["development", "svelte", "browser"],
        dedupe: ["svelte"],
    },
    server: {
        fs: {
            allow: ["../../frontend", "."],
        },
    },
    optimizeDeps: {
        // make hot reload work for the shared components
        exclude: ["lux-frontend"],
    },
})
