export const APP_SCREENS = [
  { code: 'DASHBOARD', en: 'Dashboard', ur: 'ڈیش بورڈ' },
  { code: 'SALE', en: 'Sale', ur: 'فروخت' },
  { code: 'PURCHASE', en: 'Purchase', ur: 'خریداری' },
  { code: 'INVENTORY', en: 'Inventory', ur: 'اسٹاک' },
  { code: 'SHIPMENTS', en: 'Shipments', ur: 'شپمنٹس' },
  { code: 'REPORTS', en: 'Reports', ur: 'رپورٹس' },
  { code: 'CHAT', en: 'Chat', ur: 'چیٹ' },
  { code: 'DIRECTORY', en: 'Directory', ur: 'ڈائریکٹری' },
  { code: 'DAILY_CLOSING', en: 'Daily Closing', ur: 'ڈیلی کلوزنگ' },
  { code: 'SETTINGS', en: 'Settings', ur: 'سیٹنگز' }
];

export const REPORT_TYPES = [
  { num: 1, code: 'R1_SALE', en: '1. Sale Report', ur: '1. سیل رپورٹ' },
  { num: 2, code: 'R2_PURCHASE', en: '2. Purchase Report', ur: '2. خریداری رپورٹ' },
  { num: 3, code: 'R3_STOCK', en: '3. Stock Report', ur: '3. اسٹاک رپورٹ' },
  { num: 4, code: 'R4_PROFIT', en: '4. Profit Report', ur: '4. منافع رپورٹ' },
  { num: 5, code: 'R5_SHIPMENT', en: '5. Shipment Report', ur: '5. شپمنٹ رپورٹ' },
  { num: 6, code: 'R6_PAYMENT_DUE', en: '6. Payment Due', ur: '6. واجب الادا رقم' },
  { num: 7, code: 'R7_VENDOR_LEDGER', en: '7. Vendor Balance Ledger', ur: '7. سپلائر لیجر' },
  { num: 8, code: 'R8_CUSTOMER_LEDGER', en: '8. Customer Balance Ledger', ur: '8. کسٹمر لیجر' },
  { num: 9, code: 'R9_ITEM_POSTMORTEM', en: '9. Item Postmortem', ur: '9. آئٹم پوسٹ مارٹم' },
  { num: 10, code: 'R10_DISPATCH', en: '10. Invoice Dispatched / Not Dispatched', ur: '10. انوائس ڈسپیچ' },
  { num: 11, code: 'R11_EXPENSE', en: '11. Extra Expense', ur: '11. اضافی اخراجات' },
  { num: 12, code: 'R12_CARRY', en: '12. Carry Report', ur: '12. کیری رپورٹ' },
  { num: 13, code: 'R13_BANK', en: '13. Bank & Digital Report', ur: '13. بینک اور ڈیجیٹل رپورٹ' }
];

export const MASTER_DATA_TYPES = [
  { code: 'CATEGORY', en: 'Category', ur: 'کیٹیگری' },
  { code: 'SUB_CATEGORY', en: 'Sub Category', ur: 'سب کیٹیگری' },
  { code: 'ITEM_UNIT', en: 'Item Unit', ur: 'یونٹ' },
  { code: 'COLOUR', en: 'Colour', ur: 'رنگ' },
  { code: 'SIZE', en: 'Size', ur: 'سائز' },
  { code: 'SHAPE', en: 'Shape', ur: 'شکل' },
  { code: 'ONE_TP', en: '1TP', ur: '1TP' },
  { code: 'SUPPLIER', en: 'Supplier', ur: 'سپلائر' },
  { code: 'SHIPMENT_MODE', en: 'Shipment Mode', ur: 'شپمنٹ موڈ' }
];

export const PAYMENT_METHODS = [
  { code: 'CASH', en: 'Cash', ur: 'نقد' },
  { code: 'BANK', en: 'Bank', ur: 'بینک' },
  { code: 'JAZZCASH', en: 'JazzCash', ur: 'جاز کیش' },
  { code: 'EASYPAISA', en: 'EasyPaisa', ur: 'ایزی پیسہ' }
];

export function t(lang, en, ur) {
  return lang === 'UR' ? ur : en;
}

export function todayIsoPkt() {
  try {
    const fmt = new Intl.DateTimeFormat('en-CA', {
      timeZone: 'Asia/Karachi',
      year: 'numeric',
      month: '2-digit',
      day: '2-digit'
    });
    return fmt.format(new Date());
  } catch {
    return new Date().toISOString().slice(0, 10);
  }
}

export function calculateShipmentDays(shipmentDateIso) {
  if (!shipmentDateIso) return 1;
  const todayStr = todayIsoPkt();
  const s = new Date(`${shipmentDateIso.trim()}T00:00:00Z`);
  const n = new Date(`${todayStr}T00:00:00Z`);
  if (Number.isNaN(s.getTime()) || Number.isNaN(n.getTime())) return 1;
  const diff = Math.floor((n.getTime() - s.getTime()) / 86400000);
  return Math.max(1, diff + 1);
}

export function formatMoney(val) {
  const num = Number(val || 0);
  return num.toLocaleString('en-US', { minimumFractionDigits: 0, maximumFractionDigits: 2 });
}

export function formatDateTime(millis) {
  if (!millis) return '-';
  try {
    return new Intl.DateTimeFormat('en-GB', {
      timeZone: 'Asia/Karachi',
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      hour12: false
    }).format(new Date(millis));
  } catch {
    return new Date(millis).toISOString().slice(0, 16).replace('T', ' ');
  }
}

export const OWNER_ID = 'emp_ahmer';
export const OWNER_EMAIL = 'ahmer.iqbal.khan@gmail.com';
export const OWNER_CODE = 'ABMS-AHMER-4829';
export const OWNER_NAME = 'Ahmer';
export const OWNER_PASSWORD_SHA256 = '2fa20227808708eaeec704ff49a92bbec545ca6054048221be8078038a2ed195';

const SHA256_K = [
  0x428a2f98, 0x71374491, 0xb5c0fbcf, 0xe9b5dba5, 0x3956c25b, 0x59f111f1, 0x923f82a4, 0xab1c5ed5,
  0xd807aa98, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, 0x80deb1fe, 0x9bdc06a7, 0xc19bf174,
  0xe49b69c1, 0xefbe4786, 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
  0x983e5152, 0xa831c66d, 0xb00327c8, 0xbf597fc7, 0xc6e00bf3, 0xd5a79147, 0x06ca6351, 0x14292967,
  0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13, 0x650a7354, 0x766a0abb, 0x81c2c92e, 0x92722c85,
  0xa2bfe8a1, 0xa81a664b, 0xc24b8b70, 0xc76c51a3, 0xd192e819, 0xd6990624, 0xf40e3585, 0x106aa070,
  0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
  0x748f82ee, 0x78a5636f, 0x84c87814, 0x8cc70208, 0x90befffa, 0xa4506ceb, 0xbef9a3f7, 0xc67178f2
];

export function sha256Hex(str) {
  const bytes = new TextEncoder().encode(String(str ?? ''));
  const bitLen = bytes.length * 8;
  const paddedLen = Math.ceil((bytes.length + 9) / 64) * 64;
  const buf = new Uint8Array(paddedLen);
  buf.set(bytes);
  buf[bytes.length] = 0x80;
  const view = new DataView(buf.buffer);
  view.setUint32(paddedLen - 8, Math.floor(bitLen / 0x100000000), false);
  view.setUint32(paddedLen - 4, bitLen >>> 0, false);

  let h0 = 0x6a09e667;
  let h1 = 0xbb67ae85;
  let h2 = 0x3c6ef372;
  let h3 = 0xa54ff53a;
  let h4 = 0x510e527f;
  let h5 = 0x9b05688c;
  let h6 = 0x1f83d9ab;
  let h7 = 0x5be0cd19;

  const w = new Int32Array(64);
  const rotr = (x, n) => (x >>> n) | (x << (32 - n));

  for (let offset = 0; offset < paddedLen; offset += 64) {
    for (let i = 0; i < 16; i++) w[i] = view.getInt32(offset + i * 4, false);
    for (let i = 16; i < 64; i++) {
      const s0 = rotr(w[i - 15], 7) ^ rotr(w[i - 15], 18) ^ (w[i - 15] >>> 3);
      const s1 = rotr(w[i - 2], 17) ^ rotr(w[i - 2], 19) ^ (w[i - 2] >>> 10);
      w[i] = (w[i - 16] + s0 + w[i - 7] + s1) | 0;
    }

    let a = h0; let b = h1; let c = h2; let d = h3;
    let e = h4; let f = h5; let g = h6; let h = h7;

    for (let i = 0; i < 64; i++) {
      const S1 = rotr(e, 6) ^ rotr(e, 11) ^ rotr(e, 25);
      const ch = (e & f) ^ (~e & g);
      const temp1 = (h + S1 + ch + SHA256_K[i] + w[i]) | 0;
      const S0 = rotr(a, 2) ^ rotr(a, 13) ^ rotr(a, 22);
      const maj = (a & b) ^ (a & c) ^ (b & c);
      const temp2 = (S0 + maj) | 0;

      h = g; g = f; f = e; e = (d + temp1) | 0;
      d = c; c = b; b = a; a = (temp1 + temp2) | 0;
    }

    h0 = (h0 + a) | 0; h1 = (h1 + b) | 0; h2 = (h2 + c) | 0; h3 = (h3 + d) | 0;
    h4 = (h4 + e) | 0; h5 = (h5 + f) | 0; h6 = (h6 + g) | 0; h7 = (h7 + h) | 0;
  }

  return [h0, h1, h2, h3, h4, h5, h6, h7]
    .map((n) => (n >>> 0).toString(16).padStart(8, '0'))
    .join('');
}

export function escHtml(str) {
  return String(str ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

export const MANUAL_SECTIONS = [
  {
    id: 'login',
    screenKey: 'LOGIN',
    titleEn: '1. Login & Role Access',
    titleUr: '1. لاگ ان اور رسائی',
    keywords: 'login password email code abms employee how to sign in لاگ ان پاس ورڈ',
    summaryEn: 'Sign in with your Email / User ID and Password to unlock ABMS screens according to your assigned role.',
    summaryUr: 'اپنی ای میل / یوزر آئی ڈی اور پاس ورڈ سے لاگ ان کریں تاکہ آپ کے رول کے مطابق اختیارات کھل سکیں۔',
    stepsEn: [
      'Enter your Email / User ID and Password to unlock ABMS.',
      'User Manual opens anytime as a help guide while ABMS screens stay locked.',
      'Connect Google Cloud Sync for automatic APK <-> Web updates.'
    ],
    stepsUr: [
      'ABMS کھولنے کے لیے اپنی ای میل / یوزر آئی ڈی اور پاس ورڈ درج کریں۔',
      'یوزر مینول کسی بھی وقت کھولا جا سکتا ہے جبکہ تمام اسکرینز لاک رہتی ہیں۔',
      'ویب اور اے پی کے سنک کے لیے گوگل کلاؤڈ سنک جوڑیں۔'
    ],
    nodesEn: ['ABMS Logo', 'Email / User ID', 'Password', 'Dashboard'],
    nodesUr: ['ABMS لوگو', 'ای میل / یوزر آئی ڈی', 'پاس ورڈ', 'ڈیش بورڈ']
  },
  {
    id: 'dashboard',
    screenKey: 'DASHBOARD',
    titleEn: '2. Dashboard Overview',
    titleUr: '2. ڈیش بورڈ کا جائزہ',
    keywords: 'dashboard pending dispatched important kaam low stock qr ڈیش بورڈ بقایا ڈسپیچ اہم کام',
    summaryEn: 'Track Welcome Ahmer + Code ABMS-AHMER-4829, Payment Due alerts, Pending, Not Dispatched, Low Stock, and Important Kaam.',
    summaryUr: 'خوش آمدید احمر، واجب الادا رقم، زیر التواء بل، کم اسٹاک الرٹ اور اہم کام دیکھیں۔',
    stepsEn: [
      'Review alert-highlighted Payment Due and Low Stock rows.',
      'Add daily tasks inside Important Kaam and check off completed items.',
      'Open QR lookup, Sale Flow, Purchase Flow, or Daily Closing in one click.'
    ],
    stepsUr: [
      'واجب الادا رقم اور کم اسٹاک الرٹ کی قطاریں چیک کریں۔',
      'اہم کام میں روزانہ کی یاد دہانی شامل کریں۔',
      'کیو آر، سیل، پرچیز یا ڈیلی کلوزنگ ایک کلک میں کھولیں۔'
    ],
    nodesEn: ['Payment Due', 'Low Stock', 'Important Kaam', 'Quick Flows'],
    nodesUr: ['واجب الادا', 'کم اسٹاک', 'اہم کام', 'فوری بٹن']
  },
  {
    id: 'purchase',
    screenKey: 'PURCHASE',
    titleEn: '3. Purchase & QR Sticker Print',
    titleUr: '3. خریداری اور کیو آر اسٹیکر پرنٹ',
    keywords: 'purchase buy sku qr sticker print 8 fields same rule خریداری نیا آئٹم اسٹیکر',
    summaryEn: 'Search existing stock first; 8 matching attributes block duplicate SKU/QR creation and add quantity only.',
    summaryUr: 'پہلے موجودہ آئٹم تلاش کریں؛ 8 فیلڈز ایک جیسی ہونے پر صرف مقدار شامل ہوگی۔',
    stepsEn: [
      'Use Search to open an existing item exclusively.',
      'Fill Category, Sub, Colour, Size, Shape, 1TP, Unit, Batch, Cent, Price, Qty, Remarks.',
      'Click New Entry to auto-generate SKU + Name + QR, then Print Sticker or Back.'
    ],
    stepsUr: [
      'موجودہ آئٹم کھولنے کے لیے سرچ استعمال کریں۔',
      'کیٹیگری، سب، رنگ، سائز، شکل، 1TP، یونٹ، بیچ، سینٹ، قیمت، مقدار اور ریمارکس بھریں۔',
      'نیا اندراج محفوظ کر کے اسٹیکر پرنٹ کریں یا واپس جائیں۔'
    ],
    nodesEn: ['Search Existing', '8-Field Check', 'Auto SKU + QR', 'Print Sticker'],
    nodesUr: ['تلاش کریں', '8 فیلڈز چیک', 'خودکار کیو آر', 'اسٹیکر پرنٹ']
  },
  {
    id: 'sale',
    screenKey: 'SALE',
    titleEn: '4. Sale, Cart & Return (Wapsi)',
    titleUr: '4. فروخت، کارٹ اور واپسی',
    keywords: 'sale kaise karein sell cart 10% 15% 20% return wapsi سیل کیسے کریں فروخت واپسی',
    summaryEn: 'Filter by 8 attributes, click a row (read-only In Hand), apply Cost + 10%/15%/20%/Custom/Manual, checkout, or process Return.',
    summaryUr: 'فلٹرز سے اسٹاک ڈھونڈیں، لاگت پر منافع فیصد لگائیں، کارٹ مکمل کریں یا واپسی درج کریں۔',
    stepsEn: [
      'Enter keywords across Size, Category, Sub, Color, Shape, 1TP, Unit, Batch and click SEARCH.',
      'Click any row to inspect read-only In Hand and choose pricing (+10%/15%/20%/Custom/Manual).',
      'Add to Cart, choose Customer, Payment Method, Paid amount, and Save + Send Invoice.',
      'Use Return / Wapsi to restore inventory qty and reduce balance.'
    ],
    stepsUr: [
      'فلٹرز میں الفاظ درج کر کے SEARCH دبائیں۔',
      'کسی قطار پر کلک کر کے دستیاب اسٹاک دیکھیں اور قیمت منتخب کریں۔',
      'کارٹ میں شامل کر کے کسٹمر اور ادائیگی کے ساتھ انوائس محفوظ کریں۔',
      'واپسی کے لیے Return بٹن استعمال کریں۔'
    ],
    nodesEn: ['Filter & Search', 'Price % / Manual', 'Cart Checkout', 'Send / Return'],
    nodesUr: ['فلٹر اور تلاش', 'قیمت فیصد', 'کارٹ بل', 'ارسال / واپسی']
  },
  {
    id: 'inventory',
    screenKey: 'INVENTORY',
    titleEn: '5. Inventory & RMB Costing',
    titleUr: '5. انوینٹری اور لاگت کا حساب',
    keywords: 'inventory stock cent rmb ferigd sea air cost pkr اسٹاک سینٹ لاگت',
    summaryEn: 'Single-line table showing Cent RMB totals, single-line Ferigd By Sea/Air, optional RMB->PKR, and Cost PKR.',
    summaryUr: 'سنگل لائن ٹیبل میں RMB سینٹ، فیریگڈ اور PKR لاگت دیکھیں۔',
    stepsEn: [
      'Cent displays Qty x Vendor Rate RMB = Total RMB.',
      'Ferigd stays on one line: e.g. Ferigd 1.80 By Sea or Ferigd 1.65 By Air.',
      'Enter optional RMB to PKR rate to compute Cost PKR immediately.'
    ],
    stepsUr: [
      'سینٹ میں کل RMB رقم خودکار نظر آتی ہے۔',
      'فیریگڈ ایک ہی لائن میں سمندری یا ہوائی موڈ کے ساتھ نظر آتا ہے۔',
      'PKR لاگت کے لیے اختیاری RMB ریٹ درج کریں۔'
    ],
    nodesEn: ['Cent x Qty RMB', 'Ferigd Line', 'RMB -> PKR', 'Export CSV/PDF'],
    nodesUr: ['سینٹ RMB', 'فیریگڈ لائن', 'لاگت PKR', 'ایکسپورٹ']
  },
  {
    id: 'shipments',
    screenKey: 'SHIPMENTS',
    titleEn: '6. Shipments & Party Details',
    titleUr: '6. شپمنٹس اور پارٹی تفصیلات',
    keywords: 'shipments sea air box weight days detail supplier rate amount paid شپمنٹ سمندری ہوائی',
    summaryEn: 'Track Sea & Air shipments with daily Days count, Amount = Weight x Rate, double-entry blocking, and Party Items + Payment History.',
    summaryUr: 'سمندری اور ہوائی شپمنٹس، روزانہ دنوں کی گنتی اور پارٹی آئٹمز دیکھیں۔',
    stepsEn: [
      'Filter All / By Sea / By Air and monitor Top summary totals.',
      'Days updates daily from Today - Shipment Date + 1; Amount = Weight x Rate.',
      'Click Detail on any row to view Party Items and add Payments.'
    ],
    stepsUr: [
      'All / By Sea / By Air فلٹر اور اوپر کل خلاصہ دیکھیں۔',
      'دن روزانہ خودکار اپڈیٹ ہوتے ہیں اور رقم وزن ضرب ریٹ سے بنتی ہے۔',
      'Detail پر کلک کر کے پارٹی آئٹمز اور ادائیگی درج کریں۔'
    ],
    nodesEn: ['Summary Strip', '11-Col Table', 'Days + 1', 'Detail Modal'],
    nodesUr: ['خلاصہ', 'شپمنٹ ٹیبل', 'دن + 1', 'پارٹی تفصیل']
  },
  {
    id: 'reports',
    screenKey: 'REPORTS',
    titleEn: '7. 13 Business Reports & Exports',
    titleUr: '7. 13 کاروباری رپورٹس اور ایکسپورٹ',
    keywords: 'reports profit ledger bank expense carry dispatch postmortem pdf excel رپورٹ منافع لیجر بینک',
    summaryEn: 'Access all 13 Role-Assign controlled reports with Date From-To, Mode, Search, Excel CSV, and Printable PDF export.',
    summaryUr: 'تاریخ اور موڈ فلٹر کے ساتھ 13 مکمل رپورٹس ایکسل اور پی ڈی ایف میں دیکھیں۔',
    stepsEn: [
      'Filter by Date From - To, All / By Sea / By Air, and Search.',
      'Open Customer / Vendor Ledgers and send via WhatsApp, Email, ABMS Chat, or PDF.',
      'Owner controls report visibility per employee in Settings -> Role Assign.'
    ],
    stepsUr: [
      'تاریخ، موڈ اور سرچ فلٹر لگائیں۔',
      'کسٹمر یا سپلائر لیجر واٹس ایپ، ای میل یا چیٹ سے بھیجیں۔',
      'اونر رول اسائن سے ہر ملازم کی رپورٹس طے کرتا ہے۔'
    ],
    nodesEn: ['Date & Mode', '13 Reports', 'Send Ledger', 'CSV & PDF'],
    nodesUr: ['فلٹر', '13 رپورٹس', 'لیجر ارسال', 'ایکسپورٹ']
  },
  {
    id: 'settings',
    screenKey: 'SETTINGS',
    titleEn: '8. Settings, Roles, Master Data & Audit',
    titleUr: '8. سیٹنگز، رولز، ماسٹر ڈیٹا اور آڈٹ',
    keywords: 'settings company profile logo role assign master data backup audit log theme font urdu سیٹنگز لوگو ماسٹر ڈیٹا',
    summaryEn: 'Configure Company Profile & Logo, Light/Dark, Font Size, Role Assign, Master Data, 30-day Backups, and Owner Audit Log.',
    summaryUr: 'کمپنی لوگو، لائٹ/ڈارک، فونٹ سائز، رول اسائن، ماسٹر ڈیٹا اور آڈٹ لاگ منظم کریں۔',
    stepsEn: [
      'A) App Info (ABMS) is locked. B) Edit Company info & upload Company Logo.',
      'C) Owner assigns Edit/Delete/Chat/Screen/Report permissions per employee.',
      'D) Add Master Data values — blocked on case-insensitive duplicates unless Owner overrides.',
      'F) Audit Log is strictly Owner-only.'
    ],
    stepsUr: [
      'A) ایپ معلومات لاک ہیں۔ B) کمپنی پروفائل اور لوگو اپلوڈ کریں۔',
      'C) اونر ملازمین کے رولز اور اجازتیں طے کرتا ہے۔',
      'D) نیا ماسٹر ڈیٹا شامل کریں جو ڈپلیکیٹ ہونے پر بلاک ہوتا ہے۔',
      'F) آڈٹ لاگ صرف اونر دیکھ سکتا ہے۔'
    ],
    nodesEn: ['Company Logo', 'Role Assign', 'Master Data', 'Owner Audit'],
    nodesUr: ['کمپنی لوگو', 'رول اسائن', 'ماسٹر ڈیٹا', 'آڈٹ لاگ']
  },
  {
    id: 'chat',
    screenKey: 'CHAT',
    titleEn: '9. In-App Chat & File Sharing',
    titleUr: '9. ایپ چیٹ اور فائل شیئرنگ',
    keywords: 'chat message photo pdf voice invoice qr offline queue چیٹ پیغام تصویر وائس',
    summaryEn: '1-to-1 and Group Chat with Text, Photo, PDF, Invoice, QR, and Voice notes up to 50MB and offline auto-send.',
    summaryUr: 'ون ٹو ون اور گروپ چیٹ بشمول فوٹو، پی ڈی ایف، انوائس، کیو آر اور وائس نوٹ (50MB تک)۔',
    stepsEn: [
      'Select Group Chat or an employee room.',
      'Send Text, Photo, PDF (<=50MB), Invoice, QR, or Voice messages.',
      'Offline messages queue automatically and sync when connected.'
    ],
    stepsUr: [
      'گروپ یا ذاتی چیٹ منتخب کریں۔',
      'ٹیکسٹ، فوٹو، پی ڈی ایف، انوائس، کیو آر یا وائس بھیجیں۔',
      'آف لائن پیغامات آن لائن ہونے پر خودکار ارسال ہوتے ہیں۔'
    ],
    nodesEn: ['1-to-1 / Group', 'Photo / PDF / Voice', 'Invoice / QR', 'Offline Queue'],
    nodesUr: ['گروپ / ذاتی', 'فائل / وائس', 'انوائس / کیو آر', 'آف لائن کیو']
  },
  {
    id: 'invoice_send',
    screenKey: 'INVOICE_SEND',
    titleEn: '10. Send Invoice & Ledger',
    titleUr: '10. انوائس اور لیجر بھیجنا',
    keywords: 'send invoice ledger whatsapp email pdf offline انوائس واٹس ایپ ای میل پی ڈی ایف',
    summaryEn: 'Always-on Send Invoice / Ledger dialog supporting WhatsApp, Email, ABMS Chat, and Printable PDF.',
    summaryUr: 'فروخت اور لیجر کے لیے واٹس ایپ، ای میل، ABMS چیٹ اور پی ڈی ایف ارسال۔',
    stepsEn: [
      'Open Send Invoice after any sale or Send Ledger in Directory / Reports.',
      'Print or Download branded PDF immediately even while offline.',
      'Send via WhatsApp, Email, or ABMS Chat.'
    ],
    stepsUr: [
      'فروخت کے بعد Send Invoice یا لیجر میں Send Ledger کھولیں۔',
      'آف لائن ہونے پر بھی پی ڈی ایف فوری تیار ہوتا ہے۔',
      'واٹس ایپ، ای میل یا چیٹ کے ذریعے ارسال کریں۔'
    ],
    nodesEn: ['Generate PDF', 'WhatsApp', 'Email + PDF', 'ABMS Chat'],
    nodesUr: ['پی ڈی ایف', 'واٹس ایپ', 'ای میل', 'چیٹ']
  },
  {
    id: 'backup',
    screenKey: 'BACKUP',
    titleEn: '11. Auto Sync & 3:00 AM PKT Backup',
    titleUr: '11. آٹو سنک اور روزانہ بیک اپ',
    keywords: 'backup restore 3am pakistan time auto sync offline badge بیک اپ بحال آٹو سنک',
    summaryEn: 'Local storage + Firebase Firestore real-time sync with Offline badge and 30-day 3:00 AM PKT backups.',
    summaryUr: 'مقامی اسٹوریج اور فائر بیس سنک، آف لائن بیج اور 30 دن کے روزانہ بیک اپ۔',
    stepsEn: [
      'Changes save to local storage immediately with Offline badge when disconnected.',
      'Auto Sync uploads queued updates without duplicates when online.',
      'Restore any 30-day backup snapshot inside Settings -> Backup.'
    ],
    stepsUr: [
      'ہر تبدیلی مقامی اسٹوریج میں فوری محفوظ ہوتی ہے۔',
      'آن لائن ہونے پر ڈپلیکیٹ کے بغیر کلاؤڈ سنک ہوتا ہے۔',
      'سیٹنگز -> بیک اپ سے 30 دن کا کوئی بھی بیک اپ بحال کریں۔'
    ],
    nodesEn: ['Local Save', 'Offline Badge', 'Auto Sync', '30-Day Restore'],
    nodesUr: ['مقامی محفوظ', 'آف لائن بیج', 'آٹو سنک', 'بحالی']
  },
  {
    id: 'daily_closing',
    screenKey: 'DAILY_CLOSING',
    titleEn: '12. Daily Closing Summary',
    titleUr: '12. ڈیلی کلوزنگ خلاصہ',
    keywords: 'daily closing today sale cash bank jazzcash easypaisa balance ڈیلی کلوزنگ آج کی فروخت نقد بینک',
    summaryEn: 'One-page summary of Today Sale, Cash, Bank, JazzCash, EasyPaisa, and Net Closing Balance.',
    summaryUr: 'آج کی فروخت، نقد، بینک، جاز کیش، ایزی پیسہ اور اختتامی بیلنس ایک صفحے پر۔',
    stepsEn: [
      'Open Daily Closing from Dashboard.',
      'Check channel-by-channel collections and payouts.',
      'Print or Export PDF closing sheet.'
    ],
    stepsUr: [
      'ڈیش بورڈ سے ڈیلی کلوزنگ کھولیں۔',
      'نقد، بینک اور ڈیجیٹل وصولی چیک کریں۔',
      'پی ڈی ایف رپورٹ پرنٹ یا ڈاؤن لوڈ کریں۔'
    ],
    nodesEn: ['Today Sale', 'Cash / Bank', 'Expenses', 'Closing PDF'],
    nodesUr: ['آج کی فروخت', 'نقد / بینک', 'اخراجات', 'کلوزنگ پی ڈی ایف']
  }
];
