import { fileURLToPath } from "node:url";
import { defineConfig } from "vitest/config";

// The Android vault bridge: plain functions, no DOM. Run with `pnpm test:android`.
const REPO_ROOT = fileURLToPath(new URL("../..", import.meta.url));

export default defineConfig({
	root: REPO_ROOT,
	test: {
		environment: "node",
		include: ["apps/android/bridge/**/*.test.ts"],
	},
});
