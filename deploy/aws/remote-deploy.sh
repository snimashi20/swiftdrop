#!/bin/bash
# Runs ON the EC2 instance, as root, sent by .github/workflows/cd.yml through SSM Run Command.
# The workflow prepends: DEPLOY_REPO DEPLOY_SHA DEPLOY_TAG REGISTRY AWS_REGION ENV_PARAM
#
# Fetches the compose file and Caddyfile for the deployed commit, the production .env from
# Parameter Store (uploaded by push-env.sh), then pulls the images and restarts the stack.
set -euo pipefail
umask 077

APP_DIR=/home/ec2-user/swiftdrop
RAW="https://raw.githubusercontent.com/$DEPLOY_REPO/$DEPLOY_SHA/deploy/aws"
# Docker's ECR credential helper is configured for ec2-user, so compose runs as that user.
as_app() { runuser -u ec2-user -- "$@"; }

test -f /var/lib/cloud/swiftdrop-ready || { echo "Instance first-boot setup has not finished"; exit 1; }
cd "$APP_DIR"

echo "==> Fetching config for ${DEPLOY_SHA:0:7}, images tagged $DEPLOY_TAG"
curl -fsSL "$RAW/docker-compose.prod.yml" -o docker-compose.yml.new
curl -fsSL "$RAW/Caddyfile" -o Caddyfile.new
aws ssm get-parameter --region "$AWS_REGION" --name "$ENV_PARAM" --with-decryption \
  --query Parameter.Value --output text > env.download
{ grep -vE '^(REGISTRY|TAG)=' env.download || true; echo "REGISTRY=$REGISTRY"; echo "TAG=$DEPLOY_TAG"; } > .env.new
rm -f env.download

# Caddyfile is bind-mounted as a single file: replacing it is only seen after a restart.
caddy_changed=0
cmp -s Caddyfile.new Caddyfile 2>/dev/null || caddy_changed=1

mv docker-compose.yml.new docker-compose.yml
mv Caddyfile.new Caddyfile
mv .env.new .env
chmod 644 docker-compose.yml Caddyfile
chmod 600 .env
chown ec2-user:ec2-user docker-compose.yml Caddyfile .env

echo "==> Pulling images"
as_app docker compose pull -q
echo "==> Starting the stack"
# set -e would abort here on failure, before the diagnostics below ever run, which is why a
# failed deploy previously reported only "dependency failed to start" with no reason. Dump
# the state and core-api health log on the way out so the CD log says what actually broke.
if ! as_app docker compose up -d --remove-orphans; then
  echo "--- compose ps ---"
  as_app docker compose ps || true
  echo "--- core-api health log ---"
  cid=$(as_app docker compose ps -aq core-api 2>/dev/null || true)
  if [ -n "$cid" ]; then
    docker inspect --format "{{json .State.Health}}" "$cid" || true
  fi
  echo "--- core-api logs (last 100) ---"
  as_app docker compose logs --tail 100 core-api || true
  echo "--- disk ---"
  df -h / || true
  exit 1
fi
if [ "$caddy_changed" = 1 ]; then as_app docker compose restart caddy; fi

echo "==> Waiting for core-api to become healthy"
for i in $(seq 1 120); do
  status=$(docker inspect -f '{{.State.Health.Status}}' "$(as_app docker compose ps -q core-api)" 2>/dev/null || echo starting)
  [ "$status" = healthy ] && break
  if [ "$i" = 120 ]; then
    echo "core-api is still '$status' after 10 minutes"
    as_app docker compose ps
    as_app docker compose logs --tail 100 core-api
    exit 1
  fi
  sleep 5
done
echo "core-api healthy"

if ! curl -fsS -o /dev/null --retry 6 --retry-delay 5 --retry-all-errors http://localhost/; then
  echo "frontend is not answering through Caddy on http://localhost/"
  as_app docker compose ps
  as_app docker compose logs --tail 50 caddy frontend
  exit 1
fi
echo "frontend answering through Caddy"

as_app docker compose ps
docker image prune -f >/dev/null
echo "Deployed $DEPLOY_TAG"
