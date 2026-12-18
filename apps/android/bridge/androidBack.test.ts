import { describe, expect, it } from "vitest";
import { backAction } from "./androidBack";

function fakeDocument(pane: string, present: string[]) {
	return {
		documentElement: { dataset: { phonePane: pane } },
		querySelector: (selector: string) =>
			present.some((part) => selector.includes(part)) ? {} : null,
	} as unknown as Pick<Document, "querySelector" | "documentElement">;
}

describe("backAction", () => {
	it("closes an open menu or dialog first", () => {
		expect(backAction(fakeDocument("note", ['role="dialog"']))).toBe(
			"close-overlay",
		);
	});

	it("closes the properties panel before leaving the note", () => {
		expect(
			backAction(
				fakeDocument("note", ["properties-panel-icon", "phone-back-to-notes"]),
			),
		).toBe("close-panel");
	});

	it("goes from a note, or from the drawer, to the list", () => {
		expect(backAction(fakeDocument("note", ["phone-back-to-notes"]))).toBe(
			"note-to-list",
		);
		expect(backAction(fakeDocument("navigation", ["phone-back-to-list"]))).toBe(
			"drawer-to-list",
		);
	});

	it("leaves the app from the list, never stepping through earlier notes", () => {
		expect(backAction(fakeDocument("list", ["phone-back-to-notes"]))).toBe(
			"leave-app",
		);
		expect(backAction(fakeDocument("note", []))).toBe("leave-app");
	});
});
