#!/usr/bin/env bash
# Uploads deploy/aws/.env.prod to SSM Parameter Store (SecureString, encrypted with the
# account's aws/ssm key). GitHub Actions deploys read it from there, so production secrets
# never live in GitHub. Run after every change to .env.prod (deploy.sh also runs it).
#
# Usage: deploy/aws/push-env.sh
set -euo pipefail
cd "$(dirname "$0")"
source ./aws-env.sh

PARAM=/swiftdrop/prod/env
[[ -f .env.prod ]] || { echo "deploy/aws/.env.prod is missing (copy env.prod.example)"; exit 1; }
# Standard-tier parameters are free but capped at 4 KB.
(( $(wc -c < .env.prod) <= 4096 )) || { echo ".env.prod is over 4 KB, too big for a standard parameter"; exit 1; }

aws ssm put-parameter --name "$PARAM" --type SecureString --overwrite \
  --value "file://.env.prod" >/dev/null
echo "Uploaded .env.prod to $PARAM ($AWS_REGION)"
