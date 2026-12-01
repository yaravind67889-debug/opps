/**
 * RedeemHub - Core Data Models, Storefront Configuration, and Local Storage Database Engine
 * Zero Sample Data: All catalogs, inventory, orders, tournaments, tasks, and accounts start completely clean.
 */

const REDEEMHUB_DATA = (function() {
  const STORAGE_KEY = 'redeemhub_app_state_v3_clean';

  // Authorized Admin Emails matching firestore.rules and AuthManager.kt
  const ADMIN_EMAILS = [
    'yaravind67889@gmail.com',
    'redeemhubpaymentreferrnces@gmail.com',
    'redeemhub67889@gmail.com',
    'wow219084@gmail.com'
  ];

  const PRIMARY_ADMIN_EMAIL = 'yaravind67889@gmail.com';

  // Base Structural Categories (matching seedFirestoreIfEmpty in RedeemHubRepository.kt)
  const BASE_CATEGORIES = [
    { id: 'cat_all', name: 'All Cards', icon: '✨', iconName: 'stars', colorHex: '#FF5701', productCount: 0 },
    { id: 'cat_gaming', name: 'Gaming', icon: '🎮', iconName: 'sports_esports', colorHex: '#8B5CF6', productCount: 0 },
    { id: 'cat_shopping', name: 'Shopping', icon: '🛍️', iconName: 'shopping_bag', colorHex: '#EC4899', productCount: 0 },
    { id: 'cat_streaming', name: 'Streaming', icon: '📺', iconName: 'live_tv', colorHex: '#EF4444', productCount: 0 },
    { id: 'cat_food', name: 'Food & Dining', icon: '🍔', iconName: 'restaurant', colorHex: '#F59E0B', productCount: 0 },
    { id: 'cat_travel', name: 'Travel & Tech', icon: '✈️', iconName: 'flight', colorHex: '#06B6D4', productCount: 0 }
  ];

  // Clean Zero-Data User Profiles
  const USERS = {
    customer: {
      id: 'user_cust_default',
      name: 'Customer',
      email: 'customer@gmail.com',
      role: 'USER',
      status: 'VERIFIED',
      walletBalanceInr: 0,
      sparks: 0,
      tasksCompletedCount: 0,
      avatarUrl: 'https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=150&auto=format&fit=crop&q=80'
    },
    admin: {
      id: 'user_admin_yaravind',
      name: 'Aravind Y. (Primary Admin)',
      email: PRIMARY_ADMIN_EMAIL,
      role: 'ADMIN',
      status: 'VERIFIED',
      walletBalanceInr: 0,
      sparks: 0,
      tasksCompletedCount: 0,
      avatarUrl: 'https://images.unsplash.com/photo-1570295999919-56ceb5ecca61?w=150&auto=format&fit=crop&q=80'
    }
  };

  // Database State Initialization with ZERO Sample Data
  function loadState() {
    // Clear out any old legacy local storage keys with sample data
    try {
      localStorage.removeItem('redeemhub_app_state_v1');
      localStorage.removeItem('redeemhub_app_state_v2');
      const stored = localStorage.getItem(STORAGE_KEY);
      if (stored) {
        return JSON.parse(stored);
      }
    } catch (e) {
      console.warn('Could not read state from localStorage', e);
    }

    const state = {
      currentUser: USERS.admin, // Start as Admin or Customer
      categories: BASE_CATEGORIES,
      products: [],          // ZERO sample products
      inventoryCodes: [],    // ZERO sample voucher codes
      upiAccounts: [],       // ZERO sample UPI accounts
      leaderboard: [],       // ZERO sample leaderboard profiles
      tasks: [],             // ZERO sample tasks
      tournaments: [],       // ZERO sample tournaments
      orders: [],            // ZERO sample orders
      taskSubmissions: [],   // ZERO sample task submissions
      notifications: [],     // ZERO sample notifications
      adminAlerts: [],       // ZERO sample admin alerts
      cart: [],              // Empty cart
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

  // Initialize Cloud Firestore if Firebase Web SDK is loaded
  let firestoreDb = null;
  if (typeof firebase !== 'undefined') {
    try {
      const firebaseConfig = {
        apiKey: "AIzaSyD3hEl7y7vBUI6IIZwlHV3Xxhg_tlEwmZM",
        authDomain: "gen-lang-client-0207184269.firebaseapp.com",
        projectId: "gen-lang-client-0207184269",
        storageBucket: "gen-lang-client-0207184269.firebasestorage.app",
        messagingSenderId: "867175650823",
        appId: "1:867175650823:web:redeemhubweb"
      };
      if (!firebase.apps || !firebase.apps.length) {
        firebase.initializeApp(firebaseConfig);
      }
      firestoreDb = firebase.firestore();
      console.log('Firebase Cloud Firestore successfully connected for gen-lang-client-0207184269');
    } catch (e) {
      console.warn('Firebase web initialization note:', e);
    }
  }

  return {
    getState: () => state,
    getFirestore: () => firestoreDb,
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
        return state.upiAccounts[0] || null;
      }
      active.sort((a, b) => (a.dailyOrderCount || 0) - (b.dailyOrderCount || 0));
      return active[0];
    },

    // Assign Code from inventory for an approved order
    deliverVoucherCode: (variantId, orderId) => {
      let codeObj = state.inventoryCodes.find(c => c.variantId === variantId && c.status === 'AVAILABLE');
      if (codeObj) {
        codeObj.status = 'DELIVERED';
        codeObj.orderId = orderId;
        codeObj.assignedAt = Date.now();
      }
      saveState(state);
      return codeObj;
    },

    // Method to purge all user data if requested
    purgeAllData: () => {
      state.products = [];
      state.inventoryCodes = [];
      state.upiAccounts = [];
      state.leaderboard = [];
      state.tasks = [];
      state.tournaments = [];
      state.orders = [];
      state.taskSubmissions = [];
      state.notifications = [];
      state.adminAlerts = [];
      state.cart = [];
      state.currentUser.walletBalanceInr = 0;
      state.currentUser.sparks = 0;
      state.currentUser.tasksCompletedCount = 0;
      saveState(state);
    }
  };
})();
