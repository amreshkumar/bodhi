/**
 * Images in a note point at files in the vault. The desktop app turns those links into file URLs
 * (src/utils/vaultImages.ts, Tauri only); here Android serves the vault's files at `/vault/`, and
 * this rewrites the links to that address before the editor sees the note.
 */

export const VAULT_FILES_PREFIX = "/vault/";

const IMAGE_EXTENSION = /\.(?:avif|bmp|gif|jpe?g|png|svg|webp)$/i;
const URL_SCHEME = /^[a-z][a-z0-9+.-]*:/i;
const FENCE = /^\s{0,3}(`{3,}|~{3,})/;
// ![alt](url "title") and ![alt](<url with spaces>)
const MARKDOWN_IMAGE =
	/!\[([^\]\n]*)\]\(\s*(<[^>\n]+>|[^)\s]+)(\s+"[^"\n]*")?\s*\)/g;
// ![[picture.png]] and ![[picture.png|alt]]
const WIKILINK_EMBED = /!\[\[([^\]|\n]+)(?:\|([^\]\n]*))?\]\]/g;

export interface VaultFileIndex {
	has(path: string): boolean;
	/** Paths with this file name, shortest first. */
	byName(name: string): string[];
}

function fileName(path: string): string {
	return path.slice(path.lastIndexOf("/") + 1).toLowerCase();
}

export function indexVaultFiles(paths: string[]): VaultFileIndex {
	const all = new Set(paths);
	const named = new Map<string, string[]>();
	for (const path of paths) {
		const list = named.get(fileName(path)) ?? [];
		list.push(path);
		named.set(fileName(path), list);
	}
	for (const list of named.values()) list.sort((a, b) => a.length - b.length);
	return {
		has: (path) => all.has(path),
		byName: (name) => named.get(name.toLowerCase()) ?? [],
	};
}

function safeDecode(value: string): string {
	try {
		return decodeURIComponent(value);
	} catch {
		return value;
	}
}

/** Joins and normalises; null when the path climbs out of the vault. */
export function joinVaultPath(base: string, relative: string): string | null {
	const segments = base ? base.split("/") : [];
	for (const segment of relative.split("/")) {
		if (segment === "" || segment === ".") continue;
		if (segment !== "..") segments.push(segment);
		else if (segments.pop() === undefined) return null;
	}
	return segments.length > 0 ? segments.join("/") : null;
}

function noteFolder(notePath: string): string {
	return notePath.includes("/")
		? notePath.slice(0, notePath.lastIndexOf("/"))
		: "";
}

/** The vault file a link names: as written (from the note's folder or the vault root), else by its name. */
export function resolveVaultFile(
	link: string,
	notePath: string,
	files: VaultFileIndex,
): string | null {
	const target = safeDecode(link.trim());
	if (!target || URL_SCHEME.test(target) || target.startsWith("#")) return null;
	const candidates = target.startsWith("/")
		? [joinVaultPath("", target)]
		: [joinVaultPath(noteFolder(notePath), target), joinVaultPath("", target)];
	const found = candidates.find((path) => path !== null && files.has(path));
	return found ?? files.byName(fileName(target))[0] ?? null;
}

export function vaultFileUrl(path: string): string {
	return VAULT_FILES_PREFIX + path.split("/").map(encodeURIComponent).join("/");
}

function rewriteLine(
	line: string,
	notePath: string,
	files: VaultFileIndex,
): string {
	return line
		.replace(WIKILINK_EMBED, (whole, target: string, alt?: string) => {
			if (!IMAGE_EXTENSION.test(target.trim())) return whole;
			const path = resolveVaultFile(target, notePath, files);
			return path ? `![${alt ?? ""}](${vaultFileUrl(path)})` : whole;
		})
		.replace(
			MARKDOWN_IMAGE,
			(whole, alt: string, rawUrl: string, title?: string) => {
				const url = rawUrl.startsWith("<") ? rawUrl.slice(1, -1) : rawUrl;
				const path = resolveVaultFile(url, notePath, files);
				return path ? `![${alt}](${vaultFileUrl(path)}${title ?? ""})` : whole;
			},
		);
}

/** Rewrites every image link that names a vault file; code blocks stay as they are. */
export function rewriteNoteImages(
	markdown: string,
	notePath: string,
	files: VaultFileIndex,
): string {
	if (!markdown.includes("![")) return markdown;
	let fence: string | null = null;
	return markdown
		.split("\n")
		.map((line) => {
			const marker = FENCE.exec(line)?.[1];
			if (marker && (fence === null || marker.startsWith(fence))) {
				fence = fence === null ? marker : null;
				return line;
			}
			return fence === null ? rewriteLine(line, notePath, files) : line;
		})
		.join("\n");
}
