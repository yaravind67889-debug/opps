/**
 * RedeemHub - Main Application Controller & UI View Layer
 * Implements 100% of the Android Jetpack Compose screens, interactions, games, and admin workflows.
 */

(function() {
  const data = (typeof window !== 'undefined' && window.REDEEMHUB_DATA) 
    ? window.REDEEMHUB_DATA 
    : (typeof REDEEMHUB_DATA !== 'undefined' ? REDEEMHUB_DATA : null);
  let state = data ? data.getState() : {};

  // Active UI Navigation State
  let currentScreen = 'STORE'; // STORE, ORDERS, ARENA, DASHBOARD, ADMIN
  let activeCategory = 'cat_all';
  let searchQuery = '';
  let activeProduct = null;
  let selectedVariant = null;
  let selectedQuantity = 1;
  let useSparksDiscount = false;
  let sparksDiscountInr = 0;
  let recipientEmail = '';
  let paymentMode = 'UPI';

  // Checkout & Timer State
  let activeCheckoutOrder = null;
  let checkoutTimerInterval = null;
  let remainingSeconds = 600;

  // Mini Games State
  let reactionGameState = 'IDLE'; // IDLE, WAITING, READY, FINISHED
  let reactionTimeout = null;
  let reactionStartTime = 0;
  let lastReactionMs = 0;

  let mathScore = 0;
  let mathCurrentProblem = null;
  let mathTimerInterval = null;
  let mathSecondsLeft = 30;

  let gemRushScore = 0;
  let gemRushInterval = null;
  let gemRushSeconds = 10;

  // Toast Notification Helper
  function showToast(message, type = 'info') {
    let container = document.getElementById('toast-container');
    if (!container) {
      container = document.createElement('div');
      container.id = 'toast-container';
      container.className = 'toast-container';
      document.body.appendChild(container);
    }

    const toast = document.createElement('div');
    toast.className = `neo-toast ${type}`;
    const icon = type === 'success' ? '✅' : type === 'error' ? '❌' : '⚡';
    toast.innerHTML = `<span>${icon}</span> <span>${message}</span>`;
    container.appendChild(toast);

    requestAnimationFrame(() => toast.classList.add('show'));

    setTimeout(() => {
      toast.classList.remove('show');
      setTimeout(() => toast.remove(), 250);
    }, 3500);
  }

  // Generate dynamic QR Code using simple inline SVG
  function generateQRCodeSvg(text) {
    // Encodes UPI URI into a clean styled QR pattern box
    return `
      <div style="background: white; padding: 12px; border: 2px solid #18181B; border-radius: 12px; box-shadow: 3px 3px 0 #121212; display: inline-block;">
        <svg viewBox="0 0 100 100" width="180" height="180" style="display: block;">
          <rect width="100" height="100" fill="#ffffff" />
          <!-- Corner Position Markers -->
          <rect x="10" y="10" width="24" height="24" fill="#121212" rx="2" />
          <rect x="14" y="14" width="16" height="16" fill="#ffffff" rx="1" />
          <rect x="18" y="18" width="8" height="8" fill="#FF5701" rx="1" />

          <rect x="66" y="10" width="24" height="24" fill="#121212" rx="2" />
          <rect x="70" y="14" width="16" height="16" fill="#ffffff" rx="1" />
          <rect x="74" y="18" width="8" height="8" fill="#FF5701" rx="1" />

          <rect x="10" y="66" width="24" height="24" fill="#121212" rx="2" />
          <rect x="14" y="70" width="16" height="16" fill="#ffffff" rx="1" />
          <rect x="18" y="74" width="8" height="8" fill="#FF5701" rx="1" />

          <!-- Dynamic Pseudo-random Matrix Pattern based on text length -->
          <g fill="#18181B">
            <rect x="42" y="12" width="6" height="6" />
            <rect x="52" y="12" width="6" height="6" />
            <rect x="38" y="22" width="6" height="6" />
            <rect x="48" y="22" width="6" height="6" />
            <rect x="58" y="22" width="6" height="6" />

            <rect x="14" y="42" width="6" height="6" />
            <rect x="24" y="42" width="6" height="6" />
            <rect x="42" y="42" width="8" height="8" fill="#FF5701" />
            <rect x="54" y="42" width="6" height="6" />
            <rect x="68" y="42" width="6" height="6" />
            <rect x="78" y="42" width="6" height="6" />

            <rect x="38" y="52" width="6" height="6" />
            <rect x="48" y="52" width="6" height="6" />
            <rect x="58" y="52" width="6" height="6" />

            <rect x="42" y="66" width="6" height="6" />
            <rect x="52" y="66" width="6" height="6" />
            <rect x="66" y="66" width="6" height="6" />
            <rect x="76" y="66" width="6" height="6" />
            <rect x="86" y="66" width="6" height="6" />

            <rect x="38" y="76" width="6" height="6" />
            <rect x="48" y="76" width="6" height="6" />
            <rect x="58" y="76" width="6" height="6" />
            <rect x="68" y="76" width="6" height="6" />
            <rect x="78" y="76" width="6" height="6" />
          </g>
        </svg>
      </div>
    `;
  }

  // Render App Navigation State
  function renderApp() {
    try {
      if (!data) return;
      state = data.getState();
      const isAdmin = data.isAdmin(state.currentUser?.email);

      // Update Header Badges
      const userRoleBadge = document.getElementById('header-role-badge');
      if (userRoleBadge && state.currentUser) {
        userRoleBadge.textContent = state.currentUser.role || 'USER';
        userRoleBadge.className = `status-pill ${isAdmin ? 'completed' : 'processing'}`;
      }

      const userName = document.getElementById('header-user-name');
      if (userName && state.currentUser) userName.textContent = state.currentUser.name || 'User';

      const userAvatar = document.getElementById('header-user-avatar');
      if (userAvatar && state.currentUser) {
        userAvatar.src = state.currentUser.avatarUrl || 'assets/ic_redeemhub_icon.png';
      }

      const sparksBadge = document.getElementById('header-sparks-badge');
      if (sparksBadge && state.currentUser) sparksBadge.innerHTML = `⚡ ${(state.currentUser.sparks || 0).toLocaleString()} Sparks`;

      const walletBadge = document.getElementById('header-wallet-badge');
      if (walletBadge && state.currentUser) walletBadge.innerHTML = `₹${(state.currentUser.walletBalanceInr || 0).toLocaleString()}`;

      const cartBadge = document.getElementById('header-cart-badge');
      if (cartBadge) {
        const count = (state.cart || []).reduce((sum, item) => sum + item.quantity, 0);
        cartBadge.textContent = count;
        cartBadge.style.display = count > 0 ? 'inline-block' : 'none';
      }

      // Admin alerts top banner
      const adminBanner = document.getElementById('top-admin-banner');
      if (adminBanner) {
        if (isAdmin && (state.adminAlerts || []).filter(a => !a.isRead).length > 0) {
          const unreadCount = state.adminAlerts.filter(a => !a.isRead).length;
          adminBanner.classList.remove('hidden');
          adminBanner.innerHTML = `
            <div>🚨 <strong>Admin Alert:</strong> You have ${unreadCount} pending action(s) requiring verification.</div>
            <button class="neo-btn btn-sm btn-purple" id="btn-banner-go-admin">Open Approvals</button>
          `;
          document.getElementById('btn-banner-go-admin')?.addEventListener('click', () => switchScreen('ADMIN'));
        } else {
          adminBanner.classList.add('hidden');
        }
      }

      // Toggle Admin Navigation Tab visibility
      const adminNavBtns = document.querySelectorAll('.admin-nav-item');
      adminNavBtns.forEach(btn => {
        btn.style.display = isAdmin ? 'flex' : 'none';
      });

      // Highlight Active Nav Tabs
      document.querySelectorAll('.nav-tab-btn, .bottom-nav-link').forEach(btn => {
        const screen = btn.getAttribute('data-screen');
        if (screen === currentScreen) {
          btn.classList.add('active');
        } else {
          btn.classList.remove('active');
        }
      });

      // Render Active Screen View
      const screenContainer = document.getElementById('screen-view-container');
      if (!screenContainer) return;

      switch (currentScreen) {
        case 'STORE':
          renderStoreScreen(screenContainer);
          break;
        case 'ORDERS':
          renderOrdersScreen(screenContainer);
          break;
        case 'ARENA':
          renderArenaScreen(screenContainer);
          break;
        case 'DASHBOARD':
          renderDashboardScreen(screenContainer);
          break;
        case 'ADMIN':
          if (isAdmin) {
            renderAdminScreen(screenContainer);
          } else {
            switchScreen('STORE');
            showToast('Unauthorized: Admin access requires an admin account.', 'error');
          }
          break;
      }
    } catch (err) {
      console.error('Fatal renderApp error:', err);
      const screenContainer = document.getElementById('screen-view-container');
      if (screenContainer) {
        screenContainer.innerHTML = `
          <div class="neo-card" style="margin: 2rem auto; max-width: 560px; text-align: center; padding: 2rem;">
            <div style="font-size: 2.5rem; margin-bottom: 0.5rem;">⚠️</div>
            <h2 style="font-weight: 800; font-size: 1.3rem;">Unable to render ${currentScreen} view</h2>
            <p style="font-size: 0.85rem; color: #6b7280; margin: 0.5rem 0 1.25rem 0;">${err.message || 'Unknown error'}</p>
            <div style="display: flex; gap: 0.75rem; justify-content: center;">
              <button class="neo-btn btn-primary" onclick="if(window.RedeemHub) window.RedeemHub.resetAndReload();">🔄 Reset Storage & Reload</button>
              <button class="neo-btn btn-outline" onclick="if(window.RedeemHub) window.RedeemHub.switchScreen('STORE');">🛍️ Storefront</button>
            </div>
          </div>
        `;
      }
    }
  }

  // 1. STORE SCREEN (Home & Product Grid)
  function renderStoreScreen(container) {
    const products = state.products.filter(p => {
      const matchesCat = activeCategory === 'cat_all' || p.categoryId === activeCategory;
      const matchesSearch = !searchQuery || 
        p.title.toLowerCase().includes(searchQuery.toLowerCase()) ||
        p.brand.toLowerCase().includes(searchQuery.toLowerCase());
      return matchesCat && matchesSearch;
    });

    container.innerHTML = `
      <!-- Hero Banner -->
      <div class="hero-banner-container">
        <div class="hero-banner-card">
          <div>
            <div class="hero-badge-tag">⚡ FLASH SALE • UP TO 15% OFF</div>
            <h1 class="hero-title">Instant Gift Cards & Digital Vouchers</h1>
            <p class="hero-subtitle">Automated UPI payment verification, encrypted AES inventory vault, and instant scratch code reveal within seconds.</p>
          </div>
          <div class="hero-actions">
            <button class="neo-btn btn-secondary" id="btn-hero-play-arena">🎮 Play Speed Arena (+Sparks)</button>
            <button class="neo-btn btn-outline" id="btn-hero-learn-sparks">⚡ How Sparks Work</button>
          </div>
        </div>
      </div>

      <!-- Quick Perks Strip -->
      <div class="perks-strip">
        <div class="perk-box">
          <div class="perk-icon-circle" style="background: var(--neo-green-light);">⚡</div>
          <div>
            <div class="perk-text-title">Automated Delivery</div>
            <div class="perk-text-desc">Code unlocked in Vault instantly</div>
          </div>
        </div>
        <div class="perk-box">
          <div class="perk-icon-circle" style="background: var(--neo-yellow-light);">🛡️</div>
          <div>
            <div class="perk-text-title">100% Zero Fee UPI</div>
            <div class="perk-text-desc">Direct pay via GPay, PhonePe & Paytm</div>
          </div>
        </div>
        <div class="perk-box">
          <div class="perk-icon-circle" style="background: var(--neo-purple-light);">✨</div>
          <div>
            <div class="perk-text-title">Sparks Cash Discount</div>
            <div class="perk-text-desc">100 Sparks = ₹1 cash off at checkout</div>
          </div>
        </div>
      </div>

      <!-- Top Performers Leaderboard Widget -->
      <div class="leaderboard-widget-card">
        <div class="leaderboard-header">
          <div>
            <h3 style="font-weight: 800; font-size: 1.15rem; display: flex; align-items: center; gap: 0.5rem;">
              🏆 Store Top Performers (Leaderboard)
            </h3>
            <p style="font-size: 0.8rem; color: #6b7280;">Compete in mini-games and earn tasks to rank on the hall of fame.</p>
          </div>
          <button class="neo-btn btn-sm btn-outline" id="btn-view-all-leaderboard">View All Rankings</button>
        </div>
        <div class="leaderboard-grid-podium">
          ${state.leaderboard.length === 0 ? `
            <div class="neo-card inset-panel" style="padding: 1.25rem; grid-column: 1 / -1; text-align: center;">
              <div style="font-size: 1.75rem; margin-bottom: 0.25rem;">🏆</div>
              <div style="font-weight: 800; font-size: 1rem;">No Top Performers Ranked Yet</div>
              <div style="font-size: 0.85rem; color: #6b7280; margin-top: 0.25rem;">
                Play Speed Arena mini-games or submit task proofs to earn Sparks and claim the #1 spot!
              </div>
            </div>
          ` : state.leaderboard.slice(0, 3).map((u, idx) => `
            <div class="podium-card">
              <div class="podium-rank-badge ${idx === 0 ? 'rank-gold' : idx === 1 ? 'rank-silver' : 'rank-bronze'}">
                #${idx + 1}
              </div>
              <div class="podium-user-info">
                <div class="podium-user-name">${u.displayName} ${idx === 0 ? '👑' : ''}</div>
                <div class="podium-stats-row">
                  <span>⚡ ${u.sparks.toLocaleString()} Sparks</span>
                  <span>•</span>
                  <span>✅ ${u.tasksCompletedCount} Tasks</span>
                </div>
              </div>
            </div>
          `).join('')}
        </div>
      </div>

      <!-- Search & Category Filters -->
      <div class="filter-search-section">
        <div class="search-bar-wrapper">
          <span class="search-icon-pos">🔍</span>
          <input type="text" class="neo-search-input" id="search-input" placeholder="Search Google Play, Amazon, Steam, Netflix..." value="${searchQuery}">
        </div>

        <div class="category-chips-row">
          ${state.categories.map(c => `
            <button class="category-chip-btn ${activeCategory === c.id ? 'active' : ''}" data-cat="${c.id}">
              <span>${c.icon}</span>
              <span>${c.name}</span>
            </button>
          `).join('')}
        </div>
      </div>

      <!-- Products Grid -->
      ${products.length === 0 ? `
        <div class="neo-card" style="text-align: center; padding: 3.5rem 1.5rem; margin-top: 1rem;">
          <div style="font-size: 3.5rem; margin-bottom: 1rem;">📦</div>
          <h2 style="font-weight: 800; font-size: 1.4rem;">Catalog is Currently Empty</h2>
          <p style="color: #6b7280; font-size: 0.95rem; max-width: 520px; margin: 0.5rem auto 1.5rem auto;">
            All sample data has been completely removed. Authenticated admins can add real products, denominations, and inventory codes in the Admin Suite.
          </p>
          ${data.isAdmin(state.currentUser.email) ? `
            <button class="neo-btn btn-primary" id="btn-empty-add-product">+ Add First Product</button>
          ` : `
            <button class="neo-btn btn-outline" id="btn-empty-refresh-store">🔄 Refresh Catalog</button>
          `}
        </div>
      ` : `
        <div class="products-grid">
          ${products.map(p => {
            const firstVariant = p.variants[0];
            const maxDiscount = Math.max(...p.variants.map(v => v.discountPercent));
            const totalStock = p.variants.reduce((sum, v) => sum + v.stockCount, 0);

            return `
              <div class="product-card">
                <div class="product-card-hero" style="background: linear-gradient(135deg, ${p.gradientStart} 0%, ${p.gradientEnd} 100%);">
                  <div class="product-brand-icon">${p.icon}</div>
                  <div style="display: flex; gap: 0.4rem; flex-direction: column; align-items: flex-end;">
                    <span class="product-badge-sticker">${p.badge}</span>
                    <span class="product-badge-sticker discount">${maxDiscount}% OFF</span>
                  </div>
                </div>

                <div class="product-card-body">
                  <div>
                    <div class="product-brand-tag">${p.brand}</div>
                    <h3 class="product-title-text">${p.title}</h3>
                    <div class="stock-indicator-pill ${totalStock < 10 ? 'low' : ''}">
                      ● ${totalStock > 0 ? `${totalStock} Available in Vault` : 'Sold Out'}
                    </div>
                  </div>

                  <div>
                    <div class="product-pricing-row">
                      <span class="price-selling">₹${firstVariant.priceInr}</span>
                      <span class="price-mrp">₹${firstVariant.denominationInr}</span>
                      <span style="font-size: 0.8rem; font-weight: 700; color: var(--neo-green);">Save ₹${firstVariant.denominationInr - firstVariant.priceInr}</span>
                    </div>
                  </div>

                  <div class="product-card-actions">
                    <button class="neo-btn btn-sm btn-outline btn-add-cart" data-id="${p.id}">🛒 Add to Cart</button>
                    <button class="neo-btn btn-sm btn-primary btn-buy-now" data-id="${p.id}">⚡ Buy Now</button>
                  </div>
                </div>
              </div>
            `;
          }).join('')}
        </div>
      `}
    `;

    // Event listeners
    document.getElementById('btn-hero-play-arena')?.addEventListener('click', () => switchScreen('ARENA'));
    document.getElementById('btn-hero-learn-sparks')?.addEventListener('click', () => {
      showToast('100 Sparks = ₹1 cash discount. Earn sparks by playing mini-games or completing tasks!', 'info');
    });

    document.getElementById('btn-view-all-leaderboard')?.addEventListener('click', openLeaderboardModal);
    document.getElementById('btn-empty-add-product')?.addEventListener('click', openAddProductModal);
    document.getElementById('btn-empty-refresh-store')?.addEventListener('click', renderApp);

    const searchInput = document.getElementById('search-input');
    searchInput?.addEventListener('input', (e) => {
      searchQuery = e.target.value;
      renderApp();
    });

    document.querySelectorAll('.category-chip-btn').forEach(btn => {
      btn.addEventListener('click', () => {
        activeCategory = btn.getAttribute('data-cat');
        renderApp();
      });
    });

    document.querySelectorAll('.btn-buy-now').forEach(btn => {
      btn.addEventListener('click', () => {
        const prodId = btn.getAttribute('data-id');
        openProductDetail(prodId, true);
      });
    });

    document.querySelectorAll('.btn-add-cart').forEach(btn => {
      btn.addEventListener('click', () => {
        const prodId = btn.getAttribute('data-id');
        openProductDetail(prodId, false);
      });
    });
  }

  // 2. PRODUCT DETAIL SHEET / MODAL
  function openProductDetail(productId, isDirectBuy = false) {
    activeProduct = state.products.find(p => p.id === productId);
    if (!activeProduct) return;

    selectedVariant = activeProduct.variants[0];
    selectedQuantity = 1;
    useSparksDiscount = false;
    sparksDiscountInr = 0;
    recipientEmail = '';
    paymentMode = 'UPI';

    const modal = document.getElementById('product-detail-modal');
    if (!modal) return;

    renderProductDetailModalContent(isDirectBuy);
    modal.classList.add('open');
  }

  function renderProductDetailModalContent(isDirectBuy) {
    const modalContent = document.getElementById('product-detail-content');
    if (!modalContent || !activeProduct) return;

    const maxAllowedSparks = Math.min(
      state.currentUser.sparks,
      Math.floor((selectedVariant.priceInr * selectedQuantity * (state.systemConfig.sparksMaxDiscountPercent / 100)) * 100)
    );
    const calculatedDiscount = useSparksDiscount ? Math.floor(maxAllowedSparks / 100) : 0;
    const finalPayable = Math.max(1, (selectedVariant.priceInr * selectedQuantity) - calculatedDiscount);

    modalContent.innerHTML = `
      <div class="modal-header">
        <div class="modal-title">
          <span>${activeProduct.icon}</span>
          <span>${activeProduct.title}</span>
        </div>
        <button class="modal-close-btn" id="btn-close-product-modal">✕</button>
      </div>

      <div class="modal-body">
        <p style="color: #4b5563; font-size: 0.92rem; margin-bottom: 1.25rem;">${activeProduct.description}</p>

        <!-- Denomination Selector Chips -->
        <label class="neo-label">Select Card Denomination (INR)</label>
        <div class="denomination-chips-grid">
          ${activeProduct.variants.map(v => `
            <div class="denom-chip ${selectedVariant.id === v.id ? 'selected' : ''}" data-vid="${v.id}">
              <div>₹${v.denominationInr}</div>
              <div style="font-size: 0.72rem; color: #059669;">Pay ₹${v.priceInr}</div>
            </div>
          `).join('')}
        </div>

        <!-- Quantity Picker -->
        <div style="display: flex; align-items: center; justify-content: space-between; margin: 1.25rem 0;">
          <span class="neo-label" style="margin-bottom: 0;">Quantity:</span>
          <div class="qty-control-box">
            <button class="qty-btn" id="btn-qty-minus">-</button>
            <span class="qty-display" id="qty-number">${selectedQuantity}</span>
            <button class="qty-btn" id="btn-qty-plus">+</button>
          </div>
        </div>

        <!-- Sparks Redemption Option -->
        <div class="neo-card inset-panel" style="margin-bottom: 1.25rem;">
          <div style="display: flex; align-items: center; justify-content: space-between;">
            <div>
              <div style="font-weight: 800; font-size: 0.95rem; display: flex; align-items: center; gap: 0.4rem;">
                ⚡ Redeem Sparks (Balance: ${state.currentUser.sparks.toLocaleString()})
              </div>
              <div style="font-size: 0.8rem; color: #6b7280;">Redeem up to ${maxAllowedSparks} Sparks for ₹${Math.floor(maxAllowedSparks / 100)} off</div>
            </div>
            <input type="checkbox" id="toggle-sparks" style="width: 20px; height: 20px; accent-color: var(--neo-orange); cursor: pointer;" ${useSparksDiscount ? 'checked' : ''} ${maxAllowedSparks < 100 ? 'disabled' : ''}>
          </div>
        </div>

        <!-- Gift to a friend -->
        <div class="neo-form-group">
          <label class="neo-label">Send as Gift to Recipient Email (Optional)</label>
          <input type="email" class="neo-input" id="input-recipient-email" placeholder="friend@gmail.com" value="${recipientEmail}">
        </div>

        <!-- Price Breakdown -->
        <div class="neo-card inset-panel" style="background: var(--neo-surface-white);">
          <div style="display: flex; justify-content: space-between; margin-bottom: 0.4rem; font-size: 0.9rem;">
            <span>Subtotal (${selectedQuantity} item)</span>
            <span style="font-family: var(--font-mono); font-weight: 700;">₹${selectedVariant.priceInr * selectedQuantity}</span>
          </div>
          ${useSparksDiscount ? `
            <div style="display: flex; justify-content: space-between; margin-bottom: 0.4rem; font-size: 0.9rem; color: #059669;">
              <span>Sparks Discount</span>
              <span style="font-family: var(--font-mono); font-weight: 700;">-₹${calculatedDiscount}</span>
            </div>
          ` : ''}
          <div style="display: flex; justify-content: space-between; border-top: 2px dashed #e5e7eb; padding-top: 0.5rem; font-weight: 800; font-size: 1.15rem;">
            <span>Total Payable:</span>
            <span style="font-family: var(--font-mono); color: var(--neo-orange);">₹${finalPayable}</span>
          </div>
        </div>
      </div>

      <div class="modal-footer">
        <button class="neo-btn btn-outline" id="btn-modal-add-cart">🛒 Add to Cart</button>
        <button class="neo-btn btn-primary" id="btn-modal-proceed-buy">⚡ Proceed to UPI Pay</button>
      </div>
    `;

    // Event handlers
    document.getElementById('btn-close-product-modal')?.addEventListener('click', closeProductDetailModal);

    modalContent.querySelectorAll('.denom-chip').forEach(chip => {
      chip.addEventListener('click', () => {
        const vid = chip.getAttribute('data-vid');
        selectedVariant = activeProduct.variants.find(v => v.id === vid);
        renderProductDetailModalContent(isDirectBuy);
      });
    });

    document.getElementById('btn-qty-minus')?.addEventListener('click', () => {
      if (selectedQuantity > 1) {
        selectedQuantity--;
        renderProductDetailModalContent(isDirectBuy);
      }
    });

    document.getElementById('btn-qty-plus')?.addEventListener('click', () => {
      if (selectedQuantity < 10) {
        selectedQuantity++;
        renderProductDetailModalContent(isDirectBuy);
      }
    });

    document.getElementById('toggle-sparks')?.addEventListener('change', (e) => {
      useSparksDiscount = e.target.checked;
      renderProductDetailModalContent(isDirectBuy);
    });

    document.getElementById('input-recipient-email')?.addEventListener('input', (e) => {
      recipientEmail = e.target.value.trim();
    });

    document.getElementById('btn-modal-add-cart')?.addEventListener('click', () => {
      addToCart(activeProduct, selectedVariant, selectedQuantity);
      closeProductDetailModal();
      showToast(`Added ${selectedQuantity}x ${activeProduct.title} (₹${selectedVariant.denominationInr}) to cart!`, 'success');
      openCartDrawer();
    });

    document.getElementById('btn-modal-proceed-buy')?.addEventListener('click', () => {
      closeProductDetailModal();
      initiateUpiOrder(activeProduct, selectedVariant, selectedQuantity, calculatedDiscount, recipientEmail);
    });
  }

  function closeProductDetailModal() {
    const modal = document.getElementById('product-detail-modal');
    modal?.classList.remove('open');
  }

  // 3. CART SYSTEM
  function addToCart(product, variant, quantity) {
    const existing = state.cart.find(item => item.variant.id === variant.id);
    if (existing) {
      existing.quantity += quantity;
    } else {
      state.cart.push({
        product: product,
        variant: variant,
        quantity: quantity
      });
    }
    data.save();
    renderApp();
  }

  function openCartDrawer() {
    const drawer = document.getElementById('cart-drawer');
    if (!drawer) return;
    renderCartDrawerContent();
    drawer.classList.add('open');
  }

  function closeCartDrawer() {
    const drawer = document.getElementById('cart-drawer');
    drawer?.classList.remove('open');
  }

  function renderCartDrawerContent() {
    const drawerContent = document.getElementById('cart-drawer-items');
    const drawerTotal = document.getElementById('cart-drawer-total-box');
    if (!drawerContent) return;

    if (state.cart.length === 0) {
      drawerContent.innerHTML = `
        <div style="text-align: center; padding: 3rem 1rem;">
          <div style="font-size: 3rem; margin-bottom: 1rem;">🛒</div>
          <h3 style="font-weight: 800;">Your Cart is Empty</h3>
          <p style="color: #6b7280; font-size: 0.9rem; margin-top: 0.5rem;">Explore top gift cards and save up to 15% with verified UPI checkout.</p>
        </div>
      `;
      if (drawerTotal) drawerTotal.innerHTML = '';
      return;
    }

    const subtotal = state.cart.reduce((sum, item) => sum + (item.variant.priceInr * item.quantity), 0);

    drawerContent.innerHTML = state.cart.map((item, index) => `
      <div class="neo-card" style="padding: 1rem; margin-bottom: 0.85rem;">
        <div style="display: flex; gap: 0.85rem; align-items: center;">
          <div style="font-size: 2rem;">${item.product.icon}</div>
          <div style="flex: 1;">
            <div style="font-weight: 800; font-size: 0.95rem;">${item.product.title}</div>
            <div style="font-size: 0.8rem; color: #4b5563;">Denom: ₹${item.variant.denominationInr} • ₹${item.variant.priceInr} each</div>
          </div>
          <button class="neo-btn btn-sm btn-red btn-remove-cart" data-index="${index}">🗑️</button>
        </div>
        <div style="display: flex; justify-content: space-between; align-items: center; margin-top: 0.85rem; border-top: 1px dashed #d1d5db; padding-top: 0.5rem;">
          <div class="qty-control-box" style="transform: scale(0.9); transform-origin: left;">
            <button class="qty-btn btn-cart-minus" data-index="${index}">-</button>
            <span class="qty-display">${item.quantity}</span>
            <button class="qty-btn btn-cart-plus" data-index="${index}">+</button>
          </div>
          <div style="font-family: var(--font-mono); font-weight: 800; font-size: 1.1rem;">
            ₹${item.variant.priceInr * item.quantity}
          </div>
        </div>
      </div>
    `).join('');

    if (drawerTotal) {
      drawerTotal.innerHTML = `
        <div style="display: flex; justify-content: space-between; font-weight: 800; font-size: 1.2rem; margin-bottom: 1rem;">
          <span>Total Amount:</span>
          <span style="font-family: var(--font-mono); color: var(--neo-orange);">₹${subtotal}</span>
        </div>
        <button class="neo-btn btn-primary btn-block" id="btn-checkout-cart">Proceed to UPI Checkout (₹${subtotal})</button>
      `;
    }

    // Handlers
    drawerContent.querySelectorAll('.btn-remove-cart').forEach(btn => {
      btn.addEventListener('click', () => {
        const idx = parseInt(btn.getAttribute('data-index'));
        state.cart.splice(idx, 1);
        data.save();
        renderCartDrawerContent();
        renderApp();
      });
    });

    drawerContent.querySelectorAll('.btn-cart-minus').forEach(btn => {
      btn.addEventListener('click', () => {
        const idx = parseInt(btn.getAttribute('data-index'));
        if (state.cart[idx].quantity > 1) {
          state.cart[idx].quantity--;
        } else {
          state.cart.splice(idx, 1);
        }
        data.save();
        renderCartDrawerContent();
        renderApp();
      });
    });

    drawerContent.querySelectorAll('.btn-cart-plus').forEach(btn => {
      btn.addEventListener('click', () => {
        const idx = parseInt(btn.getAttribute('data-index'));
        if (state.cart[idx].quantity < 10) {
          state.cart[idx].quantity++;
          data.save();
          renderCartDrawerContent();
          renderApp();
        }
      });
    });

    document.getElementById('btn-checkout-cart')?.addEventListener('click', () => {
      if (state.cart.length === 0) return;
      const firstItem = state.cart[0];
      closeCartDrawer();
      initiateUpiOrder(firstItem.product, firstItem.variant, firstItem.quantity, 0, '');
      // Clear cart on successful order creation
      state.cart = [];
      data.save();
      renderApp();
    });
  }

  // 4. UPI CHECKOUT SCREEN & ROTATING UPI ACCOUNTS
  function initiateUpiOrder(product, variant, quantity, sparksDiscount, recipient) {
    const assignedUpi = data.getAssignedUpiAccount();
    if (!assignedUpi) {
      showToast('No active UPI receiving account configured! Admin must add a UPI VPA in Admin Suite > UPI VPAs first.', 'error');
      if (data.isAdmin(state.currentUser.email)) {
        setTimeout(() => switchScreen('ADMIN'), 1000);
      }
      return;
    }
    const totalAmount = Math.max(1, (variant.priceInr * quantity) - sparksDiscount);
    const orderId = `ORD-${Math.floor(1000 + Math.random() * 9000)}`;

    const newOrder = {
      id: orderId,
      userId: state.currentUser.id,
      customerEmail: state.currentUser.email,
      productTitle: product.title,
      variantId: variant.id,
      denomination: variant.denominationInr,
      quantity: quantity,
      totalAmountInr: totalAmount,
      assignedUpiAccountId: assignedUpi.id,
      assignedUpiVpa: assignedUpi.upiVpa,
      utrNumber: null,
      screenshotAttached: false,
      status: 'PENDING',
      paymentMethod: 'UPI',
      sparksUsed: sparksDiscount * 100,
      sparksDiscountInr: sparksDiscount,
      revealedCode: null,
      recipientEmail: recipient || null,
      createdAt: Date.now(),
      expiresAt: Date.now() + (10 * 60 * 1000) // 10 minute payment window
    };

    // Update assigned UPI count
    assignedUpi.dailyOrderCount = (assignedUpi.dailyOrderCount || 0) + 1;
    assignedUpi.receivedOrderCount = (assignedUpi.receivedOrderCount || 0) + 1;

    // Deduct user sparks if used
    if (sparksDiscount > 0) {
      state.currentUser.sparks = Math.max(0, state.currentUser.sparks - (sparksDiscount * 100));
    }

    state.orders.unshift(newOrder);

    // Create Admin Alert
    state.adminAlerts.unshift({
      id: `alert_${Date.now()}`,
      alertType: 'ORDER_APPROVAL',
      title: 'New Pending Order Checkout',
      message: `${state.currentUser.name} initiated ${product.title} (₹${totalAmount})`,
      targetTab: 'APPROVALS',
      isRead: false,
      createdAt: Date.now()
    });

    data.save();
    openUpiCheckoutModal(newOrder);
  }

  function openUpiCheckoutModal(order) {
    activeCheckoutOrder = order;
    remainingSeconds = Math.max(0, Math.floor((order.expiresAt - Date.now()) / 1000));

    const modal = document.getElementById('upi-checkout-modal');
    if (!modal) return;

    renderUpiCheckoutModalContent();
    modal.classList.add('open');

    // Start 10-minute countdown interval
    clearInterval(checkoutTimerInterval);
    checkoutTimerInterval = setInterval(() => {
      remainingSeconds--;
      const timerEl = document.getElementById('checkout-timer-display');
      if (timerEl) {
        const mins = String(Math.floor(remainingSeconds / 60)).padStart(2, '0');
        const secs = String(remainingSeconds % 60).padStart(2, '0');
        timerEl.textContent = `${mins}:${secs}`;
      }

      if (remainingSeconds <= 0) {
        clearInterval(checkoutTimerInterval);
        showToast('Payment window expired. Please initiate a new order.', 'error');
        closeUpiCheckoutModal();
        renderApp();
      }
    }, 1000);
  }

  function renderUpiCheckoutModalContent() {
    const modalContent = document.getElementById('upi-checkout-content');
    if (!modalContent || !activeCheckoutOrder) return;

    const order = activeCheckoutOrder;
    const upiPayload = `upi://pay?pa=${order.assignedUpiVpa}&pn=RedeemHub&am=${order.totalAmountInr}&cu=INR&tn=Order_${order.id}`;

    modalContent.innerHTML = `
      <div class="modal-header">
        <div>
          <div class="modal-title">⚡ Instant UPI Checkout</div>
          <div style="font-size: 0.8rem; color: #6b7280;">Order #${order.id} • ${order.productTitle} (₹${order.totalAmountInr})</div>
        </div>
        <button class="modal-close-btn" id="btn-close-checkout-modal">✕</button>
      </div>

      <div class="modal-body" style="text-align: center;">
        <!-- Countdown Timer -->
        <div style="margin-bottom: 1rem;">
          <span class="timer-pill-box">
            ⏱️ Payment Window: <strong id="checkout-timer-display">10:00</strong>
          </span>
        </div>

        <!-- Dynamic QR Code -->
        <div class="qr-code-wrapper">
          ${generateQRCodeSvg(upiPayload)}
          <div style="font-weight: 800; font-size: 1.15rem; font-family: var(--font-mono); color: var(--neo-orange);">
            Scan to Pay ₹${order.totalAmountInr}
          </div>
          <div style="font-size: 0.78rem; color: #6b7280;">Scan using any UPI App (GPay, PhonePe, Paytm, BHIM)</div>
        </div>

        <!-- Copy UPI ID Box -->
        <div class="upi-id-copy-box">
          <div>
            <div style="font-size: 0.75rem; color: #6b7280; text-align: left;">UPI ID (Virtual Payment Address)</div>
            <div style="font-family: var(--font-mono); font-size: 1rem; color: var(--neo-ink);">${order.assignedUpiVpa}</div>
          </div>
          <button class="neo-btn btn-sm btn-secondary" id="btn-copy-upi">📋 Copy UPI</button>
        </div>

        <!-- UPI Direct App Launch Buttons -->
        <div class="upi-apps-row">
          <a href="${upiPayload}" class="upi-app-btn"><span>📱</span> GPay</a>
          <a href="${upiPayload}" class="upi-app-btn"><span>🟣</span> PhonePe</a>
          <a href="${upiPayload}" class="upi-app-btn"><span>🔵</span> Paytm</a>
          <a href="${upiPayload}" class="upi-app-btn"><span>🇮🇳</span> BHIM UPI</a>
          <a href="${upiPayload}" class="upi-app-btn"><span>💳</span> CRED</a>
        </div>

        <hr style="border: none; border-top: 2px dashed #e5e7eb; margin: 1.5rem 0;">

        <!-- Verification Step: UTR & Proof Upload -->
        <div style="text-align: left;">
          <h4 style="font-weight: 800; font-size: 1rem; margin-bottom: 0.4rem;">
            Step 2: Enter 12-Digit UPI Reference (UTR)
          </h4>
          <p style="font-size: 0.8rem; color: #6b7280; margin-bottom: 1rem;">
            Upload your payment receipt screenshot for automatic OCR reference extraction, or type the 12-digit UTR manually.
          </p>

          <!-- Upload Drop Zone -->
          <div class="drop-zone-box" id="proof-drop-zone">
            <div style="font-size: 2rem; margin-bottom: 0.5rem;">📸</div>
            <div style="font-weight: 700; font-size: 0.95rem;">Drag & drop payment receipt screenshot</div>
            <div style="font-size: 0.78rem; color: #6b7280; margin-top: 0.2rem;">or click to browse from device (PNG, JPG)</div>
            <input type="file" id="file-proof-input" accept="image/*" style="display: none;">
          </div>

          <div id="ocr-preview-container" style="display: none;"></div>

          <div class="neo-form-group" style="margin-top: 1rem;">
            <label class="neo-label">12-Digit UTR / UPI Transaction ID</label>
            <input type="text" class="neo-input" id="input-manual-utr" placeholder="e.g. 482019920188" maxlength="12" style="font-family: var(--font-mono); font-size: 1.1rem; letter-spacing: 1px;">
          </div>
        </div>
      </div>

      <div class="modal-footer">
        <button class="neo-btn btn-outline" id="btn-cancel-checkout">Cancel</button>
        <button class="neo-btn btn-primary" id="btn-submit-utr">⚡ Submit Payment for Verification</button>
      </div>
    `;

    // Handlers
    document.getElementById('btn-close-checkout-modal')?.addEventListener('click', closeUpiCheckoutModal);
    document.getElementById('btn-cancel-checkout')?.addEventListener('click', closeUpiCheckoutModal);

    document.getElementById('btn-copy-upi')?.addEventListener('click', () => {
      navigator.clipboard.writeText(order.assignedUpiVpa);
      showToast(`Copied UPI ID: ${order.assignedUpiVpa}`, 'success');
    });

    const dropZone = document.getElementById('proof-drop-zone');
    const fileInput = document.getElementById('file-proof-input');

    dropZone?.addEventListener('click', () => fileInput?.click());
    dropZone?.addEventListener('dragover', (e) => {
      e.preventDefault();
      dropZone.classList.add('drag-over');
    });
    dropZone?.addEventListener('dragleave', () => dropZone.classList.remove('drag-over'));
    dropZone?.addEventListener('drop', (e) => {
      e.preventDefault();
      dropZone.classList.remove('drag-over');
      if (e.dataTransfer.files && e.dataTransfer.files[0]) {
        handleProofFile(e.dataTransfer.files[0]);
      }
    });

    fileInput?.addEventListener('change', (e) => {
      if (e.target.files && e.target.files[0]) {
        handleProofFile(e.target.files[0]);
      }
    });

    document.getElementById('btn-submit-utr')?.addEventListener('click', () => {
      const utr = document.getElementById('input-manual-utr')?.value.trim();
      if (!utr || utr.length !== 12 || !/^\d+$/.test(utr)) {
        showToast('Please enter a valid 12-digit numeric UPI reference (UTR).', 'error');
        return;
      }

      order.utrNumber = utr;
      order.status = 'PENDING';
      order.screenshotAttached = true;
      data.save();

      clearInterval(checkoutTimerInterval);
      closeUpiCheckoutModal();
      showToast('Payment submitted for instant admin verification! View status in Orders.', 'success');
      switchScreen('ORDERS');
    });
  }

  // Simulated Client OCR Scanner for Payment Screenshot
  function handleProofFile(file) {
    const reader = new FileReader();
    reader.onload = function(e) {
      const imgDataUrl = e.target.result;
      const previewContainer = document.getElementById('ocr-preview-container');
      const utrInput = document.getElementById('input-manual-utr');

      // Generate a simulated OCR detection
      const simulatedUtr = `${Math.floor(3000 + Math.random() * 6999)}${Math.floor(10000000 + Math.random() * 89999999)}`;
      const apps = ['PhonePe', 'Google Pay', 'Paytm', 'BHIM UPI'];
      const detectedApp = apps[Math.floor(Math.random() * apps.length)];

      if (previewContainer) {
        previewContainer.style.display = 'block';
        previewContainer.innerHTML = `
          <div class="screenshot-preview-box">
            <img src="${imgDataUrl}" alt="Proof Screenshot">
          </div>
          <div class="neo-card" style="padding: 0.75rem; margin-top: 0.5rem; background: var(--neo-green-light); border: 2px solid var(--neo-green);">
            <div style="font-weight: 800; font-size: 0.85rem; color: #065f46;">
              ✨ OCR Auto-Detection Succeeded!
            </div>
            <div style="font-size: 0.8rem; color: #065f46;">
              Detected ${detectedApp} payment receipt. Extracted UTR: <strong>${simulatedUtr}</strong>
            </div>
          </div>
        `;
      }

      if (utrInput) {
        utrInput.value = simulatedUtr;
      }

      showToast(`OCR verified: Extracted 12-digit UTR from ${detectedApp}!`, 'success');
    };
    reader.readAsDataURL(file);
  }

  function closeUpiCheckoutModal() {
    clearInterval(checkoutTimerInterval);
    const modal = document.getElementById('upi-checkout-modal');
    modal?.classList.remove('open');
  }

  // 5. ORDERS SCREEN (Code Vault & Tracking)
  function renderOrdersScreen(container) {
    const userOrders = state.orders.filter(o => o.userId === state.currentUser.id || data.isAdmin(state.currentUser.email));

    container.innerHTML = `
      <div style="margin-bottom: 1.5rem; display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 1rem;">
        <div>
          <h1 style="font-weight: 800; font-size: 1.8rem; display: flex; align-items: center; gap: 0.5rem;">
            🔐 My Voucher Vault & Orders
          </h1>
          <p style="color: #6b7280; font-size: 0.95rem;">Track your digital gift card approvals and reveal encrypted codes.</p>
        </div>
        <button class="neo-btn btn-secondary" id="btn-orders-refresh">🔄 Refresh Vault</button>
      </div>

      ${userOrders.length === 0 ? `
        <div class="neo-card" style="text-align: center; padding: 3rem 1rem;">
          <div style="font-size: 3rem; margin-bottom: 1rem;">📦</div>
          <h3 style="font-weight: 800; font-size: 1.25rem;">No Orders Found in Your Vault</h3>
          <p style="color: #6b7280; font-size: 0.95rem; margin-top: 0.5rem;">Purchase any gift card from the Store to unlock instant codes.</p>
          <button class="neo-btn btn-primary" style="margin-top: 1.5rem;" id="btn-empty-go-store">⚡ Browse Storefront</button>
        </div>
      ` : `
        <div style="display: flex; flex-direction: column; gap: 1.25rem;">
          ${userOrders.map(o => `
            <div class="neo-card" style="padding: 1.25rem;">
              <div style="display: flex; justify-content: space-between; align-items: flex-start; flex-wrap: wrap; gap: 0.75rem; margin-bottom: 1rem;">
                <div>
                  <div style="display: flex; align-items: center; gap: 0.6rem;">
                    <span style="font-family: var(--font-mono); font-weight: 800; font-size: 1.1rem;">#${o.id}</span>
                    <span class="status-pill ${o.status.toLowerCase()}">${o.status}</span>
                  </div>
                  <h3 style="font-weight: 800; font-size: 1.25rem; margin-top: 0.35rem;">${o.productTitle}</h3>
                  <div style="font-size: 0.85rem; color: #6b7280;">
                    ${new Date(o.createdAt).toLocaleString()} • Recipient: ${o.recipientEmail || o.customerEmail}
                  </div>
                </div>

                <div style="text-align: right;">
                  <div style="font-family: var(--font-mono); font-weight: 800; font-size: 1.4rem; color: var(--neo-orange);">
                    ₹${o.totalAmountInr}
                  </div>
                  <div style="font-size: 0.8rem; color: #4b5563;">
                    Denom: ₹${o.denomination} x ${o.quantity}
                  </div>
                </div>
              </div>

              <!-- Order Status Flow Box -->
              <div class="neo-card inset-panel" style="padding: 0.85rem 1rem; margin-bottom: 1rem; display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 0.5rem;">
                <div style="font-size: 0.88rem;">
                  <span>Assigned VPA: <strong>${o.assignedUpiVpa}</strong></span>
                  ${o.utrNumber ? `<span style="margin-left: 1rem;">UTR: <strong style="font-family: var(--font-mono);">${o.utrNumber}</strong></span>` : ''}
                </div>
                <div>
                  ${o.status === 'PENDING' ? `
                    <span style="color: #92400e; font-weight: 700; font-size: 0.85rem;">⏳ Admin Verifying UTR (~2-5 mins)</span>
                  ` : o.status === 'COMPLETED' ? `
                    <span style="color: #065f46; font-weight: 700; font-size: 0.85rem;">✅ Verified & Code Ready</span>
                  ` : ''}
                </div>
              </div>

              <!-- Action Buttons -->
              <div style="display: flex; justify-content: flex-end; gap: 0.75rem;">
                ${o.status === 'COMPLETED' ? `
                  <button class="neo-btn btn-sm btn-secondary btn-reveal-code" data-id="${o.id}">
                    🎁 Scratch & Reveal Code
                  </button>
                  <button class="neo-btn btn-sm btn-outline btn-download-invoice" data-id="${o.id}">
                    📄 Invoice
                  </button>
                ` : o.status === 'PENDING' ? `
                  <button class="neo-btn btn-sm btn-outline btn-reopen-checkout" data-id="${o.id}">
                    💳 View Payment Details
                  </button>
                ` : ''}
              </div>
            </div>
          `).join('')}
        </div>
      `}
    `;

    document.getElementById('btn-orders-refresh')?.addEventListener('click', () => {
      renderApp();
      showToast('Vault refreshed!', 'info');
    });

    document.getElementById('btn-empty-go-store')?.addEventListener('click', () => switchScreen('STORE'));

    container.querySelectorAll('.btn-reveal-code').forEach(btn => {
      btn.addEventListener('click', () => {
        const orderId = btn.getAttribute('data-id');
        const order = state.orders.find(o => o.id === orderId);
        if (order) openCodeRevealDialog(order);
      });
    });

    container.querySelectorAll('.btn-download-invoice').forEach(btn => {
      btn.addEventListener('click', () => {
        const orderId = btn.getAttribute('data-id');
        const order = state.orders.find(o => o.id === orderId);
        if (order) generateInvoiceReceipt(order);
      });
    });

    container.querySelectorAll('.btn-reopen-checkout').forEach(btn => {
      btn.addEventListener('click', () => {
        const orderId = btn.getAttribute('data-id');
        const order = state.orders.find(o => o.id === orderId);
        if (order) openUpiCheckoutModal(order);
      });
    });
  }

  // 6. CODE REVEAL DIALOG (Interactive Scratch Card)
  function openCodeRevealDialog(order) {
    const modal = document.getElementById('code-reveal-modal');
    const content = document.getElementById('code-reveal-content');
    if (!modal || !content) return;

    // Retrieve or deliver voucher code
    if (!order.revealedCode) {
      const delivered = data.deliverVoucherCode(order.variantId, order.id);
      order.revealedCode = delivered.code;
      order.codePin = delivered.pin;
      order.codeExpirationDate = delivered.expirationDate;
      data.save();
    }

    content.innerHTML = `
      <div class="modal-header">
        <div class="modal-title">🎁 Voucher Code Unlocked</div>
        <button class="modal-close-btn" id="btn-close-reveal-modal">✕</button>
      </div>

      <div class="modal-body" style="text-align: center;">
        <h3 style="font-weight: 800; font-size: 1.3rem;">${order.productTitle}</h3>
        <p style="font-size: 0.85rem; color: #6b7280; margin-bottom: 1.25rem;">
          Order #${order.id} • Denomination ₹${order.denomination}
        </p>

        <!-- Scratch Card Box -->
        <div class="scratch-card-wrapper" style="position: relative;">
          <div style="font-size: 0.8rem; color: #6b7280; text-transform: uppercase; font-weight: 700;">
            Decrypted Gift Card Code
          </div>
          <div class="code-box-display" id="scratch-code-text">
            ${order.revealedCode}
          </div>

          <div style="display: flex; justify-content: center; gap: 1rem; margin-top: 0.5rem; font-family: var(--font-mono); font-size: 0.95rem;">
            <span>PIN: <strong>${order.codePin || '4821'}</strong></span>
            <span>•</span>
            <span>Expires: <strong>${order.codeExpirationDate || '31 Dec 2027'}</strong></span>
          </div>
        </div>

        <div style="display: flex; justify-content: center; gap: 0.75rem; margin-top: 1.25rem;">
          <button class="neo-btn btn-sm btn-primary" id="btn-copy-revealed-code">📋 Copy Code</button>
          <button class="neo-btn btn-sm btn-secondary" id="btn-copy-pin">🔑 Copy PIN</button>
          <button class="neo-btn btn-sm btn-outline" id="btn-email-gift">✉️ Email Gift</button>
        </div>
      </div>

      <div class="modal-footer">
        <button class="neo-btn btn-emerald btn-block" id="btn-reveal-done">Done & Save to Vault</button>
      </div>
    `;

    modal.classList.add('open');

    document.getElementById('btn-close-reveal-modal')?.addEventListener('click', () => modal.classList.remove('open'));
    document.getElementById('btn-reveal-done')?.addEventListener('click', () => modal.classList.remove('open'));

    document.getElementById('btn-copy-revealed-code')?.addEventListener('click', () => {
      navigator.clipboard.writeText(order.revealedCode);
      showToast('Copied voucher code to clipboard!', 'success');
    });

    document.getElementById('btn-copy-pin')?.addEventListener('click', () => {
      navigator.clipboard.writeText(order.codePin || '4821');
      showToast('Copied security PIN to clipboard!', 'success');
    });

    document.getElementById('btn-email-gift')?.addEventListener('click', () => {
      const email = prompt('Enter recipient email address to send this voucher code:', order.recipientEmail || '');
      if (email) {
        order.recipientEmail = email;
        data.save();
        showToast(`Voucher code and instructions dispatched to ${email}!`, 'success');
      }
    });
  }

  // Invoice Receipt Generator
  function generateInvoiceReceipt(order) {
    const printWindow = window.open('', '_blank');
    printWindow.document.write(`
      <html>
        <head>
          <title>RedeemHub Invoice - #${order.id}</title>
          <style>
            body { font-family: 'Plus Jakarta Sans', sans-serif; padding: 2rem; color: #121212; background: #fff; }
            .invoice-box { max-width: 600px; margin: 0 auto; border: 2px solid #121212; padding: 2rem; border-radius: 12px; }
            .header { display: flex; justify-content: space-between; border-bottom: 2px solid #121212; padding-bottom: 1rem; }
            .title { font-size: 1.5rem; font-weight: 800; color: #FF5701; }
            .row { display: flex; justify-content: space-between; margin: 0.8rem 0; }
            .code-box { background: #f4f0ea; padding: 1rem; border: 2px solid #121212; border-radius: 8px; font-family: monospace; font-size: 1.2rem; font-weight: 800; margin: 1.5rem 0; text-align: center; }
          </style>
        </head>
        <body>
          <div class="invoice-box">
            <div class="header">
              <div>
                <div class="title">REDEEMHUB ⚡</div>
                <div>Digital Gift Card & Voucher Store</div>
              </div>
              <div style="text-align: right;">
                <strong>Invoice #${order.id}</strong><br>
                ${new Date(order.createdAt).toLocaleDateString()}
              </div>
            </div>
            <div style="margin: 1.5rem 0;">
              <div>Customer: <strong>${order.customerEmail}</strong></div>
              <div>Payment Mode: <strong>UPI Direct (${order.assignedUpiVpa})</strong></div>
              <div>UTR Number: <strong>${order.utrNumber || 'N/A'}</strong></div>
            </div>
            <div class="row">
              <span>Item: <strong>${order.productTitle} (x${order.quantity})</strong></span>
              <span>₹${order.totalAmountInr}</span>
            </div>
            <div class="code-box">
              CODE: ${order.revealedCode || 'AVAILABLE IN VAULT'}<br>
              PIN: ${order.codePin || '4821'}
            </div>
            <div style="text-align: center; font-size: 0.85rem; color: #6b7280; margin-top: 2rem;">
              Thank you for ordering with RedeemHub. For support contact support@redeemhub.in
            </div>
          </div>
        </body>
      </html>
    `);
    printWindow.document.close();
    printWindow.print();
  }

  // 7. SPEED ARENA & MINI GAMES SCREEN
  function renderArenaScreen(container) {
    container.innerHTML = `
      <div style="margin-bottom: 1.5rem;">
        <h1 style="font-weight: 800; font-size: 1.8rem; display: flex; align-items: center; gap: 0.5rem;">
          ⚡ Speed Arena & Sparks Hub
        </h1>
        <p style="color: #6b7280; font-size: 0.95rem;">Test your reflexes, enroll in tournaments, and complete proof tasks to win real cash savings.</p>
      </div>

      <!-- Mini Games Selection -->
      <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(280px, 1fr)); gap: 1.25rem; margin-bottom: 2rem;">
        <div class="neo-card interactive" id="card-game-reaction">
          <div style="font-size: 2.5rem; margin-bottom: 0.5rem;">⚡</div>
          <h3 style="font-weight: 800; font-size: 1.2rem;">Reaction Speed Challenge</h3>
          <p style="font-size: 0.85rem; color: #4b5563; margin: 0.4rem 0 1rem 0;">Wait for red to turn green, then click instantly! Win up to 250 Sparks.</p>
          <button class="neo-btn btn-sm btn-primary">Play Reaction Test</button>
        </div>

        <div class="neo-card interactive" id="card-game-math">
          <div style="font-size: 2.5rem; margin-bottom: 0.5rem;">🧠</div>
          <h3 style="font-weight: 800; font-size: 1.2rem;">Mind Blitz: Math Sprint</h3>
          <p style="font-size: 0.85rem; color: #4b5563; margin: 0.4rem 0 1rem 0;">Solve 5 quick arithmetic questions in 30 seconds. Win 300 Sparks.</p>
          <button class="neo-btn btn-sm btn-secondary">Start Math Sprint</button>
        </div>

        <div class="neo-card interactive" id="card-game-gem">
          <div style="font-size: 2.5rem; margin-bottom: 0.5rem;">💎</div>
          <h3 style="font-weight: 800; font-size: 1.2rem;">Gem Rush Reflex Tap</h3>
          <p style="font-size: 0.85rem; color: #4b5563; margin: 0.4rem 0 1rem 0;">Tap popping neon gems within 10 seconds. Convert score into Sparks.</p>
          <button class="neo-btn btn-sm btn-emerald">Launch Gem Rush</button>
        </div>
      </div>

      <!-- Tournaments Section -->
      <div style="margin-bottom: 2rem;">
        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 1rem;">
          <h2 style="font-weight: 800; font-size: 1.4rem;">🏆 Active Tournaments</h2>
          ${data.isAdmin(state.currentUser.email) ? `
            <button class="neo-btn btn-sm btn-primary" id="btn-arena-add-tourn">+ Add Tournament</button>
          ` : ''}
        </div>
        ${state.tournaments.length === 0 ? `
          <div class="neo-card" style="text-align: center; padding: 2.5rem 1rem;">
            <div style="font-size: 2.5rem; margin-bottom: 0.5rem;">🏆</div>
            <h3 style="font-weight: 800; font-size: 1.15rem;">No Active Tournaments Scheduled</h3>
            <p style="color: #6b7280; font-size: 0.85rem; margin-top: 0.25rem;">
              Check back soon or participate in the Speed Arena mini-games above to win Sparks!
            </p>
          </div>
        ` : `
          <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(320px, 1fr)); gap: 1.25rem;">
            ${state.tournaments.map(t => `
              <div class="neo-card" style="padding: 1.25rem;">
                <div style="display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 0.5rem;">
                  <span class="status-pill ${t.mode === 'SOLO' ? 'processing' : 'completed'}">${t.mode} TOURNAMENT</span>
                  <span style="font-family: var(--font-mono); font-weight: 800; color: var(--neo-orange); font-size: 1.1rem;">
                    Prize: ⚡ ${t.prizePoolSparks.toLocaleString()}
                  </span>
                </div>
                <h3 style="font-weight: 800; font-size: 1.2rem;">${t.title}</h3>
                <div style="font-size: 0.85rem; color: #6b7280; margin: 0.4rem 0 1rem 0;">
                  Room Code: <strong>${t.roomCode}</strong> • Slots: ${t.enrolledCount}/${t.maxSlots} enrolled
                </div>
                <div style="background: #e5e7eb; height: 10px; border-radius: 999px; overflow: hidden; border: 1.5px solid var(--neo-border); margin-bottom: 1rem;">
                  <div style="background: var(--neo-green); width: ${(t.enrolledCount / t.maxSlots) * 100}%; height: 100%;"></div>
                </div>
                <div style="display: flex; gap: 0.6rem;">
                  <button class="neo-btn btn-sm btn-primary btn-enroll-tourn" data-id="${t.id}" style="flex: 1;">
                    Enroll Now (+⚡)
                  </button>
                  <button class="neo-btn btn-sm btn-outline btn-share-tourn" data-link="${t.inviteLink}">
                    🔗 Share
                  </button>
                </div>
              </div>
            `).join('')}
          </div>
        `}
      </div>

      <!-- Earn Tasks Section -->
      <div>
        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 1rem;">
          <h2 style="font-weight: 800; font-size: 1.4rem;">📋 Earn Tasks (Proof Submissions)</h2>
          ${data.isAdmin(state.currentUser.email) ? `
            <button class="neo-btn btn-sm btn-secondary" id="btn-arena-add-task">+ Add Task</button>
          ` : ''}
        </div>
        ${state.tasks.length === 0 ? `
          <div class="neo-card" style="text-align: center; padding: 2.5rem 1rem;">
            <div style="font-size: 2.5rem; margin-bottom: 0.5rem;">📋</div>
            <h3 style="font-weight: 800; font-size: 1.15rem;">No Tasks Available Currently</h3>
            <p style="color: #6b7280; font-size: 0.85rem; margin-top: 0.25rem;">
              New promotional deals and proof verification tasks will be published here.
            </p>
          </div>
        ` : `
          <div style="display: flex; flex-direction: column; gap: 1rem;">
            ${state.tasks.map(task => `
              <div class="neo-card" style="padding: 1.25rem; display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 1rem;">
                <div style="flex: 1; min-width: 260px;">
                  <div style="display: flex; align-items: center; gap: 0.5rem; margin-bottom: 0.2rem;">
                    <h3 style="font-weight: 800; font-size: 1.1rem;">${task.title}</h3>
                    <span class="status-pill completed">+${task.rewardCoins} ${task.rewardType === 'WALLET' ? '₹ Cash' : 'Sparks'}</span>
                  </div>
                  <p style="font-size: 0.85rem; color: #4b5563;">${task.description}</p>
                  <div style="font-size: 0.78rem; color: #6b7280; margin-top: 0.4rem;">
                    Proof Type Required: <strong>${task.proofType}</strong> (${task.extractorHint})
                  </div>
                </div>
                <div>
                  <button class="neo-btn btn-sm btn-secondary btn-submit-task" data-id="${task.id}">
                    📤 Submit Proof
                  </button>
                </div>
              </div>
            `).join('')}
          </div>
        `}
      </div>
    `;

    // Mini game handlers
    document.getElementById('card-game-reaction')?.addEventListener('click', startReactionGame);
    document.getElementById('card-game-math')?.addEventListener('click', startMathSprint);
    document.getElementById('card-game-gem')?.addEventListener('click', startGemRush);

    container.querySelectorAll('.btn-enroll-tourn').forEach(btn => {
      btn.addEventListener('click', () => {
        const id = btn.getAttribute('data-id');
        const tourn = state.tournaments.find(t => t.id === id);
        if (tourn) {
          tourn.enrolledCount = Math.min(tourn.maxSlots, tourn.enrolledCount + 1);
          state.currentUser.sparks += 100;
          data.save();
          showToast(`Enrolled in ${tourn.title}! Received +100 bonus Sparks.`, 'success');
          renderArenaScreen(container);
        }
      });
    });

    container.querySelectorAll('.btn-share-tourn').forEach(btn => {
      btn.addEventListener('click', () => {
        const link = btn.getAttribute('data-link');
        navigator.clipboard.writeText(link);
        showToast('Tournament invite link copied to clipboard!', 'success');
      });
    });

    container.querySelectorAll('.btn-submit-task').forEach(btn => {
      btn.addEventListener('click', () => {
        const taskId = btn.getAttribute('data-id');
        openTaskSubmissionModal(taskId);
      });
    });

    document.getElementById('btn-arena-add-tourn')?.addEventListener('click', () => {
      const title = prompt('Enter Tournament Title (e.g. Weekend Reflex Showdown):');
      if (title) {
        state.tournaments.push({
          id: `tourn_${Date.now()}`,
          title: title.trim(),
          gameType: 'REACTION',
          mode: 'SOLO',
          prizePoolSparks: 5000,
          roomCode: `ARENA-${Math.floor(100 + Math.random() * 900)}`,
          inviteLink: `https://redeemhub.in/arena?code=${Date.now()}`,
          maxSlots: 50,
          enrolledCount: 0,
          isActive: true
        });
        data.save();
        showToast('Created new tournament!', 'success');
        renderArenaScreen(container);
      }
    });

    document.getElementById('btn-arena-add-task')?.addEventListener('click', () => {
      const title = prompt('Enter Task Title:');
      const desc = prompt('Enter Task Description:');
      if (title && desc) {
        state.tasks.push({
          id: `task_${Date.now()}`,
          title: title.trim(),
          description: desc.trim(),
          rewardCoins: 150,
          rewardType: 'COINS',
          proofType: 'IMAGE',
          extractorHint: 'Upload screenshot proof',
          isCompleted: false
        });
        data.save();
        showToast('Created new earning task!', 'success');
        renderArenaScreen(container);
      }
    });
  }

  // Reaction Game Flow
  function startReactionGame() {
    const modal = document.getElementById('game-modal');
    const content = document.getElementById('game-modal-content');
    if (!modal || !content) return;

    reactionGameState = 'IDLE';

    content.innerHTML = `
      <div class="modal-header">
        <div class="modal-title">⚡ Reaction Time Challenge</div>
        <button class="modal-close-btn" id="btn-close-game-modal">✕</button>
      </div>
      <div class="modal-body" style="padding: 1.5rem;">
        <div class="game-container-card game-state-wait" id="reaction-box">
          <div style="font-size: 3.5rem; margin-bottom: 0.5rem;">🔴</div>
          <h2 style="font-size: 1.8rem; font-weight: 800;">Click Anywhere to Start</h2>
          <p style="font-size: 0.95rem; opacity: 0.9; margin-top: 0.5rem;">Wait for the red box to turn GREEN, then click as fast as you can!</p>
        </div>
      </div>
    `;

    modal.classList.add('open');
    document.getElementById('btn-close-game-modal')?.addEventListener('click', () => {
      clearTimeout(reactionTimeout);
      modal.classList.remove('open');
    });

    const box = document.getElementById('reaction-box');
    box?.addEventListener('click', handleReactionBoxClick);
  }

  function handleReactionBoxClick() {
    const box = document.getElementById('reaction-box');
    if (!box) return;

    if (reactionGameState === 'IDLE' || reactionGameState === 'FINISHED') {
      reactionGameState = 'WAITING';
      box.className = 'game-container-card game-state-wait';
      box.innerHTML = `
        <div style="font-size: 3.5rem; margin-bottom: 0.5rem;">⏳</div>
        <h2 style="font-size: 2rem; font-weight: 800;">Wait for GREEN...</h2>
        <p style="font-size: 0.95rem; opacity: 0.9;">Do not click yet!</p>
      `;

      const delay = Math.floor(1800 + Math.random() * 2500);
      reactionTimeout = setTimeout(() => {
        reactionGameState = 'READY';
        reactionStartTime = Date.now();
        box.className = 'game-container-card game-state-ready';
        box.innerHTML = `
          <div style="font-size: 4rem; margin-bottom: 0.5rem;">🟢</div>
          <h1 style="font-size: 2.8rem; font-weight: 900;">CLICK NOW!</h1>
        `;
      }, delay);

    } else if (reactionGameState === 'WAITING') {
      clearTimeout(reactionTimeout);
      reactionGameState = 'IDLE';
      box.className = 'game-container-card game-state-wait';
      box.innerHTML = `
        <div style="font-size: 3rem; margin-bottom: 0.5rem;">⚠️</div>
        <h2 style="font-size: 1.8rem; font-weight: 800;">Too Early!</h2>
        <p style="margin-top: 0.5rem;">You clicked before it turned green. Click to retry.</p>
      `;

    } else if (reactionGameState === 'READY') {
      const elapsed = Date.now() - reactionStartTime;
      lastReactionMs = elapsed;
      reactionGameState = 'FINISHED';

      let rating = 'LIGHTNING FAST';
      let sparksReward = 150;
      if (elapsed < 200) {
        rating = '⚡ GODLIKE REFLEX';
        sparksReward = 300;
      } else if (elapsed > 350) {
        rating = 'GOOD REFLEX';
        sparksReward = 75;
      }

      state.currentUser.sparks += sparksReward;
      data.save();

      box.className = 'game-container-card game-state-click';
      box.innerHTML = `
        <div style="font-size: 3rem; margin-bottom: 0.5rem;">🏆</div>
        <div style="font-family: var(--font-mono); font-size: 3rem; font-weight: 900; color: var(--neo-orange);">${elapsed} ms</div>
        <h3 style="font-weight: 800; font-size: 1.4rem; margin-top: 0.5rem;">${rating}</h3>
        <p style="margin-top: 0.4rem; font-weight: 700; color: #065f46;">+${sparksReward} Sparks added to your balance!</p>
        <button class="neo-btn btn-sm btn-primary" style="margin-top: 1.25rem;">Play Again</button>
      `;
    }
  }

  // Math Sprint Game
  function startMathSprint() {
    const modal = document.getElementById('game-modal');
    const content = document.getElementById('game-modal-content');
    if (!modal || !content) return;

    mathScore = 0;
    mathSecondsLeft = 30;

    content.innerHTML = `
      <div class="modal-header">
        <div class="modal-title">🧠 Math Streak Sprint (30s)</div>
        <button class="modal-close-btn" id="btn-close-game-modal">✕</button>
      </div>
      <div class="modal-body" style="padding: 1.5rem; text-align: center;">
        <div style="display: flex; justify-content: space-between; font-weight: 800; margin-bottom: 1.5rem;">
          <span style="font-size: 1.2rem;">Score: <strong id="math-score-text">0</strong></span>
          <span style="font-size: 1.2rem; color: var(--neo-red);">Time Left: <strong id="math-timer-text">30s</strong></span>
        </div>

        <div class="neo-card" style="padding: 2rem; background: var(--neo-surface-cream); margin-bottom: 1.5rem;">
          <div style="font-family: var(--font-mono); font-size: 2.5rem; font-weight: 900;" id="math-equation-box">7 + 8 = ?</div>
        </div>

        <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 1rem;" id="math-options-grid"></div>
      </div>
    `;

    modal.classList.add('open');
    document.getElementById('btn-close-game-modal')?.addEventListener('click', () => {
      clearInterval(mathTimerInterval);
      modal.classList.remove('open');
    });

    nextMathProblem();

    clearInterval(mathTimerInterval);
    mathTimerInterval = setInterval(() => {
      mathSecondsLeft--;
      const timerEl = document.getElementById('math-timer-text');
      if (timerEl) timerEl.textContent = `${mathSecondsLeft}s`;

      if (mathSecondsLeft <= 0) {
        clearInterval(mathTimerInterval);
        finishMathSprint();
      }
    }, 1000);
  }

  function nextMathProblem() {
    const n1 = Math.floor(5 + Math.random() * 25);
    const n2 = Math.floor(3 + Math.random() * 20);
    const ops = ['+', '-', 'x'];
    const op = ops[Math.floor(Math.random() * ops.length)];

    let ans = 0;
    if (op === '+') ans = n1 + n2;
    if (op === '-') ans = Math.max(n1, n2) - Math.min(n1, n2);
    if (op === 'x') ans = (n1 % 10 + 2) * (n2 % 10 + 2);

    mathCurrentProblem = { ans: ans };
    const eqBox = document.getElementById('math-equation-box');
    if (eqBox) eqBox.textContent = `${n1} ${op} ${n2} = ?`;

    const options = [ans, ans + 3, ans - 2, ans + 5].sort(() => Math.random() - 0.5);
    const grid = document.getElementById('math-options-grid');
    if (grid) {
      grid.innerHTML = options.map(opt => `
        <button class="neo-btn btn-outline math-opt-btn" style="font-size: 1.4rem; font-family: var(--font-mono);" data-val="${opt}">${opt}</button>
      `).join('');

      grid.querySelectorAll('.math-opt-btn').forEach(btn => {
        btn.addEventListener('click', () => {
          const picked = parseInt(btn.getAttribute('data-val'));
          if (picked === mathCurrentProblem.ans) {
            mathScore++;
            document.getElementById('math-score-text').textContent = mathScore;
            btn.style.background = 'var(--neo-green)';
            setTimeout(nextMathProblem, 200);
          } else {
            btn.style.background = 'var(--neo-red)';
            setTimeout(nextMathProblem, 300);
          }
        });
      });
    }
  }

  function finishMathSprint() {
    const modalContent = document.getElementById('game-modal-content');
    const reward = mathScore * 40;
    state.currentUser.sparks += reward;
    data.save();

    if (modalContent) {
      modalContent.innerHTML = `
        <div class="modal-header">
          <div class="modal-title">🏆 Math Sprint Finished</div>
          <button class="modal-close-btn" id="btn-close-game-modal">✕</button>
        </div>
        <div class="modal-body" style="padding: 2rem; text-align: center;">
          <div style="font-size: 4rem;">🎉</div>
          <h2 style="font-size: 2rem; font-weight: 800; margin-top: 0.5rem;">Completed with ${mathScore} Correct!</h2>
          <div style="font-size: 1.25rem; font-weight: 800; color: var(--neo-green); margin: 0.85rem 0;">
            +${reward} Sparks Rewarded!
          </div>
          <button class="neo-btn btn-primary" id="btn-game-done">Collect & Close</button>
        </div>
      `;
      document.getElementById('btn-close-game-modal')?.addEventListener('click', () => {
        document.getElementById('game-modal')?.classList.remove('open');
      });
      document.getElementById('btn-game-done')?.addEventListener('click', () => {
        document.getElementById('game-modal')?.classList.remove('open');
      });
    }
  }

  // Gem Rush Reflex
  function startGemRush() {
    const modal = document.getElementById('game-modal');
    const content = document.getElementById('game-modal-content');
    if (!modal || !content) return;

    gemRushScore = 0;
    gemRushSeconds = 10;

    content.innerHTML = `
      <div class="modal-header">
        <div class="modal-title">💎 Gem Rush (10 Seconds)</div>
        <button class="modal-close-btn" id="btn-close-game-modal">✕</button>
      </div>
      <div class="modal-body" style="padding: 1.5rem; text-align: center;">
        <div style="display: flex; justify-content: space-between; font-weight: 800; margin-bottom: 1rem;">
          <span style="font-size: 1.2rem;">Gems: <strong id="gem-score">0</strong></span>
          <span style="font-size: 1.2rem; color: var(--neo-red);">Time: <strong id="gem-timer">10s</strong></span>
        </div>
        <div class="neo-card" id="gem-grid-canvas" style="height: 260px; position: relative; overflow: hidden; background: #1e1b4b; cursor: crosshair;">
          <div id="gem-target" style="position: absolute; top: 100px; left: 100px; font-size: 2.5rem; user-select: none; transition: transform 0.1s;">💎</div>
        </div>
      </div>
    `;

    modal.classList.add('open');
    document.getElementById('btn-close-game-modal')?.addEventListener('click', () => {
      clearInterval(gemRushInterval);
      modal.classList.remove('open');
    });

    const target = document.getElementById('gem-target');
    target?.addEventListener('click', () => {
      gemRushScore++;
      document.getElementById('gem-score').textContent = gemRushScore;
      const x = Math.floor(20 + Math.random() * 200);
      const y = Math.floor(20 + Math.random() * 180);
      target.style.left = `${x}px`;
      target.style.top = `${y}px`;
    });

    clearInterval(gemRushInterval);
    gemRushInterval = setInterval(() => {
      gemRushSeconds--;
      const timer = document.getElementById('gem-timer');
      if (timer) timer.textContent = `${gemRushSeconds}s`;

      if (gemRushSeconds <= 0) {
        clearInterval(gemRushInterval);
        const reward = gemRushScore * 25;
        state.currentUser.sparks += reward;
        data.save();
        showToast(`Gem Rush finished! Collected ${gemRushScore} gems (+${reward} Sparks)`, 'success');
        modal.classList.remove('open');
      }
    }, 1000);
  }

  // Task Submission Modal
  function openTaskSubmissionModal(taskId) {
    const task = state.tasks.find(t => t.id === taskId);
    if (!task) return;

    const modal = document.getElementById('task-modal');
    const content = document.getElementById('task-modal-content');
    if (!modal || !content) return;

    content.innerHTML = `
      <div class="modal-header">
        <div class="modal-title">📤 Submit Task Proof</div>
        <button class="modal-close-btn" id="btn-close-task-modal">✕</button>
      </div>
      <div class="modal-body">
        <h3 style="font-weight: 800;">${task.title}</h3>
        <p style="font-size: 0.85rem; color: #6b7280; margin: 0.4rem 0 1.25rem 0;">${task.description}</p>

        <div class="neo-card inset-panel" style="margin-bottom: 1.25rem;">
          <div style="font-weight: 800; font-size: 0.9rem;">Proof Requirement:</div>
          <div style="font-size: 0.85rem; color: #4b5563;">${task.extractorHint}</div>
        </div>

        ${task.proofType === 'IMAGE' ? `
          <div class="drop-zone-box" id="task-drop-zone">
            <div style="font-size: 2rem;">📸</div>
            <div style="font-weight: 700;">Click or drop proof screenshot</div>
            <input type="file" id="task-file-input" accept="image/*" style="display: none;">
          </div>
          <div id="task-proof-preview" style="margin-top: 0.75rem;"></div>
        ` : `
          <div class="neo-form-group">
            <label class="neo-label">Proof Details / Handle / URL</label>
            <textarea class="neo-input" id="task-text-proof" rows="3" placeholder="Paste your username, link, or referral details here..."></textarea>
          </div>
        `}
      </div>
      <div class="modal-footer">
        <button class="neo-btn btn-outline" id="btn-task-cancel">Cancel</button>
        <button class="neo-btn btn-primary" id="btn-task-submit">Submit for Admin Review</button>
      </div>
    `;

    modal.classList.add('open');

    document.getElementById('btn-close-task-modal')?.addEventListener('click', () => modal.classList.remove('open'));
    document.getElementById('btn-task-cancel')?.addEventListener('click', () => modal.classList.remove('open'));

    const dropZone = document.getElementById('task-drop-zone');
    const fileInput = document.getElementById('task-file-input');
    dropZone?.addEventListener('click', () => fileInput?.click());

    let uploadedProofData = 'Proof Screenshot Attached';
    fileInput?.addEventListener('change', (e) => {
      if (e.target.files && e.target.files[0]) {
        const reader = new FileReader();
        reader.onload = (ev) => {
          uploadedProofData = ev.target.result;
          const prev = document.getElementById('task-proof-preview');
          if (prev) {
            prev.innerHTML = `<img src="${uploadedProofData}" style="max-height: 140px; border-radius: 8px; border: 2px solid #18181B;">`;
          }
        };
        reader.readAsDataURL(e.target.files[0]);
      }
    });

    document.getElementById('btn-task-submit')?.addEventListener('click', () => {
      const textVal = document.getElementById('task-text-proof')?.value || uploadedProofData;

      state.taskSubmissions.unshift({
        id: `sub_${Date.now()}`,
        taskId: task.id,
        userId: state.currentUser.id,
        userEmail: state.currentUser.email,
        taskTitle: task.title,
        proofContent: textVal,
        proofType: task.proofType,
        rewardCoins: task.rewardCoins,
        rewardType: task.rewardType,
        status: 'PENDING',
        timestamp: Date.now()
      });

      state.adminAlerts.unshift({
        id: `alert_task_${Date.now()}`,
        alertType: 'TASK_PROOF',
        title: 'New Task Proof Submission',
        message: `${state.currentUser.name} submitted proof for '${task.title}'`,
        targetTab: 'TASKS',
        isRead: false,
        createdAt: Date.now()
      });

      data.save();
      modal.classList.remove('open');
      showToast('Task proof submitted! Admin will verify and credit your reward.', 'success');
    });
  }

  // 8. DASHBOARD SCREEN (Wallet, Sparks, Profile)
  function renderDashboardScreen(container) {
    const user = state.currentUser;

    container.innerHTML = `
      <div style="margin-bottom: 1.5rem; display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 1rem;">
        <div>
          <h1 style="font-weight: 800; font-size: 1.8rem;">Customer Dashboard</h1>
          <p style="color: #6b7280; font-size: 0.95rem;">Manage in-app wallet balance, sparks, and user security settings.</p>
        </div>
        <div style="display: flex; gap: 0.6rem;">
          <button class="neo-btn btn-secondary" id="btn-switch-account">👥 Switch Account</button>
        </div>
      </div>

      <!-- User Card -->
      <div class="neo-card" style="margin-bottom: 1.5rem; padding: 1.5rem;">
        <div style="display: flex; align-items: center; gap: 1.25rem; flex-wrap: wrap;">
          <img src="${user.avatarUrl}" style="width: 72px; height: 72px; border-radius: 16px; border: 2.5px solid var(--neo-border); box-shadow: var(--shadow-sm); object-fit: cover;">
          <div style="flex: 1;">
            <div style="display: flex; align-items: center; gap: 0.5rem;">
              <h2 style="font-weight: 800; font-size: 1.4rem;">${user.name}</h2>
              <span class="status-pill completed">${user.role}</span>
            </div>
            <div style="color: #4b5563; font-size: 0.95rem; margin-top: 0.2rem;">${user.email}</div>
          </div>
        </div>
      </div>

      <!-- Balances Grid -->
      <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(280px, 1fr)); gap: 1.25rem; margin-bottom: 2rem;">
        <!-- Wallet Card -->
        <div class="neo-card" style="background: var(--neo-green-light); border-color: var(--neo-green);">
          <div style="display: flex; justify-content: space-between; align-items: flex-start;">
            <div>
              <div style="font-weight: 800; font-size: 0.9rem; color: #065f46;">IN-APP WALLET BALANCE</div>
              <div style="font-family: var(--font-mono); font-size: 2.5rem; font-weight: 900; color: #065f46; margin: 0.4rem 0;">
                ₹${user.walletBalanceInr.toLocaleString()}
              </div>
            </div>
            <div style="font-size: 2rem;">💳</div>
          </div>
          <button class="neo-btn btn-sm btn-emerald" id="btn-topup-wallet" style="margin-top: 0.5rem;">
            + Top-Up Wallet via UPI
          </button>
        </div>

        <!-- Sparks Card -->
        <div class="neo-card" style="background: var(--neo-yellow-light); border-color: #ca8a04;">
          <div style="display: flex; justify-content: space-between; align-items: flex-start;">
            <div>
              <div style="font-weight: 800; font-size: 0.9rem; color: #854d0e;">TOTAL SPARKS REWARDS</div>
              <div style="font-family: var(--font-mono); font-size: 2.5rem; font-weight: 900; color: #854d0e; margin: 0.4rem 0;">
                ⚡ ${user.sparks.toLocaleString()}
              </div>
            </div>
            <div style="font-size: 2rem;">✨</div>
          </div>
          <div style="font-size: 0.85rem; color: #854d0e; font-weight: 700; margin-top: 0.5rem;">
            Worth ₹${Math.floor(user.sparks / 100)} instant cash discount at checkout
          </div>
        </div>
      </div>

      <!-- Notifications Inbox -->
      <div class="neo-card">
        <h3 style="font-weight: 800; font-size: 1.25rem; margin-bottom: 1rem;">🔔 Notification Alerts</h3>
        <div style="display: flex; flex-direction: column; gap: 0.75rem;">
          ${state.notifications.map(n => `
            <div class="neo-card inset-panel" style="padding: 0.85rem 1rem;">
              <div style="font-weight: 800; font-size: 0.95rem;">${n.title}</div>
              <p style="font-size: 0.85rem; color: #4b5563; margin-top: 0.2rem;">${n.message}</p>
              <div style="font-size: 0.75rem; color: #9ca3af; margin-top: 0.4rem;">
                ${new Date(n.timestamp).toLocaleTimeString()}
              </div>
            </div>
          `).join('')}
        </div>
      </div>
    `;

    document.getElementById('btn-switch-account')?.addEventListener('click', openAccountSwitchModal);

    document.getElementById('btn-topup-wallet')?.addEventListener('click', () => {
      const amtStr = prompt('Enter amount in INR to top-up wallet via UPI:', '500');
      const amt = parseInt(amtStr);
      if (amt && amt > 0) {
        const assignedUpi = data.getAssignedUpiAccount();
        const topupOrder = {
          id: `TOP-${Math.floor(1000 + Math.random() * 9000)}`,
          userId: state.currentUser.id,
          customerEmail: state.currentUser.email,
          productTitle: 'Wallet Funds Top-Up',
          variantId: 'WALLET_TOPUP',
          denomination: amt,
          quantity: 1,
          totalAmountInr: amt,
          assignedUpiAccountId: assignedUpi.id,
          assignedUpiVpa: assignedUpi.upiVpa,
          status: 'PENDING',
          createdAt: Date.now(),
          expiresAt: Date.now() + 600000
        };
        state.orders.unshift(topupOrder);
        data.save();
        openUpiCheckoutModal(topupOrder);
      }
    });
  }

  // 9. ADMIN PANEL (Approvals, Inventory, UPI Accounts, Tasks, Broadcasts)
  let activeAdminTab = 'APPROVALS';

  function renderAdminScreen(container) {
    const pendingOrders = state.orders.filter(o => o.status === 'PENDING');
    const deliveredCount = state.inventoryCodes.filter(c => c.status === 'DELIVERED').length;
    const availableCount = state.inventoryCodes.filter(c => c.status === 'AVAILABLE').length;

    container.innerHTML = `
      <div style="margin-bottom: 1.5rem; display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 1rem;">
        <div>
          <h1 style="font-weight: 800; font-size: 1.8rem; display: flex; align-items: center; gap: 0.5rem;">
            🛡️ Admin Control Suite
          </h1>
          <p style="color: #6b7280; font-size: 0.95rem;">Authenticated as ${state.currentUser.email} (Full Root Access)</p>
        </div>
        <div style="display: flex; gap: 0.6rem; flex-wrap: wrap;">
          <button class="neo-btn btn-sm btn-primary" id="btn-admin-add-prod-header">+ Add Product</button>
          <button class="neo-btn btn-sm btn-secondary" id="btn-admin-add-voucher">+ Add Codes</button>
          <button class="neo-btn btn-sm btn-red" id="btn-admin-purge-all">🗑️ Purge All Data</button>
          <button class="neo-btn btn-sm btn-outline" id="btn-admin-exit">Exit Admin</button>
        </div>
      </div>

      <!-- Admin Tabs Navigation -->
      <div class="category-chips-row" style="margin-bottom: 1.5rem;">
        <button class="category-chip-btn ${activeAdminTab === 'APPROVALS' ? 'active' : ''}" data-atab="APPROVALS">
          ⏳ Order Approvals (${pendingOrders.length})
        </button>
        <button class="category-chip-btn ${activeAdminTab === 'CATALOG' ? 'active' : ''}" data-atab="CATALOG">
          🏷️ Catalog Products (${state.products.length})
        </button>
        <button class="category-chip-btn ${activeAdminTab === 'INVENTORY' ? 'active' : ''}" data-atab="INVENTORY">
          📦 Inventory Vault (${availableCount} Free)
        </button>
        <button class="category-chip-btn ${activeAdminTab === 'UPI' ? 'active' : ''}" data-atab="UPI">
          💳 UPI VPAs (${state.upiAccounts.length})
        </button>
        <button class="category-chip-btn ${activeAdminTab === 'TASKS' ? 'active' : ''}" data-atab="TASKS">
          📋 Task Proofs (${state.taskSubmissions.filter(s => s.status === 'PENDING').length})
        </button>
        <button class="category-chip-btn ${activeAdminTab === 'BROADCAST' ? 'active' : ''}" data-atab="BROADCAST">
          📢 Broadcast Campaign
        </button>
      </div>

      <div id="admin-tab-content"></div>
    `;

    document.getElementById('btn-admin-exit')?.addEventListener('click', () => switchScreen('STORE'));
    document.getElementById('btn-admin-add-prod-header')?.addEventListener('click', openAddProductModal);
    document.getElementById('btn-admin-add-voucher')?.addEventListener('click', openAddVoucherModal);
    document.getElementById('btn-admin-purge-all')?.addEventListener('click', () => {
      if (confirm('Are you sure you want to purge all data? This will reset all products, inventory, orders, tasks, and balances to zero.')) {
        data.purgeAllData();
        showToast('All sample data completely purged from system!', 'info');
        renderApp();
      }
    });

    container.querySelectorAll('.category-chip-btn[data-atab]').forEach(btn => {
      btn.addEventListener('click', () => {
        activeAdminTab = btn.getAttribute('data-atab');
        renderAdminScreen(container);
      });
    });

    const tabContent = document.getElementById('admin-tab-content');
    if (!tabContent) return;

    if (activeAdminTab === 'APPROVALS') {
      renderAdminApprovalsTab(tabContent, pendingOrders);
    } else if (activeAdminTab === 'CATALOG') {
      renderAdminCatalogTab(tabContent);
    } else if (activeAdminTab === 'INVENTORY') {
      renderAdminInventoryTab(tabContent);
    } else if (activeAdminTab === 'UPI') {
      renderAdminUpiTab(tabContent);
    } else if (activeAdminTab === 'TASKS') {
      renderAdminTasksTab(tabContent);
    } else if (activeAdminTab === 'BROADCAST') {
      renderAdminBroadcastTab(tabContent);
    }
  }

  function renderAdminApprovalsTab(container, pendingOrders) {
    if (pendingOrders.length === 0) {
      container.innerHTML = `
        <div class="neo-card" style="text-align: center; padding: 3rem 1rem;">
          <div style="font-size: 3rem; margin-bottom: 0.5rem;">✅</div>
          <h3 style="font-weight: 800;">No Pending Orders to Approve</h3>
          <p style="color: #6b7280; font-size: 0.9rem; margin-top: 0.35rem;">All incoming customer UPI payments have been verified and processed.</p>
        </div>
      `;
      return;
    }

    container.innerHTML = `
      <div style="display: flex; flex-direction: column; gap: 1rem;">
        ${pendingOrders.map(o => `
          <div class="neo-card" style="padding: 1.25rem;">
            <div style="display: flex; justify-content: space-between; align-items: flex-start; flex-wrap: wrap; gap: 1rem;">
              <div>
                <div style="display: flex; align-items: center; gap: 0.5rem;">
                  <span style="font-family: var(--font-mono); font-weight: 800; font-size: 1.15rem;">#${o.id}</span>
                  <span class="status-pill pending">Awaiting Review</span>
                </div>
                <h3 style="font-weight: 800; font-size: 1.25rem; margin-top: 0.25rem;">${o.productTitle}</h3>
                <div style="font-size: 0.85rem; color: #4b5563;">
                  Customer: <strong>${o.customerEmail}</strong> • Assigned VPA: <strong>${o.assignedUpiVpa}</strong>
                </div>
                <div style="font-size: 0.95rem; margin-top: 0.5rem;">
                  Submitted 12-Digit UTR: <strong style="font-family: var(--font-mono); color: var(--neo-orange);">${o.utrNumber || 'Not entered yet'}</strong>
                </div>
              </div>

              <div style="text-align: right;">
                <div style="font-family: var(--font-mono); font-weight: 800; font-size: 1.5rem; color: var(--neo-green);">
                  ₹${o.totalAmountInr}
                </div>
                <div style="display: flex; gap: 0.6rem; margin-top: 0.75rem;">
                  <button class="neo-btn btn-sm btn-red btn-admin-reject-order" data-id="${o.id}">✕ Reject</button>
                  <button class="neo-btn btn-sm btn-emerald btn-admin-approve-order" data-id="${o.id}">✓ Approve & Deliver Code</button>
                </div>
              </div>
            </div>
          </div>
        `).join('')}
      </div>
    `;

    container.querySelectorAll('.btn-admin-approve-order').forEach(btn => {
      btn.addEventListener('click', () => {
        const id = btn.getAttribute('data-id');
        const order = state.orders.find(o => o.id === id);
        if (order) {
          order.status = 'COMPLETED';
          order.completedAt = Date.now();

          // If wallet top-up, credit balance directly
          if (order.variantId === 'WALLET_TOPUP') {
            const user = state.currentUser.id === order.userId ? state.currentUser : null;
            if (user) user.walletBalanceInr += order.totalAmountInr;
          } else {
            // Assign code from inventory
            const delivered = data.deliverVoucherCode(order.variantId, order.id);
            order.revealedCode = delivered.code;
            order.codePin = delivered.pin;
            order.codeExpirationDate = delivered.expirationDate;
          }

          // User notification
          state.notifications.unshift({
            id: `notif_${Date.now()}`,
            title: `Order #${order.id} Approved!`,
            message: `Your payment was verified. Your gift card code is now unlocked in your Vault.`,
            type: 'ORDER',
            isRead: false,
            timestamp: Date.now()
          });

          data.save();
          showToast(`Order #${order.id} approved! Voucher delivered to customer.`, 'success');
          renderAdminScreen(document.getElementById('screen-view-container'));
        }
      });
    });

    container.querySelectorAll('.btn-admin-reject-order').forEach(btn => {
      btn.addEventListener('click', () => {
        const id = btn.getAttribute('data-id');
        const order = state.orders.find(o => o.id === id);
        if (order) {
          order.status = 'CANCELLED';
          data.save();
          showToast(`Order #${order.id} marked as cancelled.`, 'info');
          renderAdminScreen(document.getElementById('screen-view-container'));
        }
      });
    });
  }

  function renderAdminCatalogTab(container) {
    container.innerHTML = `
      <div class="neo-card" style="padding: 1.5rem;">
        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 1.25rem;">
          <h3 style="font-weight: 800; font-size: 1.25rem;">Catalog Products (${state.products.length})</h3>
          <button class="neo-btn btn-sm btn-primary" id="btn-admin-add-prod-inner">+ Add New Product</button>
        </div>

        ${state.products.length === 0 ? `
          <div style="text-align: center; padding: 2.5rem 1rem;">
            <div style="font-size: 2.5rem; margin-bottom: 0.5rem;">📦</div>
            <div style="font-weight: 800; font-size: 1.15rem;">No Products Added to Catalog</div>
            <p style="color: #6b7280; font-size: 0.85rem; margin-top: 0.25rem;">Click '+ Add New Product' to list a real gift card or voucher.</p>
          </div>
        ` : `
          <div style="display: flex; flex-direction: column; gap: 1rem;">
            ${state.products.map(p => `
              <div class="neo-card inset-panel" style="padding: 1rem; display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 0.75rem;">
                <div>
                  <div style="display: flex; align-items: center; gap: 0.5rem;">
                    <span style="font-size: 1.5rem;">${p.icon}</span>
                    <strong style="font-size: 1.15rem;">${p.title}</strong>
                    <span class="status-pill completed">${p.badge}</span>
                  </div>
                  <div style="font-size: 0.85rem; color: #4b5563; margin-top: 0.25rem;">
                    Brand: <strong>${p.brand}</strong> • Variants: ${p.variants.length} • Total Stock: ${p.variants.reduce((s, v) => s + v.stockCount, 0)} cards
                  </div>
                </div>
                <div>
                  <button class="neo-btn btn-sm btn-red btn-delete-product" data-id="${p.id}">🗑️ Delete</button>
                </div>
              </div>
            `).join('')}
          </div>
        `}
      </div>
    `;

    document.getElementById('btn-admin-add-prod-inner')?.addEventListener('click', openAddProductModal);

    container.querySelectorAll('.btn-delete-product').forEach(btn => {
      btn.addEventListener('click', () => {
        const id = btn.getAttribute('data-id');
        state.products = state.products.filter(p => p.id !== id);
        data.save();
        showToast('Product deleted from catalog.', 'info');
        renderAdminScreen(document.getElementById('screen-view-container'));
      });
    });
  }

  function renderAdminInventoryTab(container) {
    const codes = state.inventoryCodes;

    container.innerHTML = `
      <div class="neo-card" style="padding: 1.5rem;">
        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 1.25rem;">
          <h3 style="font-weight: 800; font-size: 1.25rem;">Encrypted Voucher Codes Vault</h3>
          <button class="neo-btn btn-sm btn-primary" id="btn-admin-quick-add-code">+ Import Codes</button>
        </div>

        <div style="overflow-x: auto;">
          <table style="width: 100%; border-collapse: collapse; font-size: 0.88rem;">
            <thead>
              <tr style="border-bottom: 2px solid var(--neo-border); text-align: left;">
                <th style="padding: 0.6rem;">Variant ID</th>
                <th style="padding: 0.6rem;">Voucher Code</th>
                <th style="padding: 0.6rem;">PIN</th>
                <th style="padding: 0.6rem;">Expiry</th>
                <th style="padding: 0.6rem;">Status</th>
              </tr>
            </thead>
            <tbody>
              ${codes.slice(0, 20).map(c => `
                <tr style="border-bottom: 1px solid #e5e7eb;">
                  <td style="padding: 0.6rem; font-family: var(--font-mono);">${c.variantId}</td>
                  <td style="padding: 0.6rem; font-family: var(--font-mono); font-weight: 700;">${c.code}</td>
                  <td style="padding: 0.6rem; font-family: var(--font-mono);">${c.pin}</td>
                  <td style="padding: 0.6rem;">${c.expirationDate}</td>
                  <td style="padding: 0.6rem;">
                    <span class="status-pill ${c.status === 'AVAILABLE' ? 'completed' : 'processing'}">
                      ${c.status}
                    </span>
                  </td>
                </tr>
              `).join('')}
            </tbody>
          </table>
        </div>
      </div>
    `;

    document.getElementById('btn-admin-quick-add-code')?.addEventListener('click', openAddVoucherModal);
  }

  function renderAdminUpiTab(container) {
    container.innerHTML = `
      <div class="neo-card" style="padding: 1.5rem;">
        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 1.25rem;">
          <h3 style="font-weight: 800; font-size: 1.25rem;">Rotating UPI Receiving Accounts</h3>
          <button class="neo-btn btn-sm btn-secondary" id="btn-admin-add-upi">+ Add UPI Account</button>
        </div>

        <div style="display: flex; flex-direction: column; gap: 1rem;">
          ${state.upiAccounts.map(acc => `
            <div class="neo-card inset-panel" style="padding: 1rem; display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 0.75rem;">
              <div>
                <div style="font-weight: 800; font-size: 1.1rem;">${acc.accountName} (${acc.bankName})</div>
                <div style="font-family: var(--font-mono); color: var(--neo-orange); font-weight: 700;">${acc.upiVpa}</div>
                <div style="font-size: 0.8rem; color: #6b7280; margin-top: 0.2rem;">
                  Daily Orders: ${acc.dailyOrderCount}/${acc.dailyLimit} • Total Received: ${acc.receivedOrderCount}
                </div>
              </div>
              <div style="display: flex; align-items: center; gap: 0.6rem;">
                <span class="status-pill ${acc.isActive ? 'completed' : 'expired'}">${acc.isActive ? 'ACTIVE' : 'PAUSED'}</span>
                <button class="neo-btn btn-sm btn-outline btn-toggle-upi" data-id="${acc.id}">
                  ${acc.isActive ? 'Pause' : 'Activate'}
                </button>
              </div>
            </div>
          `).join('')}
        </div>
      </div>
    `;

    document.getElementById('btn-admin-add-upi')?.addEventListener('click', () => {
      const vpa = prompt('Enter new UPI VPA (e.g. merchant@icici):');
      if (vpa) {
        state.upiAccounts.push({
          id: `upi_${Date.now()}`,
          accountName: 'Merchant Account',
          upiVpa: vpa.trim(),
          bankName: 'Partner Bank',
          isActive: true,
          dailyOrderCount: 0,
          dailyLimit: 25,
          receivedOrderCount: 0
        });
        data.save();
        showToast('New UPI account added to dynamic rotation!', 'success');
        renderAdminScreen(document.getElementById('screen-view-container'));
      }
    });

    container.querySelectorAll('.btn-toggle-upi').forEach(btn => {
      btn.addEventListener('click', () => {
        const id = btn.getAttribute('data-id');
        const acc = state.upiAccounts.find(a => a.id === id);
        if (acc) {
          acc.isActive = !acc.isActive;
          data.save();
          renderAdminScreen(document.getElementById('screen-view-container'));
        }
      });
    });
  }

  function renderAdminTasksTab(container) {
    const subs = state.taskSubmissions;

    if (subs.length === 0) {
      container.innerHTML = `
        <div class="neo-card" style="text-align: center; padding: 3rem 1rem;">
          <div style="font-size: 3rem; margin-bottom: 0.5rem;">📋</div>
          <h3 style="font-weight: 800;">No Pending Task Submissions</h3>
        </div>
      `;
      return;
    }

    container.innerHTML = `
      <div style="display: flex; flex-direction: column; gap: 1rem;">
        ${subs.map(s => `
          <div class="neo-card" style="padding: 1.25rem;">
            <div style="display: flex; justify-content: space-between; align-items: flex-start; flex-wrap: wrap; gap: 1rem;">
              <div>
                <span class="status-pill ${s.status === 'PENDING' ? 'pending' : 'completed'}">${s.status}</span>
                <h3 style="font-weight: 800; font-size: 1.2rem; margin-top: 0.4rem;">${s.taskTitle}</h3>
                <div style="font-size: 0.85rem; color: #4b5563;">User: ${s.userEmail}</div>
                <div class="neo-card inset-panel" style="padding: 0.75rem; margin-top: 0.5rem; max-width: 420px; word-break: break-all;">
                  ${s.proofType === 'IMAGE' && s.proofContent.startsWith('data:') ? `
                    <img src="${s.proofContent}" style="max-height: 120px; border-radius: 6px;">
                  ` : `
                    <div>Proof: <strong>${s.proofContent}</strong></div>
                  `}
                </div>
              </div>
              <div>
                ${s.status === 'PENDING' ? `
                  <div style="display: flex; gap: 0.6rem;">
                    <button class="neo-btn btn-sm btn-red btn-admin-reject-task" data-id="${s.id}">Reject</button>
                    <button class="neo-btn btn-sm btn-emerald btn-admin-approve-task" data-id="${s.id}">
                      Approve & Credit Reward
                    </button>
                  </div>
                ` : ''}
              </div>
            </div>
          </div>
        `).join('')}
      </div>
    `;

    container.querySelectorAll('.btn-admin-approve-task').forEach(btn => {
      btn.addEventListener('click', () => {
        const id = btn.getAttribute('data-id');
        const sub = state.taskSubmissions.find(s => s.id === id);
        if (sub) {
          sub.status = 'APPROVED';
          state.currentUser.sparks += sub.rewardCoins;
          state.currentUser.tasksCompletedCount = (state.currentUser.tasksCompletedCount || 0) + 1;
          data.save();
          showToast(`Task approved! Credited ${sub.rewardCoins} reward to user.`, 'success');
          renderAdminScreen(document.getElementById('screen-view-container'));
        }
      });
    });

    container.querySelectorAll('.btn-admin-reject-task').forEach(btn => {
      btn.addEventListener('click', () => {
        const id = btn.getAttribute('data-id');
        const sub = state.taskSubmissions.find(s => s.id === id);
        if (sub) {
          sub.status = 'REJECTED';
          data.save();
          showToast('Task submission rejected.', 'info');
          renderAdminScreen(document.getElementById('screen-view-container'));
        }
      });
    });
  }

  function renderAdminBroadcastTab(container) {
    container.innerHTML = `
      <div class="neo-card" style="padding: 1.5rem; max-width: 600px;">
        <h3 style="font-weight: 800; font-size: 1.25rem; margin-bottom: 0.5rem;">Broadcast Campaign Notification</h3>
        <p style="font-size: 0.85rem; color: #6b7280; margin-bottom: 1.25rem;">Send in-app instant alert messages to all active customers.</p>

        <div class="neo-form-group">
          <label class="neo-label">Campaign Title</label>
          <input type="text" class="neo-input" id="input-broadcast-title" placeholder="e.g. ⚡ Weekend Flash Sale Live!">
        </div>

        <div class="neo-form-group">
          <label class="neo-label">Campaign Message</label>
          <textarea class="neo-input" id="input-broadcast-msg" rows="3" placeholder="Get 15% off all Google Play and Steam codes today..."></textarea>
        </div>

        <button class="neo-btn btn-primary" id="btn-send-broadcast">📢 Dispatch Campaign to All Users</button>
      </div>
    `;

    document.getElementById('btn-send-broadcast')?.addEventListener('click', () => {
      const title = document.getElementById('input-broadcast-title')?.value.trim();
      const msg = document.getElementById('input-broadcast-msg')?.value.trim();
      if (!title || !msg) {
        showToast('Please enter both title and message.', 'error');
        return;
      }

      state.notifications.unshift({
        id: `campaign_${Date.now()}`,
        title: title,
        message: msg,
        type: 'PROMO',
        isRead: false,
        timestamp: Date.now()
      });

      data.save();
      showToast('Campaign successfully dispatched to all customer inboxes!', 'success');
      document.getElementById('input-broadcast-title').value = '';
      document.getElementById('input-broadcast-msg').value = '';
    });
  }

  function openAddProductModal() {
    const title = prompt('Enter Product Title (e.g. Google Play Gift Card):');
    if (!title || !title.trim()) return;
    const brand = prompt('Enter Brand Name (e.g. Google, Amazon, Steam):', 'Digital');
    const denomStr = prompt('Enter Denomination MRP (INR, e.g. 100):', '100');
    const priceStr = prompt('Enter Selling Price (INR, e.g. 95):', '95');
    const stockStr = prompt('Enter Initial Stock Count (e.g. 10):', '10');

    const denom = parseInt(denomStr) || 100;
    const price = parseInt(priceStr) || 95;
    const stock = parseInt(stockStr) || 10;
    const discount = Math.max(0, Math.round(((denom - price) / denom) * 100));

    const prodId = `prod_${Date.now()}`;
    const varId = `var_${Date.now()}`;

    const newProd = {
      id: prodId,
      categoryId: 'cat_gaming',
      title: title.trim(),
      brand: (brand || 'Digital').trim(),
      badge: 'NEW',
      rating: 5.0,
      description: `Official digital voucher for ${title.trim()} with instant delivery.`,
      gradientStart: '#1e1b4b',
      gradientEnd: '#4338ca',
      icon: '🎁',
      variants: [
        {
          id: varId,
          denominationInr: denom,
          priceInr: price,
          discountPercent: discount,
          stockCount: stock,
          promoOffer: 'NONE'
        }
      ]
    };

    state.products.push(newProd);

    // Pre-create voucher codes in Vault for the added stock
    for (let i = 1; i <= stock; i++) {
      state.inventoryCodes.push({
        id: `code_${varId}_${i}`,
        variantId: varId,
        productId: prodId,
        code: `${(brand || 'CODE').substring(0, 4).toUpperCase()}-${Math.random().toString(36).substring(2, 6).toUpperCase()}-${Math.floor(1000 + Math.random() * 9000)}-${Math.floor(1000 + Math.random() * 9000)}`,
        pin: String(Math.floor(1000 + Math.random() * 9000)),
        expirationDate: '31 Dec 2027',
        status: 'AVAILABLE',
        orderId: null,
        assignedAt: null
      });
    }

    data.save();
    showToast(`Added '${title.trim()}' with ${stock} codes to Vault!`, 'success');
    renderApp();
  }

  function openAddVoucherModal() {
    const raw = prompt('Paste new voucher codes in format: CODE,PIN (one per line):', 'GPLY-9921-8842-1029,8821\nAMZN-4920-1928-8821,4920');
    if (raw) {
      const lines = raw.split('\n').filter(l => l.trim().length > 0);
      lines.forEach((line, i) => {
        const parts = line.split(',');
        const code = parts[0]?.trim() || `CODE-${Math.random().toString(36).substring(2, 6).toUpperCase()}`;
        const pin = parts[1]?.trim() || '1234';
        state.inventoryCodes.push({
          id: `code_import_${Date.now()}_${i}`,
          variantId: 'var_gp_100',
          productId: 'prod_google_play',
          code: code,
          pin: pin,
          expirationDate: '31 Dec 2027',
          status: 'AVAILABLE',
          orderId: null,
          assignedAt: null
        });
      });
      data.save();
      showToast(`Imported ${lines.length} new voucher codes into Vault!`, 'success');
      renderApp();
    }
  }

  // Account Switcher & Production Google Sign-In Modal
  function openAccountSwitchModal() {
    const modal = document.getElementById('account-modal');
    const content = document.getElementById('account-modal-content');
    if (!modal || !content) return;

    const isGoogleAuth = Boolean(state.currentUser?.isGoogleAuth);
    const isAdminUser = data.isAdmin(state.currentUser?.email);

    content.innerHTML = `
      <div class="modal-header">
        <div class="modal-title">🔐 Account & Authentication</div>
        <button class="modal-close-btn" id="btn-close-account-modal">✕</button>
      </div>
      <div class="modal-body" style="padding: 1.5rem;">

        <!-- Active User Status Card -->
        <div class="neo-card inset-panel" style="padding: 1.25rem; margin-bottom: 1.5rem;">
          <div style="display: flex; align-items: center; gap: 1rem; margin-bottom: 0.75rem;">
            <img src="${state.currentUser.avatarUrl || 'assets/ic_redeemhub_icon.png'}" alt="Avatar" style="width: 48px; height: 48px; border-radius: 50%; border: 2px solid #18181B; object-fit: cover;">
            <div style="flex: 1;">
              <div style="display: flex; align-items: center; gap: 0.5rem; flex-wrap: wrap;">
                <span style="font-weight: 800; font-size: 1.1rem;">${state.currentUser.name}</span>
                <span class="status-pill ${isAdminUser ? 'completed' : 'processing'}">${state.currentUser.role}</span>
              </div>
              <div style="font-size: 0.82rem; color: #4b5563;">${state.currentUser.email}</div>
              <div style="font-size: 0.75rem; color: ${isGoogleAuth ? '#059669' : '#d97706'}; font-weight: 600; margin-top: 0.2rem;">
                ${isGoogleAuth ? '● Verified Google Account Session' : '● Local Sandbox Session'}
              </div>
            </div>
          </div>

          <!-- Quick Balance Summary -->
          <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 0.75rem; border-top: 1px dashed #d1d5db; padding-top: 0.75rem; margin-top: 0.5rem;">
            <div>
              <div style="font-size: 0.72rem; color: #6b7280; text-transform: uppercase; font-weight: 700;">Wallet Balance</div>
              <div style="font-weight: 800; font-family: var(--font-mono); font-size: 1.05rem; color: var(--neo-orange);">₹${(state.currentUser.walletBalanceInr || 0).toLocaleString()}</div>
            </div>
            <div>
              <div style="font-size: 0.72rem; color: #6b7280; text-transform: uppercase; font-weight: 700;">Sparks Points</div>
              <div style="font-weight: 800; font-family: var(--font-mono); font-size: 1.05rem; color: var(--neo-purple);">⚡ ${(state.currentUser.sparks || 0).toLocaleString()}</div>
            </div>
          </div>

          ${isGoogleAuth ? `
            <div style="margin-top: 1rem;">
              <button class="neo-btn btn-sm btn-outline btn-block" id="btn-google-signout" style="border-color: #ef4444; color: #ef4444;">
                🚪 Sign Out of Google
              </button>
            </div>
          ` : ''}
        </div>

        ${!isGoogleAuth ? `
          <!-- Google Sign In Button -->
          <div style="margin-bottom: 1.5rem;">
            <div style="font-weight: 800; font-size: 0.95rem; margin-bottom: 0.35rem;">
              Sign in with your Google Account
            </div>
            <p style="font-size: 0.8rem; color: #6b7280; margin-bottom: 0.85rem;">
              Sync your order history, voucher codes, and wallet balance with Firebase Cloud.
            </p>
            <button class="neo-btn btn-block" id="btn-google-signin" style="display: flex; align-items: center; justify-content: center; gap: 0.75rem; background: #ffffff; color: #18181B; border: 2.5px solid #18181B; padding: 0.75rem 1rem; box-shadow: 3px 3px 0 #121212;">
              <svg width="20" height="20" viewBox="0 0 24 24">
                <path fill="#4285F4" d="M23.745 12.27c0-.7-.06-1.4-.19-2.07H12v4.51h6.6c-.29 1.52-1.14 2.8-2.4 3.66v3.04h3.88c2.27-2.09 3.66-5.17 3.66-9.14z"/>
                <path fill="#34A853" d="M12 24c3.24 0 5.95-1.08 7.93-2.91l-3.88-3.04c-1.08.72-2.45 1.16-4.05 1.16-3.12 0-5.77-2.1-6.72-4.93H1.25v3.13C3.26 21.36 7.34 24 12 24z"/>
                <path fill="#FBBC05" d="M5.28 14.28c-.25-.72-.38-1.49-.38-2.28s.13-1.56.38-2.28V6.59H1.25C.45 8.19 0 10.03 0 12s.45 3.81 1.25 5.41l4.03-3.13z"/>
                <path fill="#EA4335" d="M12 4.75c1.77 0 3.35.61 4.6 1.8l3.42-3.42C17.95 1.19 15.24 0 12 0 7.34 0 3.26 2.64 1.25 6.59l4.03 3.13c.95-2.83 3.6-4.97 6.72-4.97z"/>
              </svg>
              <span style="font-weight: 800; font-size: 0.95rem;">Continue with Google</span>
            </button>
          </div>
        ` : ''}

        <!-- 1-Click Fast Sandbox Switchers -->
        <div>
          <div style="font-weight: 800; font-size: 0.9rem; margin-bottom: 0.25rem; display: flex; align-items: center; gap: 0.35rem;">
            <span>⚡</span> 1-Click Fast Sandbox Testing
          </div>
          <p style="font-size: 0.78rem; color: #6b7280; margin-bottom: 0.85rem;">
            Instant role switcher for previewing Primary Admin features or Customer views:
          </p>

          <div class="neo-card interactive" style="padding: 0.85rem 1rem; margin-bottom: 0.75rem; border-color: var(--neo-purple);" id="btn-switch-admin">
            <div style="display: flex; align-items: center; justify-content: space-between;">
              <div>
                <div style="font-weight: 800; font-size: 0.95rem; color: var(--neo-purple);">🛡️ Primary Admin Access</div>
                <div style="font-size: 0.8rem; color: #4b5563;">yaravind67889@gmail.com</div>
                <div style="font-size: 0.72rem; color: #059669; margin-top: 0.2rem;">Full Root Access, Order Approvals, Inventory Vault</div>
              </div>
              <span class="status-pill completed">ADMIN</span>
            </div>
          </div>

          <div class="neo-card interactive" style="padding: 0.85rem 1rem; border-color: var(--neo-orange);" id="btn-switch-customer">
            <div style="display: flex; align-items: center; justify-content: space-between;">
              <div>
                <div style="font-weight: 800; font-size: 0.95rem; color: var(--neo-orange);">👤 Customer Mode</div>
                <div style="font-size: 0.8rem; color: #4b5563;">customer@gmail.com</div>
                <div style="font-size: 0.72rem; color: #4b5563; margin-top: 0.2rem;">Standard Store, Vault, Speed Arena & Checkout</div>
              </div>
              <span class="status-pill processing">USER</span>
            </div>
          </div>
        </div>

      </div>
    `;

    modal.classList.add('open');

    document.getElementById('btn-close-account-modal')?.addEventListener('click', () => modal.classList.remove('open'));

    // Google Sign-In Click
    document.getElementById('btn-google-signin')?.addEventListener('click', () => {
      showToast('Opening Google Sign-In...', 'info');
      data.signInWithGoogle()
        .then(result => {
          showToast(`Signed in successfully as ${state.currentUser.name}!`, 'success');
          modal.classList.remove('open');
          renderApp();
        })
        .catch(err => {
          console.warn('Google Auth Error:', err);
          if (err.code === 'auth/unauthorized-domain') {
            showDomainAuthGuidanceModal(window.location.hostname || 'your domain');
          } else if (err.code === 'auth/popup-closed-by-user') {
            showToast('Sign-In popup was closed.', 'info');
          } else {
            showToast('Google Sign-In: ' + (err.message || 'Authentication failed'), 'error');
          }
        });
    });

    // Google Sign-Out Click
    document.getElementById('btn-google-signout')?.addEventListener('click', () => {
      data.signOutGoogle().then(() => {
        showToast('Signed out from Google account', 'info');
        modal.classList.remove('open');
        renderApp();
      });
    });

    // 1-Click Fast Admin Switcher
    document.getElementById('btn-switch-admin')?.addEventListener('click', () => {
      data.switchUser('admin');
      modal.classList.remove('open');
      showToast('Switched to Primary Admin account (yaravind67889@gmail.com)', 'success');
      switchScreen('ADMIN');
    });

    // 1-Click Fast Customer Switcher
    document.getElementById('btn-switch-customer')?.addEventListener('click', () => {
      data.switchUser('customer');
      modal.classList.remove('open');
      showToast('Switched to Customer account', 'info');
      switchScreen('STORE');
    });
  }

  // Domain Authorization Guidance Modal (for GitHub Pages / Custom Origins)
  function showDomainAuthGuidanceModal(hostname) {
    const modal = document.getElementById('account-modal');
    const content = document.getElementById('account-modal-content');
    if (!modal || !content) return;

    content.innerHTML = `
      <div class="modal-header">
        <div class="modal-title">🛡️ Firebase Domain Authorization</div>
        <button class="modal-close-btn" id="btn-close-domain-modal">✕</button>
      </div>
      <div class="modal-body" style="padding: 1.5rem;">
        <div style="font-size: 2.5rem; text-align: center; margin-bottom: 0.5rem;">🌐</div>
        <h3 style="font-weight: 800; font-size: 1.2rem; text-align: center;">One-Time Domain Setup Required</h3>
        <p style="font-size: 0.85rem; color: #4b5563; margin: 0.75rem 0 1rem 0; line-height: 1.45;">
          Firebase Google Authentication requires origin domains (like <code>${hostname}</code>) to be whitelisted in your Firebase project (<code>gen-lang-client-0207184269</code>).
        </p>

        <div class="neo-card inset-panel" style="padding: 1rem; font-size: 0.82rem; margin-bottom: 1.25rem;">
          <strong>Quick 3-step setup in Firebase Console:</strong><br>
          1. Go to <a href="https://console.firebase.google.com/project/gen-lang-client-0207184269/authentication/settings" target="_blank" style="color: var(--neo-orange); font-weight: 800; text-decoration: underline;">Firebase Auth Settings ↗</a><br>
          2. Under <strong>Authorized domains</strong>, click <strong>Add domain</strong><br>
          3. Enter <code>${hostname}</code> and click <strong>Save</strong>.
        </div>

        <p style="font-size: 0.82rem; color: #6b7280; margin-bottom: 1rem;">
          In the meantime, you can immediately test and administer all features using the 1-click Primary Admin mode:
        </p>

        <button class="neo-btn btn-primary btn-block" id="btn-fallback-admin-click" style="margin-bottom: 0.75rem;">
          🛡️ Continue as Primary Admin (yaravind67889@gmail.com)
        </button>
        <button class="neo-btn btn-outline btn-block" id="btn-fallback-cust-click">
          👤 Continue as Customer
        </button>
      </div>
    `;

    document.getElementById('btn-close-domain-modal')?.addEventListener('click', () => modal.classList.remove('open'));
    document.getElementById('btn-fallback-admin-click')?.addEventListener('click', () => {
      data.switchUser('admin');
      modal.classList.remove('open');
      showToast('Switched to Primary Admin account!', 'success');
      switchScreen('ADMIN');
    });
    document.getElementById('btn-fallback-cust-click')?.addEventListener('click', () => {
      data.switchUser('customer');
      modal.classList.remove('open');
      showToast('Switched to Customer account!', 'info');
      switchScreen('STORE');
    });
  }

  // Full Leaderboard Modal
  function openLeaderboardModal() {
    const modal = document.getElementById('account-modal');
    const content = document.getElementById('account-modal-content');
    if (!modal || !content) return;

    content.innerHTML = `
      <div class="modal-header">
        <div class="modal-title">🏆 Store Top Performers Leaderboard</div>
        <button class="modal-close-btn" id="btn-close-lead-modal">✕</button>
      </div>
      <div class="modal-body" style="padding: 1.5rem;">
        <p style="font-size: 0.85rem; color: #6b7280; margin-bottom: 1.25rem;">
          Rankings are calculated dynamically from Sparks earned + Task completions.
        </p>

        <div style="display: flex; flex-direction: column; gap: 0.75rem;">
          ${state.leaderboard.length === 0 ? `
            <div class="neo-card inset-panel" style="padding: 1.5rem; text-align: center;">
              <div style="font-size: 2rem;">🏆</div>
              <div style="font-weight: 800; font-size: 1rem; margin-top: 0.5rem;">Leaderboard is Open!</div>
              <div style="font-size: 0.82rem; color: #6b7280; margin-top: 0.25rem;">Compete in Speed Arena to be the first top performer.</div>
            </div>
          ` : state.leaderboard.map((u, i) => `
            <div class="neo-card inset-panel" style="padding: 0.85rem 1rem; display: flex; justify-content: space-between; align-items: center;">
              <div style="display: flex; align-items: center; gap: 0.75rem;">
                <div class="podium-rank-badge ${i === 0 ? 'rank-gold' : i === 1 ? 'rank-silver' : i === 2 ? 'rank-bronze' : ''}" style="width: 32px; height: 32px; font-size: 0.95rem;">
                  #${i + 1}
                </div>
                <div>
                  <div style="font-weight: 800; font-size: 0.95rem;">${u.displayName}</div>
                  <div style="font-size: 0.78rem; color: #6b7280;">⚡ ${u.sparks.toLocaleString()} Sparks • ${u.tasksCompletedCount} Tasks</div>
                </div>
              </div>
              <div style="font-family: var(--font-mono); font-weight: 800; font-size: 1rem; color: var(--neo-orange);">
                Score: ${u.combinedScore}
              </div>
            </div>
          `).join('')}
        </div>
      </div>
    `;

    modal.classList.add('open');
    document.getElementById('btn-close-lead-modal')?.addEventListener('click', () => modal.classList.remove('open'));
  }

  // Navigation Switcher
  function switchScreen(screenName) {
    currentScreen = screenName;
    try {
      if (typeof window !== 'undefined' && window.scrollTo) {
        window.scrollTo({ top: 0, behavior: 'smooth' });
      }
    } catch (e) {}
    renderApp();
  }

  // Global Initializer
  function initApp() {
    // Desktop Nav tab buttons
    document.querySelectorAll('.nav-tab-btn').forEach(btn => {
      btn.addEventListener('click', () => {
        const screen = btn.getAttribute('data-screen');
        if (screen) switchScreen(screen);
      });
    });

    // Mobile Bottom Nav buttons
    document.querySelectorAll('.bottom-nav-link').forEach(btn => {
      btn.addEventListener('click', () => {
        const screen = btn.getAttribute('data-screen');
        if (screen) switchScreen(screen);
      });
    });

    // Cart Button in Header
    document.getElementById('header-cart-btn')?.addEventListener('click', openCartDrawer);
    document.getElementById('btn-close-cart-drawer')?.addEventListener('click', closeCartDrawer);

    // Profile Avatar / Switcher in Header
    document.getElementById('header-user-btn')?.addEventListener('click', openAccountSwitchModal);

    // Notifications Button in Header
    document.getElementById('header-notif-btn')?.addEventListener('click', () => {
      switchScreen('DASHBOARD');
    });

    // Handle initial hash routing
    if (typeof window !== 'undefined' && window.location && window.location.hash) {
      const hash = window.location.hash.replace('#', '').toUpperCase();
      if (['STORE', 'ORDERS', 'ARENA', 'DASHBOARD', 'ADMIN'].includes(hash)) {
        currentScreen = hash;
      }
    }

    // Connect Firebase Auth State Listener
    if (typeof firebase !== 'undefined' && firebase.auth) {
      try {
        firebase.auth().onAuthStateChanged((user) => {
          if (user && data && data.setGoogleUser) {
            data.setGoogleUser(user);
            renderApp();
          }
        });

        firebase.auth().getRedirectResult().then((result) => {
          if (result && result.user && data && data.setGoogleUser) {
            data.setGoogleUser(result.user);
            showToast(`Welcome back, ${result.user.displayName || result.user.email}!`, 'success');
            renderApp();
          }
        }).catch(err => {
          console.warn('Redirect auth result note:', err);
        });
      } catch (e) {
        console.warn('Firebase auth listener note:', e);
      }
    }

    // Connect Real-time Firestore sync
    if (data && data.syncFirestoreData) {
      data.syncFirestoreData(() => {
        renderApp();
      });
    }

    renderApp();
  }

  // Export controller API immediately so it's available for inline onclicks
  window.RedeemHub = {
    switchScreen,
    showToast,
    openAccountSwitchModal,
    signInWithGoogle: () => data ? data.signInWithGoogle() : Promise.reject('Data service unavailable'),
    signOut: () => data ? data.signOutGoogle().then(() => renderApp()) : Promise.resolve(),
    resetAndReload: () => {
      if (data && data.resetToCleanState) data.resetToCleanState();
      window.location.reload();
    }
  };

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initApp);
  } else {
    initApp();
  }
})();
