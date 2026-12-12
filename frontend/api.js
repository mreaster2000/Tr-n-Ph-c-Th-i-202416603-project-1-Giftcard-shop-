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
                .nav-wallet-chip{display:inline-flex;align-items:center;gap:6px;padding:6px 12px;border-radius:999px;
                    background:rgba(255,193,7,.14);border:1px solid rgba(255,193,7,.35);color:#ffd54f;
                    font-size:12px;font-weight:600;text-decoration:none;white-space:nowrap;transition:background .2s;}
                .nav-wallet-chip:hover{background:rgba(255,193,7,.26);color:#fff;}
                .nav-user{color:#e6e4ff;font-size:13px;white-space:nowrap;text-decoration:none;transition:color .2s;}
                .nav-user:hover{color:#ff523b;}
                .nav-logout{padding:7px 14px;border:1px solid rgba(255,255,255,.35);border-radius:30px;
                    background:transparent;color:#fff;font-family:inherit;font-size:12px;cursor:pointer;transition:all .2s;}
                .nav-logout:hover{background:#ff523b;border-color:#ff523b;}`;
            document.head.appendChild(style);
        }

        if (!Auth.isLoggedIn()) {
            avatar.title = 'Log in / Sign up';
            avatar.addEventListener('click', () => { window.location.href = ROOT + 'Auth.html'; });
            return;
        }

        const label = document.createElement('a');
        label.className = 'nav-user';
        label.href = ROOT + 'Profile.html';
        label.title = 'My Profile, Gift Card Vault & Wishlist';
        label.textContent = (Auth.emailFromToken() || 'Account').split('@')[0];

        const logout = document.createElement('button');
        logout.type = 'button';
        logout.className = 'nav-logout';
        logout.textContent = 'Log out';
        logout.addEventListener('click', () => {
            Auth.clear();
            window.location.href = ROOT + 'site.html';
        });

        avatar.after(label, logout);
        avatar.setAttribute('aria-label', 'My Profile & Vault');
        avatar.title = 'My Profile & Gift Card Vault';
        avatar.addEventListener('click', () => { window.location.href = ROOT + 'Profile.html'; });

        // Show live wallet balance pill next to Balance icon
        if (balanceButton) {
            apiFetch('/api/wallet').then(w => {
                if (!w || typeof w.balance !== 'number') return;
                const chip = document.createElement('a');
                chip.className = 'nav-wallet-chip';
                chip.href = ROOT + 'Wallet.html';
                chip.title = 'Store Wallet Balance — click to top up';
                chip.textContent = new Intl.NumberFormat('vi-VN').format(w.balance) + '₫';
                balanceButton.replaceWith(chip);
            }).catch(() => { /* keep coin button */ });
        }
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', renderAuthNav, { once: true });
    } else {
        renderAuthNav();
    }
})();
