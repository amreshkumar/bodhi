const POLL_MS = 150;
const GIVE_UP_MS = 15_000;

/** The list row of a note, matched on its exact path. */
export function findNoteRow(
	root: ParentNode,
	path: string,
): HTMLElement | null {
	for (const row of root.querySelectorAll<HTMLElement>("[data-note-path]")) {
		if (row.dataset.notePath === path) return row;
	}
	return null;
}

/**
 * A file another app opened in the viewer is the only note: open it as soon as the list shows
 * it, instead of leaving a one-row list to tap.
 */
export function openNoteWhenListed(win: Window, path: string): void {
	const startedAt = Date.now();
	const tryOpen = () => {
		const row = findNoteRow(win.document, path);
		if (row) return row.click();
		if (Date.now() - startedAt < GIVE_UP_MS) win.setTimeout(tryOpen, POLL_MS);
	};
	tryOpen();
}
