#!/usr/bin/env bash
# =============================================================================
# report-relevant.sh - Decides whether a CI run on main brings new tier reports
# Usage: .github/scripts/docs/report-relevant.sh <workflow> <sha>
#   <workflow>  the CI workflow that triggered docs-reports.yml: backend-ci | frontend-ci
#   <sha>       the commit that CI run built (workflow_run.head_sha)
#
# Produces: name=backend|frontend and relevant=true|false in $GITHUB_OUTPUT.
# docs-reports.yml publishes the tier's coverage and API reference only on true.
#
# WHY: a CI run on main also follows a change that leaves the reports as they
# were (a version bump, a dependency update, the Dockerfile), and the frontend
# coverage counts differ from run to run, so every such run republished. The
# reports are built from the tier's source and tests, so they are new only when
# backend/src or frontend/src changed since the commit gh-pages records in
# <name>/published-commit.txt. Comparing with that marker, not with the parent
# commit, means a source change whose own CI run failed is still published by
# the next green run.
#
# Outcomes: no marker, or a marker naming a commit this checkout does not
# have -> relevant=true (publish, as before this gate); no change under the
# tier's src since the marker -> relevant=false, green, ::notice::; otherwise
# relevant=true. Needs the full history of main (fetch-depth: 0).
#
# FAILURE MODE: exits non-zero on an unknown workflow name; the job fails and
# nothing is published, which the docs run shows red.
# =============================================================================
set -euo pipefail

usage="Usage: report-relevant.sh <workflow> <sha>"
workflow="${1:?$usage}"
sha="${2:?$usage}"

case "$workflow" in
  backend-ci)  name=backend ;;
  frontend-ci) name=frontend ;;
  *) echo "::error::unexpected workflow: $workflow" >&2; exit 1 ;;
esac
src="$name/src"

published=""
if git fetch -q origin +gh-pages:refs/remotes/origin/gh-pages 2>/dev/null; then
  published=$(git show "origin/gh-pages:$name/published-commit.txt" 2>/dev/null | tr -d '[:space:]') || published=""
fi

relevant=true
if [ -z "$published" ]; then
  echo "no $name marker on gh-pages: publishing"
elif ! git cat-file -e "$published^{commit}" 2>/dev/null; then
  echo "marker $published is not in this checkout: publishing"
elif git diff --quiet "$published" "$sha" -- "$src"; then
  relevant=false
  echo "::notice::$src is unchanged since the published $published: reports not rebuilt"
else
  echo "$src changed since $published: $(git diff --name-only "$published" "$sha" -- "$src" | wc -l) files"
fi

echo "name=$name" >> "$GITHUB_OUTPUT"
echo "relevant=$relevant" >> "$GITHUB_OUTPUT"
