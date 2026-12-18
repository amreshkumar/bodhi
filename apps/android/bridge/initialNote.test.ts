import { describe, expect, it } from "vitest";
import { findNoteRow } from "./initialNote";

describe("findNoteRow", () => {
	it("matches the row whose path is exactly the note's", () => {
		const rows = [
			"/android-vault/x/a.md",
			"/android-vault/x/a.md.bak",
			"/android-vault/x/b.md",
		].map((notePath) => ({ dataset: { notePath } }) as unknown as HTMLElement);
		const root = { querySelectorAll: () => rows } as unknown as ParentNode;
		expect(findNoteRow(root, "/android-vault/x/b.md")).toBe(rows[2]);
		expect(findNoteRow(root, "/android-vault/x/c.md")).toBeNull();
	});
});
