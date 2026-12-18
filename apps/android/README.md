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

## Phone styling

The shell already has a phone layout (list, note, drawer). The viewer adds a thin layer on top, loosely after Material 3, without touching `src/`:

- `bridge/android.css`: 64dp app bars with 48dp icon buttons, one-row list header, 16px reading text, and hides desktop-only chrome (status bar, banners, AI button, create and Git actions). Its rules sit in the cascade layer `android-viewer`, declared before Tailwind's, and every declaration is `!important`: for important rules the earliest layer wins, and that is the only way to beat Tailwind's `!` utilities from outside the shell. Biome flags each `!important`; that is the deliberate tradeoff.
- Edge to edge: the native side reports the status and navigation bar heights (`systemInsets()`), and the page pads itself with `--android-inset-top/bottom`, so the bars take the color of the pane under them.
- Always follows the system light or dark theme, also when it flips while the viewer is open: Android tells the page (`isDarkTheme()`, `__tolariaAndroidTheme`) and `systemTheme.ts` answers the shell's colour-scheme query from that, since WebView builds differ in whether they follow the app's night mode.
- Note rows show no hover or keyboard highlight: Android leaves an emulated mouse where the last tap was, which made a second row look selected.
- `readOnlyKeyboard.ts` keeps the keyboard closed when you tap a note; `linkTaps.ts` makes a plain tap follow a link (the shell otherwise needs Ctrl/Cmd+click).

## Not there yet

Editing (changes stay in memory until the app closes), images and other attachments from the vault, Git and sync, and incremental reads for very large vaults.
