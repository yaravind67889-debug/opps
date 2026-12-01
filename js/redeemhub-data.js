/**
 * RedeemHub - Core Data Models, Initial Storefront Seed, and Local Storage Database Engine
 * Replicates the Android repository and Firestore schema 100% faithfully.
 */

const REDEEMHUB_DATA = (function() {
  const STORAGE_KEY = 'redeemhub_app_state_v2';

  // Authorized Admin Emails matching firestore.rules and AuthManager.kt
  const ADMIN_EMAILS = [
    'yaravind67889@gmail.com',
    'redeemhubpaymentreferrnces@gmail.com',
    'redeemhub67889@gmail.com',
    'wow219084@gmail.com'
  ];

  const PRIMARY_ADMIN_EMAIL = 'yaravind67889@gmail.com';

  // Seed Categories
  const DEFAULT_CATEGORIES = [
    { id: 'cat_all', name: 'All Cards', icon: '✨', iconName: 'stars', colorHex: '#FF5701', productCount: 12 },
    { id: 'cat_gaming', name: 'Gaming', icon: '🎮', iconName: 'sports_esports', colorHex: '#8B5CF6', productCount: 4 },
    { id: 'cat_shopping', name: 'Shopping', icon: '🛍️', iconName: 'shopping_bag', colorHex: '#EC4899', productCount: 3 },
    { id: 'cat_streaming', name: 'Streaming', icon: '📺', iconName: 'live_tv', colorHex: '#EF4444', productCount: 2 },
    { id: 'cat_food', name: 'Food & Dining', icon: '🍔', iconName: 'restaurant', colorHex: '#F59E0B', productCount: 2 },
    { id: 'cat_travel', name: 'Travel & Tech', icon: '✈️', iconName: 'flight', colorHex: '#06B6D4', productCount: 1 }
  ];

  // Seed Products with multiple denominations and discounts
  const DEFAULT_PRODUCTS = [
    {
      id: 'prod_google_play',
      categoryId: 'cat_gaming',
      title: 'Google Play Gift Card',
      brand: 'Google',
      badge: 'POPULAR',
      rating: 4.9,
      description: 'Get apps, games, books, and in-game currencies seamlessly with instant digital delivery.',
      gradientStart: '#0086F8',
      gradientEnd: '#00D166',
      icon: '▶️',
      variants: [
        { id: 'var_gp_50', denominationInr: 50, priceInr: 48, discountPercent: 4, stockCount: 24, promoOffer: 'NONE' },
        { id: 'var_gp_100', denominationInr: 100, priceInr: 94, discountPercent: 6, stockCount: 40, promoOffer: 'NONE' },
        { id: 'var_gp_250', denominationInr: 250, priceInr: 230, discountPercent: 8, stockCount: 18, promoOffer: 'NONE' },
        { id: 'var_gp_500', denominationInr: 500, priceInr: 450, discountPercent: 10, stockCount: 15, promoOffer: 'BUY_1_GET_1' },
        { id: 'var_gp_1000', denominationInr: 1000, priceInr: 890, discountPercent: 11, stockCount: 10, promoOffer: 'NONE' }
      ]
    },
    {
      id: 'prod_amazon_pay',
      categoryId: 'cat_shopping',
      title: 'Amazon Pay E-Gift Voucher',
      brand: 'Amazon',
      badge: 'BESTSELLER',
      rating: 4.95,
      description: 'Instant balance reload for Amazon India shopping, bills, mobile recharge, and partner merchants.',
      gradientStart: '#FF9900',
      gradientEnd: '#146EB4',
      icon: '📦',
      variants: [
        { id: 'var_amz_100', denominationInr: 100, priceInr: 95, discountPercent: 5, stockCount: 32, promoOffer: 'NONE' },
        { id: 'var_amz_250', denominationInr: 250, priceInr: 235, discountPercent: 6, stockCount: 20, promoOffer: 'NONE' },
        { id: 'var_amz_500', denominationInr: 500, priceInr: 460, discountPercent: 8, stockCount: 25, promoOffer: 'NONE' },
        { id: 'var_amz_1000', denominationInr: 1000, priceInr: 910, discountPercent: 9, stockCount: 14, promoOffer: 'BUY_2_GET_2' },
        { id: 'var_amz_2000', denominationInr: 2000, priceInr: 1800, discountPercent: 10, stockCount: 8, promoOffer: 'NONE' }
      ]
    },
    {
      id: 'prod_steam_wallet',
      categoryId: 'cat_gaming',
      title: 'Steam Wallet Code (India)',
      brand: 'Valve',
      badge: 'HOT',
      rating: 4.85,
      description: 'Add INR wallet funds to your Steam account to purchase PC games, DLCs, and community items.',
      gradientStart: '#171A21',
      gradientEnd: '#66C0F4',
      icon: '💨',
      variants: [
        { id: 'var_stm_150', denominationInr: 150, priceInr: 140, discountPercent: 7, stockCount: 20, promoOffer: 'NONE' },
        { id: 'var_stm_300', denominationInr: 300, priceInr: 275, discountPercent: 8, stockCount: 15, promoOffer: 'NONE' },
        { id: 'var_stm_500', denominationInr: 500, priceInr: 450, discountPercent: 10, stockCount: 18, promoOffer: 'NONE' },
        { id: 'var_stm_1000', denominationInr: 1000, priceInr: 880, discountPercent: 12, stockCount: 12, promoOffer: 'NONE' }
      ]
    },
    {
      id: 'prod_apple_itunes',
      categoryId: 'cat_shopping',
      title: 'Apple App Store & iTunes Card',
      brand: 'Apple',
      badge: 'TRENDING',
      rating: 4.9,
      description: 'Use for App Store purchases, Apple Music subscriptions, iCloud storage, and games on iOS.',
      gradientStart: '#000000',
      gradientEnd: '#434343',
      icon: '🍎',
      variants: [
        { id: 'var_apl_250', denominationInr: 250, priceInr: 235, discountPercent: 6, stockCount: 15, promoOffer: 'NONE' },
        { id: 'var_apl_500', denominationInr: 500, priceInr: 460, discountPercent: 8, stockCount: 22, promoOffer: 'NONE' },
        { id: 'var_apl_1000', denominationInr: 1000, priceInr: 910, discountPercent: 9, stockCount: 10, promoOffer: 'NONE' }
      ]
    },
    {
      id: 'prod_netflix',
      categoryId: 'cat_streaming',
      title: 'Netflix Subscription Voucher',
      brand: 'Netflix',
      badge: 'MUST HAVE',
      rating: 4.88,
      description: 'Redeem directly to pay for Mobile, Basic, Standard, or Premium Netflix monthly plans.',
      gradientStart: '#E50914',
      gradientEnd: '#221F1F',
      icon: '🍿',
      variants: [
        { id: 'var_nflx_199', denominationInr: 199, priceInr: 179, discountPercent: 10, stockCount: 30, promoOffer: 'NONE' },
        { id: 'var_nflx_499', denominationInr: 499, priceInr: 439, discountPercent: 12, stockCount: 18, promoOffer: 'NONE' },
        { id: 'var_nflx_649', denominationInr: 649, priceInr: 569, discountPercent: 12, stockCount: 12, promoOffer: 'NONE' }
      ]
    },
    {
      id: 'prod_flipkart',
      categoryId: 'cat_shopping',
      title: 'Flipkart Digital Gift Card',
      brand: 'Flipkart',
      badge: 'POPULAR',
      rating: 4.78,
      description: 'Instant discount on electronics, fashion, groceries, and home appliances on Flipkart.',
      gradientStart: '#2874F0',
      gradientEnd: '#FFE500',
      icon: '🛒',
      variants: [
        { id: 'var_flp_100', denominationInr: 100, priceInr: 94, discountPercent: 6, stockCount: 25, promoOffer: 'NONE' },
        { id: 'var_flp_500', denominationInr: 500, priceInr: 465, discountPercent: 7, stockCount: 20, promoOffer: 'NONE' },
        { id: 'var_flp_1000', denominationInr: 1000, priceInr: 920, discountPercent: 8, stockCount: 15, promoOffer: 'NONE' }
      ]
    },
    {
      id: 'prod_swiggy',
      categoryId: 'cat_food',
      title: 'Swiggy Money Food Voucher',
      brand: 'Swiggy',
      badge: 'FOODIE',
      rating: 4.92,
      description: 'Order food, groceries via Instamart, or dine-out with instant 10% cash savings.',
      gradientStart: '#FC8019',
      gradientEnd: '#FFA04D',
      icon: '🛵',
      variants: [
        { id: 'var_swg_100', denominationInr: 100, priceInr: 90, discountPercent: 10, stockCount: 35, promoOffer: 'NONE' },
        { id: 'var_swg_250', denominationInr: 250, priceInr: 225, discountPercent: 10, stockCount: 28, promoOffer: 'NONE' },
        { id: 'var_swg_500', denominationInr: 500, priceInr: 440, discountPercent: 12, stockCount: 20, promoOffer: 'NONE' }
      ]
    },
    {
      id: 'prod_zomato',
      categoryId: 'cat_food',
      title: 'Zomato Dining & Delivery Voucher',
      brand: 'Zomato',
      badge: 'TOP DEAL',
      rating: 4.87,
      description: 'Treat yourself to your favorite restaurants with instant checkout discounts on Zomato.',
      gradientStart: '#CB202D',
      gradientEnd: '#2D2D2D',
      icon: '🍕',
      variants: [
        { id: 'var_zom_100', denominationInr: 100, priceInr: 90, discountPercent: 10, stockCount: 30, promoOffer: 'NONE' },
        { id: 'var_zom_250', denominationInr: 250, priceInr: 225, discountPercent: 10, stockCount: 22, promoOffer: 'NONE' },
        { id: 'var_zom_500', denominationInr: 500, priceInr: 445, discountPercent: 11, stockCount: 18, promoOffer: 'NONE' }
      ]
    },
    {
      id: 'prod_psn',
      categoryId: 'cat_gaming',
      title: 'PlayStation Network (PSN) Card',
      brand: 'Sony',
      badge: 'EXCLUSIVE',
      rating: 4.94,
      description: 'Recharge your India PlayStation Store wallet for PS4 and PS5 games, add-ons, and PS Plus.',
      gradientStart: '#003791',
      gradientEnd: '#002244',
      icon: '🎮',
      variants: [
        { id: 'var_psn_500', denominationInr: 500, priceInr: 450, discountPercent: 10, stockCount: 15, promoOffer: 'NONE' },
        { id: 'var_psn_1000', denominationInr: 1000, priceInr: 890, discountPercent: 11, stockCount: 12, promoOffer: 'NONE' },
        { id: 'var_psn_2500', denominationInr: 2500, priceInr: 2200, discountPercent: 12, stockCount: 8, promoOffer: 'NONE' }
      ]
    },
    {
      id: 'prod_xbox',
      categoryId: 'cat_gaming',
      title: 'Xbox Game Pass / Gift Card',
      brand: 'Microsoft',
      badge: 'GAMER CHOICE',
      rating: 4.89,
      description: 'Access hundreds of high-quality games on PC and Xbox console with instant voucher delivery.',
      gradientStart: '#107C10',
      gradientEnd: '#0E5C0E',
      icon: '🟩',
      variants: [
        { id: 'var_xbx_349', denominationInr: 349, priceInr: 310, discountPercent: 11, stockCount: 20, promoOffer: 'NONE' },
        { id: 'var_xbx_699', denominationInr: 699, priceInr: 610, discountPercent: 13, stockCount: 15, promoOffer: 'NONE' },
        { id: 'var_xbx_1059', denominationInr: 1059, priceInr: 920, discountPercent: 13, stockCount: 10, promoOffer: 'NONE' }
      ]
    },
    {
      id: 'prod_spotify',
      categoryId: 'cat_streaming',
      title: 'Spotify Premium 3-Month Voucher',
      brand: 'Spotify',
      badge: 'MUSIC',
      rating: 4.82,
      description: 'Ad-free music listening, offline downloads, and unlimited skips with Spotify Individual.',
      gradientStart: '#1DB954',
      gradientEnd: '#191414',
      icon: '🎵',
      variants: [
        { id: 'var_spt_299', denominationInr: 299, priceInr: 260, discountPercent: 13, stockCount: 25, promoOffer: 'NONE' },
        { id: 'var_spt_599', denominationInr: 599, priceInr: 510, discountPercent: 15, stockCount: 14, promoOffer: 'NONE' }
      ]
    },
    {
      id: 'prod_bgmi',
      categoryId: 'cat_gaming',
      title: 'BGMI UC & Free Fire Diamonds',
      brand: 'Krafton',
      badge: 'FLASH SALE',
      rating: 4.96,
      description: 'Direct in-game currency codes for Battlegrounds Mobile India and Garena Free Fire.',
      gradientStart: '#E65100',
      gradientEnd: '#FFB300',
      icon: '💎',
      variants: [
        { id: 'var_bgm_80', denominationInr: 80, priceInr: 72, discountPercent: 10, stockCount: 50, promoOffer: 'NONE' },
        { id: 'var_bgm_240', denominationInr: 240, priceInr: 210, discountPercent: 12, stockCount: 30, promoOffer: 'NONE' },
        { id: 'var_bgm_400', denominationInr: 400, priceInr: 345, discountPercent: 14, stockCount: 25, promoOffer: 'NONE' }
      ]
    }
  ];

  // Seed UPI Accounts for Dynamic Rotation
  const DEFAULT_UPI_ACCOUNTS = [
    {
      id: 'upi_acc_primary',
      accountName: 'RedeemHub Enterprise',
      upiVpa: 'redeemhub67889@okhdfcbank',
      bankName: 'HDFC Bank',
      isActive: true,
      priorityOrder: 1,
      receivedOrderCount: 42,
      dailyOrderCount: 8,
      dailyLimit: 25,
      isPausedByLimit: false
    },
    {
      id: 'upi_acc_backup',
      accountName: 'RedeemHub FastPay',
      upiVpa: 'yaravind67889@okaxis',
      bankName: 'Axis Bank',
      isActive: true,
      priorityOrder: 2,
      receivedOrderCount: 18,
      dailyOrderCount: 3,
      dailyLimit: 20,
      isPausedByLimit: false
    }
  ];

  // Seed Leaderboard Profiles
  const DEFAULT_LEADERBOARD = [
    { userId: 'user_aarav_99', displayName: 'Aarav Sharma', sparks: 4250, tasksCompletedCount: 18, combinedScore: 6050 },
    { userId: 'user_rohit_21', displayName: 'Rohit Verma', sparks: 3800, tasksCompletedCount: 14, combinedScore: 5200 },
    { userId: 'user_priya_k', displayName: 'Priya Kulkarni', sparks: 3100, tasksCompletedCount: 12, combinedScore: 4300 },
    { userId: 'user_vikram_x', displayName: 'Vikram Joshi', sparks: 2850, tasksCompletedCount: 10, combinedScore: 3850 },
    { userId: 'user_ananya_m', displayName: 'Ananya Mehra', sparks: 2400, tasksCompletedCount: 8, combinedScore: 3200 }
  ];

  // Seed Earn Tasks
  const DEFAULT_TASKS = [
    {
      id: 'task_telegram',
      title: 'Join Official Telegram Deals Channel',
      description: 'Subscribe to our verified Telegram group for instant flash voucher drops and code alerts.',
      rewardCoins: 100,
      rewardType: 'COINS',
      proofType: 'IMAGE',
      extractorHint: 'Upload screenshot showing Telegram membership',
      isCompleted: false
    },
    {
      id: 'task_trustpilot',
      title: 'Leave a 5-Star Honest Review',
      description: 'Review your purchase experience on Trustpilot to help fellow gamers find reliable gift cards.',
      rewardCoins: 250,
      rewardType: 'COINS',
      proofType: 'IMAGE',
      extractorHint: 'Upload screenshot of your published review',
      isCompleted: false
    },
    {
      id: 'task_instagram',
      title: 'Follow @RedeemHub on Instagram',
      description: 'Stay updated with weekly giveaway announcements, tournament streams, and winner reels.',
      rewardCoins: 50,
      rewardType: 'COINS',
      proofType: 'TEXT',
      extractorHint: 'Submit your Instagram username handle',
      isCompleted: false
    },
    {
      id: 'task_referral',
      title: 'Invite 3 Friends to RedeemHub',
      description: 'Share your personal referral link. Once 3 friends complete their first UPI voucher, get ₹50 cash in wallet.',
      rewardCoins: 500,
      rewardType: 'WALLET',
      proofType: 'TEXT',
      extractorHint: 'Paste emails of your 3 invited friends',
      isCompleted: false
    }
  ];

  // Seed Tournaments
  const DEFAULT_TOURNAMENTS = [
    {
      id: 'tourn_speed_championship',
      title: 'Reflex King: Reaction Speed Arena',
      gameType: 'REACTION',
      mode: 'SOLO',
      prizePoolSparks: 5000,
      roomCode: 'ARENA-778',
      inviteLink: 'https://redeemhub.in/arena?join=ARENA-778',
      maxSlots: 50,
      enrolledCount: 38,
      isActive: true
    },
    {
      id: 'tourn_math_sprint',
      title: 'Mind Blitz: Math Streak Marathon',
      gameType: 'MATH',
      mode: 'GROUP',
      prizePoolSparks: 8000,
      roomCode: 'MATH-902',
      inviteLink: 'https://redeemhub.in/arena?join=MATH-902',
      maxSlots: 100,
      enrolledCount: 64,
      isActive: true
    }
  ];

  // Seed Voucher Inventory Codes
  function generateInitialCodes(products) {
    const codes = [];
    products.forEach(p => {
      p.variants.forEach(v => {
        for (let i = 1; i <= 6; i++) {
          const randHex = Math.random().toString(36).substring(2, 6).toUpperCase();
          const randPin = Math.floor(1000 + Math.random() * 9000);
          const rawCode = `${p.brand.substring(0, 3).toUpperCase()}-${randHex}-${Math.floor(1000 + Math.random() * 9000)}-${Math.floor(1000 + Math.random() * 9000)}`;
          codes.push({
            id: `code_${v.id}_${i}`,
            variantId: v.id,
            productId: p.id,
            code: rawCode,
            pin: String(randPin),
            expirationDate: '31 Dec 2027',
            status: 'AVAILABLE',
            orderId: null,
            assignedAt: null
          });
        }
      });
    });
    return codes;
  }

  // Pre-seed Demo Users
  const USERS = {
    customer: {
      id: 'user_alex_cust_01',
      name: 'Alex Rivera',
      email: 'alex.customer@gmail.com',
      role: 'USER',
      status: 'VERIFIED',
      walletBalanceInr: 250,
      sparks: 350,
      tasksCompletedCount: 4,
      avatarUrl: 'https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=150&auto=format&fit=crop&q=80'
    },
    admin: {
      id: 'user_admin_yaravind',
      name: 'Aravind Y. (Primary Admin)',
      email: PRIMARY_ADMIN_EMAIL,
      role: 'ADMIN',
      status: 'VERIFIED',
      walletBalanceInr: 1500,
      sparks: 12500,
      tasksCompletedCount: 22,
      avatarUrl: 'https://images.unsplash.com/photo-1570295999919-56ceb5ecca61?w=150&auto=format&fit=crop&q=80'
    }
  };

  // Database State Initialization
  function loadState() {
    try {
      const stored = localStorage.getItem(STORAGE_KEY);
      if (stored) {
        return JSON.parse(stored);
      }
    } catch (e) {
      console.warn('Could not read state from localStorage', e);
    }

    const state = {
      currentUser: USERS.customer,
      categories: DEFAULT_CATEGORIES,
      products: DEFAULT_PRODUCTS,
      inventoryCodes: generateInitialCodes(DEFAULT_PRODUCTS),
      upiAccounts: DEFAULT_UPI_ACCOUNTS,
      leaderboard: DEFAULT_LEADERBOARD,
      tasks: DEFAULT_TASKS,
      tournaments: DEFAULT_TOURNAMENTS,
      orders: [
        {
          id: 'ORD-9821',
          userId: USERS.customer.id,
          customerEmail: USERS.customer.email,
          productTitle: 'Google Play Gift Card',
          variantId: 'var_gp_100',
          denomination: 100,
          quantity: 1,
          totalAmountInr: 94,
          assignedUpiAccountId: 'upi_acc_primary',
          assignedUpiVpa: 'redeemhub67889@okhdfcbank',
          utrNumber: '329188472910',
          screenshotAttached: true,
          status: 'COMPLETED',
          paymentMethod: 'UPI',
          sparksUsed: 0,
          sparksDiscountInr: 0,
          revealedCode: 'GPLY-4829-9912-1092',
          codePin: '8821',
          codeExpirationDate: '31 Dec 2027',
          createdAt: Date.now() - 3600000,
          completedAt: Date.now() - 3300000
        },
        {
          id: 'ORD-9942',
          userId: USERS.customer.id,
          customerEmail: USERS.customer.email,
          productTitle: 'Amazon Pay E-Gift Voucher',
          variantId: 'var_amz_500',
          denomination: 500,
          quantity: 1,
          totalAmountInr: 450,
          assignedUpiAccountId: 'upi_acc_primary',
          assignedUpiVpa: 'redeemhub67889@okhdfcbank',
          utrNumber: '482019920188',
          screenshotAttached: true,
          status: 'PENDING',
          paymentMethod: 'UPI',
          sparksUsed: 100,
          sparksDiscountInr: 10,
          revealedCode: null,
          codeExpirationDate: null,
          createdAt: Date.now() - 600000,
          expiresAt: Date.now() + 240000
        }
      ],
      taskSubmissions: [],
      notifications: [
        {
          id: 'notif_welcome',
          title: 'Welcome to RedeemHub ⚡',
          message: 'Explore instant discount vouchers with verified UPI payments and scratch code reveal.',
          type: 'SYSTEM',
          isRead: false,
          timestamp: Date.now() - 7200000
        },
        {
          id: 'notif_order_approved',
          title: 'Voucher Delivered! (ORD-9821)',
          message: 'Your Google Play Gift Card ₹100 code is unlocked in your Vault.',
          type: 'ORDER',
          isRead: false,
          timestamp: Date.now() - 3300000
        }
      ],
      adminAlerts: [
        {
          id: 'alert_new_order',
          title: 'New Pending UPI Payment',
          message: 'Order #ORD-9942 waiting for UTR 482019920188 review (₹450)',
          alertType: 'ORDER_APPROVAL',
          targetTab: 'APPROVALS',
          isRead: false,
          createdAt: Date.now() - 600000
        }
      ],
      cart: [],
      systemConfig: {
        sparksMaxDiscountPercent: 20,
        carouselIntervalSeconds: 4,
        maintenanceMode: false
      }
    };

    saveState(state);
    return state;
  }

  function saveState(state) {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    } catch (e) {
      console.error('Failed to save state to localStorage', e);
    }
  }

  let state = loadState();

  return {
    getState: () => state,
    save: () => saveState(state),

    isAdmin: (email) => {
      if (!email) return false;
      return ADMIN_EMAILS.includes(email.trim().toLowerCase());
    },

    isPrimaryAlertAdmin: (email) => {
      if (!email) return false;
      return email.trim().toLowerCase() === PRIMARY_ADMIN_EMAIL.toLowerCase();
    },

    // User Switcher
    switchUser: (type) => {
      if (type === 'admin') {
        state.currentUser = USERS.admin;
      } else {
        state.currentUser = USERS.customer;
      }
      saveState(state);
      return state.currentUser;
    },

    // Rotating UPI Account Selector
    getAssignedUpiAccount: () => {
      const active = state.upiAccounts.filter(a => a.isActive && !a.isPausedByLimit);
      if (active.length === 0) {
        return state.upiAccounts[0] || DEFAULT_UPI_ACCOUNTS[0];
      }
      // Sort by daily usage
      active.sort((a, b) => (a.dailyOrderCount || 0) - (b.dailyOrderCount || 0));
      return active[0];
    },

    // Assign Code from inventory for an approved order
    deliverVoucherCode: (variantId, orderId) => {
      let codeObj = state.inventoryCodes.find(c => c.variantId === variantId && c.status === 'AVAILABLE');
      if (!codeObj) {
        // Fallback: Generate fresh code if stock was depleted
        codeObj = {
          id: `code_gen_${Date.now()}`,
          variantId: variantId,
          code: `RDHB-${Math.random().toString(36).substring(2, 6).toUpperCase()}-${Math.floor(1000 + Math.random() * 9000)}-${Math.floor(1000 + Math.random() * 9000)}`,
          pin: String(Math.floor(1000 + Math.random() * 9000)),
          expirationDate: '31 Dec 2027',
          status: 'DELIVERED',
          orderId: orderId,
          assignedAt: Date.now()
        };
        state.inventoryCodes.push(codeObj);
      } else {
        codeObj.status = 'DELIVERED';
        codeObj.orderId = orderId;
        codeObj.assignedAt = Date.now();
      }
      saveState(state);
      return codeObj;
    }
  };
})();
