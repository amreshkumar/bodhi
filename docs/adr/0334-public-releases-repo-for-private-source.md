---
type: ADR
id: "0334"
title: "Releases, downloads and the Pages site live in a public releases repo"
status: active
date: 2026-12-15
Platform: desktop
---

## Context

Bodhi's source repo (`amreshkumar/bodhi`) is private. The desktop updater fetches `stable/latest.json` and `alpha/latest.json` without credentials and then downloads the signed bundles those manifests name. Release assets on a private repo need sign-in, and GitHub Pages on a private repo needs a paid plan, so neither the feed nor the downloads can be served from the source repo.

## Decision

**Publish releases, their downloads and the Pages site to a separate public repo, `bodhi-releases`.** The release workflows create the GitHub release in that repo with a fine-grained token (`BODHI_RELEASES_TOKEN`, Contents read/write on that repo only). Every Pages publisher builds the site with `scripts/build-pages-site.sh` as before, then pushes it to the public repo's `gh-pages` branch with `scripts/publish-pages-site.sh`. The updater reads `https://<owner>.github.io/bodhi-releases/{alpha,stable}/latest.json`.

Release tags stay in the source repo, because `release-version.mjs` and the release notes compute versions and changes from git history. The repo variable `BODHI_PUBLIC_REPO` can rename the public repo; the app's endpoint must change with it.

## Alternatives considered

- **Paid plan with Pages on the private repo**: Serves the feed, but release assets would still need sign-in, so downloads and updates would break anyway.
- **Object storage (Cloudflare R2, S3)**: Full control and no GitHub coupling, but adds another account, credentials and upload tooling for a single maintainer.
- **Public releases repo (chosen)**: Free, keeps GitHub Releases and Pages, and needs one extra token. The tradeoff is a second repo whose history is only published output.

## Consequences

- Turning releases on needs the public repo (with a first commit for tags to point at) and the `BODHI_RELEASES_TOKEN` secret; see `docs/RELEASING-BODHI.md`.
- `scripts/verify-pages-site.test.sh` fails if any publisher deploys the source repo's own Pages instead of publishing to the public repo.
- The Pages site is a project site under `/bodhi-releases/`, so the docs build under that base path. The landing still assumes the domain root and must be fixed when it is rewritten for Bodhi.
