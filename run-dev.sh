#!/usr/bin/env bash
# Starts the Gift Card Shop backend + storefront on MySQL (Git Bash / macOS / Linux).
cd "$(dirname "$0")/backend" || exit 1
if [ ! -f src/main/resources/application-local.properties ]; then
  echo "[SETUP NEEDED] Missing backend/src/main/resources/application-local.properties"
  echo "Run:  cp backend/src/main/resources/application-local.properties.example backend/src/main/resources/application-local.properties"
  echo "then put your MySQL password inside it."
  exit 1
fi
chmod +x mvnw 2>/dev/null
echo "Starting on http://localhost:5432/site.html (wait for 'Started EcommerceApplication') ..."
./mvnw spring-boot:run
