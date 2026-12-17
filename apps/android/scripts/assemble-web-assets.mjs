// Copies the web build of the shared shell into the Android app's assets and adds the
// vault bridge in front of it. Run `pnpm android:assets` (it builds the web shell first).
import { execFileSync } from "node:child_process";
import {
	cpSync,
	existsSync,
	mkdirSync,
	readFileSync,
	rmSync,
	writeFileSync,
} from "node:fs";
import { fileURLToPath } from "node:url";

const repoRoot = fileURLToPath(new URL("../../../", import.meta.url));
const webDist = `${repoRoot}apps/web/dist`;
const assetsDir = `${repoRoot}apps/android/app/src/main/assets`;
const shellDir = `${assetsDir}/www`;
const demoDir = `${assetsDir}/demo-vault`;
const BRIDGE_TAG = '<script src="/android-bridge.js"></script>';
const STYLE_TAG = '<link rel="stylesheet" href="/android.css" />';
// Names the phone styles' layer before the shell's, so their !important rules win (android.css).
const LAYER_TAG = "<style>@layer android-viewer;</style>";
// Web-only files: the offline worker, the collaboration spike page, source maps.
const SKIPPED = [/service-worker\.js$/, /collab\.html$/, /\.map$/, /\/apps$/];

function buildWebShell() {
	execFileSync(
		"npx",
		["vite", "build", "--config", "apps/web/vite.config.ts"],
		{ cwd: repoRoot, stdio: "inherit" },
	);
}

function copyShell() {
	rmSync(shellDir, { recursive: true, force: true });
	cpSync(webDist, shellDir, {
		recursive: true,
		filter: (source) => !SKIPPED.some((pattern) => pattern.test(source)),
	});
}

function bundleBridge() {
	execFileSync(
		"npx",
		[
			"esbuild",
			"apps/android/bridge/main.ts",
			"--bundle",
			"--format=iife",
			"--target=chrome90",
			"--minify",
			`--outfile=${shellDir}/android-bridge.js`,
		],
		{ cwd: repoRoot, stdio: "inherit" },
	);
}

/** The bridge is a classic script, so it runs before the shell's deferred module scripts. */
function injectBridge() {
	const indexPath = `${shellDir}/index.html`;
	const html = readFileSync(indexPath, "utf8");
	if (!html.includes('<meta charset="UTF-8" />') || !html.includes("</head>"))
		throw new Error("index.html changed shape: cannot place the bridge");
	cpSync(
		`${repoRoot}apps/android/bridge/android.css`,
		`${shellDir}/android.css`,
	);
	// The phone styles go last in <head>, after the shell's own stylesheets.
	const withBridge = html
		.replace(
			'<meta charset="UTF-8" />',
			`<meta charset="UTF-8" />\n    ${LAYER_TAG}\n    ${BRIDGE_TAG}`,
		)
		.replace("</head>", `  ${STYLE_TAG}\n  </head>`);
	writeFileSync(indexPath, withBridge);
}

function copyDemoVault() {
	rmSync(demoDir, { recursive: true, force: true });
	mkdirSync(demoDir, { recursive: true });
	cpSync(`${repoRoot}demo-vault-v2`, demoDir, {
		recursive: true,
		filter: (source) => !/\/\.[^/]+$/.test(source),
	});
}

if (!process.argv.includes("--skip-web-build") || !existsSync(webDist))
	buildWebShell();
copyShell();
bundleBridge();
injectBridge();
copyDemoVault();
console.log(`Android assets ready in ${assetsDir}`);
