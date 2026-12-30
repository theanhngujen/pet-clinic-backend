#!/usr/bin/env bash
# Runs on the server: brings the API, the staff web app and nginx to the newest main. Run it again for every update.
# It needs setup-server.sh to have run, and the .env that scripts/deploy-oracle.sh writes.
set -euo pipefail

BACKEND=~/pet-clinic-backend
WEB=~/pet-clinic-frontend

# setting KEY: its value in .env, without the quotes.
setting() { grep -E "^$1=" "$BACKEND/.env" | tail -n1 | cut -d= -f2- | tr -d "'\""; }

main() {
  local web_domain files_domain
  web_domain=$(setting WEB_DOMAIN)
  files_domain=$(setting FILES_DOMAIN)
  : "${web_domain:?set WEB_DOMAIN in .env}" "${files_domain:?set FILES_DOMAIN in .env}"

  echo "== Code"
  git -C "$BACKEND" pull --ff-only
  git -C "$WEB" pull --ff-only

  echo "== API, PostgreSQL and MinIO"
  cd "$BACKEND"
  docker compose up -d --build --remove-orphans
  wait_for_api

  echo "== Staff web app"
  docker run --rm --user "$(id -u):$(id -g)" -e HOME=/tmp -v "$WEB:/app" -w /app node:24 \
    sh -c 'npm ci --no-audit --no-fund && npm run build'
  sudo mkdir -p /var/www/phsms
  sudo rsync -a --delete --chown=root:root --chmod=D755,F644 "$WEB/dist/" /var/www/phsms/

  echo "== HTTPS and nginx"
  # The wizard asks for consent to the terms of Let's Encrypt. A valid certificate for the same names is kept.
  sudo certbot certonly --nginx --cert-name phsms -d "$web_domain" -d "$files_domain" --non-interactive --agree-tos \
    --register-unsafely-without-email --keep-until-expiring --renew-with-new-domains
  sed -e "s/__WEB_DOMAIN__/$web_domain/g" -e "s/__FILES_DOMAIN__/$files_domain/g" deploy/nginx/phsms.conf |
    sudo tee /etc/nginx/sites-available/phsms >/dev/null
  sudo ln -sfn /etc/nginx/sites-available/phsms /etc/nginx/sites-enabled/phsms
  sudo rm -f /etc/nginx/sites-enabled/default
  sudo nginx -t
  sudo systemctl reload nginx

  docker image prune -f >/dev/null
  echo "== Done: https://$web_domain"
}

wait_for_api() {
  local attempt
  for attempt in {1..60}; do
    if curl -fs -m 5 -o /dev/null http://127.0.0.1:8080/v3/api-docs; then return; fi
    sleep 5
  done
  echo "The API did not answer within 5 minutes. Its last log lines:" >&2
  docker compose logs api --tail 30 >&2
  return 1
}

main "$@"; exit
