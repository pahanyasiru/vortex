(function () {
    'use strict';

    const heroTrack = document.getElementById('heroTrack');
    const heroCanvas = document.getElementById('heroCanvas');
    const ctx = heroCanvas ? heroCanvas.getContext('2d') : null;
    const preloaderBar = document.getElementById('preloaderBar');
    const preloaderTrack = document.getElementById('preloaderTrack');
    const scrollHint = document.getElementById('scrollHint');

    const stage1Left = document.getElementById('stage1Left');
    const stage1Right = document.getElementById('stage1Right');
    const stage2Left = document.getElementById('stage2Left');
    const stage2Right = document.getElementById('stage2Right');
    const heroSingleCenter = document.getElementById('heroSingleCenter');

    const modal = document.getElementById('categoryModal');
    const toast = document.getElementById('toast');
    const cartBadge = document.getElementById('cartBadge');

    const TOTAL_FRAMES = 240;
    const FRAME_DIR = 'frames/';
    const images = [];
    let loadedCount = 0;
    let currentRenderedIndex = -1;
    let ticking = false;
    let cartItemCount = 0;

    const TIMINGS = {
        scrollHintFade: 0.08,
        stage1: {
            visibleUntil: 0.35,
            fadeStart: 0.18,
            moveDuration: 0.25
        },
        stage2: {
            start: 0.33,
            fadeInUntil: 0.45,
            fadeOutStart: 0.65,
            end: 0.78
        },
        stage3: {
            start: 0.85,
            fadeInUntil: 0.90,
            fadeOutStart: 1.0,
            end: 1.0
        }
    };

    function getFramePath(index) {
        const padded = String(index).padStart(3, '0');
        return `${FRAME_DIR}frame_${padded}.webp`;
    }

    function preloadFrames() {
        for (let i = 1; i <= TOTAL_FRAMES; i++) {
            const img = new Image();
            img.src = getFramePath(i);

            img.onload = () => {
                images[i] = img;
                loadedCount++;

                const pct = Math.round((loadedCount / TOTAL_FRAMES) * 100);
                if (preloaderBar) preloaderBar.style.width = `${pct}%`;

                if (i === 1 || currentRenderedIndex === -1) {
                    resizeCanvas();
                    renderFrame(1);
                }

                if (loadedCount >= TOTAL_FRAMES && preloaderTrack) {
                    preloaderTrack.classList.add('loaded');
                }
            };

            img.onerror = () => {
                loadedCount++;
            };
        }
    }

    function resizeCanvas() {
        if (!heroCanvas || !ctx) return;
        const dpr = Math.min(window.devicePixelRatio || 1, 2);
        const w = window.innerWidth;
        const h = window.innerHeight;

        heroCanvas.width = w * dpr;
        heroCanvas.height = h * dpr;
        heroCanvas.style.width = `${w}px`;
        heroCanvas.style.height = `${h}px`;

        ctx.setTransform(1, 0, 0, 1, 0, 0);
        ctx.scale(dpr, dpr);

        if (currentRenderedIndex > 0) {
            renderFrame(currentRenderedIndex);
        }
    }

    function renderFrame(index) {
        if (!ctx || !heroCanvas) return;

        let img = images[index];
        if (!img) {
            for (let offset = 1; offset < TOTAL_FRAMES; offset++) {
                if (images[index - offset]) { img = images[index - offset]; break; }
                if (images[index + offset]) { img = images[index + offset]; break; }
            }
        }
        if (!img) return;

        currentRenderedIndex = index;

        const cw = window.innerWidth;
        const ch = window.innerHeight;

        ctx.fillStyle = '#f6f6f7';
        ctx.fillRect(0, 0, cw, ch);

        const isMobile = cw <= 820;
        const targetScale = (isMobile ? 1.38 : 1.0) * Math.min(cw / img.naturalWidth, ch / img.naturalHeight);

        const renderW = img.naturalWidth * targetScale;
        const renderH = img.naturalHeight * targetScale;
        const renderX = (cw - renderW) / 2;
        const renderY = (ch - renderH) / 2;

        ctx.drawImage(img, renderX, renderY, renderW, renderH);
    }

    function updateScrollAnimations() {
        if (!heroTrack) return;

        const rect = heroTrack.getBoundingClientRect();
        const scrollableDist = heroTrack.offsetHeight - window.innerHeight;
        let progress = -rect.top / scrollableDist;
        progress = Math.max(0, Math.min(1, progress));

        const isMobile = window.innerWidth <= 820;

        const frameIndex = Math.min(TOTAL_FRAMES, Math.max(1, Math.floor(progress * (TOTAL_FRAMES - 1)) + 1));
        renderFrame(frameIndex);

        const heroFallbackImg = document.getElementById('heroFallbackImg');
        if (heroFallbackImg && heroFallbackImg.style.display !== 'none') {
            heroFallbackImg.style.display = 'none';
        }

        if (scrollHint) {
            const hintOpacity = Math.max(0, 1 - progress / TIMINGS.scrollHintFade);
            scrollHint.style.opacity = hintOpacity.toString();
        }

        if (stage1Left && stage1Right) {
            if (progress <= TIMINGS.stage1.visibleUntil) {
                const moveProg = Math.min(1, progress / TIMINGS.stage1.moveDuration);
                let op1 = 1;
                if (progress > TIMINGS.stage1.fadeStart) {
                    op1 = Math.max(0, 1 - (progress - TIMINGS.stage1.fadeStart) / (TIMINGS.stage1.visibleUntil - TIMINGS.stage1.fadeStart));
                }

                if (isMobile) {
                    stage1Left.style.transform = 'translate(-50%, -50%)';
                    stage1Right.style.transform = 'translate(-50%, -50%)';
                } else {
                    const maxInward = 60;
                    const moveLeft = moveProg * maxInward;
                    const moveRight = -moveProg * maxInward;
                    stage1Left.style.transform = `translateY(-50%) translateX(${moveLeft}px)`;
                    stage1Right.style.transform = `translateY(-50%) translateX(${moveRight}px)`;
                }

                stage1Left.style.opacity = op1.toString();
                stage1Left.style.pointerEvents = op1 > 0.1 ? 'auto' : 'none';
                stage1Right.style.opacity = op1.toString();
                stage1Right.style.pointerEvents = op1 > 0.1 ? 'auto' : 'none';
            } else {
                stage1Left.style.opacity = '0';
                stage1Left.style.pointerEvents = 'none';
                stage1Right.style.opacity = '0';
                stage1Right.style.pointerEvents = 'none';
            }
        }

        if (stage2Left && stage2Right) {
            if (progress >= TIMINGS.stage2.start && progress <= TIMINGS.stage2.end) {
                let op2 = 0;
                let exitRatio = 0;

                if (progress < TIMINGS.stage2.fadeInUntil) {
                    op2 = Math.min(1, Math.max(0, (progress - TIMINGS.stage2.start) / (TIMINGS.stage2.fadeInUntil - TIMINGS.stage2.start)));
                } else if (progress <= TIMINGS.stage2.fadeOutStart) {
                    op2 = 1;
                } else {
                    exitRatio = (progress - TIMINGS.stage2.fadeOutStart) / (TIMINGS.stage2.end - TIMINGS.stage2.fadeOutStart);
                    op2 = Math.max(0, 1 - exitRatio);
                }

                if (isMobile) {
                    stage2Left.style.transform = 'translate(-50%, -50%)';
                    stage2Right.style.transform = 'translate(-50%, -50%)';
                } else {
                    const maxInward2 = 60;
                    const moveLeft2 = exitRatio * maxInward2;
                    const moveRight2 = -exitRatio * maxInward2;
                    stage2Left.style.transform = `translateY(-50%) translateX(${moveLeft2}px)`;
                    stage2Right.style.transform = `translateY(-50%) translateX(${moveRight2}px)`;
                }

                stage2Left.style.opacity = op2.toString();
                stage2Left.style.pointerEvents = op2 > 0.1 ? 'auto' : 'none';
                stage2Right.style.opacity = op2.toString();
                stage2Right.style.pointerEvents = op2 > 0.1 ? 'auto' : 'none';
            } else {
                stage2Left.style.opacity = '0';
                stage2Left.style.pointerEvents = 'none';
                stage2Right.style.opacity = '0';
                stage2Right.style.pointerEvents = 'none';
            }
        }

        if (heroSingleCenter) {
            if (progress >= TIMINGS.stage3.start && progress <= TIMINGS.stage3.end) {
                let centerOp = 0;
                let centerTranslateY = 0;

                if (progress < TIMINGS.stage3.fadeInUntil) {
                    const inRatio = (progress - TIMINGS.stage3.start) / (TIMINGS.stage3.fadeInUntil - TIMINGS.stage3.start);
                    centerOp = Math.min(1, Math.max(0, inRatio));
                    centerTranslateY = (1 - inRatio) * 20;
                } else if (progress <= TIMINGS.stage3.fadeOutStart) {
                    centerOp = 1;
                    centerTranslateY = 0;
                } else {
                    const outRatio = (progress - TIMINGS.stage3.fadeOutStart) / (TIMINGS.stage3.end - TIMINGS.stage3.fadeOutStart);
                    centerOp = Math.max(0, 1 - outRatio);
                    centerTranslateY = -outRatio * 25;
                }

                heroSingleCenter.style.opacity = centerOp.toString();
                heroSingleCenter.style.transform = `translate(-50%, calc(-50% + ${centerTranslateY}px))`;
                heroSingleCenter.style.pointerEvents = centerOp > 0.2 ? 'auto' : 'none';
            } else {
                heroSingleCenter.style.opacity = '0';
                heroSingleCenter.style.pointerEvents = 'none';
            }
        }
    }

    window.addEventListener('scroll', () => {
        if (!ticking) {
            window.requestAnimationFrame(() => {
                updateScrollAnimations();
                ticking = false;
            });
            ticking = true;
        }
    }, { passive: true });

    window.addEventListener('resize', () => {
        resizeCanvas();
        updateScrollAnimations();
    });

    let liveProductsList = [];

    async function loadLiveProducts() {
        try {
            const res = await fetch('api/products');
            if (res.ok) {
                const data = await res.json();
                const list = (data && data.status && Array.isArray(data.data)) ? data.data :
                    (data && data.status && data.data && Array.isArray(data.data.products)) ? data.data.products : [];
                if (list && list.length > 0) {
                    liveProductsList = list;
                    updateCapsuleCards(list);
                }
            }
        } catch (e) {
        }
    }

    function updateCapsuleCards(list) {
        const cards = document.querySelectorAll('.categories-grid .category-card');
        if (!cards || cards.length === 0 || !list || list.length === 0) return;
        cards.forEach((card, i) => {
            if (i < list.length) {
                const p = list[i];
                card.setAttribute('onclick', `openCategoryModal(${p.id})`);
                const badgeEl = card.querySelector('.card-badge');
                if (badgeEl && p.badge) badgeEl.textContent = p.badge;
                const imgEl = card.querySelector('.card-img');
                if (imgEl && p.image) {
                    imgEl.src = p.image;
                    imgEl.alt = p.title || p.name;
                }
                const catLabel = card.querySelector('.card-category-label');
                if (catLabel && p.categoryName) catLabel.textContent = p.categoryName;
                const titleEl = card.querySelector('.card-item-title');
                if (titleEl) titleEl.textContent = p.title || p.name;
                const descEl = card.querySelector('.card-item-desc');
                if (descEl && p.description) descEl.textContent = p.description;
                const priceEl = card.querySelector('.card-price');
                if (priceEl && p.price) {
                    priceEl.textContent = (window.VortexCart && window.VortexCart.formatMoney) ? window.VortexCart.formatMoney(p.price) : ('Rs. ' + Number(p.price).toLocaleString('en-LK', { minimumFractionDigits: 2 }));
                }
                const linkEl = card.querySelector('.card-arrow-cta');
                if (linkEl) linkEl.href = `product-detail.html?id=${p.id}`;
            }
        });
    }

    let currentModalProductId = 1;
    window.openCategoryModal = function (productId) {
        let item = null;
        const cleanIdx = parseInt(String(productId).replace(/[^0-9]/g, ''), 10);
        if (liveProductsList.length > 0) {
            item = liveProductsList.find(p => p.id === cleanIdx || String(p.id) === String(productId)) || liveProductsList[cleanIdx - 1] || liveProductsList[0];
        }
        if (!item && window.VortexCart && window.VortexCart.catalog && window.VortexCart.catalog.length > 0) {
            item = window.VortexCart.getProductById(productId);
        }
        if (!item) {
            item = {
                title: 'VORTEX products',
                price: 14000,
                badge: 'VORTEX Laboratory',
                description: 'Engineered apparel cut with precision architecture.',
                image: 'assets/tee.jpg',
                id: cleanIdx || 1
            };
        }
        currentModalProductId = item.id || productId;

        document.getElementById('modalTag').textContent = item.badge || 'VORTEX Capsule';
        document.getElementById('modalTitle').textContent = item.title || item.name;
        document.getElementById('modalPrice').textContent = (window.VortexCart && window.VortexCart.formatMoney) ? window.VortexCart.formatMoney(item.price) : ('Rs. ' + Number(item.price || 0).toLocaleString('en-LK', { minimumFractionDigits: 2 }));
        document.getElementById('modalDesc').textContent = item.description || '';
        document.getElementById('modalImg').src = item.image || 'assets/tee.jpg';
        document.getElementById('modalImg').alt = item.title || item.name;

        const detailLink = document.getElementById('modalDetailLink');
        if (detailLink) {
            detailLink.href = `product-detail.html?id=${item.id}`;
        }

        document.querySelectorAll('.size-pill').forEach(btn => btn.classList.remove('active'));
        const defaultSize = document.querySelector('.size-pill[data-size="M"]') || document.querySelector('.size-pill');
        if (defaultSize) defaultSize.classList.add('active');

        modal.classList.add('open');
        document.body.style.overflow = 'hidden';
    };

    window.closeModal = function () {
        if (!modal) return;
        modal.classList.remove('open');
        document.body.style.overflow = '';
    };

    window.closeModalOnBackdrop = function (e) {
        if (e.target === modal) {
            window.closeModal();
        }
    };

    window.selectSize = function (btn) {
        document.querySelectorAll('.size-pill').forEach(el => el.classList.remove('active'));
        btn.classList.add('active');
    };

    window.handleAddToCart = function () {
        const activeSizeBtn = document.querySelector('.size-pill.active');
        const selectedSize = activeSizeBtn ? activeSizeBtn.getAttribute('data-size') : 'M';
        const pId = currentModalProductId || 1;

        if (window.VortexCart) {
            const product = window.VortexCart.getProductById(pId);
            window.VortexCart.addToCart({
                id: product.id,
                rawId: product.rawId || pId,
                title: product.title || product.name,
                price: product.price,
                image: product.image,
                size: selectedSize,
                color: (product.colors && product.colors[0]) ? product.colors[0].name : 'Onyx Black',
                quantity: 1,
                maxStock: product.stock || 25
            });
        }
        window.closeModal();
    };

    window.filterCategory = function (category, btn) {
        document.querySelectorAll('.filter-btn').forEach(el => el.classList.remove('active'));
        btn.classList.add('active');

        const cards = document.querySelectorAll('.category-card');
        cards.forEach(card => {
            const cardCat = card.getAttribute('data-category');
            if (category === 'all' || cardCat === category) {
                card.style.display = 'flex';
                setTimeout(() => {
                    card.style.opacity = '1';
                    card.style.transform = 'translateY(0)';
                }, 50);
            } else {
                card.style.opacity = '0';
                card.style.transform = 'translateY(15px)';
                setTimeout(() => {
                    card.style.display = 'none';
                }, 250);
            }
        });

        notify(`Filter: ${btn.textContent.trim()}`);
    };

    window.handleNavClick = function (element, name) {
        document.querySelectorAll('.nav-item').forEach(el => el.classList.remove('active'));
        element.classList.add('active');

        const catalog = document.getElementById('catalog');
        if (catalog) {
            catalog.scrollIntoView({ behavior: 'smooth' });
        }
        notify(`Viewing ${name}`);
    };

    let toastTimeout;
    window.notify = function (message) {
        if (!toast) return;
        clearTimeout(toastTimeout);
        toast.textContent = message;
        toast.classList.add('show');
        toastTimeout = setTimeout(() => {
            toast.classList.remove('show');
        }, 2600);
    };

    window.scrollToSection = function (id) {
        const el = document.getElementById(id);
        if (el) el.scrollIntoView({ behavior: 'smooth' });
    };

    window.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') window.closeModal();
    });

    document.addEventListener('DOMContentLoaded', () => {
        preloadFrames();
        resizeCanvas();
        updateScrollAnimations();
        loadLiveProducts();
    });

    document.addEventListener('DOMContentLoaded', async () => {
        try {
            const res = await fetch('api/auth/check');
            const data = await res.json();
            const isLoggedIn = Boolean(data && data.loggedIn);

            const authBtn = document.getElementById('nav-auth-btn');
            if (authBtn) {
                if (isLoggedIn) {
                    authBtn.textContent = 'ACCOUNT';
                    authBtn.href = 'profile.html';
                } else {
                    authBtn.textContent = 'SIGN IN';
                    authBtn.href = 'auth.html';
                }
            }

            const profileIcons = document.querySelectorAll('a.nav-user-btn, a.action-btn[href="profile.html"], a.action-btn[href="auth.html"]');
            profileIcons.forEach(icon => {
                if (isLoggedIn) {
                    icon.href = 'profile.html';
                    icon.setAttribute('title', data.firstName ? `Account (${data.firstName})` : 'Account');
                } else {
                    icon.href = 'auth.html';
                    icon.setAttribute('title', 'Sign In');
                }
            });
        } catch (err) {
            const profileIcons = document.querySelectorAll('a.nav-user-btn, a.action-btn[href="profile.html"], a.action-btn[href="auth.html"]');
            profileIcons.forEach(icon => {
                icon.href = 'auth.html';
                icon.setAttribute('title', 'Sign In');
            });
        }
    });
})();
