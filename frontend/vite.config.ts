import { resolve } from 'path'
import tailwindcss from '@tailwindcss/vite';
import { defineConfig } from 'vite';
import {svelte} from '@sveltejs/vite-plugin-svelte'
import dts from 'unplugin-dts/vite'

export default defineConfig({
	plugins: [
		tailwindcss(),
		svelte(),
		dts({ tsconfigPath: './tsconfig.app.json' }),
	],
	build: {
		lib: {
			entry: resolve(__dirname, 'src/lib/index.ts'),
			formats: ['es'],
			fileName: () => 'index.js',
		}
	}
});
