/* Local demonstration adapter. This copy never sends an API request. */
const ROOT = new URL('.', document.currentScript.src).href;
const DemoStore = (() => {
    const key = 'giftcard-demo:v1:' + new URL(ROOT).pathname;
    const clone = value => JSON.parse(JSON.stringify(value));
    let memory = null;
    let persistent = true;
    const valid = d => d && d.version === 1 && d.profile && d.seq &&
        ['products', 'orders', 'cart', 'favorites'].every(k => Array.isArray(d[k])) &&
        d.products.every(p => Number.isInteger(p.id) && typeof p.title === 'string' &&
            Array.isArray(p.sizes) && Array.isArray(p.ratings) && Array.isArray(p.reviews));
    function save(db) {
        const serialized = JSON.stringify(db);
        try { localStorage.setItem(key, serialized); persistent = true; }
        catch { persistent = false; }
        memory = serialized;
        window.dispatchEvent(new Event('demo:change'));
    }
    function load() {
        let raw = memory;
        if (persistent) {
            try { raw = localStorage.getItem(key); }
            catch { persistent = false; }
        }
        try { const db = JSON.parse(raw); if (valid(db)) return db; } catch {}
        const db = DemoSeed.create();
        save(db);
        return db;
    }
    function reset() { save(DemoSeed.create()); }
    function favorite(id) {
        const db = load();
        id = Number(id);
        if (!db.products.some(p => p.id === id)) return false;
        const active = !db.favorites.includes(id);
        db.favorites = active ? [...db.favorites, id] : db.favorites.filter(x => x !== id);
        save(db);
        return active;
    }
    return { key, load, save, reset, favorite, clone, get persistent() { return persistent; } };
})();
const Auth = {
    isLoggedIn: () => true, isAdmin: () => true,
    emailFromToken: () => DemoStore.load().profile.email,
    getToken: () => 'local-demo', setToken() {}, clear() {}
};
function demoOption(product, size = '') {
    const variant = product.sizes.length ? product.sizes.find(s => s.name === size) : product;
    if (!variant || (!product.sizes.length && size)) throw new Error('This option is no longer available. Remove it from the cart and choose another option.');
    return { price: variant.price ?? product.price,
        discountedPrice: variant.discountedPrice ?? product.discountedPrice ?? product.price,
        quantity: Math.min(product.quantity, variant.quantity) };
}
async function apiFetch(path, options = {}) {
    return DemoStore.clone(demoApi(path, options));
}
function demoApi(path, options = {}) {
    const method = (options.method || 'GET').toUpperCase();
    const body = typeof options.body === 'string' ? JSON.parse(options.body) : (options.body || {});
    const [pathname, query = ''] = path.split('?');
    const q = new URLSearchParams(query);
    const db = DemoStore.load();
    const fail = (status, message) => { const err = new Error(message); err.status = status; throw err; };
    const save = result => { DemoStore.save(db); return result; };
    const next = key => (db.seq[key] = (db.seq[key] || 0) + 1);
    const prod = id => db.products.find(p => p.id === Number(id)) || fail(404, 'Product not found. It may have been deleted in the demo.');
    const ord = id => db.orders.find(o => o.id === Number(id)) || fail(404, 'Order not found.');
    const integer = (value, min, max, label) => {
        const n = Number(value);
        if (!Number.isSafeInteger(n) || n < min || n > max) fail(400, `${label} must be a whole number from ${min} to ${max}.`);
        return n;
    };
    const validateQty = (p, size, quantity, excludingId) => {
        integer(quantity, 1, 10, 'Quantity');
        const option = demoOption(p, size);
        const others = db.cart.filter(c => c.productId === p.id && c.id !== excludingId);
        const same = others.filter(c => c.size === size).reduce((s, c) => s + c.quantity, 0);
        if (quantity + same > option.quantity || quantity + others.reduce((s, c) => s + c.quantity, 0) > p.quantity) {
            fail(400, 'Not enough stock for this quantity. Reduce the quantity or choose another option.');
        }
    };
    const cartOut = () => {
        const cartItems = db.cart.map(c => {
            const p = prod(c.productId);
            const option = demoOption(p, c.size);
            return { id: c.id, product: p, size: c.size, quantity: c.quantity, userId: 1,
                price: option.price * c.quantity, discountedPrice: option.discountedPrice * c.quantity };
        });
        const totalPrice = cartItems.reduce((s, i) => s + i.price, 0);
        const totalDiscountedPrice = cartItems.reduce((s, i) => s + i.discountedPrice, 0);
        return { id: 1, cartItems, totalPrice, totalDiscountedPrice, discount: totalPrice - totalDiscountedPrice,
            totalItem: cartItems.reduce((s, i) => s + i.quantity, 0) };
    };
    function restoreStock(order) {
        if (!order.inventoryReserved) return;
        for (const item of order.orderItems) {
            const p = db.products.find(p => p.id === item.product.id);
            if (!p) continue;
            const variant = p.sizes.find(s => s.name === item.size);
            if (p.sizes.length && !variant) continue;
            p.quantity += item.quantity;
            if (variant) variant.quantity += item.quantity;
        }
        order.inventoryReserved = false;
    }
    function productFields(input) {
        const title = String(input.title || '').trim();
        if (!title || title.length > 150) fail(400, 'Use a title between 1 and 150 characters.');
        const price = integer(input.price, 1, 1000000000, 'Price');
        const discountedPrice = integer(input.discountedPrice ?? price, 0, price, 'Discounted price');
        const sizes = (input.sizes || input.size || []).map(s => {
            const name = String(s.name || '').trim();
            if (!name || name.length > 80) fail(400, 'Each option needs a name of up to 80 characters.');
            const optionPrice = integer(s.price ?? price, 1, 1000000000, 'Option price');
            return { name, quantity: integer(s.quantity, 0, 1000000, 'Option stock'), price: optionPrice,
                discountedPrice: integer(s.discountedPrice ?? (s.price == null ? discountedPrice : optionPrice), 0, optionPrice, 'Option discounted price') };
        });
        if (new Set(sizes.map(s => s.name)).size !== sizes.length) fail(400, 'Option names must be unique.');
        const imageUrl = String(input.imageUrl || 'product_images/testing.png').trim();
        if (/^(?:[a-z]+:|\/\/)/i.test(imageUrl) && !/^https?:\/\//i.test(imageUrl)) fail(400, 'Use a local image path or an http(s) image URL.');
        return { title, description: String(input.description || '').slice(0, 5000), brand: String(input.brand || ''), color: String(input.color || ''),
            imageUrl, price, discountedPrice, discountedPercent: Math.round((1 - discountedPrice / price) * 100), sizes,
            quantity: sizes.length ? sizes.reduce((s, v) => s + v.quantity, 0) : integer(input.quantity ?? 0, 0, 1000000, 'Stock') };
    }
    let r;
    if (method === 'POST' && /^\/auth\/(login|signup)$/.test(pathname)) {
        if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(body.email || '')) fail(400, 'Enter a valid sample email.');
        db.profile.email = String(body.email).slice(0, 150);
        if (body.firstName) db.profile.firstName = String(body.firstName).trim().slice(0, 60);
        if (body.lastName) db.profile.lastName = String(body.lastName).trim().slice(0, 60);
        return save({ jwt: 'local-demo', message: 'Demo profile updated; no real account was created.' });
    }
    if (method === 'GET' && pathname === '/api/users/profile') return db.profile;
    if (method === 'GET' && pathname === '/api/products') {
        let list = [...db.products];
        const keyword = (q.get('q') || '').trim().toLowerCase();
        if (keyword) list = list.filter(p => p.title.toLowerCase().includes(keyword));
        if (q.get('category')) list = list.filter(p => p.category.name === q.get('category'));
        if (q.has('minPrice')) list = list.filter(p => p.discountedPrice >= Number(q.get('minPrice')));
        if (q.has('maxPrice')) list = list.filter(p => p.discountedPrice <= Number(q.get('maxPrice')));
        if (q.get('sort') === 'price_low') list.sort((a, b) => a.discountedPrice - b.discountedPrice);
        if (q.get('sort') === 'price_high') list.sort((a, b) => b.discountedPrice - a.discountedPrice);
        const size = integer(q.get('pageSize') || 1000, 1, 10000, 'Page size');
        const page = integer(q.get('pageNumber') || 0, 0, 1000000, 'Page number');
        return { content: list.slice(page * size, (page + 1) * size), totalElements: list.length, totalPages: Math.ceil(list.length / size), number: page };
    }
    if (method === 'GET' && (r = pathname.match(/^\/api\/products\/id\/(\d+)$/))) return prod(r[1]);
    if (method === 'GET' && (r = pathname.match(/^\/api\/(reviews|ratings)\/product\/(\d+)$/))) return prod(r[2])[r[1]];
    if (method === 'POST' && pathname === '/api/ratings/create') {
        const p = prod(body.productId);
        const rating = integer(body.rating, 1, 5, 'Rating');
        const mine = p.ratings.find(r => r.user.id === 1);
        if (mine) mine.rating = rating;
        else p.ratings.push({ id: next('rating'), user: db.profile, rating });
        p.numRatings = p.ratings.length;
        return save({ rating });
    }
    if (method === 'POST' && pathname === '/api/reviews/create') {
        const p = prod(body.productId);
        const review = String(body.review || '').trim();
        if (!review || review.length > 2000) fail(400, 'Write a review of 1–2000 characters.');
        const item = { id: next('review'), user: db.profile, review, createdAt: new Date().toISOString() };
        p.reviews.push(item);
        return save(item);
    }
    if (method === 'GET' && pathname === '/api/cart') return cartOut();
    if (method === 'PUT' && pathname === '/api/cart/add') {
        const p = prod(body.productId);
        const size = String(body.size || '');
        const same = db.cart.find(c => c.productId === p.id && c.size === size);
        const quantity = integer(body.quantity ?? 1, 1, 10, 'Quantity') + (same?.quantity || 0);
        validateQty(p, size, quantity, same?.id);
        if (same) same.quantity = quantity;
        else db.cart.push({ id: next('cart'), productId: p.id, size, quantity });
        return save({ status: true });
    }
    if (method === 'PUT' && (r = pathname.match(/^\/api\/cart_items\/update\/(\d+)$/))) {
        const c = db.cart.find(c => c.id === Number(r[1])) || fail(404, 'Cart item not found.');
        const quantity = integer(body.quantity, 1, 10, 'Quantity');
        const size = body.size ?? c.size;
        if (db.cart.some(x => x.id !== c.id && x.productId === c.productId && x.size === size)) fail(400, 'This option is already in your cart.');
        validateQty(prod(c.productId), size, quantity, c.id);
        Object.assign(c, { quantity, size });
        return save(c);
    }
    if (method === 'DELETE' && (r = pathname.match(/^\/api\/cart_items\/delete\/(\d+)$/))) {
        db.cart = db.cart.filter(c => c.id !== Number(r[1]));
        return save({ status: true });
    }
    if (method === 'POST' && pathname === '/api/orders') {
        if (!db.cart.length) fail(400, 'Your cart is empty.');
        const address = {};
        for (const field of Object.keys(DemoSeed.address)) {
            address[field] = String(body[field] || '').trim().slice(0, 200);
            if (!address[field]) fail(400, 'Please fill in every address field.');
        }
        if (!/^[+\d][\d\s()-]{6,19}$/.test(address.mobile)) fail(400, 'Enter a valid sample phone number.');
        for (const c of db.cart) validateQty(prod(c.productId), c.size, c.quantity, c.id);
        const cart = cartOut();
        const order = { id: next('order'), orderStatus: 'PENDING', user: DemoStore.clone(db.profile), shippingAddress: address,
            orderItems: DemoStore.clone(cart.cartItems).map(i => ({ ...i, id: next('orderitem') })), orderDate: new Date().toISOString(),
            totalPrice: cart.totalPrice, totalDiscountedPrice: cart.totalDiscountedPrice, totalItem: cart.totalItem, discount: cart.discount,
            paymenDetails: { status: 'SIMULATED' }, inventoryReserved: true };
        for (const c of db.cart) {
            const p = prod(c.productId);
            p.quantity -= c.quantity;
            const variant = p.sizes.find(s => s.name === c.size);
            if (variant) variant.quantity -= c.quantity;
        }
        db.orders.push(order);
        db.cart = [];
        return save(order);
    }
    if (method === 'GET' && ['/api/orders/user', '/api/admin/orders'].includes(pathname)) return db.orders;
    if (method === 'GET' && (r = pathname.match(/^\/api\/orders\/(\d+)$/))) return ord(r[1]);
    if (method === 'PUT' && (r = pathname.match(/^\/api\/admin\/orders\/(\d+)\/(confirmed|ship|deliver|cancel)$/))) {
        const o = ord(r[1]);
        const transitions = { confirmed: ['PENDING', 'CONFIRMED'], ship: ['CONFIRMED', 'SHIPPED'], deliver: ['SHIPPED', 'DELIVERED'] };
        if (r[2] === 'cancel') {
            if (!['PENDING', 'CONFIRMED', 'SHIPPED'].includes(o.orderStatus)) fail(400, 'This order can no longer be cancelled.');
            restoreStock(o);
            o.orderStatus = 'CANCELLED';
            o.paymenDetails.status = 'CANCELLED (DEMO)';
        } else {
            const [from, to] = transitions[r[2]];
            if (o.orderStatus !== from) fail(400, `Only ${from.toLowerCase()} orders can move to ${to.toLowerCase()}.`);
            o.orderStatus = to;
        }
        return save(o);
    }
    if (method === 'DELETE' && (r = pathname.match(/^\/api\/admin\/orders\/(\d+)\/delete$/))) {
        const o = ord(r[1]);
        if (o.orderStatus !== 'DELIVERED') restoreStock(o);
        db.orders = db.orders.filter(o => o.id !== Number(r[1]));
        return save({ status: true });
    }
    if (method === 'GET' && pathname === '/api/admin/products/all') return db.products;
    if (method === 'POST' && pathname === '/api/admin/products') {
        const fields = productFields(body);
        const category = String(body.thirdLevelCategory || '').trim();
        if (!category) fail(400, 'A category is required.');
        const p = { ...fields, id: next('product'), category: { name: category }, ratings: [], reviews: [], numRatings: 0 };
        db.products.push(p);
        return save(p);
    }
    if (method === 'PUT' && (r = pathname.match(/^\/api\/admin\/products\/(\d+)\/update$/))) {
        const p = prod(r[1]);
        Object.assign(p, productFields({ ...p, ...body }));
        if (String(body.thirdLevelCategory || '').trim()) p.category.name = body.thirdLevelCategory.trim();
        db.cart = db.cart.filter(c => c.productId !== p.id || (p.sizes.length ? p.sizes.some(s => s.name === c.size) : !c.size));
        return save(p);
    }
    if (method === 'DELETE' && (r = pathname.match(/^\/api\/admin\/products\/(\d+)\/delete$/))) {
        const id = prod(r[1]).id;
        db.products = db.products.filter(p => p.id !== id);
        db.cart = db.cart.filter(c => c.productId !== id);
        db.favorites = db.favorites.filter(x => x !== id);
        return save({ status: true });
    }
    fail(404, `No demo route for ${method} ${pathname}.`);
}
