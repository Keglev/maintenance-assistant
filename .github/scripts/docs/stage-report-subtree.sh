#!/usr/bin/env bash
# =============================================================================
# stage-report-subtree.sh - Assembles one tier's report subtree for publishing
# Usage: .github/scripts/docs/stage-report-subtree.sh <tier>
#   <tier>  backend | frontend
#
# Reads (relative to the repository root, as docs-reports.yml leaves them):
#   target/reports/<tier>-coverage    the coverage artifact of the CI run
#   target/docs/backend/api-docs      backend: the Redocly page rendered by
#                                     build-openapi-docs.sh
#   target/reports/frontend-api-docs  frontend: the Compodoc tree from the artifact
# Produces: target/publish/<tier>/coverage and target/publish/<tier>/api-docs.
#
# WHY: one subtree assembled whole, so one publish with destination_dir can
# replace it (invariant I2 in docs-reports.yml). Runs after the normalisation and
# the back-to-docs injection, because it copies the trees exactly as they stand.
#
# FAILURE MODE: exit 1 on an unknown tier or when a source tree is missing (cp
# fails under set -e); the publish never runs with a half-staged subtree.
# =============================================================================
set -euo pipefail

tier="${1:?Usage: stage-report-subtree.sh <backend|frontend>}"
case "$tier" in
  backend) api_docs=target/docs/backend/api-docs ;;
  frontend) api_docs=target/reports/frontend-api-docs ;;
  *) echo "::error::unknown tier '$tier' (backend | frontend)"; exit 1 ;;
esac

mkdir -p "target/publish/$tier"
cp -r "target/reports/$tier-coverage" "target/publish/$tier/coverage"
cp -r "$api_docs" "target/publish/$tier/api-docs"
echo "staged $tier: $(find "target/publish/$tier" -type f | wc -l) files"
find "target/publish/$tier" -maxdepth 1 -mindepth 1 -type d | sort
