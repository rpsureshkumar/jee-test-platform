#!/bin/sh
# Daily encrypted database backup. One file per day, encrypted to the public key only,
# so the server holds nothing that can read the dumps. Restart-safe: it checks for today's file.
set -eu

dir=/backups
retention="${RETENTION_DAYS:-14}"

backup_once() {
  today=$(date -u +%Y%m%d)
  target="$dir/${PGDATABASE}-$today.sql.age"
  [ -e "$target" ] && return 0
  umask 077
  pg_dump --no-owner | age -r "$AGE_PUBLIC_KEY" -o "$target.part"
  mv "$target.part" "$target"
  find "$dir" -name '*.sql.age' -mtime "+$retention" -delete
  echo "backup written: $target"
}

while true; do
  # From 02:00 UTC, once per day.
  if [ "$(date -u +%H)" -ge 2 ]; then
    backup_once || echo "backup failed" >&2
  fi
  sleep 600
done
