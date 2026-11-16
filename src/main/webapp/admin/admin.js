(function (window) {
    'use strict';

    const PRODUCTS_STORAGE_KEY = 'vortex_admin_products';
    const STOCKS_STORAGE_KEY = 'vortex_admin_stocks';
    const ORDERS_STORAGE_KEY = 'vortex_orders';

    try {
        const pStored = localStorage.getItem(PRODUCTS_STORAGE_KEY);
        if (pStored && (pStored.includes('VTX-001') || pStored.includes('Heavyweight Pima Tee'))) {
            localStorage.removeItem(PRODUCTS_STORAGE_KEY);
        }
        const sStored = localStorage.getItem(STOCKS_STORAGE_KEY);
        if (sStored && sStored.includes('101')) {
            localStorage.removeItem(STOCKS_STORAGE_KEY);
        }
    } catch (e) {
    }

    let cachedProducts = null;
    let cachedStocks = null;
    let cachedOrders = null;

    const VortexAdmin = {
        logout: function () {
            fetch('../api/auth/logout', { method: 'POST' }).finally(function () {
                window.location.href = 'admin-login.html';
            });
        },

        formatMoney: function (amount) {
            return 'Rs. ' + Number(amount || 0).toLocaleString('en-LK', {
                minimumFractionDigits: 2,
                maximumFractionDigits: 2
            });
        },

        fetchProducts: async function () {
            try {
                const res = await fetch('../api/admin/products');
                const json = await res.json();
                if (json && json.status && Array.isArray(json.data)) {
                    cachedProducts = json.data;
                    this.saveProducts(cachedProducts);
                    return cachedProducts;
                }
            } catch (err) {
            }
            return this.getProducts();
        },

        getProducts: function () {
            if (cachedProducts && cachedProducts.length) return cachedProducts;
            try {
                const stored = localStorage.getItem(PRODUCTS_STORAGE_KEY);
                cachedProducts = stored ? JSON.parse(stored) : [];
                return cachedProducts;
            } catch (e) {
                return [];
            }
        },

        saveProducts: function (products) {
            cachedProducts = products;
            localStorage.setItem(PRODUCTS_STORAGE_KEY, JSON.stringify(products));
        },

        saveProductFormData: async function (formData) {
            try {
                const res = await fetch('../api/admin/products', {
                    method: 'POST',
                    body: formData
                });
                const json = await res.json();
                await this.fetchProducts();
                return json;
            } catch (err) {
                return { status: false, message: err.message };
            }
        },

        createProduct: async function (newProd) {
            try {
                const res = await fetch('../api/admin/products', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify(newProd)
                });
                await this.fetchProducts();
            } catch (err) {
                const products = this.getProducts();
                newProd.id = products.length + 1;
                newProd.isDeleted = false;
                newProd.status = 'ACTIVE';
                newProd.createdAt = new Date().toISOString().split('T')[0];
                products.unshift(newProd);
                this.saveProducts(products);
            }
            return newProd;
        },

        updateProduct: async function (id, updatedFields) {
            try {
                await fetch('../api/admin/products', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ id: id, ...updatedFields })
                });
                await this.fetchProducts();
            } catch (err) {
                const products = this.getProducts();
                const index = products.findIndex(p => p.id == id);
                if (index > -1) {
                    products[index] = { ...products[index], ...updatedFields };
                    this.saveProducts(products);
                }
            }
        },

        softDeleteProduct: async function (id) {
            try {
                await fetch(`../api/admin/products?action=soft_delete&id=${encodeURIComponent(id)}`, { method: 'POST' });
                await this.fetchProducts();
            } catch (err) {
                const products = this.getProducts();
                const index = products.findIndex(p => p.id == id);
                if (index > -1) {
                    products[index].isDeleted = true;
                    products[index].status = 'SOFT_DELETED';
                    this.saveProducts(products);
                }
            }
        },

        restoreProduct: async function (id) {
            try {
                await fetch(`../api/admin/products?action=restore&id=${encodeURIComponent(id)}`, { method: 'POST' });
                await this.fetchProducts();
            } catch (err) {
                const products = this.getProducts();
                const index = products.findIndex(p => p.id == id);
                if (index > -1) {
                    products[index].isDeleted = false;
                    products[index].status = 'ACTIVE';
                    this.saveProducts(products);
                }
            }
        },

        fetchStocks: async function () {
            try {
                const res = await fetch('../api/admin/stocks');
                const json = await res.json();
                if (json && json.status && Array.isArray(json.data)) {
                    cachedStocks = json.data;
                    this.saveStocks(cachedStocks);
                    return cachedStocks;
                }
            } catch (err) {
            }
            return this.getStocks();
        },

        getStocks: function () {
            if (cachedStocks && cachedStocks.length) return cachedStocks;
            try {
                const stored = localStorage.getItem(STOCKS_STORAGE_KEY);
                cachedStocks = stored ? JSON.parse(stored) : [];
                return cachedStocks;
            } catch (e) {
                return [];
            }
        },

        saveStocks: function (stocks) {
            cachedStocks = stocks;
            localStorage.setItem(STOCKS_STORAGE_KEY, JSON.stringify(stocks));
        },

        updateStockQuantity: async function (stockId, newQty) {
            try {
                await fetch('../api/admin/stocks', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ stockId: stockId, newQty: newQty })
                });
                await this.fetchStocks();
            } catch (err) {
                const stocks = this.getStocks();
                const item = stocks.find(s => s.id == stockId);
                if (item) {
                    item.stocks_remaining = Math.max(0, parseInt(newQty, 10));
                    this.saveStocks(stocks);
                }
            }
            return this.getStocks();
        },

        fetchAnalytics: async function () {
            try {
                const res = await fetch('../api/admin/analytics');
                const json = await res.json();
                if (json && json.status && json.data) {
                    if (json.data.orders) {
                        cachedOrders = json.data.orders;
                        localStorage.setItem(ORDERS_STORAGE_KEY, JSON.stringify(cachedOrders));
                    }
                    return json.data;
                }
            } catch (err) {
            }
            return null;
        },

        getOrders: function () {
            if (cachedOrders && cachedOrders.length) return cachedOrders;
            try {
                return JSON.parse(localStorage.getItem(ORDERS_STORAGE_KEY) || '[]');
            } catch (e) {
                return [];
            }
        },

        updateOrderStatus: async function (orderId, newStatus) {
            try {
                await fetch('../api/admin/orders', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ orderId: orderId, newStatus: newStatus })
                });
            } catch (err) {
                const orders = this.getOrders();
                const o = orders.find(ord => ord.orderId === orderId);
                if (o) {
                    o.status = newStatus;
                    localStorage.setItem(ORDERS_STORAGE_KEY, JSON.stringify(orders));
                }
            }
        },

        toast: function (msg, isError) {
            let toastEl = document.getElementById('adminToast');
            if (!toastEl) {
                toastEl = document.createElement('div');
                toastEl.id = 'adminToast';
                toastEl.style.cssText = 'position: fixed; bottom: 24px; right: 24px; background: #171922; color: #fff; border: 1px solid #2c2f3d; padding: 12px 20px; border-radius: 8px; font-size: 0.82rem; font-weight: 700; box-shadow: 0 10px 30px rgba(0,0,0,0.5); z-index: 9999; display: none;';
                document.body.appendChild(toastEl);
            }
            toastEl.textContent = msg;
            toastEl.style.borderColor = isError ? '#f43f5e' : '#10b981';
            toastEl.style.display = 'block';
            setTimeout(function () {
                toastEl.style.display = 'none';
            }, 3000);
        }
    };

    window.VortexAdmin = VortexAdmin;
})(window);
