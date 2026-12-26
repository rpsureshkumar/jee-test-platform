#!/usr/bin/env bash
# Smoke test after a deploy: the backend is healthy and the frontend serves its first page.
# Usage: scripts/smoke-test.sh https://qa.example.com
set -euo pipefail
base="${1:?base URL}"
base="${base%/}"

for attempt in $(seq 1 30); do
  if curl -fsS "$base/api/health" | grep -q '"status":"UP"'; then
    break
  fi
  if [ "$attempt" -eq 30 ]; then
    echo "Backend did not become healthy at $base/api/health" >&2
    exit 1
  fi
  sleep 10
done

curl -fsS "$base/" | grep -qi '<div id="root"' || { echo "Frontend did not serve its page at $base/" >&2; exit 1; }
echo "Smoke test passed for $base"
