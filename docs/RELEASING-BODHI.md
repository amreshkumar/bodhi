# Releasing Bodhi

Bodhi's release and Pages workflows (`release.yml`, `release-stable.yml`,
`deploy-docs.yml`, `deploy-stable-pages.yml`) stay off until the repository
variable `BODHI_RELEASES` is `true`. Turn it on only after the steps below,
or every push to `main` will start a release that fails.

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
4. **Pages.** In the repository settings, set Pages to deploy from GitHub
   Actions. The site is served at `https://<owner>.github.io/bodhi/`, which is
   where the app's updater looks for `stable/latest.json` and
   `alpha/latest.json`.
5. **Landing page.** The Pages landing in `site/landing/` is still the
   upstream project's marketing page. Replace it before publishing, and build
   the docs with `VITEPRESS_BASE=/bodhi/`, since a project Pages site is
   served under `/bodhi/`.

Then set the variable: Settings → Secrets and variables → Actions →
Variables → `BODHI_RELEASES` = `true`.
