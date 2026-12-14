package com.example.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.R
import com.example.data.local.*
import com.example.model.SyncStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

class FirebaseSyncManager(
    private val context: Context,
    private val dao: AbmsDao,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    ),
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val listeners = mutableListOf<ListenerRegistration>()
    private var listeningUid: String? = null

    private val _isOnline = MutableStateFlow(checkCurrentNetwork())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _syncStatus = MutableStateFlow(SyncStatus.LOCAL_ONLY)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private val _lastSyncError = MutableStateFlow<String?>(null)
    val lastSyncError: StateFlow<String?> = _lastSyncError.asStateFlow()

    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _isOnline.value = true
            scope.launch { drainSyncQueue() }
        }

        override fun onLost(network: Network) {
            _isOnline.value = checkCurrentNetwork()
            updateStatusBadge()
        }
    }

    init {
        try {
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager.registerNetworkCallback(req, networkCallback)
        } catch (e: Exception) {
            Log.w(TAG, "Network callback registration failed: ${e.message}")
        }
        updateStatusBadge()
    }

    private fun checkCurrentNetwork(): Boolean {
        return try {
            val active = connectivityManager.activeNetwork ?: return false
            val caps = connectivityManager.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            false
        }
    }

    private fun updateStatusBadge() {
        val uid = auth.currentUser?.uid
        _syncStatus.value = when {
            !_isOnline.value -> SyncStatus.OFFLINE
            uid.isNullOrBlank() -> SyncStatus.LOCAL_ONLY
            else -> SyncStatus.SYNCED
        }
    }

    fun startSyncForUser(uid: String) {
        if (uid.isBlank()) return
        if (listeningUid == uid && listeners.isNotEmpty()) {
            scope.launch { drainSyncQueue() }
            return
        }
        stopSync()
        listeningUid = uid

        attachCollectionListener(uid, "workspace") { docs ->
            val profileDoc = docs.firstOrNull { it.id == "profile" } ?: return@attachCollectionListener
            val remoteUpdated = profileDoc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
            val local = dao.getProfileOnce()
            if (local == null || remoteUpdated > local.updatedAtMillis) {
                dao.upsertProfile(
                    WorkspaceProfileEntity(
                        id = "profile",
                        companyName = profileDoc.getString("companyName") ?: "ABMS",
                        address = profileDoc.getString("address") ?: "",
                        phones = profileDoc.getString("phones") ?: "",
                        email = profileDoc.getString("email") ?: "",
                        logoUri = profileDoc.getString("logoUri") ?: "",
                        darkMode = profileDoc.getBoolean("darkMode") ?: true,
                        language = profileDoc.getString("language") ?: "EN",
                        fontSize = profileDoc.getString("fontSize") ?: "MEDIUM",
                        lowStockLimit = profileDoc.getDouble("lowStockLimit") ?: 100.0,
                        defaultRmbRate = profileDoc.getDouble("defaultRmbRate") ?: 39.5,
                        lastBackupAtMillis = profileDoc.getLong("lastBackupAtMillis") ?: 0L,
                        updatedAtMillis = remoteUpdated
                    )
                )
            }
        }

        attachCollectionListener(uid, "employees") { docs ->
            val allScreens = com.example.model.AppScreen.entries.joinToString(",") { it.code }
            val allReports = com.example.model.ReportType.entries.joinToString(",") { it.code }
            val remote = docs.map { d ->
                val isLockedOwner = d.id == com.example.model.AbmsAuthSecurity.OWNER_ID
                val rawPin = d.getString("pinHash") ?: "1111"
                EmployeeEntity(
                    id = d.id,
                    code = if (isLockedOwner) com.example.model.AbmsAuthSecurity.OWNER_CODE else (d.getString("code") ?: ""),
                    name = if (isLockedOwner) com.example.model.AbmsAuthSecurity.OWNER_NAME else (d.getString("name") ?: ""),
                    pinHash = if (isLockedOwner) com.example.model.AbmsAuthSecurity.OWNER_PASSWORD_SHA256 else rawPin,
                    role = if (isLockedOwner) "OWNER" else (d.getString("role") ?: "STAFF"),
                    canEdit = if (isLockedOwner) true else (d.getBoolean("canEdit") ?: false),
                    canDelete = if (isLockedOwner) true else (d.getBoolean("canDelete") ?: false),
                    canChat = if (isLockedOwner) true else (d.getBoolean("canChat") ?: true),
                    fingerprintEnabled = if (isLockedOwner) false else (d.getBoolean("fingerprintEnabled") ?: false),
                    allowedScreensCsv = if (isLockedOwner) allScreens else (d.getString("allowedScreensCsv") ?: ""),
                    allowedReportsCsv = if (isLockedOwner) allReports else (d.getString("allowedReportsCsv") ?: ""),
                    updatedAtMillis = d.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
                )
            }
            if (remote.isNotEmpty()) dao.upsertEmployees(remote)
        }

        attachCollectionListener(uid, "master_data") { docs ->
            val remote = docs.map { d ->
                MasterDataEntity(
                    id = d.id,
                    masterType = d.getString("masterType") ?: "",
                    name = d.getString("name") ?: "",
                    normalizedName = d.getString("normalizedName") ?: "",
                    updatedAtMillis = d.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
                )
            }
            if (remote.isNotEmpty()) dao.upsertMasterDataList(remote)
        }

        attachCollectionListener(uid, "parties") { docs ->
            val remote = docs.map { d ->
                PartyEntity(
                    id = d.id,
                    partyType = d.getString("partyType") ?: "CUSTOMER",
                    name = d.getString("name") ?: "",
                    phone = d.getString("phone") ?: "",
                    city = d.getString("city") ?: "",
                    address = d.getString("address") ?: "",
                    email = d.getString("email") ?: "",
                    openingBalance = d.getDouble("openingBalance") ?: 0.0,
                    notes = d.getString("notes") ?: "",
                    updatedAtMillis = d.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
                )
            }
            if (remote.isNotEmpty()) dao.upsertParties(remote)
        }

        attachCollectionListener(uid, "inventory") { docs ->
            val remote = docs.map { d ->
                InventoryEntity(
                    id = d.id,
                    skuId = d.getString("skuId") ?: "",
                    skuName = d.getString("skuName") ?: "",
                    category = d.getString("category") ?: "",
                    subCategory = d.getString("subCategory") ?: "",
                    colour = d.getString("colour") ?: "",
                    size = d.getString("size") ?: "",
                    shape = d.getString("shape") ?: "",
                    oneTp = d.getString("oneTp") ?: "",
                    unit = d.getString("unit") ?: "",
                    batchNo = d.getString("batchNo") ?: "",
                    centRmb = d.getDouble("centRmb") ?: 0.0,
                    pricePkr = d.getDouble("pricePkr") ?: 0.0,
                    ferigdAmount = d.getDouble("ferigdAmount") ?: 0.0,
                    ferigdMode = d.getString("ferigdMode") ?: "By Sea",
                    rmbToPkrRate = d.getDouble("rmbToPkrRate") ?: 0.0,
                    costPkr = d.getDouble("costPkr") ?: 0.0,
                    openingQty = d.getDouble("openingQty") ?: 0.0,
                    inHandQty = d.getDouble("inHandQty") ?: 0.0,
                    recDate = d.getString("recDate") ?: "",
                    remarks = d.getString("remarks") ?: "",
                    supplierName = d.getString("supplierName") ?: "",
                    qrPayload = d.getString("qrPayload") ?: "",
                    createdByCode = d.getString("createdByCode") ?: "",
                    updatedAtMillis = d.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
                )
            }
            if (remote.isNotEmpty()) dao.upsertInventoryList(remote)
        }

        attachCollectionListener(uid, "transactions") { docs ->
            val remote = docs.map { d ->
                TransactionEntity(
                    id = d.id,
                    txType = d.getString("txType") ?: "SALE",
                    invoiceNo = d.getString("invoiceNo") ?: "",
                    partyId = d.getString("partyId") ?: "",
                    partyName = d.getString("partyName") ?: "",
                    partyPhone = d.getString("partyPhone") ?: "",
                    shipmentMode = d.getString("shipmentMode") ?: "",
                    paymentMethod = d.getString("paymentMethod") ?: "CASH",
                    totalAmount = d.getDouble("totalAmount") ?: 0.0,
                    paidAmount = d.getDouble("paidAmount") ?: 0.0,
                    balanceAmount = d.getDouble("balanceAmount") ?: 0.0,
                    dispatched = d.getBoolean("dispatched") ?: false,
                    returnForInvoice = d.getString("returnForInvoice") ?: "",
                    remarks = d.getString("remarks") ?: "",
                    itemsJson = d.getString("itemsJson") ?: "[]",
                    createdByCode = d.getString("createdByCode") ?: "",
                    txDate = d.getString("txDate") ?: "",
                    updatedAtMillis = d.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
                )
            }
            if (remote.isNotEmpty()) dao.upsertTransactions(remote)
        }

        attachCollectionListener(uid, "shipments") { docs ->
            val remote = docs.map { d ->
                ShipmentEntity(
                    id = d.id,
                    shipmentDate = d.getString("shipmentDate") ?: "",
                    mode = d.getString("mode") ?: "By Sea",
                    boxes = (d.getLong("boxes") ?: 0L).toInt(),
                    weightKg = d.getDouble("weightKg") ?: 0.0,
                    detail = d.getString("detail") ?: "",
                    supplierName = d.getString("supplierName") ?: "",
                    rate = d.getDouble("rate") ?: 0.0,
                    amount = d.getDouble("amount") ?: 0.0,
                    paidAmount = d.getDouble("paidAmount") ?: 0.0,
                    status = d.getString("status") ?: "Pending",
                    partyItemsJson = d.getString("partyItemsJson") ?: "[]",
                    paymentsJson = d.getString("paymentsJson") ?: "[]",
                    createdByCode = d.getString("createdByCode") ?: "",
                    updatedAtMillis = d.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
                )
            }
            if (remote.isNotEmpty()) dao.upsertShipments(remote)
        }

        attachCollectionListener(uid, "chat_messages") { docs ->
            val remote = docs.map { d ->
                ChatMessageEntity(
                    id = d.id,
                    roomId = d.getString("roomId") ?: "",
                    roomTitle = d.getString("roomTitle") ?: "",
                    groupChat = d.getBoolean("groupChat") ?: false,
                    senderCode = d.getString("senderCode") ?: "",
                    senderName = d.getString("senderName") ?: "",
                    msgType = d.getString("msgType") ?: "TEXT",
                    text = d.getString("text") ?: "",
                    attachmentName = d.getString("attachmentName") ?: "",
                    attachmentUri = d.getString("attachmentUri") ?: "",
                    attachmentSizeBytes = d.getLong("attachmentSizeBytes") ?: 0L,
                    refId = d.getString("refId") ?: "",
                    sentAtMillis = d.getLong("sentAtMillis") ?: 0L,
                    pendingSync = false,
                    updatedAtMillis = d.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
                )
            }
            if (remote.isNotEmpty()) dao.upsertChatMessages(remote)
        }

        attachCollectionListener(uid, "important_tasks") { docs ->
            val remote = docs.map { d ->
                ImportantTaskEntity(
                    id = d.id,
                    title = d.getString("title") ?: "",
                    note = d.getString("note") ?: "",
                    done = d.getBoolean("done") ?: false,
                    createdByCode = d.getString("createdByCode") ?: "",
                    updatedAtMillis = d.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
                )
            }
            if (remote.isNotEmpty()) dao.upsertImportantTasks(remote)
        }

        attachCollectionListener(uid, "audit_logs") { docs ->
            val remote = docs.map { d ->
                AuditLogEntity(
                    id = d.id,
                    actorCode = d.getString("actorCode") ?: "",
                    actorName = d.getString("actorName") ?: "",
                    actionType = d.getString("actionType") ?: "",
                    entityType = d.getString("entityType") ?: "",
                    entityId = d.getString("entityId") ?: "",
                    summary = d.getString("summary") ?: "",
                    overrideReason = d.getString("overrideReason") ?: "",
                    createdAtMillis = d.getLong("createdAtMillis") ?: 0L
                )
            }
            if (remote.isNotEmpty()) dao.insertAuditLogs(remote)
        }

        scope.launch {
            drainSyncQueue()
        }
        updateStatusBadge()
    }

    private fun attachCollectionListener(
        uid: String,
        collection: String,
        onSnapshot: suspend (List<DocumentSnapshot>) -> Unit
    ) {
        val path = "users/$uid/$collection"
        val reg = db.collection("users").document(uid).collection(collection)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.LIST, path)
                        _lastSyncError.value = error.localizedMessage
                    }
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    scope.launch {
                        try {
                            onSnapshot(snapshot.documents)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.w(TAG, "Error applying snapshot for $collection: ${e.message}")
                        }
                    }
                }
            }
        listeners.add(reg)
    }

    fun stopSync() {
        listeners.forEach { it.remove() }
        listeners.clear()
        listeningUid = null
        updateStatusBadge()
    }

    suspend fun enqueueAndSync(collection: String, docId: String, operation: String, payload: Map<String, Any?>) {
        val cleanDocId = docId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val json = JSONObject().apply {
            payload.forEach { (k, v) -> if (v != null) put(k, v) }
        }.toString()
        dao.enqueueSync(
            SyncQueueEntity(
                queueKey = "$collection:$cleanDocId",
                collectionName = collection,
                docId = cleanDocId,
                operation = operation,
                payloadJson = json
            )
        )
        drainSyncQueue()
    }

    suspend fun drainSyncQueue(): Result<Int> {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || !_isOnline.value) {
            updateStatusBadge()
            return Result.success(0)
        }
        val queued = dao.getSyncQueueOnce()
        if (queued.isEmpty()) {
            updateStatusBadge()
            return Result.success(0)
        }
        _syncStatus.value = SyncStatus.SYNCING
        var syncedCount = 0
        for (item in queued) {
            val docPath = "users/$uid/${item.collectionName}/${item.docId}"
            try {
                val docRef = db.collection("users").document(uid)
                    .collection(item.collectionName).document(item.docId)
                if (item.operation == "DELETE") {
                    docRef.delete().await()
                } else {
                    val map = jsonToMap(item.payloadJson, uid)
                    val exists = docRef.get().await().exists()
                    if (!exists) {
                        val createMap = map.toMutableMap().apply {
                            put("userId", uid)
                            put("createdAt", FieldValue.serverTimestamp())
                            put("updatedAt", FieldValue.serverTimestamp())
                        }.filterValues { it != null }
                        docRef.set(createMap).await()
                    } else if (item.collectionName != "audit_logs") {
                        val updateKeys = allowedUpdateKeysFor(item.collectionName)
                        val updateMap = map.filterKeys { it in updateKeys }.toMutableMap().apply {
                            put("updatedAt", FieldValue.serverTimestamp())
                        }
                        if (updateMap.isNotEmpty()) {
                            docRef.update(updateMap).await()
                        }
                    }
                }
                if (item.collectionName == "chat_messages") {
                    dao.markChatSynced(item.docId)
                }
                dao.dequeueSync(item.queueKey)
                syncedCount++
                _lastSyncError.value = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val op = if (item.operation == "DELETE") OperationType.DELETE else OperationType.WRITE
                handleFirestoreError(e, op, docPath)
                _lastSyncError.value = (e as? FirebaseFirestoreException)?.localizedMessage ?: e.localizedMessage
            }
        }
        updateStatusBadge()
        return Result.success(syncedCount)
    }

    private fun jsonToMap(jsonStr: String, uid: String): Map<String, Any?> {
        val obj = JSONObject(jsonStr)
        val result = mutableMapOf<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key == "id") continue
            val value = obj.get(key)
            if (value != JSONObject.NULL) {
                result[key] = when (value) {
                    is Int -> value.toLong()
                    else -> value
                }
            }
        }
        result["userId"] = uid
        return result
    }

    private fun allowedUpdateKeysFor(collection: String): Set<String> = when (collection) {
        "workspace" -> setOf(
            "companyName", "address", "phones", "email", "logoUri", "darkMode",
            "language", "fontSize", "lowStockLimit", "defaultRmbRate", "lastBackupAtMillis"
        )
        "employees" -> setOf(
            "code", "name", "pinHash", "role", "canEdit", "canDelete", "canChat",
            "fingerprintEnabled", "allowedScreensCsv", "allowedReportsCsv"
        )
        "master_data" -> setOf("masterType", "name", "normalizedName")
        "parties" -> setOf("partyType", "name", "phone", "city", "address", "email", "openingBalance", "notes")
        "inventory" -> setOf(
            "skuName", "centRmb", "pricePkr", "ferigdAmount", "ferigdMode", "rmbToPkrRate",
            "costPkr", "openingQty", "inHandQty", "recDate", "remarks", "supplierName"
        )
        "transactions" -> setOf(
            "paidAmount", "balanceAmount", "dispatched", "remarks", "itemsJson", "paymentMethod"
        )
        "shipments" -> setOf(
            "shipmentDate", "mode", "boxes", "weightKg", "detail", "supplierName",
            "rate", "amount", "paidAmount", "status", "partyItemsJson", "paymentsJson"
        )
        "chat_messages" -> setOf("text")
        "important_tasks" -> setOf("title", "note", "done")
        "backups" -> setOf("payloadJson", "itemCount", "txCount")
        else -> emptySet()
    }

    companion object {
        private const val TAG = "FirebaseSyncManager"
    }
}
