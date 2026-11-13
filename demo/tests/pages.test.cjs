const { test } = require('node:test');
const assert = require('node:assert/strict');
const { JSDOM, ResourceLoader, VirtualConsole } = require('jsdom');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '../src_front');
const origin = 'https://demo.test/demo/src_front/';
async function settle(predicate) {
    for (let i = 0; i < 100; i++) {
        if (predicate()) return;
        await new Promise(resolve => setImmediate(resolve));
    }
    throw Error('Page did not reach the expected state.');
}
async function open(file, storage = new Map()) {
    const issues = [];
    class LocalLoader extends ResourceLoader {
        fetch(url) {
            if (!url.startsWith(origin)) { issues.push('External resource: ' + url); return null; }
            const file = path.join(root, decodeURIComponent(new URL(url).pathname.slice('/demo/src_front/'.length)));
            if (!fs.existsSync(file)) { issues.push('Missing resource: ' + file); return null; }
            return Promise.resolve(fs.readFileSync(file));
        }
    }
    const console = new VirtualConsole();
    console.on('jsdomError', error => {
        if (!error.message.includes('Not implemented: navigation')) issues.push(error.message);
    });
    const dom = new JSDOM(fs.readFileSync(path.join(root, file.split('?')[0]), 'utf8'), {
        url: origin + file, runScripts: 'dangerously', resources: new LocalLoader(), virtualConsole: console, pretendToBeVisual: true,
        beforeParse(window) {
            Object.defineProperty(window, 'localStorage', { value: { getItem: key => storage.get(key) ?? null, setItem: (key, value) => storage.set(key, value), removeItem: key => storage.delete(key) } });
            window.matchMedia = () => ({ matches: true });
            window.confirm = () => true;
            window.HTMLElement.prototype.scrollIntoView = function () {};
            window.HTMLElement.prototype.scrollBy = function () {};
            window.HTMLDialogElement.prototype.showModal = function () { this.open = true; };
            window.HTMLDialogElement.prototype.close = function () { this.open = false; };
        }
    });
    await new Promise(resolve => dom.window.addEventListener('load', resolve, { once: true }));
    await new Promise(resolve => setImmediate(resolve));
    const $ = selector => dom.window.document.querySelector(selector);
    const input = (selector, value, type = 'input') => { $(selector).value = value; $(selector).dispatchEvent(new dom.window.Event(type, { bubbles: true })); };
    const submit = selector => $(selector).dispatchEvent(new dom.window.Event('submit', { bubbles: true, cancelable: true }));
    return { dom, $, input, submit, issues, storage, close() { dom.window.close(); }, db() { return JSON.parse([...storage.values()][0]); } };
}
test('all pages parse and load local scripts/styles with unique IDs and correct local file casing', async () => {
    for (const file of ['site.html', 'products/products.html?id=1', 'cart.html', 'checkout.html', 'orders.html', 'admin.html', 'auth.html']) {
        const p = await open(file);
        try {
            assert.deepEqual(p.issues, [], file);
            const ids = [...p.dom.window.document.querySelectorAll('[id]')].map(e => e.id);
            assert.equal(ids.length, new Set(ids).size, file + ': duplicate IDs');
            for (const el of p.dom.window.document.querySelectorAll('[href], [src]')) {
                const value = el.getAttribute('href') || el.getAttribute('src');
                if (!value || value.startsWith('#') || /^(data:|mailto:|tel:|https?:)/.test(value)) continue;
                const url = new URL(value, origin + file);
                assert.ok(fs.existsSync(path.join(root, decodeURIComponent(url.pathname.slice('/demo/src_front/'.length)))), file + ': ' + value);
            }
            assert.equal(p.$('.demo-bar strong').textContent, 'FRONTEND DEMO');
        } finally { p.close(); }
    }
});
test('homepage search, price sorting, category filter, favorites and pagination render catalog products', async () => {
    const p = await open('site.html');
    try {
        assert.equal(p.dom.window.document.querySelectorAll('.product-card').length, 8);
        p.$('#demo-pagination button:last-child').click();
        assert.match(p.$('#demo-pagination').textContent, /Page 2 of 3/);
        p.input('.search-box input', 'steam');
        assert.equal(p.dom.window.document.querySelectorAll('.product-card').length, 2);
        p.input('.search-box input', 'not-a-product');
        assert.match(p.$('.no-results').textContent, /No matching/);
        p.input('.search-box input', '');
        p.input('#demo-category', 'Vouchers', 'change');
        assert.equal(p.dom.window.document.querySelectorAll('.product-card').length, 3);
        p.input('#demo-category', '', 'change');
        p.input('#sort-select', 'high', 'change');
        assert.match(p.$('.product-card h4').textContent, /Shopping/);
        p.$('#demo-favorites').click();
        assert.match(p.$('.no-results').textContent, /No matching/);
        for (const a of p.dom.window.document.querySelectorAll('a[href*="products.html"]')) assert.match(a.href, /id=\d+$/);
        assert.deepEqual(p.issues, []);
    } finally { p.close(); }
});
test('option selection, quantity, favorites, review submission and cart badge work without login', async () => {
    const p = await open('products/products.html?id=1');
    try {
        assert.match(p.$('#pp-total').textContent, /95\.000/);
        assert.equal(p.$('.pp-variant:last-child').disabled, true);
        p.$('.pp-variant:nth-child(2)').click();
        p.$('#pp-plus').click();
        assert.match(p.$('#pp-total').textContent, /950\.000/);
        p.$('#pp-fav').click();
        assert.equal(p.$('#pp-fav').getAttribute('aria-pressed'), 'true');
        p.$('#pp-add').click();
        await settle(() => p.$('#pp-toast').textContent.includes('Added'));
        assert.equal(p.$('#demo-cart-count').textContent, '2');
        p.$('.rf-stars button:last-child').click();
        p.input('.rf textarea', '<b>My sample review</b>');
        p.submit('.rf');
        await settle(() => p.$('#pp-rev-list').textContent.includes('<b>My sample review</b>'));
        assert.equal(p.$('#pp-rev-list p b'), null);
        assert.deepEqual(p.issues, []);
        const reloaded = await open('products/products.html?id=1', p.storage);
        try { assert.equal(reloaded.$('#pp-fav').getAttribute('aria-pressed'), 'true'); } finally { reloaded.close(); }
    } finally { p.close(); }
});
test('cart quantity/removal and checkout validation create the same displayed order total', async () => {
    const storage = new Map();
    let p = await open('products/products.html?id=1', storage);
    p.$('.pp-variant:nth-child(2)').click(); p.$('#pp-plus').click(); p.$('#pp-add').click();
    await settle(() => p.db().cart.length === 1); p.close();
    p = await open('cart.html', storage);
    assert.match(p.$('#ct-total').textContent, /950\.000/);
    p.$('[data-act="minus"]').click();
    await settle(() => p.$('#ct-total').textContent.includes('475.000'));
    p.$('[data-act="plus"]').click();
    await settle(() => p.$('#ct-total').textContent.includes('950.000'));
    assert.deepEqual(p.issues, []); p.close();
    p = await open('checkout.html', storage);
    p.submit('#ct-form');
    assert.match(p.$('#ct-msg').textContent, /every field/);
    p.$('#demo-fill').click();
    p.submit('#ct-form');
    await settle(() => p.db().orders.length === 6);
    assert.equal(p.db().orders.at(-1).totalDiscountedPrice, 950000);
    assert.equal(p.db().cart.length, 0);
    assert.deepEqual(p.issues, []); p.close();
    p = await open('orders.html?created=6', storage);
    assert.match(p.$('#od-detail').textContent, /SIMULATED/);
    assert.match(p.$('#od-detail .ct-total').textContent, /950\.000/);
    assert.deepEqual(p.issues, []); p.close();
});
test('admin edit title/options, product create/delete/search and order actions work from the page', async () => {
    const p = await open('admin.html');
    try {
        p.$('[data-act="confirm"][data-id="4"]').click();
        await settle(() => p.$('[data-act="ship"][data-id="4"]').disabled === false);
        p.$('[data-act="ship"][data-id="4"]').click();
        await settle(() => p.$('[data-act="deliver"][data-id="4"]').disabled === false);
        p.$('[data-act="deliver"][data-id="4"]').click();
        await settle(() => p.db().orders.find(o => o.id === 4).orderStatus === 'DELIVERED');
        p.$('[data-tab="products"]').click();
        await settle(() => p.$('#ad-products [data-id="1"]'));
        p.$('#ad-products [data-act="edit"][data-id="1"]').click();
        assert.equal(p.$('#ad-form [name="title"]').value, 'Steam Wallet Việt Nam');
        assert.match(p.$('#ad-form [name="sizes"]').value, /500000:475000/);
        p.input('#ad-form [name="title"]', 'Steam updated');
        p.submit('#ad-form');
        await settle(() => !p.$('#ad-dialog').open);
        assert.equal(p.db().products.find(p => p.id === 1).title, 'Steam updated');
        p.$('#ad-new').click();
        for (const [key, value] of Object.entries({ title: 'New demo', price: '100000', discountedPrice: '90000', quantity: '5', thirdLevelCategory: 'Gaming' })) p.input(`#ad-form [name="${key}"]`, value);
        p.submit('#ad-form');
        await settle(() => !p.$('#ad-dialog').open);
        p.input('#ad-product-search', 'New demo');
        assert.equal(p.dom.window.document.querySelectorAll('#ad-products tr').length, 1);
        p.$('#ad-products [data-act="del"]').click();
        await settle(() => p.$('#ad-products').textContent.includes('No products yet'));
        assert.deepEqual(p.issues, []);
    } finally { p.close(); }
});
test('missing products show an honest error and demo auth only changes the local profile', async () => {
    let p = await open('products/products.html?id=9999');
    assert.match(p.$('#pp-page').textContent, /Product unavailable/);
    assert.equal(p.$('#pp-add'), null); assert.deepEqual(p.issues, []); p.close();
    p = await open('auth.html');
    p.input('#login-email', 'local@example.com');
    p.submit('#login-form');
    await settle(() => p.db().profile.email === 'local@example.com');
    assert.deepEqual(p.issues, []);
    assert.equal(JSON.stringify(p.db()).includes('demo-only'), false);
    p.$('#demo-reset').click();
    assert.equal(p.db().profile.email, 'demo@example.com'); p.close();
});
