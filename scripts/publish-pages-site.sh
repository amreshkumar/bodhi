#!/usr/bin/env bash
# Publishes a site built by scripts/build-pages-site.sh to the gh-pages branch
# of Bodhi's public releases repo. The source repo is private, and Pages from
# a private repo needs a paid plan, so the updater feed, docs, download and
# release pages are served from the public repo's Pages instead.
#
# Env: BODHI_PUBLIC_REPO (owner/name), GH_TOKEN (a token that can push to it).
# PAGES_REMOTE_URL overrides the push target (tests use a local bare repo).
set -euo pipefail

usage() {
  echo "Usage: $0 <site-dir>" >&2
  exit 2
}

[[ $# -eq 1 ]] || usage
site_dir=${1%/}
[[ -f "$site_dir/index.html" ]] || { echo "Built site missing: $site_dir/index.html" >&2; exit 1; }

public_repo=${BODHI_PUBLIC_REPO:-}
[[ -n "$public_repo" ]] || { echo "BODHI_PUBLIC_REPO is required" >&2; exit 1; }

remote=${PAGES_REMOTE_URL:-}
if [[ -z "$remote" ]]; then
  [[ -n "${GH_TOKEN:-}" ]] || { echo "GH_TOKEN is required to push to $public_repo" >&2; exit 1; }
  gh auth setup-git
  remote="https://github.com/$public_repo.git"
fi

deploy_dir=$(mktemp -d)
trap 'rm -rf "$deploy_dir"' EXIT

if ! git clone --quiet --branch gh-pages --single-branch "$remote" "$deploy_dir" 2>/dev/null; then
  git init --quiet "$deploy_dir"
  git -C "$deploy_dir" checkout --quiet --orphan gh-pages
  git -C "$deploy_dir" remote add origin "$remote"
fi

find "$deploy_dir" -mindepth 1 -maxdepth 1 ! -name .git -exec rm -rf {} +
cp -R "$site_dir/." "$deploy_dir/"
touch "$deploy_dir/.nojekyll"

git -C "$deploy_dir" config user.name "Bodhi release bot"
git -C "$deploy_dir" config user.email "41898282+github-actions[bot]@users.noreply.github.com"
git -C "$deploy_dir" add --all
if git -C "$deploy_dir" diff --cached --quiet; then
  echo "Pages output is unchanged."
  exit 0
fi
git -C "$deploy_dir" commit --quiet -m "Publish site from ${GITHUB_SHA:-local}"
git -C "$deploy_dir" push --quiet origin gh-pages
echo "Published $site_dir to $public_repo gh-pages"
