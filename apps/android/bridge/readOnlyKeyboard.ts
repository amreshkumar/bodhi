/** Editable surfaces of the shell: the rich editor (ProseMirror) and the raw editor (CodeMirror). */
const EDITABLE_SELECTOR =
	'.ProseMirror[contenteditable="true"], .cm-content[contenteditable="true"]';

/**
 * The viewer is read-only, so tapping into a note to read or select text should not raise the
 * on-screen keyboard. `inputmode="none"` keeps selection and links working without it.
 */
export function suppressKeyboard(root: ParentNode): number {
	let changed = 0;
	for (const element of root.querySelectorAll(EDITABLE_SELECTOR)) {
		if (element.getAttribute("inputmode") === "none") continue;
		element.setAttribute("inputmode", "none");
		changed += 1;
	}
	return changed;
}

export function keepKeyboardSuppressed(doc: Document): MutationObserver {
	const observer = new MutationObserver(() => suppressKeyboard(doc));
	observer.observe(doc.documentElement, {
		subtree: true,
		childList: true,
		attributes: true,
		attributeFilter: ["contenteditable", "inputmode"],
	});
	suppressKeyboard(doc);
	return observer;
}
