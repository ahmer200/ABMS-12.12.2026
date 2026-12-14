import { buildQrSvg, downloadSampleInventoryXlsx, exportCsv, parseInventoryExcelFile, printTablePdf } from './exports.js';
import { closeModal, openModal, showOwnerOverrideModal, showToast } from './modals.js';
import { PAYMENT_METHODS, calculateShipmentDays, escHtml, formatDateTime, formatMoney, t, todayIsoPkt } from './strings.js';

/**
 * Requirement 4 & 21: Inventory List Table + Bulk Import
 * - Cent = Vendor Rate in RMB e.g. 500000 x 0.021 RMB = 10500 RMB
 * - Single-line Ferigd: "Ferigd 1.80 By Sea" OR "Ferigd 1.65 By Air" (no separate column)
 * - Optional RMB to PKR; Cost PKR computed automatically when filled
 */
export function renderInventoryView(root, store, stateBag) {
  const lang = store.data.profile.language === 'UR' ? 'UR' : 'EN';
  const profile = store.data.profile;
  if (!stateBag.inv) {
    stateBag.inv = { search: '', rmbRate: String(profile.defaultRmbRate || 39.5), bulkBanner: '' };
  }
  const st = stateBag.inv;
  const getFiltered = () => {
    const q = (st.search || '').trim().toLowerCase();
    return q
      ? store.data.inventory.filter((i) =>
        i.skuId.toLowerCase().includes(q) ||
        i.skuName.toLowerCase().includes(q) ||
        i.category.toLowerCase().includes(q) ||
        i.batchNo.toLowerCase().includes(q)
      )
      : store.data.inventory;
  };
  const effCost = (i) => {
    const r = Number(st.rmbRate || 0);
    return (r > 0 && Number(i.centRmb) > 0)
      ? (Number(i.centRmb) * r + Number(i.ferigdAmount || 0))
      : Number(i.costPkr || 0);
  };
  const exportHeaders = ['SKU ID', 'SKU Name', 'Size', 'Batch', 'Cent RMB Calculation', 'Ferigd', 'In Hand', 'Cost PKR'];
  const buildRows = () => getFiltered().map((i) => {
    const qty = Number(i.openingQty || i.inHandQty || 0);
    const totalRmb = qty * Number(i.centRmb || 0);
    return [
      i.skuId,
      i.skuName,
      i.size,
      i.batchNo,
      `${formatMoney(qty)} x ${i.centRmb} RMB = ${formatMoney(totalRmb)} RMB`,
      `Ferigd ${Number(i.ferigdAmount).toFixed(2)} ${i.ferigdMode}`,
      `${i.inHandQty} ${i.unit}`,
      formatMoney(effCost(i))
    ];
  });

  const renderTable = () => {
    const filtered = getFiltered();
    const area = root.querySelector('#inv-table-area');
    if (!area) return;
    area.innerHTML = `
      <table class="abms-table">
        <thead>
          <tr>
            <th>SKU ID</th><th>SKU Name</th><th>Cent (RMB)</th><th>Ferigd</th><th>In Hand</th><th>Cost PKR</th><th>Batch / Remarks</th>
          </tr>
        </thead>
        <tbody>
          ${filtered.map((i) => {
            const qty = Number(i.openingQty || i.inHandQty || 0);
            const totalRmb = qty * Number(i.centRmb || 0);
            const isLow = Number(i.inHandQty) < Number(profile.lowStockLimit || 100);
            return `
              <tr class="${isLow ? 'alert' : ''}">
                <td class="mono">${escHtml(i.skuId)}</td>
                <td>${escHtml(i.skuName)} ${i.size ? `(${escHtml(i.size)})` : ''}</td>
                <td class="mono">${formatMoney(qty)} x ${i.centRmb} RMB = ${formatMoney(totalRmb)} RMB</td>
                <td>Ferigd ${Number(i.ferigdAmount).toFixed(2)} ${escHtml(i.ferigdMode)}</td>
                <td class="mono">${escHtml(i.inHandQty)} ${escHtml(i.unit)}</td>
                <td class="mono">PKR ${formatMoney(effCost(i))}</td>
                <td>${escHtml(i.batchNo)} ${i.remarks ? `• ${escHtml(i.remarks)}` : ''}</td>
              </tr>
            `;
          }).join('')}
        </tbody>
      </table>
    `;
  };

  const openBulkPreviewModal = (rows) => {
    const validCount = rows.filter((r) => !r.error).length;
    const errorCount = rows.length - validCount;
    const body = `
      <div class="abms-row" style="padding:6px 10px;min-height:36px;">
        <span class="abms-row-label">Total Rows: <strong>${rows.length}</strong> • Valid: <strong style="color:var(--success-green);">${validCount}</strong> • Errors: <strong style="color:var(--alert-red);">${errorCount}</strong></span>
      </div>
      <div class="abms-table-wrap" style="max-height:52vh;overflow:auto;">
        <table class="abms-table">
          <thead>
            <tr>
              <th>Row</th><th>Status / Error</th><th>Item Name</th><th>SKU</th><th>Category</th><th>Unit</th>
              <th>Purchase Price</th><th>Sale Price</th><th>Opening Stock</th><th>Min Stock</th><th>Supplier Name</th><th>Expiry Date</th><th>Barcode</th>
            </tr>
          </thead>
          <tbody>
            ${rows.map((r) => `
              <tr class="${r.error ? 'alert' : ''}">
                <td class="mono">${r.rowNumber}</td>
                <td style="font-weight:700;color:${r.error ? 'var(--alert-red)' : 'var(--success-green)'};">${escHtml(r.error || 'OK')}</td>
                <td>${escHtml(r.itemName || '-')}</td>
                <td class="mono">${escHtml(r.sku || '-')}</td>
                <td>${escHtml(r.category || '-')}</td>
                <td>${escHtml(r.unit || '-')}</td>
                <td class="mono">${r.purchasePrice != null ? formatMoney(r.purchasePrice) : '-'}</td>
                <td class="mono">${r.salePrice != null ? formatMoney(r.salePrice) : '-'}</td>
                <td class="mono">${r.openingStock != null ? formatMoney(r.openingStock) : '-'}</td>
                <td class="mono">${r.minStock != null ? formatMoney(r.minStock) : '-'}</td>
                <td>${escHtml(r.supplierName || '-')}</td>
                <td class="mono">${escHtml(r.expiryDate || '-')}</td>
                <td class="mono">${escHtml(r.barcode || '-')}</td>
              </tr>
            `).join('')}
          </tbody>
        </table>
      </div>
    `;
    const foot = `
      <button type="button" class="abms-btn" id="blk-close">Close</button>
      <button type="button" class="abms-btn abms-btn-gold" id="blk-confirm" ${validCount === 0 ? 'disabled' : ''}>Confirm & Import (${validCount})</button>
    `;
    const modal = openModal(`Bulk Import Preview (${validCount} Valid / ${errorCount} Errors)`, body, foot);
    if (modal) modal.style.maxWidth = '96vw';
    modal?.querySelector('#blk-close')?.addEventListener('click', closeModal);
    modal?.querySelector('#blk-confirm')?.addEventListener('click', () => {
      const res = store.bulkImportInventory(rows);
      const msg = `${res.imported} items successfully imported, ${res.skipped} rows skipped`;
      st.bulkBanner = msg;
      closeModal();
      showToast(msg);
      renderInventoryView(root, store, stateBag);
    });
  };

  root.innerHTML = `
    <div class="abms-toolbar">
      <input class="abms-input" style="flex:1;min-width:180px;" id="inv-search" value="${escHtml(st.search)}" placeholder="${escHtml(t(lang, 'Search SKU / Name / Batch', 'SKU / نام / بیچ تلاش کریں'))}" />
      <input class="abms-input mono" style="width:140px;" type="number" step="any" id="inv-rmb" value="${escHtml(st.rmbRate)}" title="RMB to PKR" placeholder="RMB → PKR" />
      <button type="button" class="abms-btn abms-btn-sm abms-btn-primary" id="inv-sample-xlsx">Download Sample Excel</button>
      <button type="button" class="abms-btn abms-btn-sm abms-btn-gold" id="inv-upload-xlsx">Upload Excel</button>
      <input type="file" id="inv-xlsx-inp" accept=".xlsx,.csv,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet,text/csv" hidden />
      <button type="button" class="abms-btn abms-btn-sm" id="inv-csv">Excel CSV</button>
      <button type="button" class="abms-btn abms-btn-sm abms-btn-gold" id="inv-pdf">PDF</button>
    </div>
    ${st.bulkBanner ? `
      <div class="abms-row" style="background:var(--navy);color:var(--gold);border-bottom:1px solid var(--gold);min-height:38px;">
        <span class="abms-row-label" style="font-weight:700;">${escHtml(st.bulkBanner)}</span>
        <button type="button" class="abms-btn abms-btn-sm" id="inv-banner-ok">OK</button>
      </div>
    ` : ''}

    <div class="abms-table-wrap" id="inv-table-area"></div>
  `;
  renderTable();

  root.querySelector('#inv-search')?.addEventListener('input', (e) => {
    st.search = e.target.value;
    renderTable();
  });
  root.querySelector('#inv-rmb')?.addEventListener('input', (e) => {
    st.rmbRate = e.target.value;
    renderTable();
  });
  root.querySelector('#inv-banner-ok')?.addEventListener('click', () => {
    st.bulkBanner = '';
    renderInventoryView(root, store, stateBag);
  });
  root.querySelector('#inv-sample-xlsx')?.addEventListener('click', () => {
    downloadSampleInventoryXlsx();
    const msg = 'Sample Excel downloaded: ABMS_Sample_Inventory.xlsx';
    st.bulkBanner = msg;
    showToast(msg);
    renderInventoryView(root, store, stateBag);
  });
  root.querySelector('#inv-upload-xlsx')?.addEventListener('click', () => {
    const inp = root.querySelector('#inv-xlsx-inp');
    if (inp) {
      inp.value = '';
      inp.click();
    }
  });
  root.querySelector('#inv-xlsx-inp')?.addEventListener('change', async (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    try {
      const parsed = await parseInventoryExcelFile(file);
      if (!parsed.length) {
        showToast(t(lang, 'Excel file me koi data row nahi mili.', 'فائل میں کوئی ڈیٹا نہیں ملا۔'));
        return;
      }
      openBulkPreviewModal(parsed);
    } catch (err) {
      showToast(`Excel read error: ${err?.message || 'Unsupported file'}`);
    }
  });
  root.querySelector('#inv-csv')?.addEventListener('click', () => exportCsv('ABMS_Stock.csv', exportHeaders, buildRows()));
  root.querySelector('#inv-pdf')?.addEventListener('click', () => printTablePdf(profile, 'Inventory Stock Report', exportHeaders, buildRows()));
}

/**
 * Requirement 5: Shipments
 * - Top: Total, By Sea, By Air, Total Amount, Paid, Balance
 * - Filter: All / By Sea / By Air
 * - Exact 11 columns: Date | Mode | Box | Weight | Days | Detail | Supplier | Rate | Amount | Paid/Partial | Status
 * - NO word "Auto"
 * - Detail click: Party Items + Payment History ONLY there
 */
export function renderShipmentsView(root, store, stateBag) {
  const lang = store.data.profile.language === 'UR' ? 'UR' : 'EN';
  if (!stateBag.shipMode) stateBag.shipMode = 'All';
  const all = store.visibleShipments();
  const filtered = stateBag.shipMode === 'All'
    ? all
    : all.filter((s) => s.mode.toLowerCase() === stateBag.shipMode.toLowerCase());

  const totalCount = all.length;
  const seaCount = all.filter((s) => s.mode.toLowerCase() === 'by sea').length;
  const airCount = all.filter((s) => s.mode.toLowerCase() === 'by air').length;
  const totalAmt = all.reduce((a, s) => a + Number(s.amount || 0), 0);
  const totalPaid = all.reduce((a, s) => a + Number(s.paidAmount || 0), 0);
  const totalBal = Math.max(0, totalAmt - totalPaid);

  root.innerHTML = `
    <div class="abms-row">
      <span class="abms-row-label">Total: ${totalCount} • By Sea: ${seaCount} • By Air: ${airCount}</span>
      <button class="abms-btn abms-btn-sm abms-btn-gold" id="shp-add">+ ${escHtml(t(lang, 'Add Shipment', 'نئی شپمنٹ'))}</button>
    </div>
    <div class="abms-row">
      <span class="abms-row-label mono">Total Amount: PKR ${formatMoney(totalAmt)} • Paid: PKR ${formatMoney(totalPaid)}</span>
      <span class="abms-row-val mono" style="color:${totalBal > 0 ? 'var(--alert-red)' : 'var(--success-green)'};">Balance: PKR ${formatMoney(totalBal)}</span>
    </div>

    <div class="abms-toolbar">
      ${['All', 'By Sea', 'By Air'].map((m) => `
        <button class="abms-btn abms-btn-sm ${stateBag.shipMode === m ? 'abms-btn-primary' : ''} shp-filter" data-m="${m}">${m}</button>
      `).join('')}
    </div>

    <div class="abms-table-wrap">
      <table class="abms-table">
        <thead>
          <tr>
            <th>Date</th><th>Mode</th><th>Box</th><th>Weight</th><th>Days</th>
            <th>Detail</th><th>Supplier</th><th>Rate</th><th>Amount</th><th>Paid/Partial</th><th>Status</th>
          </tr>
        </thead>
        <tbody>
          ${filtered.map((s) => {
            const days = calculateShipmentDays(s.shipmentDate);
            return `
              <tr>
                <td>${escHtml(s.shipmentDate)}</td>
                <td>${escHtml(s.mode)}</td>
                <td class="mono">${escHtml(s.boxes)}</td>
                <td class="mono">${escHtml(s.weightKg)}</td>
                <td class="mono">${days}</td>
                <td><button class="abms-btn abms-btn-sm abms-btn-primary shp-detail" data-id="${escHtml(s.id)}">${escHtml(s.detail || 'Detail')}</button></td>
                <td>${escHtml(s.supplierName)}</td>
                <td class="mono">${formatMoney(s.rate)}</td>
                <td class="mono">${formatMoney(s.amount)}</td>
                <td class="mono">${formatMoney(s.paidAmount)}</td>
                <td>${escHtml(s.status)}</td>
              </tr>
            `;
          }).join('')}
        </tbody>
      </table>
    </div>
  `;

  root.querySelectorAll('.shp-filter').forEach((b) => b.addEventListener('click', () => {
    stateBag.shipMode = b.dataset.m;
    renderShipmentsView(root, store, stateBag);
  }));

  root.querySelector('#shp-add')?.addEventListener('click', () => {
    const suppliers = store.masterOptions('SUPPLIER');
    const modes = store.masterOptions('SHIPMENT_MODE');
    const body = `
      <div class="abms-field-grid" style="padding:0;border:none;">
        <div class="abms-field"><label>Date</label><input class="abms-input" id="ns-date" value="${todayIsoPkt()}" /></div>
        <div class="abms-field"><label>Mode</label>
          <select class="abms-select" id="ns-mode">${(modes.length ? modes : ['By Sea', 'By Air']).map((m) => `<option>${escHtml(m)}</option>`).join('')}</select>
        </div>
        <div class="abms-field"><label>Box</label><input class="abms-input mono" type="number" id="ns-box" value="1" /></div>
        <div class="abms-field"><label>Weight</label><input class="abms-input mono" type="number" step="any" id="ns-wt" /></div>
        <div class="abms-field"><label>Rate</label><input class="abms-input mono" type="number" step="any" id="ns-rate" /></div>
        <div class="abms-field"><label>Paid</label><input class="abms-input mono" type="number" step="any" id="ns-paid" value="0" /></div>
        <div class="abms-field"><label>Supplier</label><input class="abms-input" list="dl_shp_sup" id="ns-sup" />
          <datalist id="dl_shp_sup">${suppliers.map((s) => `<option value="${escHtml(s)}">`).join('')}</datalist>
        </div>
        <div class="abms-field"><label>Detail</label><input class="abms-input" id="ns-det" /></div>
      </div>
    `;
    const modal = openModal(t(lang, 'New Shipment', 'نئی شپمنٹ'), body, `<button class="abms-btn" id="ns-x">Close</button><button class="abms-btn abms-btn-gold" id="ns-save">Save</button>`);
    modal.querySelector('#ns-x').addEventListener('click', closeModal);
    const submitShip = (overrideReason = '') => {
      const r = store.addShipment({
        shipmentDate: modal.querySelector('#ns-date').value,
        mode: modal.querySelector('#ns-mode').value,
        boxes: modal.querySelector('#ns-box').value,
        weightKg: modal.querySelector('#ns-wt').value,
        detail: modal.querySelector('#ns-det').value,
        supplierName: modal.querySelector('#ns-sup').value,
        rate: modal.querySelector('#ns-rate').value,
        paidAmount: modal.querySelector('#ns-paid').value,
        overrideReason
      });
      if (r.status === 'DUPLICATE') {
        showOwnerOverrideModal(lang, r, (reason) => submitShip(reason));
      } else if (r.status === 'OK') {
        closeModal();
        showToast(r.message);
      } else {
        showToast(r.message);
      }
    };
    modal.querySelector('#ns-save').addEventListener('click', () => submitShip(''));
  });

  // Detail click: Party Items + Payment History ONLY there
  root.querySelectorAll('.shp-detail').forEach((btn) => {
    btn.addEventListener('click', () => {
      const ship = store.data.shipments.find((s) => s.id === btn.dataset.id);
      if (!ship) return;
      const openDetail = (currentShip) => {
        const partyItems = JSON.parse(currentShip.partyItemsJson || '[]');
        const payments = JSON.parse(currentShip.paymentsJson || '[]');
        const body = `
          <div><strong>${escHtml(currentShip.supplierName)}</strong> • ${escHtml(currentShip.shipmentDate)} • ${escHtml(currentShip.mode)}</div>
          <div class="mono">Amount: PKR ${formatMoney(currentShip.amount)} | Paid: PKR ${formatMoney(currentShip.paidAmount)} | Bal: PKR ${formatMoney(Math.max(0, currentShip.amount - currentShip.paidAmount))}</div>

          <div class="abms-section-strip">${escHtml(t(lang, 'Party Items', 'پارٹی آئٹمز'))}</div>
          ${partyItems.length ? partyItems.map((p) => `<div class="abms-row"><span>${escHtml(p.partyName)} • ${escHtml(p.itemName)} (${p.qty} / ${p.weightKg}kg)</span><span class="mono">PKR ${formatMoney(p.amount)}</span></div>`).join('') : '<div class="abms-row">No party items added yet</div>'}
          <div class="abms-toolbar" style="padding:6px 0;background:transparent;">
            <input class="abms-input" id="pi-party" placeholder="Party Name" style="flex:1;" />
            <input class="abms-input" id="pi-item" placeholder="Item" style="flex:1;" />
            <input class="abms-input mono" id="pi-amt" type="number" placeholder="Amt" style="width:90px;" />
            <button class="abms-btn abms-btn-sm" id="pi-add">+ Item</button>
          </div>

          <div class="abms-section-strip">${escHtml(t(lang, 'Payment History', 'ادائیگی کی تاریخ'))}</div>
          ${payments.length ? payments.map((p) => `<div class="abms-row"><span>${escHtml(p.date)} • ${escHtml(p.method)} ${escHtml(p.note || '')}</span><span class="mono">PKR ${formatMoney(p.amount)}</span></div>`).join('') : '<div class="abms-row">No payments recorded</div>'}
          <div class="abms-toolbar" style="padding:6px 0;background:transparent;">
            <input class="abms-input mono" id="sp-pay-amt" type="number" placeholder="Pay PKR" style="width:110px;" />
            <select class="abms-select" id="sp-pay-m" style="width:110px;">${PAYMENT_METHODS.map((m) => `<option value="${m.code}">${m.en}</option>`).join('')}</select>
            <input class="abms-input" id="sp-pay-note" placeholder="Note" style="flex:1;" />
            <button class="abms-btn abms-btn-sm abms-btn-gold" id="sp-pay-go">+ Pay</button>
          </div>
        `;
        const modal = openModal(`Shipment Detail • ${currentShip.supplierName}`, body, `<button class="abms-btn" id="sd-x">Close</button>`);
        modal.querySelector('#sd-x').addEventListener('click', closeModal);
        modal.querySelector('#pi-add').addEventListener('click', () => {
          const pName = modal.querySelector('#pi-party').value.trim();
          const iName = modal.querySelector('#pi-item').value.trim();
          const amt = Number(modal.querySelector('#pi-amt').value || 0);
          if (!pName || !iName) return;
          const next = [...partyItems, { partyName: pName, itemName: iName, qty: 1, weightKg: 0, amount: amt }];
          const r = store.addShipmentPayment(currentShip, 0, 'CASH', '', next);
          if (r.status === 'OK') openDetail(r.shipment);
        });
        modal.querySelector('#sp-pay-go').addEventListener('click', () => {
          const amt = Number(modal.querySelector('#sp-pay-amt').value || 0);
          const method = modal.querySelector('#sp-pay-m').value;
          const note = modal.querySelector('#sp-pay-note').value;
          const r = store.addShipmentPayment(currentShip, amt, method, note, null);
          if (r.status === 'OK') {
            showToast(r.message);
            openDetail(r.shipment);
          } else showToast(r.message);
        });
      };
      openDetail(ship);
    });
  });
}

/**
 * Requirement 10: In-App Chat + File (1-to-1 + Group, Text, Photo, PDF, Invoice, QR, Voice up to 50MB)
 */
export function renderChatView(root, store, stateBag) {
  const lang = store.data.profile.language === 'UR' ? 'UR' : 'EN';
  const emp = store.currentEmployee;
  if (!store.isOwner() && !emp.canChat) {
    root.innerHTML = `<div class="abms-row alert"><span class="abms-row-label">${escHtml(t(lang, 'Chat access is disabled for your role by Owner.', 'اونر کی جانب سے آپ کے لیے چیٹ بند ہے۔'))}</span></div>`;
    return;
  }

  const peers = store.data.employees.filter((e) => e.code !== emp.code);
  if (!stateBag.chatRoom) {
    stateBag.chatRoom = { id: 'GROUP_MAIN', title: 'ABMS Group Chat', group: true };
  }
  const room = stateBag.chatRoom;
  const msgs = store.data.chatMessages
    .filter((m) => m.roomId === room.id)
    .sort((a, b) => a.sentAtMillis - b.sentAtMillis);

  const dmRoomId = (peerCode) => [emp.code, peerCode].sort().join('__');

  root.innerHTML = `
    <div class="abms-chat-layout">
      <div class="abms-chat-rooms">
        <div class="abms-section-strip">${escHtml(t(lang, 'ROOMS', 'چیٹ رومز'))}</div>
        <div class="abms-row clickable chat-room-pick" data-id="GROUP_MAIN" data-title="ABMS Group Chat" data-group="1" style="${room.id === 'GROUP_MAIN' ? 'background:var(--navy);color:var(--gold);' : ''}">
          <span class="abms-row-label">ABMS Group Chat</span>
        </div>
        ${peers.map((p) => {
          const rid = dmRoomId(p.code);
          return `
            <div class="abms-row clickable chat-room-pick" data-id="${escHtml(rid)}" data-title="${escHtml(p.name)}" data-group="0" style="${room.id === rid ? 'background:var(--navy);color:var(--gold);' : ''}">
              <span class="abms-row-label">${escHtml(p.name)} (${escHtml(p.code)})</span>
            </div>
          `;
        }).join('')}
      </div>

      <div class="abms-chat-messages">
        <div class="abms-section-strip">${escHtml(room.title)} • ${escHtml(t(lang, 'Max 50MB • Offline Auto-Queue', 'زیادہ سے زیادہ 50MB'))}</div>
        <div class="abms-chat-scroll" id="chat-scroll">
          ${msgs.map((m) => `
            <div class="abms-row" style="align-items:flex-start;">
              <div style="flex:1;">
                <div style="font-size:11px;color:var(--gold);font-weight:700;">${escHtml(m.senderName)} (${escHtml(m.msgType)}) • ${formatDateTime(m.sentAtMillis)}</div>
                <div>${escHtml(m.text)}</div>
                ${m.attachmentName ? `<div class="mono" style="font-size:11px;color:var(--text-muted);">📎 ${escHtml(m.attachmentName)} (${Math.round((m.attachmentSizeBytes || 0) / 1024)} KB)</div>` : ''}
                ${m.msgType === 'PHOTO' && m.attachmentUri ? `<img src="${escHtml(m.attachmentUri)}" style="max-width:180px;max-height:120px;margin-top:4px;border:1px solid var(--border);" />` : ''}
                ${m.msgType === 'VOICE' && m.attachmentUri ? `<audio controls src="${escHtml(m.attachmentUri)}" style="margin-top:4px;height:32px;"></audio>` : ''}
                ${m.msgType === 'QR' && m.refId ? `<div style="margin-top:4px;">${buildQrSvg(m.refId, 96)}</div>` : ''}
              </div>
            </div>
          `).join('')}
        </div>

        <div class="abms-toolbar">
          <input type="file" id="chat-photo-inp" accept="image/*" hidden />
          <input type="file" id="chat-pdf-inp" accept="application/pdf,.csv,.xlsx,.doc,.docx" hidden />
          <button class="abms-btn abms-btn-sm" id="chat-btn-photo">Photo</button>
          <button class="abms-btn abms-btn-sm" id="chat-btn-pdf">PDF</button>
          <button class="abms-btn abms-btn-sm" id="chat-btn-inv">Invoice</button>
          <button class="abms-btn abms-btn-sm" id="chat-btn-qr">QR</button>
          <button class="abms-btn abms-btn-sm" id="chat-btn-voice">Voice</button>
        </div>

        <div class="abms-toolbar">
          <input class="abms-input" id="chat-text" style="flex:1;" placeholder="${escHtml(t(lang, 'Type message...', 'پیغام لکھیں...'))}" />
          <button class="abms-btn abms-btn-gold" id="chat-send">${escHtml(t(lang, 'Send', 'بھیجیں'))}</button>
        </div>
      </div>
    </div>
  `;

  const scroll = root.querySelector('#chat-scroll');
  if (scroll) scroll.scrollTop = scroll.scrollHeight;

  root.querySelectorAll('.chat-room-pick').forEach((el) => {
    el.addEventListener('click', () => {
      stateBag.chatRoom = { id: el.dataset.id, title: el.dataset.title, group: el.dataset.group === '1' };
      renderChatView(root, store, stateBag);
    });
  });

  const sendMsg = (msgType, text, attachmentName = '', attachmentUri = '', attachmentSizeBytes = 0, refId = '') => {
    const r = store.sendChatMessage({
      roomId: room.id, roomTitle: room.title, groupChat: room.group,
      msgType, text, attachmentName, attachmentUri, attachmentSizeBytes, refId
    });
    if (r.status !== 'OK') showToast(r.message);
  };

  root.querySelector('#chat-send')?.addEventListener('click', () => {
    const inp = root.querySelector('#chat-text');
    if (inp?.value?.trim()) {
      sendMsg('TEXT', inp.value);
      inp.value = '';
    }
  });

  const handleFile = (el, msgType) => {
    el?.addEventListener('change', (e) => {
      const file = e.target.files?.[0];
      if (!file) return;
      if (file.size > 52428800) {
        showToast('File exceeds 50MB limit');
        return;
      }
      if (msgType === 'PHOTO' && file.size <= 350000) {
        const reader = new FileReader();
        reader.onload = () => sendMsg('PHOTO', `Photo: ${file.name}`, file.name, String(reader.result), file.size);
        reader.readAsDataURL(file);
      } else {
        sendMsg(msgType, `${msgType}: ${file.name}`, file.name, '', file.size);
      }
    });
  };
  root.querySelector('#chat-btn-photo')?.addEventListener('click', () => root.querySelector('#chat-photo-inp')?.click());
  root.querySelector('#chat-btn-pdf')?.addEventListener('click', () => root.querySelector('#chat-pdf-inp')?.click());
  handleFile(root.querySelector('#chat-photo-inp'), 'PHOTO');
  handleFile(root.querySelector('#chat-pdf-inp'), 'PDF');

  root.querySelector('#chat-btn-inv')?.addEventListener('click', () => {
    const sales = store.visibleTransactions().filter((t) => t.txType === 'SALE');
    const body = sales.length
      ? sales.slice(0, 20).map((s) => `<div class="abms-row clickable ci-pick" data-inv="${escHtml(s.invoiceNo)}" data-party="${escHtml(s.partyName)}" data-amt="${formatMoney(s.totalAmount)}"><span>#${escHtml(s.invoiceNo)} • ${escHtml(s.partyName)}</span><span class="mono">PKR ${formatMoney(s.totalAmount)}</span></div>`).join('')
      : '<div class="abms-row">No invoices yet</div>';
    const modal = openModal('Share Invoice', body);
    modal.querySelectorAll('.ci-pick').forEach((r) => r.addEventListener('click', () => {
      sendMsg('INVOICE', `Invoice #${r.dataset.inv} • ${r.dataset.party} • PKR ${r.dataset.amt}`, `Invoice_${r.dataset.inv}.pdf`, '', 0, r.dataset.inv);
      closeModal();
    }));
  });

  root.querySelector('#chat-btn-qr')?.addEventListener('click', () => {
    const body = store.data.inventory.length
      ? store.data.inventory.slice(0, 20).map((i) => `<div class="abms-row clickable cq-pick" data-sku="${escHtml(i.skuId)}" data-name="${escHtml(i.skuName)}" data-qr="${escHtml(i.qrPayload)}"><span>${escHtml(i.skuId)} • ${escHtml(i.skuName)}</span><span class="mono">${i.inHandQty}</span></div>`).join('')
      : '<div class="abms-row">No inventory items yet</div>';
    const modal = openModal('Share SKU QR', body);
    modal.querySelectorAll('.cq-pick').forEach((r) => r.addEventListener('click', () => {
      sendMsg('QR', `SKU QR: ${r.dataset.sku} • ${r.dataset.name}`, `${r.dataset.sku}_QR.png`, '', 0, r.dataset.qr);
      closeModal();
    }));
  });

  root.querySelector('#chat-btn-voice')?.addEventListener('click', async () => {
    if (!navigator.mediaDevices?.getUserMedia) {
      showToast('Voice recording not supported in this browser');
      return;
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      const rec = new MediaRecorder(stream);
      const chunks = [];
      rec.ondataavailable = (ev) => chunks.push(ev.data);
      rec.onstop = () => {
        stream.getTracks().forEach((tr) => tr.stop());
        const blob = new Blob(chunks, { type: 'audio/webm' });
        const reader = new FileReader();
        reader.onload = () => sendMsg('VOICE', 'Voice note', `voice_${Date.now()}.webm`, String(reader.result), blob.size);
        reader.readAsDataURL(blob);
      };
      rec.start();
      const modal = openModal('Recording Voice Note...', '<p>Recording audio... Click Stop & Send when done.</p>', '<button class="abms-btn abms-btn-gold" id="vr-stop">Stop & Send</button>');
      modal.querySelector('#vr-stop').addEventListener('click', () => {
        rec.stop();
        closeModal();
      });
    } catch {
      showToast('Microphone permission denied');
    }
  });
}
