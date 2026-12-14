package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "workspace_profile")
data class WorkspaceProfileEntity(
    @PrimaryKey val id: String = "profile",
    val companyName: String = "ABMS",
    val address: String = "",
    val phones: String = "",
    val email: String = "",
    val logoUri: String = "",
    val darkMode: Boolean = true,
    val language: String = "EN",
    val fontSize: String = "MEDIUM",
    val lowStockLimit: Double = 100.0,
    val defaultRmbRate: Double = 39.5,
    val lastBackupAtMillis: Long = 0L,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "employees")
data class EmployeeEntity(
    @PrimaryKey val id: String,
    val code: String,
    val name: String,
    val pinHash: String,
    val role: String, // OWNER or STAFF
    val canEdit: Boolean,
    val canDelete: Boolean,
    val canChat: Boolean,
    val fingerprintEnabled: Boolean,
    val allowedScreensCsv: String,
    val allowedReportsCsv: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "master_data")
data class MasterDataEntity(
    @PrimaryKey val id: String,
    val masterType: String,
    val name: String,
    val normalizedName: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "parties")
data class PartyEntity(
    @PrimaryKey val id: String,
    val partyType: String, // CUSTOMER or VENDOR
    val name: String,
    val phone: String,
    val city: String = "",
    val address: String,
    val email: String,
    val openingBalance: Double = 0.0,
    val notes: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "inventory_items")
data class InventoryEntity(
    @PrimaryKey val id: String,
    val skuId: String,
    val skuName: String,
    val category: String,
    val subCategory: String,
    val colour: String,
    val size: String,
    val shape: String,
    val oneTp: String,
    val unit: String,
    val batchNo: String,
    val centRmb: Double,
    val pricePkr: Double,
    val ferigdAmount: Double,
    val ferigdMode: String, // "By Sea" or "By Air"
    val rmbToPkrRate: Double,
    val costPkr: Double,
    val openingQty: Double,
    val inHandQty: Double,
    val recDate: String,
    val remarks: String,
    val supplierName: String,
    val qrPayload: String,
    val createdByCode: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    /**
     * Requirement 13: 8-field uniqueness key (Category + Sub + Colour + Size + Shape + 1TP + Unit + Batch #)
     */
    fun eightFieldKey(): String = listOf(
        category, subCategory, colour, size, shape, oneTp, unit, batchNo
    ).joinToString("|") { it.trim().lowercase() }

    /**
     * Requirement 4: Single line Freight display e.g. "Freight 1.80 By Sea"
     */
    fun ferigdSingleLine(): String = "Freight ${"%.2f".format(ferigdAmount)} $ferigdMode"
}

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val txType: String, // SALE, PURCHASE, RETURN, PAYMENT, EXPENSE, CARRY
    val invoiceNo: String,
    val partyId: String,
    val partyName: String,
    val partyPhone: String,
    val shipmentMode: String,
    val paymentMethod: String, // CASH, BANK, JAZZCASH, EASYPAISA
    val totalAmount: Double,
    val paidAmount: Double,
    val balanceAmount: Double,
    val dispatched: Boolean,
    val returnForInvoice: String,
    val remarks: String,
    val itemsJson: String,
    val createdByCode: String,
    val txDate: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "shipments")
data class ShipmentEntity(
    @PrimaryKey val id: String,
    val shipmentDate: String,
    val mode: String, // By Sea, By Air
    val boxes: Int,
    val weightKg: Double,
    val detail: String,
    val supplierName: String,
    val rate: Double,
    val amount: Double,
    val paidAmount: Double,
    val status: String,
    val partyItemsJson: String,
    val paymentsJson: String,
    val createdByCode: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun duplicateKey(): String =
        "${shipmentDate.trim().lowercase()}|${supplierName.trim().lowercase()}|$boxes|${"%.3f".format(weightKg)}"
}

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val roomId: String,
    val roomTitle: String,
    val groupChat: Boolean,
    val senderCode: String,
    val senderName: String,
    val msgType: String,
    val text: String,
    val attachmentName: String,
    val attachmentUri: String,
    val attachmentSizeBytes: Long,
    val refId: String,
    val sentAtMillis: Long,
    val pendingSync: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "important_tasks")
data class ImportantTaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val note: String,
    val done: Boolean,
    val createdByCode: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val actorCode: String,
    val actorName: String,
    val actionType: String,
    val entityType: String,
    val entityId: String,
    val summary: String,
    val overrideReason: String,
    val createdAtMillis: Long
)

@Entity(tableName = "backup_snapshots")
data class BackupSnapshotEntity(
    @PrimaryKey val id: String,
    val backupDateKey: String,
    val createdAtMillis: Long,
    val payloadJson: String,
    val itemCount: Int,
    val txCount: Int
)

@Entity(tableName = "sync_queue")
data class SyncQueueEntity(
    @PrimaryKey val queueKey: String, // e.g. "inventory:SKU_1001" to deduplicate pending writes
    val collectionName: String,
    val docId: String,
    val operation: String, // UPSERT or DELETE
    val payloadJson: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)
