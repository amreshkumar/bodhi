/**
 * Refresh on Android: the note list follows the folder when you come back to the app and when
 * you pull the list down, through the shell's own "Reload Vault" command.
 */

const APP_COMMAND_EVENT = "laputa:dispatch-command";
const RELOAD_COMMAND = "vault-reload";
/** How far, in CSS pixels, the indicator travels before a release refreshes. */
export const PULL_THRESHOLD = 64;
const PULL_MAX = 112;
const RELOAD_TIMEOUT_MS = 10_000;
const LIST_SELECTOR = 'html[data-phone-pane="list"] .app__note-list';
/** The shell's desktop confirmation (useMainAppCommandHandlers.ts), fixed English text. */
const RELOAD_TOAST_PREFIX = "Vault reloaded (";
const QUIET_TOAST_MS = 3_000;

/** Finger travel to indicator travel: it follows at half speed and stops at a limit. */
export function pullDistance(startY: number, currentY: number): number {
	return Math.min(Math.max(0, (currentY - startY) * 0.5), PULL_MAX);
}

type RefreshWindow = Window & { __tolariaAndroidRefresh?: () => Promise<void> };

export function isReloadToast(node: Node): node is HTMLElement {
	return (
		node.nodeType === 1 &&
		(node.textContent ?? "").startsWith(RELOAD_TOAST_PREFIX)
	);
}

/**
 * The shell confirms a reload with a toast. Coming back to the app should refresh silently, and
 * a pull already shows its spinner, so the toast is hidden for a moment after each refresh.
 */
function quietReloadToast(doc: Document): void {
	const observer = new MutationObserver((mutations) => {
		for (const mutation of mutations) {
			for (const node of mutation.addedNodes) {
				if (isReloadToast(node)) node.style.display = "none";
			}
		}
	});
	observer.observe(doc.body, { childList: true, subtree: true });
	doc.defaultView?.setTimeout(() => observer.disconnect(), QUIET_TOAST_MS);
}

/** Runs the shell's reload and settles once the vault was read again (or after a timeout). */
export function createVaultRefresher(win: Window) {
	let waiting: (() => void) | null = null;
	let requested = false;
	return {
		/** The vault handlers ask this before answering from what they read last. */
		takeRequest(): boolean {
			const take = requested;
			requested = false;
			return take;
		},
		/** Call from the reload handler once the folder was re-read. */
		reloaded() {
			waiting?.();
			waiting = null;
		},
		refresh(): Promise<void> {
			requested = true;
			if (win.document.body) quietReloadToast(win.document);
			const done = new Promise<void>((resolve) => {
				const timer = win.setTimeout(resolve, RELOAD_TIMEOUT_MS);
				waiting = () => {
					win.clearTimeout(timer);
					resolve();
				};
			});
			win.dispatchEvent(
				new CustomEvent(APP_COMMAND_EVENT, { detail: RELOAD_COMMAND }),
			);
			return done;
		},
	};
}

function scrolledToTop(target: EventTarget | null, list: Element): boolean {
	for (
		let node = target instanceof Element ? target : null;
		node && node !== list.parentElement;
		node = node.parentElement
	) {
		if (node.scrollTop > 0) return false;
	}
	return true;
}

function createIndicator(doc: Document): HTMLElement {
	const indicator = doc.createElement("div");
	indicator.className = "android-pull-indicator";
	indicator.setAttribute("aria-hidden", "true");
	indicator.appendChild(doc.createElement("div")).className =
		"android-pull-spinner";
	doc.body.appendChild(indicator);
	return indicator;
}

function showPull(indicator: HTMLElement, distance: number): void {
	indicator.style.transform = `translate(-50%, ${distance}px) rotate(${distance * 4}deg)`;
	indicator.style.opacity = String(Math.min(1, distance / PULL_THRESHOLD));
	indicator.dataset.state = distance >= PULL_THRESHOLD ? "armed" : "pulling";
}

function hide(indicator: HTMLElement): void {
	indicator.style.transform = "";
	indicator.style.opacity = "0";
	delete indicator.dataset.state;
}

/** Pull the note list down from its top to reload the vault. */
export function installPullToRefresh(
	doc: Document,
	refresh: () => Promise<void>,
): void {
	let indicator: HTMLElement | null = null;
	let startY: number | null = null;
	let distance = 0;
	let busy = false;

	doc.addEventListener(
		"touchstart",
		(event) => {
			const list = (event.target as Element | null)?.closest?.(LIST_SELECTOR);
			const armed = !busy && event.touches.length === 1 && list;
			startY =
				armed && scrolledToTop(event.target, list)
					? event.touches[0].clientY
					: null;
			distance = 0;
		},
		{ passive: true },
	);
	doc.addEventListener(
		"touchmove",
		(event) => {
			if (startY === null) return;
			indicator ??= createIndicator(doc);
			distance = pullDistance(startY, event.touches[0].clientY);
			showPull(indicator, distance);
		},
		{ passive: true },
	);
	doc.addEventListener("touchend", () => {
		if (startY === null || !indicator) return;
		startY = null;
		if (distance < PULL_THRESHOLD) return hide(indicator);
		const shown = indicator;
		busy = true;
		shown.dataset.state = "refreshing";
		refresh().finally(() => {
			busy = false;
			hide(shown);
		});
	});
	doc.addEventListener("touchcancel", () => {
		startY = null;
		if (indicator) hide(indicator);
	});
}

/** Android calls this when the app comes back to the foreground after a while. */
export function exposeRefresh(
	win: RefreshWindow,
	refresh: () => Promise<void>,
): void {
	win.__tolariaAndroidRefresh = refresh;
}
