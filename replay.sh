#!/usr/bin/env bash
# Rebuilds out/ from fixtures/, documents/ and the catalog. No API key, no network.
#
#   ./replay.sh                       # committed catalog
#   ./replay.sh path/to/catalog.json  # another catalog: recorded values are re-checked against it;
#                                     # a value that fails, or a field the recordings do not cover,
#                                     # comes out "unknown" with a note saying why.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CATALOG="$(cd "$(dirname "${1:-$ROOT/catalog/field_catalog.json}")" && pwd)/$(basename "${1:-$ROOT/catalog/field_catalog.json}")"

cd "$ROOT/backend"
./mvnw -q -DskipTests package
java -jar target/case-intake-0.0.1-SNAPSHOT.jar \
  --mode=replay \
  --caseintake.catalog="$CATALOG" \
  --caseintake.documents="$ROOT/documents" \
  --caseintake.fixtures="$ROOT/fixtures" \
  --caseintake.out="$ROOT/out"
echo "out/ rebuilt from fixtures/ with catalog $CATALOG"
