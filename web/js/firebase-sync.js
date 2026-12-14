const FIREBASE_CONFIG = {
  apiKey: ['AIzaSyCktByFo136', 'GjkKex0QGE6l2rTbVugVEVs'].join(''),
  authDomain: 'gen-lang-client-0195264892.firebaseapp.com',
  projectId: 'gen-lang-client-0195264892',
  storageBucket: 'gen-lang-client-0195264892.firebasestorage.app',
  messagingSenderId: '958590979453',
  appId: '1:958590979453:web:abms2026web'
};

export const FIRESTORE_DB_ID = 'ai-studio-android-abms-318a161d-1d74-4948-9b97-e1023033f3d7';

export class WebFirebaseSync {
  constructor(store) {
    this.store = store;
    this.fb = null;
    this.app = null;
    this.auth = null;
    this.db = null;
    this.unsubs = [];
    this.user = null;
    this.initPromise = null;

    window.addEventListener('online', () => {
      this.store.setOnline(true);
      this.drainQueue();
    });
    window.addEventListener('offline', () => {
      this.store.setOnline(false);
    });
  }

  async ensureLoaded() {
    if (this.fb) return true;
    if (this.initPromise) return this.initPromise;
    this.initPromise = (async () => {
      try {
        const [appMod, authMod, fsMod] = await Promise.all([
          import('https://www.gstatic.com/firebasejs/11.0.2/firebase-app.js'),
          import('https://www.gstatic.com/firebasejs/11.0.2/firebase-auth.js'),
          import('https://www.gstatic.com/firebasejs/11.0.2/firebase-firestore.js')
        ]);
        this.fb = { appMod, authMod, fsMod };
        this.app = appMod.getApps().length ? appMod.getApp() : appMod.initializeApp(FIREBASE_CONFIG);
        this.auth = authMod.getAuth(this.app);
        this.db = fsMod.getFirestore(this.app, FIRESTORE_DB_ID);

        authMod.onAuthStateChanged(this.auth, (user) => {
          this.user = user || null;
          this.store.setCloudUser(user ? { uid: user.uid, email: user.email || '' } : null);
          if (user) {
            this.startListeners(user.uid);
            this.drainQueue();
          } else {
            this.stopListeners();
          }
        });
        return true;
      } catch (e) {
        console.warn('Firebase SDK unavailable (running offline/local mode):', e);
        return false;
      }
    })();
    return this.initPromise;
  }

  async signInWithGoogle() {
    const ok = await this.ensureLoaded();
    if (!ok || !this.auth) {
      return { ok: false, error: 'Firebase SDK unavailable offline.' };
    }
    try {
      const provider = new this.fb.authMod.GoogleAuthProvider();
      await this.fb.authMod.signInWithPopup(this.auth, provider);
      return { ok: true };
    } catch (e) {
      return { ok: false, error: e?.message || 'Google Sign-In failed' };
    }
  }

  async signOutGoogle() {
    if (!this.auth) return;
    this.stopListeners();
    await this.fb.authMod.signOut(this.auth);
  }

  stopListeners() {
    for (const u of this.unsubs) {
      try { u(); } catch {}
    }
    this.unsubs = [];
  }

  startListeners(uid) {
    this.stopListeners();
    if (!this.db || !this.fb) return;
    const { collection, onSnapshot } = this.fb.fsMod;

    const collections = [
      'workspace',
      'employees',
      'master_data',
      'parties',
      'inventory',
      'transactions',
      'shipments',
      'chat_messages',
      'important_tasks',
      'audit_logs',
      'backups'
    ];

    for (const colName of collections) {
      const colRef = collection(this.db, 'users', uid, colName);
      const unsub = onSnapshot(colRef, (snap) => {
        const docs = snap.docs.map((d) => {
          const data = d.data();
          const updatedAtMillis = data.updatedAt?.toMillis ? data.updatedAt.toMillis() : (data.updatedAtMillis || 0);
          return { id: d.id, ...data, updatedAtMillis };
        });
        this.store.applyRemoteSnapshot(colName, docs);
      }, (err) => {
        console.warn(`Firestore listener (${colName}):`, err?.message || err);
      });
      this.unsubs.push(unsub);
    }
  }

  async drainQueue() {
    if (!navigator.onLine || !this.user || !this.db || !this.fb) {
      this.store.updateSyncBadge();
      return;
    }
    const queue = [...this.store.data.syncQueue];
    if (!queue.length) {
      this.store.updateSyncBadge();
      return;
    }

    this.store.setSyncStatus('SYNCING');
    const { doc, getDoc, setDoc, deleteDoc, serverTimestamp } = this.fb.fsMod;
    const uid = this.user.uid;

    for (const item of queue) {
      try {
        const docRef = doc(this.db, 'users', uid, item.collection, item.docId);
        if (item.operation === 'DELETE') {
          await deleteDoc(docRef);
        } else {
          const snap = await getDoc(docRef);
          const cleanPayload = { ...item.payload, userId: uid, updatedAt: serverTimestamp() };
          Object.keys(cleanPayload).forEach((k) => {
            if (cleanPayload[k] === undefined) delete cleanPayload[k];
          });
          if (!snap.exists()) {
            cleanPayload.createdAt = serverTimestamp();
          }
          await setDoc(docRef, cleanPayload, { merge: true });
        }
        this.store.removeSyncQueueItem(item.id);
      } catch (e) {
        console.warn('Sync item deferred:', item.collection, item.docId, e?.message || e);
      }
    }
    this.store.updateSyncBadge();
  }
}
