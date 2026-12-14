import {
  APP_SCREENS, OWNER_CODE, OWNER_EMAIL, OWNER_ID, OWNER_NAME, OWNER_PASSWORD_SHA256,
  REPORT_TYPES, calculateShipmentDays, sha256Hex, todayIsoPkt
} from './strings.js';

const STORAGE_KEY = 'abms_web_state_v1';
const THIRTY_DAYS_MS = 30 * 24 * 60 * 60 * 1000;

function defaultMasterData() {
  const groups = [
    ['ITEM_UNIT', ['Pcs', 'Kg', 'Gram', 'Box', 'Dozen']],
    ['SHIPMENT_MODE', ['By Sea', 'By Air']],
    ['CATEGORY', ['Jewelry', 'Beads', 'Stones', 'Accessories']],
    ['SUB_CATEGORY', ['Ring', 'Chain', 'Bangle', 'Pendant']],
    ['COLOUR', ['Gold', 'Silver', 'Rose Gold', 'Black']],
    ['SIZE', ['Small', 'Medium', 'Large', 'Free Size']],
    ['SHAPE', ['Round', 'Oval', 'Square', 'Diamond']],
    ['ONE_TP', ['1TP', '2TP', 'Standard']]
  ];
  const out = [];
  for (const [masterType, vals] of groups) {
    for (const name of vals) {
      const normalizedName = name.trim().toLowerCase();
      const id = `${masterType}_${normalizedName.replace(/[^a-z0-9]+/g, '_')}`;
      out.push({ id, masterType, name, normalizedName, updatedAtMillis: 0 });
    }
  }
  return out;
}

function defaultState() {
  return {
    profile: {
      id: 'profile',
      companyName: 'ABMS',
      address: '',
      phones: '',
      email: '',
      logoUri: '',
      darkMode: true,
      language: 'EN',
      fontSize: 'MEDIUM',
      lowStockLimit: 100,
      defaultRmbRate: 39.5,
      lastBackupAtMillis: 0,
      updatedAtMillis: 0
    },
    employees: [
      {
        id: OWNER_ID,
        code: OWNER_CODE,
        name: OWNER_NAME,
        pinHash: OWNER_PASSWORD_SHA256,
        role: 'OWNER',
        canEdit: true,
        canDelete: true,
        canChat: true,
        fingerprintEnabled: false,
        allowedScreensCsv: APP_SCREENS.map((s) => s.code).join(','),
        allowedReportsCsv: REPORT_TYPES.map((r) => r.code).join(','),
        updatedAtMillis: 0
      },
      {
        id: 'emp_staff_101',
        code: 'EMP-101',
        name: 'Staff 101',
        pinHash: '1111',
        role: 'STAFF',
        canEdit: true,
        canDelete: false,
        canChat: true,
        fingerprintEnabled: false,
        allowedScreensCsv: ['DASHBOARD', 'SALE', 'PURCHASE', 'INVENTORY', 'CHAT', 'DIRECTORY'].join(','),
        allowedReportsCsv: ['R1_SALE', 'R3_STOCK', 'R8_CUSTOMER_LEDGER'].join(','),
        updatedAtMillis: 0
      }
    ],
    masterData: defaultMasterData(),
    parties: [],
    inventory: [],
    transactions: [],
    shipments: [],
    chatMessages: [],
    importantTasks: [],
    auditLogs: [],
    backups: [],
    syncQueue: []
  };
}

export class AbmsWebStore {
  constructor() {
    this.listeners = new Set();
    this.data = this.load();
    this.ensureOwnerNormalized();
    this.currentEmployee = null;
    this.cloudUser = null;
    this.isOnline = navigator.onLine;
    this.syncStatus = this.isOnline ? 'LOCAL_ONLY' : 'OFFLINE';
    this.syncBridge = null;
    this.scheduleDailyBackupCheck();
  }

  ensureOwnerNormalized() {
    if (!Array.isArray(this.data.employees)) this.data.employees = [];
    const ownerObj = {
      id: OWNER_ID,
      code: OWNER_CODE,
      name: OWNER_NAME,
      pinHash: OWNER_PASSWORD_SHA256,
      role: 'OWNER',
      canEdit: true,
      canDelete: true,
      canChat: true,
      fingerprintEnabled: false,
      allowedScreensCsv: APP_SCREENS.map((s) => s.code).join(','),
      allowedReportsCsv: REPORT_TYPES.map((r) => r.code).join(','),
      updatedAtMillis: 0
    };
    const filtered = this.data.employees
      .filter((e) => e && e.id !== OWNER_ID)
      .map((e) => (e.role === 'OWNER' ? { ...e, role: 'STAFF' } : e));
    this.data.employees = [ownerObj, ...filtered];
  }

  attachSyncBridge(bridge) {
    this.syncBridge = bridge;
    this.updateSyncBadge();
  }

  load() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) return defaultState();
      const parsed = JSON.parse(raw);
      return { ...defaultState(), ...parsed };
    } catch {
      return defaultState();
    }
  }

  save() {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(this.data));
    } catch (e) {
      console.warn('localStorage save warning:', e);
    }
    this.notify();
  }

  subscribe(fn) {
    this.listeners.add(fn);
    return () => this.listeners.delete(fn);
  }

  notify() {
    for (const fn of this.listeners) fn();
  }

  setOnline(val) {
    this.isOnline = !!val;
    this.updateSyncBadge();
    this.notify();
  }

  setCloudUser(user) {
    this.cloudUser = user;
    this.updateSyncBadge();
    this.notify();
  }

  setSyncStatus(st) {
    this.syncStatus = st;
    this.notify();
  }

  updateSyncBadge() {
    if (!this.isOnline) {
      this.syncStatus = 'OFFLINE';
    } else if (!this.cloudUser) {
      this.syncStatus = 'LOCAL_ONLY';
    } else {
      this.syncStatus = 'SYNCED';
    }
  }

  enqueueSync(collection, docId, operation, payload) {
    const id = `${collection}__${docId}`;
    const idx = this.data.syncQueue.findIndex((q) => q.id === id);
    const entry = { id, collection, docId, operation, payload, queuedAt: Date.now() };
    if (idx >= 0) this.data.syncQueue[idx] = entry;
    else this.data.syncQueue.push(entry);
    this.save();
    if (this.syncBridge) this.syncBridge.drainQueue();
  }

  removeSyncQueueItem(id) {
    this.data.syncQueue = this.data.syncQueue.filter((q) => q.id !== id);
    this.save();
  }

  applyRemoteSnapshot(colName, docs) {
    if (colName === 'workspace') {
      const remote = docs.find((d) => d.id === 'profile');
      if (remote && (remote.updatedAtMillis || 0) >= (this.data.profile.updatedAtMillis || 0)) {
        this.data.profile = { ...this.data.profile, ...remote };
        this.save();
      }
      return;
    }
    const mapKey = {
      employees: 'employees',
      master_data: 'masterData',
      parties: 'parties',
      inventory: 'inventory',
      transactions: 'transactions',
      shipments: 'shipments',
      chat_messages: 'chatMessages',
      important_tasks: 'importantTasks',
      audit_logs: 'auditLogs',
      backups: 'backups'
    }[colName];
    if (!mapKey || !docs.length) return;

    const existingMap = new Map(this.data[mapKey].map((x) => [x.id, x]));
    for (const d of docs) {
      const local = existingMap.get(d.id);
      if (!local || (d.updatedAtMillis || 0) >= (local.updatedAtMillis || 0)) {
        existingMap.set(d.id, d);
      }
    }
    this.data[mapKey] = Array.from(existingMap.values());
    if (mapKey === 'employees') this.ensureOwnerNormalized();
    this.save();
  }

  // Auth & Permissions
  login(loginId, password) {
    this.ensureOwnerNormalized();
    const cleanId = (loginId || '').trim();
    const pw = String(password ?? '');
    if (!cleanId || !pw) return { ok: false, error: 'Email / User ID and Password are required' };
    const pwHash = sha256Hex(pw);

    if (cleanId.toLowerCase() === OWNER_EMAIL.toLowerCase()) {
      if (pwHash !== OWNER_PASSWORD_SHA256) {
        return { ok: false, error: 'Invalid Email or Password' };
      }
      const owner = this.data.employees.find((e) => e.id === OWNER_ID);
      this.currentEmployee = owner;
      this.logAudit('LOGIN', 'EMPLOYEE', owner.id, `Web owner login: ${OWNER_EMAIL}`);
      this.notify();
      return { ok: true, employee: owner };
    }

    const emp = this.data.employees.find(
      (e) => e.id !== OWNER_ID && e.role !== 'OWNER' && e.code.toLowerCase() === cleanId.toLowerCase()
    );
    if (!emp) return { ok: false, error: 'Invalid Email / User ID or Password' };
    const okPw = pw === emp.pinHash || pw.trim() === emp.pinHash || pwHash === emp.pinHash;
    if (!okPw) return { ok: false, error: 'Invalid Email / User ID or Password' };

    this.currentEmployee = emp;
    this.logAudit('LOGIN', 'EMPLOYEE', emp.id, `Web login: ${emp.code}`);
    this.notify();
    return { ok: true, employee: emp };
  }

  logout() {
    this.currentEmployee = null;
    this.notify();
  }

  isOwner() {
    return !!this.currentEmployee && (this.currentEmployee.role === 'OWNER' || this.currentEmployee.id === OWNER_ID);
  }

  canEdit() {
    return !!this.currentEmployee && (this.isOwner() || !!this.currentEmployee.canEdit);
  }

  canDelete() {
    return !!this.currentEmployee && (this.isOwner() || !!this.currentEmployee.canDelete);
  }

  canAccessScreen(screenCode) {
    if (!this.currentEmployee) return false;
    if (this.isOwner()) return true;
    return String(this.currentEmployee.allowedScreensCsv || '')
      .split(',')
      .map((s) => s.trim())
      .includes(screenCode);
  }

  canAccessReport(reportCode) {
    if (!this.currentEmployee) return false;
    if (this.isOwner()) return true;
    return String(this.currentEmployee.allowedReportsCsv || '')
      .split(',')
      .map((s) => s.trim())
      .includes(reportCode);
  }

  visibleTransactions() {
    if (!this.currentEmployee || this.isOwner()) return this.data.transactions;
    const c = this.currentEmployee.code.toLowerCase();
    return this.data.transactions.filter((t) => (t.createdByCode || '').toLowerCase() === c);
  }

  visibleShipments() {
    if (!this.currentEmployee || this.isOwner()) return this.data.shipments;
    const c = this.currentEmployee.code.toLowerCase();
    return this.data.shipments.filter((s) => (s.createdByCode || '').toLowerCase() === c);
  }

  visibleTasks() {
    if (!this.currentEmployee || this.isOwner()) return this.data.importantTasks;
    const c = this.currentEmployee.code.toLowerCase();
    return this.data.importantTasks.filter((t) => (t.createdByCode || '').toLowerCase() === c);
  }

  masterOptions(type) {
    return this.data.masterData.filter((m) => m.masterType === type).map((m) => m.name);
  }

  toggleLanguage() {
    const next = this.data.profile.language === 'EN' ? 'UR' : 'EN';
    this._saveProfile({ language: next }, !!this.currentEmployee);
  }

  toggleTheme() {
    this._saveProfile({ darkMode: !this.data.profile.darkMode }, !!this.currentEmployee);
  }

  updateProfile(patch) {
    if (!this.canEdit()) return { status: 'ERROR', message: 'Edit permission denied by Owner' };
    this._saveProfile(patch, true);
    return { status: 'OK' };
  }

  _saveProfile(patch, auditLog) {
    const p = { ...this.data.profile, ...patch, updatedAtMillis: Date.now() };
    this.data.profile = p;
    this.enqueueSync('workspace', 'profile', 'UPSERT', {
      companyName: p.companyName,
      address: p.address || '',
      phones: p.phones || '',
      email: p.email || '',
      logoUri: p.logoUri || '',
      darkMode: !!p.darkMode,
      language: p.language,
      fontSize: p.fontSize,
      lowStockLimit: Number(p.lowStockLimit),
      defaultRmbRate: Number(p.defaultRmbRate),
      lastBackupAtMillis: Number(p.lastBackupAtMillis || 0)
    });
    if (auditLog) {
      this.logAudit('UPDATE', 'WORKSPACE', 'profile', 'Updated company profile / settings');
    }
    this.save();
  }

  // Requirement 7D & 12: Master Data + Duplicate Block
  addMasterData(masterType, name, overrideReason = '') {
    if (!this.canEdit()) return { status: 'ERROR', message: 'Edit permission denied by Owner' };
    const clean = (name || '').trim();
    if (!clean) return { status: 'ERROR', message: 'Name is required' };
    const norm = clean.toLowerCase();
    const dup = this.data.masterData.find((m) => m.masterType === masterType && m.normalizedName === norm);
    if (dup && !overrideReason.trim()) {
      return {
        status: 'DUPLICATE',
        title: 'Duplicate Master Data Blocked',
        message: `"${clean}" already exists in ${masterType}.`,
        isOwner: this.isOwner()
      };
    }
    const base = `${masterType}_${norm.replace(/[^a-z0-9]+/g, '_')}`;
    const id = dup ? `${base}_${Date.now()}` : base;
    const item = { id, masterType, name: clean, normalizedName: norm, updatedAtMillis: Date.now() };
    this.data.masterData.push(item);
    this.enqueueSync('master_data', id, 'UPSERT', { masterType, name: clean, normalizedName: norm });
    this.logAudit('CREATE', 'MASTER_DATA', id, `Added ${masterType}: ${clean}`, overrideReason);
    this.save();
    return { status: 'OK', message: `Added ${clean}` };
  }

  deleteMasterData(id) {
    if (!this.isOwner() && !this.currentEmployee?.canDelete) {
      return { status: 'ERROR', message: 'Delete permission denied by Owner' };
    }
    this.data.masterData = this.data.masterData.filter((m) => m.id !== id);
    this.enqueueSync('master_data', id, 'DELETE', {});
    this.logAudit('DELETE', 'MASTER_DATA', id, `Deleted master data ${id}`);
    this.save();
    return { status: 'OK', message: 'Deleted' };
  }

  // Requirement 2 & 13: Purchase 8-Field Uniqueness Check
  eightFieldKey(obj) {
    return [obj.category, obj.subCategory, obj.colour, obj.size, obj.shape, obj.oneTp, obj.unit, obj.batchNo]
      .map((x) => String(x || '').trim().toLowerCase())
      .join('|');
  }

  saveNewPurchase(input) {
    if (!this.canEdit()) return { status: 'ERROR', message: 'Edit permission denied by Owner' };
    const qty = Number(input.qty || 0);
    if (qty <= 0) return { status: 'ERROR', message: 'Quantity must be greater than 0' };

    const key = this.eightFieldKey(input);
    const existing = this.data.inventory.find((i) => this.eightFieldKey(i) === key);
    if (existing) {
      return {
        status: 'EXISTING_8_FIELD',
        item: existing,
        message: `Same Item Already Exists - Add Quantity Only (${existing.skuId})`
      };
    }

    const num = this.data.inventory.length + 1001;
    const skuId = `SKU-${num}-${Math.floor(10 + Math.random() * 89)}`;
    const id = skuId.replace(/-/g, '_');
    const skuName = [input.category, input.subCategory, input.colour, input.size, input.shape]
      .map((x) => (x || '').trim())
      .filter(Boolean)
      .join(' ') || skuId;

    const centRmb = Number(input.centRmb || 0);
    const pricePkr = Number(input.pricePkr || 0);
    const ferigdAmount = Number(input.ferigdAmount || 0);
    const ferigdMode = (input.ferigdMode || 'By Sea').trim();
    const rmbRate = Number(input.rmbToPkrRate || 0);
    const effRate = rmbRate > 0 ? rmbRate : Number(this.data.profile.defaultRmbRate || 39.5);
    const costPkr = centRmb > 0 && effRate > 0 ? centRmb * effRate + ferigdAmount : pricePkr;
    const recDate = todayIsoPkt();
    const empCode = this.currentEmployee?.code || 'ABMS-AHMER-4829';

    const item = {
      id,
      skuId,
      skuName,
      category: (input.category || '').trim(),
      subCategory: (input.subCategory || '').trim(),
      colour: (input.colour || '').trim(),
      size: (input.size || '').trim(),
      shape: (input.shape || '').trim(),
      oneTp: (input.oneTp || '').trim(),
      unit: (input.unit || 'Pcs').trim(),
      batchNo: (input.batchNo || '').trim(),
      centRmb,
      pricePkr,
      ferigdAmount,
      ferigdMode,
      rmbToPkrRate: rmbRate,
      costPkr,
      openingQty: qty,
      inHandQty: qty,
      recDate,
      remarks: (input.remarks || '').trim(),
      supplierName: (input.supplierName || '').trim(),
      qrPayload: `ABMS|${skuId}|${skuName}|${(input.batchNo || '').trim()}`,
      createdByCode: empCode,
      updatedAtMillis: Date.now()
    };
    this.data.inventory.unshift(item);
    this.syncInventory(item);

    const total = qty * (pricePkr > 0 ? pricePkr : costPkr);
    const paid = Number(input.paidAmount || 0);
    const tx = {
      id: `PUR_${Date.now()}`,
      txType: 'PURCHASE',
      invoiceNo: `PUR-${num}`,
      partyId: '',
      partyName: item.supplierName || 'Vendor',
      partyPhone: '',
      shipmentMode: ferigdMode,
      paymentMethod: input.paymentMethod || 'CASH',
      totalAmount: total,
      paidAmount: paid,
      balanceAmount: total - paid,
      dispatched: true,
      returnForInvoice: '',
      remarks: item.remarks,
      itemsJson: JSON.stringify([{
        itemId: item.id,
        skuId: item.skuId,
        skuName: item.skuName,
        qty,
        costPkr,
        unitPrice: pricePkr > 0 ? pricePkr : costPkr,
        inHandBefore: 0,
        pricingLabel: 'Purchase'
      }]),
      createdByCode: empCode,
      txDate: recDate,
      updatedAtMillis: Date.now()
    };
    this.data.transactions.unshift(tx);
    this.syncTransaction(tx);
    this.logAudit('PURCHASE', 'INVENTORY', item.id, `Created SKU ${item.skuId} Qty ${qty}`);
    this.save();
    return { status: 'OK', item, message: `Saved ${item.skuId}` };
  }

  addQtyToExisting(item, input) {
    if (!this.canEdit()) return { status: 'ERROR', message: 'Edit permission denied by Owner' };
    const addQty = Number(input.qty || 0);
    if (addQty <= 0) return { status: 'ERROR', message: 'Quantity must be greater than 0' };

    const centRmb = Number(input.centRmb || 0) || item.centRmb;
    const pricePkr = Number(input.pricePkr || 0) || item.pricePkr;
    const ferigdAmount = Number(input.ferigdAmount || 0) || item.ferigdAmount;
    const ferigdMode = (input.ferigdMode || '').trim() || item.ferigdMode;
    const rmbRate = Number(input.rmbToPkrRate || 0) || item.rmbToPkrRate;
    const costPkr = centRmb > 0 && rmbRate > 0 ? centRmb * rmbRate + ferigdAmount : item.costPkr;

    const updated = {
      ...item,
      inHandQty: Number(item.inHandQty) + addQty,
      centRmb,
      pricePkr,
      ferigdAmount,
      ferigdMode,
      rmbToPkrRate: rmbRate,
      costPkr,
      remarks: (input.remarks || '').trim() || item.remarks,
      supplierName: (input.supplierName || '').trim() || item.supplierName,
      updatedAtMillis: Date.now()
    };
    const idx = this.data.inventory.findIndex((i) => i.id === item.id);
    if (idx >= 0) this.data.inventory[idx] = updated;
    this.syncInventory(updated);

    const unitPrice = pricePkr > 0 ? pricePkr : costPkr;
    const total = addQty * unitPrice;
    const paid = Number(input.paidAmount || 0);
    const empCode = this.currentEmployee?.code || 'ABMS-AHMER-4829';
    const tx = {
      id: `PUR_ADD_${Date.now()}`,
      txType: 'PURCHASE',
      invoiceNo: `PUR-${String(Date.now()).slice(-5)}`,
      partyId: '',
      partyName: updated.supplierName || 'Vendor',
      partyPhone: '',
      shipmentMode: updated.ferigdMode,
      paymentMethod: input.paymentMethod || 'CASH',
      totalAmount: total,
      paidAmount: paid,
      balanceAmount: total - paid,
      dispatched: true,
      returnForInvoice: '',
      remarks: `Added qty to ${updated.skuId}: ${input.remarks || ''}`,
      itemsJson: JSON.stringify([{
        itemId: updated.id,
        skuId: updated.skuId,
        skuName: updated.skuName,
        qty: addQty,
        costPkr,
        unitPrice,
        inHandBefore: item.inHandQty,
        pricingLabel: 'Add Qty'
      }]),
      createdByCode: empCode,
      txDate: todayIsoPkt(),
      updatedAtMillis: Date.now()
    };
    this.data.transactions.unshift(tx);
    this.syncTransaction(tx);
    this.logAudit('PURCHASE_ADD_QTY', 'INVENTORY', updated.id, `Added +${addQty} to ${updated.skuId}`);
    this.save();
    return { status: 'OK', item: updated, message: `Added +${addQty} to ${updated.skuId}` };
  }

  bulkImportInventory(rows) {
    if (!this.canEdit()) return { imported: 0, skipped: (rows || []).length };
    const valid = (rows || []).filter(
      (r) => !r.error && r.sku && r.itemName && Number(r.openingStock) > 0 && Number(r.purchasePrice) > 0
    );
    const skipped = (rows || []).length - valid.length;
    if (!valid.length) return { imported: 0, skipped };

    const recDate = todayIsoPkt();
    const empCode = this.currentEmployee?.code || 'ABMS-AHMER-4829';
    const bySku = new Map();
    for (const item of this.data.inventory) {
      bySku.set(String(item.skuId || '').trim().toLowerCase(), item);
    }

    let imported = 0;
    for (const row of valid) {
      const cleanSku = String(row.sku).trim().slice(0, 80);
      const skuKey = cleanSku.toLowerCase();
      const addStock = Number(row.openingStock || 0);
      const buyPrice = Number(row.purchasePrice || 0);
      const sellPrice = Math.max(0, Number(row.salePrice || 0));
      const minStock = Math.max(0, Number(row.minStock || 0));
      const cleanSupplier = String(row.supplierName || '').trim().slice(0, 120);
      const metaRemarks = [
        minStock > 0 ? `Min: ${minStock}` : '',
        row.expiryDate ? `Exp: ${String(row.expiryDate).trim()}` : '',
        row.barcode ? `Bar: ${String(row.barcode).trim()}` : ''
      ].filter(Boolean).join(' | ').slice(0, 500);

      const existing = bySku.get(skuKey);
      if (existing) {
        const updated = {
          ...existing,
          openingQty: Number(existing.openingQty || 0) + addStock,
          inHandQty: Number(existing.inHandQty || 0) + addStock,
          costPkr: buyPrice,
          pricePkr: sellPrice > 0 ? sellPrice : Number(existing.pricePkr || 0),
          supplierName: cleanSupplier || existing.supplierName || '',
          remarks: (metaRemarks || existing.remarks || '').slice(0, 500),
          recDate,
          updatedAtMillis: Date.now()
        };
        const idx = this.data.inventory.findIndex((i) => i.id === existing.id);
        if (idx >= 0) this.data.inventory[idx] = updated;
        this.syncInventory(updated);
        bySku.set(skuKey, updated);
      } else {
        const safeId = cleanSku.replace(/[^a-zA-Z0-9_-]/g, '_').slice(0, 120) || `SKU_${Date.now()}_${imported}`;
        const cleanName = String(row.itemName).trim().slice(0, 200);
        const cleanCat = String(row.category || '').trim().slice(0, 80);
        const cleanUnit = String(row.unit || 'Pcs').trim().slice(0, 50) || 'Pcs';
        const qrPayload = (row.barcode
          ? `ABMS|${cleanSku}|${cleanName}|${String(row.barcode).trim()}`
          : `ABMS|${cleanSku}|${cleanName}`
        ).slice(0, 500);

        const created = {
          id: safeId,
          skuId: cleanSku,
          skuName: cleanName,
          category: cleanCat,
          subCategory: '',
          colour: '',
          size: '',
          shape: '',
          oneTp: '',
          unit: cleanUnit,
          batchNo: '',
          centRmb: 0,
          pricePkr: sellPrice,
          ferigdAmount: 0,
          ferigdMode: 'By Sea',
          rmbToPkrRate: 0,
          costPkr: buyPrice,
          openingQty: addStock,
          inHandQty: addStock,
          recDate,
          remarks: metaRemarks,
          supplierName: cleanSupplier,
          qrPayload,
          createdByCode: empCode,
          updatedAtMillis: Date.now()
        };
        this.data.inventory.unshift(created);
        this.syncInventory(created);
        bySku.set(skuKey, created);
      }
      imported++;
    }

    this.logAudit('BULK_IMPORT', 'INVENTORY', `bulk_${Date.now()}`, `Bulk imported ${imported} items (${skipped} skipped)`);
    this.save();
    return { imported, skipped };
  }

  // Requirement 3 & 12: Sale Checkout + Invoice Duplicate Block
  checkoutSale({ invoiceNo, party, walkInName, walkInPhone, cart, paymentMethod, paidAmount, dispatched, remarks, overrideReason = '' }) {
    if (!this.canEdit()) return { status: 'ERROR', message: 'Edit permission denied by Owner' };
    if (!cart || !cart.length) return { status: 'ERROR', message: 'Cart is empty' };
    const cleanInv = (invoiceNo || '').trim();
    if (!cleanInv) return { status: 'ERROR', message: 'Invoice No is required' };

    const dup = this.data.transactions.find(
      (t) => t.txType === 'SALE' && t.invoiceNo.toLowerCase() === cleanInv.toLowerCase()
    );
    if (dup && !overrideReason.trim()) {
      return {
        status: 'DUPLICATE',
        title: 'Duplicate Invoice No Blocked',
        message: `Invoice #${cleanInv} already exists.`,
        isOwner: this.isOwner()
      };
    }

    for (const line of cart) {
      const inv = this.data.inventory.find((i) => i.id === line.itemId);
      if (!inv) return { status: 'ERROR', message: `Item ${line.skuId} not found` };
      if (line.qty <= 0 || line.qty > inv.inHandQty) {
        return { status: 'ERROR', message: `Invalid Qty for ${inv.skuId} (In Hand: ${inv.inHandQty})` };
      }
    }

    for (const line of cart) {
      const idx = this.data.inventory.findIndex((i) => i.id === line.itemId);
      if (idx >= 0) {
        const inv = this.data.inventory[idx];
        const updated = {
          ...inv,
          inHandQty: Math.max(0, Number(inv.inHandQty) - Number(line.qty)),
          updatedAtMillis: Date.now()
        };
        this.data.inventory[idx] = updated;
        this.syncInventory(updated);
      }
    }

    const totalAmount = cart.reduce((acc, l) => acc + l.qty * l.unitPrice, 0);
    const paid = Number(paidAmount || 0);
    const empCode = this.currentEmployee?.code || 'ABMS-AHMER-4829';
    const tx = {
      id: `INV_${Date.now()}`,
      txType: 'SALE',
      invoiceNo: cleanInv,
      partyId: party?.id || '',
      partyName: party?.name || (walkInName || '').trim() || 'Walk-In Customer',
      partyPhone: party?.phone || (walkInPhone || '').trim(),
      shipmentMode: '',
      paymentMethod: paymentMethod || 'CASH',
      totalAmount,
      paidAmount: paid,
      balanceAmount: totalAmount - paid,
      dispatched: !!dispatched,
      returnForInvoice: '',
      remarks: (remarks || '').trim(),
      itemsJson: JSON.stringify(cart),
      createdByCode: empCode,
      txDate: todayIsoPkt(),
      updatedAtMillis: Date.now()
    };
    this.data.transactions.unshift(tx);
    this.syncTransaction(tx);
    this.logAudit('SALE', 'TRANSACTION', tx.id, `Sale Invoice #${cleanInv} PKR ${totalAmount}`, overrideReason);
    this.save();
    return { status: 'OK', tx, message: `Sale #${cleanInv} Saved` };
  }

  // Requirement 15: Return / Wapsi
  processReturn(origSale, itemId, returnQty, unitPrice, paymentMethod, remarks) {
    if (!this.canEdit()) return { status: 'ERROR', message: 'Edit permission denied by Owner' };
    const qty = Number(returnQty || 0);
    if (qty <= 0) return { status: 'ERROR', message: 'Return Qty must be > 0' };
    const idx = this.data.inventory.findIndex((i) => i.id === itemId);
    if (idx < 0) return { status: 'ERROR', message: 'SKU not found' };

    const inv = this.data.inventory[idx];
    const updatedInv = { ...inv, inHandQty: Number(inv.inHandQty) + qty, updatedAtMillis: Date.now() };
    this.data.inventory[idx] = updatedInv;
    this.syncInventory(updatedInv);

    const retAmount = qty * Number(unitPrice || 0);
    const sIdx = this.data.transactions.findIndex((t) => t.id === origSale.id);
    if (sIdx >= 0) {
      const updatedSale = {
        ...origSale,
        balanceAmount: Math.max(0, Number(origSale.balanceAmount) - retAmount),
        updatedAtMillis: Date.now()
      };
      this.data.transactions[sIdx] = updatedSale;
      this.syncTransaction(updatedSale);
    }

    const empCode = this.currentEmployee?.code || 'ABMS-AHMER-4829';
    const retTx = {
      id: `RET_${Date.now()}`,
      txType: 'RETURN',
      invoiceNo: `RET-${origSale.invoiceNo}`,
      partyId: origSale.partyId || '',
      partyName: origSale.partyName,
      partyPhone: origSale.partyPhone || '',
      shipmentMode: '',
      paymentMethod: paymentMethod || 'CASH',
      totalAmount: retAmount,
      paidAmount: retAmount,
      balanceAmount: 0,
      dispatched: true,
      returnForInvoice: origSale.invoiceNo,
      remarks: remarks || `Return for #${origSale.invoiceNo}`,
      itemsJson: JSON.stringify([{
        itemId: inv.id,
        skuId: inv.skuId,
        skuName: inv.skuName,
        qty,
        costPkr: inv.costPkr,
        unitPrice: Number(unitPrice || 0),
        inHandBefore: inv.inHandQty,
        pricingLabel: 'Return'
      }]),
      createdByCode: empCode,
      txDate: todayIsoPkt(),
      updatedAtMillis: Date.now()
    };
    this.data.transactions.unshift(retTx);
    this.syncTransaction(retTx);
    this.logAudit('RETURN', 'TRANSACTION', retTx.id, `Return ${inv.skuId} Qty ${qty}`);
    this.save();
    return { status: 'OK', tx: retTx, message: `Return processed for ${inv.skuId}` };
  }

  toggleDispatch(tx) {
    if (!this.canEdit()) return;
    const idx = this.data.transactions.findIndex((t) => t.id === tx.id);
    if (idx < 0) return;
    const updated = { ...tx, dispatched: !tx.dispatched, updatedAtMillis: Date.now() };
    this.data.transactions[idx] = updated;
    this.syncTransaction(updated);
    this.logAudit('UPDATE_DISPATCH', 'TRANSACTION', tx.id, `Invoice #${tx.invoiceNo} dispatched=${updated.dispatched}`);
    this.save();
  }

  addStandaloneTx(txType, partyName, paymentMethod, amount, remarks) {
    if (!this.canEdit()) return { status: 'ERROR', message: 'Edit permission denied by Owner' };
    const amt = Number(amount || 0);
    if (amt <= 0) return { status: 'ERROR', message: 'Amount must be > 0' };
    const empCode = this.currentEmployee?.code || 'ABMS-AHMER-4829';
    const tx = {
      id: `${txType}_${Date.now()}`,
      txType,
      invoiceNo: `${txType.slice(0, 3)}-${String(Date.now()).slice(-5)}`,
      partyId: '',
      partyName: (partyName || '').trim() || txType,
      partyPhone: '',
      shipmentMode: '',
      paymentMethod: paymentMethod || 'CASH',
      totalAmount: amt,
      paidAmount: amt,
      balanceAmount: 0,
      dispatched: true,
      returnForInvoice: '',
      remarks: (remarks || '').trim(),
      itemsJson: '[]',
      createdByCode: empCode,
      txDate: todayIsoPkt(),
      updatedAtMillis: Date.now()
    };
    this.data.transactions.unshift(tx);
    this.syncTransaction(tx);
    this.logAudit(txType, 'TRANSACTION', tx.id, `${txType} PKR ${amt}`);
    this.save();
    return { status: 'OK', message: `${txType} saved` };
  }

  // Requirement 5 & 12: Shipments + Duplicate Date+Supplier+Box+Weight Block
  addShipment({ shipmentDate, mode, boxes, weightKg, detail, supplierName, rate, paidAmount, partyItems = [], overrideReason = '' }) {
    if (!this.canEdit()) return { status: 'ERROR', message: 'Edit permission denied by Owner' };
    const sup = (supplierName || '').trim();
    if (!sup) return { status: 'ERROR', message: 'Supplier is required' };
    const dStr = (shipmentDate || todayIsoPkt()).trim();
    const bInt = parseInt(boxes || 0, 10) || 0;
    const wNum = Number(weightKg || 0);
    const dupKey = (s) => `${(s.shipmentDate || '').trim().toLowerCase()}|${(s.supplierName || '').trim().toLowerCase()}|${s.boxes}|${Number(s.weightKg || 0).toFixed(3)}`;
    const candidateKey = dupKey({ shipmentDate: dStr, supplierName: sup, boxes: bInt, weightKg: wNum });
    const dup = this.data.shipments.find((s) => dupKey(s) === candidateKey);
    if (dup && !overrideReason.trim()) {
      return {
        status: 'DUPLICATE',
        title: 'Duplicate Shipment Blocked',
        message: `Shipment for ${sup} on ${dStr} (${bInt} boxes, ${wNum} kg) already exists.`,
        isOwner: this.isOwner()
      };
    }

    const rNum = Number(rate || 0);
    const amount = wNum * rNum;
    const paid = Number(paidAmount || 0);
    const status = paid >= amount && amount > 0 ? 'Paid' : paid > 0 ? 'Partial' : 'Pending';
    const payments = paid > 0 ? [{ date: todayIsoPkt(), amount: paid, method: 'CASH', note: 'Initial' }] : [];
    const empCode = this.currentEmployee?.code || 'ABMS-AHMER-4829';

    const ship = {
      id: `SHP_${Date.now()}`,
      shipmentDate: dStr,
      mode: mode || 'By Sea',
      boxes: bInt,
      weightKg: wNum,
      detail: (detail || '').trim(),
      supplierName: sup,
      rate: rNum,
      amount,
      paidAmount: paid,
      status,
      partyItemsJson: JSON.stringify(partyItems),
      paymentsJson: JSON.stringify(payments),
      createdByCode: empCode,
      updatedAtMillis: Date.now()
    };
    this.data.shipments.unshift(ship);
    this.syncShipment(ship);
    this.logAudit('CREATE_SHIPMENT', 'SHIPMENT', ship.id, `Shipment ${sup} (${ship.mode}) PKR ${amount}`, overrideReason);
    this.save();
    return { status: 'OK', message: 'Shipment saved' };
  }

  addShipmentPayment(ship, payAmount, method, note, newPartyItems = null) {
    if (!this.canEdit()) return { status: 'ERROR', message: 'Edit permission denied by Owner' };
    const pay = Number(payAmount || 0);
    if (pay <= 0 && !newPartyItems) return { status: 'ERROR', message: 'Enter valid amount' };
    const payments = JSON.parse(ship.paymentsJson || '[]');
    let newPaid = Number(ship.paidAmount || 0);
    if (pay > 0) {
      payments.push({ date: todayIsoPkt(), amount: pay, method: method || 'CASH', note: note || '' });
      newPaid += pay;
    }
    const status = newPaid >= ship.amount && ship.amount > 0 ? 'Paid' : newPaid > 0 ? 'Partial' : 'Pending';
    const updated = {
      ...ship,
      paidAmount: newPaid,
      status,
      paymentsJson: JSON.stringify(payments),
      partyItemsJson: newPartyItems ? JSON.stringify(newPartyItems) : ship.partyItemsJson,
      updatedAtMillis: Date.now()
    };
    const idx = this.data.shipments.findIndex((s) => s.id === ship.id);
    if (idx >= 0) this.data.shipments[idx] = updated;
    this.syncShipment(updated);
    if (pay > 0) {
      this.addStandaloneTx('PAYMENT', ship.supplierName, method, pay, `Shipment ${ship.shipmentDate} payment`);
    }
    this.logAudit('SHIPMENT_UPDATE', 'SHIPMENT', ship.id, `Shipment payment PKR ${pay}`);
    this.save();
    return { status: 'OK', shipment: updated, message: 'Shipment updated' };
  }

  saveParty(party) {
    if (!this.canEdit()) return { status: 'ERROR', message: 'Edit permission denied by Owner' };
    if (!(party.name || '').trim()) return { status: 'ERROR', message: 'Name is required' };
    const id = party.id || `PTY_${Date.now()}`;
    const final = {
      id,
      partyType: party.partyType || 'CUSTOMER',
      name: party.name.trim(),
      phone: (party.phone || '').trim(),
      address: (party.address || '').trim(),
      email: (party.email || '').trim(),
      openingBalance: Number(party.openingBalance || 0),
      updatedAtMillis: Date.now()
    };
    const idx = this.data.parties.findIndex((p) => p.id === id);
    if (idx >= 0) this.data.parties[idx] = final;
    else this.data.parties.unshift(final);
    this.enqueueSync('parties', id, 'UPSERT', {
      partyType: final.partyType,
      name: final.name,
      phone: final.phone,
      address: final.address,
      email: final.email,
      openingBalance: final.openingBalance
    });
    this.logAudit('SAVE_PARTY', 'PARTY', id, `${final.partyType}: ${final.name}`);
    this.save();
    return { status: 'OK', message: `Saved ${final.name}` };
  }

  saveEmployee(emp) {
    if (!this.isOwner()) return { status: 'ERROR', message: 'Only Owner can manage Role Assign' };
    if (emp.id === OWNER_ID) {
      this.ensureOwnerNormalized();
      this.save();
      return { status: 'OK', message: 'Owner permissions locked to full access' };
    }
    const cleanCode = (emp.code || '').trim();
    const cleanName = (emp.name || '').trim();
    if (!cleanCode || !cleanName) {
      return { status: 'ERROR', message: 'Email / Code and Name required' };
    }
    const existing = emp.id ? this.data.employees.find((e) => e.id === emp.id) : null;
    const rawPass = String(emp.pinHash ?? '').trim();
    let resolvedPinHash = '';
    if (!rawPass && existing) {
      resolvedPinHash = existing.pinHash;
    } else if (rawPass.length < 4) {
      return { status: 'ERROR', message: 'Password / PIN must be at least 4 characters' };
    } else if (existing && rawPass === existing.pinHash) {
      resolvedPinHash = rawPass;
    } else {
      resolvedPinHash = sha256Hex(rawPass);
    }

    const id = emp.id || `emp_${cleanCode.toLowerCase().replace(/[^a-z0-9]+/g, '_')}`;
    const final = {
      ...emp,
      id,
      code: cleanCode,
      name: cleanName,
      pinHash: resolvedPinHash,
      role: 'STAFF',
      fingerprintEnabled: false,
      updatedAtMillis: Date.now()
    };
    const idx = this.data.employees.findIndex((e) => e.id === id);
    if (idx >= 0) this.data.employees[idx] = final;
    else this.data.employees.push(final);
    this.enqueueSync('employees', id, 'UPSERT', {
      code: final.code,
      name: final.name,
      pinHash: final.pinHash,
      role: final.role,
      canEdit: !!final.canEdit,
      canDelete: !!final.canDelete,
      canChat: !!final.canChat,
      fingerprintEnabled: false,
      allowedScreensCsv: final.allowedScreensCsv,
      allowedReportsCsv: final.allowedReportsCsv
    });
    this.logAudit('ROLE_ASSIGN', 'EMPLOYEE', id, `Updated ${final.code} (${final.role})`);
    this.save();
    return { status: 'OK', message: `Saved ${final.name}` };
  }

  addTask(title) {
    if (!this.canEdit() || !(title || '').trim()) return;
    const empCode = this.currentEmployee?.code || 'ABMS-AHMER-4829';
    const task = {
      id: `TSK_${Date.now()}`,
      title: title.trim(),
      note: '',
      done: false,
      createdByCode: empCode,
      updatedAtMillis: Date.now()
    };
    this.data.importantTasks.unshift(task);
    this.enqueueSync('important_tasks', task.id, 'UPSERT', {
      title: task.title,
      note: task.note,
      done: task.done,
      createdByCode: task.createdByCode
    });
    this.save();
  }

  toggleTask(task) {
    if (!this.canEdit()) return;
    const idx = this.data.importantTasks.findIndex((t) => t.id === task.id);
    if (idx < 0) return;
    const updated = { ...task, done: !task.done, updatedAtMillis: Date.now() };
    this.data.importantTasks[idx] = updated;
    this.enqueueSync('important_tasks', updated.id, 'UPSERT', {
      title: updated.title,
      note: updated.note || '',
      done: updated.done,
      createdByCode: updated.createdByCode
    });
    this.save();
  }

  sendChatMessage({ roomId, roomTitle, groupChat, msgType, text, attachmentName = '', attachmentUri = '', attachmentSizeBytes = 0, refId = '' }) {
    const emp = this.currentEmployee;
    if (!emp) return { status: 'ERROR', message: 'Not logged in' };
    if (!this.isOwner() && !emp.canChat) return { status: 'ERROR', message: 'Chat disabled by Owner' };
    if (attachmentSizeBytes > 52428800) return { status: 'ERROR', message: 'File exceeds 50MB limit' };
    const now = Date.now();
    const id = `MSG_${now}_${Math.floor(100 + Math.random() * 899)}`;
    const msg = {
      id,
      roomId,
      roomTitle,
      groupChat: !!groupChat,
      senderCode: emp.code,
      senderName: emp.name,
      msgType,
      text: (text || '').trim(),
      attachmentName,
      attachmentUri,
      attachmentSizeBytes: Number(attachmentSizeBytes || 0),
      refId,
      sentAtMillis: now,
      updatedAtMillis: now
    };
    this.data.chatMessages.push(msg);
    this.enqueueSync('chat_messages', id, 'UPSERT', {
      roomId: msg.roomId,
      roomTitle: msg.roomTitle,
      groupChat: msg.groupChat,
      senderCode: msg.senderCode,
      senderName: msg.senderName,
      msgType: msg.msgType,
      text: msg.text,
      attachmentName: msg.attachmentName || undefined,
      attachmentUri: msg.attachmentUri && msg.attachmentUri.length <= 2000 ? msg.attachmentUri : undefined,
      attachmentSizeBytes: msg.attachmentSizeBytes,
      refId: msg.refId || undefined,
      sentAtMillis: msg.sentAtMillis
    });
    this.save();
    return { status: 'OK', msg };
  }

  performBackup() {
    const now = Date.now();
    const dateKey = todayIsoPkt();
    const payload = JSON.stringify({
      profile: this.data.profile,
      employees: this.data.employees,
      masterData: this.data.masterData,
      parties: this.data.parties,
      inventory: this.data.inventory,
      transactions: this.data.transactions,
      shipments: this.data.shipments,
      importantTasks: this.data.importantTasks
    });
    const id = `bkp_${dateKey.replace(/-/g, '')}_${now}`;
    const snap = {
      id,
      backupDateKey: dateKey,
      createdAtMillis: now,
      payloadJson: payload,
      itemCount: this.data.inventory.length,
      txCount: this.data.transactions.length,
      updatedAtMillis: now
    };
    this.data.backups = [snap, ...this.data.backups].filter((b) => now - b.createdAtMillis <= THIRTY_DAYS_MS);
    this.data.profile = { ...this.data.profile, lastBackupAtMillis: now, updatedAtMillis: now };
    this.enqueueSync('backups', id, 'UPSERT', {
      backupDateKey: snap.backupDateKey,
      createdAtMillis: snap.createdAtMillis,
      payloadJson: payload.slice(0, 890000),
      itemCount: snap.itemCount,
      txCount: snap.txCount
    });
    this.logAudit('BACKUP', 'BACKUP', id, `Backup (${snap.itemCount} SKUs, ${snap.txCount} txs)`);
    this.save();
    return snap;
  }

  restoreBackup(snap) {
    if (!this.isOwner()) return { status: 'ERROR', message: 'Only Owner can restore backups' };
    try {
      const p = JSON.parse(snap.payloadJson);
      if (p.profile) this.data.profile = p.profile;
      if (p.employees) this.data.employees = p.employees;
      if (p.masterData) this.data.masterData = p.masterData;
      if (p.parties) this.data.parties = p.parties;
      if (p.inventory) this.data.inventory = p.inventory;
      if (p.transactions) this.data.transactions = p.transactions;
      if (p.shipments) this.data.shipments = p.shipments;
      if (p.importantTasks) this.data.importantTasks = p.importantTasks;
      this.ensureOwnerNormalized();
      this.logAudit('RESTORE', 'BACKUP', snap.id, `Restored backup ${snap.backupDateKey}`);
      this.save();
      return { status: 'OK', message: `Restored ${snap.backupDateKey}` };
    } catch {
      return { status: 'ERROR', message: 'Invalid backup payload' };
    }
  }

  scheduleDailyBackupCheck() {
    setInterval(() => {
      try {
        const pktHour = Number(
          new Intl.DateTimeFormat('en-US', { timeZone: 'Asia/Karachi', hour: '2-digit', hour12: false }).format(new Date())
        );
        const today = todayIsoPkt();
        const hasToday = this.data.backups.some((b) => b.backupDateKey === today);
        if (pktHour === 3 && !hasToday) {
          this.performBackup();
        }
      } catch {}
    }, 60000);
  }

  syncInventory(item) {
    this.enqueueSync('inventory', item.id, 'UPSERT', {
      skuId: item.skuId,
      skuName: item.skuName,
      category: item.category,
      subCategory: item.subCategory,
      colour: item.colour,
      size: item.size,
      shape: item.shape,
      oneTp: item.oneTp,
      unit: item.unit,
      batchNo: item.batchNo,
      centRmb: Number(item.centRmb),
      pricePkr: Number(item.pricePkr),
      ferigdAmount: Number(item.ferigdAmount),
      ferigdMode: item.ferigdMode,
      rmbToPkrRate: Number(item.rmbToPkrRate),
      costPkr: Number(item.costPkr),
      openingQty: Number(item.openingQty),
      inHandQty: Number(item.inHandQty),
      recDate: item.recDate,
      remarks: item.remarks || undefined,
      supplierName: item.supplierName || undefined,
      qrPayload: item.qrPayload,
      createdByCode: item.createdByCode
    });
  }

  syncTransaction(tx) {
    this.enqueueSync('transactions', tx.id, 'UPSERT', {
      txType: tx.txType,
      invoiceNo: tx.invoiceNo,
      partyId: tx.partyId || undefined,
      partyName: tx.partyName,
      partyPhone: tx.partyPhone || undefined,
      shipmentMode: tx.shipmentMode || undefined,
      paymentMethod: tx.paymentMethod,
      totalAmount: Number(tx.totalAmount),
      paidAmount: Number(tx.paidAmount),
      balanceAmount: Number(tx.balanceAmount),
      dispatched: !!tx.dispatched,
      returnForInvoice: tx.returnForInvoice || undefined,
      remarks: tx.remarks || undefined,
      itemsJson: tx.itemsJson,
      createdByCode: tx.createdByCode,
      txDate: tx.txDate
    });
  }

  syncShipment(s) {
    this.enqueueSync('shipments', s.id, 'UPSERT', {
      shipmentDate: s.shipmentDate,
      mode: s.mode,
      boxes: Number(s.boxes),
      weightKg: Number(s.weightKg),
      detail: s.detail,
      supplierName: s.supplierName,
      rate: Number(s.rate),
      amount: Number(s.amount),
      paidAmount: Number(s.paidAmount),
      status: s.status,
      partyItemsJson: s.partyItemsJson,
      paymentsJson: s.paymentsJson,
      createdByCode: s.createdByCode
    });
  }

  logAudit(actionType, entityType, entityId, summary, overrideReason = '') {
    const emp = this.currentEmployee;
    const now = Date.now();
    const id = `AUD_${now}_${Math.floor(100 + Math.random() * 899)}`;
    const log = {
      id,
      actorCode: emp?.code || 'SYSTEM',
      actorName: emp?.name || 'System',
      actionType,
      entityType,
      entityId,
      summary,
      overrideReason: overrideReason || '',
      createdAtMillis: now,
      updatedAtMillis: now
    };
    this.data.auditLogs.unshift(log);
    this.enqueueSync('audit_logs', id, 'UPSERT', {
      actorCode: log.actorCode,
      actorName: log.actorName,
      actionType: log.actionType,
      entityType: log.entityType,
      entityId: log.entityId,
      summary: log.summary,
      overrideReason: log.overrideReason || undefined,
      createdAtMillis: log.createdAtMillis
    });
  }

  getShipmentDays(s) {
    return calculateShipmentDays(s.shipmentDate);
  }
}
