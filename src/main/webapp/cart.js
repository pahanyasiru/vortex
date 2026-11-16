(function (window) {
    'use strict';

    const CART_STORAGE_KEY = 'vortex_cart';
    const USER_STORAGE_KEY = 'vortex_user';
    const ORDERS_STORAGE_KEY = 'vortex_orders';
    const STOCKS_STORAGE_KEY = 'vortex_stocks';

    const CATALOG = [];
    const DEFAULT_CART = [];

    function initCartStorage() {
        const stored = localStorage.getItem(CART_STORAGE_KEY);
        if (!stored) {
            localStorage.setItem(CART_STORAGE_KEY, JSON.stringify([]));
        } else {
            try {
                const parsed = JSON.parse(stored);
                if (Array.isArray(parsed) && parsed.length > 0) {
                    const hasMockItems = parsed.some(item =>
                        item.sku === 'VTX-TEE-320-BLK-M' ||
                        item.sku === 'VTX-KNT-260-SLT-L' ||
                        (item.title === 'Heavyweight Pima Tee' && item.price === 14000 && !item.cartId)
                    );
                    if (hasMockItems) {
                        const cleaned = parsed.filter(item =>
                            item.sku !== 'VTX-TEE-320-BLK-M' &&
                            item.sku !== 'VTX-KNT-260-SLT-L'
                        );
                        localStorage.setItem(CART_STORAGE_KEY, JSON.stringify(cleaned));
                    }
                }
            } catch (e) {
                localStorage.setItem(CART_STORAGE_KEY, JSON.stringify([]));
            }
        }
    }

    const VortexCart = {
        catalog: [],

        getCart: function () {
            try {
                const stored = localStorage.getItem(CART_STORAGE_KEY);
                return stored ? JSON.parse(stored) : [];
            } catch (e) {
                return [];
            }
        },

        saveCart: function (cart) {
            localStorage.setItem(CART_STORAGE_KEY, JSON.stringify(cart));
            this.syncBadge();
            window.dispatchEvent(new CustomEvent('vortex:cart-updated', { detail: { cart } }));
        },

        syncCartFromBackend: async function () {
            try {
                const authRes = await fetch('api/auth/check');
                const authData = await authRes.json();
                if (authData && authData.loggedIn) {
                    const res = await fetch('api/cart');
                    if (res.ok) {
                        const data = await res.json();
                        if (data && data.status && Array.isArray(data.data)) {
                            const backendItems = data.data.map(item => ({
                                cartId: item.cartId,
                                id: item.id || ('vtx-' + String(item.productId).padStart(3, '0')),
                                rawId: item.productId,
                                sku: item.sku || `VTX-${item.productId}-${item.size}`,
                                title: item.title,
                                price: parseFloat(item.price) || 0,
                                image: item.image || 'assets/tee.jpg',
                                size: item.size || 'M',
                                color: item.color || 'Standard',
                                quantity: parseInt(item.quantity, 10) || 1,
                                maxStock: parseInt(item.maxStock, 10) || 25
                            }));
                            this.saveCart(backendItems);
                            return backendItems;
                        }
                    }
                }
            } catch (err) {
            }
            return this.getCart();
        },

        addToCart: function (item) {
            const cart = this.getCart();
            const existingIndex = cart.findIndex(c =>
                c.id === item.id && c.size === item.size && c.color === item.color
            );

            const max = item.maxStock || 50;

            if (existingIndex > -1) {
                const newQty = cart[existingIndex].quantity + (item.quantity || 1);
                if (newQty > max) {
                    this.showToast(`Maximum stock limit reached (${max} units available)`, 'warning');
                    cart[existingIndex].quantity = max;
                } else {
                    cart[existingIndex].quantity = newQty;
                    this.showToast(`Updated bag: ${cart[existingIndex].title} (${cart[existingIndex].quantity})`);
                }
            } else {
                const qtyToAdd = Math.min(item.quantity || 1, max);
                cart.push({
                    id: item.id,
                    rawId: item.rawId || item.id,
                    cartId: item.cartId || null,
                    sku: item.sku || `${item.id}-${item.size}-${item.color}`,
                    title: item.title,
                    price: parseFloat(item.price) || 0,
                    image: item.image || 'assets/tee.jpg',
                    size: item.size || 'M',
                    color: item.color || 'Onyx Black',
                    quantity: qtyToAdd,
                    maxStock: max
                });
                this.showToast(`Added to Bag: ${item.title} (${item.size} / ${item.color})`);
            }

            this.saveCart(cart);

            const cleanId = String(item.rawId || item.id).replace(/[^0-9]/g, '');
            if (cleanId) {
                this.apiFetch('/api/cart', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        action: 'add',
                        productId: cleanId,
                        size: item.size || 'M',
                        color: item.color || 'Standard',
                        quantity: item.quantity || 1
                    })
                });
            }

            return cart;
        },

        updateQuantity: function (id, size, color, newQty) {
            const cart = this.getCart();
            const index = cart.findIndex(c => c.id === id && c.size === size && c.color === color);
            if (index > -1) {
                if (newQty <= 0) {
                    return this.removeFromCart(id, size, color);
                }
                const max = cart[index].maxStock || 50;
                if (newQty > max) {
                    this.showToast(`Maximum stock limit reached (${max})`, 'warning');
                    cart[index].quantity = max;
                } else {
                    cart[index].quantity = newQty;
                }
                const updated = cart[index];
                this.saveCart(cart);

                const cleanId = String(updated.rawId || updated.id).replace(/[^0-9]/g, '');
                this.apiFetch('/api/cart', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        action: 'update',
                        cartId: updated.cartId,
                        productId: cleanId,
                        size: updated.size,
                        color: updated.color,
                        quantity: updated.quantity
                    })
                });
            }
            return cart;
        },

        removeFromCart: function (id, size, color) {
            let cart = this.getCart();
            const removed = cart.find(c => c.id === id && c.size === size && c.color === color);
            cart = cart.filter(c => !(c.id === id && c.size === size && c.color === color));
            this.saveCart(cart);
            if (removed) {
                this.showToast(`Removed: ${removed.title}`, 'info');
                const cleanId = String(removed.rawId || removed.id).replace(/[^0-9]/g, '');
                this.apiFetch('/api/cart', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        action: 'remove',
                        cartId: removed.cartId,
                        productId: cleanId,
                        size: removed.size,
                        color: removed.color
                    })
                });
            }
            return cart;
        },

        clearCart: function () {
            this.saveCart([]);
            this.apiFetch('/api/cart', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ action: 'clear' })
            });
        },

        getCartCount: function () {
            const cart = this.getCart();
            return cart.reduce((total, item) => total + (item.quantity || 1), 0);
        },

        getSubtotal: function () {
            const cart = this.getCart();
            return cart.reduce((total, item) => total + (item.price * item.quantity), 0);
        },

        syncBadge: function () {
            const count = this.getCartCount();
            const badges = document.querySelectorAll('.action-badge, #cartBadge, .cart-count-badge');
            badges.forEach(badge => {
                badge.textContent = count;
                badge.style.display = count > 0 ? 'flex' : 'none';
            });
        },

        showToast: function (message, type = 'success') {
            let toast = document.getElementById('vortexToast');
            if (!toast) {
                toast = document.createElement('div');
                toast.id = 'vortexToast';
                toast.className = 'vortex-toast-notification';
                document.body.appendChild(toast);
            }

            toast.textContent = message;
            toast.className = 'vortex-toast-notification';
            void toast.offsetWidth;

            toast.classList.remove('active', 'success', 'warning', 'info', 'error');
            toast.classList.add('active', type);

            if (toast._timeout) clearTimeout(toast._timeout);
            toast._timeout = setTimeout(() => {
                toast.classList.remove('active');
            }, 3200);
        },

        formatMoney: function (amount) {
            return 'Rs. ' + Number(amount || 0).toLocaleString('en-LK', {
                minimumFractionDigits: 2,
                maximumFractionDigits: 2
            });
        },

        syncCatalogFromBackend: async function () {
            try {
                const res = await fetch('api/products');
                if (res.ok) {
                    const data = await res.json();
                    const list = (data && data.status && Array.isArray(data.data)) ? data.data :
                        (data && data.status && data.data && Array.isArray(data.data.products)) ? data.data.products :
                        (data && data.status && data.data && Array.isArray(data.data.items)) ? data.data.items : [];
                    if (list && list.length > 0) {
                        this.catalog = list.map(p => ({
                            id: 'vtx-' + String(p.id).padStart(3, '0'),
                            rawId: p.id,
                            sku: p.sku || ('VTX-' + String(p.id).padStart(3, '0')),
                            title: p.title || p.name,
                            category: p.category || 'tees',
                            categoryName: p.categoryName || 'Signature Tops',
                            gender: p.gender || 'unisex',
                            price: Number(p.price || 0),
                            badge: p.badge || 'Laboratory Edition',
                            rating: Number(p.rating || 4.9),
                            reviewsCount: Number(p.reviewsCount || 24),
                            image: p.image || 'assets/tee.jpg',
                            gallery: Array.isArray(p.gallery) && p.gallery.length > 0 ? p.gallery : [p.image || 'assets/tee.jpg'],
                            description: p.description || '',
                            gsm: Number(p.gsm || 320),
                            fabric: p.fabric || '100% Engineered Long-Staple Matrix',
                            fit: p.fit || 'Architectural Boxy Cut',
                            colors: Array.isArray(p.colors) && p.colors.length > 0 ? p.colors : [{ name: 'Onyx Black', hex: '#0a0a0c' }],
                            sizes: Array.isArray(p.sizes) && p.sizes.length > 0 ? p.sizes : ['S', 'M', 'L', 'XL'],
                            stock: typeof p.stock === 'number' ? p.stock : 25
                        }));
                        window.dispatchEvent(new CustomEvent('vortex:catalog-updated', { detail: this.catalog }));
                    }
                }
            } catch (err) {
            }
        },

        getProductById: function (id) {
            if (!id && this.catalog.length > 0) return this.catalog[0];
            const clean = String(id || '1').toLowerCase().replace('vtx-', '');
            const found = this.catalog.find(p =>
                String(p.id).toLowerCase() === String(id).toLowerCase() ||
                String(p.sku).toLowerCase() === String(id).toLowerCase() ||
                String(p.rawId) === clean ||
                String(p.id).toLowerCase().endsWith(clean)
            );
            if (found) return found;
            if (this.catalog.length > 0) return this.catalog[0];
            return {
                id: 'vtx-' + clean.padStart(3, '0'),
                rawId: parseInt(clean, 10) || 1,
                sku: 'VTX-' + clean.padStart(3, '0'),
                title: 'products Piece',
                category: 'tees',
                categoryName: 'Signature Tops',
                gender: 'unisex',
                price: 14000.00,
                badge: 'VORTEX Laboratory',
                rating: 5.0,
                reviewsCount: 30,
                image: 'assets/tee.jpg',
                gallery: ['assets/tee.jpg'],
                description: 'Engineered apparel crafted with high density weave retention.',
                gsm: 320,
                fabric: '100% Combed Cotton',
                fit: 'Architectural Boxy',
                colors: [{ name: 'Onyx Black', hex: '#0a0a0c' }],
                sizes: ['S', 'M', 'L', 'XL'],
                stock: 25
            };
        },

        apiFetch: async function (endpoint, options = {}) {
            try {
                let url = endpoint;
                if (url.startsWith('/api/') && window.location.pathname.includes('/vortex/')) {
                    url = '/vortex' + url;
                } else if (url.startsWith('/api/')) {
                    url = 'api/' + url.substring(5);
                }
                const response = await fetch(url, options);
                if (response.ok) {
                    return await response.json();
                }
            } catch (err) {
            }
            return null;
        }
    };

    window.isUserAuthenticated = false;

    window.handleNavUserClick = function(event) {
        if (event) event.preventDefault();
        if (window.isUserAuthenticated) {
            window.location.href = 'profile.html';
        } else {
            window.location.href = 'auth.html';
        }
    };

    async function checkAuthStatus() {
        try {
            const res = await fetch('api/auth/check');
            const data = await res.json();
            window.isUserAuthenticated = Boolean(data && data.loggedIn);
            const authBtn = document.getElementById('nav-auth-btn');
            if (authBtn) {
                if (window.isUserAuthenticated) {
                    authBtn.textContent = 'ACCOUNT';
                    authBtn.href = 'profile.html';
                } else {
                    authBtn.textContent = 'SIGN IN';
                    authBtn.href = 'auth.html';
                }
            }
            const profileIcons = document.querySelectorAll('a.nav-user-btn, a.action-btn[href="profile.html"], a.action-btn[href="auth.html"]');
            profileIcons.forEach(icon => {
                if (window.isUserAuthenticated) {
                    icon.href = 'profile.html';
                    icon.setAttribute('title', data.firstName ? `Account (${data.firstName})` : 'Account');
                } else {
                    icon.href = 'auth.html';
                    icon.setAttribute('title', 'Sign In');
                }
            });
        } catch (err) {
            window.isUserAuthenticated = false;
            const profileIcons = document.querySelectorAll('a.nav-user-btn, a.action-btn[href="profile.html"], a.action-btn[href="auth.html"]');
            profileIcons.forEach(icon => {
                icon.href = 'auth.html';
                icon.setAttribute('title', 'Sign In');
            });
        }
    }

    const VortexWishlist = {
        STORAGE_KEY: 'vortex_wishlist_ids',

        getIds: function () {
            try {
                const stored = localStorage.getItem(this.STORAGE_KEY);
                return stored ? JSON.parse(stored) : [];
            } catch (e) {
                return [];
            }
        },

        has: function (id) {
            const cleanId = parseInt(String(id).replace(/[^0-9]/g, ''), 10);
            return this.getIds().includes(cleanId);
        },

        toggle: function (id) {
            const cleanId = parseInt(String(id).replace(/[^0-9]/g, ''), 10);
            let ids = this.getIds();
            const idx = ids.indexOf(cleanId);
            let added = false;
            if (idx > -1) {
                ids.splice(idx, 1);
            } else {
                ids.push(cleanId);
                added = true;
            }
            localStorage.setItem(this.STORAGE_KEY, JSON.stringify(ids));
            this.syncBadge();
            window.dispatchEvent(new CustomEvent('vortex:wishlist-updated', {
                detail: { ids: ids, id: cleanId, added: added }
            }));
            return added;
        },

        remove: function (id) {
            const cleanId = parseInt(String(id).replace(/[^0-9]/g, ''), 10);
            let ids = this.getIds().filter(i => i !== cleanId);
            localStorage.setItem(this.STORAGE_KEY, JSON.stringify(ids));
            this.syncBadge();
            window.dispatchEvent(new CustomEvent('vortex:wishlist-updated', {
                detail: { ids: ids, id: cleanId, added: false }
            }));
        },

        count: function () {
            return this.getIds().length;
        },

        syncBadge: function () {
            const badges = document.querySelectorAll('#wishlistBadge, .wishlist-badge');
            const total = this.count();
            badges.forEach(b => {
                b.textContent = total;
                b.style.display = total > 0 ? '' : 'none';
            });
        }
    };

    initCartStorage();
    document.addEventListener('DOMContentLoaded', () => {
        VortexCart.syncBadge();
        VortexWishlist.syncBadge();
        VortexCart.syncCatalogFromBackend();
        VortexCart.syncCartFromBackend();
        checkAuthStatus();
    });

    window.VortexCart = VortexCart;
    window.VortexWishlist = VortexWishlist;
})(window);
