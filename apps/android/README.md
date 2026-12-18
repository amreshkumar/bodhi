# Tolaria for Android (viewer)

A minimal Android app that opens a vault folder and shows its notes with the shared Tolaria shell, the same React/BlockNote renderer as desktop and web. Read-only: it never writes to the folder. See [ADR 0340](../../docs/adr/0340-android-viewer-hosts-the-web-shell-in-a-webview.md).

## Build the APK

Needs JDK 17+, the Android SDK (`ANDROID_HOME`, platform 36) and the repo's `pnpm install`.

```bash
pnpm android:apk
# -> apps/android/app/build/outputs/apk/debug/app-debug.apk
```

That runs two steps you can also run alone:

| Command | What it does |
|---|---|
| `pnpm android:assets` | Builds the web shell and copies it, the vault bridge and the demo vault into `app/src/main/assets/` (generated, not committed). `--skip-web-build` reuses `apps/web/dist`. |
| `cd apps/android && ./gradlew assembleDebug` | Packs the APK, signed with the debug key. |
| `pnpm test:android` | Unit tests for the vault bridge. |

## How it fits together

| Piece | Role |
|---|---|
| `MainActivity` | Picks the vault: a folder through the system picker (read permission only), or the bundled demo vault. Remembers the choice. |
| `ViewerActivity` | A WebView serving the shell from the APK at `https://appassets.androidplatform.net/`. |
| `VaultBridge` (`window.TolariaAndroid`) | Lists every `.md` file in the vault, with its text, for the page. |
| `bridge/` (TypeScript) | Loaded before the shell: indexes those files with `@tolaria/vault-index` and answers the shell's vault commands (`list_vault`, `get_note_content`, `search_vault`, ...) in place of the demo data. |
| `VaultFiles` (`/vault/<path>`) | Serves the vault's other files to the page. `bridge/noteImages.ts` points a note's image links there: paths from the note's folder or the vault root, and `![[picture.png]]` embeds found by file name. |
| `SingleFileVaultSource` | "Open with" (Markdown or plain text) and "Share" (Markdown) from other apps: the file opens as a vault of one note, shown at once. Not remembered as the vault. |

## Refresh

The viewer reads the folder at launch, again when you come back to the app after 5 seconds or more, and when you pull the note list down. Both run the shell's own "Reload Vault" command (`bridge/pullToRefresh.ts`); its desktop toast is hidden, the pull spinner is the feedback.

## Phone styling

The shell already has a phone layout (list, note, drawer). The viewer adds a thin layer on top, loosely after Material 3, without touching `src/`:

- `bridge/android.css`: 64dp app bars with 48dp icon buttons, one-row list header, 16px reading text, and hides desktop-only chrome (status bar, banners, AI button, create and Git actions). Its rules sit in the cascade layer `android-viewer`, declared before Tailwind's, and every declaration is `!important`: for important rules the earliest layer wins, and that is the only way to beat Tailwind's `!` utilities from outside the shell. Biome flags each `!important`; that is the deliberate tradeoff.
- Edge to edge: the native side reports the status and navigation bar heights (`systemInsets()`), and the page pads itself with `--android-inset-top/bottom`, so the bars take the color of the pane under them.
- Always follows the system light or dark theme, also when it flips while the viewer is open: Android tells the page (`isDarkTheme()`, `__tolariaAndroidTheme`) and `systemTheme.ts` answers the shell's colour-scheme query from that, since WebView builds differ in whether they follow the app's night mode.
- The note list shows no selection: no hover or keyboard highlight (Android leaves an emulated mouse where the last tap was), and not the desktop's raised card for the open note, which on a one-pane phone screen lingered on a note you had left, across restarts too.
- Back follows the screens (`androidBack.ts`): it closes an open menu, dialog or the properties panel, then goes from a note or the drawer to the list, and from the list leaves the app. It never walks the WebView history, which holds an entry for every note opened, the one restored at launch included.
- `readOnlyKeyboard.ts` keeps the keyboard closed when you tap a note; `linkTaps.ts` makes a plain tap follow a link (the shell otherwise needs Ctrl/Cmd+click).

## Not there yet

Editing (changes stay in memory until the app closes), opening non-image attachments (PDFs and the like), Git and sync, and incremental reads for very large vaults (every refresh reads the whole folder again).
