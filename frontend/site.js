/* =========================================================
   Homepage interactions and live product catalog.
   Product cards are loaded from GET /api/products.
   ========================================================= */

/* ---------- hero slider ---------- */
const slider = document.querySelector('.slider');
const track = document.querySelector('.slide-track');
const dotsBox = document.querySelector('.dots');
const total = track ? track.children.length : 0;

if (slider && track && dotsBox && total > 0) {
    for (let i = 0; i < total; i++) {
        const dot = document.createElement('button');
        dot.type = 'button';
        dot.className = 'dot';
        dot.setAttribute('aria-label', `Go to slide ${i + 1}`);
        dot.addEventListener('click', () => { goTo(i); restartAuto(); });
        dotsBox.appendChild(dot);
    }
    const dots = dotsBox.querySelectorAll('.dot');
    track.appendChild(track.children[0].cloneNode(true));

    let index = 0;
    let timer;

    function updateDots() {
        dots.forEach(dot => dot.classList.remove('active'));
        if (dots[index % total]) dots[index % total].classList.add('active');
    }
    function goTo(nextIndex) {
        track.style.transition = 'transform 0.65s cubic-bezier(0.22, 1, 0.36, 1)';
        index = nextIndex;
        track.style.transform = `translateX(-${index * 100}%)`;
        updateDots();
    }
    function next() {
        if (index < total) goTo(index + 1);
    }
    function prev() {
        if (index === 0) {
            track.style.transition = 'none';
            index = total;
            track.style.transform = `translateX(-${index * 100}%)`;
            track.offsetWidth;
        }
        goTo(index - 1);
    }
    track.addEventListener('transitionend', event => {
        if (event.target === track && index === total) {
            track.style.transition = 'none';
            index = 0;
            track.style.transform = 'translateX(0)';
            updateDots();
        }
    });
    function startAuto() { stopAuto(); timer = setInterval(next, 6000); }
    function stopAuto() { clearInterval(timer); }
    function restartAuto() { startAuto(); }

    const nextButton = document.querySelector('.next');
    const prevButton = document.querySelector('.prev');
    if (nextButton) nextButton.addEventListener('click', () => { next(); restartAuto(); });
    if (prevButton) prevButton.addEventListener('click', () => { prev(); restartAuto(); });
    slider.addEventListener('mouseenter', stopAuto);
    slider.addEventListener('mouseleave', startAuto);
    updateDots();
    startAuto();
}

/* ---------- product page links ---------- */
const slug = value => String(value || '').toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/(^-|-$)/g, '');

function productUrl(item) {
    const id = String(item.id || '');
    if (!/^\d+$/.test(id)) return 'site.html#featured';

    const query = new URLSearchParams({ id, name: item.name || 'Product' });
    ['price', 'rating', 'img'].forEach(key => {
        if (item[key] != null && item[key] !== '') query.set(key, item[key]);
    });
    return 'products/products.html?' + query.toString();
}

/* =========================================================
   PRODUCT CARDS - live backend data only.
   ========================================================= */
const PRICE_SPLIT = 500000;
const productGrid = document.querySelector('.product-grid');
const money = value => new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND', maximumFractionDigits: 0 }).format(Number(value) || 0);
const esc = value => String(value ?? '').replace(/[&<>"']/g, char => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
}[char]));

function averageRating(product) {
    const ratings = Array.isArray(product.ratings) ? product.ratings : [];
    if (!ratings.length) return 0;
    return ratings.reduce((sum, rating) => sum + (Number(rating.rating) || 0), 0) / ratings.length;
}

function imageFromBackend(url) {
    if (!url) return 'product_images/testing.png';
    if (/^(https?:|data:|\/)/i.test(url)) return url;
    return url.startsWith('product_images/') ? url : 'product_images/' + url;
}

function fromBackend(product) {
    if (!product || product.id == null) throw new Error('The backend returned a product without an ID.');
    const originalPrice = Number(product.price) || 0;
    const price = Number(product.discountedPrice) > 0 ? Number(product.discountedPrice) : originalPrice;
    const discountPercent = originalPrice > price
        ? Math.round((1 - price / originalPrice) * 100)
        : (Number(product.discountedPercent) || 0);
    const category = product.category && product.category.name
        ? String(product.category.name)
        : '';
    const parentCategory = product.category && product.category.parentCategory
        ? String(product.category.parentCategory.name || '')
        : '';
    return {
        id: product.id,
        name: product.title || 'Untitled product',
        price: Number.isFinite(price) ? price : 0,
        originalPrice: originalPrice > price ? originalPrice : 0,
        discountPercent,
        platform: product.platform || '',
        region: product.region || '',
        rating: averageRating(product),
        img: imageFromBackend(product.imageUrl),
        category,
        parentCategory
    };
}

/* ---------- promo code pills ---------- */
document.querySelectorAll('.promo-pill[data-code]').forEach(pill => {
    pill.addEventListener('click', async () => {
        const code = pill.dataset.code;
        try {
            await navigator.clipboard.writeText(code);
        } catch {
            const tmp = document.createElement('textarea');
            tmp.value = code;
            document.body.appendChild(tmp);
            tmp.select();
            document.execCommand('copy');
            tmp.remove();
        }
        const badge = pill.querySelector('span');
        const orig = badge ? badge.textContent : '';
        pill.classList.add('copied');
        if (badge) badge.textContent = 'Copied!';
        if (window.UI) UI.toast(`Promo code ${code} copied!`, 'success');
        setTimeout(() => {
            pill.classList.remove('copied');
            if (badge) badge.textContent = orig;
        }, 1500);
    });
});

let allProducts = [];
let activeFilter = 'suggested';
let searchText = '';

if (productGrid) {
    const notice = document.createElement('p');
    notice.style.cssText = 'text-align:center; margin-bottom:16px; font-size:14px;';
    productGrid.before(notice);

    function renderProducts(list) {
        productGrid.innerHTML = list.map(product => `
            <a href="${esc(productUrl(product))}" class="product-card">
                ${product.discountPercent > 0 ? `<span class="card-disc-badge">-${product.discountPercent}%</span>` : ''}
                <img src="${esc(product.img)}" alt="${esc(product.name)}" onerror="this.onerror=null;this.src='product_images/testing.png'">
                <div class="product-info">
                    <h4>${esc(product.name)}</h4>
                    ${(product.platform || product.region) ? `<div class="card-meta-row">
                        ${product.platform ? `<span class="card-tag">${esc(product.platform)}</span>` : ''}
                        ${product.region ? `<span class="card-tag">${esc(product.region)}</span>` : ''}
                    </div>` : ''}
                    <div class="price-row">
                        <p class="price">${money(product.price)}</p>
                        ${product.originalPrice > 0 ? `<span class="price-old">${money(product.originalPrice)}</span>` : ''}
                    </div>
                    <div class="rating-row" title="${product.rating > 0 ? `${product.rating.toFixed(1)} / 5` : 'No ratings yet'}">
                        <span class="stars" style="--rating: ${product.rating || 0}">★★★★★</span>
                        <span class="rating-label">${product.rating > 0 ? product.rating.toFixed(1) : 'New'}</span>
                    </div>
                </div>
            </a>
        `).join('');
        if (window.UI) UI.stagger(productGrid, '.product-card');
    }

    function buildQuery() {
        const query = new URLSearchParams({ pageNumber: '0', pageSize: '100' });
        if (activeFilter === 'under') query.set('maxPrice', String(PRICE_SPLIT - 1));
        if (activeFilter === 'above') query.set('minPrice', String(PRICE_SPLIT));
        if (activeFilter === 'low') query.set('sort', 'price_low');
        return query.toString();
    }

    async function loadProducts() {
        productGrid.innerHTML = Array.from({ length: 8 }, () => `
            <div class="skel-card" aria-hidden="true">
                <div class="skel-img skel-shimmer"></div>
                <div class="skel-body">
                    <div class="skel-line w80 skel-shimmer"></div>
                    <div class="skel-line w55 skel-shimmer"></div>
                    <div class="skel-line w40 skel-shimmer"></div>
                </div>
            </div>`).join('');
        notice.textContent = '';

        try {
            // Correct endpoint format: /api/products?pageNumber=0&pageSize=100
            const page = await apiFetch('/api/products?' + buildQuery());
            if (!page || !Array.isArray(page.content)) {
                throw new Error('Unexpected response from /api/products. Expected a paginated response with a content array.');
            }
            allProducts = page.content
                .map(fromBackend)
                .filter(product =>
                    product.category !== 'Vouchers'
                    && product.parentCategory !== 'Digital Services');
        } catch (error) {
            console.error('Could not load products from the backend:', error);
            allProducts = [];
            notice.style.color = '#ff7a6b';
            notice.innerHTML = `${esc(error.message)} <button type="button" class="retry-products">Retry</button>`;
            const retry = notice.querySelector('.retry-products');
            if (retry) retry.addEventListener('click', loadProducts);
        }
        showProducts();
    }

    function showProducts() {
        let list = allProducts.filter(product => String(product.name).toLowerCase().includes(searchText));
        if (activeFilter === 'top') {
            list = list.filter(product => product.rating >= 4).sort((a, b) => b.rating - a.rating);
        }
        if (!list.length) {
            productGrid.innerHTML = '<p class="no-results">No cards found.</p>';
            return;
        }
        renderProducts(list);
    }

    const sortSelect = document.getElementById('sort-select');
    if (sortSelect) sortSelect.addEventListener('change', event => {
        activeFilter = event.target.value;
        loadProducts();
    });

    const searchInput = document.querySelector('.search-box input');
    if (searchInput) searchInput.addEventListener('input', event => {
        searchText = event.target.value.toLowerCase().trim();
        showProducts();
    });

    loadProducts();
}

/* ---------- deal countdown ---------- */
function endOfWeek() {
    const date = new Date();
    date.setHours(23, 59, 59, 0);
    date.setDate(date.getDate() + (7 - date.getDay()) % 7);
    return date;
}

function tickCountdown() {
    const days = document.getElementById('cd-days');
    const hours = document.getElementById('cd-hours');
    const minutes = document.getElementById('cd-mins');
    const seconds = document.getElementById('cd-secs');
    if (!days || !hours || !minutes || !seconds) return;

    const diff = Math.max(0, endOfWeek() - new Date());
    const pad = value => String(value).padStart(2, '0');
    const nextSec = pad(Math.floor(diff / 1000) % 60);
    days.textContent = pad(Math.floor(diff / 86400000));
    hours.textContent = pad(Math.floor(diff / 3600000) % 24);
    minutes.textContent = pad(Math.floor(diff / 60000) % 60);
    if (seconds.textContent !== nextSec) {
        seconds.textContent = nextSec;
        seconds.classList.remove('cd-tick');
        void seconds.offsetWidth;
        seconds.classList.add('cd-tick');
    }
}
tickCountdown();
setInterval(tickCountdown, 1000);

async function loadLimitedTimeOffers() {
    const grid = document.querySelector('.deal-grid');
    if (!grid) return;

    try {
        // Real top-discounted products straight from the backend database (never made-up prices)
        const page = await apiFetch('/api/products?discountedOnly=true&sort=discount&pageNumber=0&pageSize=12');
        const list = (page && Array.isArray(page.content) && page.content.length)
            ? page.content
            : ((await apiFetch('/api/products?pageNumber=0&pageSize=12')).content || []);
        if (!list.length) return;

        // Pick top 3 distinct brands for variety
        const picked = [];
        const seenBrands = new Set();
        for (const p of list) {
            const b = String(p.brand || p.title || '').toLowerCase();
            if (seenBrands.has(b)) continue;
            seenBrands.add(b);
            picked.push(p);
            if (picked.length === 3) break;
        }
        const offers = (picked.length ? picked : list.slice(0, 3)).map(product => {
            const originalPrice = Number(product.price) || 0;
            const discountedPrice = Number(product.discountedPrice) > 0 ? Number(product.discountedPrice) : originalPrice;
            const discountPercent = originalPrice > discountedPrice
                ? Math.round((1 - discountedPrice / originalPrice) * 100)
                : (Number(product.discountedPercent) || 0);
            return { product, originalPrice, discountedPrice, discountPercent };
        });

        grid.innerHTML = offers.map(({ product, originalPrice, discountedPrice, discountPercent }) => `
            <a href="products/products.html?id=${encodeURIComponent(product.id)}&name=${encodeURIComponent(product.title)}"
               class="deal-card">
                ${discountPercent > 0 ? `<span class="deal-badge">-${discountPercent}%</span>` : ''}
                <img src="${esc(imageFromBackend(product.imageUrl))}" alt="${esc(product.title)}"
                     onerror="this.onerror=null;this.src='product_images/testing.png'">
                <div class="deal-info">
                    <h4>${esc(product.title)}</h4>
                    <p>${originalPrice > discountedPrice ? `<span class="old">${esc(money(originalPrice))}</span>` : ''}
                       <span class="new">${esc(money(discountedPrice))}</span></p>
                </div>
            </a>
        `).join('');
        if (window.UI) UI.stagger(grid, '.deal-card');
    } catch (error) {
        console.warn('Could not load limited-time offers:', error.message);
    }
}
loadLimitedTimeOffers();

/* ---------- voucher images ---------- */
function voucherImages(product) {
    const brand = String(product.brand || '').toLowerCase().replace(/[^a-z0-9]/g, '');
    const own = product.imageUrl && !/voucher images/i.test(product.imageUrl) ? [imageFromBackend(product.imageUrl)] : [];
    return [
        ...own,
        brand ? 'product_images/voucher/' + brand + '.png' : null,
        'product_images/testing.png'
    ].filter(Boolean);
}
function nextVoucherImage(img) {
    let rest = [];
    try { rest = JSON.parse(img.dataset.fallbacks || '[]'); } catch { /* ignore */ }
    if (!rest.length) { img.onerror = null; return; }
    img.dataset.fallbacks = JSON.stringify(rest.slice(1));
    img.src = rest[0];
}

(function initVouchers() {
async function loadVoucherProducts() {
    const voucherGrid = document.querySelector('.voucher-grid');
    if (!voucherGrid) return;

    try {
        const page = await apiFetch('/api/products?pageNumber=0&pageSize=100');
        const products = page && Array.isArray(page.content) ? page.content : [];
        const categoryNames = {
            'Food & Drink': ['Starbucks Voucher', 'KFC Voucher', 'Highlands Coffee Voucher'],
            'Travel': ['Grab Voucher', 'Agoda Voucher', 'Traveloka Voucher'],
            'Entertainment': ['CGV Cinema Voucher', 'Lotte Cinema Voucher', 'Karaoke Voucher']
        };

        voucherGrid.innerHTML = Object.entries(categoryNames).map(([categoryName, names]) => {
            const items = names.map(name => products.find(product =>
                String(product.title).toLowerCase() === name.toLowerCase())).filter(Boolean);
            return `
                <div class="voucher-panel">
                    <div class="panel-head">
                        <h3>${esc(categoryName)}</h3>
                        <a href="Catalog.html?category=Vouchers" class="view-more">View more</a>
                    </div>
                    ${items.map(product => `
                        <a href="products/products.html?id=${encodeURIComponent(product.id)}&name=${encodeURIComponent(product.title)}"
                           class="voucher-item" style="text-decoration:none;color:inherit">
                            <img src="${esc(voucherImages(product)[0])}" alt="${esc(product.title)}"
                                 data-fallbacks="${esc(JSON.stringify(voucherImages(product).slice(1)))}"
                                 onerror="nextVoucherImage(this)">
                            <div class="info">
                                <h4>${esc(product.title)}</h4>
                                <p class="price">${esc(money(product.discountedPrice > 0 ? product.discountedPrice : product.price))}</p>
                                <div class="rating-row" title="${averageRating(product) > 0 ? `${averageRating(product).toFixed(1)} / 5` : 'No ratings yet'}">
                                    <span class="stars" style="--rating: ${averageRating(product)}">★★★★★</span>
                                    <span class="rating-label">${averageRating(product) > 0 ? averageRating(product).toFixed(1) : 'New'}</span>
                                </div>
                            </div>
                        </a>
                    `).join('')}
                </div>
            `;
        }).join('');
        if (window.UI) UI.stagger(voucherGrid, '.voucher-panel');
    } catch (error) {
        console.warn('Could not load vouchers:', error.message);
    }
}
loadVoucherProducts();
})();

/* ---------- other-services carousel ---------- */
(function initServicesCarousel() {
    const servicesTrack = document.querySelector('.services-track');
    if (!servicesTrack) return;

    async function loadServices() {
        try {
            const page = await apiFetch('/api/products?pageNumber=0&pageSize=100');
            const products = page && Array.isArray(page.content) ? page.content : [];
            const names = [
                'Netflix Gift Card', 'Spotify Premium Card', 'Disney+ Gift Card',
                'Amazon Gift Card', 'Google Play Gift Card', 'Apple Gift Card',
                'Discord Nitro', 'Telegram Premium', 'Twitch Gift Card',
                'Microsoft 365', 'Adobe Creative Cloud', 'NordVPN Subscription'
            ];
            const matching = names.map(name => products.find(product =>
                String(product.title).toLowerCase() === name.toLowerCase()));
            const items = matching.filter(Boolean);

            const groups = [
                { title: 'Streaming', cat: 'Streaming', items: items.filter(product => ['Netflix Gift Card', 'Spotify Premium Card', 'Disney+ Gift Card'].includes(product.title)) },
                { title: 'Shopping', cat: 'Shopping', items: items.filter(product => ['Amazon Gift Card', 'Google Play Gift Card', 'Apple Gift Card'].includes(product.title)) },
                { title: 'Chat & Social', cat: 'Chat & Social', items: items.filter(product => ['Discord Nitro', 'Telegram Premium', 'Twitch Gift Card'].includes(product.title)) },
                { title: 'Software', cat: 'Software', items: items.filter(product => ['Microsoft 365', 'Adobe Creative Cloud', 'NordVPN Subscription'].includes(product.title)) }
            ];

            servicesTrack.innerHTML = groups.map(group => `
                <div class="svc-panel">
                    <div class="svc-panel-head">
                        <h3>${esc(group.title)}</h3>
                        <a href="Catalog.html?category=${encodeURIComponent(group.cat)}" class="svc-more">View more</a>
                    </div>
                    ${group.items.map(product => `
                        <a href="products/products.html?id=${encodeURIComponent(product.id)}&name=${encodeURIComponent(product.title)}" class="svc-row">
                            <img src="${esc(imageFromBackend(product.imageUrl))}" alt="${esc(product.title)}"
                                 onerror="this.onerror=null;this.src='product_images/testing.png'">
                            <div class="svc-info">
                                <h4>${esc(product.title)}</h4>
                                <p class="svc-price">${esc(money(product.discountedPrice > 0 ? product.discountedPrice : product.price))}</p>
                                <div class="rating-row" title="${averageRating(product) > 0 ? `${averageRating(product).toFixed(1)} / 5` : 'No ratings yet'}">
                                    <span class="stars" style="--rating: ${averageRating(product)}">★★★★★</span>
                                    <span class="rating-label">${averageRating(product) > 0 ? averageRating(product).toFixed(1) : 'New'}</span>
                                </div>
                            </div>
                        </a>
                    `).join('')}
                </div>
            `).join('');
            if (window.UI) UI.stagger(servicesTrack, '.svc-panel');
        } catch (error) {
            console.warn('Could not load other services:', error.message);
        }
    }
    loadServices();

    function slide(direction) {
        const atEnd = servicesTrack.scrollLeft + servicesTrack.clientWidth >= servicesTrack.scrollWidth - 5;
        const atStart = servicesTrack.scrollLeft <= 5;
        if (direction > 0 && atEnd) return servicesTrack.scrollTo({ left: 0, behavior: 'smooth' });
        if (direction < 0 && atStart) return servicesTrack.scrollTo({ left: servicesTrack.scrollWidth, behavior: 'smooth' });
        servicesTrack.scrollBy({ left: direction * servicesTrack.clientWidth, behavior: 'smooth' });
    }

    let serviceTimer;
    const stop = () => clearInterval(serviceTimer);
    const start = () => { stop(); serviceTimer = setInterval(() => slide(1), 6000); };
    const nextButton = document.querySelector('.svc-next');
    const previousButton = document.querySelector('.svc-prev');
    if (nextButton) nextButton.addEventListener('click', () => { slide(1); start(); });
    if (previousButton) previousButton.addEventListener('click', () => { slide(-1); start(); });
    const wrapper = document.querySelector('.services-wrap');
    if (wrapper) {
        wrapper.addEventListener('mouseenter', stop);
        wrapper.addEventListener('mouseleave', start);
    }
    start();
})();
