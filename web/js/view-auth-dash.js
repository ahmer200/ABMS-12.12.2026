import { printInvoicePdf, printQrSticker } from './exports.js';
import { closeModal, openModal, showOwnerOverrideModal, showQrStickerPreviewModal, showSendDocumentModal, showToast } from './modals.js';
import { MASTER_DATA_TYPES, OWNER_EMAIL, PAYMENT_METHODS, escHtml, formatMoney, t } from './strings.js';

function optionsDatalist(id, opts) {
  return `<datalist id="${id}">${opts.map((o) => `<option value="${escHtml(o)}">`).join('')}</datalist>`;
}

/**
 * Login Screen: Exact attached Logo (NO separate "ABMS" text on top!), Code + PIN,
 * Login-free User Manual button, Google Cloud Sync button.
 */
export function renderLoginView(root, store, firebaseSync, nav) {
  const lang = store.data.profile.language === 'UR' ? 'UR' : 'EN';
  const cloudConnected = !!store.cloudUser;
  if (nav.loginEmail === undefined) nav.loginEmail = OWNER_EMAIL;

  root.innerHTML = `
    <div class="abms-login-wrap">
      <div class="abms-login-box">
        <div style="width:100%;display:flex;justify-content:flex-end;">
          <button class="abms-badge" style="color:var(--gold);" id="login-lang-btn">
            ${lang === 'EN' ? 'اردو / EN' : 'EN / اردو'}
          </button>
        </div>

        <img src="./assets/abms-logo.jpg" alt="ABMS Logo" class="abms-logo-circle" style="width:128px;height:128px;margin:8px 0;" />

        <div class="abms-field" style="width:100%;">
          <label>${escHtml(t(lang, 'Email / User ID', 'ای میل / یوزر آئی ڈی'))}</label>
          <input class="abms-input mono" id="login-code" type="email" value="${escHtml(nav.loginEmail)}" autocomplete="username" />
        </div>
        <div class="abms-field" style="width:100%;">
          <label>${escHtml(t(lang, 'Password', 'پاس ورڈ'))}</label>
          <div style="display:flex;gap:6px;width:100%;">
            <input class="abms-input mono" style="flex:1;" id="login-pin" type="password" value="" autocomplete="current-password" />
            <button type="button" class="abms-btn abms-btn-sm" id="login-pw-toggle">${escHtml(t(lang, 'Show', 'دکھائیں'))}</button>
          </div>
        </div>
        <div id="login-err" style="color:var(--alert-red);font-size:12px;min-height:16px;"></div>

        <button class="abms-btn abms-btn-primary" style="width:100%;min-height:46px;" id="login-submit">
          ${escHtml(t(lang, 'Login', 'لاگ ان'))}
        </button>

        <button class="abms-btn" style="width:100%;" id="login-forgot">
          ${escHtml(t(lang, 'Forgot Password', 'پاس ورڈ بھول گئے'))}
        </button>

        <button class="abms-btn abms-btn-gold" style="width:100%;min-height:50px;" id="login-manual">
          ${escHtml(t(lang, 'User Manual - How to Use ABMS - Urdu / English', 'یوزر مینول - ABMS استعمال کرنے کا طریقہ - اردو / انگلش'))}
        </button>

        <div style="width:100%;border-top:1px solid var(--border);padding-top:10px;margin-top:4px;">
          ${cloudConnected ? `
            <div class="abms-row" style="border:1px solid var(--success-green);">
              <span class="abms-row-label" style="font-size:12px;">${escHtml(t(lang, 'Cloud Sync Connected', 'کلاؤڈ سنک منسلک ہے'))}</span>
              <button class="abms-btn abms-btn-sm" id="login-google-out">${escHtml(t(lang, 'Disconnect', 'منقطع'))}</button>
            </div>
          ` : `
            <button class="abms-btn" style="width:100%;" id="login-google-in">
              ${escHtml(t(lang, 'Sign in with Google (Cloud Auto-Sync)', 'گوگل سائن ان (کلاؤڈ آٹو سنک)'))}
            </button>
          `}
        </div>
      </div>
    </div>
  `;

  const codeEl = root.querySelector('#login-code');
  const pinEl = root.querySelector('#login-pin');
  const pwToggleEl = root.querySelector('#login-pw-toggle');
  codeEl?.addEventListener('input', (e) => { nav.loginEmail = e.target.value; });
  pwToggleEl?.addEventListener('click', () => {
    if (!pinEl) return;
    const isPw = pinEl.type === 'password';
    pinEl.type = isPw ? 'text' : 'password';
    pwToggleEl.textContent = isPw ? t(lang, 'Hide', 'چھپائیں') : t(lang, 'Show', 'دکھائیں');
  });

  root.querySelector('#login-lang-btn')?.addEventListener('click', () => store.toggleLanguage());
  root.querySelector('#login-submit')?.addEventListener('click', () => {
    const code = codeEl?.value || '';
    const pin = pinEl?.value || '';
    const res = store.login(code, pin);
    if (!res.ok) {
      root.querySelector('#login-err').textContent = res.error;
    } else {
      if (pinEl) pinEl.value = '';
      nav.go('DASHBOARD');
    }
  });
  pinEl?.addEventListener('keydown', (e) => {
    if (e.key === 'Enter') root.querySelector('#login-submit')?.click();
  });
  root.querySelector('#login-forgot')?.addEventListener('click', () => {
    openModal(
      t(lang, 'Password Help', 'پاس ورڈ رہنمائی'),
      `<p>${escHtml(t(lang, 'Staff passwords and permissions are managed by the Owner inside Settings -> Role Assign.', 'اسٹاف کے پاس ورڈ اور اختیارات اونر سیٹنگز -> رول اسائن سے تبدیل کر سکتا ہے۔'))}</p>`,
      `<button class="abms-btn abms-btn-primary" id="fp-ok">${escHtml(t(lang, 'OK', 'ٹھیک ہے'))}</button>`
    )?.querySelector('#fp-ok')?.addEventListener('click', closeModal);
  });
  root.querySelector('#login-manual')?.addEventListener('click', () => nav.openManual('LOGIN'));
  root.querySelector('#login-google-in')?.addEventListener('click', async () => {
    const r = await firebaseSync.signInWithGoogle();
    if (!r.ok) root.querySelector('#login-err').textContent = r.error;
    else showToast(t(lang, 'Cloud Sync Connected', 'کلاؤڈ سنک منسلک ہوگیا'));
  });
  root.querySelector('#login-google-out')?.addEventListener('click', () => firebaseSync.signOutGoogle());
}

/**
 * Requirement 1: Dashboard (Welcome Ahmer + Code ABMS-AHMER-4829, Red Payment Due Card,
 * Pending Invoices / Not Dispatched / Low Stock Alert Cards, Gold-Headed Quick Flows Cards, Important Kaam).
 */
export function renderDashboardView(root, store, nav) {
  const lang = store.data.profile.language === 'UR' ? 'UR' : 'EN';
  const emp = store.currentEmployee;
  const profile = store.data.profile;
  const txs = store.visibleTransactions();
  const sales = txs.filter((x) => x.txType === 'SALE');
  const paymentDue = sales.reduce((a, s) => a + Math.max(0, Number(s.balanceAmount || 0)), 0);
  const pendingCount = sales.filter((s) => Number(s.balanceAmount || 0) > 0.01).length;
  const notDispatchedCount = sales.filter((s) => !s.dispatched).length;
  const lowStock = store.data.inventory.filter((i) => Number(i.inHandQty) < Number(profile.lowStockLimit || 100));
  const tasks = store.visibleTasks();

  const quickFlows = [
    { id: 'qr', title: t(lang, 'QR Scanner / Lookup', 'کیو آر اسکینر / تلاش'), sub: t(lang, 'Scan SKU', 'اسکین'), show: true },
    { go: 'SALE', title: t(lang, 'Sale Flow', 'فروخت شروع کریں'), sub: t(lang, 'Open', 'کھولیں'), show: store.canAccessScreen('SALE') },
    { go: 'PURCHASE', title: t(lang, 'Purchase Flow', 'خریداری شروع کریں'), sub: t(lang, 'Open', 'کھولیں'), show: store.canAccessScreen('PURCHASE') },
    { go: 'DAILY_CLOSING', title: t(lang, 'Daily Closing', 'ڈیلی کلوزنگ'), sub: t(lang, 'Summary', 'خلاصہ'), show: store.canAccessScreen('DAILY_CLOSING') },
    { go: 'SHIPMENTS', title: t(lang, 'Shipments', 'شپمنٹس'), sub: t(lang, 'Sea / Air', 'سمندری / ہوائی'), show: store.canAccessScreen('SHIPMENTS') },
    { go: 'REPORTS', title: t(lang, '13 Reports', '13 رپورٹس'), sub: t(lang, 'View', 'دیکھیں'), show: store.canAccessScreen('REPORTS') },
    { go: 'DIRECTORY', title: t(lang, 'Customer / Vendor Directory', 'کسٹمر / سپلائر ڈائریکٹری'), sub: t(lang, 'Open', 'کھولیں'), show: store.canAccessScreen('DIRECTORY') },
    { go: 'SETTINGS', title: t(lang, 'Settings & Role Assign', 'سیٹنگز اور رولز'), sub: t(lang, 'Manage', 'انتظام'), show: store.canAccessScreen('SETTINGS') }
  ].filter((q) => q.show);

  root.innerHTML = `
    <div class="abms-welcome-card">
      <div>
        <div class="abms-welcome-title">${escHtml(t(lang, 'Welcome', 'خوش آمدید'))} ${escHtml(emp.name)}</div>
        <div class="abms-welcome-sub mono">${escHtml(t(lang, 'Code:', 'کوڈ:'))} ${escHtml(emp.code)}</div>
      </div>
      <button class="abms-btn abms-btn-sm abms-btn-primary" id="dash-logout">${escHtml(t(lang, 'Switch User', 'تبدیل صارف'))}</button>
    </div>

    <div class="abms-kpi-grid">
      <div class="abms-kpi-card kpi-red" id="dash-due">
        <span class="abms-kpi-label">${escHtml(t(lang, 'Payment Due', 'واجب الادا رقم'))}</span>
        <span class="abms-kpi-val mono">PKR ${formatMoney(paymentDue)}</span>
      </div>
      <div class="abms-kpi-card" id="dash-pending">
        <span class="abms-kpi-label">${escHtml(t(lang, 'Pending Invoices', 'زیر التواء بل'))}</span>
        <span class="abms-kpi-val mono">${pendingCount}</span>
      </div>
      <div class="abms-kpi-card" id="dash-not-disp">
        <span class="abms-kpi-label">${escHtml(t(lang, 'Not Dispatched', 'غیر ڈسپیچ'))}</span>
        <span class="abms-kpi-val mono">${notDispatchedCount}</span>
      </div>
      <div class="abms-kpi-card ${lowStock.length > 0 ? 'kpi-alert-border' : ''}" id="dash-low-stock">
        <span class="abms-kpi-label">${escHtml(t(lang, 'Low Stock Alert', 'کم اسٹاک الرٹ'))} (&lt; ${Number(profile.lowStockLimit || 100)})</span>
        <span class="abms-kpi-val mono" style="color:${lowStock.length > 0 ? '#FCA5A5' : 'var(--text)'};">${lowStock.length}</span>
      </div>
    </div>

    <div class="abms-section-strip">${escHtml(t(lang, 'QUICK FLOWS', 'فوری عمل'))}</div>
    <div class="abms-flow-grid">
      ${quickFlows.map((q) => `
        <div class="abms-flow-card" ${q.id ? `id="dash-${q.id}"` : `data-go="${q.go}"`}>
          <div class="abms-flow-title">${escHtml(q.title)}</div>
          <div class="abms-flow-sub"><span>${escHtml(q.sub)}</span><span style="color:var(--gold);font-weight:700;">→</span></div>
        </div>
      `).join('')}
    </div>

    <div class="abms-section-strip">${escHtml(t(lang, 'IMPORTANT KAAM', 'اہم کام'))}</div>
    <div class="abms-card" style="display:flex;flex-direction:column;gap:10px;">
      <div style="display:flex;gap:8px;align-items:center;">
        <input class="abms-input" id="task-input" style="flex:1;" placeholder="${escHtml(t(lang, 'Add Important Kaam...', 'اہم کام شامل کریں...'))}" />
        <button class="abms-btn abms-btn-gold" id="task-add">+</button>
      </div>
      ${tasks.map((tk) => `
        <div class="abms-row clickable task-toggle" data-id="${escHtml(tk.id)}">
          <span class="abms-row-label" style="${tk.done ? 'text-decoration:line-through;opacity:0.65;' : ''}">
            ${tk.done ? '☑' : '☐'} ${escHtml(tk.title)}
          </span>
          <span class="abms-row-val" style="color:var(--gold);">${tk.done ? escHtml(t(lang, 'Done', 'مکمل')) : escHtml(t(lang, 'Open', 'باقی'))}</span>
        </div>
      `).join('')}
    </div>
  `;

  root.querySelector('#dash-logout')?.addEventListener('click', () => {
    nav.loginEmail = OWNER_EMAIL;
    store.logout();
  });
  root.querySelector('#dash-due')?.addEventListener('click', () => store.canAccessScreen('REPORTS') && nav.go('REPORTS'));
  root.querySelector('#dash-pending')?.addEventListener('click', () => store.canAccessScreen('SALE') && nav.go('SALE'));
  root.querySelector('#dash-not-disp')?.addEventListener('click', () => store.canAccessScreen('REPORTS') && nav.go('REPORTS'));
  root.querySelector('#dash-low-stock')?.addEventListener('click', () => store.canAccessScreen('INVENTORY') && nav.go('INVENTORY'));
  root.querySelector('#dash-qr')?.addEventListener('click', () => nav.openQrLookup());
  root.querySelectorAll('[data-go]').forEach((el) => el.addEventListener('click', () => nav.go(el.dataset.go)));
  root.querySelector('#task-add')?.addEventListener('click', () => {
    const inp = root.querySelector('#task-input');
    if (inp?.value?.trim()) {
      store.addTask(inp.value);
      inp.value = '';
    }
  });
  root.querySelectorAll('.task-toggle').forEach((el) => {
    el.addEventListener('click', () => {
      const tk = tasks.find((x) => x.id === el.dataset.id);
      if (tk) store.toggleTask(tk);
    });
  });
}

/**
 * Requirement 2 & 13: Purchase Screen
 * - Search: if exists only that opens
 * - 8-Field Uniqueness Block
 * - Auto SKU + Name + QR
 * - Buttons: Print Sticker, New Entry, Back (NO Cancel button!)
 */
export function renderPurchaseView(root, store, nav, stateBag) {
  const lang = store.data.profile.language === 'UR' ? 'UR' : 'EN';
  const profile = store.data.profile;
  if (!stateBag.purchase) {
    stateBag.purchase = {
      search: nav.scannedQuery || '',
      matched: null,
      lastSaved: null,
      size: '', category: '', subCategory: '', colour: '', shape: '', oneTp: '', unit: 'Pcs', batchNo: '',
      centRmb: '', pricePkr: '', qty: '', ferigdAmount: '1.80', ferigdMode: 'By Sea',
      rmbToPkrRate: String(profile.defaultRmbRate || 39.5), supplierName: '',
      paymentMethod: 'CASH', paidAmount: '', remarks: ''
    };
    nav.scannedQuery = '';
  }
  const st = stateBag.purchase;
  if (st.search && !st.matched) {
    const q = st.search.trim().toLowerCase();
    const hit = store.data.inventory.find((i) => i.skuId.toLowerCase() === q || i.skuName.toLowerCase().includes(q) || i.batchNo.toLowerCase() === q);
    if (hit) st.matched = hit;
  }

  const datalists = MASTER_DATA_TYPES.map((m) => optionsDatalist(`dl_${m.code}`, store.masterOptions(m.code))).join('');

  root.innerHTML = `
    ${datalists}
    <div class="abms-toolbar">
      <input class="abms-input" style="flex:1;" id="pur-search" value="${escHtml(st.search)}" placeholder="${escHtml(t(lang, 'Search Existing Item (SKU / Name / Batch)', 'موجودہ آئٹم تلاش کریں (SKU / نام / بیچ)'))}" />
      <button class="abms-btn abms-btn-primary" id="pur-search-btn">${escHtml(t(lang, 'Search', 'تلاش'))}</button>
      <button class="abms-btn" id="pur-qr-btn">QR</button>
    </div>

    ${st.matched ? `
      <div class="abms-row alert" style="border-bottom:1px solid var(--gold);">
        <span class="abms-row-label">${escHtml(t(lang, 'Existing Item Opened (Add Quantity Only):', 'موجودہ آئٹم کھل گیا:'))} <strong class="mono">${escHtml(st.matched.skuId)}</strong> • ${escHtml(st.matched.skuName)} • In Hand: ${st.matched.inHandQty}</span>
        <button class="abms-btn abms-btn-sm" id="pur-clear-match">${escHtml(t(lang, 'New Entry', 'نیا اندراج'))}</button>
      </div>
    ` : ''}

    <div class="abms-field-grid">
      <div class="abms-field"><label>${escHtml(t(lang, 'Size', 'سائز'))}</label><input class="abms-input pur-f" list="dl_SIZE" data-k="size" value="${escHtml(st.size)}" ${st.matched ? 'readonly' : ''} /></div>
      <div class="abms-field"><label>${escHtml(t(lang, 'Category', 'کیٹیگری'))}</label><input class="abms-input pur-f" list="dl_CATEGORY" data-k="category" value="${escHtml(st.category)}" ${st.matched ? 'readonly' : ''} /></div>
      <div class="abms-field"><label>${escHtml(t(lang, 'Sub Category', 'سب کیٹیگری'))}</label><input class="abms-input pur-f" list="dl_SUB_CATEGORY" data-k="subCategory" value="${escHtml(st.subCategory)}" ${st.matched ? 'readonly' : ''} /></div>
      <div class="abms-field"><label>${escHtml(t(lang, 'Color', 'رنگ'))}</label><input class="abms-input pur-f" list="dl_COLOUR" data-k="colour" value="${escHtml(st.colour)}" ${st.matched ? 'readonly' : ''} /></div>
      <div class="abms-field"><label>${escHtml(t(lang, 'Shape', 'شکل'))}</label><input class="abms-input pur-f" list="dl_SHAPE" data-k="shape" value="${escHtml(st.shape)}" ${st.matched ? 'readonly' : ''} /></div>
      <div class="abms-field"><label>1TP</label><input class="abms-input pur-f" list="dl_ONE_TP" data-k="oneTp" value="${escHtml(st.oneTp)}" ${st.matched ? 'readonly' : ''} /></div>
      <div class="abms-field"><label>${escHtml(t(lang, 'Unit', 'یونٹ'))}</label><input class="abms-input pur-f" list="dl_ITEM_UNIT" data-k="unit" value="${escHtml(st.unit)}" ${st.matched ? 'readonly' : ''} /></div>
      <div class="abms-field"><label>${escHtml(t(lang, 'Batch #', 'بیچ'))}</label><input class="abms-input pur-f" data-k="batchNo" value="${escHtml(st.batchNo)}" ${st.matched ? 'readonly' : ''} /></div>
      <div class="abms-field"><label>${escHtml(t(lang, 'Cent (RMB)', 'سینٹ RMB'))}</label><input class="abms-input pur-f mono" type="number" step="any" data-k="centRmb" value="${escHtml(st.centRmb)}" /></div>
      <div class="abms-field"><label>${escHtml(t(lang, 'Price (PKR)', 'قیمت PKR'))}</label><input class="abms-input pur-f mono" type="number" step="any" data-k="pricePkr" value="${escHtml(st.pricePkr)}" /></div>
      <div class="abms-field"><label>${escHtml(t(lang, 'Qty', 'مقدار'))}</label><input class="abms-input pur-f mono" type="number" step="any" data-k="qty" value="${escHtml(st.qty)}" /></div>
      <div class="abms-field"><label>Ferigd</label><input class="abms-input pur-f mono" type="number" step="any" data-k="ferigdAmount" value="${escHtml(st.ferigdAmount)}" /></div>
      <div class="abms-field"><label>${escHtml(t(lang, 'Mode', 'موڈ'))}</label><input class="abms-input pur-f" list="dl_SHIPMENT_MODE" data-k="ferigdMode" value="${escHtml(st.ferigdMode)}" /></div>
      <div class="abms-field"><label>RMB → PKR</label><input class="abms-input pur-f mono" type="number" step="any" data-k="rmbToPkrRate" value="${escHtml(st.rmbToPkrRate)}" /></div>
      <div class="abms-field"><label>${escHtml(t(lang, 'Supplier', 'سپلائر'))}</label><input class="abms-input pur-f" list="dl_SUPPLIER" data-k="supplierName" value="${escHtml(st.supplierName)}" /></div>
      <div class="abms-field"><label>${escHtml(t(lang, 'Payment Method', 'ادائیگی کا طریقہ'))}</label>
        <select class="abms-select" id="pur-pay-method">
          ${PAYMENT_METHODS.map((m) => `<option value="${m.code}" ${st.paymentMethod === m.code ? 'selected' : ''}>${escHtml(t(lang, m.en, m.ur))}</option>`).join('')}
        </select>
      </div>
      <div class="abms-field"><label>${escHtml(t(lang, 'Paid PKR', 'ادا شدہ رقم'))}</label><input class="abms-input pur-f mono" type="number" step="any" data-k="paidAmount" value="${escHtml(st.paidAmount)}" /></div>
      <div class="abms-field"><label>${escHtml(t(lang, 'Remarks', 'ریمارکس'))}</label><input class="abms-input pur-f" data-k="remarks" value="${escHtml(st.remarks)}" /></div>
    </div>

    <div class="abms-row">
      <span class="abms-row-label">${escHtml(t(lang, 'Amount', 'کل رقم'))}</span>
      <span class="abms-row-val mono" id="pur-amount-val">PKR ${formatMoney((Number(st.qty || 0)) * (Number(st.pricePkr || 0) || (Number(st.centRmb || 0) * Number(st.rmbToPkrRate || 0) + Number(st.ferigdAmount || 0))))}</span>
    </div>

    <div class="abms-toolbar" style="justify-content:space-between;">
      <button class="abms-btn abms-btn-primary" id="pur-print">${escHtml(t(lang, 'Print Sticker', 'اسٹیکر پرنٹ'))}</button>
      <button class="abms-btn abms-btn-gold" id="pur-save">${escHtml(st.matched ? t(lang, 'Add Quantity', 'مقدار شامل کریں') : t(lang, 'New Entry', 'نیا اندراج'))}</button>
      <button class="abms-btn" id="pur-back">${escHtml(t(lang, 'Back', 'واپس'))}</button>
    </div>
  `;

  const applyItemToFields = (item) => {
    st.matched = item;
    st.size = item.size; st.category = item.category; st.subCategory = item.subCategory;
    st.colour = item.colour; st.shape = item.shape; st.oneTp = item.oneTp;
    st.unit = item.unit; st.batchNo = item.batchNo;
    st.centRmb = String(item.centRmb); st.pricePkr = String(item.pricePkr);
    st.ferigdAmount = String(item.ferigdAmount); st.ferigdMode = item.ferigdMode;
    st.supplierName = item.supplierName;
  };

  root.querySelector('#pur-search')?.addEventListener('input', (e) => { st.search = e.target.value; });
  root.querySelector('#pur-search-btn')?.addEventListener('click', () => {
    const q = (st.search || '').trim().toLowerCase();
    const hit = store.data.inventory.find((i) =>
      i.skuId.toLowerCase() === q || i.skuName.toLowerCase().includes(q) || i.batchNo.toLowerCase() === q
    );
    if (hit) {
      applyItemToFields(hit);
      renderPurchaseView(root, store, nav, stateBag);
    } else {
      st.matched = null;
      showToast(t(lang, 'No existing item found — enter New Entry fields', 'کوئی موجودہ آئٹم نہیں ملا'));
      renderPurchaseView(root, store, nav, stateBag);
    }
  });
  root.querySelector('#pur-qr-btn')?.addEventListener('click', () => nav.openQrLookup());
  root.querySelector('#pur-clear-match')?.addEventListener('click', () => {
    st.matched = null;
    renderPurchaseView(root, store, nav, stateBag);
  });
  root.querySelectorAll('.pur-f').forEach((el) => {
    el.addEventListener('input', (e) => {
      st[el.dataset.k] = e.target.value;
      const amt = (Number(st.qty || 0)) * (Number(st.pricePkr || 0) || (Number(st.centRmb || 0) * Number(st.rmbToPkrRate || 0) + Number(st.ferigdAmount || 0)));
      const lbl = root.querySelector('#pur-amount-val');
      if (lbl) lbl.textContent = `PKR ${formatMoney(amt)}`;
    });
  });
  root.querySelector('#pur-pay-method')?.addEventListener('change', (e) => { st.paymentMethod = e.target.value; });

  root.querySelector('#pur-save')?.addEventListener('click', () => {
    if (st.matched) {
      const res = store.addQtyToExisting(st.matched, st);
      if (res.status === 'OK') {
        st.lastSaved = res.item;
        st.matched = res.item;
        st.qty = '';
        showToast(res.message);
      } else showToast(res.message);
      return;
    }
    const res = store.saveNewPurchase(st);
    if (res.status === 'EXISTING_8_FIELD') {
      applyItemToFields(res.item);
      showToast(res.message);
      renderPurchaseView(root, store, nav, stateBag);
    } else if (res.status === 'OK') {
      st.lastSaved = res.item;
      st.qty = '';
      showToast(res.message);
      showQrStickerPreviewModal(lang, profile, res.item, () => printQrSticker(profile, res.item));
    } else {
      showToast(res.message);
    }
  });

  root.querySelector('#pur-print')?.addEventListener('click', () => {
    const target = st.matched || st.lastSaved;
    if (!target) {
      showToast(t(lang, 'Save or open an item first', 'پہلے آئٹم محفوظ کریں یا کھولیں'));
      return;
    }
    showQrStickerPreviewModal(lang, profile, target, () => printQrSticker(profile, target));
  });

  root.querySelector('#pur-back')?.addEventListener('click', () => nav.go('DASHBOARD'));
}

/**
 * Requirement 3 & 15: Sale Screen
 * - 8 Filter Keywords + SEARCH / CLEAR (show ONLY matching)
 * - 15-col single-line table
 * - Click item -> In Hand read-only, Qty manual, Price Cost PKR +10%/15%/20%/Custom%/Manual
 * - Cart Checkout, Send Invoice, Return / Wapsi
 */
export function renderSaleView(root, store, nav, stateBag) {
  const lang = store.data.profile.language === 'UR' ? 'UR' : 'EN';
  const profile = store.data.profile;
  if (!stateBag.sale) {
    stateBag.sale = {
      filters: { size: '', category: '', subCategory: '', colour: '', shape: '', oneTp: '', unit: '', batchNo: '' },
      applied: false,
      cart: [],
      invoiceNo: `INV-${String(Date.now()).slice(-6)}`,
      partyId: '',
      walkInName: '',
      walkInPhone: '',
      paymentMethod: 'CASH',
      paidAmount: '',
      dispatched: true,
      remarks: ''
    };
  }
  const st = stateBag.sale;
  const f = st.filters;
  const matching = st.applied
    ? store.data.inventory.filter((i) =>
      (!f.size || i.size.toLowerCase().includes(f.size.toLowerCase())) &&
      (!f.category || i.category.toLowerCase().includes(f.category.toLowerCase())) &&
      (!f.subCategory || i.subCategory.toLowerCase().includes(f.subCategory.toLowerCase())) &&
      (!f.colour || i.colour.toLowerCase().includes(f.colour.toLowerCase())) &&
      (!f.shape || i.shape.toLowerCase().includes(f.shape.toLowerCase())) &&
      (!f.oneTp || i.oneTp.toLowerCase().includes(f.oneTp.toLowerCase())) &&
      (!f.unit || i.unit.toLowerCase().includes(f.unit.toLowerCase())) &&
      (!f.batchNo || i.batchNo.toLowerCase().includes(f.batchNo.toLowerCase()))
    )
    : store.data.inventory;

  const customers = store.data.parties.filter((p) => p.partyType === 'CUSTOMER');
  const cartTotal = st.cart.reduce((a, l) => a + l.qty * l.unitPrice, 0);

  root.innerHTML = `
    <div class="abms-field-grid">
      <div class="abms-field"><label>Size</label><input class="abms-input sale-f" data-k="size" value="${escHtml(f.size)}" /></div>
      <div class="abms-field"><label>Category</label><input class="abms-input sale-f" data-k="category" value="${escHtml(f.category)}" /></div>
      <div class="abms-field"><label>Sub</label><input class="abms-input sale-f" data-k="subCategory" value="${escHtml(f.subCategory)}" /></div>
      <div class="abms-field"><label>Color</label><input class="abms-input sale-f" data-k="colour" value="${escHtml(f.colour)}" /></div>
      <div class="abms-field"><label>Shape</label><input class="abms-input sale-f" data-k="shape" value="${escHtml(f.shape)}" /></div>
      <div class="abms-field"><label>1TP</label><input class="abms-input sale-f" data-k="oneTp" value="${escHtml(f.oneTp)}" /></div>
      <div class="abms-field"><label>Unit</label><input class="abms-input sale-f" data-k="unit" value="${escHtml(f.unit)}" /></div>
      <div class="abms-field"><label>Batch</label><input class="abms-input sale-f" data-k="batchNo" value="${escHtml(f.batchNo)}" /></div>
    </div>

    <div class="abms-toolbar">
      <button class="abms-btn abms-btn-primary" id="sale-search">${escHtml(t(lang, 'SEARCH', 'تلاش کریں'))}</button>
      <button class="abms-btn" id="sale-clear">${escHtml(t(lang, 'CLEAR', 'صاف کریں'))}</button>
      <button class="abms-btn" id="sale-return">${escHtml(t(lang, 'Return / Wapsi', 'واپسی'))}</button>
      <span style="margin-inline-start:auto;font-weight:700;color:var(--gold);">${matching.length} SKUs • Cart: ${st.cart.length} (PKR ${formatMoney(cartTotal)})</span>
    </div>

    <div class="abms-table-wrap">
      <table class="abms-table">
        <thead>
          <tr>
            <th>SKU ID</th><th>SKU Name</th><th>Size</th><th>Category</th><th>Sub</th>
            <th>Color</th><th>Shape</th><th>1TP</th><th>Unit</th><th>Batch</th>
            <th>Cent</th><th>Ferigd</th><th>Opening Wt/Pcs</th><th>Rec Date</th><th>Remarks</th>
          </tr>
        </thead>
        <tbody>
          ${matching.map((i) => `
            <tr class="clickable sale-pick" data-id="${escHtml(i.id)}">
              <td class="mono">${escHtml(i.skuId)}</td>
              <td>${escHtml(i.skuName)} (${escHtml(i.inHandQty)})</td>
              <td>${escHtml(i.size)}</td><td>${escHtml(i.category)}</td><td>${escHtml(i.subCategory)}</td>
              <td>${escHtml(i.colour)}</td><td>${escHtml(i.shape)}</td><td>${escHtml(i.oneTp)}</td>
              <td>${escHtml(i.unit)}</td><td>${escHtml(i.batchNo)}</td>
              <td class="mono">${i.centRmb}</td>
              <td>Ferigd ${Number(i.ferigdAmount).toFixed(2)} ${escHtml(i.ferigdMode)}</td>
              <td class="mono">${i.openingQty}</td><td>${escHtml(i.recDate)}</td><td>${escHtml(i.remarks)}</td>
            </tr>
          `).join('')}
        </tbody>
      </table>
    </div>

    ${st.cart.length ? `
      <div class="abms-section-strip">${escHtml(t(lang, 'SALE CART & CHECKOUT', 'سیل کارٹ اور بل'))}</div>
      ${st.cart.map((l, idx) => `
        <div class="abms-row">
          <span class="abms-row-label mono">${escHtml(l.skuId)} • ${escHtml(l.skuName)} (${l.qty} × ${formatMoney(l.unitPrice)})</span>
          <span class="abms-row-val mono">PKR ${formatMoney(l.qty * l.unitPrice)}</span>
          <button class="abms-btn abms-btn-sm cart-del" data-idx="${idx}">✕</button>
        </div>
      `).join('')}
      <div class="abms-field-grid">
        <div class="abms-field"><label>${escHtml(t(lang, 'Invoice No', 'انوائس نمبر'))}</label><input class="abms-input mono" id="sc-inv" value="${escHtml(st.invoiceNo)}" /></div>
        <div class="abms-field"><label>${escHtml(t(lang, 'Customer (Directory)', 'کسٹمر'))}</label>
          <select class="abms-select" id="sc-party">
            <option value="">${escHtml(t(lang, '-- Walk-In Customer --', '-- واک ان کسٹمر --'))}</option>
            ${customers.map((c) => `<option value="${escHtml(c.id)}" ${st.partyId === c.id ? 'selected' : ''}>${escHtml(c.name)} (${escHtml(c.phone)})</option>`).join('')}
          </select>
        </div>
        <div class="abms-field"><label>${escHtml(t(lang, 'Walk-In Name', 'نام'))}</label><input class="abms-input" id="sc-wname" value="${escHtml(st.walkInName)}" /></div>
        <div class="abms-field"><label>${escHtml(t(lang, 'Phone', 'فون'))}</label><input class="abms-input" id="sc-wphone" value="${escHtml(st.walkInPhone)}" /></div>
        <div class="abms-field"><label>${escHtml(t(lang, 'Payment Method', 'ادائیگی کا طریقہ'))}</label>
          <select class="abms-select" id="sc-paym">
            ${PAYMENT_METHODS.map((m) => `<option value="${m.code}" ${st.paymentMethod === m.code ? 'selected' : ''}>${escHtml(t(lang, m.en, m.ur))}</option>`).join('')}
          </select>
        </div>
        <div class="abms-field"><label>${escHtml(t(lang, 'Paid PKR', 'وصول رقم'))}</label><input class="abms-input mono" type="number" step="any" id="sc-paid" value="${escHtml(st.paidAmount)}" /></div>
        <div class="abms-field"><label>${escHtml(t(lang, 'Dispatched', 'ڈسپیچ'))}</label>
          <select class="abms-select" id="sc-disp">
            <option value="1" ${st.dispatched ? 'selected' : ''}>Yes</option>
            <option value="0" ${!st.dispatched ? 'selected' : ''}>No</option>
          </select>
        </div>
        <div class="abms-field"><label>${escHtml(t(lang, 'Remarks', 'ریمارکس'))}</label><input class="abms-input" id="sc-rem" value="${escHtml(st.remarks)}" /></div>
      </div>
      <div class="abms-toolbar" style="justify-content:flex-end;">
        <button class="abms-btn abms-btn-gold" id="sc-checkout">${escHtml(t(lang, 'Confirm Sale & Send Invoice', 'فروخت محفوظ کریں اور انوائس بھیجیں'))}</button>
      </div>
    ` : ''}
  `;

  root.querySelectorAll('.sale-f').forEach((el) => el.addEventListener('input', (e) => { f[el.dataset.k] = e.target.value; }));
  root.querySelector('#sale-search')?.addEventListener('click', () => { st.applied = true; renderSaleView(root, store, nav, stateBag); });
  root.querySelector('#sale-clear')?.addEventListener('click', () => {
    Object.keys(f).forEach((k) => { f[k] = ''; });
    st.applied = false;
    renderSaleView(root, store, nav, stateBag);
  });

  // Click item -> In Hand read-only, Qty manual, Price +10%/15%/20%/Custom/Manual
  root.querySelectorAll('.sale-pick').forEach((row) => {
    row.addEventListener('click', () => {
      const item = store.data.inventory.find((x) => x.id === row.dataset.id);
      if (!item) return;
      const base = Number(item.costPkr || item.pricePkr || 0);
      let priceMode = '+10%';
      const calcPrice = (mode, customPct, manual) => {
        if (mode === '+10%') return base * 1.1;
        if (mode === '+15%') return base * 1.15;
        if (mode === '+20%') return base * 1.2;
        if (mode === 'CUSTOM') return base * (1 + (Number(customPct || 0) / 100));
        return Number(manual || 0);
      };

      const body = `
        <div class="abms-field">
          <label>${escHtml(t(lang, 'In Hand (Locked Read-Only)', 'دستیاب اسٹاک (لاک)'))}</label>
          <input class="abms-input mono" value="${escHtml(item.inHandQty)} ${escHtml(item.unit)} (Cost PKR ${formatMoney(base)})" readonly />
        </div>
        <div class="abms-field">
          <label>${escHtml(t(lang, 'Sale Qty', 'فروخت مقدار'))}</label>
          <input class="abms-input mono" type="number" step="any" id="sp-qty" value="1" />
        </div>
        <div class="abms-toolbar" style="padding:6px 0;background:transparent;">
          ${['+10%', '+15%', '+20%', 'CUSTOM', 'MANUAL'].map((m) => `<button type="button" class="abms-btn abms-btn-sm sp-mode" data-m="${m}">${m === 'CUSTOM' ? 'Custom %' : m === 'MANUAL' ? 'Manual' : `Cost ${m}`}</button>`).join('')}
        </div>
        <div class="abms-field" id="sp-custom-wrap" hidden><label>Custom %</label><input class="abms-input mono" type="number" id="sp-custom" value="25" /></div>
        <div class="abms-field"><label>${escHtml(t(lang, 'Unit Price PKR', 'فی یونٹ قیمت'))}</label><input class="abms-input mono" type="number" step="any" id="sp-price" value="${(base * 1.1).toFixed(2)}" readonly /></div>
      `;
      const modal = openModal(`${item.skuId} • ${item.skuName}`, body, `<button class="abms-btn" id="sp-x">${escHtml(t(lang, 'Close', 'بند کریں'))}</button><button class="abms-btn abms-btn-gold" id="sp-add">${escHtml(t(lang, 'Add to Cart', 'کارٹ میں شامل کریں'))}</button>`);
      const priceInp = modal.querySelector('#sp-price');
      const customWrap = modal.querySelector('#sp-custom-wrap');
      const customInp = modal.querySelector('#sp-custom');
      const refreshPrice = () => {
        if (priceMode === 'MANUAL') {
          priceInp.readOnly = false;
        } else {
          priceInp.readOnly = true;
          priceInp.value = calcPrice(priceMode, customInp.value, priceInp.value).toFixed(2);
        }
        customWrap.hidden = priceMode !== 'CUSTOM';
      };
      modal.querySelectorAll('.sp-mode').forEach((b) => b.addEventListener('click', () => {
        priceMode = b.dataset.m;
        refreshPrice();
      }));
      customInp.addEventListener('input', refreshPrice);
      modal.querySelector('#sp-x').addEventListener('click', closeModal);
      modal.querySelector('#sp-add').addEventListener('click', () => {
        const qty = Number(modal.querySelector('#sp-qty').value || 0);
        const unitPrice = Number(priceInp.value || 0);
        if (qty <= 0 || qty > item.inHandQty) {
          showToast(t(lang, 'Invalid quantity vs In Hand stock', 'غلط مقدار'));
          return;
        }
        st.cart.push({ itemId: item.id, skuId: item.skuId, skuName: item.skuName, qty, costPkr: base, unitPrice, inHandBefore: item.inHandQty, pricingLabel: priceMode });
        closeModal();
        renderSaleView(root, store, nav, stateBag);
      });
    });
  });

  root.querySelectorAll('.cart-del').forEach((b) => b.addEventListener('click', () => {
    st.cart.splice(Number(b.dataset.idx), 1);
    renderSaleView(root, store, nav, stateBag);
  }));

  root.querySelector('#sc-inv')?.addEventListener('input', (e) => { st.invoiceNo = e.target.value; });
  root.querySelector('#sc-party')?.addEventListener('change', (e) => { st.partyId = e.target.value; });
  root.querySelector('#sc-wname')?.addEventListener('input', (e) => { st.walkInName = e.target.value; });
  root.querySelector('#sc-wphone')?.addEventListener('input', (e) => { st.walkInPhone = e.target.value; });
  root.querySelector('#sc-paym')?.addEventListener('change', (e) => { st.paymentMethod = e.target.value; });
  root.querySelector('#sc-paid')?.addEventListener('input', (e) => { st.paidAmount = e.target.value; });
  root.querySelector('#sc-disp')?.addEventListener('change', (e) => { st.dispatched = e.target.value === '1'; });
  root.querySelector('#sc-rem')?.addEventListener('input', (e) => { st.remarks = e.target.value; });

  const doCheckout = (overrideReason = '') => {
    const party = customers.find((c) => c.id === st.partyId) || null;
    const res = store.checkoutSale({
      invoiceNo: st.invoiceNo,
      party,
      walkInName: st.walkInName,
      walkInPhone: st.walkInPhone,
      cart: st.cart,
      paymentMethod: st.paymentMethod,
      paidAmount: Number(st.paidAmount || cartTotal),
      dispatched: st.dispatched,
      remarks: st.remarks,
      overrideReason
    });
    if (res.status === 'DUPLICATE') {
      showOwnerOverrideModal(lang, res, (reason) => doCheckout(reason));
    } else if (res.status === 'OK') {
      const savedTx = res.tx;
      const items = JSON.parse(savedTx.itemsJson || '[]');
      st.cart = [];
      st.invoiceNo = `INV-${String(Date.now()).slice(-6)}`;
      showToast(res.message);
      showSendDocumentModal(lang, {
        title: `Invoice #${savedTx.invoiceNo}`,
        recipientName: savedTx.partyName,
        recipientPhone: savedTx.partyPhone,
        recipientEmail: party?.email || '',
        summaryText: `ABMS Invoice #${savedTx.invoiceNo}\nCustomer: ${savedTx.partyName}\nTotal: PKR ${formatMoney(savedTx.totalAmount)}\nPaid: PKR ${formatMoney(savedTx.paidAmount)}\nBalance: PKR ${formatMoney(savedTx.balanceAmount)}`,
        isOnline: store.isOnline,
        onPdf: () => printInvoicePdf(profile, savedTx, items),
        onChat: () => store.sendChatMessage({
          roomId: 'GROUP_MAIN',
          roomTitle: 'ABMS Group Chat',
          groupChat: true,
          msgType: 'INVOICE',
          text: `Invoice #${savedTx.invoiceNo} • ${savedTx.partyName} • PKR ${formatMoney(savedTx.totalAmount)}`,
          attachmentName: `Invoice_${savedTx.invoiceNo}.pdf`,
          refId: savedTx.invoiceNo
        })
      });
    } else {
      showToast(res.message);
    }
  };
  root.querySelector('#sc-checkout')?.addEventListener('click', () => doCheckout(''));

  // Requirement 15: Return / Wapsi
  root.querySelector('#sale-return')?.addEventListener('click', () => {
    const salesList = store.visibleTransactions().filter((x) => x.txType === 'SALE');
    if (!salesList.length) {
      showToast(t(lang, 'No past sales found for return', 'واپسی کے لیے کوئی فروخت موجود نہیں'));
      return;
    }
    const body = `
      <div class="abms-field">
        <label>${escHtml(t(lang, 'Select Sale Invoice', 'انوائس منتخب کریں'))}</label>
        <select class="abms-select" id="ret-sale">
          ${salesList.map((s) => `<option value="${escHtml(s.id)}">#${escHtml(s.invoiceNo)} • ${escHtml(s.partyName)} (PKR ${formatMoney(s.totalAmount)})</option>`).join('')}
        </select>
      </div>
      <div class="abms-field"><label>${escHtml(t(lang, 'Item', 'آئٹم'))}</label><select class="abms-select" id="ret-item"></select></div>
      <div class="abms-field"><label>${escHtml(t(lang, 'Return Qty', 'واپسی مقدار'))}</label><input class="abms-input mono" type="number" step="any" id="ret-qty" value="1" /></div>
      <div class="abms-field"><label>${escHtml(t(lang, 'Refund Method', 'واپسی کا طریقہ'))}</label>
        <select class="abms-select" id="ret-paym">${PAYMENT_METHODS.map((m) => `<option value="${m.code}">${escHtml(m.en)}</option>`).join('')}</select>
      </div>
      <div class="abms-field"><label>${escHtml(t(lang, 'Remarks', 'ریمارکس'))}</label><input class="abms-input" id="ret-rem" /></div>
    `;
    const modal = openModal(t(lang, 'Return / Wapsi', 'واپسی'), body, `<button class="abms-btn" id="ret-x">${escHtml(t(lang, 'Close', 'بند کریں'))}</button><button class="abms-btn abms-btn-gold" id="ret-go">${escHtml(t(lang, 'Process Return', 'واپسی محفوظ کریں'))}</button>`);
    const saleSel = modal.querySelector('#ret-sale');
    const itemSel = modal.querySelector('#ret-item');
    const populateItems = () => {
      const s = salesList.find((x) => x.id === saleSel.value);
      const lines = JSON.parse(s?.itemsJson || '[]');
      itemSel.innerHTML = lines.map((l) => `<option value="${escHtml(l.itemId)}" data-price="${l.unitPrice}">${escHtml(l.skuId)} • ${escHtml(l.skuName)} (Sold: ${l.qty})</option>`).join('');
    };
    populateItems();
    saleSel.addEventListener('change', populateItems);
    modal.querySelector('#ret-x').addEventListener('click', closeModal);
    modal.querySelector('#ret-go').addEventListener('click', () => {
      const orig = salesList.find((x) => x.id === saleSel.value);
      const opt = itemSel.selectedOptions[0];
      const unitPrice = Number(opt?.dataset?.price || 0);
      const r = store.processReturn(orig, itemSel.value, modal.querySelector('#ret-qty').value, unitPrice, modal.querySelector('#ret-paym').value, modal.querySelector('#ret-rem').value);
      closeModal();
      showToast(r.message);
    });
  });
}
