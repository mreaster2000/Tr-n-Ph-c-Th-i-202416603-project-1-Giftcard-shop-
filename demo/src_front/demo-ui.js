const DemoUI = (() => {
    const escape = value => String(value ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
    const money = value => new Intl.NumberFormat('vi-VN').format(Number(value) || 0) + '₫';
    const image = value => {
        if (!value) return ROOT + 'product_images/testing.png';
        if (/^https?:\/\//i.test(value)) return value;
        return new URL(value.includes('/') ? value : 'product_images/' + value, ROOT).href;
    };
    function notify(message) {
        let box = document.getElementById('demo-toast');
        if (!box) {
            box = document.createElement('div');
            box.id = 'demo-toast';
            box.setAttribute('role', 'status');
            document.body.append(box);
        }
        box.textContent = message;
        box.classList.add('show');
        clearTimeout(notify.timer);
        notify.timer = setTimeout(() => box.classList.remove('show'), 3500);
    }
    function refresh() {
        const db = DemoStore.load();
        const count = db.cart.reduce((sum, c) => sum + c.quantity, 0);
        const badge = document.getElementById('demo-cart-count');
        if (badge) { badge.textContent = count; badge.hidden = !count; }
        const storage = document.getElementById('demo-storage');
        if (storage) storage.textContent = DemoStore.persistent ? 'Changes saved in this browser' : 'Storage unavailable — changes last only on this page';
    }
    document.addEventListener('DOMContentLoaded', () => {
        DemoStore.load();
        const bar = document.createElement('aside');
        bar.className = 'demo-bar';
        bar.setAttribute('aria-label', 'Demo controls');
        bar.innerHTML = `<div><strong>FRONTEND DEMO</strong><span>No login · No real payments</span><small id="demo-storage"></small></div>
            <div class="demo-bar-actions"><a href="${ROOT}site.html">Store</a><a href="${ROOT}admin.html">Admin</a><button type="button" id="demo-reset">Reset demo</button></div>`;
        document.body.prepend(bar);
        document.getElementById('demo-reset').addEventListener('click', () => {
            if (confirm('Reset this demo’s products, cart, orders, reviews and favorites to the sample data?')) {
                DemoStore.reset();
                location.href = ROOT + 'site.html';
            }
        });
        const cart = document.querySelector('[aria-label="Cart"]');
        if (cart) {
            cart.insertAdjacentHTML('beforeend', '<span id="demo-cart-count" hidden></span>');
            cart.addEventListener('click', () => { location.href = ROOT + 'cart.html'; });
        }
        const balance = document.querySelector('[aria-label="Balance"]');
        if (balance) {
            balance.setAttribute('aria-label', 'Demo payment information');
            balance.title = 'All payments are simulated';
            balance.addEventListener('click', () => notify('Checkout is simulated. No money is charged and no real gift code is issued.'));
        }
        document.querySelector('.avatar-btn')?.addEventListener('click', () => { location.href = ROOT + 'auth.html'; });
        const search = document.querySelector('.search-box input');
        if (search) {
            search.setAttribute('aria-label', 'Search gift cards');
            search.addEventListener('keydown', e => {
                if (e.key === 'Enter') {
                    e.preventDefault();
                    location.href = ROOT + 'site.html?q=' + encodeURIComponent(search.value) + '#featured';
                }
            });
        }
        document.querySelectorAll('.social-icons a[href="#"], .social-links a[href="#"], .footer a[href="#"]').forEach(a => {
            a.removeAttribute('href');
            a.title = 'Decorative social icon in this demo';
            a.setAttribute('aria-hidden', 'true');
        });
        refresh();
        window.addEventListener('demo:change', refresh);
        window.addEventListener('storage', e => { if (e.key === DemoStore.key) refresh(); });
    });
    return { escape, money, image, notify };
})();
