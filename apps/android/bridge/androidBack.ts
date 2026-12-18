/**
 * Android's back gesture follows the phone screens, not the browser history. The shell records a
 * history entry for every note it opens (useWebRouting.ts), including the one it restores at
 * launch, so walking that history went back through earlier notes instead of to the list.
 */

export type BackAction =
	| "close-overlay"
	| "close-panel"
	| "note-to-list"
	| "drawer-to-list"
	| "leave-app";

const OVERLAY_SELECTOR = [
	'[role="dialog"]',
	'[role="alertdialog"]',
	'[role="menu"]',
	"[data-radix-popper-content-wrapper]",
].join(",");
/** The properties panel's close button, the first in its header (its label is localised). */
const PANEL_CLOSE =
	'.app__editor aside:has([data-testid="properties-panel-icon"]) > .border-b button';
const NOTE_BACK = '[data-testid="phone-back-to-notes"]';
const DRAWER_BACK = '[data-testid="phone-back-to-list"]';

type BackDocument = Pick<Document, "querySelector" | "documentElement">;

export function backAction(doc: BackDocument): BackAction {
	if (doc.querySelector(OVERLAY_SELECTOR)) return "close-overlay";
	const pane = doc.documentElement.dataset.phonePane;
	if (pane === "note" && doc.querySelector(PANEL_CLOSE)) return "close-panel";
	if (pane === "note" && doc.querySelector(NOTE_BACK)) return "note-to-list";
	if (pane === "navigation" && doc.querySelector(DRAWER_BACK))
		return "drawer-to-list";
	return "leave-app";
}

function press(doc: Document, selector: string): void {
	doc.querySelector<HTMLElement>(selector)?.click();
}

function pressEscape(doc: Document): void {
	const target = doc.activeElement ?? doc.body;
	target.dispatchEvent(
		new KeyboardEvent("keydown", {
			key: "Escape",
			code: "Escape",
			bubbles: true,
		}),
	);
}

/** Runs one step back; false means the list is showing and the app should close. */
export function goBack(doc: Document): boolean {
	const action = backAction(doc);
	if (action === "close-overlay") pressEscape(doc);
	if (action === "close-panel") press(doc, PANEL_CLOSE);
	if (action === "note-to-list") press(doc, NOTE_BACK);
	if (action === "drawer-to-list") press(doc, DRAWER_BACK);
	return action !== "leave-app";
}

type BackWindow = Window & { __tolariaAndroidBack?: () => boolean };

/** Android's back callback asks this before closing the viewer. */
export function exposeBack(win: BackWindow): void {
	win.__tolariaAndroidBack = () => goBack(win.document);
}
