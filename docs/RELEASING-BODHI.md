# Releasing Bodhi

Bodhi's release and Pages workflows (`release.yml`, `release-stable.yml`,
`deploy-docs.yml`, `deploy-stable-pages.yml`) stay off until the repository
variable `BODHI_RELEASES` is `true`. Turn it on only after the steps below,
or every push to `main` will start a release that fails.

This repository is private, so nothing users download can live here: release
assets on a private repo need sign-in, and Pages on a private repo needs a
paid plan. Releases, their downloads and the Pages site (docs, release notes,
updater feed) are published to a separate public repo,
`<owner>/bodhi-releases`. Release tags stay in this repo, because version
numbers and release notes are computed from them. Each release also carries
`bodhi-<tag>-source.tar.gz`, a `git archive` of the released commit, so
everyone who gets a binary can get its matching source (AGPL).

## Before turning releases on

1. **Updater signing key.** Run `pnpm tauri signer generate -w ~/.tauri/bodhi.key`
   on your own machine. Put the public key in `plugins.updater.pubkey` in
   `src-tauri/tauri.conf.json` (it still holds the upstream project's key), and add
   the private key and its password as the secrets `TAURI_SIGNING_PRIVATE_KEY`
   and `TAURI_KEY_PASSWORD`.
2. **Telemetry.** The build checks for `VITE_SENTRY_DSN`, `SENTRY_DSN`,
   `VITE_POSTHOG_KEY` and `VITE_POSTHOG_HOST` and fails without them. Either
   add your own Sentry and PostHog projects, or change that check before
   releasing.
3. **macOS signing.** The macOS jobs import `APPLE_CERTIFICATE` and notarize
   with `APPLE_ID`, `APPLE_PASSWORD`, `APPLE_TEAM_ID` and
   `APPLE_SIGNING_IDENTITY`. Without an Apple Developer account those jobs fail.
   Windows Authenticode signing is optional.
4. **Public releases repo.** Create a public repo named `bodhi-releases`
   with a README, so it has a first commit for release tags to point at.
   To use another name, set the repository variable `BODHI_PUBLIC_REPO` to
   `owner/name` and change `RELEASES_BASE_URL` in
   `src-tauri/src/app_updater.rs` and the updater endpoint in
   `src-tauri/tauri.conf.json` to match.
5. **Release token.** Create a fine-grained personal access token with
   access to that repo only and **Contents: read and write**. Add it here as
   the secret `BODHI_RELEASES_TOKEN`. The workflows use it to create releases,
   upload downloads and push the site to the public repo's `gh-pages` branch.
   Only those steps get this token; builds and manifest downloads use the
   workflow's own `GITHUB_TOKEN`, which can read the public repo.
6. **Pages.** After the first publish creates `gh-pages`, set the public
   repo's Pages to deploy from the `gh-pages` branch. The site is served at
   `https://<owner>.github.io/bodhi-releases/`, which is where the app's
   updater looks for `stable/latest.json` and `alpha/latest.json`. The docs
   are built under that base path automatically.
7. **Landing page.** The Pages landing in `site/landing/` is still the
   upstream project's marketing page, and it assumes it is served at the
   domain root. Replace it before publishing.

Then set the variable: Settings → Secrets and variables → Actions →
Variables → `BODHI_RELEASES` = `true`.
