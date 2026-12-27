/*
 * Shared browser API client.
 * Load config.js immediately before this file on every page.
 * Provides: apiFetch(), Auth, ROOT and renderAuthNav().
 */
(function initialiseApiClient() {
    'use strict';

    const scriptUrl = document.currentScript && document.currentScript.src
        ? document.currentScript.src
        : window.location.href;
    const ROOT = new URL('.', scriptUrl).href;
    const configuredBase = String((window.APP_CONFIG && window.APP_CONFIG.API_BASE) || '').trim();
    const localHosts = new Set(['localhost', '127.0.0.1', '::1']);
    const isLocal = window.location.protocol === 'file:' || localHosts.has(window.location.hostname);
    const defaultBase = isLocal ? 'http://localhost:5432' : window.location.origin;
    const API_BASE = (configuredBase || defaultBase).replace(/\/+$/, '');
    const TOKEN_KEY = 'jwt';

    window.ROOT = ROOT;
    window.API_BASE = API_BASE;

    function readClaims(token) {
        if (!token) return null;
        try {
            const parts = token.split('.');
            if (parts.length < 2) return null;
            const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
            const padded = base64 + '='.repeat((4 - (base64.length % 4)) % 4);
            const binary = window.atob(padded);
            const bytes = Array.from(binary, character => '%' + character.charCodeAt(0).toString(16).padStart(2, '0')).join('');
            return JSON.parse(decodeURIComponent(bytes));
        } catch (error) {
            console.warn('Could not decode the login token:', error);
            return null;
        }
    }

    const Auth = {
        getToken() {
            try { return window.localStorage.getItem(TOKEN_KEY); }
            catch { return null; }
        },
        setToken(token) {
            if (typeof token !== 'string' || !token.trim()) {
                throw new Error('The server returned an empty login token.');
            }
            try { window.localStorage.setItem(TOKEN_KEY, token); }
            catch { throw new Error('Your browser could not save the login token. Check its storage settings.'); }
        },
        clear() {
            try { window.localStorage.removeItem(TOKEN_KEY); } catch { /* storage can be disabled */ }
        },
        claims() {
            return readClaims(this.getToken());
        },
        isLoggedIn() {
            const token = this.getToken();
            if (!token) return false;
            const claims = readClaims(token);
            if (!claims) return false;
            const expiry = Number(claims.exp);
            if (Number.isFinite(expiry) && expiry > 0 && expiry * 1000 <= Date.now()) {
                this.clear();
                return false;
            }
            return true;
        },
        emailFromToken() {
            const claims = this.claims();
            return claims ? String(claims.email || claims.sub || '') : '';
        },
        isAdmin() {
            const claims = this.claims();
            if (!claims) return false;
            const raw = claims.authorities || claims.roles || claims.role || [];
            const values = Array.isArray(raw) ? raw : String(raw).split(',');
            return values.some(value => {
                const role = typeof value === 'object' && value !== null
                    ? (value.authority || value.name || value.role || '')
                    : value;
                return String(role).trim().toUpperCase() === 'ROLE_ADMIN' || String(role).trim().toUpperCase() === 'ADMIN';
            });
        }
    };

    window.Auth = Auth;

    async function apiFetch(path, options = {}) {
        if (typeof path !== 'string' || !path.trim()) {
            throw new TypeError('apiFetch requires a non-empty API path.');
        }

        const normalizedPath = path.startsWith('/') ? path : '/' + path;
        const url = /^https?:\/\//i.test(path) ? path : API_BASE + normalizedPath;
        const headers = new Headers(options.headers || {});
        if (!headers.has('Accept')) headers.set('Accept', 'application/json');

        let body = options.body;
        const isFormData = typeof FormData !== 'undefined' && body instanceof FormData;
        const isBlob = typeof Blob !== 'undefined' && body instanceof Blob;
        const isSearchParams = typeof URLSearchParams !== 'undefined' && body instanceof URLSearchParams;
        if (body !== undefined && body !== null && typeof body === 'object' && !isFormData && !isBlob && !isSearchParams) {
            body = JSON.stringify(body);
            if (!headers.has('Content-Type')) headers.set('Content-Type', 'application/json');
        }

        const token = Auth.getToken();
        const isAuthRequest = /^\/?auth\//i.test(path);
        if (token && Auth.isLoggedIn() && !isAuthRequest && !headers.has('Authorization')) {
            headers.set('Authorization', 'Bearer ' + token);
        }

        let response;
        try {
            response = await window.fetch(url, { ...options, headers, body });
        } catch (networkError) {
            const detail = networkError && networkError.message ? ' (' + networkError.message + ')' : '';
            throw new Error(
                'Could not reach the backend at ' + API_BASE + '. Check that the backend is running and that its CORS settings allow this frontend.' + detail
            );
        }

        const raw = response.status === 204 ? '' : await response.text();
        let data = null;
        if (raw) {
            try { data = JSON.parse(raw); }
            catch { data = raw; }
        }

        if (response.status === 401) Auth.clear();
        if (!response.ok) {
            const message = typeof data === 'string'
                ? data
                : (data && (data.message || data.error || data.detail)) || ('Request failed (' + response.status + ')');
            const error = new Error(String(message));
            error.status = response.status;
            error.data = data;
            throw error;
        }
        return data;
    }

    window.apiFetch = apiFetch;

    function renderAuthNav() {
        const actions = document.querySelector('.nav-actions');
        const avatar = document.querySelector('.avatar-btn');
        if (!actions || !avatar || actions.dataset.authNavReady === 'true') return;
        actions.dataset.authNavReady = 'true';

        // Ensure every page navbar has Catalog & Guide links cleanly
        const navUl = document.querySelector('.navbar nav ul');
        if (navUl) {
            if (!navUl.querySelector('a[href*="Catalog.html"]')) {
                const homeLi = navUl.querySelector('li');
                const catLi = document.createElement('li');
                catLi.innerHTML = `<a href="${ROOT}Catalog.html">Catalog</a>`;
                if (homeLi) homeLi.after(catLi); else navUl.prepend(catLi);
            }
            if (!navUl.querySelector('a[href*="Guide.html"]')) {
                const adminLink = navUl.querySelector('a[href$="Admin.html"], a[href$="admin.html"]');
                const guideLi = document.createElement('li');
                guideLi.innerHTML = `<a href="${ROOT}Guide.html">Guide</a>`;
                if (adminLink && adminLink.closest('li')) {
                    adminLink.closest('li').before(guideLi);
                } else {
                    navUl.appendChild(guideLi);
                }
            }
        }

        const cartButton = document.querySelector('.icon-btn[aria-label="Cart"]');
        if (cartButton) {
            cartButton.title = 'Shopping Cart';
            cartButton.addEventListener('click', () => { window.location.href = ROOT + 'Cart.html'; });
        }

        const balanceButton = document.querySelector('.icon-btn[aria-label="Balance"]');
        if (balanceButton) {
            balanceButton.title = 'Store Wallet & Top-Up';
            balanceButton.addEventListener('click', () => { window.location.href = ROOT + 'Wallet.html'; });
        }

        // Wire search box Enter -> Catalog.html?q=... on pages without custom live search
        const searchInput = document.querySelector('.search-box input');
        if (searchInput && !searchInput.dataset.searchWired) {
            searchInput.dataset.searchWired = 'true';
            searchInput.addEventListener('keydown', e => {
                if (e.key === 'Enter') {
                    const q = searchInput.value.trim();
                    const isCatalog = /Catalog\.html$/i.test(window.location.pathname);
                    if (!isCatalog) {
                        e.preventDefault();
                        window.location.href = ROOT + 'Catalog.html' + (q ? '?q=' + encodeURIComponent(q) : '');
                    }
                }
            });
        }

        if (!Auth.isAdmin()) {
            document.querySelectorAll('nav a[href$="Admin.html"], nav a[href$="admin.html"]').forEach(link => {
                const item = link.closest('li');
                if (item) item.hidden = true;
            });
        }

        if (!document.getElementById('shared-auth-nav-style')) {
            const style = document.createElement('style');
            style.id = 'shared-auth-nav-style';
            style.textContent = `
                .nav-cart-wrap{position:relative;display:inline-flex;}
                .nav-cart-badge{position:absolute;top:-5px;right:-5px;min-width:18px;height:18px;padding:0 5px;
                    border-radius:999px;background:#ff523b;color:#fff;font-size:11px;font-weight:700;
                    display:inline-flex;align-items:center;justify-content:center;pointer-events:none;
                    box-shadow:0 2px 8px rgba(255,82,59,.45);}
                .nav-wallet-chip{display:inline-flex;align-items:center;gap:6px;padding:6px 12px;border-radius:999px;
                    background:rgba(255,193,7,.14);border:1px solid rgba(255,193,7,.35);color:#ffd54f;
                    font-size:12px;font-weight:600;text-decoration:none;white-space:nowrap;transition:background .2s;}
                .nav-wallet-chip:hover{background:rgba(255,193,7,.26);color:#fff;}
                .nav-user-menu{position:relative;display:inline-flex;align-items:center;}
                .nav-user-trigger{display:inline-flex;align-items:center;gap:8px;padding:4px 12px 4px 4px;
                    border-radius:999px;border:1px solid rgba(255,255,255,.18);background:rgba(255,255,255,.07);
                    color:#fff;font-family:inherit;font-size:13px;font-weight:600;cursor:pointer;transition:all .2s;}
                .nav-user-trigger:hover,.nav-user-menu.open .nav-user-trigger{
                    background:rgba(255,255,255,.15);border-color:rgba(255,255,255,.35);}
                .nav-user-trigger .avatar-btn{pointer-events:none;width:32px;height:32px;}
                .nav-user-caret{transition:transform .2s;opacity:.8;}
                .nav-user-menu.open .nav-user-caret{transform:rotate(180deg);}
                .user-popover{position:absolute;top:calc(100% + 12px);right:0;width:348px;max-width:92vw;
                    background:#15113a;border:1px solid rgba(132,126,255,.32);border-radius:18px;
                    box-shadow:0 18px 48px rgba(5,4,22,.65);padding:16px;z-index:9999;color:#eef0ff;
                    opacity:0;transform:translateY(-6px);pointer-events:none;transition:opacity .16s ease,transform .16s ease;}
                .nav-user-menu.open .user-popover{opacity:1;transform:translateY(0);pointer-events:auto;}
                .up-head{display:flex;align-items:center;justify-content:space-between;gap:12px;
                    padding-bottom:14px;border-bottom:1px solid rgba(255,255,255,.1);}
                .up-bal-label{font-size:11px;color:#9d99c9;display:block;margin-bottom:3px;}
                .up-bal-val{display:inline-flex;align-items:center;gap:6px;font-size:16px;font-weight:700;color:#ffc107;}
                .up-bal-coin{display:inline-flex;align-items:center;justify-content:center;width:20px;height:20px;
                    border-radius:50%;background:linear-gradient(135deg,#ffd54f,#f59e0b);color:#5c3700;font-size:11px;font-weight:800;}
                .up-email{font-size:11px;color:#8e8ab8;margin-top:3px;max-width:195px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;}
                .up-topup{padding:8px 16px;border-radius:999px;background:#3b82f6;color:#fff;font-size:12.5px;
                    font-weight:700;text-decoration:none;white-space:nowrap;transition:background .2s;}
                .up-topup:hover{background:#2563eb;color:#fff;}
                .up-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:6px 8px;padding:12px 0;}
                .up-item{display:flex;align-items:center;gap:9px;padding:9px 10px;border-radius:11px;
                    color:#e8e6ff;text-decoration:none;font-size:13px;font-weight:500;background:transparent;
                    border:none;font-family:inherit;cursor:pointer;text-align:left;width:100%;transition:background .15s,color .15s;}
                .up-item:hover{background:rgba(255,255,255,.09);color:#fff;}
                .up-item svg{flex-shrink:0;opacity:.88;color:#a5a1e6;}
                .up-item:hover svg{color:#ff7866;}
                .up-item.danger{color:#ff8a7a;}
                .up-item.danger svg{color:#ff8a7a;}
                .up-item.danger:hover{background:rgba(255,82,59,.16);color:#ffb3a8;}
                .up-foot{display:flex;align-items:center;justify-content:space-between;gap:8px;
                    padding-top:10px;border-top:1px solid rgba(255,255,255,.1);}
                .up-admin-link{display:inline-flex;align-items:center;gap:6px;padding:6px 12px;border-radius:999px;
                    background:rgba(255,82,59,.15);border:1px solid rgba(255,82,59,.35);color:#ff9b8e;
                    font-size:12px;font-weight:600;text-decoration:none;}
                .up-admin-link:hover{background:#ff523b;color:#fff;}
                @media (max-width:600px){.user-popover{width:300px;right:-8px;}}`;
            document.head.appendChild(style);
        }

        if (!Auth.isLoggedIn()) {
            avatar.title = 'Log in / Sign up';
            avatar.addEventListener('click', () => { window.location.href = ROOT + 'Auth.html'; });
            return;
        }

        const email = Auth.emailFromToken() || 'Account';
        const shortName = email.split('@')[0];

        // Wrap avatar into an account dropdown trigger + 2-column popover
        const menu = document.createElement('div');
        menu.className = 'nav-user-menu';

        const trigger = document.createElement('button');
        trigger.type = 'button';
        trigger.className = 'nav-user-trigger';
        trigger.setAttribute('aria-haspopup', 'menu');
        trigger.setAttribute('aria-expanded', 'false');
        trigger.setAttribute('aria-label', 'Account menu');

        avatar.replaceWith(menu);
        trigger.appendChild(avatar);

        const nameSpan = document.createElement('span');
        nameSpan.textContent = shortName;
        trigger.appendChild(nameSpan);

        const caret = document.createElement('span');
        caret.className = 'nav-user-caret';
        caret.innerHTML = '<svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><polyline points="6 9 12 15 18 9"/></svg>';
        trigger.appendChild(caret);

        const pop = document.createElement('div');
        pop.className = 'user-popover';
        pop.setAttribute('role', 'menu');
        pop.innerHTML = `
            <div class="up-head">
                <div>
                    <span class="up-bal-label">Store Balance</span>
                    <span class="up-bal-val"><span class="up-bal-coin">&#9733;</span><span id="up-bal-text">0&#8363;</span></span>
                    <div class="up-email" title="${email.replace(/"/g, '&quot;')}">${email.replace(/</g, '&lt;')}</div>
                </div>
                <a class="up-topup" href="${ROOT}Wallet.html">Top Up</a>
            </div>
            <div class="up-grid">
                <a class="up-item" href="${ROOT}Profile.html#account" role="menuitem">
                    <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="8" r="4"/><path d="M4 21c0-4 3.5-7 8-7s8 3 8 7"/></svg>
                    <span>My Account</span>
                </a>
                <a class="up-item" href="${ROOT}Wallet.html" role="menuitem">
                    <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="9"/><path d="M14.5 9.5c-.5-1-1.5-1.5-2.5-1.5-1.4 0-2.5.8-2.5 2s1 1.8 2.5 2 2.5.8 2.5 2-1.1 2-2.5 2c-1 0-2-.5-2.5-1.5M12 6v2M12 16v2"/></svg>
                    <span>Top Up</span>
                </a>
                <a class="up-item" href="${ROOT}Profile.html#vault" role="menuitem">
                    <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="7" width="18" height="13" rx="2"/><path d="M3 11h18M9 11v4"/></svg>
                    <span>Key Vault</span>
                </a>
                <a class="up-item" href="${ROOT}Profile.html#vouchers" role="menuitem">
                    <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 12v8a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2v-8"/><rect x="2" y="7" width="20" height="5" rx="1"/><path d="M12 22V7"/></svg>
                    <span>Voucher Wallet</span>
                </a>
                <a class="up-item" href="${ROOT}Profile.html#transactions" role="menuitem">
                    <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="8" y1="13" x2="16" y2="13"/><line x1="8" y1="17" x2="13" y2="17"/></svg>
                    <span>Transactions</span>
                </a>
                <a class="up-item" href="${ROOT}Orders.html" role="menuitem">
                    <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><path d="M6 2L3 6v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6l-3-4z"/><line x1="3" y1="6" x2="21" y2="6"/><path d="M16 10a4 4 0 0 1-8 0"/></svg>
                    <span>My Orders</span>
                </a>
                <a class="up-item" href="${ROOT}Profile.html#wishlist" role="menuitem">
                    <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z"/></svg>
                    <span>Wishlist</span>
                </a>
                <a class="up-item" href="${ROOT}Profile.html#security" role="menuitem">
                    <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="11" width="18" height="11" rx="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>
                    <span>Security</span>
                </a>
            </div>
            <div class="up-foot">
                ${Auth.isAdmin() ? `<a class="up-admin-link" href="${ROOT}Admin.html">Admin Panel</a>` : `<a class="up-item" href="${ROOT}Guide.html" style="width:auto;padding:6px 10px;font-size:12px;">Redeem Guide</a>`}
                <button type="button" class="up-item danger" id="up-logout-btn" style="width:auto;padding:7px 12px;">
                    <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><polyline points="16 17 21 12 16 7"/><line x1="21" y1="12" x2="9" y2="12"/></svg>
                    <span>Log out</span>
                </button>
            </div>`;

        menu.append(trigger, pop);

        const setOpen = open => {
            menu.classList.toggle('open', open);
            trigger.setAttribute('aria-expanded', open ? 'true' : 'false');
        };
        trigger.addEventListener('click', e => {
            e.stopPropagation();
            setOpen(!menu.classList.contains('open'));
        });
        pop.addEventListener('click', e => {
            if (e.target.closest('a')) setOpen(false);
        });
        document.addEventListener('click', e => {
            if (!menu.contains(e.target)) setOpen(false);
        });
        document.addEventListener('keydown', e => {
            if (e.key === 'Escape') setOpen(false);
        });
        const logoutBtn = pop.querySelector('#up-logout-btn');
        if (logoutBtn) {
            logoutBtn.addEventListener('click', () => {
                Auth.clear();
                window.location.href = ROOT + 'site.html';
            });
        }

        // Sync live wallet balance into both navbar pill and user popover
        apiFetch('/api/wallet').then(w => {
            if (!w || typeof w.balance !== 'number') return;
            const formatted = new Intl.NumberFormat('vi-VN').format(w.balance) + '₫';
            const popBal = pop.querySelector('#up-bal-text');
            if (popBal) popBal.textContent = formatted;
            if (balanceButton) {
                const chip = document.createElement('a');
                chip.className = 'nav-wallet-chip';
                chip.href = ROOT + 'Wallet.html';
                chip.title = 'Store Wallet Balance — click to top up';
                chip.textContent = formatted;
                balanceButton.replaceWith(chip);
            }
        }).catch(() => { /* keep coin button */ });

        // Show live cart item count badge on the Cart button
        if (cartButton) {
            updateCartBadge(false);
        }
    }

    function ensureCartBadgeWrap() {
        const cartButton = document.querySelector('.icon-btn[aria-label="Cart"]');
        if (!cartButton) return null;
        let wrap = cartButton.closest('.nav-cart-wrap');
        if (!wrap) {
            wrap = document.createElement('span');
            wrap.className = 'nav-cart-wrap';
            cartButton.replaceWith(wrap);
            wrap.appendChild(cartButton);
        }
        return wrap;
    }

    async function updateCartBadge(pulse) {
        if (!Auth.isLoggedIn()) return;
        const wrap = ensureCartBadgeWrap();
        if (!wrap) return;
        try {
            const cart = await apiFetch('/api/cart');
            const count = Number(cart && cart.totalItem) || (Array.isArray(cart && cart.cartItems)
                ? cart.cartItems.reduce((s, i) => s + (Number(i.quantity) || 0), 0) : 0);
            let badge = wrap.querySelector('.nav-cart-badge');
            if (count > 0) {
                if (!badge) {
                    badge = document.createElement('span');
                    badge.className = 'nav-cart-badge';
                    wrap.appendChild(badge);
                }
                badge.textContent = count > 99 ? '99+' : String(count);
                if (pulse) {
                    badge.classList.remove('pop');
                    void badge.offsetWidth;
                    badge.classList.add('pop');
                }
            } else if (badge) {
                badge.remove();
            }
        } catch { /* ignore when cart cannot be read */ }
    }

    // Shared UI polish helpers: toast, scroll reveals, staggered entrances, progress bar & back-to-top
    let revealObserver = null;
    function getRevealObserver() {
        if (revealObserver || typeof IntersectionObserver === 'undefined') return revealObserver;
        revealObserver = new IntersectionObserver(entries => {
            entries.forEach(entry => {
                if (entry.isIntersecting) {
                    entry.target.classList.add('is-visible');
                    revealObserver.unobserve(entry.target);
                }
            });
        }, { threshold: 0.08, rootMargin: '0px 0px -24px 0px' });
        return revealObserver;
    }

    function observeReveals(root) {
        const nodes = (root || document).querySelectorAll('.reveal:not(.is-visible)');
        if (!nodes.length) return;
        const reduced = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
        const obs = reduced ? null : getRevealObserver();
        nodes.forEach(node => {
            if (!obs) {
                node.classList.add('is-visible');
            } else {
                obs.observe(node);
            }
        });
    }

    function stagger(container, selector) {
        if (!container) return;
        const items = selector ? container.querySelectorAll(selector) : container.children;
        Array.from(items).forEach((el, idx) => {
            el.style.setProperty('--stagger-delay', Math.min(idx, 10) * 38 + 'ms');
            el.classList.remove('stagger-in');
            void el.offsetWidth;
            el.classList.add('stagger-in');
        });
    }

    function toast(message, type) {
        if (!message) return;
        let stack = document.getElementById('ui-toast-stack');
        if (!stack) {
            stack = document.createElement('div');
            stack.id = 'ui-toast-stack';
            stack.className = 'ui-toast-stack';
            stack.setAttribute('role', 'status');
            stack.setAttribute('aria-live', 'polite');
            document.body.appendChild(stack);
        }
        const el = document.createElement('div');
        el.className = 'ui-toast' + (type ? ' ' + type : '');
        const dot = document.createElement('span');
        dot.className = 'ui-toast-dot';
        const text = document.createElement('span');
        text.textContent = String(message);
        el.append(dot, text);
        stack.appendChild(el);
        requestAnimationFrame(() => el.classList.add('show'));
        setTimeout(() => {
            el.classList.remove('show');
            setTimeout(() => el.remove(), 300);
        }, 2600);
    }

    function animateCounter(el, target, formatFn) {
        if (!el) return;
        const end = Number(target) || 0;
        const fmt = formatFn || (v => String(Math.round(v)));
        const reduced = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
        if (reduced || end === 0) {
            el.textContent = fmt(end);
            return;
        }
        const duration = 560;
        const start = performance.now();
        function frame(now) {
            const p = Math.min(1, (now - start) / duration);
            const eased = 1 - Math.pow(1 - p, 3);
            el.textContent = fmt(end * eased);
            if (p < 1) requestAnimationFrame(frame);
            else el.textContent = fmt(end);
        }
        requestAnimationFrame(frame);
    }

    function highlightActiveNav() {
        const path = (window.location.pathname || '').split('/').pop().toLowerCase() || 'site.html';
        document.querySelectorAll('.navbar nav ul li a').forEach(link => {
            const href = (link.getAttribute('href') || '').split('#')[0].split('/').pop().toLowerCase();
            if (!href) return;
            const isHashLink = (link.getAttribute('href') || '').includes('#');
            if (!isHashLink && href === path) {
                link.classList.add('nav-active');
            }
        });
    }

    function initScrollChrome() {
        if (document.getElementById('ui-scroll-progress')) return;
        const bar = document.createElement('div');
        bar.id = 'ui-scroll-progress';
        bar.className = 'scroll-progress';
        document.body.appendChild(bar);

        const topBtn = document.createElement('button');
        topBtn.type = 'button';
        topBtn.className = 'back-to-top';
        topBtn.setAttribute('aria-label', 'Back to top');
        topBtn.title = 'Back to top';
        topBtn.innerHTML = '<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><polyline points="18 15 12 9 6 15"/></svg>';
        topBtn.addEventListener('click', () => window.scrollTo({ top: 0, behavior: 'smooth' }));
        document.body.appendChild(topBtn);

        let ticking = false;
        function onScroll() {
            if (ticking) return;
            ticking = true;
            requestAnimationFrame(() => {
                const max = Math.max(0, document.documentElement.scrollHeight - window.innerHeight);
                const y = window.scrollY || window.pageYOffset || 0;
                bar.style.width = max > 40 ? Math.min(100, (y / max) * 100) + '%' : '0';
                topBtn.classList.toggle('show', y > 420);
                ticking = false;
            });
        }
        window.addEventListener('scroll', onScroll, { passive: true });
        onScroll();
    }

    window.UI = {
        toast,
        stagger,
        observeReveals,
        animateCounter,
        refreshCartBadge: pulse => updateCartBadge(pulse !== false)
    };

    function bootSharedUI() {
        renderAuthNav();
        highlightActiveNav();
        initScrollChrome();
        observeReveals();
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', bootSharedUI, { once: true });
    } else {
        bootSharedUI();
    }
})();
