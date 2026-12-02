#!/usr/bin/env bash
# =============================================================================
# carry-report-subtrees.sh - Copies the published report subtrees into the site
# build before the site replaces gh-pages
# Usage: .github/scripts/docs/carry-report-subtrees.sh <published> <site-dir> <outcome>
#   <published>  checkout of the gh-pages branch (docs-site.yml: gh-pages)
#   <site-dir>   the site build output that is about to be published
#   <outcome>    outcome of the step that checked out gh-pages
#
# Produces: <site-dir>/backend and <site-dir>/frontend copied from <published>.
#
# WHY: the site publish replaces the whole branch, and the site build produces
# no reports; they come from the CI runs. Exactly two directories are carried:
# everything else on gh-pages is either rebuilt by the site or produced by
# nothing any more, and the second kind is what the full replace removes
# (invariants I1, I3 and I5 in docs-site.yml).
#
# Outcomes: <outcome> other than success -> gh-pages does not exist yet (first
# publish), nothing to carry, exit 0 with a ::notice::; both subtrees present
# -> copied, exit 0; a subtree missing -> FAILURE MODE: exit 1 with ::error::,
# because publishing would delete reports this job cannot rebuild.
# =============================================================================
set -euo pipefail

usage="Usage: carry-report-subtrees.sh <published> <site-dir> <outcome>"
published="${1:?$usage}"
site_dir="${2:?$usage}"
outcome="${3:?$usage}"

if [ "$outcome" != "success" ]; then
  echo "::notice::gh-pages does not exist yet — first publish, nothing to carry over."
  exit 0
fi

missing=0
for subtree in backend frontend; do
  if [ -d "$published/$subtree" ]; then
    cp -r "$published/$subtree" "$site_dir/"
    echo "carried over: $subtree ($(find "$site_dir/$subtree" -type f | wc -l) files)"
  else
    echo "::error::$published/$subtree is missing. Publishing now would delete the"
    echo "::error::published $subtree reports, and this job cannot rebuild them."
    missing=1
  fi
done
[ "$missing" -eq 0 ]
