/** Status bar (top) and navigation bar (bottom) heights, in CSS pixels. */
export interface SystemInsets {
	top: number;
	bottom: number;
}

const NO_INSETS: SystemInsets = { top: 0, bottom: 0 };

function insetValue(value: unknown): number {
	return typeof value === "number" && Number.isFinite(value) && value > 0
		? value
		: 0;
}

/** Reads what Android reports; anything malformed counts as no inset. */
export function parseSystemInsets(
	raw: string | null | undefined,
): SystemInsets {
	if (!raw) return NO_INSETS;
	try {
		const parsed = JSON.parse(raw) as Partial<
			Record<keyof SystemInsets, unknown>
		>;
		return { top: insetValue(parsed.top), bottom: insetValue(parsed.bottom) };
	} catch {
		return NO_INSETS;
	}
}

/** android.css pads the shell by these variables. */
export function applySystemInsets(
	root: HTMLElement,
	insets: SystemInsets,
): void {
	root.style.setProperty("--android-inset-top", `${insets.top}px`);
	root.style.setProperty("--android-inset-bottom", `${insets.bottom}px`);
}
