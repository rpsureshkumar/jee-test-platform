#!/bin/sh
# Daily encrypted database backup. One file per day, encrypted to the public key only,
# so the server holds nothing that can read the dumps. Restart-safe: it checks for today's file.
set -eu -o pipefail

dir=/backups
retention="${RETENTION_DAYS:-14}"
# The start hour and poll interval can be changed so a test can run a backup at any time of day.
start_hour="${BACKUP_START_HOUR:-2}"
poll="${BACKUP_POLL_SECONDS:-600}"

backup_once() {
  today=$(date -u +%Y%m%d)
  target="$dir/${PGDATABASE}-$today.sql.age"
  [ -e "$target" ] && return 0
  umask 077
  rm -f "$target.part"
  # set -e does not apply inside the caller's "if", so each step returns its failure itself.
  pg_dump --no-owner | age -r "$AGE_PUBLIC_KEY" -o "$target.part" || return 1
  mv "$target.part" "$target" || return 1
  find "$dir" -name '*.sql.age' -mtime "+$retention" -delete
  echo "backup written: $target"
}

while true; do
  if [ "$(date -u +%H)" -ge "$start_hour" ]; then
    # A failure leaves a marker that the container healthcheck reports as unhealthy.
    if backup_once; then
      rm -f /tmp/backup.failed
    else
      touch /tmp/backup.failed
      echo "backup failed" >&2
    fi
  fi
  sleep "$poll"
done
