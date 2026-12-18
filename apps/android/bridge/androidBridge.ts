import { indexVaultFiles, rewriteNoteImages } from "./noteImages";
import {
	type AndroidVaultFile,
	absolutePath,
	buildFolderTree,
	buildShellEntries,
	type ShellEntry,
} from "./vaultEntries";

/** What the Java side exposes to the page as `window.TolariaAndroid`. */
export interface NativeVaultBridge {
	vaultName(): string;
	listMarkdownFiles(): string;
	/** `{"top": 24, "bottom": 48}` in CSS pixels; absent in older builds. */
	systemInsets?(): string;
	/** The system night mode, which the page follows (systemTheme.ts). */
	isDarkTheme?(): boolean;
	/** JSON array of the vault's non-Markdown paths, found by the last listing. */
	listOtherFiles?(): string;
	/** A note to open at once (a file another app handed over), or "". */
	initialNotePath?(): string;
}

type Handler = (args?: Record<string, unknown>) => unknown;
type Handlers = Record<string, Handler>;

interface VaultState {
	entries: ShellEntry[];
	content: Map<string, string>;
	folders: ReturnType<typeof buildFolderTree>;
}

const VAULT_ROOT_PREFIX = "/android-vault/";
const NO_GIT_COMMANDS = [
	"get_modified_files",
	"get_vault_pulse",
	"get_file_history",
	"get_conflict_files",
	"list_views",
];

export function vaultRootFor(name: string): string {
	return `${VAULT_ROOT_PREFIX}${name.replace(/[/\\]/g, "_") || "Vault"}`;
}

function readVault(bridge: NativeVaultBridge, root: string): VaultState {
	const files = JSON.parse(bridge.listMarkdownFiles()) as AndroidVaultFile[];
	// Listed after the notes: the native side learns the other files while listing them.
	const others = indexVaultFiles(
		JSON.parse(bridge.listOtherFiles?.() ?? "[]") as string[],
	);
	return {
		entries: buildShellEntries(root, files),
		content: new Map(
			files.map((file) => [
				absolutePath(root, file.path),
				rewriteNoteImages(file.content, file.path, others),
			]),
		),
		folders: buildFolderTree(files.map((file) => file.path)),
	};
}

function argPath(args?: Record<string, unknown>): string {
	return String(args?.path ?? "");
}

function searchResults(state: VaultState, args?: Record<string, unknown>) {
	const query = String(args?.query ?? "").toLowerCase();
	const matches = query
		? state.entries.filter(
				(entry) =>
					entry.title.toLowerCase().includes(query) ||
					(state.content.get(entry.path) ?? "").toLowerCase().includes(query),
			)
		: [];
	const results = matches.slice(0, 20).map((entry) => ({
		title: entry.title,
		path: entry.path,
		snippet: entry.snippet ?? "",
		score: 1,
		note_type: entry.isA,
	}));
	return { results, elapsed_ms: 0, query, mode: args?.mode ?? "keyword" };
}

function vaultListHandlers(root: string, label: string): Handlers {
	const list = { vaults: [{ label, path: root }], active_vault: root };
	return {
		load_vault_list: () => list,
		save_vault_list: () => null,
		get_last_vault_path: () => root,
		set_last_vault_path: () => null,
		get_default_vault_path: () => root,
		check_vault_exists: () => true,
		is_git_repo: () => false,
	};
}

function noteHandlers(
	load: () => VaultState,
	reload: () => VaultState,
): Handlers {
	return {
		list_vault: () => load().entries,
		reload_vault: () => reload().entries,
		read_vault_snapshot: () => load().entries,
		list_vault_folders: () => load().folders,
		reload_vault_entry: (args) =>
			load().entries.find((entry) => entry.path === argPath(args)),
		get_note_content: (args) => load().content.get(argPath(args)) ?? "",
		validate_note_content: (args) =>
			load().content.get(argPath(args)) === args?.content,
		get_all_content: () => Object.fromEntries(load().content),
		search_vault: (args) => searchResults(load(), args),
		// Viewer build: edits stay in this session and are never written to the vault folder.
		save_note_content: (args) => {
			load().content.set(argPath(args), String(args?.content ?? ""));
			return null;
		},
	};
}

/** The command handlers that replace the demo data with the vault the user opened. */
/** Lets a refresh ask for a fresh read of the folder, and hear when it happened. */
export interface VaultReloads {
	/** True once per requested refresh. */
	takeRequest(): boolean;
	reloaded(): void;
}

const NO_RELOADS: VaultReloads = {
	takeRequest: () => false,
	reloaded: () => {},
};

export function createAndroidHandlers(
	bridge: NativeVaultBridge,
	reloads: VaultReloads = NO_RELOADS,
): Handlers {
	const label = bridge.vaultName();
	const root = vaultRootFor(label);
	let state: VaultState | null = null;
	// The folder may have changed since (sync, edits in another app): read it again.
	const reload = () => {
		state = readVault(bridge, root);
		reloads.reloaded();
		return state;
	};
	// On the web build the shell's "Reload Vault" asks for `list_vault`, not `reload_vault`.
	const load = () => {
		if (reloads.takeRequest()) return reload();
		state ??= readVault(bridge, root);
		return state;
	};
	const noGit = Object.fromEntries(
		NO_GIT_COMMANDS.map((command) => [command, () => []]),
	);
	return {
		...noGit,
		...vaultListHandlers(root, label),
		...noteHandlers(load, reload),
	};
}
