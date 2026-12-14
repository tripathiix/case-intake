#!/usr/bin/env bash
# Starts the backend (serving the committed out/ and documents/) and the review UI. No API key needed.
#   ./start.sh      then open http://localhost:5173
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

echo "Building backend..."
(cd "$ROOT/backend" && ./mvnw -q -DskipTests package)

echo "Starting backend on http://localhost:${BACKEND_PORT:-8787} ..."
(cd "$ROOT/backend" && java -jar target/case-intake-0.0.1-SNAPSHOT.jar) &
BACKEND=$!
trap 'kill $BACKEND 2>/dev/null || true' EXIT INT TERM

cd "$ROOT/ui"
[ -d node_modules ] || npm ci
echo "Starting UI on http://localhost:5173 ..."
npm run dev
