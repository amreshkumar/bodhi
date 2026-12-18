const COLOR_SCHEME_QUERY = /prefers-color-scheme\s*:\s*(dark|light)/;

type Listener = (event: { matches: boolean; media: string }) => void;

/**
 * A `matchMedia` result for a colour-scheme query whose answer comes from Android, not from the
 * WebView: some WebView builds never follow the app's night mode, and none follow it while the
 * viewer stays open through a theme change.
 */
export class NativeColorSchemeQuery {
	readonly media: string;
	onchange: Listener | null = null;
	private readonly wantsDark: boolean;
	private readonly listeners = new Set<Listener>();

	constructor(
		media: string,
		private readonly isDark: () => boolean,
	) {
		this.media = media;
		this.wantsDark = COLOR_SCHEME_QUERY.exec(media)?.[1] === "dark";
	}

	get matches(): boolean {
		return this.isDark() === this.wantsDark;
	}

	addEventListener(_type: string, listener: Listener): void {
		this.listeners.add(listener);
	}

	removeEventListener(_type: string, listener: Listener): void {
		this.listeners.delete(listener);
	}

	addListener(listener: Listener): void {
		this.listeners.add(listener);
	}

	removeListener(listener: Listener): void {
		this.listeners.delete(listener);
	}

	notify(): void {
		const event = { matches: this.matches, media: this.media };
		for (const listener of [...this.listeners]) listener(event);
		this.onchange?.(event);
	}
}

export function isColorSchemeQuery(media: string): boolean {
	return COLOR_SCHEME_QUERY.test(media);
}

type ThemeWindow = Pick<Window, "matchMedia"> & {
	__tolariaAndroidTheme?: (dark: boolean) => void;
};

/** Answers colour-scheme queries from `isDarkTheme()` and re-notifies when Android says it changed. */
export function followNativeTheme(
	win: ThemeWindow,
	initiallyDark: boolean,
): void {
	let dark = initiallyDark;
	const queries: NativeColorSchemeQuery[] = [];
	const nativeMatchMedia = win.matchMedia.bind(win);
	win.matchMedia = (media: string) => {
		if (!isColorSchemeQuery(media)) return nativeMatchMedia(media);
		const query = new NativeColorSchemeQuery(media, () => dark);
		queries.push(query);
		return query as unknown as MediaQueryList;
	};
	win.__tolariaAndroidTheme = (next) => {
		if (next === dark) return;
		dark = next;
		for (const query of queries) query.notify();
	};
}
