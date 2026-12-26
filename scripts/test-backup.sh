#!/usr/bin/env bash
# Builds the backup image, runs it against a throwaway PostgreSQL and checks that an
# encrypted dump appears, decrypts and contains the data. Needs docker.
set -euo pipefail
cd "$(dirname "$0")/.."

name="backup-test-$$"
work=$(mktemp -d)
cleanup() {
  docker rm -f "$name-db" "$name-bk" >/dev/null 2>&1 || true
  docker network rm "$name" >/dev/null 2>&1 || true
  docker volume rm "$name-vol" >/dev/null 2>&1 || true
  rm -rf "$work"
}
trap cleanup EXIT

docker build -q -t backup-test infra/backup >/dev/null
docker run --rm --entrypoint age-keygen backup-test > "$work/key.txt" 2>/dev/null
pub=$(grep -o 'age1[a-z0-9]*' "$work/key.txt" | head -1)

docker network create "$name" >/dev/null
docker run -d --name "$name-db" --network "$name" -e POSTGRES_PASSWORD=t -e POSTGRES_DB=jee postgres:16-alpine >/dev/null
# Over TCP, because the image's first-start server listens on the socket only and then restarts.
for _ in $(seq 1 60); do
  docker exec "$name-db" psql -h 127.0.0.1 -U postgres -d jee -c 'select 1' >/dev/null 2>&1 && break
  sleep 1
done
docker exec "$name-db" psql -U postgres -d jee -c "create table marker(v text); insert into marker values ('backup-ok');" >/dev/null

docker volume create "$name-vol" >/dev/null
docker run -d --name "$name-bk" --network "$name" -v "$name-vol:/backups" \
  -e PGHOST="$name-db" -e PGDATABASE=jee -e PGUSER=postgres -e PGPASSWORD=t \
  -e AGE_PUBLIC_KEY="$pub" -e BACKUP_START_HOUR=0 -e BACKUP_POLL_SECONDS=1 backup-test >/dev/null

file=""
for _ in $(seq 1 60); do
  file=$(docker exec "$name-bk" sh -c 'ls /backups/*.sql.age 2>/dev/null' || true)
  [ -n "$file" ] && break
  sleep 1
done
if [ -z "$file" ]; then
  echo "no backup file was written" >&2
  docker logs "$name-bk" >&2
  exit 1
fi

docker exec "$name-bk" cat "$file" > "$work/dump.age"
# As the calling user: the image runs as postgres, which cannot read the private temp directory.
docker run --rm --user "$(id -u):$(id -g)" --entrypoint age -v "$work:/w" backup-test -d -i /w/key.txt /w/dump.age | grep -q 'backup-ok'
echo "backup test passed"
