import { defineConfig } from "vitest/config";

// Separate from vite.config.ts: unit tests need neither the server nor the route tree.
export default defineConfig({
	resolve: { tsconfigPaths: true },
	test: { include: ["src/**/*.test.{ts,tsx}"] },
});
