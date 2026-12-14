import { buildQrSvg, sendEmail, sendWhatsApp } from './exports.js';
import { escHtml, t } from './strings.js';

export function showToast(msg) {
  const el = document.getElementById('abms-toast');
  if (!el) return;
  el.textContent = msg;
  el.hidden = false;
  clearTimeout(window.__abmsToastTimer);
  window.__abmsToastTimer = setTimeout(() => {
    el.hidden = true;
  }, 3000);
}

export function closeModal() {
  const root = document.getElementById('abms-modal-root');
  if (root) root.innerHTML = '';
}

export function openModal(title, bodyHtml, footHtml = '') {
  const root = document.getElementById('abms-modal-root');
  if (!root) return null;
  root.innerHTML = `
    <div class="abms-modal-backdrop" id="abms-backdrop">
      <div class="abms-modal" role="dialog" aria-modal="true">
        <div class="abms-modal-head">
          <span>${escHtml(title)}</span>
          <button type="button" class="abms-btn abms-btn-sm" id="abms-modal-x">✕</button>
        </div>
        <div class="abms-modal-body">${bodyHtml}</div>
        ${footHtml ? `<div class="abms-modal-foot">${footHtml}</div>` : ''}
      </div>
    </div>
  `;
  root.querySelector('#abms-modal-x')?.addEventListener('click', closeModal);
  root.querySelector('#abms-backdrop')?.addEventListener('click', (e) => {
    if (e.target.id === 'abms-backdrop') closeModal();
  });
  return root.querySelector('.abms-modal');
}

export function showOwnerOverrideModal(lang, { title, message, isOwner }, onOverride) {
  const body = `
    <p>${escHtml(message)}</p>
    ${isOwner ? `
      <div class="abms-field">
        <label>${escHtml(t(lang, 'Owner Override Reason (Logged)', 'اونر اوور رائیڈ کی وجہ (محفوظ ہوگی)'))}</label>
        <input class="abms-input" id="abms-override-reason" placeholder="${escHtml(t(lang, 'Enter reason...', 'وجہ لکھیں...'))}" />
      </div>
    ` : `
      <p style="color:var(--alert-red);font-weight:700;">
        ${escHtml(t(lang, 'Double entry blocked. Only Owner can override with a logged reason.', 'ڈبل انٹری بلاک ہے۔ صرف اونر وجہ درج کر کے اوور رائیڈ کر سکتا ہے۔'))}
      </p>
    `}
  `;
  const foot = isOwner
    ? `<button class="abms-btn" id="ovr-close">${escHtml(t(lang, 'Close', 'بند کریں'))}</button>
       <button class="abms-btn abms-btn-gold" id="ovr-save">${escHtml(t(lang, 'Override & Save', 'اوور رائیڈ کریں'))}</button>`
    : `<button class="abms-btn abms-btn-primary" id="ovr-close">${escHtml(t(lang, 'OK', 'ٹھیک ہے'))}</button>`;
  const modal = openModal(title, body, foot);
  modal?.querySelector('#ovr-close')?.addEventListener('click', closeModal);
  modal?.querySelector('#ovr-save')?.addEventListener('click', () => {
    const reason = modal.querySelector('#abms-override-reason')?.value?.trim() || '';
    if (!reason) {
      showToast(t(lang, 'Override reason is required', 'وجہ درج کرنا ضروری ہے'));
      return;
    }
    closeModal();
    onOverride(reason);
  });
}

export function showSendDocumentModal(lang, { title, recipientName, recipientPhone, recipientEmail, summaryText, isOnline, onPdf, onChat }) {
  const body = `
    <div><strong>${escHtml(recipientName || '-')}</strong> • ${escHtml(recipientPhone || '-')}</div>
    ${!isOnline ? `
      <div style="color:var(--warning-amber);font-size:12px;">
        ${escHtml(t(lang, 'Offline: PDF can be saved/printed locally. Online sends complete when connected.', 'آف لائن: پی ڈی ایف مقامی طور پر محفوظ ہو سکتا ہے۔ آن لائن ہونے پر ارسال مکمل ہوگا۔'))}
      </div>
    ` : ''}
    <div style="border-top:1px solid var(--border);margin-top:4px;">
      <div class="abms-row clickable" id="send-wa">
        <span class="abms-row-label">${escHtml(t(lang, 'WhatsApp to Customer', 'واٹس ایپ پر بھیجیں'))}</span>
        <span class="abms-row-val" style="color:var(--gold);">${escHtml(recipientPhone || 'WhatsApp')}</span>
      </div>
      <div class="abms-row clickable" id="send-em">
        <span class="abms-row-label">${escHtml(t(lang, 'Email with PDF', 'ای میل مع پی ڈی ایف'))}</span>
        <span class="abms-row-val" style="color:var(--gold);">${escHtml(recipientEmail || 'Email')}</span>
      </div>
      <div class="abms-row clickable" id="send-chat">
        <span class="abms-row-label">${escHtml(t(lang, 'Send in ABMS Chat', 'ABMS چیٹ میں بھیجیں'))}</span>
        <span class="abms-row-val" style="color:var(--gold);">ABMS Chat</span>
      </div>
      <div class="abms-row clickable" id="send-pdf">
        <span class="abms-row-label">${escHtml(t(lang, 'PDF Download / Print', 'پی ڈی ایف ڈاؤن لوڈ / پرنٹ'))}</span>
        <span class="abms-row-val" style="color:var(--gold);">PDF</span>
      </div>
    </div>
  `;
  const modal = openModal(title, body, `<button class="abms-btn" id="send-done">${escHtml(t(lang, 'Done', 'مکمل'))}</button>`);
  modal?.querySelector('#send-wa')?.addEventListener('click', () => {
    onPdf();
    sendWhatsApp(recipientPhone, summaryText);
  });
  modal?.querySelector('#send-em')?.addEventListener('click', () => {
    onPdf();
    sendEmail(recipientEmail, title, summaryText);
  });
  modal?.querySelector('#send-chat')?.addEventListener('click', () => {
    onChat();
    closeModal();
    showToast(t(lang, 'Sent to ABMS Chat', 'ABMS چیٹ میں بھیج دیا گیا'));
  });
  modal?.querySelector('#send-pdf')?.addEventListener('click', () => onPdf());
  modal?.querySelector('#send-done')?.addEventListener('click', closeModal);
}

export function showQrLookupModal(lang, inventory, onFound) {
  const listHtml = inventory.slice(0, 12).map((i) => `
    <div class="abms-row clickable qr-pick" data-sku="${escHtml(i.skuId)}">
      <span class="abms-row-label mono">${escHtml(i.skuId)} • ${escHtml(i.skuName)}</span>
      <span class="abms-row-val">${escHtml(i.inHandQty)} ${escHtml(i.unit)}</span>
    </div>
  `).join('');

  const body = `
    <div class="abms-field">
      <label>${escHtml(t(lang, 'Scan or Enter SKU / QR Payload', 'SKU یا QR کوڈ درج کریں'))}</label>
      <input class="abms-input mono" id="qr-lookup-input" placeholder="ABMS|SKU-1001|... or SKU-1001" autofocus />
    </div>
    <div class="abms-section-strip">${escHtml(t(lang, 'Quick SKU Pick', 'اسٹاک منتخب کریں'))}</div>
    <div style="max-height:240px;overflow-y:auto;border:1px solid var(--border);">${listHtml || '<div class="abms-row">No items yet</div>'}</div>
  `;
  const foot = `<button class="abms-btn" id="qr-close">${escHtml(t(lang, 'Close', 'بند کریں'))}</button>
                <button class="abms-btn abms-btn-gold" id="qr-go">${escHtml(t(lang, 'Open Item', 'آئٹم کھولیں'))}</button>`;
  const modal = openModal(t(lang, 'QR Scanner / Lookup', 'کیو آر اسکینر / تلاش'), body, foot);
  const trigger = (raw) => {
    const clean = raw.startsWith('ABMS|') ? (raw.split('|')[1] || raw) : raw;
    closeModal();
    onFound(clean.trim());
  };
  modal?.querySelector('#qr-close')?.addEventListener('click', closeModal);
  modal?.querySelector('#qr-go')?.addEventListener('click', () => {
    const val = modal.querySelector('#qr-lookup-input')?.value?.trim() || '';
    if (val) trigger(val);
  });
  modal?.querySelectorAll('.qr-pick').forEach((el) => {
    el.addEventListener('click', () => trigger(el.dataset.sku || ''));
  });
}

export function showQrStickerPreviewModal(lang, profile, item, onPrint) {
  const body = `
    <div style="display:flex;flex-direction:column;align-items:center;gap:8px;padding:12px;background:#FFFFFF;color:#0A1428;border:2px solid #0A1428;">
      <div style="font-weight:700;">${escHtml(profile.companyName || 'ABMS')}</div>
      ${buildQrSvg(item.qrPayload || item.skuId, 168)}
      <div class="mono" style="font-weight:700;">${escHtml(item.skuId)}</div>
      <div style="font-size:12px;">${escHtml(item.skuName)}</div>
      <div style="font-size:11px;">Batch: ${escHtml(item.batchNo)} | ${escHtml(item.size)} | ${escHtml(item.colour)}</div>
    </div>
  `;
  const foot = `<button class="abms-btn" id="stk-close">${escHtml(t(lang, 'Close', 'بند کریں'))}</button>
                <button class="abms-btn abms-btn-gold" id="stk-print">${escHtml(t(lang, 'Print Sticker', 'اسٹیکر پرنٹ'))}</button>`;
  const modal = openModal(t(lang, 'QR Sticker', 'کیو آر اسٹیکر'), body, foot);
  modal?.querySelector('#stk-close')?.addEventListener('click', closeModal);
  modal?.querySelector('#stk-print')?.addEventListener('click', () => onPrint());
}
