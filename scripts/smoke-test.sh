#!/usr/bin/env bash
# End-to-end API smoke test against a running backend (demo profile recommended).
#   Usage: scripts/smoke-test.sh [base-url]     (default http://localhost:5432)
set -euo pipefail
BASE="${1:-http://localhost:5432}"
pass() { echo "  [OK]   $1"; }
fail() { echo "  [FAIL] $1"; exit 1; }
need() { command -v "$1" >/dev/null || { echo "Please install $1"; exit 1; }; }
need curl; need jq

echo "Smoke testing $BASE"
code=$(curl -s -o /dev/null -w '%{http_code}' "$BASE/api/products?pageNumber=0&pageSize=5")
[[ "$code" == 2?? ]] && pass "GET /api/products is public" || fail "GET /api/products -> $code"
PID=$(curl -s "$BASE/api/products?pageNumber=0&pageSize=5" | jq -r '.content[0].id')
[ "$PID" != null ] && pass "catalog has products (first id=$PID)" || fail "no products"

code=$(curl -s -o /dev/null -w '%{http_code}' "$BASE/api/cart")
[ "$code" = 401 ] && pass "GET /api/cart without login -> 401" || fail "expected 401, got $code"
code=$(curl -s -o /dev/null -w '%{http_code}' -H 'Authorization: Bearer not.a.token' "$BASE/api/cart")
[ "$code" = 401 ] && pass "invalid token -> 401" || fail "expected 401 for bad token, got $code"

USER_JWT=$(curl -s -X POST "$BASE/auth/login" -H 'Content-Type: application/json' \
  -d '{"email":"user@giftcard.com","password":"user123"}' | jq -r '.jwt')
[ -n "$USER_JWT" ] && [ "$USER_JWT" != null ] && pass "user login" || fail "user login"
ADMIN_JWT=$(curl -s -X POST "$BASE/auth/login" -H 'Content-Type: application/json' \
  -d '{"email":"admin@giftcard.com","password":"admin123"}' | jq -r '.jwt')
[ -n "$ADMIN_JWT" ] && [ "$ADMIN_JWT" != null ] && pass "admin login" || fail "admin login"

code=$(curl -s -o /dev/null -w '%{http_code}' -H "Authorization: Bearer $USER_JWT" "$BASE/api/admin/products/all")
[ "$code" = 403 ] && pass "user blocked from admin API -> 403" || fail "expected 403, got $code"

PROD_JSON=$(curl -s "$BASE/api/products/id/$PID")
SIZE=$(echo "$PROD_JSON" | jq -r '(.skus[0].tierName // .sizes[0].name // "200.000 VND")')
PLATFORM=$(echo "$PROD_JSON" | jq -r '.platform // ""')
REGION=$(echo "$PROD_JSON" | jq -r '.region // ""')
[ -n "$PLATFORM" ] && [ -n "$REGION" ] && pass "gift card metadata present ($PLATFORM / $REGION)" || fail "missing platform/region on product $PID"
code=$(curl -s -o /dev/null -w '%{http_code}' -X PUT "$BASE/api/cart/add" -H "Authorization: Bearer $USER_JWT" \
  -H 'Content-Type: application/json' -d "{\"productId\":$PID,\"size\":\"$SIZE\",\"quantity\":1}")
[[ "$code" == 2?? ]] && pass "add to cart ($SIZE)" || fail "add to cart -> $code"

ORDER=$(curl -s -X POST "$BASE/api/orders" -H "Authorization: Bearer $USER_JWT" -H 'Content-Type: application/json' \
  -d '{"firstName":"Demo","lastName":"User","streetAddress":"1 Dai Co Viet","city":"Ha Noi","state":"Ha Noi","zipCode":"100000","mobile":"0912345678"}')
OID=$(echo "$ORDER" | jq -r '.id')
[ "$OID" != null ] && pass "create order #$OID ($(echo "$ORDER" | jq -r '.orderStatus'))" || fail "create order: $ORDER"
PENDING_CODES=$(echo "$ORDER" | jq -r '[.orderItems[].redemptionCodes[]] | length')
[ "$PENDING_CODES" = 0 ] && pass "pending order has no gift card codes yet" || fail "pending order leaked $PENDING_CODES codes"

PAY_URL=$(curl -s "$BASE/api/payment/create-payment-url?orderId=$OID" -H "Authorization: Bearer $USER_JWT")
[[ "$PAY_URL" == http* ]] && pass "payment url: ${PAY_URL:0:60}..." || fail "payment url: $PAY_URL"
LOC=$(curl -s -o /dev/null -w '%{redirect_url}' "$PAY_URL")
[[ "$LOC" == *status=success* ]] && pass "mock payment redirects to payment-result (success)" || fail "payment redirect: $LOC"
PAID_ORDER=$(curl -s "$BASE/api/orders/$OID" -H "Authorization: Bearer $USER_JWT")
STATUS=$(echo "$PAID_ORDER" | jq -r '.orderStatus')
[ "$STATUS" = CONFIRMED ] && pass "order is CONFIRMED after payment" || fail "order status $STATUS"
FIRST_CODE=$(echo "$PAID_ORDER" | jq -r '.orderItems[0].redemptionCodes[0] // ""')
[ -n "$FIRST_CODE" ] && pass "gift card code delivered ($FIRST_CODE)" || fail "no gift card code after payment"

code=$(curl -s -o /dev/null -w '%{http_code}' -X PUT "$BASE/api/admin/orders/$OID/ship" -H "Authorization: Bearer $ADMIN_JWT")
[[ "$code" == 2?? ]] && pass "admin ships order" || fail "ship -> $code"
code=$(curl -s -o /dev/null -w '%{http_code}' "$BASE/api/admin/analytics/summary" -H "Authorization: Bearer $ADMIN_JWT")
[[ "$code" == 2?? ]] && pass "admin analytics summary" || fail "analytics -> $code"

code=$(curl -s -o /dev/null -w '%{http_code}' "$BASE/v3/api-docs")
[[ "$code" == 2?? ]] && pass "OpenAPI docs at /v3/api-docs (Swagger UI: /swagger-ui.html)" || fail "api-docs -> $code"
code=$(curl -s -o /dev/null -w '%{http_code}' "$BASE/site.html")
[[ "$code" == 2?? ]] && pass "frontend served at $BASE/site.html" || echo "  [SKIP] frontend not served by backend ($code)"
echo "All checks passed."
