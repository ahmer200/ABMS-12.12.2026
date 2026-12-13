package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.backup.DailyBackupWorker
import com.example.data.local.*
import com.example.data.remote.FirebaseSyncManager
import com.example.model.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface ActionOutcome {
    data class Success(val message: String, val generatedId: String = "") : ActionOutcome
    data class DuplicateNeedsOverride(val title: String, val message: String, val isOwner: Boolean) : ActionOutcome
    data class ExistingItemFound(val item: InventoryEntity, val message: String) : ActionOutcome
    data class Error(val message: String) : ActionOutcome
}

class AbmsViewModel(
    private val dao: AbmsDao,
    private val syncManager: FirebaseSyncManager
) : ViewModel() {

    val profile: StateFlow<WorkspaceProfileEntity> = dao.observeProfile()
        .map { it ?: WorkspaceProfileEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), WorkspaceProfileEntity())

    val employees: StateFlow<List<EmployeeEntity>> = dao.observeEmployees()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val masterData: StateFlow<List<MasterDataEntity>> = dao.observeMasterData()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val parties: StateFlow<List<PartyEntity>> = dao.observeParties()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val inventory: StateFlow<List<InventoryEntity>> = dao.observeInventory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allTransactions: StateFlow<List<TransactionEntity>> = dao.observeTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allShipments: StateFlow<List<ShipmentEntity>> = dao.observeShipments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val chatMessages: StateFlow<List<ChatMessageEntity>> = dao.observeChatMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allImportantTasks: StateFlow<List<ImportantTaskEntity>> = dao.observeImportantTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = dao.observeAuditLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val backups: StateFlow<List<BackupSnapshotEntity>> = dao.observeBackups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val pendingSyncCount: StateFlow<Int> = dao.observeSyncQueue()
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val syncStatus: StateFlow<SyncStatus> = syncManager.syncStatus
    val isOnline: StateFlow<Boolean> = syncManager.isOnline

    private val _currentEmployee = MutableStateFlow<EmployeeEntity?>(null)
    val currentEmployee: StateFlow<EmployeeEntity?> = _currentEmployee.asStateFlow()

    // Requirement 19: Non-owners see only their own work
    val visibleTransactions: StateFlow<List<TransactionEntity>> = combine(
        allTransactions, _currentEmployee
    ) { txs, emp ->
        if (emp == null || emp.role == EmployeeRole.OWNER.code) txs
        else txs.filter { it.createdByCode.equals(emp.code, ignoreCase = true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val visibleShipments: StateFlow<List<ShipmentEntity>> = combine(
        allShipments, _currentEmployee
    ) { ships, emp ->
        if (emp == null || emp.role == EmployeeRole.OWNER.code) ships
        else ships.filter { it.createdByCode.equals(emp.code, ignoreCase = true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val visibleTasks: StateFlow<List<ImportantTaskEntity>> = combine(
        allImportantTasks, _currentEmployee
    ) { tasks, emp ->
        if (emp == null || emp.role == EmployeeRole.OWNER.code) tasks
        else tasks.filter { it.createdByCode.equals(emp.code, ignoreCase = true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun startCloudSyncIfSignedIn(uid: String?) {
        if (!uid.isNullOrBlank()) {
            syncManager.startSyncForUser(uid)
        } else {
            syncManager.stopSync()
        }
    }

    fun triggerManualSync() {
        viewModelScope.launch {
            syncManager.drainSyncQueue()
        }
    }

    suspend fun loginWithCodeAndPin(code: String, pin: String): Result<EmployeeEntity> {
        if (dao.getEmployeesOnce().isEmpty()) {
            AbmsDatabase.seedDefaultsIfEmpty(dao)
        }
        val trimmedCode = code.trim()
        val emp = dao.findEmployeeByCode(trimmedCode)
            ?: return Result.failure(IllegalArgumentException("Employee code not found"))
        if (emp.pinHash != pin.trim()) {
            return Result.failure(IllegalArgumentException("Invalid PIN"))
        }
        _currentEmployee.value = emp
        logAudit("LOGIN", "EMPLOYEE", emp.id, "Logged in: ${emp.code}")
        return Result.success(emp)
    }

    suspend fun loginOwnerWithFingerprint(): Result<EmployeeEntity> {
        if (dao.getEmployeesOnce().isEmpty()) {
            AbmsDatabase.seedDefaultsIfEmpty(dao)
        }
        val owner = dao.getEmployeesOnce().firstOrNull { it.role == EmployeeRole.OWNER.code && it.fingerprintEnabled }
            ?: return Result.failure(IllegalStateException("Owner fingerprint login is not enabled"))
        _currentEmployee.value = owner
        logAudit("FINGERPRINT_LOGIN", "EMPLOYEE", owner.id, "Owner fingerprint login: ${owner.code}")
        return Result.success(owner)
    }

    fun logoutEmployee() {
        _currentEmployee.value = null
    }

    fun currentRoleIsOwner(): Boolean = _currentEmployee.value?.role == EmployeeRole.OWNER.code

    fun canAccessScreen(screen: AppScreen): Boolean {
        val emp = _currentEmployee.value ?: return false
        if (emp.role == EmployeeRole.OWNER.code) return true
        return emp.allowedScreensCsv.split(",").any { it.trim() == screen.code }
    }

    fun canAccessReport(report: ReportType): Boolean {
        val emp = _currentEmployee.value ?: return false
        if (emp.role == EmployeeRole.OWNER.code) return true
        return emp.allowedReportsCsv.split(",").any { it.trim() == report.code }
    }

    fun masterOptions(type: MasterDataType): List<String> =
        masterData.value.filter { it.masterType == type.code }.map { it.name }

    fun toggleLanguage() {
        val p = profile.value
        val next = if (p.language == AppLanguage.EN.code) AppLanguage.UR.code else AppLanguage.EN.code
        updateProfile(p.copy(language = next))
    }

    fun toggleDarkMode() {
        val p = profile.value
        updateProfile(p.copy(darkMode = !p.darkMode))
    }

    fun setFontSize(size: AppFontSize) {
        val p = profile.value
        updateProfile(p.copy(fontSize = size.code))
    }

    fun updateProfile(updated: WorkspaceProfileEntity) {
        viewModelScope.launch {
            val stamped = updated.copy(updatedAtMillis = System.currentTimeMillis())
            dao.upsertProfile(stamped)
            syncManager.enqueueAndSync(
                collection = "workspace",
                docId = "profile",
                operation = "UPSERT",
                payload = mapOf(
                    "companyName" to stamped.companyName,
                    "address" to stamped.address,
                    "phones" to stamped.phones,
                    "email" to stamped.email,
                    "logoUri" to stamped.logoUri,
                    "darkMode" to stamped.darkMode,
                    "language" to stamped.language,
                    "fontSize" to stamped.fontSize,
                    "lowStockLimit" to stamped.lowStockLimit,
                    "defaultRmbRate" to stamped.defaultRmbRate,
                    "lastBackupAtMillis" to stamped.lastBackupAtMillis
                )
            )
            logAudit("UPDATE", "WORKSPACE", "profile", "Updated company profile / preferences")
        }
    }

    // Requirement 7D + 12: Master Data Duplicate Block Case-Insensitive + Owner Override
    suspend fun addMasterData(
        type: MasterDataType,
        name: String,
        overrideReason: String? = null
    ): ActionOutcome {
        val clean = name.trim()
        if (clean.isBlank()) return ActionOutcome.Error("Name cannot be empty")
        val norm = clean.lowercase()
        val existing = dao.getMasterDataOnce().firstOrNull {
            it.masterType == type.code && it.normalizedName == norm
        }
        if (existing != null && overrideReason.isNullOrBlank()) {
            return ActionOutcome.DuplicateNeedsOverride(
                title = "Duplicate Master Data Blocked",
                message = "\"$clean\" already exists in ${type.labelEn}.",
                isOwner = currentRoleIsOwner()
            )
        }
        val id = if (existing != null) "${type.code}_${norm.replace(Regex("[^a-z0-9]+"), "_")}_${System.currentTimeMillis()}"
        else "${type.code}_${norm.replace(Regex("[^a-z0-9]+"), "_")}"
        val entity = MasterDataEntity(
            id = id,
            masterType = type.code,
            name = clean,
            normalizedName = norm
        )
        dao.upsertMasterData(entity)
        syncManager.enqueueAndSync(
            collection = "master_data",
            docId = id,
            operation = "UPSERT",
            payload = mapOf(
                "masterType" to entity.masterType,
                "name" to entity.name,
                "normalizedName" to entity.normalizedName
            )
        )
        logAudit("CREATE", "MASTER_DATA", id, "Added ${type.labelEn}: $clean", overrideReason ?: "")
        return ActionOutcome.Success("Added $clean")
    }

    suspend fun deleteMasterData(id: String): ActionOutcome {
        val emp = _currentEmployee.value ?: return ActionOutcome.Error("Not logged in")
        if (emp.role != EmployeeRole.OWNER.code && !emp.canDelete) {
            return ActionOutcome.Error("Delete permission denied by Owner")
        }
        dao.deleteMasterData(id)
        syncManager.enqueueAndSync("master_data", id, "DELETE", emptyMap())
        logAudit("DELETE", "MASTER_DATA", id, "Deleted master data $id")
        return ActionOutcome.Success("Deleted")
    }

    // Requirement 2 & 13: Purchase 8-field uniqueness check
    suspend fun saveNewPurchase(
        category: String,
        subCategory: String,
        colour: String,
        size: String,
        shape: String,
        oneTp: String,
        unit: String,
        batchNo: String,
        centRmb: Double,
        pricePkr: Double,
        qty: Double,
        ferigdAmount: Double,
        ferigdMode: String,
        rmbToPkrRate: Double,
        supplierName: String,
        paymentMethod: PaymentMethod,
        paidAmount: Double,
        remarks: String
    ): ActionOutcome {
        if (qty <= 0.0) return ActionOutcome.Error("Quantity must be greater than 0")
        val empCode = _currentEmployee.value?.code ?: "ABMS-AHMER-4829"
        val candidateKey = listOf(category, subCategory, colour, size, shape, oneTp, unit, batchNo)
            .joinToString("|") { it.trim().lowercase() }

        val existing = dao.getInventoryOnce().firstOrNull { it.eightFieldKey() == candidateKey }
        if (existing != null) {
            // Requirement 13: Block new SKU/QR and prompt Add Quantity Only
            return ActionOutcome.ExistingItemFound(
                item = existing,
                message = "Same Item Already Exists - Add Quantity Only (${existing.skuId})"
            )
        }

        val count = dao.getInventoryOnce().size + 1001
        val skuId = "SKU-$count-${(10..99).random()}"
        val id = skuId.replace("-", "_")
        val skuName = listOf(category, subCategory, colour, size, shape)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { skuId }

        val effectiveRate = if (rmbToPkrRate > 0.0) rmbToPkrRate else profile.value.defaultRmbRate
        val costPkr = if (centRmb > 0.0 && effectiveRate > 0.0) {
            (centRmb * effectiveRate) + ferigdAmount
        } else {
            pricePkr
        }

        val qrPayload = "ABMS|$skuId|$skuName|$batchNo"
        val recDate = AbmsDateUtils.todayIso()
        val item = InventoryEntity(
            id = id,
            skuId = skuId,
            skuName = skuName,
            category = category.trim(),
            subCategory = subCategory.trim(),
            colour = colour.trim(),
            size = size.trim(),
            shape = shape.trim(),
            oneTp = oneTp.trim(),
            unit = unit.trim(),
            batchNo = batchNo.trim(),
            centRmb = centRmb,
            pricePkr = pricePkr,
            ferigdAmount = ferigdAmount,
            ferigdMode = ferigdMode.ifBlank { "By Sea" },
            rmbToPkrRate = rmbToPkrRate,
            costPkr = costPkr,
            openingQty = qty,
            inHandQty = qty,
            recDate = recDate,
            remarks = remarks.trim(),
            supplierName = supplierName.trim(),
            qrPayload = qrPayload,
            createdByCode = empCode
        )
        dao.upsertInventory(item)
        syncInventoryToCloud(item)

        val totalAmount = qty * (if (pricePkr > 0) pricePkr else costPkr)
        val txId = "PUR_${System.currentTimeMillis()}"
        val line = SaleCartLine(
            itemId = item.id,
            skuId = item.skuId,
            skuName = item.skuName,
            qty = qty,
            costPkr = costPkr,
            unitPrice = if (pricePkr > 0) pricePkr else costPkr,
            inHandBefore = 0.0,
            pricingLabel = "Purchase"
        )
        val tx = TransactionEntity(
            id = txId,
            txType = TransactionType.PURCHASE.code,
            invoiceNo = "PUR-${count}",
            partyId = "",
            partyName = supplierName.trim().ifBlank { "Vendor" },
            partyPhone = "",
            shipmentMode = ferigdMode.ifBlank { "By Sea" },
            paymentMethod = paymentMethod.code,
            totalAmount = totalAmount,
            paidAmount = paidAmount,
            balanceAmount = totalAmount - paidAmount,
            dispatched = true,
            returnForInvoice = "",
            remarks = remarks.trim(),
            itemsJson = AbmsJsonMapper.serializeCartLines(listOf(line)),
            createdByCode = empCode,
            txDate = recDate
        )
        dao.upsertTransaction(tx)
        syncTransactionToCloud(tx)
        logAudit("PURCHASE", "INVENTORY", item.id, "Created SKU ${item.skuId} Qty $qty")
        return ActionOutcome.Success("Saved ${item.skuId}", item.id)
    }

    suspend fun addQuantityToExistingItem(
        item: InventoryEntity,
        addQty: Double,
        centRmb: Double,
        pricePkr: Double,
        ferigdAmount: Double,
        ferigdMode: String,
        rmbToPkrRate: Double,
        supplierName: String,
        paymentMethod: PaymentMethod,
        paidAmount: Double,
        remarks: String
    ): ActionOutcome {
        if (addQty <= 0.0) return ActionOutcome.Error("Quantity must be greater than 0")
        val empCode = _currentEmployee.value?.code ?: "ABMS-AHMER-4829"
        val effectiveRate = if (rmbToPkrRate > 0.0) rmbToPkrRate else item.rmbToPkrRate
        val newCost = if (centRmb > 0.0 && effectiveRate > 0.0) (centRmb * effectiveRate) + ferigdAmount else item.costPkr
        val updated = item.copy(
            inHandQty = item.inHandQty + addQty,
            centRmb = if (centRmb > 0.0) centRmb else item.centRmb,
            pricePkr = if (pricePkr > 0.0) pricePkr else item.pricePkr,
            ferigdAmount = if (ferigdAmount > 0.0) ferigdAmount else item.ferigdAmount,
            ferigdMode = ferigdMode.ifBlank { item.ferigdMode },
            rmbToPkrRate = effectiveRate,
            costPkr = newCost,
            remarks = remarks.ifBlank { item.remarks },
            supplierName = supplierName.ifBlank { item.supplierName },
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertInventory(updated)
        syncInventoryToCloud(updated)

        val unitP = if (pricePkr > 0.0) pricePkr else updated.costPkr
        val total = addQty * unitP
        val txId = "PUR_ADD_${System.currentTimeMillis()}"
        val tx = TransactionEntity(
            id = txId,
            txType = TransactionType.PURCHASE.code,
            invoiceNo = "PUR-${System.currentTimeMillis().toString().takeLast(5)}",
            partyId = "",
            partyName = supplierName.ifBlank { updated.supplierName.ifBlank { "Vendor" } },
            partyPhone = "",
            shipmentMode = updated.ferigdMode,
            paymentMethod = paymentMethod.code,
            totalAmount = total,
            paidAmount = paidAmount,
            balanceAmount = total - paidAmount,
            dispatched = true,
            returnForInvoice = "",
            remarks = "Added qty to ${updated.skuId}: $remarks",
            itemsJson = AbmsJsonMapper.serializeCartLines(
                listOf(SaleCartLine(updated.id, updated.skuId, updated.skuName, addQty, newCost, unitP, item.inHandQty, "Add Qty"))
            ),
            createdByCode = empCode,
            txDate = AbmsDateUtils.todayIso()
        )
        dao.upsertTransaction(tx)
        syncTransactionToCloud(tx)
        logAudit("PURCHASE_ADD_QTY", "INVENTORY", updated.id, "Added +$addQty to ${updated.skuId}")
        return ActionOutcome.Success("Added +$addQty to ${updated.skuId}", updated.id)
    }

    // Requirement 3 & 12: Sale checkout + Invoice No duplicate block
    suspend fun checkoutSale(
        invoiceNo: String,
        party: PartyEntity?,
        walkInName: String,
        walkInPhone: String,
        cart: List<SaleCartLine>,
        paymentMethod: PaymentMethod,
        paidAmount: Double,
        dispatched: Boolean,
        remarks: String,
        overrideReason: String? = null
    ): ActionOutcome {
        if (cart.isEmpty()) return ActionOutcome.Error("Cart is empty")
        val cleanInv = invoiceNo.trim()
        if (cleanInv.isBlank()) return ActionOutcome.Error("Invoice No is required")

        val dup = dao.getTransactionsOnce().firstOrNull {
            it.txType == TransactionType.SALE.code && it.invoiceNo.equals(cleanInv, ignoreCase = true)
        }
        if (dup != null && overrideReason.isNullOrBlank()) {
            return ActionOutcome.DuplicateNeedsOverride(
                title = "Duplicate Invoice No Blocked",
                message = "Invoice #$cleanInv already exists.",
                isOwner = currentRoleIsOwner()
            )
        }

        // Verify inventory quantities
        for (line in cart) {
            val inv = dao.getInventoryById(line.itemId)
                ?: return ActionOutcome.Error("Item ${line.skuId} not found")
            if (line.qty <= 0.0 || line.qty > inv.inHandQty) {
                return ActionOutcome.Error("Invalid Qty for ${inv.skuId} (In Hand: ${inv.inHandQty})")
            }
        }

        // Deduct stock
        for (line in cart) {
            val inv = dao.getInventoryById(line.itemId) ?: continue
            val updated = inv.copy(
                inHandQty = (inv.inHandQty - line.qty).coerceAtLeast(0.0),
                updatedAtMillis = System.currentTimeMillis()
            )
            dao.upsertInventory(updated)
            syncInventoryToCloud(updated)
        }

        val empCode = _currentEmployee.value?.code ?: "ABMS-AHMER-4829"
        val total = cart.sumOf { it.lineTotal }
        val txId = "INV_${System.currentTimeMillis()}"
        val tx = TransactionEntity(
            id = txId,
            txType = TransactionType.SALE.code,
            invoiceNo = cleanInv,
            partyId = party?.id ?: "",
            partyName = party?.name ?: walkInName.ifBlank { "Walk-In Customer" },
            partyPhone = party?.phone ?: walkInPhone,
            shipmentMode = "",
            paymentMethod = paymentMethod.code,
            totalAmount = total,
            paidAmount = paidAmount,
            balanceAmount = total - paidAmount,
            dispatched = dispatched,
            returnForInvoice = "",
            remarks = remarks.trim(),
            itemsJson = AbmsJsonMapper.serializeCartLines(cart),
            createdByCode = empCode,
            txDate = AbmsDateUtils.todayIso()
        )
        dao.upsertTransaction(tx)
        syncTransactionToCloud(tx)
        logAudit("SALE", "TRANSACTION", tx.id, "Sale Invoice #$cleanInv Total PKR $total", overrideReason ?: "")
        return ActionOutcome.Success("Sale #$cleanInv Saved", tx.id)
    }

    // Requirement 15: Return / Wapsi
    suspend fun processReturn(
        originalSale: TransactionEntity,
        itemId: String,
        returnQty: Double,
        unitPrice: Double,
        paymentMethod: PaymentMethod,
        remarks: String
    ): ActionOutcome {
        if (returnQty <= 0.0) return ActionOutcome.Error("Return Qty must be > 0")
        val inv = dao.getInventoryById(itemId) ?: return ActionOutcome.Error("SKU not found")
        val updatedInv = inv.copy(
            inHandQty = inv.inHandQty + returnQty,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertInventory(updatedInv)
        syncInventoryToCloud(updatedInv)

        val returnAmount = returnQty * unitPrice
        val updatedSale = originalSale.copy(
            balanceAmount = (originalSale.balanceAmount - returnAmount).coerceAtLeast(0.0),
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertTransaction(updatedSale)
        syncTransactionToCloud(updatedSale)

        val empCode = _currentEmployee.value?.code ?: "ABMS-AHMER-4829"
        val retId = "RET_${System.currentTimeMillis()}"
        val retLine = SaleCartLine(
            itemId = inv.id,
            skuId = inv.skuId,
            skuName = inv.skuName,
            qty = returnQty,
            costPkr = inv.costPkr,
            unitPrice = unitPrice,
            inHandBefore = inv.inHandQty,
            pricingLabel = "Return"
        )
        val retTx = TransactionEntity(
            id = retId,
            txType = TransactionType.RETURN.code,
            invoiceNo = "RET-${originalSale.invoiceNo}",
            partyId = originalSale.partyId,
            partyName = originalSale.partyName,
            partyPhone = originalSale.partyPhone,
            shipmentMode = "",
            paymentMethod = paymentMethod.code,
            totalAmount = returnAmount,
            paidAmount = returnAmount,
            balanceAmount = 0.0,
            dispatched = true,
            returnForInvoice = originalSale.invoiceNo,
            remarks = remarks.ifBlank { "Return for #${originalSale.invoiceNo}" },
            itemsJson = AbmsJsonMapper.serializeCartLines(listOf(retLine)),
            createdByCode = empCode,
            txDate = AbmsDateUtils.todayIso()
        )
        dao.upsertTransaction(retTx)
        syncTransactionToCloud(retTx)
        logAudit("RETURN", "TRANSACTION", retTx.id, "Return ${inv.skuId} Qty $returnQty (PKR $returnAmount)")
        return ActionOutcome.Success("Return processed for ${inv.skuId}", retTx.id)
    }

    fun toggleDispatchStatus(tx: TransactionEntity) {
        viewModelScope.launch {
            val updated = tx.copy(dispatched = !tx.dispatched, updatedAtMillis = System.currentTimeMillis())
            dao.upsertTransaction(updated)
            syncTransactionToCloud(updated)
            logAudit("UPDATE_DISPATCH", "TRANSACTION", tx.id, "Invoice #${tx.invoiceNo} dispatched=${updated.dispatched}")
        }
    }

    suspend fun addStandaloneTransaction(
        txType: TransactionType,
        party: PartyEntity?,
        partyName: String,
        paymentMethod: PaymentMethod,
        amount: Double,
        paidAmount: Double,
        remarks: String
    ): ActionOutcome {
        if (amount <= 0.0) return ActionOutcome.Error("Amount must be > 0")
        val empCode = _currentEmployee.value?.code ?: "ABMS-AHMER-4829"
        val id = "${txType.code}_${System.currentTimeMillis()}"
        val tx = TransactionEntity(
            id = id,
            txType = txType.code,
            invoiceNo = "${txType.code.take(3)}-${System.currentTimeMillis().toString().takeLast(5)}",
            partyId = party?.id ?: "",
            partyName = party?.name ?: partyName.ifBlank { txType.code },
            partyPhone = party?.phone ?: "",
            shipmentMode = "",
            paymentMethod = paymentMethod.code,
            totalAmount = amount,
            paidAmount = paidAmount,
            balanceAmount = amount - paidAmount,
            dispatched = true,
            returnForInvoice = "",
            remarks = remarks.trim(),
            itemsJson = "[]",
            createdByCode = empCode,
            txDate = AbmsDateUtils.todayIso()
        )
        dao.upsertTransaction(tx)
        syncTransactionToCloud(tx)
        logAudit(txType.code, "TRANSACTION", id, "${txType.code} PKR $amount (${paymentMethod.code})")
        return ActionOutcome.Success("${txType.code} saved")
    }

    // Requirement 5 & 12: Shipments + Double Entry Block
    suspend fun addShipment(
        shipmentDate: String,
        mode: String,
        boxes: Int,
        weightKg: Double,
        detail: String,
        supplierName: String,
        rate: Double,
        paidAmount: Double,
        partyItems: List<ShipmentPartyItem>,
        overrideReason: String? = null
    ): ActionOutcome {
        if (supplierName.isBlank()) return ActionOutcome.Error("Supplier is required")
        val dupKey = "${shipmentDate.trim().lowercase()}|${supplierName.trim().lowercase()}|$boxes|${"%.3f".format(weightKg)}"
        val existing = dao.getShipmentsOnce().firstOrNull { it.duplicateKey() == dupKey }
        if (existing != null && overrideReason.isNullOrBlank()) {
            return ActionOutcome.DuplicateNeedsOverride(
                title = "Duplicate Shipment Blocked",
                message = "Shipment for $supplierName on $shipmentDate ($boxes boxes, $weightKg kg) already exists.",
                isOwner = currentRoleIsOwner()
            )
        }

        val amount = weightKg * rate
        val status = when {
            paidAmount >= amount && amount > 0 -> "Paid"
            paidAmount > 0 -> "Partial"
            else -> "Pending"
        }
        val payments = if (paidAmount > 0.0) {
            listOf(ShipmentPaymentEntry(AbmsDateUtils.todayIso(), paidAmount, "CASH", "Initial"))
        } else emptyList()

        val empCode = _currentEmployee.value?.code ?: "ABMS-AHMER-4829"
        val id = "SHP_${System.currentTimeMillis()}"
        val shipment = ShipmentEntity(
            id = id,
            shipmentDate = shipmentDate.ifBlank { AbmsDateUtils.todayIso() },
            mode = mode.ifBlank { "By Sea" },
            boxes = boxes,
            weightKg = weightKg,
            detail = detail.trim(),
            supplierName = supplierName.trim(),
            rate = rate,
            amount = amount,
            paidAmount = paidAmount,
            status = status,
            partyItemsJson = AbmsJsonMapper.serializeShipmentPartyItems(partyItems),
            paymentsJson = AbmsJsonMapper.serializeShipmentPayments(payments),
            createdByCode = empCode
        )
        dao.upsertShipment(shipment)
        syncShipmentToCloud(shipment)
        logAudit("CREATE_SHIPMENT", "SHIPMENT", id, "Shipment $supplierName ($mode) PKR $amount", overrideReason ?: "")
        return ActionOutcome.Success("Shipment saved")
    }

    suspend fun addShipmentPayment(
        shipment: ShipmentEntity,
        payAmount: Double,
        method: PaymentMethod,
        note: String,
        newPartyItems: List<ShipmentPartyItem>? = null
    ): ActionOutcome {
        if (payAmount <= 0.0 && newPartyItems == null) return ActionOutcome.Error("Enter valid amount")
        val existingPayments = AbmsJsonMapper.parseShipmentPayments(shipment.paymentsJson).toMutableList()
        var newPaid = shipment.paidAmount
        if (payAmount > 0.0) {
            existingPayments.add(ShipmentPaymentEntry(AbmsDateUtils.todayIso(), payAmount, method.code, note))
            newPaid += payAmount
        }
        val newStatus = when {
            newPaid >= shipment.amount && shipment.amount > 0 -> "Paid"
            newPaid > 0 -> "Partial"
            else -> "Pending"
        }
        val updated = shipment.copy(
            paidAmount = newPaid,
            status = newStatus,
            paymentsJson = AbmsJsonMapper.serializeShipmentPayments(existingPayments),
            partyItemsJson = newPartyItems?.let { AbmsJsonMapper.serializeShipmentPartyItems(it) } ?: shipment.partyItemsJson,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertShipment(updated)
        syncShipmentToCloud(updated)
        if (payAmount > 0.0) {
            addStandaloneTransaction(
                txType = TransactionType.PAYMENT,
                party = null,
                partyName = shipment.supplierName,
                paymentMethod = method,
                amount = payAmount,
                paidAmount = payAmount,
                remarks = "Shipment ${shipment.shipmentDate} payment"
            )
        }
        logAudit("SHIPMENT_UPDATE", "SHIPMENT", shipment.id, "Shipment payment PKR $payAmount (${method.code})")
        return ActionOutcome.Success("Shipment updated")
    }

    // Requirement 14: Customer / Vendor Directory
    suspend fun saveParty(party: PartyEntity): ActionOutcome {
        if (party.name.isBlank()) return ActionOutcome.Error("Name is required")
        val id = party.id.ifBlank { "PTY_${System.currentTimeMillis()}" }
        val finalParty = party.copy(id = id, updatedAtMillis = System.currentTimeMillis())
        dao.upsertParty(finalParty)
        syncManager.enqueueAndSync(
            collection = "parties",
            docId = id,
            operation = "UPSERT",
            payload = mapOf(
                "partyType" to finalParty.partyType,
                "name" to finalParty.name,
                "phone" to finalParty.phone,
                "address" to finalParty.address,
                "email" to finalParty.email,
                "openingBalance" to finalParty.openingBalance
            )
        )
        logAudit("SAVE_PARTY", "PARTY", id, "${finalParty.partyType}: ${finalParty.name}")
        return ActionOutcome.Success("Saved ${finalParty.name}")
    }

    // Requirement 7C: Role Assign & Employee Management
    suspend fun saveEmployee(emp: EmployeeEntity): ActionOutcome {
        if (!currentRoleIsOwner()) return ActionOutcome.Error("Only Owner can manage Role Assign")
        if (emp.code.isBlank() || emp.name.isBlank() || emp.pinHash.length < 4) {
            return ActionOutcome.Error("Code, Name, and 4+ digit PIN required")
        }
        val id = emp.id.ifBlank { "emp_${emp.code.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_")}" }
        val finalEmp = emp.copy(id = id, updatedAtMillis = System.currentTimeMillis())
        dao.upsertEmployee(finalEmp)
        syncManager.enqueueAndSync(
            collection = "employees",
            docId = id,
            operation = "UPSERT",
            payload = mapOf(
                "code" to finalEmp.code,
                "name" to finalEmp.name,
                "pinHash" to finalEmp.pinHash,
                "role" to finalEmp.role,
                "canEdit" to finalEmp.canEdit,
                "canDelete" to finalEmp.canDelete,
                "canChat" to finalEmp.canChat,
                "fingerprintEnabled" to finalEmp.fingerprintEnabled,
                "allowedScreensCsv" to finalEmp.allowedScreensCsv,
                "allowedReportsCsv" to finalEmp.allowedReportsCsv
            )
        )
        logAudit("ROLE_ASSIGN", "EMPLOYEE", id, "Updated employee ${finalEmp.code} (${finalEmp.role})")
        return ActionOutcome.Success("Saved ${finalEmp.name}")
    }

    // Dashboard Important Kaam
    fun addImportantTask(title: String, note: String = "") {
        if (title.isBlank()) return
        viewModelScope.launch {
            val empCode = _currentEmployee.value?.code ?: "ABMS-AHMER-4829"
            val id = "TSK_${System.currentTimeMillis()}"
            val task = ImportantTaskEntity(
                id = id,
                title = title.trim(),
                note = note.trim(),
                done = false,
                createdByCode = empCode
            )
            dao.upsertImportantTask(task)
            syncManager.enqueueAndSync(
                collection = "important_tasks",
                docId = id,
                operation = "UPSERT",
                payload = mapOf(
                    "title" to task.title,
                    "note" to task.note,
                    "done" to task.done,
                    "createdByCode" to task.createdByCode
                )
            )
        }
    }

    fun toggleImportantTask(task: ImportantTaskEntity) {
        viewModelScope.launch {
            val updated = task.copy(done = !task.done, updatedAtMillis = System.currentTimeMillis())
            dao.upsertImportantTask(updated)
            syncManager.enqueueAndSync(
                collection = "important_tasks",
                docId = updated.id,
                operation = "UPSERT",
                payload = mapOf(
                    "title" to updated.title,
                    "note" to updated.note,
                    "done" to updated.done,
                    "createdByCode" to updated.createdByCode
                )
            )
        }
    }

    // Requirement 10: Chat + File up to 50MB
    suspend fun sendChatMessage(
        roomId: String,
        roomTitle: String,
        groupChat: Boolean,
        msgType: ChatMsgType,
        text: String,
        attachmentName: String = "",
        attachmentUri: String = "",
        attachmentSizeBytes: Long = 0L,
        refId: String = ""
    ): ActionOutcome {
        val emp = _currentEmployee.value ?: return ActionOutcome.Error("Not logged in")
        if (emp.role != EmployeeRole.OWNER.code && !emp.canChat) {
            return ActionOutcome.Error("Chat permission disabled by Owner")
        }
        if (attachmentSizeBytes > 52_428_800L) {
            return ActionOutcome.Error("File exceeds 50MB limit")
        }
        val now = System.currentTimeMillis()
        val id = "MSG_${now}_${UUID.randomUUID().toString().take(4)}"
        val msg = ChatMessageEntity(
            id = id,
            roomId = roomId,
            roomTitle = roomTitle,
            groupChat = groupChat,
            senderCode = emp.code,
            senderName = emp.name,
            msgType = msgType.code,
            text = text.trim(),
            attachmentName = attachmentName,
            attachmentUri = attachmentUri,
            attachmentSizeBytes = attachmentSizeBytes,
            refId = refId,
            sentAtMillis = now,
            pendingSync = true
        )
        dao.upsertChatMessage(msg)
        syncManager.enqueueAndSync(
            collection = "chat_messages",
            docId = id,
            operation = "UPSERT",
            payload = mapOf(
                "roomId" to msg.roomId,
                "roomTitle" to msg.roomTitle,
                "groupChat" to msg.groupChat,
                "senderCode" to msg.senderCode,
                "senderName" to msg.senderName,
                "msgType" to msg.msgType,
                "text" to msg.text,
                "attachmentName" to msg.attachmentName.ifBlank { null },
                "attachmentUri" to msg.attachmentUri.ifBlank { null },
                "attachmentSizeBytes" to msg.attachmentSizeBytes,
                "refId" to msg.refId.ifBlank { null },
                "sentAtMillis" to msg.sentAtMillis
            )
        )
        return ActionOutcome.Success("Sent")
    }

    suspend fun backupNow(): ActionOutcome {
        val snap = DailyBackupWorker.performBackup(dao, syncManager)
        logAudit("BACKUP", "BACKUP", snap.id, "Manual backup (${snap.itemCount} SKUs, ${snap.txCount} txs)")
        return ActionOutcome.Success("Backup created (${snap.backupDateKey})")
    }

    suspend fun restoreBackup(snapshot: BackupSnapshotEntity): ActionOutcome {
        if (!currentRoleIsOwner()) return ActionOutcome.Error("Only Owner can restore backups")
        DailyBackupWorker.restoreBackup(dao, snapshot)
        logAudit("RESTORE", "BACKUP", snapshot.id, "Restored backup ${snapshot.backupDateKey}")
        return ActionOutcome.Success("Restored backup ${snapshot.backupDateKey}")
    }

    private suspend fun syncInventoryToCloud(item: InventoryEntity) {
        syncManager.enqueueAndSync(
            collection = "inventory",
            docId = item.id,
            operation = "UPSERT",
            payload = mapOf(
                "skuId" to item.skuId,
                "skuName" to item.skuName,
                "category" to item.category,
                "subCategory" to item.subCategory,
                "colour" to item.colour,
                "size" to item.size,
                "shape" to item.shape,
                "oneTp" to item.oneTp,
                "unit" to item.unit,
                "batchNo" to item.batchNo,
                "centRmb" to item.centRmb,
                "pricePkr" to item.pricePkr,
                "ferigdAmount" to item.ferigdAmount,
                "ferigdMode" to item.ferigdMode,
                "rmbToPkrRate" to item.rmbToPkrRate,
                "costPkr" to item.costPkr,
                "openingQty" to item.openingQty,
                "inHandQty" to item.inHandQty,
                "recDate" to item.recDate,
                "remarks" to item.remarks.ifBlank { null },
                "supplierName" to item.supplierName.ifBlank { null },
                "qrPayload" to item.qrPayload,
                "createdByCode" to item.createdByCode
            )
        )
    }

    private suspend fun syncTransactionToCloud(tx: TransactionEntity) {
        syncManager.enqueueAndSync(
            collection = "transactions",
            docId = tx.id,
            operation = "UPSERT",
            payload = mapOf(
                "txType" to tx.txType,
                "invoiceNo" to tx.invoiceNo,
                "partyId" to tx.partyId.ifBlank { null },
                "partyName" to tx.partyName,
                "partyPhone" to tx.partyPhone.ifBlank { null },
                "shipmentMode" to tx.shipmentMode.ifBlank { null },
                "paymentMethod" to tx.paymentMethod,
                "totalAmount" to tx.totalAmount,
                "paidAmount" to tx.paidAmount,
                "balanceAmount" to tx.balanceAmount,
                "dispatched" to tx.dispatched,
                "returnForInvoice" to tx.returnForInvoice.ifBlank { null },
                "remarks" to tx.remarks.ifBlank { null },
                "itemsJson" to tx.itemsJson,
                "createdByCode" to tx.createdByCode,
                "txDate" to tx.txDate
            )
        )
    }

    private suspend fun syncShipmentToCloud(s: ShipmentEntity) {
        syncManager.enqueueAndSync(
            collection = "shipments",
            docId = s.id,
            operation = "UPSERT",
            payload = mapOf(
                "shipmentDate" to s.shipmentDate,
                "mode" to s.mode,
                "boxes" to s.boxes.toLong(),
                "weightKg" to s.weightKg,
                "detail" to s.detail,
                "supplierName" to s.supplierName,
                "rate" to s.rate,
                "amount" to s.amount,
                "paidAmount" to s.paidAmount,
                "status" to s.status,
                "partyItemsJson" to s.partyItemsJson,
                "paymentsJson" to s.paymentsJson,
                "createdByCode" to s.createdByCode
            )
        )
    }

    private suspend fun logAudit(
        actionType: String,
        entityType: String,
        entityId: String,
        summary: String,
        overrideReason: String = ""
    ) {
        val emp = _currentEmployee.value
        val now = System.currentTimeMillis()
        val id = "AUD_${now}_${(100..999).random()}"
        val log = AuditLogEntity(
            id = id,
            actorCode = emp?.code ?: "SYSTEM",
            actorName = emp?.name ?: "System",
            actionType = actionType,
            entityType = entityType,
            entityId = entityId,
            summary = summary,
            overrideReason = overrideReason,
            createdAtMillis = now
        )
        dao.insertAuditLog(log)
        syncManager.enqueueAndSync(
            collection = "audit_logs",
            docId = id,
            operation = "UPSERT",
            payload = mapOf(
                "actorCode" to log.actorCode,
                "actorName" to log.actorName,
                "actionType" to log.actionType,
                "entityType" to log.entityType,
                "entityId" to log.entityId,
                "summary" to log.summary,
                "overrideReason" to log.overrideReason.ifBlank { null },
                "createdAtMillis" to log.createdAtMillis
            )
        )
    }
}
