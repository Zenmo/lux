import { defineConfig } from 'vite'
import { svelte } from '@sveltejs/vite-plugin-svelte'
import tailwindcss from '@tailwindcss/vite'

// Svelte 5 + Tailwind v4 (CSS-first, no tailwind.config.js — the LUX token bridge lives in src/app.css @theme).
export default defineConfig({
  plugins: [tailwindcss(), svelte()],
  server: { port: 5175 },
})
