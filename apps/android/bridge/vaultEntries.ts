import {
	type Frontmatter,
	frontmatterFlag,
	frontmatterProperties,
	frontmatterScalar,
	parseDocument,
} from "../../../packages/vault-index/src/frontmatter";
import {
	buildVaultIndex,
	type VaultEntry as IndexEntry,
} from "../../../packages/vault-index/src/index";

/** One markdown file as the Android side reports it: a path relative to the vault root. */
export interface AndroidVaultFile {
	path: string;
	size: number;
	modifiedAt: number | null;
	createdAt: number | null;
	content: string;
}

export interface FolderNode {
	name: string;
	path: string;
	children: FolderNode[];
}

export type ShellEntry = Record<string, unknown> & {
	path: string;
	title: string;
	isA: string | null;
};

function frontmatterNumber(
	frontmatter: Frontmatter,
	keys: string[],
): number | null {
	const raw = keys
		.map((key) => frontmatter[key])
		.find((value) => value !== undefined && value !== null);
	const value = typeof raw === "number" ? raw : Number(raw ?? Number.NaN);
	return Number.isFinite(value) ? value : null;
}

function typeMetadata(frontmatter: Frontmatter): Record<string, unknown> {
	return {
		icon: frontmatterScalar(frontmatter, ["icon", "_icon"]),
		color: frontmatterScalar(frontmatter, ["color"]),
		order: frontmatterNumber(frontmatter, ["order", "_order"]),
		sidebarLabel: frontmatterScalar(frontmatter, [
			"sidebar label",
			"sidebar_label",
			"_sidebar_label",
		]),
		sort: frontmatterScalar(frontmatter, ["sort", "_sort"]),
		view: frontmatterScalar(frontmatter, ["view"]),
		template: frontmatterScalar(frontmatter, ["template"]),
	};
}

function stateMetadata(frontmatter: Frontmatter): Record<string, unknown> {
	const visible = frontmatterScalar(frontmatter, ["visible"]);
	return {
		archived: frontmatterFlag(frontmatter, ["archived", "_archived"]),
		organized: frontmatterFlag(frontmatter, ["_organized"]),
		visible:
			visible === null ? null : frontmatterFlag(frontmatter, ["visible"]),
		properties: frontmatterProperties(frontmatter),
	};
}

function frontmatterMetadata(content: string): Record<string, unknown> {
	const { frontmatter } = parseDocument(content);
	return { ...typeMetadata(frontmatter), ...stateMetadata(frontmatter) };
}

/** The shell's own path for a vault-relative file. */
export function absolutePath(root: string, relativePath: string): string {
	return `${root}/${relativePath}`;
}

function toShellEntry(
	root: string,
	indexed: IndexEntry,
	file: AndroidVaultFile,
): ShellEntry {
	return {
		...indexed,
		...frontmatterMetadata(file.content),
		path: absolutePath(root, indexed.path),
		isA: indexed.isA === "Note" ? null : (indexed.isA ?? null),
		modifiedAt: file.modifiedAt,
		createdAt: file.createdAt,
	};
}

/** Turns the files the Android side read into the entries `list_vault` answers with. */
export function buildShellEntries(
	root: string,
	files: AndroidVaultFile[],
): ShellEntry[] {
	const byPath = new Map(files.map((file) => [file.path, file]));
	const indexed = buildVaultIndex(
		files.map((file) => ({ ...file, relativePath: file.path })),
	);
	return indexed.flatMap((entry) => {
		const file = byPath.get(entry.path);
		return file ? [toShellEntry(root, entry, file)] : [];
	});
}

function childFolder(parent: FolderNode, name: string): FolderNode {
	const existing = parent.children.find((child) => child.name === name);
	if (existing) return existing;
	const created = {
		name,
		path: parent.path ? `${parent.path}/${name}` : name,
		children: [],
	};
	parent.children.push(created);
	return created;
}

/** The folder tree the sidebar shows, from the vault-relative file paths. */
export function buildFolderTree(relativePaths: string[]): FolderNode[] {
	const root: FolderNode = { name: "", path: "", children: [] };
	for (const filePath of relativePaths) {
		const folders = filePath.split("/").slice(0, -1);
		folders.reduce(childFolder, root);
	}
	return root.children;
}
