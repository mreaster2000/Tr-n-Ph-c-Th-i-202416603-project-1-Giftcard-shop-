# GiftCards — frontend demonstration

A standalone copy of [`Cuongverse/ecommerce-and-order-management-web/src_front`](https://github.com/Cuongverse/ecommerce-and-order-management-web/tree/e09d3ac9508df5a0b3cdaaf286743a4121357ced/src_front), adapted in this repository only. Upstream snapshot: `e09d3ac9508df5a0b3cdaaf286743a4121357ced` (13 November 2026).

The original page design, images and page structure are retained. The demo runs entirely in the browser: no Spring Boot, MySQL, JWT, account setup, or payment service is required. Customer and admin pages are accessible immediately.

## Run it

**VS Code:** open `demo/src_front/site.html` with Live Server.

**Python, from the repository root:**

```sh
python -m http.server 8080 --bind 127.0.0.1 --directory demo/src_front
```

On Windows, use `py` instead of `python` if needed. Open **http://localhost:8080/**. This is only a static file server, not an application backend. Any static web host can serve `demo/src_front`; all paths also work under a subfolder.

Use HTTP/Live Server for consistent storage across pages. Opening HTML files directly with `file://` is not supported because browsers handle file-origin storage differently.

## Demonstration walkthrough

1. Browse, search, sort or filter the 22 sample products. Every displayed card, voucher, deal and service leads to a purchasable demo product.
2. Open **Steam Wallet Việt Nam**, choose **500.000 VND**, and set quantity to **2**. The discounted total is **950.000₫** on the product page, cart, checkout and order.
3. Add it to the cart. Try the quantity controls, removal, or an out-of-stock option.
4. Go to checkout, click **Fill sample details**, then **Place demo order**. No real payment is taken and no gift code is generated.
5. Inspect the new order in **My Orders**. In **Admin → Orders**, move it through **Confirm → Ship → Delivered**, or cancel an eligible order.
6. In **Admin → Products**, create, edit, search or delete products and options. Return to the store to see those changes.
7. Rate/review a product and mark it as a favorite. Reload to see the saved state; use **Favorites only** on the homepage.
8. Click **Reset demo** to restore the sample catalog, orders, reviews and empty cart.

The profile icon opens the original login/signup screens as a demonstration. Submitting either form updates the local sample identity; it never validates, transmits or saves a password. Signing in is optional and does not restrict admin access.

## Where to change things

All paths below are relative to `demo/src_front/`.

| File | What it controls |
| --- | --- |
| `demo-data.js` | Sample products, explicit VND prices, options, stock, reviews, seeded order statuses, demo identity/address, and catalog page size. Reset the demo after changing seed data. |
| `api.js` | Local API adapter, persistence key/version, cart pricing, stock validation, order transitions, admin CRUD and review storage. It contains no network API calls. |
| `demo-ui.js` | **Added:** demo banner, reset button, live cart badge, shared image/money helpers, cross-page search and payment-information toast. |
| `demo.css` | **Added:** styles for demo controls, focus outlines, global `hidden` handling, mobile layout overrides, and reduced-motion support. Loaded after the original CSS. |
| `site.js` | Catalog, actual-price deals, vouchers/services, search/sorting, **added category filter, favorites filter and pagination**. Original banner carousel retained. |
| `site.html`, `site.css` | Homepage content and original visual design. Placeholder copy and dead static product links were replaced. |
| `products/products.js` | Product options, consistent prices, inventory availability, reviews, recommendations and **persistent favorites**. |
| `products/products.html`, `products/products.css` | Product-page markup and original styling. Navigation labels and paths fixed. |
| `cart.html`, `cart.css` | Cart rendering, quantity controls, removal and totals. Page JavaScript remains inline. |
| `checkout.html` | Checkout validation, **sample-details button**, simulated-order notice and post-order navigation. |
| `orders.html`, `orders.css` | Customer order list, status chart, progress, details and new-order confirmation. |
| `admin.html`, `admin.css` | Product/order management, **added order/product search**, option-price editor and editable category. Page JavaScript remains inline. |
| `auth.html`, `auth.css` | Optional login/signup screen preview. Sample sign-in details are prefilled; no real authentication occurs. |
| `header_images/`, `product_images/` | Original copied assets. Use these paths in `demo-data.js` or the admin form. |
| `data.js` | Original legacy sample data, retained with the source copy but no longer loaded. Edit `demo-data.js` for the active catalog. |
| `index.html` | Static entry point forwarding to `site.html`. |

To remove the added interface controls, start with `demo-ui.js` and `demo.css`. `api.js` and `demo-data.js` provide the frontend-only behavior and are required by this demo. This adapter is intentionally separate from production authentication and should not replace a production backend.

### Product options

In the admin form, use:

```text
100k:12:100000:95000, 500k:8:500000:475000
```

Each option is `name:stock:originalPrice:discountedPrice`. Prices are integer VND. `name:stock` also works and uses the product's prices. Do not use commas or colons inside option names. With options, total stock is calculated from the option quantities. The discount percentage is derived automatically.

## Bugs corrected in this copy

- Normalized `Api.js`, `Admin.html`, `Cart.html`, `Checkout.html`, `Orders.html`, `Auth.html` and their CSS filenames to lowercase to match links on case-sensitive hosts.
- Routed the homepage through the same local adapter as every other page; removed the direct localhost API request.
- Replaced mismatched fallback catalogs and unpurchasable slug links with stable product IDs. Invalid/deleted IDs now show a clear unavailable state.
- Removed mixed USD conversion and tier-name price guessing. Explicit option prices drive the product, deal, cart, checkout and order totals; a zero discounted price stays zero.
- Displayed average star ratings instead of treating the number of ratings as the score.
- Fixed the admin title-input collision with the native form `title` property by using `form.elements.namedItem(...)`.
- Fixed blank/malformed product-page navigation, missing static images, inert hero links and hidden panels being displayed by CSS.
- Fixed mobile product titles being squeezed into a narrow column; reduced the mobile logo size and kept admin table columns readable inside their horizontal scroll area.
- Validated quantities, stock, options and prices; enforced order transitions; cancellation restores reserved stock once.
- Product deletion removes matching cart/favorite entries. Historical orders retain product/price snapshots. IDs do not recycle after deletion.
- Removed external font requests so the included pages and assets do not depend on CDNs.

## Storage and scope

Changes are saved under `giftcard-demo:v1:<demo-path>` in `localStorage`. Reset changes only this key and does not clear unrelated sites' tokens or storage. Invalid stored JSON is reseeded. If browser storage is blocked/full, the banner reports that changes last only on the current page.

This is a single-browser demonstration. Data is not shared across devices or browser profiles, storage can be cleared by the browser, and concurrent tabs are not a transactional multi-user database. Product stock is revalidated when placing an order. Sample seeded orders are historical examples; their stock is not reserved again. Social icons are decorative, and the original balance icon explains simulated payments. There are no real accounts, charges, deliveries, redemption codes or external sign-in integrations.

## Verification

Node.js is required only for tests, not to run the demo. `../.github/workflows/demo-tests.yml` is an added GitHub Actions workflow that runs the API, DOM and browser checks when demo files change. It stores screenshots as a short-lived workflow artifact; it does not deploy the site.

```sh
cd demo
npm ci
npm test
```

- `tests/api.test.cjs`: 12 dependency-free data-flow tests, including pricing, inventory, lifecycle, validation, persistence, reset and deletion cleanup. Can also run directly with `node --test tests/api.test.cjs`.
- `tests/pages.test.cjs`: DOM integration checks for page loading, local links/assets, catalog controls, review/favorite submission, cart/checkout, admin editing/creation/deletion and simulated auth. These do not measure visual layout.
- `tests/browser.cjs`: Chromium smoke test for the same user journeys plus mobile overflow, image loading, console errors and unexpected network requests.

For the browser test, start a static server at the repository root in a separate terminal:

```sh
python -m http.server 8080 --bind 127.0.0.1
```

Then, from `demo/`:

```sh
npx playwright install chromium
npm run test:browser
```

`DEMO_URL` can override the default `http://127.0.0.1:8080/demo/src_front/`. `CHROMIUM_PATH` can select an existing Chromium executable. `SCREENSHOT_DIR` enables screenshot output.

Verification completed on 13 November 2026: all 18 API/DOM tests and the Chromium customer/admin journeys passed in [GitHub Actions](https://github.com/mreaster2000/Tr-n-Ph-c-Th-i-202416603-project-1-Giftcard-shop-/actions/runs/43460338154). The browser run also checked mobile overflow, broken images, JavaScript errors and unexpected network requests. No application backend or external requests were needed. Local Chromium execution was blocked by the editing environment's permission policy, so browser verification ran on GitHub's runner.
