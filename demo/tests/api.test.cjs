const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const frontend = path.join(__dirname, '../src_front');
function setup(storage = new Map(), blocked = false) {
    const context = vm.createContext({ URL, URLSearchParams, Event,
        document: { currentScript: { src: 'http://localhost/demo/src_front/api.js' } },
        window: { dispatchEvent() {} },
        localStorage: { getItem(k) { if (blocked) throw Error('blocked'); return storage.get(k) ?? null; }, setItem(k, v) { if (blocked) throw Error('blocked'); storage.set(k, v); } }
    });
    for (const file of ['demo-data.js', 'api.js']) vm.runInContext(fs.readFileSync(path.join(frontend, file), 'utf8'), context, { filename: file });
    return vm.runInContext('({ api: apiFetch, store: DemoStore, seed: DemoSeed, auth: Auth })', context);
}
const add = (api, productId = 1, size = '500.000 VND', quantity = 2) => api('/api/cart/add', { method: 'PUT', body: { productId, size, quantity, price: 1 } });
const postOrder = ctx => ctx.api('/api/orders', { method: 'POST', body: ctx.seed.address });
const fields = { title: 'Test card', price: 100000, discountedPrice: 90000, quantity: 5, thirdLevelCategory: 'Gaming' };

test('catalog pagination, search and both roles are available without credentials', async () => {
    const { api, auth } = setup();
    assert.equal(auth.isLoggedIn(), true);
    assert.equal(auth.isAdmin(), true);
    const first = await api('/api/products?pageSize=8');
    const second = await api('/api/products?pageSize=8&pageNumber=1');
    assert.equal(first.totalElements, 22);
    assert.equal(first.totalPages, 3);
    assert.equal(first.content.length, 8);
    assert.notEqual(first.content[0].id, second.content[0].id);
    assert.equal((await api('/api/products?q=steam')).content.length, 2);
});
test('option prices are identical in catalog, cart, checkout and immutable order snapshots', async () => {
    const ctx = setup();
    await add(ctx.api);
    const cart = await ctx.api('/api/cart');
    assert.equal(cart.totalPrice, 1000000);
    assert.equal(cart.totalDiscountedPrice, 950000);
    const order = await postOrder(ctx);
    assert.equal(order.totalDiscountedPrice, 950000);
    assert.equal(order.paymenDetails.status, 'SIMULATED');
    assert.equal((await ctx.api('/api/cart')).totalItem, 0);
    const product = await ctx.api('/api/products/id/1');
    assert.equal(product.sizes[1].quantity, 6);
    await ctx.api('/api/admin/products/1/update', { method: 'PUT', body: { ...product, title: 'Changed title', discountedPrice: 1 } });
    assert.equal((await ctx.api('/api/orders/' + order.id)).orderItems[0].product.title, 'Steam Wallet Việt Nam');
    assert.equal((await ctx.api('/api/orders/' + order.id)).totalDiscountedPrice, 950000);
});
test('cart validates quantities, option stock, missing products, and repeated additions', async () => {
    const { api } = setup();
    for (const qty of [0, -1, 1.5, 11, 'NaN']) await assert.rejects(add(api, 1, '100.000 VND', qty));
    await assert.rejects(add(api, 1, '1.000.000 VND', 1), /stock/);
    await assert.rejects(add(api, 1, '500.000 VND', 9), /stock/);
    await assert.rejects(add(api, 1, 'missing', 1), /option/);
    await assert.rejects(add(api, 999, '', 1), /not found/);
    await add(api, 1, '100.000 VND', 6);
    await assert.rejects(add(api, 1, '100.000 VND', 5), /Quantity/);
    const cart = await api('/api/cart');
    assert.equal(cart.totalItem, 6);
    await api('/api/cart_items/update/' + cart.cartItems[0].id, { method: 'PUT', body: { quantity: 2 } });
    assert.equal((await api('/api/cart')).cartItems[0].size, '100.000 VND');
});
test('checkout revalidates edited stock and empty/invalid orders without partial writes', async () => {
    const ctx = setup();
    await assert.rejects(postOrder(ctx), /empty/);
    await add(ctx.api);
    await assert.rejects(ctx.api('/api/orders', { method: 'POST', body: {} }), /every/);
    await assert.rejects(ctx.api('/api/orders', { method: 'POST', body: { ...ctx.seed.address, mobile: 'abc' } }), /phone/);
    const p = await ctx.api('/api/products/id/1');
    p.sizes[1].quantity = 1;
    await ctx.api('/api/admin/products/1/update', { method: 'PUT', body: p });
    await assert.rejects(postOrder(ctx), /stock/);
    assert.equal((await ctx.api('/api/cart')).totalItem, 2);
    assert.equal((await ctx.api('/api/orders/user')).length, 5);
});
test('order transitions reject skips and cancellation restores stock only once', async () => {
    const ctx = setup();
    await add(ctx.api);
    const order = await postOrder(ctx);
    const base = '/api/admin/orders/' + order.id;
    await assert.rejects(ctx.api(base + '/deliver', { method: 'PUT' }), /shipped/);
    await ctx.api(base + '/confirmed', { method: 'PUT' });
    await ctx.api(base + '/ship', { method: 'PUT' });
    await ctx.api(base + '/cancel', { method: 'PUT' });
    assert.equal((await ctx.api('/api/products/id/1')).sizes[1].quantity, 8);
    await assert.rejects(ctx.api(base + '/cancel', { method: 'PUT' }), /cancelled/);
    await ctx.api(base + '/delete', { method: 'DELETE' });
    assert.equal((await ctx.api('/api/products/id/1')).sizes[1].quantity, 8);
});
test('delivered orders cannot be cancelled and deletion does not restore sold stock', async () => {
    const ctx = setup();
    await add(ctx.api);
    const order = await postOrder(ctx);
    for (const action of ['confirmed', 'ship', 'deliver']) await ctx.api(`/api/admin/orders/${order.id}/${action}`, { method: 'PUT' });
    await assert.rejects(ctx.api(`/api/admin/orders/${order.id}/cancel`, { method: 'PUT' }));
    await ctx.api(`/api/admin/orders/${order.id}/delete`, { method: 'DELETE' });
    assert.equal((await ctx.api('/api/products/id/1')).sizes[1].quantity, 6);
});
test('product deletion cleans the cart and favorites without deleting order history or reusing IDs', async () => {
    const ctx = setup();
    const p = await ctx.api('/api/admin/products', { method: 'POST', body: fields });
    await add(ctx.api, p.id, '', 1);
    const order = await postOrder(ctx);
    await add(ctx.api, p.id, '', 1);
    ctx.store.favorite(p.id);
    await ctx.api(`/api/admin/products/${p.id}/delete`, { method: 'DELETE' });
    assert.equal((await ctx.api('/api/cart')).totalItem, 0);
    assert.equal(ctx.store.load().favorites.length, 0);
    assert.equal((await ctx.api('/api/orders/' + order.id)).orderItems[0].product.title, 'Test card');
    assert.ok((await ctx.api('/api/admin/products', { method: 'POST', body: fields })).id > p.id);
});
test('ratings update once per user and reviews persist without changing raw text', async () => {
    const storage = new Map(), ctx = setup(storage);
    for (const rating of [5, 2]) await ctx.api('/api/ratings/create', { method: 'POST', body: { productId: 1, rating } });
    await assert.rejects(ctx.api('/api/ratings/create', { method: 'POST', body: { productId: 1, rating: 6 } }));
    await assert.rejects(ctx.api('/api/reviews/create', { method: 'POST', body: { productId: 1, review: ' ' } }));
    await ctx.api('/api/reviews/create', { method: 'POST', body: { productId: 1, review: '<script>sample</script>' } });
    const p = await setup(storage).api('/api/products/id/1');
    assert.equal(p.ratings.length, 2);
    assert.equal(p.ratings.find(r => r.user.id === 1).rating, 2);
    assert.equal(p.reviews.at(-1).review, '<script>sample</script>');
});
test('admin validates prices, stock and duplicate options; free discounted items remain free', async () => {
    const { api } = setup();
    for (const patch of [{ discountedPrice: -1 }, { discountedPrice: 110000 }, { quantity: -1 }, { price: Infinity }, { imageUrl: 'javascript:alert(1)' }, { sizes: [{ name: 'A', quantity: 1 }, { name: 'A', quantity: 2 }] }]) {
        await assert.rejects(api('/api/admin/products', { method: 'POST', body: { ...fields, ...patch } }));
    }
    const p = await api('/api/admin/products', { method: 'POST', body: { ...fields, discountedPrice: 0 } });
    await add(api, p.id, '', 1);
    assert.equal((await api('/api/cart')).totalDiscountedPrice, 0);
});
test('storage survives page contexts, recovers corrupt JSON, and reset touches only the demo key', async () => {
    const storage = new Map([['jwt', 'real-site-token'], ['unrelated', 'keep']]);
    let ctx = setup(storage);
    await add(ctx.api);
    assert.equal((await setup(storage).api('/api/cart')).totalItem, 2);
    ctx.store.reset();
    assert.equal((await ctx.api('/api/cart')).totalItem, 0);
    assert.equal(storage.get('jwt'), 'real-site-token');
    assert.equal(storage.get('unrelated'), 'keep');
    storage.set(ctx.store.key, '{broken');
    ctx = setup(storage);
    assert.equal((await ctx.api('/api/products')).totalElements, 22);
});
test('blocked storage falls back to memory with an explicit persistence state', async () => {
    const ctx = setup(new Map(), true);
    await add(ctx.api);
    assert.equal((await ctx.api('/api/cart')).totalItem, 2);
    assert.equal(ctx.store.persistent, false);
});
test('simulated auth accepts sample profiles but never stores a password', async () => {
    const ctx = setup();
    await ctx.api('/auth/signup', { method: 'POST', body: { email: 'test@example.com', firstName: 'Tester', password: 'DO_NOT_STORE' } });
    assert.equal(ctx.store.load().profile.firstName, 'Tester');
    assert.equal(JSON.stringify(ctx.store.load()).includes('DO_NOT_STORE'), false);
});
