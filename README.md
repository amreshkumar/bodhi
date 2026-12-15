# Bodhi

Bodhi is a desktop app for managing **Markdown knowledge bases**: plain Markdown files with YAML frontmatter, stored in a git repository you own, and readable by any AI agent or editor.

It runs on macOS, Windows and Linux, and is built with Tauri, React, TypeScript and Rust.

## Principles

- **Files-first.** Notes are plain Markdown files. Your data belongs to you, not to the app.
- **Git-first.** Every vault is a git repository, with full history and any remote you like.
- **Offline-first.** No accounts and no cloud dependency.
- **Keyboard-first.** The editor and command palette are built for people who prefer the keyboard.
- **AI-friendly.** A vault of files works well with coding agents; Bodhi sets up Claude Code, Codex and others for you.

## Mobile (iPhone, iPad and Android)

The mobile app lives in `apps/mobile` (Expo and React Native). It has a native WYSIWYG Markdown editor, real git with auto-commit on save, and vaults shared with the desktop app. It isn't published yet. Bodhi still needs its own app store IDs, Expo project and signing before builds can ship.

## Local setup

### Prerequisites

- Node.js 20+
- pnpm 8+
- Rust stable
- macOS or Linux for development

#### Linux system dependencies

Tauri 2 on Linux requires WebKit2GTK 4.1 and GTK 3:

- Arch / Manjaro:
  ```bash
  sudo pacman -S --needed webkit2gtk-4.1 base-devel curl wget file openssl \
    appmenu-gtk-module libappindicator-gtk3 librsvg
  ```
- Debian / Ubuntu (22.04+):
  ```bash
  sudo apt install libwebkit2gtk-4.1-dev build-essential curl wget file \
    libxdo-dev libssl-dev libayatana-appindicator3-dev librsvg2-dev \
    libsoup-3.0-dev patchelf
  ```
- Fedora 38+:
  ```bash
  sudo dnf install webkit2gtk4.1-devel openssl-devel curl wget file \
    libappindicator-gtk3-devel librsvg2-devel
  ```

The bundled MCP server still spawns the system `node` binary at runtime on Linux, so install Node from your distro package manager if you want the external AI tooling flow.

### Quick start

```bash
pnpm install
pnpm dev
```

Open `http://localhost:5173` for the browser-based mock mode, or run the native desktop app with:

```bash
pnpm tauri dev
```

## Tech Docs

- 📐 [ARCHITECTURE.md](docs/ARCHITECTURE.md) — System design, tech stack, data flow
- 🧩 [ABSTRACTIONS.md](docs/ABSTRACTIONS.md) — Core abstractions and models
- 🚀 [GETTING-STARTED.md](docs/GETTING-STARTED.md) — How to navigate the codebase
- 📚 [ADRs](docs/adr) — Architecture Decision Records

## Releases

Bodhi doesn't publish builds yet. [docs/RELEASING-BODHI.md](docs/RELEASING-BODHI.md) explains what's needed to turn releases on.

## Credits

Bodhi is based on [Tolaria](https://github.com/refactoringhq/tolaria) by Luca Rossi and contributors, used under the AGPL-3.0. It is an independent project and is not affiliated with or endorsed by Tolaria.

## License

Bodhi is licensed under AGPL-3.0-or-later, the same license as the code it is based on. See [LICENSE](LICENSE).
