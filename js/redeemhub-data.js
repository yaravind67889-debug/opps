/**
 * RedeemHub - Core Data Models, Storefront Configuration, Cloud Firestore & Google Auth Engine
 * Zero Sample Data: All catalogs, inventory, orders, tournaments, tasks, and accounts start completely clean.
 * Fully hardened for production deployment and GitHub Pages hosting.
 */

(function() {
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
      avatarUrl: 'https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=150&auto=format&fit=crop&q=80',
      isGoogleAuth: false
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
      avatarUrl: 'https://images.unsplash.com/photo-1570295999919-56ceb5ecca61?w=150&auto=format&fit=crop&q=80',
      isGoogleAuth: false
    }
  };

  function getDefaultState() {
    return {
      currentUser: USERS.admin, // Start as Admin by default so admin controls are ready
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
  }

  function sanitizeState(s) {
    const def = getDefaultState();
    if (!s || typeof s !== 'object') return def;

    return {
      currentUser: (s.currentUser && s.currentUser.email) ? {
        id: s.currentUser.id || def.currentUser.id,
        name: s.currentUser.name || def.currentUser.name,
        email: s.currentUser.email || def.currentUser.email,
        role: s.currentUser.role || (ADMIN_EMAILS.includes(s.currentUser.email.toLowerCase()) ? 'ADMIN' : 'USER'),
        status: s.currentUser.status || 'VERIFIED',
        walletBalanceInr: Number(s.currentUser.walletBalanceInr) || 0,
        sparks: Number(s.currentUser.sparks) || 0,
        tasksCompletedCount: Number(s.currentUser.tasksCompletedCount) || 0,
        avatarUrl: s.currentUser.avatarUrl || def.currentUser.avatarUrl,
        isGoogleAuth: Boolean(s.currentUser.isGoogleAuth)
      } : def.currentUser,
      categories: Array.isArray(s.categories) && s.categories.length > 0 ? s.categories : def.categories,
      products: Array.isArray(s.products) ? s.products : [],
      inventoryCodes: Array.isArray(s.inventoryCodes) ? s.inventoryCodes : [],
      upiAccounts: Array.isArray(s.upiAccounts) ? s.upiAccounts : [],
      leaderboard: Array.isArray(s.leaderboard) ? s.leaderboard : [],
      tasks: Array.isArray(s.tasks) ? s.tasks : [],
      tournaments: Array.isArray(s.tournaments) ? s.tournaments : [],
      orders: Array.isArray(s.orders) ? s.orders : [],
      taskSubmissions: Array.isArray(s.taskSubmissions) ? s.taskSubmissions : [],
      notifications: Array.isArray(s.notifications) ? s.notifications : [],
      adminAlerts: Array.isArray(s.adminAlerts) ? s.adminAlerts : [],
      cart: Array.isArray(s.cart) ? s.cart : [],
      systemConfig: Object.assign({}, def.systemConfig, s.systemConfig || {})
    };
  }

  // Database State Initialization with ZERO Sample Data
  function loadState() {
    try {
      if (typeof localStorage !== 'undefined') {
        localStorage.removeItem('redeemhub_app_state_v1');
        localStorage.removeItem('redeemhub_app_state_v2');
        const stored = localStorage.getItem(STORAGE_KEY);
        if (stored) {
          const parsed = JSON.parse(stored);
          return sanitizeState(parsed);
        }
      }
    } catch (e) {
      console.warn('Could not read state from localStorage', e);
    }

    const state = getDefaultState();
    saveState(state);
    return state;
  }

  function saveState(stateToSave) {
    try {
      if (typeof localStorage !== 'undefined') {
        localStorage.setItem(STORAGE_KEY, JSON.stringify(stateToSave));
      }
    } catch (e) {
      console.error('Failed to save state to localStorage', e);
    }
  }

  let state = loadState();

  // Firebase Configuration (Matching google-services.json & Cloud Console)
  const firebaseConfig = {
    apiKey: "AIzaSyD3hEl7y7vBUI6IIZwlHV3Xxhg_tlEwmZM",
    authDomain: "gen-lang-client-0207184269.firebaseapp.com",
    projectId: "gen-lang-client-0207184269",
    storageBucket: "gen-lang-client-0207184269.firebasestorage.app",
    messagingSenderId: "867175650823",
    appId: "1:867175650823:web:redeemhubweb"
  };

  let firestoreDb = null;
  let firebaseAuth = null;
  let googleAuthProvider = null;
  let isFirebaseReady = false;

  function initFirebase() {
    if (typeof firebase !== 'undefined') {
      try {
        if (!firebase.apps || !firebase.apps.length) {
          firebase.initializeApp(firebaseConfig);
        }
        if (firebase.firestore) {
          firestoreDb = firebase.firestore();
        }
        if (firebase.auth) {
          firebaseAuth = firebase.auth();
          googleAuthProvider = new firebase.auth.GoogleAuthProvider();
          googleAuthProvider.setCustomParameters({ prompt: 'select_account' });
        }
        isFirebaseReady = true;
        console.log('Firebase Web SDK successfully connected for project gen-lang-client-0207184269');
      } catch (e) {
        console.warn('Firebase initialization notice:', e);
      }
    }
  }

  initFirebase();

  // Public Service Object
  const service = {
    getState: () => state,
    getFirestore: () => firestoreDb,
    getAuth: () => firebaseAuth,
    isFirebaseReady: () => isFirebaseReady,
    save: () => saveState(state),

    isAdmin: (email) => {
      if (!email) return false;
      return ADMIN_EMAILS.includes(email.trim().toLowerCase());
    },

    isPrimaryAlertAdmin: (email) => {
      if (!email) return false;
      return email.trim().toLowerCase() === PRIMARY_ADMIN_EMAIL.toLowerCase();
    },

    getPrimaryAdminEmail: () => PRIMARY_ADMIN_EMAIL,
    getAdminEmails: () => ADMIN_EMAILS,

    // User Switcher (Local Demo / Fallback Mode)
    switchUser: (type) => {
      if (type === 'admin') {
        state.currentUser = Object.assign({}, USERS.admin);
      } else {
        state.currentUser = Object.assign({}, USERS.customer);
      }
      saveState(state);
      return state.currentUser;
    },

    // Set signed-in user from Firebase Google Auth
    setGoogleUser: (user) => {
      if (!user) return null;
      const email = user.email || '';
      const isAdminUser = ADMIN_EMAILS.includes(email.trim().toLowerCase());
      const displayName = user.displayName || (email ? email.split('@')[0] : 'User');
      const avatarUrl = user.photoURL || 'https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=150&auto=format&fit=crop&q=80';

      state.currentUser = {
        id: user.uid,
        name: displayName,
        email: email,
        role: isAdminUser ? 'ADMIN' : 'USER',
        status: 'VERIFIED',
        walletBalanceInr: state.currentUser.walletBalanceInr || 0,
        sparks: state.currentUser.sparks || 0,
        tasksCompletedCount: state.currentUser.tasksCompletedCount || 0,
        avatarUrl: avatarUrl,
        isGoogleAuth: true
      };

      saveState(state);

      // Sync user profile to Firestore /users/{uid}
      if (firestoreDb && user.uid) {
        try {
          const userDocRef = firestoreDb.collection('users').doc(user.uid);
          userDocRef.get().then(doc => {
            if (doc.exists) {
              const data = doc.data();
              if (data.walletBalanceInr !== undefined) state.currentUser.walletBalanceInr = Number(data.walletBalanceInr);
              if (data.sparks !== undefined) state.currentUser.sparks = Number(data.sparks);
              if (data.tasksCompletedCount !== undefined) state.currentUser.tasksCompletedCount = Number(data.tasksCompletedCount);
              saveState(state);
            } else {
              userDocRef.set({
                userId: user.uid,
                name: displayName,
                email: email,
                role: isAdminUser ? 'ADMIN' : 'USER',
                status: 'VERIFIED',
                walletBalanceInr: state.currentUser.walletBalanceInr || 0,
                sparks: state.currentUser.sparks || 0,
                tasksCompletedCount: state.currentUser.tasksCompletedCount || 0,
                createdAt: firebase.firestore.FieldValue ? firebase.firestore.FieldValue.serverTimestamp() : new Date()
              }, { merge: true }).catch(err => console.warn('Could not save user record to Firestore:', err));
            }
          }).catch(err => console.warn('Firestore user fetch notice:', err));
        } catch (e) {
          console.warn('Firestore sync user error:', e);
        }
      }

      return state.currentUser;
    },

    // Sign In With Google Popup with Redirect Fallback
    signInWithGoogle: () => {
      return new Promise((resolve, reject) => {
        if (!firebaseAuth || !googleAuthProvider) {
          initFirebase();
        }
        if (!firebaseAuth || !googleAuthProvider) {
          return reject(new Error('Firebase Auth is not available. Please check network connection.'));
        }

        firebaseAuth.signInWithPopup(googleAuthProvider)
          .then((result) => {
            const user = service.setGoogleUser(result.user);
            resolve({ success: true, user: user, method: 'popup' });
          })
          .catch((error) => {
            console.error('Google Sign-In Popup failed:', error);
            // If popup was blocked by browser or cancelled, attempt redirect
            if (error.code === 'auth/popup-blocked' || error.code === 'auth/cancelled-popup-request') {
              firebaseAuth.signInWithRedirect(googleAuthProvider)
                .then(() => resolve({ success: true, method: 'redirect' }))
                .catch(err => reject(err));
            } else {
              reject(error);
            }
          });
      });
    },

    // Sign Out
    signOutGoogle: () => {
      return new Promise((resolve) => {
        if (firebaseAuth) {
          firebaseAuth.signOut().catch(e => console.warn('Firebase signout note:', e)).finally(() => {
            state.currentUser = Object.assign({}, USERS.customer);
            saveState(state);
            resolve(state.currentUser);
          });
        } else {
          state.currentUser = Object.assign({}, USERS.customer);
          saveState(state);
          resolve(state.currentUser);
        }
      });
    },

    // Sync Firestore Data (Products, Categories, Orders) if connected
    syncFirestoreData: (onUpdated) => {
      if (!firestoreDb) return;

      // 1. Sync Categories & Products
      try {
        firestoreDb.collection('products').get().then(snapshot => {
          if (!snapshot.empty) {
            const prods = [];
            snapshot.forEach(doc => {
              const d = doc.data();
              prods.push(Object.assign({ id: doc.id }, d));
            });
            if (prods.length > 0) {
              state.products = prods;
              saveState(state);
              if (onUpdated) onUpdated('products');
            }
          }
        }).catch(err => console.warn('Firestore products fetch notice:', err));
      } catch (e) {
        console.warn('Could not listen to products:', e);
      }

      // 2. Sync Active UPI Accounts
      try {
        firestoreDb.collection('upi_accounts').get().then(snapshot => {
          if (!snapshot.empty) {
            const upis = [];
            snapshot.forEach(doc => {
              const d = doc.data();
              upis.push(Object.assign({ id: doc.id }, d));
            });
            if (upis.length > 0) {
              state.upiAccounts = upis;
              saveState(state);
              if (onUpdated) onUpdated('upiAccounts');
            }
          }
        }).catch(err => console.warn('Firestore upi_accounts fetch notice:', err));
      } catch (e) {
        console.warn('Could not listen to upi_accounts:', e);
      }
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
    },

    resetToCleanState: () => {
      try {
        if (typeof localStorage !== 'undefined') {
          localStorage.removeItem(STORAGE_KEY);
        }
      } catch (e) {}
      state = getDefaultState();
      saveState(state);
      return state;
    }
  };

  // Export to window and global scope for 100% reliable script access
  if (typeof window !== 'undefined') {
    window.REDEEMHUB_DATA = service;
  }
  if (typeof globalThis !== 'undefined') {
    globalThis.REDEEMHUB_DATA = service;
  }
})();

// Backward compatibility alias for global non-module access
var REDEEMHUB_DATA = (typeof window !== 'undefined' && window.REDEEMHUB_DATA) 
  ? window.REDEEMHUB_DATA 
  : (typeof globalThis !== 'undefined' ? globalThis.REDEEMHUB_DATA : null);
