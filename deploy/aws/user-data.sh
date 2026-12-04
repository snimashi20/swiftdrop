#!/bin/bash
# First-boot setup for the SwiftDrop EC2 instance (Amazon Linux 2023, arm64).
set -euxo pipefail

# 2 GB swap: four JVMs on a 2 GB box need headroom during startup.
if [ ! -f /swapfile ]; then
  dd if=/dev/zero of=/swapfile bs=1M count=2048
  chmod 600 /swapfile
  mkswap /swapfile
  swapon /swapfile
  echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi
sysctl -w vm.swappiness=10
echo 'vm.swappiness=10' > /etc/sysctl.d/90-swap.conf

dnf install -y docker amazon-ecr-credential-helper
systemctl enable --now docker
usermod -aG docker ec2-user

# Docker Compose v2 plugin
mkdir -p /usr/local/lib/docker/cli-plugins
curl -fsSL https://github.com/docker/compose/releases/latest/download/docker-compose-linux-aarch64 \
  -o /usr/local/lib/docker/cli-plugins/docker-compose
chmod +x /usr/local/lib/docker/cli-plugins/docker-compose

# Pull from ECR with the instance role, no stored credentials.
mkdir -p /home/ec2-user/.docker /home/ec2-user/swiftdrop
echo '{"credsStore":"ecr-login"}' > /home/ec2-user/.docker/config.json
chown -R ec2-user:ec2-user /home/ec2-user/.docker /home/ec2-user/swiftdrop

touch /var/lib/cloud/swiftdrop-ready
