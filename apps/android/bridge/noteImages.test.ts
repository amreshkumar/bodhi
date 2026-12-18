import { describe, expect, it } from "vitest";
import {
	indexVaultFiles,
	joinVaultPath,
	rewriteNoteImages,
} from "./noteImages";

const files = indexVaultFiles([
	"attachments/cabin photo.png",
	"Projects/trip/map.jpg",
	"Projects/notes.pdf",
]);

describe("rewriteNoteImages", () => {
	it("points vault-root attachment links at the served vault files", () => {
		expect(
			rewriteNoteImages(
				"![Cabin](attachments/cabin%20photo.png)",
				"Inbox.md",
				files,
			),
		).toBe("![Cabin](/vault/attachments/cabin%20photo.png)");
	});

	it("resolves links from the note's folder and keeps the title", () => {
		expect(
			rewriteNoteImages('![](trip/map.jpg "Route")', "Projects/Plan.md", files),
		).toBe('![](/vault/Projects/trip/map.jpg "Route")');
		expect(
			rewriteNoteImages(
				"![](../Projects/trip/map.jpg)",
				"Daily/today.md",
				files,
			),
		).toBe("![](/vault/Projects/trip/map.jpg)");
	});

	it("turns image wikilink embeds into images, found by name", () => {
		expect(rewriteNoteImages("![[map.jpg|The route]]", "Inbox.md", files)).toBe(
			"![The route](/vault/Projects/trip/map.jpg)",
		);
	});

	it("leaves web images, unknown files, note embeds and code blocks alone", () => {
		const note = [
			"![](https://example.com/a.png)",
			"![](missing.png)",
			"![[Other note]]",
			"```",
			"![](attachments/cabin%20photo.png)",
			"```",
		].join("\n");
		expect(rewriteNoteImages(note, "Inbox.md", files)).toBe(note);
	});
});

describe("joinVaultPath", () => {
	it("refuses paths that climb out of the vault", () => {
		expect(joinVaultPath("", "../secret.png")).toBeNull();
		expect(joinVaultPath("a", "./b/../c.png")).toBe("a/c.png");
	});
});
