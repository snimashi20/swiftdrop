#!/usr/bin/env bash
# One-time setup so GitHub Actions (.github/workflows/cd.yml) can deploy with no stored AWS keys.
# Safe to re-run.
#
#   OIDC provider   token.actions.githubusercontent.com
#   IAM role        swiftdrop-github-deploy  — assumable only from this repo's main branch or
#                   its "production" environment; may push to ECR swiftdrop/* and run SSM
#                   commands on the instance tagged Name=swiftdrop, nothing else
#   swiftdrop-ec2   gets read access to the /swiftdrop/prod/env parameter
#   Parameter       /swiftdrop/prod/env  ← deploy/aws/.env.prod (via push-env.sh)
#
# Run provision.sh first. Usage: deploy/aws/setup-github-deploy.sh [owner/repo]
set -euo pipefail
cd "$(dirname "$0")"
source ./aws-env.sh

REPO=${1:-snimashi20/swiftdrop}
ROLE=swiftdrop-github-deploy
ACCOUNT_ID=$(aws sts get-caller-identity --query Account --output text)
OIDC_HOST=token.actions.githubusercontent.com
OIDC_ARN="arn:aws:iam::$ACCOUNT_ID:oidc-provider/$OIDC_HOST"

say() { printf '\n==> %s\n' "$*"; }

say "GitHub OIDC provider"
if ! aws iam get-open-id-connect-provider --open-id-connect-provider-arn "$OIDC_ARN" >/dev/null 2>&1; then
  # AWS validates GitHub's certificate itself; the thumbprint is only kept for older API callers.
  aws iam create-open-id-connect-provider --url "https://$OIDC_HOST" \
    --client-id-list sts.amazonaws.com \
    --thumbprint-list 6938fd4d98bab03faadb97b34396831e3780aea1 >/dev/null
  echo "created $OIDC_ARN"
fi

say "Deploy role $ROLE (trusted: $REPO main / production)"
TRUST=$(cat <<EOF
{
  "Version": "2012-10-17",
  "Statement": [{
    "Effect": "Allow",
    "Principal": { "Federated": "$OIDC_ARN" },
    "Action": "sts:AssumeRoleWithWebIdentity",
    "Condition": {
      "StringEquals": {
        "$OIDC_HOST:aud": "sts.amazonaws.com",
        "$OIDC_HOST:sub": ["repo:$REPO:ref:refs/heads/main", "repo:$REPO:environment:production"]
      }
    }
  }]
}
EOF
)
if aws iam get-role --role-name "$ROLE" >/dev/null 2>&1; then
  aws iam update-assume-role-policy --role-name "$ROLE" --policy-document "$TRUST"
else
  aws iam create-role --role-name "$ROLE" --assume-role-policy-document "$TRUST" \
    --description "GitHub Actions deploys for $REPO" >/dev/null
  echo "created role $ROLE"
fi

aws iam put-role-policy --role-name "$ROLE" --policy-name deploy --policy-document "$(cat <<EOF
{
  "Version": "2012-10-17",
  "Statement": [
    { "Effect": "Allow", "Action": "ecr:GetAuthorizationToken", "Resource": "*" },
    {
      "Effect": "Allow",
      "Action": [
        "ecr:BatchCheckLayerAvailability", "ecr:BatchGetImage", "ecr:GetDownloadUrlForLayer",
        "ecr:InitiateLayerUpload", "ecr:UploadLayerPart", "ecr:CompleteLayerUpload",
        "ecr:PutImage", "ecr:DescribeImages"
      ],
      "Resource": "arn:aws:ecr:$AWS_REGION:$ACCOUNT_ID:repository/swiftdrop/*"
    },
    {
      "Effect": "Allow",
      "Action": "ssm:SendCommand",
      "Resource": "arn:aws:ec2:$AWS_REGION:$ACCOUNT_ID:instance/*",
      "Condition": { "StringEquals": { "ssm:resourceTag/Name": "swiftdrop" } }
    },
    {
      "Effect": "Allow",
      "Action": "ssm:SendCommand",
      "Resource": "arn:aws:ssm:$AWS_REGION::document/AWS-RunShellScript"
    },
    {
      "Effect": "Allow",
      "Action": ["ssm:GetCommandInvocation", "ec2:DescribeInstances"],
      "Resource": "*"
    }
  ]
}
EOF
)"

say "Instance role swiftdrop-ec2: read /swiftdrop/prod/env"
aws iam put-role-policy --role-name swiftdrop-ec2 --policy-name read-prod-env --policy-document "$(cat <<EOF
{
  "Version": "2012-10-17",
  "Statement": [{
    "Effect": "Allow",
    "Action": "ssm:GetParameter",
    "Resource": "arn:aws:ssm:$AWS_REGION:$ACCOUNT_ID:parameter/swiftdrop/prod/env"
  }]
}
EOF
)"

say "Production env → Parameter Store"
./push-env.sh

say "Done"
echo "Set this as a repository variable (Settings → Secrets and variables → Actions → Variables):"
echo
echo "  AWS_DEPLOY_ROLE_ARN = arn:aws:iam::$ACCOUNT_ID:role/$ROLE"
echo
echo "or: gh variable set AWS_DEPLOY_ROLE_ARN --repo $REPO --body arn:aws:iam::$ACCOUNT_ID:role/$ROLE"
