#!/usr/bin/env bash
# =============================================================================
# Devpilot — Production Deployment Script
# Run this on your VPS after copying the project and configuring .env
# =============================================================================
set -euo pipefail

# --- Configuration ---
DOMAIN="${DOMAIN:-}"
EMAIL="${EMAIL:-}"
PROJECT_DIR="${PROJECT_DIR:-$(pwd)}"

if [[ -z "$DOMAIN" || -z "$EMAIL" ]]; then
  echo "ERROR: DOMAIN and EMAIL must be set."
  echo "Usage: DOMAIN=example.com EMAIL=admin@example.com bash deploy.sh"
  exit 1
fi

echo "=================================================================="
echo "  Devpilot Production Deployment"
echo "  Domain:   $DOMAIN"
echo "  Email:    $EMAIL"
echo "  Dir:      $PROJECT_DIR"
echo "=================================================================="

cd "$PROJECT_DIR"

# 1. Validate .env exists
if [[ ! -f .env ]]; then
  echo "Creating .env from .env.example ..."
  cp .env.example .env
  echo "IMPORTANT: Edit .env with your production values, then re-run this script."
  exit 0
fi

# 2. Replace __DOMAIN__ placeholder in nginx config
echo "Configuring reverse proxy for domain: $DOMAIN ..."
sed -i "s#__DOMAIN__#$DOMAIN#g" reverse-proxy/nginx.conf

# 3. Pull latest Docker images
echo "Pulling Docker images ..."
docker compose pull

# 4. Build application images
echo "Building backend and frontend images ..."
docker compose build backend frontend

# 5. Start infrastructure services (postgres, ollama)
echo "Starting database and Ollama ..."
docker compose up -d postgres ollama

# Wait for postgres to be healthy
echo "Waiting for PostgreSQL to be ready ..."
until docker compose exec -T postgres pg_isready -U "${POSTGRES_USER:-devpilot}" -d "${POSTGRES_DB:-devpilot}" > /dev/null 2>&1; do
  sleep 2
done
echo "PostgreSQL is ready."

# 6. Obtain initial SSL certificate (staging first to avoid rate limits)
echo "Obtaining SSL certificate from Let's Encrypt ..."
docker compose run --rm --entrypoint "" certbot sh -c \
  "certbot certonly --webroot -w /var/www/certbot \
   -d $DOMAIN --email $EMAIL --agree-tos --no-eff-email --quiet" || true

# 7. Start all services
echo "Starting all services ..."
docker compose up -d

# 8. Show status
echo ""
echo "=================================================================="
echo "  Deployment complete!"
echo "  Visit: https://$DOMAIN"
echo "=================================================================="
docker compose ps