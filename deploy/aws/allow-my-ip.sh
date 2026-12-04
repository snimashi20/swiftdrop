#!/usr/bin/env bash
# Opens SSH (22) on the SwiftDrop security group for this machine's current public IP only.
# Run again whenever your IP changes. Usage: deploy/aws/allow-my-ip.sh [sg-id]
set -euo pipefail
cd "$(dirname "$0")"
source ./aws-env.sh

SG_ID=${1:-$(aws ec2 describe-security-groups --filters Name=group-name,Values=swiftdrop-web \
  --query 'SecurityGroups[0].GroupId' --output text)}
MY_IP=$(curl -fsS https://checkip.amazonaws.com | tr -d '[:space:]')

if aws ec2 authorize-security-group-ingress --group-id "$SG_ID" \
    --ip-permissions "IpProtocol=tcp,FromPort=22,ToPort=22,IpRanges=[{CidrIp=$MY_IP/32,Description=admin-ssh}]" \
    >/dev/null 2>&1; then
  echo "SSH allowed from $MY_IP"
else
  echo "SSH already allowed from $MY_IP"
fi
