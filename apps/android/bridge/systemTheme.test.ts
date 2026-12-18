import { describe, expect, it, vi } from "vitest";
import { followNativeTheme } from "./systemTheme";

function fakeWindow() {
	const nativeResult = { matches: false, media: "(min-width: 1px)" };
	return {
		matchMedia: vi.fn(() => nativeResult as unknown as MediaQueryList),
	} as Parameters<typeof followNativeTheme>[0];
}

describe("followNativeTheme", () => {
	it("answers the dark-scheme query from Android", () => {
		const win = fakeWindow();
		followNativeTheme(win, true);
		expect(win.matchMedia("(prefers-color-scheme: dark)").matches).toBe(true);
		expect(win.matchMedia("(prefers-color-scheme: light)").matches).toBe(false);
	});

	it("leaves other queries to the WebView", () => {
		const win = fakeWindow();
		followNativeTheme(win, true);
		expect(win.matchMedia("(min-width: 1px)").media).toBe("(min-width: 1px)");
	});

	it("tells listeners when the system theme flips", () => {
		const win = fakeWindow();
		followNativeTheme(win, false);
		const query = win.matchMedia("(prefers-color-scheme: dark)");
		const listener = vi.fn();
		query.addEventListener("change", listener);
		win.__tolariaAndroidTheme?.(true);
		expect(query.matches).toBe(true);
		expect(listener).toHaveBeenCalledWith(
			expect.objectContaining({ matches: true }),
		);
		win.__tolariaAndroidTheme?.(true);
		expect(listener).toHaveBeenCalledTimes(1);
	});
});
