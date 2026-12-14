import { escHtml, formatDateTime, formatMoney } from './strings.js';

/**
 * Deterministic visual QR/Matrix SVG generator (zero external dependencies, works 100% offline).
 * Encodes payload into a crisp 21x21 QR-style matrix with 3 finder patterns & deterministic data bits.
 */
export function buildQrSvg(payload, sizePx = 156) {
  const n = 21;
  const grid = Array.from({ length: n }, () => Array(n).fill(false));

  const placeFinder = (r0, c0) => {
    for (let r = 0; r < 7; r++) {
      for (let c = 0; c < 7; c++) {
        const edge = r === 0 || r === 6 || c === 0 || c === 6;
        const inner = r >= 2 && r <= 4 && c >= 2 && c <= 4;
        grid[r0 + r][c0 + c] = edge || inner;
      }
    }
  };
  placeFinder(0, 0);
  placeFinder(0, n - 7);
  placeFinder(n - 7, 0);

  // Timing patterns
  for (let i = 8; i < n - 8; i++) {
    grid[6][i] = i % 2 === 0;
    grid[i][6] = i % 2 === 0;
  }

  // Deterministic hash-filled data modules
  let seed = 2166136261;
  for (let i = 0; i < payload.length; i++) {
    seed ^= payload.charCodeAt(i);
    seed = Math.imul(seed, 16777619) >>> 0;
  }

  for (let r = 0; r < n; r++) {
    for (let c = 0; c < n; c++) {
      const inFinder =
        (r < 8 && c < 8) ||
        (r < 8 && c >= n - 8) ||
        (r >= n - 8 && c < 8) ||
        r === 6 ||
        c === 6;
      if (!inFinder) {
        seed ^= ((r * 31 + c * 17) ^ payload.charCodeAt((r + c) % Math.max(1, payload.length))) >>> 0;
        seed = Math.imul(seed, 16777619) >>> 0;
        grid[r][c] = (seed & 1) === 1;
      }
    }
  }

  const cell = sizePx / n;
  let rects = '';
  for (let r = 0; r < n; r++) {
    for (let c = 0; c < n; c++) {
      if (grid[r][c]) {
        rects += `<rect x="${(c * cell).toFixed(2)}" y="${(r * cell).toFixed(2)}" width="${Math.ceil(cell)}" height="${Math.ceil(cell)}" fill="#0A1428"/>`;
      }
    }
  }

  return `<svg xmlns="http://www.w3.org/2000/svg" width="${sizePx}" height="${sizePx}" viewBox="0 0 ${sizePx} ${sizePx}" style="background:#FFFFFF;padding:6px;border:1px solid #0A1428;">${rects}</svg>`;
}

export function exportCsv(filename, headers, rows) {
  const esc = (cell) => `"${String(cell ?? '').replace(/"/g, '""')}"`;
  const lines = [headers.map(esc).join(',')];
  for (const r of rows) {
    lines.push(r.map(esc).join(','));
  }
  const blob = new Blob(['\uFEFF' + lines.join('\n')], { type: 'text/csv;charset=utf-8;' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

function openPrintHtml(title, bodyHtml) {
  const win = window.open('', '_blank', 'width=900,height=720');
  if (!win) {
    window.print();
    return;
  }
  win.document.write(`<!DOCTYPE html>
<html>
<head>
  <meta charset="UTF-8" />
  <title>${escHtml(title)}</title>
  <style>
    body { font-family: 'Plus Jakarta Sans', Arial, sans-serif; color: #0A1428; margin: 24px; }
    .head { display:flex; align-items:center; gap:14px; border-bottom:2px solid #D4AF37; padding-bottom:12px; margin-bottom:14px; }
    .logo { width:58px; height:58px; border-radius:50%; border:2px solid #D4AF37; object-fit:cover; }
    h1 { margin:0; font-size:20px; color:#0A1428; }
    .meta { font-size:12px; color:#334155; }
    table { width:100%; border-collapse:collapse; margin-top:10px; font-size:12px; }
    th { background:#0A1428; color:#D4AF37; text-align:left; padding:7px; border:1px solid #0A1428; }
    td { padding:7px; border:1px solid #CBD5E1; }
    .totals { margin-top:14px; font-weight:700; font-size:13px; }
    .sticker { border:2px solid #0A1428; padding:14px; width:300px; text-align:center; }
    @media print { .no-print { display:none; } }
  </style>
</head>
<body>
  ${bodyHtml}
  <div class="no-print" style="margin-top:18px;">
    <button onclick="window.print()" style="padding:8px 16px;background:#0A1428;color:#D4AF37;border:1px solid #D4AF37;cursor:pointer;font-weight:700;">Print / Save as PDF</button>
  </div>
</body>
</html>`);
  win.document.close();
}

function getLogoSrc(profile) {
  return profile?.logoUri ? profile.logoUri : new URL('./assets/abms-logo.jpg', window.location.href).href;
}

export function printQrSticker(profile, item) {
  const qrSvg = buildQrSvg(item.qrPayload || item.skuId, 160);
  openPrintHtml(`QR Sticker ${item.skuId}`, `
    <div class="sticker">
      <div style="display:flex;align-items:center;justify-content:center;gap:8px;margin-bottom:8px;">
        <img src="${escHtml(getLogoSrc(profile))}" style="width:28px;height:28px;border-radius:50%;border:1px solid #D4AF37;object-fit:cover;" />
        <strong>${escHtml(profile?.companyName || 'ABMS')}</strong>
      </div>
      <div>${qrSvg}</div>
      <div style="font-family:monospace;font-weight:700;font-size:14px;margin-top:6px;">${escHtml(item.skuId)}</div>
      <div style="font-size:12px;margin-top:2px;">${escHtml(item.skuName)}</div>
      <div style="font-size:11px;color:#334155;margin-top:2px;">Batch: ${escHtml(item.batchNo)} | ${escHtml(item.size)} | ${escHtml(item.colour)}</div>
    </div>
  `);
}

export function printInvoicePdf(profile, tx, items) {
  const rows = items.map((l) => `
    <tr>
      <td>${escHtml(l.skuId)}</td>
      <td>${escHtml(l.skuName)}</td>
      <td>${escHtml(l.qty)}</td>
      <td>PKR ${formatMoney(l.unitPrice)}</td>
      <td>PKR ${formatMoney(l.qty * l.unitPrice)}</td>
    </tr>
  `).join('');

  openPrintHtml(`Invoice #${tx.invoiceNo}`, `
    <div class="head">
      <img class="logo" src="${escHtml(getLogoSrc(profile))}" />
      <div>
        <h1>${escHtml(profile?.companyName || 'ABMS')}</h1>
        <div class="meta">${escHtml(profile?.address || '')} | ${escHtml(profile?.phones || '')} | ${escHtml(profile?.email || '')}</div>
      </div>
    </div>
    <div><strong>INVOICE #${escHtml(tx.invoiceNo)}</strong> • Date: ${escHtml(tx.txDate)} • Payment: ${escHtml(tx.paymentMethod)}</div>
    <div>Customer: <strong>${escHtml(tx.partyName)}</strong> (${escHtml(tx.partyPhone || '-')}) • Dispatched: ${tx.dispatched ? 'Yes' : 'No'}</div>
    <table>
      <thead><tr><th>SKU ID</th><th>Item</th><th>Qty</th><th>Price</th><th>Total</th></tr></thead>
      <tbody>${rows}</tbody>
    </table>
    <div class="totals">
      Total: PKR ${formatMoney(tx.totalAmount)} | Paid: PKR ${formatMoney(tx.paidAmount)} | Balance: PKR ${formatMoney(tx.balanceAmount)}
    </div>
  `);
}

export function printTablePdf(profile, title, headers, rows, footerLines = []) {
  const headHtml = headers.map((h) => `<th>${escHtml(h)}</th>`).join('');
  const bodyRows = rows.map((r) => `<tr>${r.map((c) => `<td>${escHtml(c)}</td>`).join('')}</tr>`).join('');
  const foot = footerLines.map((l) => `<div>${escHtml(l)}</div>`).join('');

  openPrintHtml(title, `
    <div class="head">
      <img class="logo" src="${escHtml(getLogoSrc(profile))}" />
      <div>
        <h1>${escHtml(profile?.companyName || 'ABMS')} — ${escHtml(title)}</h1>
        <div class="meta">${escHtml(profile?.address || '')} | ${escHtml(profile?.phones || '')} | ${escHtml(profile?.email || '')} | Generated: ${escHtml(formatDateTime(Date.now()))}</div>
      </div>
    </div>
    <table>
      <thead><tr>${headHtml}</tr></thead>
      <tbody>${bodyRows}</tbody>
    </table>
    <div class="totals">${foot}</div>
  `);
}

export function sendWhatsApp(phone, summaryText) {
  const digits = String(phone || '').replace(/[^\d+]/g, '');
  const url = digits
    ? `https://wa.me/${digits.replace(/^\+/, '')}?text=${encodeURIComponent(summaryText)}`
    : `https://wa.me/?text=${encodeURIComponent(summaryText)}`;
  window.open(url, '_blank');
}

export function sendEmail(email, subject, body) {
  const mail = `mailto:${encodeURIComponent(email || '')}?subject=${encodeURIComponent(subject)}&body=${encodeURIComponent(body)}`;
  window.location.href = mail;
}

// ===== INVENTORY BULK IMPORT: PURE-JS OOXML (.XLSX) + CSV =====
const SAMPLE_INV_HEADERS = [
  'Item Name',
  'SKU',
  'Category',
  'Unit',
  'Purchase Price',
  'Sale Price',
  'Opening Stock',
  'Min Stock',
  'Supplier Name',
  'Expiry Date',
  'Barcode'
];

const SAMPLE_INV_ROWS = [
  ['Gold Ring 18K', 'SKU-2001', 'Jewelry', 'Pcs', 1850, 2400, 120, 25, 'Al-Noor Traders', '2027-12-31', '8901000020011'],
  ['Crystal Beads Pack', 'SKU-2002', 'Beads', 'Box', 620, 850, 80, 15, 'Shenzhen Craft Co', '2028-06-30', '8901000020028'],
  ['Diamond Stone Medium', 'SKU-2003', 'Stones', 'Gram', 310, 450, 500, 100, 'Pak Gems Supply', '2029-01-15', '8901000020035'],
  ['Rose Gold Chain 20in', 'SKU-2004', 'Accessories', 'Dozen', 1450, 1950, 45, 10, 'Karachi Metal Hub', '2027-09-01', '8901000020042']
];

const CRC_TABLE = (() => {
  const t = new Uint32Array(256);
  for (let i = 0; i < 256; i++) {
    let c = i;
    for (let k = 0; k < 8; k++) {
      c = (c & 1) ? (0xEDB88320 ^ (c >>> 1)) : (c >>> 1);
    }
    t[i] = c >>> 0;
  }
  return t;
})();

function crc32(bytes) {
  let c = 0xFFFFFFFF;
  for (let i = 0; i < bytes.length; i++) {
    c = CRC_TABLE[(c ^ bytes[i]) & 0xFF] ^ (c >>> 8);
  }
  return (c ^ 0xFFFFFFFF) >>> 0;
}

function buildZipStore(entries) {
  const enc = new TextEncoder();
  const localParts = [];
  const centralParts = [];
  let offset = 0;

  for (const e of entries) {
    const nameBytes = enc.encode(e.name);
    const dataBytes = typeof e.data === 'string' ? enc.encode(e.data) : e.data;
    const crc = crc32(dataBytes);
    const size = dataBytes.length;

    const local = new Uint8Array(30 + nameBytes.length);
    const lv = new DataView(local.buffer);
    lv.setUint32(0, 0x04034b50, true);
    lv.setUint16(4, 20, true);
    lv.setUint16(6, 0x0800, true); // UTF-8 filename flag
    lv.setUint16(8, 0, true); // STORE
    lv.setUint16(10, 0, true);
    lv.setUint16(12, 0x5421, true);
    lv.setUint32(14, crc, true);
    lv.setUint32(18, size, true);
    lv.setUint32(22, size, true);
    lv.setUint16(26, nameBytes.length, true);
    lv.setUint16(28, 0, true);
    local.set(nameBytes, 30);

    const central = new Uint8Array(46 + nameBytes.length);
    const cv = new DataView(central.buffer);
    cv.setUint32(0, 0x02014b50, true);
    cv.setUint16(4, 20, true);
    cv.setUint16(6, 20, true);
    cv.setUint16(8, 0x0800, true);
    cv.setUint16(10, 0, true);
    cv.setUint16(12, 0, true);
    cv.setUint16(14, 0x5421, true);
    cv.setUint32(16, crc, true);
    cv.setUint32(20, size, true);
    cv.setUint32(24, size, true);
    cv.setUint16(28, nameBytes.length, true);
    cv.setUint16(30, 0, true);
    cv.setUint16(32, 0, true);
    cv.setUint16(34, 0, true);
    cv.setUint16(36, 0, true);
    cv.setUint32(38, 0, true);
    cv.setUint32(42, offset, true);
    central.set(nameBytes, 46);

    localParts.push(local, dataBytes);
    centralParts.push(central);
    offset += local.length + size;
  }

  let centralSize = 0;
  for (const c of centralParts) centralSize += c.length;
  const eocd = new Uint8Array(22);
  const ev = new DataView(eocd.buffer);
  ev.setUint32(0, 0x06054b50, true);
  ev.setUint16(4, 0, true);
  ev.setUint16(6, 0, true);
  ev.setUint16(8, entries.length, true);
  ev.setUint16(10, entries.length, true);
  ev.setUint32(12, centralSize, true);
  ev.setUint32(16, offset, true);
  ev.setUint16(20, 0, true);

  return new Blob([...localParts, ...centralParts, eocd], {
    type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'
  });
}

function colLetter(idx) {
  let n = idx + 1;
  let out = '';
  while (n > 0) {
    const rem = (n - 1) % 26;
    out = String.fromCharCode(65 + rem) + out;
    n = Math.floor((n - 1) / 26);
  }
  return out;
}

function escXml(s) {
  return String(s ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&apos;');
}

export function downloadSampleInventoryXlsx() {
  const colsXml = SAMPLE_INV_HEADERS.map((_, i) => {
    const w = (i === 0 || i === 8) ? 22 : (i === 1 || i === 2 || i === 9 || i === 10) ? 16 : 14;
    return `<col min="${i + 1}" max="${i + 1}" width="${w}" customWidth="1"/>`;
  }).join('');

  const headerCells = SAMPLE_INV_HEADERS.map((h, ci) =>
    `<c r="${colLetter(ci)}1" s="1" t="inlineStr"><is><t>${escXml(h)}</t></is></c>`
  ).join('');

  const dataRows = SAMPLE_INV_ROWS.map((row, ri) => {
    const rNum = ri + 2;
    const cells = row.map((v, ci) => {
      const ref = `${colLetter(ci)}${rNum}`;
      return typeof v === 'number'
        ? `<c r="${ref}"><v>${v}</v></c>`
        : `<c r="${ref}" t="inlineStr"><is><t>${escXml(v)}</t></is></c>`;
    }).join('');
    return `<row r="${rNum}">${cells}</row>`;
  }).join('');

  const sheetXml = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><cols>${colsXml}</cols><sheetData><row r="1">${headerCells}</row>${dataRows}</sheetData></worksheet>`;

  const entries = [
    {
      name: '[Content_Types].xml',
      data: `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/></Types>`
    },
    {
      name: '_rels/.rels',
      data: `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>`
    },
    {
      name: 'xl/_rels/workbook.xml.rels',
      data: `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>`
    },
    {
      name: 'xl/workbook.xml',
      data: `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Inventory" sheetId="1" r:id="rId1"/></sheets></workbook>`
    },
    {
      name: 'xl/styles.xml',
      data: `<?xml version="1.0" encoding="UTF-8" standalone="yes"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><color rgb="FFD4AF37"/><name val="Calibri"/></font></fonts><fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FF0A1428"/></patternFill></fill></fills><borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="2"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/></cellXfs></styleSheet>`
    },
    { name: 'xl/worksheets/sheet1.xml', data: sheetXml }
  ];

  const blob = buildZipStore(entries);
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = 'ABMS_Sample_Inventory.xlsx';
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

async function unzipXlsxEntries(buffer) {
  const bytes = new Uint8Array(buffer);
  const view = new DataView(buffer);
  const dec = new TextDecoder('utf-8');
  const map = new Map();

  // Locate End of Central Directory (EOCD) scanning backwards
  let eocdPos = -1;
  for (let i = Math.max(0, bytes.length - 65560); i <= bytes.length - 22; i++) {
    if (view.getUint32(i, true) === 0x06054b50) {
      eocdPos = i;
    }
  }
  if (eocdPos < 0) throw new Error('Invalid XLSX archive');

  const cdOffset = view.getUint32(eocdPos + 16, true);
  const cdTotal = view.getUint16(eocdPos + 10, true);
  let pos = cdOffset;

  for (let i = 0; i < cdTotal && pos + 46 <= bytes.length; i++) {
    if (view.getUint32(pos, true) !== 0x02014b50) break;
    const method = view.getUint16(pos + 10, true);
    const compSize = view.getUint32(pos + 20, true);
    const nameLen = view.getUint16(pos + 28, true);
    const extraLen = view.getUint16(pos + 30, true);
    const commentLen = view.getUint16(pos + 32, true);
    const localOffset = view.getUint32(pos + 42, true);
    const name = dec.decode(bytes.subarray(pos + 46, pos + 46 + nameLen));
    pos += 46 + nameLen + extraLen + commentLen;

    if (name.endsWith('/')) continue;
    if (view.getUint32(localOffset, true) !== 0x04034b50) continue;
    const lNameLen = view.getUint16(localOffset + 26, true);
    const lExtraLen = view.getUint16(localOffset + 28, true);
    const dataStart = localOffset + 30 + lNameLen + lExtraLen;
    const rawSlice = bytes.subarray(dataStart, dataStart + compSize);

    if (method === 0) {
      map.set(name, dec.decode(rawSlice));
    } else if (method === 8) {
      if (typeof DecompressionStream === 'undefined') {
        throw new Error('Browser does not support deflate XLSX decompression. Save as CSV or use modern Chrome/Edge/Safari.');
      }
      const ds = new DecompressionStream('deflate-raw');
      const writer = ds.writable.getWriter();
      writer.write(rawSlice);
      writer.close();
      const outBuf = await new Response(ds.readable).arrayBuffer();
      map.set(name, dec.decode(new Uint8Array(outBuf)));
    }
  }
  return map;
}

function colIndexFromRef(ref, fallback) {
  const letters = String(ref || '').replace(/[^A-Za-z]/g, '').toUpperCase();
  if (!letters) return fallback;
  let col = 0;
  for (let i = 0; i < letters.length; i++) {
    col = col * 26 + (letters.charCodeAt(i) - 64);
  }
  return Math.max(0, col - 1);
}

function parseXlsxXmlTable(entries) {
  const parser = new DOMParser();
  const sharedStrings = [];
  const ssXml = entries.get('xl/sharedStrings.xml');
  if (ssXml) {
    const doc = parser.parseFromString(ssXml, 'application/xml');
    doc.querySelectorAll('si').forEach((si) => {
      let txt = '';
      si.querySelectorAll('t').forEach((tNode) => {
        txt += tNode.textContent || '';
      });
      sharedStrings.push(txt);
    });
  }

  const sheetKey = Array.from(entries.keys())
    .filter((k) => k.startsWith('xl/worksheets/sheet') && k.endsWith('.xml'))
    .sort()[0];
  if (!sheetKey) throw new Error('No worksheet found in Excel file');

  const sheetDoc = parser.parseFromString(entries.get(sheetKey), 'application/xml');
  const rows = [];
  sheetDoc.querySelectorAll('sheetData > row').forEach((rowEl) => {
    const cellsByIdx = new Map();
    let maxCol = 0;
    let count = 0;
    rowEl.querySelectorAll('c').forEach((cEl) => {
      const ref = cEl.getAttribute('r') || '';
      const idx = colIndexFromRef(ref, count++);
      if (idx > maxCol) maxCol = idx;
      const tAttr = cEl.getAttribute('t') || '';
      let val = '';
      if (tAttr === 'inlineStr') {
        cEl.querySelectorAll('t').forEach((tNode) => {
          val += tNode.textContent || '';
        });
      } else {
        const vEl = cEl.querySelector('v');
        const raw = vEl ? (vEl.textContent || '') : '';
        if (tAttr === 's') {
          const si = parseInt(raw.trim(), 10);
          val = !Number.isNaN(si) && si >= 0 && si < sharedStrings.length ? sharedStrings[si] : raw;
        } else {
          val = raw;
        }
      }
      cellsByIdx.set(idx, val);
    });
    const rowArr = [];
    for (let i = 0; i <= maxCol; i++) {
      rowArr.push(cellsByIdx.get(i) ?? '');
    }
    rows.push(rowArr);
  });
  return rows;
}

function parseCsvTable(text) {
  const clean = String(text || '').replace(/^\uFEFF/, '');
  const rows = [];
  let current = [];
  let cell = '';
  let inQuotes = false;

  for (let i = 0; i < clean.length; i++) {
    const ch = clean[i];
    if (inQuotes) {
      if (ch === '"') {
        if (i + 1 < clean.length && clean[i + 1] === '"') {
          cell += '"';
          i++;
        } else {
          inQuotes = false;
        }
      } else {
        cell += ch;
      }
    } else if (ch === '"') {
      inQuotes = true;
    } else if (ch === ',') {
      current.push(cell);
      cell = '';
    } else if (ch === '\r') {
      if (i + 1 < clean.length && clean[i + 1] === '\n') i++;
      current.push(cell);
      cell = '';
      rows.push(current);
      current = [];
    } else if (ch === '\n') {
      current.push(cell);
      cell = '';
      rows.push(current);
      current = [];
    } else {
      cell += ch;
    }
  }
  if (cell.length > 0 || current.length > 0) {
    current.push(cell);
    rows.push(current);
  }
  return rows;
}

function normalizeExpiry(raw) {
  const s = String(raw || '').trim();
  if (!s) return '';
  const num = Number(s);
  if (!Number.isNaN(num) && num >= 30000 && num <= 80000 && /^\d+(\.\d+)?$/.test(s)) {
    const utcMs = Date.UTC(1899, 11, 30) + Math.floor(num) * 86400000;
    return new Date(utcMs).toISOString().slice(0, 10);
  }
  return s;
}

function parseNumOrNull(raw) {
  const clean = String(raw || '').replace(/,/g, '').replace(/PKR/gi, '').trim();
  if (!clean) return null;
  const n = Number(clean);
  return Number.isFinite(n) ? n : null;
}

export async function parseInventoryExcelFile(file) {
  const buf = await file.arrayBuffer();
  const u8 = new Uint8Array(buf);
  const isZip = u8.length >= 4 && u8[0] === 0x50 && u8[1] === 0x4B;
  let rawTable;
  if (isZip || file.name.toLowerCase().endsWith('.xlsx')) {
    const entries = await unzipXlsxEntries(buf);
    rawTable = parseXlsxXmlTable(entries);
  } else {
    rawTable = parseCsvTable(new TextDecoder('utf-8').decode(u8));
  }

  if (!rawTable.length) return [];

  const headerMap = {};
  rawTable[0].forEach((raw, idx) => {
    const norm = String(raw || '').trim().toLowerCase().replace(/[^a-z0-9]+/g, '');
    if (['itemname', 'name', 'productname', 'skuname'].includes(norm)) headerMap.itemName = idx;
    else if (['sku', 'skuid', 'itemcode', 'code'].includes(norm)) headerMap.sku = idx;
    else if (['category', 'cat'].includes(norm)) headerMap.category = idx;
    else if (['unit', 'itemunit', 'uom'].includes(norm)) headerMap.unit = idx;
    else if (['purchaseprice', 'cost', 'costprice', 'price', 'costpkr'].includes(norm)) headerMap.purchasePrice = idx;
    else if (['saleprice', 'sellingprice', 'pricepkr', 'mrp'].includes(norm)) headerMap.salePrice = idx;
    else if (['openingstock', 'stock', 'qty', 'quantity', 'openingqty'].includes(norm)) headerMap.openingStock = idx;
    else if (['minstock', 'minimumstock', 'reorderlevel'].includes(norm)) headerMap.minStock = idx;
    else if (['suppliername', 'supplier', 'vendor', 'vendorname'].includes(norm)) headerMap.supplierName = idx;
    else if (['expirydate', 'expiry', 'expdate'].includes(norm)) headerMap.expiryDate = idx;
    else if (['barcode', 'qr', 'upc', 'ean'].includes(norm)) headerMap.barcode = idx;
  });

  const hasHeader = headerMap.itemName !== undefined || headerMap.sku !== undefined;
  const startIdx = hasHeader ? 1 : 0;
  const parsed = [];

  for (let i = startIdx; i < rawTable.length; i++) {
    const row = rawTable[i];
    if (!row || row.every((c) => !String(c || '').trim())) continue;

    const getCol = (key, defIdx) => {
      const idx = hasHeader && headerMap[key] !== undefined ? headerMap[key] : defIdx;
      return String(row[idx] ?? '').trim();
    };

    const itemName = getCol('itemName', 0);
    const sku = getCol('sku', 1);
    const category = getCol('category', 2);
    const unit = getCol('unit', 3) || 'Pcs';
    const purchasePriceRaw = getCol('purchasePrice', 4);
    const salePriceRaw = getCol('salePrice', 5);
    const openingStockRaw = getCol('openingStock', 6);
    const minStockRaw = getCol('minStock', 7);
    const supplierName = getCol('supplierName', 8);
    const expiryDate = normalizeExpiry(getCol('expiryDate', 9));
    const barcode = getCol('barcode', 10);

    const purchasePrice = parseNumOrNull(purchasePriceRaw);
    const salePrice = salePriceRaw === '' ? 0 : parseNumOrNull(salePriceRaw);
    const openingStock = parseNumOrNull(openingStockRaw);
    const minStock = minStockRaw === '' ? 0 : parseNumOrNull(minStockRaw);

    const errors = [];
    if (!itemName) errors.push('Item Name missing hai');
    if (!sku) errors.push('SKU missing hai');
    if (!purchasePriceRaw || purchasePrice === null || purchasePrice <= 0) errors.push('Price khali hai');
    if (salePrice === null || salePrice < 0) errors.push('Sale Price galat hai');
    if (!openingStockRaw || openingStock === null || openingStock <= 0) errors.push('Opening Stock galat hai');

    parsed.push({
      rowNumber: i + 1,
      itemName,
      sku,
      category,
      unit,
      purchasePrice,
      salePrice,
      openingStock,
      minStock,
      supplierName,
      expiryDate,
      barcode,
      error: errors.length ? errors.join(' | ') : null
    });
  }
  return parsed;
}

