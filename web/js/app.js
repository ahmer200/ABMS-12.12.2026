import { WebFirebaseSync } from './firebase-sync.js';
import { showQrLookupModal } from './modals.js';
import { AbmsWebStore } from './state.js';
import { APP_SCREENS, escHtml, t } from './strings.js';
import { renderDashboardView, renderLoginView, renderPurchaseView, renderSaleView } from './view-auth-dash.js';
import { renderChatView, renderInventoryView, renderShipmentsView } from './view-ops.js';
import { renderDailyClosingView, renderDirectoryView, renderReportsView, renderSettingsView, renderUserManualView } from './view-reports-settings.js';

const store = new AbmsWebStore();
const firebaseSync = new WebFirebaseSync(store);
store.attachSyncBridge(firebaseSync);
firebaseSync.ensureLoaded();

const stateBag = {};
const nav = {
  screen: 'DASHBOARD',
  showManual: false,
  manualScreenKey: 'LOGIN',
  scannedQuery: '',
  go(scr) {
    this.screen = scr;
    render();
  },
  openManual(screenKey) {
    this.manualScreenKey = screenKey;
    this.showManual = true;
    render();
  },
  closeManual() {
    this.showManual = false;
    render();
  },
  openQrLookup() {
    const lang = store.data.profile.language === 'UR' ? 'UR' : 'EN';
    showQrLookupModal(lang, store.data.inventory, (sku) => {
      this.scannedQuery = sku;
      if (stateBag.purchase) {
        stateBag.purchase.search = sku;
        stateBag.purchase.matched = null;
      }
      if (store.canAccessScreen('PURCHASE')) this.go('PURCHASE');
      else if (store.canAccessScreen('INVENTORY')) {
        stateBag.inv = { ...(stateBag.inv || {}), search: sku };
        this.go('INVENTORY');
      }
    });
  }
};

function applyDocumentThemeAndDir() {
  const p = store.data.profile;
  const html = document.documentElement;
  html.setAttribute('data-theme', p.darkMode ? 'dark' : 'light');
  html.setAttribute('data-font', p.fontSize || 'MEDIUM');
  html.setAttribute('dir', p.language === 'UR' ? 'rtl' : 'ltr');
  html.setAttribute('lang', p.language === 'UR' ? 'ur' : 'en');
}

function render() {
  applyDocumentThemeAndDir();
  const root = document.getElementById('abms-root');
  if (!root) return;

  if (nav.showManual) {
    renderUserManualView(root, store, nav, stateBag);
    return;
  }

  if (!store.currentEmployee) {
    renderLoginView(root, store, firebaseSync, nav);
    return;
  }

  const p = store.data.profile;
  const lang = p.language === 'UR' ? 'UR' : 'EN';
  const allowedScreens = APP_SCREENS.filter((s) => store.canAccessScreen(s.code));
  if (!allowedScreens.some((s) => s.code === nav.screen)) {
    nav.screen = allowedScreens[0]?.code || 'DASHBOARD';
  }
  const activeMeta = APP_SCREENS.find((s) => s.code === nav.screen) || APP_SCREENS[0];
  const pendingCount = store.data.syncQueue.length;

  const badge = {
    OFFLINE: { label: `${t(lang, 'Offline', 'آف لائن')}${pendingCount ? ` (${pendingCount})` : ''}`, color: '#E53935' },
    SYNCING: { label: `${t(lang, 'Syncing', 'سنک')} (${pendingCount})`, color: '#ED6C02' },
    SYNCED: { label: t(lang, 'Synced', 'سنکڈ'), color: '#2E7D32' },
    LOCAL_ONLY: { label: `${t(lang, 'Local', 'مقامی')}${pendingCount ? ` (${pendingCount})` : ''}`, color: '#D4AF37' }
  }[store.syncStatus] || { label: 'Local', color: '#D4AF37' };

  root.innerHTML = `
    <div class="abms-shell">
      <header class="abms-topbar no-print">
        ${nav.screen !== 'DASHBOARD' && allowedScreens.some((s) => s.code === 'DASHBOARD') ? `<button class="abms-btn abms-btn-sm" id="top-back">←</button>` : `<img src="./assets/abms-logo.jpg" alt="ABMS" class="abms-logo-circle" style="width:34px;height:34px;" />`}
        <span class="abms-topbar-title">${escHtml(lang === 'UR' ? activeMeta.ur : activeMeta.en)}</span>
        <button class="abms-badge" style="color:${badge.color};" id="top-sync">${escHtml(badge.label)}</button>
        <button class="abms-badge" style="color:var(--gold);" id="top-theme">${p.darkMode ? 'Light' : 'Dark'}</button>
        <button class="abms-badge" style="color:var(--gold);" id="top-lang">${lang === 'EN' ? 'اردو' : 'EN'}</button>
        <button class="abms-badge" style="color:var(--gold);" id="top-help" title="User Manual">(?)</button>
      </header>

      <nav class="abms-navstrip no-print">
        ${allowedScreens.map((s) => `
          <button class="abms-navtab ${nav.screen === s.code ? 'active' : ''}" data-scr="${s.code}">
            ${escHtml(lang === 'UR' ? s.ur : s.en)}
          </button>
        `).join('')}
      </nav>

      <main class="abms-main" id="abms-page"></main>
    </div>
  `;

  root.querySelector('#top-back')?.addEventListener('click', () => nav.go('DASHBOARD'));
  root.querySelector('#top-sync')?.addEventListener('click', () => firebaseSync.drainQueue());
  root.querySelector('#top-theme')?.addEventListener('click', () => store.toggleTheme());
  root.querySelector('#top-lang')?.addEventListener('click', () => store.toggleLanguage());
  root.querySelector('#top-help')?.addEventListener('click', () => nav.openManual(nav.screen));
  root.querySelectorAll('.abms-navtab').forEach((b) => b.addEventListener('click', () => nav.go(b.dataset.scr)));

  const page = root.querySelector('#abms-page');
  if (!store.canAccessScreen(nav.screen)) {
    page.innerHTML = `<div class="abms-row alert">${escHtml(t(lang, 'Access denied by Owner.', 'اونر کی طرف سے رسائی بند ہے۔'))}</div>`;
    return;
  }
  switch (nav.screen) {
    case 'DASHBOARD': renderDashboardView(page, store, nav); break;
    case 'PURCHASE': renderPurchaseView(page, store, nav, stateBag); break;
    case 'SALE': renderSaleView(page, store, nav, stateBag); break;
    case 'INVENTORY': renderInventoryView(page, store, stateBag); break;
    case 'SHIPMENTS': renderShipmentsView(page, store, stateBag); break;
    case 'REPORTS': renderReportsView(page, store, stateBag); break;
    case 'CHAT': renderChatView(page, store, stateBag); break;
    case 'DIRECTORY': renderDirectoryView(page, store, stateBag); break;
    case 'DAILY_CLOSING': renderDailyClosingView(page, store); break;
    case 'SETTINGS': renderSettingsView(page, store, stateBag); break;
    default: renderDashboardView(page, store, nav);
  }
}

store.subscribe(render);
render();
