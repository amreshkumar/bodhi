/** Links in a note: wikilinks and ordinary Markdown links. */
const LINK_SELECTOR = ".bn-editor :is(.wikilink[data-target], a[href])";
const LINK_PHASES = ["mousedown", "click"] as const;

type LinkPointerEvent = Pick<
	MouseEvent,
	"isTrusted" | "ctrlKey" | "metaKey" | "altKey" | "shiftKey" | "button"
> & {
	target: EventTarget | null;
};

function linkUnder(target: EventTarget | null): Element | null {
	if (!target || typeof (target as Element).closest !== "function") return null;
	return (target as Element).closest(LINK_SELECTOR);
}

/**
 * The shell follows a link on Ctrl/Cmd+click, since a plain click places the cursor for editing.
 * A phone has no modifier, and the viewer never edits, so a plain tap on a link should follow it.
 */
export function tapFollowsLink(event: LinkPointerEvent): Element | null {
	if (!event.isTrusted || event.button !== 0) return null;
	if (event.ctrlKey || event.metaKey || event.altKey || event.shiftKey)
		return null;
	return linkUnder(event.target);
}

function replayWithModifier(event: MouseEvent, link: Element): void {
	event.preventDefault();
	event.stopImmediatePropagation();
	const target = event.target instanceof Element ? event.target : link;
	target.dispatchEvent(
		new MouseEvent(event.type, {
			bubbles: true,
			cancelable: true,
			composed: true,
			clientX: event.clientX,
			clientY: event.clientY,
			button: 0,
			ctrlKey: true,
		}),
	);
}

export function followLinksOnTap(win: Window): void {
	for (const phase of LINK_PHASES) {
		win.addEventListener(
			phase,
			(event) => {
				const link = tapFollowsLink(event);
				if (link) replayWithModifier(event, link);
			},
			{ capture: true },
		);
	}
}
