#!/usr/bin/env bash
# Checks scripts/publish-pages-site.sh against a local bare repo.
set -euo pipefail

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
failures=0
pass() { echo "ok - $1"; }
fail() { echo "not ok - $1" >&2; failures=$((failures + 1)); }

remote="$work/public.git"
git init --quiet --bare "$remote"
site="$work/site"
mkdir -p "$site/stable"
echo '<title>Bodhi</title>' > "$site/index.html"
echo '{"version":"1"}' > "$site/stable/latest.json"

publish() {
  BODHI_PUBLIC_REPO=owner/bodhi-releases PAGES_REMOTE_URL="$remote" bash scripts/publish-pages-site.sh "$1"
}

publish "$site" >/dev/null
if [[ "$(git --git-dir="$remote" show gh-pages:stable/latest.json)" == '{"version":"1"}' ]] \
  && git --git-dir="$remote" cat-file -e gh-pages:.nojekyll; then
  pass "first publish creates gh-pages with the site and .nojekyll"
else
  fail "first publish creates gh-pages with the site and .nojekyll"
fi

echo '{"version":"2"}' > "$site/stable/latest.json"
publish "$site" >/dev/null
if [[ "$(git --git-dir="$remote" show gh-pages:stable/latest.json)" == '{"version":"2"}' ]] \
  && [[ "$(git --git-dir="$remote" rev-list --count gh-pages)" == 2 ]]; then
  pass "later publishes add a commit with the new manifest"
else
  fail "later publishes add a commit with the new manifest"
fi

mkdir -p "$site/old" && echo gone > "$site/old/file.txt"
publish "$site" >/dev/null
rm -rf "$site/old"
publish "$site" >/dev/null
if git --git-dir="$remote" cat-file -e gh-pages:old/file.txt 2>/dev/null; then
  fail "files removed from the site are removed from gh-pages"
else
  pass "files removed from the site are removed from gh-pages"
fi

if [[ "$(publish "$site")" == "Pages output is unchanged." ]]; then
  pass "an unchanged site pushes nothing"
else
  fail "an unchanged site pushes nothing"
fi

if BODHI_PUBLIC_REPO='' PAGES_REMOTE_URL="$remote" bash scripts/publish-pages-site.sh "$site" 2>/dev/null; then
  fail "refuses to publish without BODHI_PUBLIC_REPO"
else
  pass "refuses to publish without BODHI_PUBLIC_REPO"
fi

if (( failures > 0 )); then
  echo "$failures publish check(s) failed" >&2
  exit 1
fi
echo "All publish checks passed"
