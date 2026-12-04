#!/usr/bin/env bash
# Creates (or finds) the AWS resources for SwiftDrop. Safe to re-run: every step
# looks its resource up by name/tag before creating it.
#
#   ECR repositories   swiftdrop/<service>   (keeps the last 5 images each)
#   IAM role           swiftdrop-ec2         (pull from ECR + SSM Session Manager)
#   Key pair           swiftdrop             (private key: ~/.ssh/swiftdrop-aws.pem)
#   Security group     swiftdrop-web         (80/443 open, 22 only from your IP)
#   EC2 instance       t4g.small, Amazon Linux 2023 arm64, 20 GB gp3, Docker + swap
#   Elastic IP         fixed public address for the DNS A record
#
# Usage: deploy/aws/provision.sh
set -euo pipefail
cd "$(dirname "$0")"
source ./aws-env.sh

NAME=swiftdrop
INSTANCE_TYPE=${INSTANCE_TYPE:-t4g.small}
KEY_FILE="$HOME/.ssh/swiftdrop-aws.pem"
SERVICES=(core-api notification-service ai-assistant frontend mock-merchant-store)

say() { printf '\n==> %s\n' "$*"; }

say "ECR repositories"
for s in "${SERVICES[@]}"; do
  repo="$NAME/$s"
  if ! aws ecr describe-repositories --repository-names "$repo" >/dev/null 2>&1; then
    aws ecr create-repository --repository-name "$repo" \
      --image-scanning-configuration scanOnPush=false >/dev/null
    echo "created $repo"
  fi
  aws ecr put-lifecycle-policy --repository-name "$repo" --lifecycle-policy-text \
    '{"rules":[{"rulePriority":1,"description":"keep last 5","selection":{"tagStatus":"any","countType":"imageCountMoreThan","countNumber":5},"action":{"type":"expire"}}]}' >/dev/null
done

say "IAM role + instance profile"
if ! aws iam get-role --role-name "$NAME-ec2" >/dev/null 2>&1; then
  aws iam create-role --role-name "$NAME-ec2" --assume-role-policy-document \
    '{"Version":"2012-10-17","Statement":[{"Effect":"Allow","Principal":{"Service":"ec2.amazonaws.com"},"Action":"sts:AssumeRole"}]}' >/dev/null
  aws iam attach-role-policy --role-name "$NAME-ec2" --policy-arn arn:aws:iam::aws:policy/AmazonEC2ContainerRegistryReadOnly
  aws iam attach-role-policy --role-name "$NAME-ec2" --policy-arn arn:aws:iam::aws:policy/AmazonSSMManagedInstanceCore
  echo "created role $NAME-ec2"
fi
if ! aws iam get-instance-profile --instance-profile-name "$NAME-ec2" >/dev/null 2>&1; then
  aws iam create-instance-profile --instance-profile-name "$NAME-ec2" >/dev/null
  aws iam add-role-to-instance-profile --instance-profile-name "$NAME-ec2" --role-name "$NAME-ec2"
  echo "created instance profile; waiting for IAM to propagate"
  sleep 15
fi

say "Key pair"
if ! aws ec2 describe-key-pairs --key-names "$NAME" >/dev/null 2>&1; then
  mkdir -p "$HOME/.ssh"
  aws ec2 create-key-pair --key-name "$NAME" --key-type ed25519 \
    --query KeyMaterial --output text > "$KEY_FILE"
  chmod 600 "$KEY_FILE"
  echo "saved private key to $KEY_FILE"
fi

say "Security group"
VPC_ID=$(aws ec2 describe-vpcs --filters Name=is-default,Values=true --query 'Vpcs[0].VpcId' --output text)
SG_ID=$(aws ec2 describe-security-groups --filters Name=group-name,Values="$NAME-web" Name=vpc-id,Values="$VPC_ID" \
  --query 'SecurityGroups[0].GroupId' --output text)
if [[ "$SG_ID" == "None" ]]; then
  SG_ID=$(aws ec2 create-security-group --group-name "$NAME-web" --vpc-id "$VPC_ID" \
    --description "SwiftDrop: public web, SSH from admin IP only" --query GroupId --output text)
  aws ec2 authorize-security-group-ingress --group-id "$SG_ID" --ip-permissions \
    'IpProtocol=tcp,FromPort=80,ToPort=80,IpRanges=[{CidrIp=0.0.0.0/0}]' \
    'IpProtocol=tcp,FromPort=443,ToPort=443,IpRanges=[{CidrIp=0.0.0.0/0}]' \
    'IpProtocol=udp,FromPort=443,ToPort=443,IpRanges=[{CidrIp=0.0.0.0/0}]' >/dev/null
  echo "created $SG_ID"
fi
./allow-my-ip.sh "$SG_ID"

say "EC2 instance"
INSTANCE_ID=$(aws ec2 describe-instances \
  --filters Name=tag:Name,Values="$NAME" Name=instance-state-name,Values=pending,running,stopping,stopped \
  --query 'Reservations[0].Instances[0].InstanceId' --output text)
if [[ "$INSTANCE_ID" == "None" ]]; then
  AMI_ID=$(aws ssm get-parameter --name /aws/service/ami-amazon-linux-latest/al2023-ami-kernel-default-arm64 \
    --query Parameter.Value --output text)
  INSTANCE_ID=$(aws ec2 run-instances \
    --image-id "$AMI_ID" \
    --instance-type "$INSTANCE_TYPE" \
    --key-name "$NAME" \
    --security-group-ids "$SG_ID" \
    --iam-instance-profile Name="$NAME-ec2" \
    --block-device-mappings 'DeviceName=/dev/xvda,Ebs={VolumeSize=20,VolumeType=gp3,Encrypted=true,DeleteOnTermination=true}' \
    --metadata-options 'HttpTokens=required,HttpEndpoint=enabled,HttpPutResponseHopLimit=2' \
    --user-data file://user-data.sh \
    --tag-specifications "ResourceType=instance,Tags=[{Key=Name,Value=$NAME}]" "ResourceType=volume,Tags=[{Key=Name,Value=$NAME}]" \
    --query 'Instances[0].InstanceId' --output text)
  echo "launched $INSTANCE_ID"
fi
aws ec2 wait instance-running --instance-ids "$INSTANCE_ID"

say "Elastic IP"
ALLOC_ID=$(aws ec2 describe-addresses --filters Name=tag:Name,Values="$NAME" --query 'Addresses[0].AllocationId' --output text)
if [[ "$ALLOC_ID" == "None" ]]; then
  ALLOC_ID=$(aws ec2 allocate-address --domain vpc \
    --tag-specifications "ResourceType=elastic-ip,Tags=[{Key=Name,Value=$NAME}]" --query AllocationId --output text)
fi
aws ec2 associate-address --instance-id "$INSTANCE_ID" --allocation-id "$ALLOC_ID" --allow-reassociation >/dev/null
PUBLIC_IP=$(aws ec2 describe-addresses --allocation-ids "$ALLOC_ID" --query 'Addresses[0].PublicIp' --output text)

say "Done"
echo "instance:  $INSTANCE_ID ($INSTANCE_TYPE, $AWS_REGION)"
echo "public IP: $PUBLIC_IP"
echo "ssh:       ssh -i $KEY_FILE ec2-user@$PUBLIC_IP"
echo "DNS:       A  swiftdropto.homes      -> $PUBLIC_IP"
echo "           A  www.swiftdropto.homes  -> $PUBLIC_IP"
