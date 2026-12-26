#!/usr/bin/env bash
# Runs on the deploy server in /opt/app. Usage: remote-deploy.sh deploy <image-tag> | rollback
set -euo pipefail
cd /opt/app

compose() { docker compose --env-file .env --env-file .release -f docker-compose.yml "$@"; }

rollback() {
  if [ ! -s .previous ]; then
    echo "No previous release to roll back to" >&2
    return 1
  fi
  echo "IMAGE_TAG=$(cat .previous)" > .release
  compose pull frontend backend
  compose up -d --wait
}

case "${1:?deploy or rollback}" in
  deploy)
    tag="${2:?image tag}"
    if [ -f .release ]; then
      grep '^IMAGE_TAG=' .release | cut -d= -f2 > .previous || true
    fi
    echo "IMAGE_TAG=$tag" > .release
    # A failed pull or start returns to the previous release here, so the caller
    # only needs to roll back after the smoke test.
    if ! { compose pull frontend backend && compose build backup && compose up -d --remove-orphans --wait; }; then
      echo "Release $tag did not start, rolling back" >&2
      rollback || true
      exit 1
    fi
    ;;
  rollback)
    rollback
    ;;
esac
