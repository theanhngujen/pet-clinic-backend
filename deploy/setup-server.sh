#!/usr/bin/env bash
# Prepares an Ubuntu server on Oracle Cloud: Docker, nginx, Certbot, open web ports and the two repositories.
# scripts/deploy-oracle.sh sends it to the server. Running it again changes nothing that is already in place.
set -euo pipefail

BACKEND_REPO=https://github.com/theanhngujen/pet-clinic-backend.git
WEB_REPO=https://github.com/theanhngujen/pet-clinic-frontend.git

main() {
  # The images of Oracle refuse everything but SSH. Only this rule is added: Oracle warns against ufw, and saving the
  # live rules would also save those of Docker.
  local rule='-A INPUT -p tcp -m multiport --dports 80,443 -j ACCEPT'
  if [[ -f /etc/iptables/rules.v4 ]] && ! sudo grep -qF -- "$rule" /etc/iptables/rules.v4; then
    sudo sed -i "0,/^-A INPUT -j REJECT/s//$rule\n&/" /etc/iptables/rules.v4
  fi
  sudo iptables -C INPUT -p tcp -m multiport --dports 80,443 -j ACCEPT 2>/dev/null ||
    sudo iptables -I INPUT 1 -p tcp -m multiport --dports 80,443 -j ACCEPT

  export DEBIAN_FRONTEND=noninteractive
  sudo apt-get -o DPkg::Lock::Timeout=300 update -q
  sudo -E apt-get -o DPkg::Lock::Timeout=300 install -y -q \
    docker.io docker-compose-v2 docker-buildx nginx certbot python3-certbot-nginx git curl rsync
  sudo systemctl enable --now docker nginx
  sudo usermod -aG docker "$USER"

  # Certbot renews by itself; nginx only has to read the new certificate.
  sudo mkdir -p /etc/letsencrypt/renewal-hooks/deploy
  printf '#!/bin/sh\nsystemctl reload nginx\n' |
    sudo tee /etc/letsencrypt/renewal-hooks/deploy/reload-nginx >/dev/null
  sudo chmod +x /etc/letsencrypt/renewal-hooks/deploy/reload-nginx

  [[ -d ~/pet-clinic-backend ]] || git clone -q "$BACKEND_REPO" ~/pet-clinic-backend
  [[ -d ~/pet-clinic-frontend ]] || git clone -q "$WEB_REPO" ~/pet-clinic-frontend
  git -C ~/pet-clinic-backend pull -q --ff-only
}

main "$@"; exit
