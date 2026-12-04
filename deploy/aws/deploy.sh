#!/usr/bin/env bash
# Builds the SwiftDrop images for linux/arm64, pushes them to ECR, copies the compose
# file, Caddyfile and .env.prod to the server, and restarts the stack.
#
# Usage: deploy/aws/deploy.sh                 # build + push + deploy everything
#        SKIP_BUILD=1 deploy/aws/deploy.sh    # redeploy config only, reuse the last images
#        SERVICES="core-api frontend" deploy/aws/deploy.sh   # rebuild only some images
set -euo pipefail
cd "$(dirname "$0")"
source ./aws-env.sh

REPO_ROOT=$(cd ../.. && pwd)
KEY_FILE="$HOME/.ssh/swiftdrop-aws.pem"
SERVICES=${SERVICES:-"core-api notification-service ai-assistant frontend mock-merchant-store"}
ACCOUNT_ID=$(aws sts get-caller-identity --query Account --output text)
REGISTRY="$ACCOUNT_ID.dkr.ecr.$AWS_REGION.amazonaws.com"
TAG=$(git -C "$REPO_ROOT" rev-parse --short HEAD)$(git -C "$REPO_ROOT" diff --quiet HEAD -- backend frontend || echo "-dirty")

[[ -f .env.prod ]] || { echo "deploy/aws/.env.prod is missing (copy env.prod.example)"; exit 1; }

HOST=${HOST:-$(aws ec2 describe-addresses --filters Name=tag:Name,Values=swiftdrop \
  --query 'Addresses[0].PublicIp' --output text)}
[[ "$HOST" != "None" ]] || { echo "No Elastic IP tagged swiftdrop; run provision.sh first"; exit 1; }

if [[ -z "${SKIP_BUILD:-}" ]]; then
  echo "==> Logging in to $REGISTRY"
  aws ecr get-login-password | docker login --username AWS --password-stdin "$REGISTRY"

  for s in $SERVICES; do
    if [[ "$s" == "frontend" ]]; then ctx="$REPO_ROOT/frontend"; else ctx="$REPO_ROOT/backend/$s"; fi
    echo "==> Building $s ($TAG)"
    docker buildx build --platform linux/arm64 \
      -t "$REGISTRY/swiftdrop/$s:$TAG" -t "$REGISTRY/swiftdrop/$s:latest" \
      --push "$ctx"
  done
fi

# Keep the copy GitHub Actions deploys from (Parameter Store) in step with this one.
./push-env.sh

echo "==> Uploading config to $HOST"
./allow-my-ip.sh >/dev/null
SSH=(ssh -i "$KEY_FILE" -o StrictHostKeyChecking=accept-new -o ConnectTimeout=15 "ec2-user@$HOST")

# Wait for first-boot setup (Docker install) to finish.
for _ in $(seq 1 60); do
  "${SSH[@]}" 'test -f /var/lib/cloud/swiftdrop-ready' 2>/dev/null && break
  echo "   waiting for instance setup..."; sleep 10
done

tmp_env=$(mktemp); trap 'rm -f "$tmp_env"' EXIT
if [[ -n "${SKIP_BUILD:-}" || "$SERVICES" != *core-api*frontend* ]]; then DEPLOY_TAG=latest; else DEPLOY_TAG=$TAG; fi
sed -e "s|^REGISTRY=.*|REGISTRY=$REGISTRY|" -e "s|^TAG=.*|TAG=$DEPLOY_TAG|" .env.prod > "$tmp_env"
scp -i "$KEY_FILE" -q docker-compose.prod.yml "ec2-user@$HOST:swiftdrop/docker-compose.yml"
scp -i "$KEY_FILE" -q Caddyfile "ec2-user@$HOST:swiftdrop/Caddyfile"
scp -i "$KEY_FILE" -q "$tmp_env" "ec2-user@$HOST:swiftdrop/.env"
"${SSH[@]}" 'chmod 600 ~/swiftdrop/.env'

echo "==> Starting the stack"
"${SSH[@]}" 'cd ~/swiftdrop && docker compose pull -q && docker compose up -d --remove-orphans && docker image prune -f >/dev/null && docker compose ps'

echo
echo "Deployed $TAG to $HOST"
echo "  http://$HOST            (works before DNS)"
echo "  https://swiftdropto.homes   (once the A record points at $HOST)"
