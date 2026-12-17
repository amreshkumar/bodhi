import { describe, expect, it } from "vitest";
import { suppressKeyboard } from "./readOnlyKeyboard";
import { applySystemInsets, parseSystemInsets } from "./systemInsets";

class FakeElement {
	private readonly attributes = new Map<string, string>();

	getAttribute(name: string): string | null {
		return this.attributes.get(name) ?? null;
	}

	setAttribute(name: string, value: string): void {
		this.attributes.set(name, value);
	}
}

function fakeRoot(elements: FakeElement[]) {
	const selectors: string[] = [];
	return {
		selectors,
		querySelectorAll(selector: string) {
			selectors.push(selector);
			return elements;
		},
	} as unknown as ParentNode & { selectors: string[] };
}

describe("parseSystemInsets", () => {
	it("reads the bar sizes Android reports", () => {
		expect(parseSystemInsets('{"top":24.5,"bottom":48}')).toEqual({
			top: 24.5,
			bottom: 48,
		});
	});

	it("treats missing, malformed or negative values as no inset", () => {
		expect(parseSystemInsets(undefined)).toEqual({ top: 0, bottom: 0 });
		expect(parseSystemInsets("not json")).toEqual({ top: 0, bottom: 0 });
		expect(parseSystemInsets('{"top":-3,"bottom":"48"}')).toEqual({
			top: 0,
			bottom: 0,
		});
	});
});

describe("applySystemInsets", () => {
	it("sets the variables android.css pads the shell with", () => {
		const set = new Map<string, string>();
		const root = {
			style: {
				setProperty: (name: string, value: string) => set.set(name, value),
			},
		};
		applySystemInsets(root as unknown as HTMLElement, { top: 24, bottom: 0 });
		expect(Object.fromEntries(set)).toEqual({
			"--android-inset-top": "24px",
			"--android-inset-bottom": "0px",
		});
	});
});

describe("suppressKeyboard", () => {
	it("marks editable surfaces so tapping them raises no keyboard", () => {
		const editors = [new FakeElement(), new FakeElement()];
		const root = fakeRoot(editors);
		expect(suppressKeyboard(root)).toBe(2);
		expect(editors.map((editor) => editor.getAttribute("inputmode"))).toEqual([
			"none",
			"none",
		]);
		expect(root.selectors[0]).toContain('.ProseMirror[contenteditable="true"]');
	});

	it("leaves already-marked surfaces alone, so its observer settles", () => {
		const editor = new FakeElement();
		editor.setAttribute("inputmode", "none");
		expect(suppressKeyboard(fakeRoot([editor]))).toBe(0);
	});
});
