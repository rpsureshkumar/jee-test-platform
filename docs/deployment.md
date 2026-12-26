# Deployment

## Environments
| Environment | Runs on | Deployed | URL |
|---|---|---|---|
| qa | one small Linux VM with Docker Engine and the Compose plugin | automatically on every merge to `main` | `https://qa.<client-domain>` |
| production | a separate VM of the same kind | after a reviewer approves the `production` environment | `https://<client-domain>` |

No domain name or address is stored in the repository. Each GitHub environment holds its own values.

On each server, `/opt/app` holds the compose file, the Caddyfile and a `.env` written by the pipeline. Caddy
terminates TLS (certificates from Let's Encrypt, HTTP redirected to HTTPS, HSTS sent) and forwards to the frontend
container, which serves the app and forwards `/api` to the backend. PostgreSQL is not published to the network.

## Pipelines
- `ci.yml` runs on every pull request and on pushes to `main`: `mvn verify` for the backend; install, lint, test
  and build for the frontend; a build of both Docker images; a secret scan and a dependency audit. A failing step
  fails the check. Make the `CI` jobs required in the branch protection rules for `main`.
- `deploy.yml` runs on a push to `main` (qa, then production after approval) and can be started by hand with the
  `environment` and `release` inputs. It builds the backend and frontend images once per commit, tags them with the
  commit SHA and pushes them to GHCR. Production reuses the images built for qa. Each deploy copies the files in
  `infra/` to the server, pulls the images, starts them with `--wait` (health checks) and runs
  `scripts/smoke-test.sh`, which needs `GET /api/health` to report `UP` and the frontend page to load. If the smoke
  test fails, the server returns to the previous release and the run fails. Deploys to one environment never overlap.
- Database migrations run with Flyway when the single backend instance starts.

## Variables and secrets (set per GitHub environment, `qa` and `production`)
| Name | Kind | Purpose |
|---|---|---|
| `DEPLOY_HOST` | variable | server address |
| `DEPLOY_USER` | variable | SSH user, a member of the `docker` group |
| `APP_DOMAIN` | variable | public domain name for the environment |
| `ACME_EMAIL` | variable | contact address for the certificate |
| `BACKUP_AGE_PUBLIC_KEY` | variable | `age` public key backups are encrypted to |
| `DEPLOY_SSH_KEY` | secret | private key of the deploy user |
| `DEPLOY_KNOWN_HOSTS` | secret | the server's host key line, from `ssh-keyscan -t ed25519 <host>`, checked on a trusted network |
| `POSTGRES_PASSWORD` | secret | database password |

Images are pulled with the run's own `GITHUB_TOKEN`; no registry secret is stored.

## One-time set-up by a person
1. Create two VMs (qa, production) with Docker Engine and the Compose plugin. Allow ports 22, 80 and 443 only.
   Create a deploy user in the `docker` group with the public deploy key in `authorized_keys`, and `/opt/app` owned by it.
2. Buy the domain. Point `qa.<client-domain>` and `<client-domain>` (A records) at the VMs. Caddy needs the DNS
   records in place to get certificates.
3. In the repository settings, create the `qa` and `production` environments and add the variables and secrets above.
   On `production`, add required reviewers: this is the manual approval. Restrict both to the `main` branch.
4. Generate a backup key with `age-keygen`. Put the public key in `BACKUP_AGE_PUBLIC_KEY` and keep the private key
   in the team's password manager, never on a server.
5. Make the CI jobs required checks on `main`.

## Backups
The `backup` service runs `pg_dump` once a day (after 02:00 UTC), encrypts it with `age` and keeps 14 days in the
`backups` volume, in `/var/lib/docker/volumes/app_backups/_data`. A failed backup marks the container unhealthy
(`docker compose ps`); the log says why. CI runs `scripts/test-backup.sh`, which checks that a dump is written and
decrypts. Restore:
```
age -d -i backup.key jee-YYYYMMDD.sql.age | docker compose -f /opt/app/docker-compose.yml exec -T db psql -U jee jee
```
Restore into a scratch database first and check it. The files sit on the same VM as the database; copy them off the
server (for example with a scheduled `rsync` or a cloud snapshot of the volume) before relying on them for disaster recovery.

## Release and rollback
- Merge to `main`: qa deploys; approve the `production` job in the run to release.
- Roll back by hand: re-run the **Deploy** run of the last good commit from the Actions page; it deploys that
  commit's SHA again. The images for it still exist in GHCR, so only the pull and restart happen.
  Database migrations are not reversed; write migrations so the previous release still works with them.
- On the server: `/opt/app/remote-deploy.sh rollback` returns to the previous release.

## Local run
`cp .env.example .env`, then `docker compose up --build` and open http://localhost:8080.
