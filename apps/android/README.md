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

## Not there yet

Editing (changes stay in memory until the app closes), images and other attachments from the vault, Git and sync, and incremental reads for very large vaults.
