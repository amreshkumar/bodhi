---
type: ADR
id: "0340"
title: "Android viewer hosts the web shell in a WebView"
status: active
date: 2026-12-17
---

## Context

Tolaria has a desktop app (Tauri), a web build of the same React/BlockNote shell, and an Expo mobile app with its own editor. A minimal Android app was wanted that opens a local vault and shows its Markdown notes with the existing renderer, not a new one.

## Decision

- `apps/android/` is a plain Android project (Java, no Kotlin, no React Native) whose only screen besides a vault picker is a WebView.
- The WebView loads the unchanged web build (`apps/web/dist`), packed into the APK as assets and served by `WebViewAssetLoader` from `https://appassets.androidplatform.net/`.
- The vault reaches the shell through the browser path the web build already has: the shell resolves commands from `window.__mockHandlers`. A small script (`apps/android/bridge/`), loaded before the shell, lays vault handlers over the demo ones. It reads files through a `@JavascriptInterface` and indexes them with `@tolaria/vault-index`, the indexer the server uses.
- Folders are opened through the Storage Access Framework with read permission only. The viewer never writes to the vault: saves stay in memory for the session.

## Alternatives considered

- **Tauri's Android target.** Rejected for a viewer: it needs the NDK and the Rust vault crate (git, watchers, MCP) built for Android, far beyond viewing notes.
- **The Expo app's Android build.** Rejected here: it uses its own TenTap editor, not the desktop renderer.
- **A new Android `VaultBackend`.** Deferred: the command seam needs no change to `src/` and keeps the viewer additive.

## Consequences

The Android viewer renders notes exactly as the web build does and follows it with no extra work. It is read-only, has no Git, sync or images from the vault yet, and reads the whole vault into memory on open, which suits small and medium vaults. Desktop-only prompts (local AI agents, Git setup) are switched off by the bridge.
