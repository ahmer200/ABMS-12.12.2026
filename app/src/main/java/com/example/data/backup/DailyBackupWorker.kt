package com.example.data.backup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.*
import com.example.data.remote.FirebaseSyncManager
import com.example.model.AbmsDateUtils
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class DailyBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val db = AbmsDatabase.getInstance(applicationContext)
            val dao = db.abmsDao()
            val sync = FirebaseSyncManager(applicationContext, dao)
            performBackup(dao, sync)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "abms_daily_3am_pkt_backup"
        private const val THIRTY_DAYS_MILLIS = 30L * 24L * 60L * 60L * 1000L

        fun scheduleDaily3AmPkt(context: Context) {
            val delayMillis = AbmsDateUtils.millisUntilNext3AmPkt()
            val request = PeriodicWorkRequestBuilder<DailyBackupWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        suspend fun performBackup(dao: AbmsDao, syncManager: FirebaseSyncManager): BackupSnapshotEntity {
            val profile = dao.getProfileOnce()
            val employees = dao.getEmployeesOnce()
            val master = dao.getMasterDataOnce()
            val parties = dao.getPartiesOnce()
            val inventory = dao.getInventoryOnce()
            val txs = dao.getTransactionsOnce()
            val shipments = dao.getShipmentsOnce()
            val tasks = dao.getImportantTasksOnce()

            val payload = AbmsJsonMapper.createBackupPayload(
                profile = profile,
                employees = employees,
                masterData = master,
                parties = parties,
                inventory = inventory,
                transactions = txs,
                shipments = shipments,
                tasks = tasks
            )
            val now = System.currentTimeMillis()
            val dateKey = AbmsDateUtils.todayIso()
            val backupId = "bkp_${dateKey.replace("-", "")}_$now"
            val snapshot = BackupSnapshotEntity(
                id = backupId,
                backupDateKey = dateKey,
                createdAtMillis = now,
                payloadJson = payload,
                itemCount = inventory.size,
                txCount = txs.size
            )
            dao.upsertBackup(snapshot)
            dao.deleteBackupsOlderThan(now - THIRTY_DAYS_MILLIS)

            val updatedProfile = (profile ?: WorkspaceProfileEntity()).copy(
                lastBackupAtMillis = now,
                updatedAtMillis = now
            )
            dao.upsertProfile(updatedProfile)

            syncManager.enqueueAndSync(
                collection = "backups",
                docId = backupId,
                operation = "UPSERT",
                payload = mapOf(
                    "backupDateKey" to dateKey,
                    "createdAtMillis" to now,
                    "payloadJson" to payload.take(890_000),
                    "itemCount" to inventory.size.toLong(),
                    "txCount" to txs.size.toLong()
                )
            )
            syncManager.enqueueAndSync(
                collection = "workspace",
                docId = "profile",
                operation = "UPSERT",
                payload = mapOf(
                    "companyName" to updatedProfile.companyName,
                    "address" to updatedProfile.address,
                    "phones" to updatedProfile.phones,
                    "email" to updatedProfile.email,
                    "logoUri" to updatedProfile.logoUri,
                    "darkMode" to updatedProfile.darkMode,
                    "language" to updatedProfile.language,
                    "fontSize" to updatedProfile.fontSize,
                    "lowStockLimit" to updatedProfile.lowStockLimit,
                    "defaultRmbRate" to updatedProfile.defaultRmbRate,
                    "lastBackupAtMillis" to updatedProfile.lastBackupAtMillis
                )
            )
            return snapshot
        }

        suspend fun restoreBackup(dao: AbmsDao, snapshot: BackupSnapshotEntity) {
            val root = JSONObject(snapshot.payloadJson)
            root.optJSONObject("profile")?.let { p ->
                val current = dao.getProfileOnce() ?: WorkspaceProfileEntity()
                dao.upsertProfile(
                    current.copy(
                        companyName = p.optString("companyName", current.companyName),
                        address = p.optString("address", ""),
                        phones = p.optString("phones", ""),
                        email = p.optString("email", ""),
                        logoUri = p.optString("logoUri", ""),
                        darkMode = p.optBoolean("darkMode", true),
                        language = p.optString("language", "EN"),
                        fontSize = p.optString("fontSize", "MEDIUM"),
                        lowStockLimit = p.optDouble("lowStockLimit", 100.0),
                        defaultRmbRate = p.optDouble("defaultRmbRate", 39.5),
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
            }

            fun restoreArray(key: String, block: (JSONObject) -> Unit) {
                val arr: JSONArray = root.optJSONArray(key) ?: return
                for (i in 0 until arr.length()) {
                    block(arr.getJSONObject(i))
                }
            }

            dao.clearMasterData()
            val masterList = mutableListOf<MasterDataEntity>()
            restoreArray("masterData") { m ->
                masterList.add(
                    MasterDataEntity(
                        id = m.optString("id"),
                        masterType = m.optString("masterType"),
                        name = m.optString("name"),
                        normalizedName = m.optString("normalizedName")
                    )
                )
            }
            if (masterList.isNotEmpty()) dao.upsertMasterDataList(masterList)

            dao.clearParties()
            val partyList = mutableListOf<PartyEntity>()
            restoreArray("parties") { p ->
                partyList.add(
                    PartyEntity(
                        id = p.optString("id"),
                        partyType = p.optString("partyType", "CUSTOMER"),
                        name = p.optString("name"),
                        phone = p.optString("phone"),
                        city = p.optString("city"),
                        address = p.optString("address"),
                        email = p.optString("email"),
                        openingBalance = p.optDouble("openingBalance", 0.0),
                        notes = p.optString("notes")
                    )
                )
            }
            if (partyList.isNotEmpty()) dao.upsertParties(partyList)

            dao.clearInventory()
            val invList = mutableListOf<InventoryEntity>()
            restoreArray("inventory") { it ->
                invList.add(
                    InventoryEntity(
                        id = it.optString("id"),
                        skuId = it.optString("skuId"),
                        skuName = it.optString("skuName"),
                        category = it.optString("category"),
                        subCategory = it.optString("subCategory"),
                        colour = it.optString("colour"),
                        size = it.optString("size"),
                        shape = it.optString("shape"),
                        oneTp = it.optString("oneTp"),
                        unit = it.optString("unit"),
                        batchNo = it.optString("batchNo"),
                        centRmb = it.optDouble("centRmb", 0.0),
                        pricePkr = it.optDouble("pricePkr", 0.0),
                        ferigdAmount = it.optDouble("ferigdAmount", 0.0),
                        ferigdMode = it.optString("ferigdMode", "By Sea"),
                        rmbToPkrRate = it.optDouble("rmbToPkrRate", 0.0),
                        costPkr = it.optDouble("costPkr", 0.0),
                        openingQty = it.optDouble("openingQty", 0.0),
                        inHandQty = it.optDouble("inHandQty", 0.0),
                        recDate = it.optString("recDate"),
                        remarks = it.optString("remarks"),
                        supplierName = it.optString("supplierName"),
                        qrPayload = it.optString("qrPayload"),
                        createdByCode = it.optString("createdByCode")
                    )
                )
            }
            if (invList.isNotEmpty()) dao.upsertInventoryList(invList)

            dao.clearTransactions()
            val txList = mutableListOf<TransactionEntity>()
            restoreArray("transactions") { tx ->
                txList.add(
                    TransactionEntity(
                        id = tx.optString("id"),
                        txType = tx.optString("txType", "SALE"),
                        invoiceNo = tx.optString("invoiceNo"),
                        partyId = tx.optString("partyId"),
                        partyName = tx.optString("partyName"),
                        partyPhone = tx.optString("partyPhone"),
                        shipmentMode = tx.optString("shipmentMode"),
                        paymentMethod = tx.optString("paymentMethod", "CASH"),
                        totalAmount = tx.optDouble("totalAmount", 0.0),
                        paidAmount = tx.optDouble("paidAmount", 0.0),
                        balanceAmount = tx.optDouble("balanceAmount", 0.0),
                        dispatched = tx.optBoolean("dispatched", false),
                        returnForInvoice = tx.optString("returnForInvoice"),
                        remarks = tx.optString("remarks"),
                        itemsJson = tx.optString("itemsJson", "[]"),
                        createdByCode = tx.optString("createdByCode"),
                        txDate = tx.optString("txDate")
                    )
                )
            }
            if (txList.isNotEmpty()) dao.upsertTransactions(txList)

            dao.clearShipments()
            val shipList = mutableListOf<ShipmentEntity>()
            restoreArray("shipments") { s ->
                shipList.add(
                    ShipmentEntity(
                        id = s.optString("id"),
                        shipmentDate = s.optString("shipmentDate"),
                        mode = s.optString("mode", "By Sea"),
                        boxes = s.optInt("boxes", 0),
                        weightKg = s.optDouble("weightKg", 0.0),
                        detail = s.optString("detail"),
                        supplierName = s.optString("supplierName"),
                        rate = s.optDouble("rate", 0.0),
                        amount = s.optDouble("amount", 0.0),
                        paidAmount = s.optDouble("paidAmount", 0.0),
                        status = s.optString("status", "Pending"),
                        partyItemsJson = s.optString("partyItemsJson", "[]"),
                        paymentsJson = s.optString("paymentsJson", "[]"),
                        createdByCode = s.optString("createdByCode")
                    )
                )
            }
            if (shipList.isNotEmpty()) dao.upsertShipments(shipList)

            dao.clearImportantTasks()
            val taskList = mutableListOf<ImportantTaskEntity>()
            restoreArray("tasks") { t ->
                taskList.add(
                    ImportantTaskEntity(
                        id = t.optString("id"),
                        title = t.optString("title"),
                        note = t.optString("note"),
                        done = t.optBoolean("done", false),
                        createdByCode = t.optString("createdByCode")
                    )
                )
            }
            if (taskList.isNotEmpty()) dao.upsertImportantTasks(taskList)
        }
    }
}
