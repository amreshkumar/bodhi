import { describe, expect, it } from "vitest";
import { isReloadToast, PULL_THRESHOLD, pullDistance } from "./pullToRefresh";

describe("pullDistance", () => {
	it("follows the finger at half speed, only downwards, up to a limit", () => {
		expect(pullDistance(100, 80)).toBe(0);
		expect(pullDistance(100, 100 + PULL_THRESHOLD * 2)).toBe(PULL_THRESHOLD);
		expect(pullDistance(0, 1000)).toBe(112);
	});
});

describe("isReloadToast", () => {
	it("recognises only the shell's reload confirmation", () => {
		const element = (text: string) =>
			({ nodeType: 1, textContent: text }) as unknown as Node;
		expect(isReloadToast(element("Vault reloaded (4 entries)"))).toBe(true);
		expect(isReloadToast(element("Could not save view"))).toBe(false);
		expect(
			isReloadToast({
				nodeType: 3,
				textContent: "Vault reloaded (1 entry)",
			} as unknown as Node),
		).toBe(false);
	});
});
