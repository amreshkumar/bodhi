import {
	createAndroidHandlers,
	type NativeVaultBridge,
	vaultRootFor,
} from "./androidBridge";

type Handlers = Record<string, unknown>;
type AndroidWindow = Window & { TolariaAndroid?: NativeVaultBridge };

/**
 * Runs before the shell's modules. The shell assigns its demo handlers to
 * `window.__mockHandlers`; this keeps them and lays the vault handlers over them.
 */
function installHandlers(win: AndroidWindow, overrides: Handlers): void {
	let merged: Handlers = { ...overrides };
	Object.defineProperty(win, "__mockHandlers", {
		configurable: true,
		get: () => merged,
		set: (base: Handlers) => {
			merged = { ...base, ...overrides };
		},
	});
}

/** There is no dev vault API in the APK: answer its probe at once instead of waiting on it. */
function refuseDevApi(win: AndroidWindow): void {
	const nativeFetch = win.fetch.bind(win);
	win.fetch = (input, init) => {
		const url = new URL(
			input instanceof Request ? input.url : String(input),
			win.location.href,
		);
		if (url.pathname.startsWith("/api/"))
			return Promise.resolve(new Response(null, { status: 404 }));
		return nativeFetch(input, init);
	};
}

// Local CLI agents and Git cannot run on a phone, so their desktop prompts never apply here.
const AI_ONBOARDING_KEY = "tolaria:ai-agents-onboarding-dismissed";
const VAULT_CONFIG_PREFIX = "laputa:vault-config:";

function withoutGitPrompt(raw: string | null): string {
	const config = raw ? (JSON.parse(raw) as Record<string, unknown>) : {};
	return JSON.stringify({ ...config, git_setup_preference: "never" });
}

function skipDesktopOnboarding(win: AndroidWindow, vaultRoot: string): void {
	try {
		win.localStorage.setItem(AI_ONBOARDING_KEY, "1");
		const configKey = `${VAULT_CONFIG_PREFIX}${vaultRoot}`;
		win.localStorage.setItem(
			configKey,
			withoutGitPrompt(win.localStorage.getItem(configKey)),
		);
	} catch (error) {
		console.warn("[android-bridge] could not skip desktop onboarding", error);
	}
}

export function installAndroidBridge(win: AndroidWindow): boolean {
	const bridge = win.TolariaAndroid;
	if (!bridge) return false;
	installHandlers(win, createAndroidHandlers(bridge));
	refuseDevApi(win);
	skipDesktopOnboarding(win, vaultRootFor(bridge.vaultName()));
	return true;
}

installAndroidBridge(window as AndroidWindow);
