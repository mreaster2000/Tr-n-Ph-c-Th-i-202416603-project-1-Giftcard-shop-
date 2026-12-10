#!/usr/bin/env bash
# One-click DEMO (macOS/Linux): in-memory DB, seeded data, mock payment. No MySQL needed.
cd "$(dirname "$0")/backend"
echo "Shop: http://localhost:5432/site.html   Swagger: http://localhost:5432/swagger-ui.html"
echo "Accounts: user@giftcard.com / user123   admin@giftcard.com / admin123"
exec ./mvnw spring-boot:run -Dspring-boot.run.profiles="${PROFILE:-demo}"
