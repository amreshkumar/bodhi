# AGENTS.md — Bodhi

Bodhi is a desktop app for managing Markdown knowledge bases (Tauri + React + Rust), maintained by Amresh. It started as a fork of another project; that project's process (Linear queue, CodeScene/Codacy gates, owner approvals, direct-to-main pushes) does not apply here.

## 1. Development Process

### Branches and pull requests

- Work on a branch and open a pull request against `main`. Don't push to `main` directly.
- Keep each PR to one purpose, and say in its description what was tested and what wasn't.
- Commit messages: `feat:`, `fix:`, `refactor:`, `test:`, `docs:`, `ci:`.
- Never skip hooks with `--no-verify` unless Amresh says so for that push.

### Before you start

- Check `docs/adr/` before structural choices, and `docs/ARCHITECTURE.md` and `docs/ABSTRACTIONS.md` for structure.
- For UI work, study the existing components and design tokens first and reuse them.
- For product and UI work, follow the shared skills in `.agents/skills/`: research comparables when the design is undecided, attach visual evidence, and review the work against the request. Claude Code finds the same skills through `.claude/skills/` links.
- Read `REVIEW.md` before opening a PR and check the diff against its triggers.

### TDD (mandatory)

Red → Green → Refactor → Commit. One cycle per commit. For bugs: write failing regression test first, then fix. Exception: pure CSS/layout changes.

**Test quality (Kent Beck's Desiderata):** Isolated · Deterministic · Fast · Behavioral · Structure-insensitive · Specific · Predictive. Fix flaky tests first. Prefer E2E over unit tests for user flows.

### Localization (mandatory for UI copy)

All user-facing UI labels/copy must live in `src/lib/locales/en.json` and be translated into every target listed in `lara.yaml`. When adding or changing interface copy:

```bash
pnpm l10n:translate
```

Use `pnpm l10n:translate:force` only when intentionally regenerating existing translations. Commit `src/lib/locales/*.json`, `lara.yaml`/`lara.lock` changes if produced, and verify placeholders/product names stayed intact.

### Check suite (runs on every push)
```bash
pnpm lint && npx tsc --noEmit && pnpm test && pnpm test:coverage  # frontend ≥71%
cargo test && cargo llvm-cov --manifest-path src-tauri/Cargo.toml --no-clean --fail-under-lines 85
```

Coverage is a release gate, not a vanity metric:
- Frontend coverage must stay ≥71%.
- Rust line coverage must stay ≥85%.
- For bug fixes, add a regression test when practical.
- For new behavior, add targeted coverage close to the changed code; do not rely only on broad E2E coverage.

CodeScene runs in CI and in the pre-push hook only when `CODESCENE_PAT` and `CODESCENE_PROJECT_ID` are set; Bodhi doesn't have a CodeScene project yet. Codacy's `pnpm codacy:gate` still runs in CI.

### Proof in the pull request

Every PR shows evidence for what it claims:

- UI change: before/after screenshots, or a short clip for interactions.
- Editor or serialization change: before/after `.md` round-trip files plus the regression test.
- Bug fix: the regression test failing before the fix and passing after.
- CI or infra change: a link to the green run.

**Risky areas** also need a review of the diff by a fresh-context agent (a new session with no shared history) before merge, and you fix what it finds. Risky areas are note save/serialization, sync/Git, the updater, and release/CI workflows.

### Keeping main green

- Merge only when every CI job on the PR is green, with none pending.
- **Broken code never stays on main.** If something merged turns out wrong (broken build, failing tests, a check showing the code wrong) and you can't fix it in one follow-up PR, `git revert` it first, then fix. Releases ship everything on main.
- **Can't reproduce it? Ship the fix anyway.** If a state or flow can't be recreated in your setup, still ship your best fix with a regression test once everything you can run is green, and list exactly what you couldn't verify under "Not tested" in the PR. A reported bug is never "no change needed" just because it didn't reproduce.

### Code health

Leave every file you touch healthier than you found it (Boy Scout rule): smaller functions, less nesting, no new duplication. Don't add `// eslint-disable`, `#[allow(...)]`, `as any` or similar bypasses without Amresh's approval. When CodeScene or Codacy is available, a touched file's score must not drop and new code must add zero findings.

### Product analytics

Meaningful new features emit a PostHog event so you can see whether people find and use them. Skip it when there is no meaningful user action or the event would be noise, and say why in the PR. Use clear, stable event names, never send personal data or note content, and include only safe metadata. Name the events in the PR description.

### UI verification

User-visible work is checked in the running app (`pnpm tauri dev`, or a Linux build under Xvfb with a throwaway copy of `demo-vault-v2/`). Write a Playwright test in `tests/smoke/` when a change touches vault open, note create/save/delete, search, wikilink navigation, git, or conflict resolution. Put screenshots in the PR for UI changes.

### Incidents

Every incident or revert adds a regression test. If it's a pattern, also add one line to this file.

- Desktop color tokens feed the mobile app (ADR 0213): after editing `src/index.css` or `src/styles/*.css`, regenerate `apps/mobile/src/ui/theme/desktopThemes.generated.json` (`node apps/mobile/scripts/generate-desktop-themes.ts`) and run `pnpm mobile:test`, or mobile-ota-quality turns main red.
- Web Playwright in WebKit (also the iPhone/iPad projects): the offline service worker can stall every later load of a page (a cancelled worker-served body; a navigation just as the new worker takes over, sharing.spec.ts). A spec that is not about offline read and hits such a stall blocks the worker (`serviceWorkers: "block"`, as sync-pill, sharing and remote-note-editing do) instead of retrying.

### Mobile (`apps/mobile`)

The general coding, localization, analytics and testing rules apply. Read the mobile sections of `docs/ARCHITECTURE.md` and `docs/ABSTRACTIONS.md`; ADRs 0247, 0263 and 0272 cover OTA delivery and channel selection.

- Reuse `apps/mobile/src/components/ui` native primitives and `apps/mobile/src/ui` wrappers, not desktop DOM controls. Keep phone/tablet behavior on the shared controller/repository boundary.
- Run `pnpm mobile:lint`, `pnpm mobile:typecheck` and `pnpm mobile:test` as well as the normal check suite.
- Verify native behavior separately on iPhone, iPad and Android; a browser check is not native acceptance.
- QA only in disposable vaults and simulators. Native, configuration or dependency changes that alter the runtime need a new signed binary, not an OTA update.

### ADRs & docs

ADRs live in `docs/adr/`. Create one in the same commit as the code. Preserve existing ADRs by creating a new one that supersedes them; editing an existing ADR needs Amresh to ask for it. Use `/create-adr`. **When:** new dependency, storage strategy, platform target, core abstraction, cross-cutting pattern. **Not for:** bug fixes, styling, refactors.

After any Tauri command, new component/hook, data model change, or new integration: update `docs/ARCHITECTURE.md`, `docs/ABSTRACTIONS.md`, and/or `docs/GETTING-STARTED.md` in the same commit.

---

### Releases

Releases and the Pages site are off until the repo variable `BODHI_RELEASES` is `true`. See `docs/RELEASING-BODHI.md` for the secrets they need.

This repo is private. Releases, downloads and the Pages site are published to the public repo `bodhi-releases` (repo variable `BODHI_PUBLIC_REPO` overrides the name) with the `BODHI_RELEASES_TOKEN` secret; release tags stay here. Never point the updater or download links back at this repo.

Every workflow or job that publishes GitHub Pages (`deploy-docs.yml`, `release.yml`, `deploy-stable-pages.yml`) must build the site with `bash scripts/build-pages-site.sh <dir> [alpha-tag]`. That shared script puts the landing at `/` with the docs, release pages and updater manifests (`latest.json`, `latest-canary.json`, `alpha/`, `stable/`), then verifies them. Publish the result only with `bash scripts/publish-pages-site.sh <dir>`, which pushes it to the public repo's `gh-pages` branch. Never call `assemble-pages-site.sh` directly, hand-roll a Pages artifact or deploy this repo's own Pages; `scripts/verify-pages-site.test.sh` enforces this.

## 2. Product Rules

### Demo vault hygiene (`demo-vault/`, `demo-vault-v2/`)

Default to `demo-vault-v2/` for testing.

- Treat `demo-vault/` and `demo-vault-v2/` as disposable QA fixtures unless the task explicitly changes demo content.
- If you create untracked notes, attachments, or other temporary files there for testing, delete them before the task is complete.
- If you modify tracked demo-vault files only to test or QA behavior, revert those edits before the final commit.
- Before declaring a task done, make sure `git status --short -- demo-vault demo-vault-v2` is empty unless demo fixture changes are part of the task.
- If a fresh run starts and the only local dirt is inside `demo-vault/` or `demo-vault-v2/`, clean those paths first and continue. That case is recoverable QA residue, not a blocker.

Never open, create or modify a real user vault while testing.

### UI components — mandatory rules

Use shadcn/ui components for user-facing interactive elements instead of raw HTML form elements (`<input>`, `<select>`, `<button>`, native `<input type="date">`, etc.). If no suitable shadcn or existing app component exists, ask Amresh before introducing a raw control.

| Need | Use |
|---|---|
| Text input | `Input` from shadcn/ui |
| Dropdown/select | `Select` from shadcn/ui |
| Date picker | `Calendar` + `Popover` from shadcn/ui (NOT native `<input type="date">`) |
| Button | `Button` from shadcn/ui |
| Autocomplete/combobox | Reuse existing combobox components from the app (check `src/components/`) |
| Wikilink picker | Reuse the wikilink autocomplete component already used in the editor and Properties panel |
| Emoji picker | Reuse the emoji picker component already used for note/type icons |
| Color picker | Reuse the color swatch picker used for type customization |
| Toggle/switch | `Switch` or `ToggleGroup` from shadcn/ui |
| Dialog/modal | `Dialog` from shadcn/ui |

**Component search trigger:** when the requested interaction does not map to a component in the table above, search `src/components/` by the interaction name and ARIA role before building a component. **Visual language:** new UI must follow Bodhi's existing components and design tokens; a deliberate exception needs Amresh's approval.

---

## 3. Reference

### Release notes

Release notes live in `release-notes/<tag>.md` and are published to GitHub Releases and the Pages site.

- Start every note with this frontmatter, so the notes stay organized when the repo is opened as a vault:
  ```markdown
  ---
  type: Note
  _organized: true
  ---
  ```
- Then write for end users, not developers, under `## New Features`, `## Improvements` and `## Stability and Fixes`, with **bold** feature names.
- The Pages build (`scripts/build-pages-site.sh`) strips the frontmatter; never show it in user-facing places.

### macOS / Tauri gotchas

- `Option+N` → special chars on macOS. Use `e.code` or `Cmd+N`
- Tauri menu accelerators: `MenuItemBuilder::new(label).accelerator("CmdOrCtrl+1")`
- `app.set_menu()` replaces the ENTIRE menu bar — include all submenus
- `mock-tauri.ts` silently swallows Tauri calls — not a substitute for native testing

### Diagrams

Prefer Mermaid (`flowchart`, `sequenceDiagram`, `classDiagram`, `stateDiagram-v2`). ASCII only for spatial wireframe layouts.
