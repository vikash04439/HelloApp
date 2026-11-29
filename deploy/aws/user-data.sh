#!/bin/bash
# EC2 user-data: runs once on first boot (Amazon Linux 2023).
# Installs Docker + the Compose v2 plugin and creates a swap file so a
# 1 GB micro instance can run the two JVM containers (api + gui).
set -euxo pipefail

# --- Docker ---
dnf update -y
dnf install -y docker
systemctl enable --now docker
usermod -aG docker ec2-user

# --- Docker Compose v2 plugin (not bundled with the dnf docker package) ---
ARCH=$(uname -m)
mkdir -p /usr/libexec/docker/cli-plugins
curl -sSL "https://github.com/docker/compose/releases/latest/download/docker-compose-linux-${ARCH}" \
  -o /usr/libexec/docker/cli-plugins/docker-compose
chmod +x /usr/libexec/docker/cli-plugins/docker-compose

# --- 4 GB swap (two JVMs on a 1 GB micro instance) ---
if [ ! -f /swapfile ]; then
  dd if=/dev/zero of=/swapfile bs=1M count=4096
  chmod 600 /swapfile
  mkswap /swapfile
  swapon /swapfile
  echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi

# Signal that setup finished
touch /home/ec2-user/USER_DATA_DONE
