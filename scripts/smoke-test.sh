#!/usr/bin/env bash
# End-to-end API smoke test against a running backend (dev profile, MySQL).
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

VOUCHER_COUNT=$(curl -s "$BASE/api/products?category=Vouchers&pageNumber=0&pageSize=20" | jq -r '(.page.totalElements // .totalElements)')
[ "$VOUCHER_COUNT" -ge 9 ] && pass "V2 catalog filter category=Vouchers -> $VOUCHER_COUNT vouchers" || fail "expected >=9 vouchers, got $VOUCHER_COUNT"

COUPONS=$(curl -s "$BASE/api/coupons/active" | jq 'length')
[ "$COUPONS" -ge 3 ] && pass "V2 active coupons -> $COUPONS promos" || fail "expected >=3 coupons, got $COUPONS"
VALID_DISC=$(curl -s -X POST "$BASE/api/coupons/validate" -H 'Content-Type: application/json' \
  -d '{"code":"WELCOME10","subtotal":500000}' | jq -r '.discountAmount')
[ "$VALID_DISC" = 50000 ] && pass "V2 validate coupon WELCOME10 -> -50,000 VND" || fail "coupon discount expected 50000, got $VALID_DISC"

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

# Wishlist add -> list -> remove
code=$(curl -s -o /dev/null -w '%{http_code}' -X POST "$BASE/api/wishlist/$PID" -H "Authorization: Bearer $USER_JWT")
[[ "$code" == 2?? ]] && pass "V2 wishlist add product #$PID" || fail "wishlist add -> $code"
WISH_HAS=$(curl -s "$BASE/api/wishlist" -H "Authorization: Bearer $USER_JWT" | jq --arg pid "$PID" '[.[] | select((.id|tostring) == $pid)] | length')
[ "$WISH_HAS" -ge 1 ] && pass "V2 wishlist lists saved product" || fail "wishlist missing product #$PID"
code=$(curl -s -o /dev/null -w '%{http_code}' -X DELETE "$BASE/api/wishlist/$PID" -H "Authorization: Bearer $USER_JWT")
[[ "$code" == 2?? ]] && pass "V2 wishlist remove product #$PID" || fail "wishlist remove -> $code"

# Wallet summary + top-up
BAL_BEFORE=$(curl -s "$BASE/api/wallet" -H "Authorization: Bearer $USER_JWT" | jq -r '.balance')
BAL_AFTER=$(curl -s -X POST "$BASE/api/wallet/topup" -H "Authorization: Bearer $USER_JWT" \
  -H 'Content-Type: application/json' -d '{"amount":100000,"channel":"VIETQR"}' | jq -r '.balance')
[ "$BAL_AFTER" = "$((BAL_BEFORE + 100000))" ] && pass "V2 wallet top-up ($BAL_BEFORE -> $BAL_AFTER VND)" || fail "wallet top-up mismatch ($BAL_BEFORE -> $BAL_AFTER)"

# Digital order + coupon + QR session + signed callback
PROD_JSON=$(curl -s "$BASE/api/products/id/$PID")
SIZE=$(echo "$PROD_JSON" | jq -r '(.sizes[0].name // "Standard Digital Key")')
PLATFORM=$(echo "$PROD_JSON" | jq -r '.platform // ""')
REGION=$(echo "$PROD_JSON" | jq -r '.region // ""')
[ -n "$PLATFORM" ] && [ -n "$REGION" ] && pass "gift card metadata present ($PLATFORM / $REGION)" || fail "missing platform/region on product $PID"
code=$(curl -s -o /dev/null -w '%{http_code}' -X PUT "$BASE/api/cart/add" -H "Authorization: Bearer $USER_JWT" \
  -H 'Content-Type: application/json' -d "{\"productId\":$PID,\"size\":\"$SIZE\",\"quantity\":1}")
[[ "$code" == 2?? ]] && pass "add to cart ($SIZE)" || fail "add to cart -> $code"

ORDER=$(curl -s -X POST "$BASE/api/orders" -H "Authorization: Bearer $USER_JWT" -H 'Content-Type: application/json' \
  -d '{"recipientName":"Test User","recipientEmail":"user@giftcard.com","recipientPhone":"0912345678","giftNote":"Smoke test","couponCode":"WELCOME10"}')
OID=$(echo "$ORDER" | jq -r '.id')
[ "$OID" != null ] && pass "V2 digital checkout order #$OID ($(echo "$ORDER" | jq -r '.orderStatus'), coupon=$(echo "$ORDER" | jq -r '.couponCode'))" || fail "create order: $ORDER"
PENDING_CODES=$(echo "$ORDER" | jq -r '[.orderItems[].redemptionCodes[]] | length')
[ "$PENDING_CODES" = 0 ] && pass "pending order has no gift card codes yet" || fail "pending order leaked $PENDING_CODES codes"

QR_JSON=$(curl -s "$BASE/api/payment/qr-session?orderId=$OID&channel=VIETQR" -H "Authorization: Bearer $USER_JWT")
CONFIRM_URL=$(echo "$QR_JSON" | jq -r '.confirmUrl // ""')
QR_MEMO=$(echo "$QR_JSON" | jq -r '.transferMemo // ""')
[[ "$CONFIRM_URL" == http* ]] && [ "$QR_MEMO" = "GIFTCARD-ORDER-$OID" ] && pass "V2 QR payment session ($QR_MEMO)" || fail "qr session: $QR_JSON"

LOC=$(curl -s -o /dev/null -w '%{redirect_url}' "$CONFIRM_URL")
[[ "$LOC" == *status=success* ]] && pass "QR callback redirects to payment-result (success)" || fail "payment redirect: $LOC"
PAID_ORDER=$(curl -s "$BASE/api/orders/$OID" -H "Authorization: Bearer $USER_JWT")
STATUS=$(echo "$PAID_ORDER" | jq -r '.orderStatus')
[ "$STATUS" = CONFIRMED ] && pass "order is CONFIRMED after QR payment" || fail "order status $STATUS"
FIRST_CODE=$(echo "$PAID_ORDER" | jq -r '.orderItems[0].redemptionCodes[0] // ""')
[ -n "$FIRST_CODE" ] && pass "gift card code delivered ($FIRST_CODE)" || fail "no gift card code after payment"

# 1-click Store Wallet checkout flow
curl -s -o /dev/null -X PUT "$BASE/api/cart/add" -H "Authorization: Bearer $USER_JWT" \
  -H 'Content-Type: application/json' -d "{\"productId\":$PID,\"size\":\"$SIZE\",\"quantity\":1}"
W_OID=$(curl -s -X POST "$BASE/api/orders" -H "Authorization: Bearer $USER_JWT" -H 'Content-Type: application/json' \
  -d '{"recipientName":"Wallet Buyer","recipientEmail":"user@giftcard.com","recipientPhone":"0912345678"}' | jq -r '.id')
W_PAID=$(curl -s -X POST "$BASE/api/payment/pay-with-wallet?orderId=$W_OID" -H "Authorization: Bearer $USER_JWT")
[ "$(echo "$W_PAID" | jq -r '.orderStatus')" = CONFIRMED ] && pass "V2 1-click Store Wallet checkout (order #$W_OID)" || fail "wallet pay: $W_PAID"

# Admin checks
code=$(curl -s -o /dev/null -w '%{http_code}' -X PUT "$BASE/api/admin/orders/$OID/ship" -H "Authorization: Bearer $ADMIN_JWT")
[[ "$code" == 2?? ]] && pass "admin fulfills order" || fail "ship -> $code"
code=$(curl -s -o /dev/null -w '%{http_code}' "$BASE/api/admin/analytics/summary" -H "Authorization: Bearer $ADMIN_JWT")
[[ "$code" == 2?? ]] && pass "admin analytics summary" || fail "analytics -> $code"
code=$(curl -s -o /dev/null -w '%{http_code}' "$BASE/api/admin/coupons" -H "Authorization: Bearer $ADMIN_JWT")
[[ "$code" == 2?? ]] && pass "V2 admin coupons list" || fail "admin coupons -> $code"

code=$(curl -s -o /dev/null -w '%{http_code}' "$BASE/v3/api-docs")
[[ "$code" == 2?? ]] && pass "OpenAPI docs at /v3/api-docs (Swagger UI: /swagger-ui.html)" || fail "api-docs -> $code"

for page in site.html Catalog.html Payment.html Wallet.html Profile.html Guide.html Checkout.html Orders.html Admin.html; do
  code=$(curl -s -o /dev/null -w '%{http_code}' "$BASE/$page")
  [[ "$code" == 2?? ]] && pass "frontend page /$page" || fail "page /$page -> $code"
done
echo "All V2 smoke checks passed."
