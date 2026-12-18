import { exposeBack } from "./androidBack";
import {
	createAndroidHandlers,
	type NativeVaultBridge,
	vaultRootFor,
} from "./androidBridge";
import { openNoteWhenListed } from "./initialNote";
import { followLinksOnTap } from "./linkTaps";
import {
	createVaultRefresher,
	exposeRefresh,
	installPullToRefresh,
} from "./pullToRefresh";
import { keepKeyboardSuppressed } from "./readOnlyKeyboard";
import { applySystemInsets, parseSystemInsets } from "./systemInsets";
import { followNativeTheme } from "./systemTheme";
import { absolutePath } from "./vaultEntries";

type Handlers = Record<string, unknown>;
type AndroidWindow = Window & {
	TolariaAndroid?: NativeVaultBridge;
	/** Android calls this when the system bars change size (rotation, gesture vs buttons). */
	__tolariaAndroidInsets?: (json: string) => void;
};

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
// The viewer always follows the system theme: it has no Settings screen, and the first
// release let the shell save "light" as if the user had chosen it.
const THEME_STORAGE_KEY = "tolaria-theme";

function withoutGitPrompt(raw: string | null): string {
	const config = raw ? (JSON.parse(raw) as Record<string, unknown>) : {};
	return JSON.stringify({ ...config, git_setup_preference: "never" });
}

function skipDesktopOnboarding(win: AndroidWindow, vaultRoot: string): void {
	try {
		win.localStorage.setItem(AI_ONBOARDING_KEY, "1");
		win.localStorage.setItem(THEME_STORAGE_KEY, "system");
		const configKey = `${VAULT_CONFIG_PREFIX}${vaultRoot}`;
		win.localStorage.setItem(
			configKey,
			withoutGitPrompt(win.localStorage.getItem(configKey)),
		);
	} catch (error) {
		console.warn("[android-bridge] could not skip desktop onboarding", error);
	}
}

function followSystemInsets(
	win: AndroidWindow,
	bridge: NativeVaultBridge,
): void {
	const root = win.document.documentElement;
	applySystemInsets(root, parseSystemInsets(bridge.systemInsets?.()));
	win.__tolariaAndroidInsets = (json) =>
		applySystemInsets(root, parseSystemInsets(json));
}

export function installAndroidBridge(win: AndroidWindow): boolean {
	const bridge = win.TolariaAndroid;
	if (!bridge) return false;
	const refresher = createVaultRefresher(win);
	const refresh = () => refresher.refresh();
	installHandlers(win, createAndroidHandlers(bridge, refresher));
	exposeRefresh(win, refresh);
	exposeBack(win);
	refuseDevApi(win);
	skipDesktopOnboarding(win, vaultRootFor(bridge.vaultName()));
	followSystemInsets(win, bridge);
	followLinksOnTap(win);
	if (bridge.isDarkTheme) followNativeTheme(win, bridge.isDarkTheme());
	const vaultRoot = vaultRootFor(bridge.vaultName());
	const initialNote = bridge.initialNotePath?.() ?? "";
	win.addEventListener(
		"DOMContentLoaded",
		() => {
			keepKeyboardSuppressed(win.document);
			installPullToRefresh(win.document, refresh);
			if (initialNote)
				openNoteWhenListed(win, absolutePath(vaultRoot, initialNote));
		},
		{ once: true },
	);
	return true;
}

installAndroidBridge(window as AndroidWindow);
