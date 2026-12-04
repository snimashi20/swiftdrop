# SwiftDrop on AWS (single EC2 instance)

The low-cost production setup: one `t4g.small` in **ap-south-1 (Mumbai)** running the whole
stack with Docker Compose, behind Caddy for automatic HTTPS on **swiftdropto.homes**.

```
Browser ──HTTPS──▶ EC2 t4g.small (2 GB RAM + 2 GB swap, Elastic IP)
                   Caddy :443 ──▶ frontend nginx ──▶ core-api / notification-service / ai-assistant
                   Postgres 16, RabbitMQ, Mailpit (internal only, no published ports)
Images ───────────▶ ECR swiftdrop/<service> (arm64, built by deploy.sh)
```

## Monthly cost (on-demand, ap-south-1)

| Item | USD / month |
|---|---|
| EC2 t4g.small ($0.0112/h) | ~8.20 |
| Public IPv4 / Elastic IP ($0.005/h) | ~3.65 |
| EBS gp3 20 GB | ~1.80 |
| ECR storage (< 1 GB, last 5 images per repo) | < 0.10 |
| Data transfer (first 100 GB/month free) | 0 |
| **Total** | **~13.75** |

Stopping the instance between demos leaves ~$5.50/month (disk + IP).

## Files

| File | Purpose |
|---|---|
| `provision.sh` | Creates/finds ECR repos, IAM role, key pair, security group, EC2 instance, Elastic IP. Idempotent. |
| `deploy.sh` | Builds arm64 images, pushes to ECR, uploads config, `docker compose up -d` on the server. |
| `docker-compose.prod.yml` | Production stack (memory-capped JVMs, only Caddy exposed). |
| `Caddyfile` | HTTPS for `$SITE_DOMAIN`, `www` redirect, plain-HTTP by IP for smoke tests. |
| `user-data.sh` | First boot: Docker, Compose plugin, ECR credential helper, 2 GB swap. |
| `allow-my-ip.sh` | Opens SSH for your current public IP only. |
| `env.prod.example` | Template for `.env.prod` (the real file is git-ignored). |
| `push-env.sh` | Uploads `.env.prod` to Parameter Store `/swiftdrop/prod/env` (what CI/CD deploys). |
| `setup-github-deploy.sh` | One-time: GitHub OIDC role for `.github/workflows/cd.yml`. |
| `remote-deploy.sh` | Runs on the instance via SSM during a CI/CD deploy. |

AWS credentials: the scripts use your environment / AWS profile, or fall back to
`AWS_ACCESS_KEY_ID` and `AWS_SECRET_ACCESS_KEY` in the repo-root `.env`.

## Everyday tasks

```bash
deploy/aws/deploy.sh                              # build + deploy current checkout
SERVICES="core-api" deploy/aws/deploy.sh          # rebuild one service
SKIP_BUILD=1 deploy/aws/deploy.sh                 # push config/.env changes only
deploy/aws/allow-my-ip.sh                         # your IP changed and SSH times out

ssh -i ~/.ssh/swiftdrop-aws.pem ec2-user@<elastic-ip>
cd ~/swiftdrop && docker compose ps
docker compose logs -f core-api
docker compose --profile merchant-demo up -d      # also run the mock merchant store
```

Without SSH: `aws ssm start-session --target <instance-id> --region ap-south-1`.

## CI/CD (GitHub Actions)

| Workflow | When | What |
|---|---|---|
| `.github/workflows/ci.yml` | PRs to `develop`/`main`, pushes to `develop` | Maven `verify` (tests + JaCoCo) for core-api and notification-service, frontend build + tests |
| `.github/workflows/cd.yml` | Push to `main` (i.e. merging `develop` → `main`), or run by hand | Runs CI, then builds all 5 images on native arm64 runners, pushes `swiftdrop/<service>:<sha7>` + `latest` to ECR, then deploys over SSM |

The deploy job finds the instance by its `Name=swiftdrop` tag and sends `remote-deploy.sh` through
SSM Run Command. On the box it fetches `docker-compose.prod.yml` and `Caddyfile` for that commit, reads
`.env` from Parameter Store, then runs `docker compose pull && up -d`. It waits for core-api to report
healthy and for the frontend to answer through Caddy. GitHub holds no AWS keys, SSH key or app secrets:
it signs in through OIDC to a role that only `main` / the `production` environment can assume.

**One-time setup** (after `provision.sh`):

1. `deploy/aws/setup-github-deploy.sh` creates the OIDC provider and the `swiftdrop-github-deploy` role,
   lets the instance read the env parameter, and uploads `.env.prod`.
2. The repo owner adds the repository **variable** `AWS_DEPLOY_ROLE_ARN` with the ARN the script prints
   (Settings → Secrets and variables → Actions → Variables).
3. Optional: Settings → Environments → `production` → restrict deployment branches to `main`
   and/or add required reviewers to approve each deploy.

**Day to day**

- Changed `.env.prod`? Run `deploy/aws/push-env.sh` (or `deploy.sh`, which runs it). The next deploy uses it.
- Redeploy: Actions → CD → Run workflow on `main`.
- Roll back: the same, with `image_tag` set to an earlier short SHA. ECR keeps the last 5 images per service.
  It uses the compose file from current `main`.
- Instance stopped? The deploy fails with "No running EC2 instance"; start it and re-run.

## DNS

At the registrar, create two `A` records pointing at the Elastic IP:
`swiftdropto.homes` and `www.swiftdropto.homes`. Caddy fetches the certificate automatically
once they resolve. (If DNS is on Cloudflare, keep them **DNS only**, grey cloud.)

## Google sign-in

In Google Cloud Console → Credentials → your OAuth client, add:
- Authorised JavaScript origin: `https://swiftdropto.homes`
- Authorised redirect URI: `https://swiftdropto.homes/login/oauth2/code/google`

then put the client id/secret in `.env.prod` and run `SKIP_BUILD=1 deploy/aws/deploy.sh`.

## Teardown

```bash
source deploy/aws/aws-env.sh
aws ec2 terminate-instances --instance-ids <instance-id>
aws ec2 release-address --allocation-id <eipalloc-id>     # after the instance is gone
aws ecr delete-repository --force --repository-name swiftdrop/core-api   # repeat per service
```
