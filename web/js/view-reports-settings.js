import { exportCsv, printTablePdf } from './exports.js';
import { closeModal, openModal, showOwnerOverrideModal, showSendDocumentModal, showToast } from './modals.js';
import {
  APP_SCREENS, MANUAL_SECTIONS, MASTER_DATA_TYPES, OWNER_EMAIL, OWNER_ID,
  PAYMENT_METHODS, REPORT_TYPES,
  calculateShipmentDays, escHtml, formatDateTime, formatMoney, t, todayIsoPkt
} from './strings.js';

function keepCaret(root, id, renderFn) {
  const active = document.activeElement;
  const pos = active && active.id === id ? active.selectionStart : null;
  renderFn();
  const next = root.querySelector(`#${id}`);
  if (next && pos !== null) {
    next.focus();
    try { next.setSelectionRange(pos, pos); } catch {}
  }
}

/**
 * Requirement 6 & 21: 13 Reports with Date From-To, All/By Sea/By Air, Search, Role-Assign gating, CSV/PDF export.
 */
export function renderReportsView(root, store, stateBag) {
  const lang = store.data.profile.language === 'UR' ? 'UR' : 'EN';
  const profile = store.data.profile;
  const allowed = REPORT_TYPES.filter((r) => store.canAccessReport(r.code));
  if (!allowed.length) {
    root.innerHTML = `<div class="abms-row alert">${escHtml(t(lang, 'No reports permitted for your role', 'آپ کے رول کے لیے کوئی رپورٹ الاٹ نہیں ہے'))}</div>`;
    return;
  }
  if (!stateBag.rep) {
    stateBag.rep = {
      selected: allowed[0].code,
      dateFrom: '2026-01-01',
      dateTo: todayIsoPkt(),
      mode: 'All',
      search: ''
    };
  }
  const st = stateBag.rep;
  if (!allowed.some((r) => r.code === st.selected)) {
    st.selected = allowed[0].code;
  }

  const allTx = store.visibleTransactions();
  const q = (st.search || '').trim().toLowerCase();
  const filteredTx = allTx.filter((tx) => {
    const dOk = (!st.dateFrom || tx.txDate >= st.dateFrom) && (!st.dateTo || tx.txDate <= st.dateTo);
    const mOk = st.mode === 'All' || !tx.shipmentMode || tx.shipmentMode.toLowerCase() === st.mode.toLowerCase();
    const qOk = !q || tx.invoiceNo.toLowerCase().includes(q) || tx.partyName.toLowerCase().includes(q) || (tx.remarks || '').toLowerCase().includes(q);
    return dOk && mOk && qOk;
  });

  const filteredShips = store.visibleShipments().filter((s) => {
    const dOk = (!st.dateFrom || s.shipmentDate >= st.dateFrom) && (!st.dateTo || s.shipmentDate <= st.dateTo);
    const mOk = st.mode === 'All' || s.mode.toLowerCase() === st.mode.toLowerCase();
    const qOk = !q || s.supplierName.toLowerCase().includes(q) || (s.detail || '').toLowerCase().includes(q);
    return dOk && mOk && qOk;
  });

  let headers = [];
  let rows = [];
  let ledgerParties = [];

  switch (st.selected) {
    case 'R1_SALE':
      headers = ['Date', 'Invoice', 'Customer', 'Method', 'Total', 'Paid', 'Balance', 'Dispatched'];
      rows = filteredTx.filter((x) => x.txType === 'SALE' || x.txType === 'RETURN').map((x) => [
        x.txDate, `${x.invoiceNo} (${x.txType})`, x.partyName, x.paymentMethod,
        formatMoney(x.totalAmount), formatMoney(x.paidAmount), formatMoney(x.balanceAmount), x.dispatched ? 'Yes' : 'No'
      ]);
      break;
    case 'R2_PURCHASE':
      headers = ['Date', 'Ref', 'Supplier', 'Mode', 'Method', 'Total', 'Paid', 'Balance'];
      rows = filteredTx.filter((x) => x.txType === 'PURCHASE').map((x) => [
        x.txDate, x.invoiceNo, x.partyName, x.shipmentMode || '-', x.paymentMethod,
        formatMoney(x.totalAmount), formatMoney(x.paidAmount), formatMoney(x.balanceAmount)
      ]);
      break;
    case 'R3_STOCK':
      headers = ['SKU ID', 'Name', 'Batch', 'Ferigd', 'In Hand', 'Cost PKR'];
      rows = store.data.inventory.filter((i) => !q || i.skuId.toLowerCase().includes(q) || i.skuName.toLowerCase().includes(q))
        .map((i) => [i.skuId, i.skuName, i.batchNo, `Ferigd ${Number(i.ferigdAmount).toFixed(2)} ${i.ferigdMode}`, `${i.inHandQty} ${i.unit}`, formatMoney(i.costPkr)]);
      break;
    case 'R4_PROFIT': {
      headers = ['Invoice', 'Date', 'Customer', 'Revenue', 'Cost', 'Net Profit'];
      const saleTxs = filteredTx.filter((x) => x.txType === 'SALE');
      rows = saleTxs.map((s) => {
        const lines = JSON.parse(s.itemsJson || '[]');
        const cost = lines.reduce((a, l) => a + l.qty * (l.costPkr || 0), 0);
        return [s.invoiceNo, s.txDate, s.partyName, formatMoney(s.totalAmount), formatMoney(cost), formatMoney(s.totalAmount - cost)];
      });
      break;
    }
    case 'R5_SHIPMENT':
      headers = ['Date', 'Mode', 'Box', 'Weight', 'Days', 'Supplier', 'Amount', 'Paid', 'Status'];
      rows = filteredShips.map((s) => [s.shipmentDate, s.mode, s.boxes, s.weightKg, calculateShipmentDays(s.shipmentDate), s.supplierName, formatMoney(s.amount), formatMoney(s.paidAmount), s.status]);
      break;
    case 'R6_PAYMENT_DUE':
      headers = ['Invoice', 'Date', 'Party', 'Total', 'Paid', 'Due Balance'];
      rows = filteredTx.filter((x) => Number(x.balanceAmount) > 0.01).map((x) => [x.invoiceNo, x.txDate, x.partyName, formatMoney(x.totalAmount), formatMoney(x.paidAmount), formatMoney(x.balanceAmount)]);
      break;
    case 'R7_VENDOR_LEDGER': {
      ledgerParties = store.data.parties.filter((p) => p.partyType === 'VENDOR');
      headers = ['Vendor', 'Phone', 'Opening', 'Purchases/Shipments', 'Paid', 'Net Balance'];
      rows = ledgerParties.map((v) => {
        const pur = allTx.filter((x) => x.txType === 'PURCHASE' && (x.partyId === v.id || x.partyName.toLowerCase() === v.name.toLowerCase()));
        const shp = store.visibleShipments().filter((s) => s.supplierName.toLowerCase() === v.name.toLowerCase());
        const tot = Number(v.openingBalance) + pur.reduce((a, b) => a + b.totalAmount, 0) + shp.reduce((a, b) => a + b.amount, 0);
        const paid = pur.reduce((a, b) => a + b.paidAmount, 0) + shp.reduce((a, b) => a + b.paidAmount, 0);
        return [v.name, v.phone, formatMoney(v.openingBalance), formatMoney(tot - v.openingBalance), formatMoney(paid), formatMoney(tot - paid)];
      });
      break;
    }
    case 'R8_CUSTOMER_LEDGER': {
      ledgerParties = store.data.parties.filter((p) => p.partyType === 'CUSTOMER');
      headers = ['Customer', 'Phone', 'Opening', 'Sales', 'Paid/Returns', 'Net Balance'];
      rows = ledgerParties.map((c) => {
        const sales = allTx.filter((x) => x.txType === 'SALE' && (x.partyId === c.id || x.partyName.toLowerCase() === c.name.toLowerCase()));
        const rets = allTx.filter((x) => x.txType === 'RETURN' && (x.partyId === c.id || x.partyName.toLowerCase() === c.name.toLowerCase()));
        const tot = Number(c.openingBalance) + sales.reduce((a, b) => a + b.totalAmount, 0);
        const paid = sales.reduce((a, b) => a + b.paidAmount, 0) + rets.reduce((a, b) => a + b.totalAmount, 0);
        return [c.name, c.phone, formatMoney(c.openingBalance), formatMoney(tot - c.openingBalance), formatMoney(paid), formatMoney(tot - paid)];
      });
      break;
    }
    case 'R9_ITEM_POSTMORTEM':
      headers = ['SKU ID', 'SKU Name', 'Opening', 'Sold', 'Returned', 'In Hand', 'Profit PKR'];
      rows = store.data.inventory.filter((i) => !q || i.skuId.toLowerCase().includes(q) || i.skuName.toLowerCase().includes(q)).map((i) => {
        const saleLines = allTx.filter((x) => x.txType === 'SALE').flatMap((x) => JSON.parse(x.itemsJson || '[]')).filter((l) => l.itemId === i.id);
        const retLines = allTx.filter((x) => x.txType === 'RETURN').flatMap((x) => JSON.parse(x.itemsJson || '[]')).filter((l) => l.itemId === i.id);
        const soldQty = saleLines.reduce((a, l) => a + l.qty, 0);
        const retQty = retLines.reduce((a, l) => a + l.qty, 0);
        const profit = saleLines.reduce((a, l) => a + (l.unitPrice - (l.costPkr || i.costPkr)) * l.qty, 0);
        return [i.skuId, i.skuName, i.openingQty, soldQty, retQty, i.inHandQty, formatMoney(profit)];
      });
      break;
    case 'R10_DISPATCH':
      headers = ['Invoice', 'Date', 'Customer', 'Total', 'Status', 'Action'];
      rows = filteredTx.filter((x) => x.txType === 'SALE').map((x) => [
        x.invoiceNo, x.txDate, x.partyName, formatMoney(x.totalAmount), x.dispatched ? 'Dispatched' : 'Not Dispatched', x.id
      ]);
      break;
    case 'R11_EXPENSE':
      headers = ['Date', 'Ref', 'Title', 'Method', 'Amount', 'Remarks'];
      rows = filteredTx.filter((x) => x.txType === 'EXPENSE').map((x) => [x.txDate, x.invoiceNo, x.partyName, x.paymentMethod, formatMoney(x.totalAmount), x.remarks]);
      break;
    case 'R12_CARRY':
      headers = ['Date', 'Ref', 'Person/Account', 'Method', 'Amount', 'Remarks'];
      rows = filteredTx.filter((x) => x.txType === 'CARRY').map((x) => [x.txDate, x.invoiceNo, x.partyName, x.paymentMethod, formatMoney(x.totalAmount), x.remarks]);
      break;
    case 'R13_BANK':
      headers = ['Date', 'Type', 'Ref', 'Party', 'Channel', 'Total', 'Paid'];
      rows = filteredTx.filter((x) => x.paymentMethod !== 'CASH').map((x) => [x.txDate, x.txType, x.invoiceNo, x.partyName, x.paymentMethod, formatMoney(x.totalAmount), formatMoney(x.paidAmount)]);
      break;
  }

  root.innerHTML = `
    <div class="abms-toolbar">
      ${allowed.map((r) => `
        <button class="abms-btn abms-btn-sm ${st.selected === r.code ? 'abms-btn-gold' : ''} rep-tab" data-c="${r.code}">${escHtml(t(lang, r.en, r.ur))}</button>
      `).join('') || '<span>No reports permitted for your role</span>'}
    </div>

    <div class="abms-field-grid">
      <div class="abms-field"><label>${escHtml(t(lang, 'From Date', 'تاریخ سے'))}</label><input class="abms-input" id="rep-from" value="${escHtml(st.dateFrom)}" /></div>
      <div class="abms-field"><label>${escHtml(t(lang, 'To Date', 'تاریخ تک'))}</label><input class="abms-input" id="rep-to" value="${escHtml(st.dateTo)}" /></div>
      <div class="abms-field"><label>${escHtml(t(lang, 'Search', 'تلاش'))}</label><input class="abms-input" id="rep-q" value="${escHtml(st.search)}" /></div>
      <div class="abms-field"><label>${escHtml(t(lang, 'Mode', 'موڈ'))}</label>
        <select class="abms-select" id="rep-mode">
          ${['All', 'By Sea', 'By Air'].map((m) => `<option ${st.mode === m ? 'selected' : ''}>${m}</option>`).join('')}
        </select>
      </div>
    </div>

    <div class="abms-toolbar">
      ${st.selected === 'R11_EXPENSE' ? `<button class="abms-btn abms-btn-sm abms-btn-gold" id="rep-add-exp">+ Add Expense</button>` : ''}
      ${st.selected === 'R12_CARRY' ? `<button class="abms-btn abms-btn-sm abms-btn-gold" id="rep-add-carry">+ Add Carry</button>` : ''}
      <span style="margin-inline-start:auto;display:flex;gap:8px;">
        <button class="abms-btn abms-btn-sm" id="rep-csv">Excel CSV</button>
        <button class="abms-btn abms-btn-sm abms-btn-gold" id="rep-pdf">PDF</button>
      </span>
    </div>

    <div class="abms-table-wrap">
      <table class="abms-table">
        <thead><tr>${headers.map((h) => `<th>${escHtml(h)}</th>`).join('')}</tr></thead>
        <tbody>
          ${rows.map((r, rIdx) => `
            <tr>
              ${r.map((cell, cIdx) => {
                if (st.selected === 'R10_DISPATCH' && cIdx === 5) {
                  return `<td><button class="abms-btn abms-btn-sm disp-toggle" data-id="${escHtml(cell)}">Toggle Dispatch</button></td>`;
                }
                return `<td class="mono">${escHtml(cell)}</td>`;
              }).join('')}
            </tr>
          `).join('')}
        </tbody>
      </table>
    </div>

    ${ledgerParties.length ? `
      <div class="abms-section-strip">${escHtml(t(lang, 'SEND LEDGER', 'لیجر بھیجیں'))}</div>
      ${ledgerParties.map((p) => `
        <div class="abms-row clickable rep-send-ledger" data-id="${escHtml(p.id)}">
          <span class="abms-row-label">${escHtml(p.name)} (${escHtml(p.phone || '-')})</span>
          <span class="abms-row-val" style="color:var(--gold);">${escHtml(t(lang, 'Send Ledger', 'لیجر بھیجیں'))}</span>
        </div>
      `).join('')}
    ` : ''}
  `;

  root.querySelectorAll('.rep-tab').forEach((b) => b.addEventListener('click', () => {
    st.selected = b.dataset.c;
    renderReportsView(root, store, stateBag);
  }));
  root.querySelector('#rep-from')?.addEventListener('input', (e) => { st.dateFrom = e.target.value; keepCaret(root, 'rep-from', () => renderReportsView(root, store, stateBag)); });
  root.querySelector('#rep-to')?.addEventListener('input', (e) => { st.dateTo = e.target.value; keepCaret(root, 'rep-to', () => renderReportsView(root, store, stateBag)); });
  root.querySelector('#rep-q')?.addEventListener('input', (e) => { st.search = e.target.value; keepCaret(root, 'rep-q', () => renderReportsView(root, store, stateBag)); });
  root.querySelector('#rep-mode')?.addEventListener('change', (e) => { st.mode = e.target.value; renderReportsView(root, store, stateBag); });

  const repTitle = REPORT_TYPES.find((r) => r.code === st.selected)?.en || 'Report';
  root.querySelector('#rep-csv')?.addEventListener('click', () => exportCsv(`ABMS_${st.selected}.csv`, headers, rows));
  root.querySelector('#rep-pdf')?.addEventListener('click', () => printTablePdf(profile, repTitle, headers, rows));

  root.querySelectorAll('.disp-toggle').forEach((b) => b.addEventListener('click', () => {
    const tx = store.data.transactions.find((t) => t.id === b.dataset.id);
    if (tx) store.toggleDispatch(tx);
  }));

  const addTxModal = (typeCode, title) => {
    const body = `
      <div class="abms-field"><label>Title / Person</label><input class="abms-input" id="et-name" /></div>
      <div class="abms-field"><label>Amount PKR</label><input class="abms-input mono" type="number" id="et-amt" /></div>
      <div class="abms-field"><label>Method</label><select class="abms-select" id="et-m">${PAYMENT_METHODS.map((m) => `<option value="${m.code}">${m.en}</option>`).join('')}</select></div>
      <div class="abms-field"><label>Remarks</label><input class="abms-input" id="et-rem" /></div>
    `;
    const modal = openModal(title, body, `<button class="abms-btn" id="et-x">Close</button><button class="abms-btn abms-btn-gold" id="et-go">Save</button>`);
    modal.querySelector('#et-x').addEventListener('click', closeModal);
    modal.querySelector('#et-go').addEventListener('click', () => {
      const r = store.addStandaloneTx(typeCode, modal.querySelector('#et-name').value, modal.querySelector('#et-m').value, modal.querySelector('#et-amt').value, modal.querySelector('#et-rem').value);
      if (r.status === 'OK') { closeModal(); showToast(r.message); } else showToast(r.message);
    });
  };
  root.querySelector('#rep-add-exp')?.addEventListener('click', () => addTxModal('EXPENSE', 'Add Extra Expense'));
  root.querySelector('#rep-add-carry')?.addEventListener('click', () => addTxModal('CARRY', 'Add Carry Entry'));

  root.querySelectorAll('.rep-send-ledger').forEach((el) => el.addEventListener('click', () => {
    const p = store.data.parties.find((x) => x.id === el.dataset.id);
    if (!p) return;
    const partyTxs = allTx.filter((x) => x.partyId === p.id || x.partyName.toLowerCase() === p.name.toLowerCase());
    const lRows = partyTxs.map((x) => [x.txDate, x.txType, x.invoiceNo, formatMoney(x.totalAmount), formatMoney(x.paidAmount), formatMoney(x.balanceAmount)]);
    const bal = partyTxs.reduce((a, b) => a + Number(b.balanceAmount || 0), Number(p.openingBalance || 0));
    showSendDocumentModal(lang, {
      title: `Ledger: ${p.name}`,
      recipientName: p.name,
      recipientPhone: p.phone,
      recipientEmail: p.email,
      summaryText: `${p.name} Ledger Balance: PKR ${formatMoney(bal)}`,
      isOnline: store.isOnline,
      onPdf: () => printTablePdf(profile, `${p.name} Ledger`, ['Date', 'Type', 'Ref', 'Total', 'Paid', 'Balance'], lRows, [`Closing Balance: PKR ${formatMoney(bal)}`]),
      onChat: () => store.sendChatMessage({ roomId: 'GROUP_MAIN', roomTitle: 'ABMS Group Chat', groupChat: true, msgType: 'PDF', text: `Ledger for ${p.name} • PKR ${formatMoney(bal)}`, attachmentName: `Ledger_${p.name}.pdf` })
    });
  }));
}

/**
 * Requirement 7 A-F, 9, 12, 16, 17, 22, 23: Settings
 */
export function renderSettingsView(root, store, stateBag) {
  const lang = store.data.profile.language === 'UR' ? 'UR' : 'EN';
  const profile = store.data.profile;
  const isOwner = store.isOwner();
  if (!stateBag.setTab) stateBag.setTab = 'B';
  if (!stateBag.masterType) stateBag.masterType = 'CATEGORY';

  let contentHtml = '';
  if (stateBag.setTab === 'A') {
    contentHtml = `
      <div class="abms-row"><span>${escHtml(t(lang, 'App Name (Locked)', 'ایپ کا نام (لاک)'))}</span><span class="abms-row-val">ABMS</span></div>
      <div class="abms-row"><span>${escHtml(t(lang, 'App Logo (Locked)', 'ایپ لوگو (لاک)'))}</span><img src="./assets/abms-logo.jpg" class="abms-logo-circle" style="width:40px;height:40px;" /></div>
      <div class="abms-row"><span>${escHtml(t(lang, 'Theme Standard', 'تھیم'))}</span><span class="abms-row-val">Navy #0A1428 + Gold #D4AF37</span></div>
      <div class="abms-row"><span>${escHtml(t(lang, 'Cloud Sync Engine', 'کلاؤڈ سنک'))}</span><span class="abms-row-val">Firestore + LocalStorage Auto-Sync</span></div>
    `;
  } else if (stateBag.setTab === 'B') {
    contentHtml = `
      <div class="abms-field-grid">
        <div class="abms-field"><label>Company Name</label><input class="abms-input" id="set-cname" value="${escHtml(profile.companyName)}" /></div>
        <div class="abms-field"><label>Address</label><input class="abms-input" id="set-addr" value="${escHtml(profile.address)}" /></div>
        <div class="abms-field"><label>Phone Numbers</label><input class="abms-input" id="set-ph" value="${escHtml(profile.phones)}" /></div>
        <div class="abms-field"><label>Email</label><input class="abms-input" id="set-em" value="${escHtml(profile.email)}" /></div>
        <div class="abms-field"><label>Low Stock Alert (&lt;)</label><input class="abms-input mono" type="number" id="set-low" value="${profile.lowStockLimit}" /></div>
        <div class="abms-field"><label>Default RMB → PKR</label><input class="abms-input mono" type="number" step="any" id="set-rmb" value="${profile.defaultRmbRate}" /></div>
      </div>
      <div class="abms-toolbar">
        <input type="file" id="set-logo-file" accept="image/*" hidden />
        <button class="abms-btn abms-btn-sm" id="set-logo-btn">${escHtml(t(lang, 'Upload Company Logo (Invoices/Reports)', 'کمپنی لوگو اپلوڈ کریں'))}</button>
        <button class="abms-btn abms-btn-sm abms-btn-gold" id="set-save-prof">${escHtml(t(lang, 'Save Company Profile', 'پروفائل محفوظ کریں'))}</button>
      </div>
      <div class="abms-row clickable" id="set-theme-toggle">
        <span class="abms-row-label">${escHtml(t(lang, 'Theme Mode', 'تھیم موڈ'))}</span>
        <span class="abms-row-val" style="color:var(--gold);">${profile.darkMode ? 'Dark' : 'Light'} (Click to switch)</span>
      </div>
      <div class="abms-row">
        <span class="abms-row-label">${escHtml(t(lang, 'Font Size', 'فونٹ سائز'))}</span>
        <span style="display:flex;gap:6px;">
          ${['SMALL', 'MEDIUM', 'LARGE'].map((f) => `<button class="abms-btn abms-btn-sm ${profile.fontSize === f ? 'abms-btn-gold' : ''} set-font" data-f="${f}">${f}</button>`).join('')}
        </span>
      </div>
    `;
  } else if (stateBag.setTab === 'C') {
    contentHtml = !isOwner ? `<div class="abms-row alert">Only Owner can configure Role Assign (Paid Version).</div>` : `
      <div class="abms-toolbar"><button class="abms-btn abms-btn-sm abms-btn-gold" id="set-add-emp">+ Add Employee</button></div>
      ${store.data.employees.map((e) => `
        <div class="abms-row clickable set-edit-emp" data-id="${escHtml(e.id)}">
          <span class="abms-row-label">${escHtml(e.name)} (<span class="mono">${escHtml(e.code)}</span>) • ${escHtml(e.role)}</span>
          <span class="abms-row-val" style="color:var(--gold);">Edit: ${e.canEdit ? 'Y' : 'N'} | Del: ${e.canDelete ? 'Y' : 'N'} | Chat: ${e.canChat ? 'Y' : 'N'}</span>
        </div>
      `).join('')}
    `;
  } else if (stateBag.setTab === 'D') {
    const opts = store.data.masterData.filter((m) => m.masterType === stateBag.masterType);
    contentHtml = `
      <div class="abms-toolbar">
        ${MASTER_DATA_TYPES.map((m) => `<button class="abms-btn abms-btn-sm ${stateBag.masterType === m.code ? 'abms-btn-primary' : ''} set-mtype" data-t="${m.code}">${escHtml(t(lang, m.en, m.ur))}</button>`).join('')}
      </div>
      <div class="abms-toolbar">
        <input class="abms-input" style="flex:1;" id="set-m-new" placeholder="Add new value (auto appears across Purchase/Sale/Shipments)" />
        <button class="abms-btn abms-btn-gold" id="set-m-add">Add</button>
      </div>
      ${opts.map((o) => `
        <div class="abms-row">
          <span class="abms-row-label">${escHtml(o.name)}</span>
          <button class="abms-btn abms-btn-sm abms-btn-danger set-m-del" data-id="${escHtml(o.id)}">Delete</button>
        </div>
      `).join('')}
    `;
  } else if (stateBag.setTab === 'E') {
    contentHtml = `
      <div class="abms-row"><span>Daily Cloud Backup Schedule</span><span class="abms-row-val">3:00 AM PKT • 30 Days</span></div>
      <div class="abms-row"><span>Last Backup Time</span><span class="abms-row-val mono">${formatDateTime(profile.lastBackupAtMillis)}</span></div>
      <div class="abms-toolbar"><button class="abms-btn abms-btn-gold" id="set-bkp-now">Backup Now</button></div>
      ${store.data.backups.map((b) => `
        <div class="abms-row">
          <span class="abms-row-label">${escHtml(b.backupDateKey)} • ${formatDateTime(b.createdAtMillis)} (${b.itemCount} SKUs, ${b.txCount} txs)</span>
          <button class="abms-btn abms-btn-sm set-bkp-res" data-id="${escHtml(b.id)}">Restore</button>
        </div>
      `).join('')}
    `;
  } else if (stateBag.setTab === 'F') {
    contentHtml = !isOwner ? `<div class="abms-row alert">History / Audit Log is Owner Only.</div>` : `
      ${store.data.auditLogs.slice(0, 100).map((a) => `
        <div class="abms-row">
          <span class="abms-row-label">[${escHtml(a.actionType)}] ${escHtml(a.summary)} ${a.overrideReason ? `(Override: ${escHtml(a.overrideReason)})` : ''}</span>
          <span class="abms-row-val mono">${escHtml(a.actorCode)} • ${formatDateTime(a.createdAtMillis)}</span>
        </div>
      `).join('')}
    `;
  }

  root.innerHTML = `
    <div class="abms-toolbar">
      ${[
        ['A', 'A) App Info'], ['B', 'B) Company'], ['C', 'C) Role Assign'],
        ['D', 'D) Master Data'], ['E', 'E) Backup'], ['F', 'F) Audit Log']
      ].map(([k, lbl]) => `<button class="abms-btn abms-btn-sm ${stateBag.setTab === k ? 'abms-btn-gold' : ''} set-tab" data-k="${k}">${lbl}</button>`).join('')}
    </div>
    ${contentHtml}
  `;

  root.querySelectorAll('.set-tab').forEach((b) => b.addEventListener('click', () => { stateBag.setTab = b.dataset.k; renderSettingsView(root, store, stateBag); }));
  root.querySelector('#set-save-prof')?.addEventListener('click', () => {
    store.updateProfile({
      companyName: root.querySelector('#set-cname').value.trim() || 'ABMS',
      address: root.querySelector('#set-addr').value.trim(),
      phones: root.querySelector('#set-ph').value.trim(),
      email: root.querySelector('#set-em').value.trim(),
      lowStockLimit: Number(root.querySelector('#set-low').value || 100),
      defaultRmbRate: Number(root.querySelector('#set-rmb').value || 39.5)
    });
    showToast('Company Profile Saved');
  });
  root.querySelector('#set-logo-btn')?.addEventListener('click', () => root.querySelector('#set-logo-file')?.click());
  root.querySelector('#set-logo-file')?.addEventListener('change', (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      store.updateProfile({ logoUri: String(reader.result).slice(0, 950) });
      showToast('Company Logo Updated');
    };
    reader.readAsDataURL(file);
  });
  root.querySelector('#set-theme-toggle')?.addEventListener('click', () => store.toggleTheme());
  root.querySelectorAll('.set-font').forEach((b) => b.addEventListener('click', () => store.updateProfile({ fontSize: b.dataset.f })));

  // Role Assign modal
  const openEmpEditor = (empObj) => {
    const cur = empObj || { id: '', code: '', name: '', pinHash: '1234', role: 'STAFF', canEdit: true, canDelete: false, canChat: true, fingerprintEnabled: false, allowedScreensCsv: 'DASHBOARD,SALE', allowedReportsCsv: 'R1_SALE' };
    const isLockedOwner = cur.id === OWNER_ID;
    const scrSet = new Set(isLockedOwner ? APP_SCREENS.map((s) => s.code) : cur.allowedScreensCsv.split(',').map((s) => s.trim()).filter(Boolean));
    const repSet = new Set(isLockedOwner ? REPORT_TYPES.map((r) => r.code) : cur.allowedReportsCsv.split(',').map((s) => s.trim()).filter(Boolean));
    const body = isLockedOwner ? `
      <p style="color:var(--gold);font-weight:700;">Owner / Super User (${escHtml(OWNER_EMAIL)})</p>
      <p style="font-size:13px;">Full Edit, Delete, Chat, all Screens, all 13 Reports & Settings are permanently unlocked for Owner.</p>
    ` : `
      <div class="abms-field-grid" style="padding:0;border:none;">
        <div class="abms-field"><label>Email / Employee Code</label><input class="abms-input mono" id="em-code" value="${escHtml(cur.code)}" /></div>
        <div class="abms-field"><label>Name</label><input class="abms-input" id="em-name" value="${escHtml(cur.name)}" /></div>
        <div class="abms-field"><label>${cur.id ? 'New Password / PIN (optional)' : 'Password / PIN'}</label><input class="abms-input mono" id="em-pin" value="${cur.id ? '' : '1234'}" /></div>
        <div class="abms-field"><label>Role</label><input class="abms-input" value="STAFF" readonly /></div>
      </div>
      <div style="display:flex;gap:12px;">
        <label><input type="checkbox" id="em-edit" ${cur.canEdit ? 'checked' : ''} /> Edit</label>
        <label><input type="checkbox" id="em-del" ${cur.canDelete ? 'checked' : ''} /> Delete</label>
        <label><input type="checkbox" id="em-chat" ${cur.canChat ? 'checked' : ''} /> Chat</label>
      </div>
      <div class="abms-section-strip">Allowed Screens</div>
      <div style="display:flex;flex-wrap:wrap;gap:8px;">
        ${APP_SCREENS.map((s) => `<label style="font-size:12px;"><input type="checkbox" class="em-scr" value="${s.code}" ${scrSet.has(s.code) ? 'checked' : ''} /> ${s.en}</label>`).join('')}
      </div>
      <div class="abms-section-strip">Allowed Reports</div>
      <div style="display:flex;flex-wrap:wrap;gap:8px;">
        ${REPORT_TYPES.map((r) => `<label style="font-size:12px;"><input type="checkbox" class="em-rep" value="${r.code}" ${repSet.has(r.code) ? 'checked' : ''} /> ${r.en}</label>`).join('')}
      </div>
    `;
    const modal = openModal(
      'Role Assign',
      body,
      isLockedOwner
        ? `<button class="abms-btn abms-btn-gold" id="em-x">OK</button>`
        : `<button class="abms-btn" id="em-x">Close</button><button class="abms-btn abms-btn-gold" id="em-save">Save</button>`
    );
    modal.querySelector('#em-x').addEventListener('click', closeModal);
    modal.querySelector('#em-save')?.addEventListener('click', () => {
      const scrs = Array.from(modal.querySelectorAll('.em-scr:checked')).map((c) => c.value).join(',');
      const reps = Array.from(modal.querySelectorAll('.em-rep:checked')).map((c) => c.value).join(',');
      const res = store.saveEmployee({
        ...cur,
        code: modal.querySelector('#em-code').value.trim(),
        name: modal.querySelector('#em-name').value.trim(),
        pinHash: modal.querySelector('#em-pin').value.trim(),
        role: 'STAFF',
        canEdit: modal.querySelector('#em-edit').checked,
        canDelete: modal.querySelector('#em-del').checked,
        canChat: modal.querySelector('#em-chat').checked,
        allowedScreensCsv: scrs,
        allowedReportsCsv: reps
      });
      if (res.status === 'OK') { closeModal(); showToast(res.message); } else showToast(res.message);
    });
  };
  root.querySelector('#set-add-emp')?.addEventListener('click', () => openEmpEditor(null));
  root.querySelectorAll('.set-edit-emp').forEach((el) => el.addEventListener('click', () => openEmpEditor(store.data.employees.find((x) => x.id === el.dataset.id))));

  // Master Data
  root.querySelectorAll('.set-mtype').forEach((b) => b.addEventListener('click', () => { stateBag.masterType = b.dataset.t; renderSettingsView(root, store, stateBag); }));
  const addMaster = (overrideReason = '') => {
    const val = root.querySelector('#set-m-new')?.value || '';
    const r = store.addMasterData(stateBag.masterType, val, overrideReason);
    if (r.status === 'DUPLICATE') showOwnerOverrideModal(lang, r, (reason) => addMaster(reason));
    else showToast(r.message);
  };
  root.querySelector('#set-m-add')?.addEventListener('click', () => addMaster(''));
  root.querySelectorAll('.set-m-del').forEach((b) => b.addEventListener('click', () => showToast(store.deleteMasterData(b.dataset.id).message)));

  // Backup
  root.querySelector('#set-bkp-now')?.addEventListener('click', () => {
    const s = store.performBackup();
    showToast(`Backup created (${s.backupDateKey})`);
  });
  root.querySelectorAll('.set-bkp-res').forEach((b) => b.addEventListener('click', () => {
    const snap = store.data.backups.find((x) => x.id === b.dataset.id);
    if (snap) showToast(store.restoreBackup(snap).message);
  }));
}

/**
 * Requirement 14: Directory + Requirement 20: Daily Closing + Requirement 24: User Manual
 */
export function renderDirectoryView(root, store, stateBag) {
  const lang = store.data.profile.language === 'UR' ? 'UR' : 'EN';
  const profile = store.data.profile;
  if (!stateBag.dirType) stateBag.dirType = 'CUSTOMER';
  if (!stateBag.dirSearch) stateBag.dirSearch = '';
  const q = stateBag.dirSearch.trim().toLowerCase();
  const list = store.data.parties.filter((p) => p.partyType === stateBag.dirType && (!q || p.name.toLowerCase().includes(q) || p.phone.includes(q)));

  root.innerHTML = `
    <div class="abms-toolbar">
      <button class="abms-btn abms-btn-sm ${stateBag.dirType === 'CUSTOMER' ? 'abms-btn-primary' : ''} dir-t" data-t="CUSTOMER">${escHtml(t(lang, 'Customers', 'کسٹمرز'))}</button>
      <button class="abms-btn abms-btn-sm ${stateBag.dirType === 'VENDOR' ? 'abms-btn-primary' : ''} dir-t" data-t="VENDOR">${escHtml(t(lang, 'Vendors', 'سپلائرز'))}</button>
      <input class="abms-input" style="flex:1;min-width:160px;" id="dir-q" value="${escHtml(stateBag.dirSearch)}" placeholder="Search Name / Phone" />
      <button class="abms-btn abms-btn-sm abms-btn-gold" id="dir-add">+ Add</button>
    </div>
    ${list.map((p) => `
      <div class="abms-row clickable dir-edit" data-id="${escHtml(p.id)}">
        <span class="abms-row-label"><strong>${escHtml(p.name)}</strong> • ${escHtml(p.phone || '-')} • ${escHtml(p.email || '-')}</span>
        <button class="abms-btn abms-btn-sm dir-ledger" data-id="${escHtml(p.id)}">Ledger</button>
      </div>
    `).join('')}
  `;

  root.querySelectorAll('.dir-t').forEach((b) => b.addEventListener('click', () => { stateBag.dirType = b.dataset.t; renderDirectoryView(root, store, stateBag); }));
  root.querySelector('#dir-q')?.addEventListener('input', (e) => { stateBag.dirSearch = e.target.value; keepCaret(root, 'dir-q', () => renderDirectoryView(root, store, stateBag)); });

  const openPartyModal = (pObj) => {
    const cur = pObj || { id: '', partyType: stateBag.dirType, name: '', phone: '', address: '', email: '', openingBalance: 0 };
    const body = `
      <div class="abms-field-grid" style="padding:0;border:none;">
        <div class="abms-field"><label>Name</label><input class="abms-input" id="pt-name" value="${escHtml(cur.name)}" /></div>
        <div class="abms-field"><label>Phone</label><input class="abms-input" id="pt-ph" value="${escHtml(cur.phone)}" /></div>
        <div class="abms-field"><label>Address</label><input class="abms-input" id="pt-addr" value="${escHtml(cur.address)}" /></div>
        <div class="abms-field"><label>Email</label><input class="abms-input" id="pt-em" value="${escHtml(cur.email)}" /></div>
        <div class="abms-field"><label>Opening Balance</label><input class="abms-input mono" type="number" id="pt-bal" value="${cur.openingBalance}" /></div>
      </div>
    `;
    const modal = openModal(cur.id ? 'Edit Contact' : 'Add Contact', body, `<button class="abms-btn" id="pt-x">Close</button><button class="abms-btn abms-btn-gold" id="pt-save">Save</button>`);
    modal.querySelector('#pt-x').addEventListener('click', closeModal);
    modal.querySelector('#pt-save').addEventListener('click', () => {
      const r = store.saveParty({
        ...cur,
        name: modal.querySelector('#pt-name').value,
        phone: modal.querySelector('#pt-ph').value,
        address: modal.querySelector('#pt-addr').value,
        email: modal.querySelector('#pt-em').value,
        openingBalance: Number(modal.querySelector('#pt-bal').value || 0)
      });
      if (r.status === 'OK') { closeModal(); showToast(r.message); } else showToast(r.message);
    });
  };
  root.querySelector('#dir-add')?.addEventListener('click', () => openPartyModal(null));
  root.querySelectorAll('.dir-edit').forEach((r) => r.addEventListener('click', (e) => {
    if (e.target.closest('.dir-ledger')) return;
    openPartyModal(store.data.parties.find((p) => p.id === r.dataset.id));
  }));
  root.querySelectorAll('.dir-ledger').forEach((b) => b.addEventListener('click', (e) => {
    e.stopPropagation();
    const p = store.data.parties.find((x) => x.id === b.dataset.id);
    if (!p) return;
    const pTxs = store.visibleTransactions().filter((x) => x.partyId === p.id || x.partyName.toLowerCase() === p.name.toLowerCase());
    const lRows = pTxs.map((x) => [x.txDate, x.txType, x.invoiceNo, formatMoney(x.totalAmount), formatMoney(x.paidAmount), formatMoney(x.balanceAmount)]);
    const bal = pTxs.reduce((a, b) => a + Number(b.balanceAmount || 0), Number(p.openingBalance || 0));
    showSendDocumentModal(lang, {
      title: `Ledger: ${p.name}`,
      recipientName: p.name,
      recipientPhone: p.phone,
      recipientEmail: p.email,
      summaryText: `${p.name} Ledger Balance: PKR ${formatMoney(bal)}`,
      isOnline: store.isOnline,
      onPdf: () => printTablePdf(profile, `${p.name} Ledger`, ['Date', 'Type', 'Ref', 'Total', 'Paid', 'Balance'], lRows, [`Closing Balance: PKR ${formatMoney(bal)}`]),
      onChat: () => store.sendChatMessage({ roomId: 'GROUP_MAIN', roomTitle: 'ABMS Group Chat', groupChat: true, msgType: 'PDF', text: `Ledger for ${p.name} • PKR ${formatMoney(bal)}`, attachmentName: `Ledger_${p.name}.pdf` })
    });
  }));
}

export function renderDailyClosingView(root, store) {
  const lang = store.data.profile.language === 'UR' ? 'UR' : 'EN';
  const profile = store.data.profile;
  const today = todayIsoPkt();
  const txs = store.visibleTransactions().filter((x) => x.txDate === today);

  const todaySales = txs.filter((x) => x.txType === 'SALE').reduce((a, b) => a + b.totalAmount, 0);
  const todayReturns = txs.filter((x) => x.txType === 'RETURN').reduce((a, b) => a + b.totalAmount, 0);
  const todayPurchases = txs.filter((x) => x.txType === 'PURCHASE').reduce((a, b) => a + b.totalAmount, 0);
  const todayExpenses = txs.filter((x) => x.txType === 'EXPENSE').reduce((a, b) => a + b.totalAmount, 0);
  const todayCarry = txs.filter((x) => x.txType === 'CARRY').reduce((a, b) => a + b.totalAmount, 0);

  const inBy = (m) => txs.filter((x) => x.txType === 'SALE' && x.paymentMethod === m).reduce((a, b) => a + b.paidAmount, 0);
  const cashIn = inBy('CASH'), bankIn = inBy('BANK'), jazzIn = inBy('JAZZCASH'), easyIn = inBy('EASYPAISA');
  const cashOut = txs.filter((x) => ['PURCHASE', 'EXPENSE', 'CARRY', 'RETURN', 'PAYMENT'].includes(x.txType) && x.paymentMethod === 'CASH').reduce((a, b) => a + b.paidAmount, 0);
  const net = (cashIn + bankIn + jazzIn + easyIn) - (todayReturns + todayExpenses + todayCarry + cashOut);

  root.innerHTML = `
    <div class="abms-toolbar" style="justify-content:space-between;">
      <strong style="color:var(--gold);">${escHtml(t(lang, 'Daily Closing', 'ڈیلی کلوزنگ'))} • ${today}</strong>
      <button class="abms-btn abms-btn-sm abms-btn-gold" id="dc-pdf">PDF</button>
    </div>
    <div class="abms-row"><span>${escHtml(t(lang, 'Today Sale', 'آج کی فروخت'))}</span><span class="abms-row-val mono">PKR ${formatMoney(todaySales)}</span></div>
    <div class="abms-row"><span>${escHtml(t(lang, 'Today Returns / Wapsi', 'آج کی واپسی'))}</span><span class="abms-row-val mono" style="color:var(--alert-red);">PKR ${formatMoney(todayReturns)}</span></div>
    <div class="abms-row"><span>${escHtml(t(lang, 'Cash In', 'نقد وصولی'))}</span><span class="abms-row-val mono">PKR ${formatMoney(cashIn)}</span></div>
    <div class="abms-row"><span>${escHtml(t(lang, 'Bank In', 'بینک وصولی'))}</span><span class="abms-row-val mono">PKR ${formatMoney(bankIn)}</span></div>
    <div class="abms-row"><span>JazzCash</span><span class="abms-row-val mono">PKR ${formatMoney(jazzIn)}</span></div>
    <div class="abms-row"><span>EasyPaisa</span><span class="abms-row-val mono">PKR ${formatMoney(easyIn)}</span></div>
    <div class="abms-row"><span>${escHtml(t(lang, 'Today Purchase', 'آج کی خریداری'))}</span><span class="abms-row-val mono">PKR ${formatMoney(todayPurchases)}</span></div>
    <div class="abms-row"><span>${escHtml(t(lang, 'Extra Expense', 'اضافی اخراجات'))}</span><span class="abms-row-val mono">PKR ${formatMoney(todayExpenses)}</span></div>
    <div class="abms-row"><span>${escHtml(t(lang, 'Carry', 'کیری'))}</span><span class="abms-row-val mono">PKR ${formatMoney(todayCarry)}</span></div>
    <div class="abms-row"><span><strong>${escHtml(t(lang, 'Net Closing Balance', 'اختتامی بیلنس'))}</strong></span><span class="abms-row-val mono" style="color:${net >= 0 ? 'var(--success-green)' : 'var(--alert-red)'};">PKR ${formatMoney(net)}</span></div>
  `;

  root.querySelector('#dc-pdf')?.addEventListener('click', () => {
    printTablePdf(profile, `Daily Closing ${today}`, ['Account', 'Amount PKR'], [
      ['Today Sale', formatMoney(todaySales)],
      ['Returns / Wapsi', formatMoney(todayReturns)],
      ['Cash In', formatMoney(cashIn)],
      ['Bank In', formatMoney(bankIn)],
      ['JazzCash In', formatMoney(jazzIn)],
      ['EasyPaisa In', formatMoney(easyIn)],
      ['Purchase', formatMoney(todayPurchases)],
      ['Extra Expense', formatMoney(todayExpenses)],
      ['Carry', formatMoney(todayCarry)],
      ['Net Closing Balance', formatMoney(net)]
    ]);
  });
}

export function renderUserManualView(root, store, nav, stateBag) {
  const lang = store.data.profile.language === 'UR' ? 'UR' : 'EN';
  if (!stateBag.manual) {
    stateBag.manual = { query: '', expanded: nav.manualScreenKey || 'login', stepIdx: 0, playing: true };
  }
  const st = stateBag.manual;
  const q = (st.query || '').trim().toLowerCase();
  const sections = q
    ? MANUAL_SECTIONS.filter((s) =>
      s.titleEn.toLowerCase().includes(q) || s.titleUr.toLowerCase().includes(q) ||
      s.keywords.toLowerCase().includes(q) || s.summaryEn.toLowerCase().includes(q) || s.summaryUr.toLowerCase().includes(q)
    )
    : MANUAL_SECTIONS;

  clearInterval(window.__abmsManualTimer);
  if (st.playing && st.expanded) {
    window.__abmsManualTimer = setInterval(() => {
      st.stepIdx = (st.stepIdx + 1) % 4;
      const box = root.querySelector(`.man-diagram[data-id="${st.expanded}"]`);
      if (box) {
        box.querySelectorAll('.abms-diagram-node').forEach((n, idx) => n.classList.toggle('active', idx === st.stepIdx));
      }
    }, 1800);
  }

  root.innerHTML = `
    <div class="abms-topbar">
      <button class="abms-btn abms-btn-sm" id="man-back">← ${escHtml(t(lang, 'Back', 'واپس'))}</button>
      <img src="./assets/abms-logo.jpg" alt="ABMS" class="abms-logo-circle" style="width:32px;height:32px;" />
      <span class="abms-topbar-title">${escHtml(t(lang, 'ABMS User Manual', 'ABMS یوزر مینول'))}</span>
      <button class="abms-badge" style="color:var(--gold);" id="man-lang">${lang === 'EN' ? 'اردو' : 'EN'}</button>
    </div>

    <div class="abms-toolbar">
      <input class="abms-input" style="flex:1;" id="man-q" value="${escHtml(st.query)}" placeholder="${escHtml(t(lang, 'Search e.g. "Sale kaise karein", "Purchase", "Backup"', 'تلاش کریں مثلاً "Sale kaise karein"'))}" />
    </div>

    ${sections.map((sec) => {
      const open = st.expanded === sec.id || st.expanded === sec.screenKey;
      const nodes = lang === 'UR' ? sec.nodesUr : sec.nodesEn;
      const steps = lang === 'UR' ? sec.stepsUr : sec.stepsEn;
      return `
        <div class="abms-row clickable man-sec" data-id="${sec.id}" style="background:${open ? 'var(--surface-alt)' : 'var(--surface)'};">
          <span class="abms-row-label" style="color:var(--gold);font-weight:700;">${escHtml(lang === 'UR' ? sec.titleUr : sec.titleEn)}</span>
          <span>${open ? '▲' : '▼'}</span>
        </div>
        ${open ? `
          <div style="padding:12px 14px;background:var(--surface);border-bottom:1px solid var(--border);display:flex;flex-direction:column;gap:8px;">
            <div>${escHtml(lang === 'UR' ? sec.summaryUr : sec.summaryEn)}</div>
            <div class="abms-diagram-strip man-diagram" data-id="${sec.id}">
              ${nodes.map((n, idx) => `<span class="abms-diagram-node ${idx === (st.stepIdx % nodes.length) ? 'active' : ''}">${escHtml(n)}</span>`).join('<span>→</span>')}
              <button class="abms-btn abms-btn-sm" style="margin-inline-start:auto;" id="man-play">${st.playing ? 'Pause' : 'Play'}</button>
            </div>
            ${steps.map((s, idx) => `<div style="font-size:13px;"><strong>${idx + 1}.</strong> ${escHtml(s)}</div>`).join('')}
          </div>
        ` : ''}
      `;
    }).join('')}
  `;

  root.querySelector('#man-back')?.addEventListener('click', () => {
    clearInterval(window.__abmsManualTimer);
    nav.closeManual();
  });
  root.querySelector('#man-lang')?.addEventListener('click', () => store.toggleLanguage());
  root.querySelector('#man-q')?.addEventListener('input', (e) => { st.query = e.target.value; keepCaret(root, 'man-q', () => renderUserManualView(root, store, nav, stateBag)); });
  root.querySelectorAll('.man-sec').forEach((el) => el.addEventListener('click', () => {
    st.expanded = st.expanded === el.dataset.id ? '' : el.dataset.id;
    st.stepIdx = 0;
    renderUserManualView(root, store, nav, stateBag);
  }));
  root.querySelector('#man-play')?.addEventListener('click', () => {
    st.playing = !st.playing;
    renderUserManualView(root, store, nav, stateBag);
  });
}
