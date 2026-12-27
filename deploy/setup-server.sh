#!/bin/sh
# Prepares a fresh Ubuntu server for PriceWatch. Safe to run again. As the default user:
#   sudo sh setup-server.sh <domain> "<deploy public key>"
set -eu
domain="${1:?usage: sudo sh setup-server.sh <domain> \"ssh-ed25519 AAAA... pricewatch-deploy\"}"
key="${2:?usage: sudo sh setup-server.sh <domain> \"ssh-ed25519 AAAA... pricewatch-deploy\"}"

# From Docker's own repository, since deploy.sh needs a recent Compose.
# Steps from https://docs.docker.com/engine/install/ubuntu/
if ! command -v docker > /dev/null; then
  apt-get update
  apt-get install -y ca-certificates curl
  install -m 0755 -d /etc/apt/keyrings
  curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
  chmod a+r /etc/apt/keyrings/docker.asc
  . /etc/os-release
  echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $VERSION_CODENAME stable" \
    > /etc/apt/sources.list.d/docker.list
  apt-get update
  apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
fi

# A memory spike then slows the server down for a moment instead of killing a process.
if [ ! -f /swapfile ]; then
  fallocate -l 2G /swapfile
  chmod 600 /swapfile
  mkswap /swapfile
  swapon /swapfile
  echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi

# The user CI deploys as. The docker group makes it as powerful as root on this server.
id deploy > /dev/null 2>&1 || adduser --disabled-password --gecos "" deploy
usermod -aG docker deploy
install -d -m 700 -o deploy -g deploy /home/deploy/.ssh /home/deploy/pricewatch
echo "$key" > /home/deploy/.ssh/authorized_keys
chown deploy:deploy /home/deploy/.ssh/authorized_keys
chmod 600 /home/deploy/.ssh/authorized_keys

echo
echo "Done. Put this line in the DEPLOY_KNOWN_HOSTS secret:"
echo "$domain $(cut -d ' ' -f 1,2 /etc/ssh/ssh_host_ed25519_key.pub)"
