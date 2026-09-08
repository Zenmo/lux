import { defineConfig } from 'vitest/config'

export default defineConfig({
	test: {
		// Without this, vitest's default include also picks up the compiled .test.js copies that
		// `npm run package` leaves in dist/ and .svelte-kit/__package__/, running every test 3x over.
		include: ['src/lib/**/*.test.ts'],
	},
})
