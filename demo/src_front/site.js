const slider = document.querySelector('.slider');
const track  = document.querySelector('.slide-track');
const dotsBox = document.querySelector('.dots');
const total  = track.children.length;          // real images only

// build one dot per image
for (let i = 0; i < total; i++) {
    const dot = document.createElement('button');
    dot.className = 'dot';
    dot.setAttribute('aria-label', `Show banner ${i + 1}`);
    dot.addEventListener('click', () => {
        goTo(i);
        restartAuto();
    });
    dotsBox.appendChild(dot);
}
const dots = document.querySelectorAll('.dot');

// clone the first image onto the end so the loop is seamless
track.appendChild(track.children[0].cloneNode(true));

let index = 0;
let timer;

function updateDots() {
    dots.forEach(d => d.classList.remove('active'));
    dots[index % total].classList.add('active');   // clone counts as slide 0
}

function goTo(i) {
    track.style.transition = 'transform 2.0s ease';
    index = i;
    track.style.transform = `translateX(-${index * 100}%)`;
    updateDots();
}

function next() {
    if (index < total) goTo(index + 1);
}

function prev() {
    if (index === 0) {
        // jump instantly to the clone at the end, then slide back one
        track.style.transition = 'none';
        index = total;
        track.style.transform = `translateX(-${index * 100}%)`;
        track.offsetWidth;                         // force the browser to apply the jump
    }
    goTo(index - 1);
}

// after sliding onto the clone, silently snap back to the real first image
track.addEventListener('transitionend', (e) => {
    if (e.target === track && index === total) {
        track.style.transition = 'none';
        index = 0;
        track.style.transform = 'translateX(0)';
        updateDots();
    }
});

function startAuto() {
    clearInterval(timer);
    if (!matchMedia('(prefers-reduced-motion: reduce)').matches) timer = setInterval(next, 10000);
}
function stopAuto()    { clearInterval(timer); }
function restartAuto() { stopAuto(); startAuto(); }

document.querySelector('.next').addEventListener('click', () => { next(); restartAuto(); });
document.querySelector('.prev').addEventListener('click', () => { prev(); restartAuto(); });

slider.addEventListener('mouseenter', stopAuto);
slider.addEventListener('mouseleave', startAuto);

updateDots();
if (!matchMedia('(prefers-reduced-motion: reduce)').matches) startAuto();

const esc = DemoUI.escape;
const money = DemoUI.money;
const productUrl = p => 'products/products.html?id=' + encodeURIComponent(p.id);
const grid = document.querySelector('.product-grid');
const pageSize = DemoSeed.pageSize;
const query = new URLSearchParams(location.search);
let allProducts = [];
let currentPage = 1;
let searchText = query.get('q') || '';
let category = query.get('category') || '';
let activeFilter = 'suggested';
let favoritesOnly = false;
const searchInput = document.querySelector('.search-box input');
searchInput.value = searchText;
function summary(p) {
    const choices = p.sizes.length ? p.sizes : [p];
    const available = choices.filter(s => s.quantity > 0);
    const priced = available.length ? available : choices;
    const min = Math.min(...priced.map(s => s.discountedPrice ?? p.discountedPrice));
    const max = Math.max(...priced.map(s => s.discountedPrice ?? p.discountedPrice));
    const best = priced.find(s => (s.discountedPrice ?? p.discountedPrice) === min);
    return { min, max, original: best.price ?? p.price,
        rating: p.ratings.length ? p.ratings.reduce((s, r) => s + r.rating, 0) / p.ratings.length : 0 };
}
function productCard(p) {
    const s = summary(p);
    return `<a href="${productUrl(p)}" class="product-card">
        <img src="${esc(DemoUI.image(p.imageUrl))}" alt="${esc(p.title)}" loading="lazy" onerror="this.onerror=null;this.src='product_images/testing.png'">
        <div class="product-info"><h4>${esc(p.title)}</h4>
        <p class="price">${money(s.min)}${s.max > s.min ? ' ~ ' + money(s.max) : ''}</p>
        <div class="stars" style="--rating:${s.rating}" aria-label="${s.rating.toFixed(1)} out of 5">★★★★★</div>
        <small>${esc(p.category.name)}${p.quantity === 0 ? ' · Out of stock' : ''}</small></div></a>`;
}
function applyFilters() {
    const favorites = DemoStore.load().favorites;
    let list = allProducts.filter(p => p.title.toLowerCase().includes(searchText.toLowerCase().trim()) &&
        (!category || p.category.name === category) && (!favoritesOnly || favorites.includes(p.id)));
    if (activeFilter === 'under') list = list.filter(p => summary(p).min < 500000);
    if (activeFilter === 'above') list = list.filter(p => summary(p).min >= 500000);
    if (activeFilter === 'low') list.sort((a, b) => summary(a).min - summary(b).min);
    if (activeFilter === 'high') list.sort((a, b) => summary(b).min - summary(a).min);
    if (activeFilter === 'top') list.sort((a, b) => summary(b).rating - summary(a).rating);
    const pages = Math.max(1, Math.ceil(list.length / pageSize));
    currentPage = Math.min(currentPage, pages);
    grid.innerHTML = list.length ? list.slice((currentPage - 1) * pageSize, currentPage * pageSize).map(productCard).join('') : '<p class="no-results">No matching products. Try another search or filter.</p>';
    document.getElementById('demo-results').textContent = `${list.length} products`;
    document.getElementById('demo-pagination').innerHTML = `<button type="button" data-page="${currentPage - 1}" ${currentPage === 1 ? 'disabled' : ''}>Previous</button><span>Page ${currentPage} of ${pages}</span><button type="button" data-page="${currentPage + 1}" ${currentPage === pages ? 'disabled' : ''}>Next</button>`;
}
function renderSections() {
    const deals = allProducts.filter(p => { const s = summary(p); return p.quantity > 0 && s.original > s.min; }).slice(0, 3);
    document.querySelector('.deal-grid').innerHTML = deals.map(p => {
        const s = summary(p);
        return `<a href="${productUrl(p)}" class="deal-card"><span class="deal-badge">-${Math.round((1 - s.min / s.original) * 100)}%</span>
            <img src="${esc(DemoUI.image(p.imageUrl))}" alt="${esc(p.title)}" onerror="this.onerror=null;this.src='product_images/testing.png'">
            <div class="deal-info"><h4>${esc(p.title)}</h4><p><span class="old">${money(s.original)}</span> <span class="new">${money(s.min)}</span></p></div></a>`;
    }).join('') || '<p>No discounted products at the moment.</p>';
    document.querySelector('.voucher-grid').innerHTML = allProducts.filter(p => p.category.name === 'Vouchers').map(p => `
        <div class="voucher-panel"><div class="panel-head"><h3>${esc(p.title)}</h3></div>
        <a class="voucher-item" href="${productUrl(p)}"><img src="${esc(DemoUI.image(p.imageUrl))}" alt="${esc(p.title)}" onerror="this.onerror=null;this.src='product_images/testing.png'">
        <div class="info"><h4>${esc(p.title)}</h4><p class="price">${money(summary(p).min)}</p><p>View options →</p></div></a></div>`).join('') || '<p>No vouchers at the moment.</p>';
    document.querySelector('.services-track').innerHTML = ['Services', 'Streaming', 'Shopping'].map(cat => {
        const items = allProducts.filter(p => p.category.name === cat);
        if (!items.length) return '';
        return `<div class="svc-panel"><div class="svc-panel-head"><h3>${cat}</h3><a href="site.html?category=${cat}#featured">View all →</a></div>` + items.map(p => `
            <a class="svc-row" href="${productUrl(p)}"><img src="${esc(DemoUI.image(p.imageUrl))}" alt="${esc(p.title)}" onerror="this.onerror=null;this.src='product_images/testing.png'">
            <div class="svc-info"><h4>${esc(p.title)}</h4><p class="svc-price">${money(summary(p).min)}</p></div></a>`).join('') + '</div>';
    }).join('');
}
function tickCountdown() {
    const end = new Date();
    end.setHours(23, 59, 59, 999);
    end.setDate(end.getDate() + (7 - end.getDay()) % 7);
    const diff = Math.max(0, end - Date.now());
    const values = [Math.floor(diff / 864e5), Math.floor(diff / 36e5) % 24, Math.floor(diff / 6e4) % 60, Math.floor(diff / 1000) % 60];
    ['days', 'hours', 'mins', 'secs'].forEach((key, i) => { document.getElementById('cd-' + key).textContent = String(values[i]).padStart(2, '0'); });
}
searchInput.addEventListener('input', e => { searchText = e.target.value; currentPage = 1; applyFilters(); });
document.getElementById('sort-select').addEventListener('change', e => { activeFilter = e.target.value; currentPage = 1; applyFilters(); });
document.getElementById('demo-category').addEventListener('change', e => { category = e.target.value; currentPage = 1; applyFilters(); });
document.getElementById('demo-favorites').addEventListener('change', e => { favoritesOnly = e.target.checked; currentPage = 1; applyFilters(); });
document.getElementById('demo-pagination').addEventListener('click', e => {
    const button = e.target.closest('[data-page]');
    if (button && !button.disabled) { currentPage = Number(button.dataset.page); applyFilters(); document.getElementById('featured').scrollIntoView({ behavior: 'smooth' }); }
});
for (const [selector, direction] of [['.svc-prev', -1], ['.svc-next', 1]]) {
    document.querySelector(selector).addEventListener('click', () => {
        const track = document.querySelector('.services-track');
        track.scrollBy({ left: direction * track.clientWidth, behavior: 'smooth' });
    });
}
async function loadProducts() {
    try {
        allProducts = (await apiFetch('/api/products?pageSize=10000')).content;
        const categories = [...new Set(allProducts.map(p => p.category.name))].sort();
        document.getElementById('demo-category').innerHTML = '<option value="">All categories</option>' + categories.map(c => `<option value="${esc(c)}">${esc(c)}</option>`).join('');
        if (!categories.includes(category)) category = '';
        document.getElementById('demo-category').value = category;
        applyFilters();
        renderSections();
    } catch (error) { grid.textContent = error.message; }
}
tickCountdown();
setInterval(tickCountdown, 1000);
loadProducts();
window.addEventListener('storage', e => { if (e.key === DemoStore.key) loadProducts(); });
