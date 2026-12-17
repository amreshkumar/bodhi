import { describe, expect, it } from "vitest";
import { tapFollowsLink } from "./linkTaps";

const link = { tag: "link" } as unknown as Element;

function tap(overrides: Partial<Parameters<typeof tapFollowsLink>[0]> = {}) {
	const target = {
		closest: (selector: string) =>
			selector.includes(".wikilink") ? link : null,
	};
	return {
		isTrusted: true,
		button: 0,
		ctrlKey: false,
		metaKey: false,
		altKey: false,
		shiftKey: false,
		target: target as unknown as EventTarget,
		...overrides,
	};
}

describe("tapFollowsLink", () => {
	it("follows a plain tap on a link in a note", () => {
		expect(tapFollowsLink(tap())).toBe(link);
	});

	it("leaves modified clicks to the shell", () => {
		expect(tapFollowsLink(tap({ ctrlKey: true }))).toBeNull();
		expect(tapFollowsLink(tap({ shiftKey: true }))).toBeNull();
	});

	it("ignores its own replayed events and other buttons", () => {
		expect(tapFollowsLink(tap({ isTrusted: false }))).toBeNull();
		expect(tapFollowsLink(tap({ button: 2 }))).toBeNull();
	});

	it("ignores taps outside links", () => {
		expect(
			tapFollowsLink(
				tap({ target: { closest: () => null } as unknown as EventTarget }),
			),
		).toBeNull();
		expect(tapFollowsLink(tap({ target: null }))).toBeNull();
	});
});
