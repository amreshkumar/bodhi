import { describe, expect, it } from "vitest";
import {
	createAndroidHandlers,
	type NativeVaultBridge,
	vaultRootFor,
} from "./androidBridge";
import { type AndroidVaultFile, buildFolderTree } from "./vaultEntries";

const FILES: AndroidVaultFile[] = [
	{
		path: "welcome.md",
		size: 40,
		modifiedAt: 10,
		createdAt: 5,
		content: "# Welcome\n\nSee [[projects/alpha]].\n",
	},
	{
		path: "projects/alpha.md",
		size: 60,
		modifiedAt: 20,
		createdAt: null,
		content:
			"---\ntype: Project\nstatus: Active\n---\n# Alpha\n\nShip the viewer.\n",
	},
	{
		path: "project.md",
		size: 30,
		modifiedAt: 1,
		createdAt: 1,
		content:
			"---\ntype: Type\nicon: rocket\ncolor: blue\norder: 2\n---\n# Project\n",
	},
];

function fakeBridge(files = FILES): NativeVaultBridge & { reads: number } {
	const bridge = {
		reads: 0,
		vaultName: () => "My Notes",
		listMarkdownFiles: () => {
			bridge.reads += 1;
			return JSON.stringify(files);
		},
	};
	return bridge;
}

const ROOT = vaultRootFor("My Notes");

describe("Android vault handlers", () => {
	it("opens the picked folder as the only vault", () => {
		const handlers = createAndroidHandlers(fakeBridge());
		expect(handlers.load_vault_list()).toEqual({
			vaults: [{ label: "My Notes", path: ROOT }],
			active_vault: ROOT,
		});
		expect(handlers.check_vault_exists({ path: ROOT })).toBe(true);
		expect(handlers.is_git_repo()).toBe(false);
	});

	it("lists notes with titles, types and frontmatter metadata", () => {
		const entries = createAndroidHandlers(fakeBridge()).list_vault() as Array<
			Record<string, unknown>
		>;
		const byPath = new Map(entries.map((entry) => [entry.path, entry]));

		expect(byPath.get(`${ROOT}/welcome.md`)).toMatchObject({
			title: "Welcome",
			isA: null,
			modifiedAt: 10,
			createdAt: 5,
		});
		expect(byPath.get(`${ROOT}/projects/alpha.md`)).toMatchObject({
			title: "Alpha",
			isA: "Project",
			status: "Active",
		});
		expect(byPath.get(`${ROOT}/project.md`)).toMatchObject({
			isA: "Type",
			icon: "rocket",
			color: "blue",
			order: 2,
		});
	});

	it("serves note bodies and reads the folder only once", () => {
		const bridge = fakeBridge();
		const handlers = createAndroidHandlers(bridge);
		expect(handlers.get_note_content({ path: `${ROOT}/welcome.md` })).toContain(
			"# Welcome",
		);
		expect(handlers.get_note_content({ path: `${ROOT}/missing.md` })).toBe("");
		handlers.list_vault();
		expect(bridge.reads).toBe(1);
	});

	it("keeps edits in the session without touching the folder", () => {
		const handlers = createAndroidHandlers(fakeBridge());
		const path = `${ROOT}/welcome.md`;
		handlers.save_note_content({ path, content: "# Changed" });
		expect(handlers.get_note_content({ path })).toBe("# Changed");
		expect(handlers.validate_note_content({ path, content: "# Changed" })).toBe(
			true,
		);
	});

	it("searches titles and bodies", () => {
		const handlers = createAndroidHandlers(fakeBridge());
		const found = handlers.search_vault({ query: "ship", mode: "keyword" }) as {
			results: Array<{ title: string }>;
		};
		expect(found.results.map((result) => result.title)).toEqual(["Alpha"]);
		expect(
			(handlers.search_vault({ query: "" }) as { results: unknown[] }).results,
		).toEqual([]);
	});

	it("answers single-entry reloads and the folder tree", () => {
		const handlers = createAndroidHandlers(fakeBridge());
		expect(
			handlers.reload_vault_entry({ path: `${ROOT}/welcome.md` }),
		).toMatchObject({ title: "Welcome" });
		expect(handlers.list_vault_folders()).toEqual([
			{ name: "projects", path: "projects", children: [] },
		]);
	});
});

describe("buildFolderTree", () => {
	it("nests folders once each", () => {
		expect(
			buildFolderTree(["a/b/one.md", "a/b/two.md", "a/three.md", "top.md"]),
		).toEqual([
			{
				name: "a",
				path: "a",
				children: [{ name: "b", path: "a/b", children: [] }],
			},
		]);
	});
});

describe("vaultRootFor", () => {
	it("keeps separators out of the vault name", () => {
		expect(vaultRootFor("a/b")).toBe("/android-vault/a_b");
		expect(vaultRootFor("")).toBe("/android-vault/Vault");
	});

	it("re-reads the folder on reload, and only then", () => {
		const files = [...FILES];
		const bridge = fakeBridge(files);
		let requested = false;
		let reloads = 0;
		const handlers = createAndroidHandlers(bridge, {
			takeRequest: () => {
				const take = requested;
				requested = false;
				return take;
			},
			reloaded: () => {
				reloads += 1;
			},
		});
		handlers.list_vault();
		handlers.list_vault();
		expect(bridge.reads).toBe(1);
		files.push({ ...FILES[0], path: "synced.md", content: "# Synced\n" });
		const entries = handlers.reload_vault() as { path: string }[];
		expect(bridge.reads).toBe(2);
		expect(entries.map((entry) => entry.path)).toContain(`${ROOT}/synced.md`);
		// The web build's "Reload Vault" lists the vault: a pending refresh makes that a fresh read.
		requested = true;
		handlers.list_vault();
		handlers.list_vault();
		expect(bridge.reads).toBe(3);
		expect(reloads).toBe(2);
	});

	it("serves notes with their images pointed at the vault's files", () => {
		const bridge = {
			...fakeBridge([{ ...FILES[0], content: "![[cabin.png]]\n" }]),
			listOtherFiles: () => JSON.stringify(["attachments/cabin.png"]),
		};
		const handlers = createAndroidHandlers(bridge);
		expect(handlers.get_note_content({ path: `${ROOT}/welcome.md` })).toBe(
			"![](/vault/attachments/cabin.png)\n",
		);
	});
});
