package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AbmsDao {
    // Workspace Profile
    @Query("SELECT * FROM workspace_profile WHERE id = 'profile' LIMIT 1")
    fun observeProfile(): Flow<WorkspaceProfileEntity?>

    @Query("SELECT * FROM workspace_profile WHERE id = 'profile' LIMIT 1")
    suspend fun getProfileOnce(): WorkspaceProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: WorkspaceProfileEntity)

    // Employees
    @Query("SELECT * FROM employees ORDER BY role DESC, name ASC")
    fun observeEmployees(): Flow<List<EmployeeEntity>>

    @Query("SELECT * FROM employees")
    suspend fun getEmployeesOnce(): List<EmployeeEntity>

    @Query("SELECT * FROM employees WHERE LOWER(code) = LOWER(:code) LIMIT 1")
    suspend fun findEmployeeByCode(code: String): EmployeeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmployee(employee: EmployeeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmployees(employees: List<EmployeeEntity>)

    @Query("DELETE FROM employees WHERE id = :id")
    suspend fun deleteEmployee(id: String)

    // Master Data
    @Query("SELECT * FROM master_data ORDER BY masterType ASC, name ASC")
    fun observeMasterData(): Flow<List<MasterDataEntity>>

    @Query("SELECT * FROM master_data")
    suspend fun getMasterDataOnce(): List<MasterDataEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMasterData(item: MasterDataEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMasterDataList(items: List<MasterDataEntity>)

    @Query("DELETE FROM master_data WHERE id = :id")
    suspend fun deleteMasterData(id: String)

    // Parties
    @Query("SELECT * FROM parties ORDER BY name ASC")
    fun observeParties(): Flow<List<PartyEntity>>

    @Query("SELECT * FROM parties")
    suspend fun getPartiesOnce(): List<PartyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertParty(party: PartyEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertParties(parties: List<PartyEntity>)

    @Query("DELETE FROM parties WHERE id = :id")
    suspend fun deleteParty(id: String)

    // Inventory
    @Query("SELECT * FROM inventory_items ORDER BY updatedAtMillis DESC")
    fun observeInventory(): Flow<List<InventoryEntity>>

    @Query("SELECT * FROM inventory_items")
    suspend fun getInventoryOnce(): List<InventoryEntity>

    @Query("SELECT * FROM inventory_items WHERE id = :id LIMIT 1")
    suspend fun getInventoryById(id: String): InventoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInventory(item: InventoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInventoryList(items: List<InventoryEntity>)

    @Query("DELETE FROM inventory_items WHERE id = :id")
    suspend fun deleteInventory(id: String)

    // Transactions
    @Query("SELECT * FROM transactions ORDER BY txDate DESC, updatedAtMillis DESC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions")
    suspend fun getTransactionsOnce(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(tx: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransactions(txs: List<TransactionEntity>)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransaction(id: String)

    // Shipments
    @Query("SELECT * FROM shipments ORDER BY shipmentDate DESC, updatedAtMillis DESC")
    fun observeShipments(): Flow<List<ShipmentEntity>>

    @Query("SELECT * FROM shipments")
    suspend fun getShipmentsOnce(): List<ShipmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShipment(shipment: ShipmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShipments(shipments: List<ShipmentEntity>)

    @Query("DELETE FROM shipments WHERE id = :id")
    suspend fun deleteShipment(id: String)

    // Chat Messages
    @Query("SELECT * FROM chat_messages ORDER BY sentAtMillis ASC")
    fun observeChatMessages(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages")
    suspend fun getChatMessagesOnce(): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChatMessage(message: ChatMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChatMessages(messages: List<ChatMessageEntity>)

    @Query("UPDATE chat_messages SET pendingSync = 0 WHERE id = :id")
    suspend fun markChatSynced(id: String)

    // Important Tasks
    @Query("SELECT * FROM important_tasks ORDER BY done ASC, updatedAtMillis DESC")
    fun observeImportantTasks(): Flow<List<ImportantTaskEntity>>

    @Query("SELECT * FROM important_tasks")
    suspend fun getImportantTasksOnce(): List<ImportantTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertImportantTask(task: ImportantTaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertImportantTasks(tasks: List<ImportantTaskEntity>)

    @Query("DELETE FROM important_tasks WHERE id = :id")
    suspend fun deleteImportantTask(id: String)

    // Audit Logs
    @Query("SELECT * FROM audit_logs ORDER BY createdAtMillis DESC")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs")
    suspend fun getAuditLogsOnce(): List<AuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLogs(logs: List<AuditLogEntity>)

    // Backups (30-day rolling)
    @Query("SELECT * FROM backup_snapshots ORDER BY createdAtMillis DESC")
    fun observeBackups(): Flow<List<BackupSnapshotEntity>>

    @Query("SELECT * FROM backup_snapshots")
    suspend fun getBackupsOnce(): List<BackupSnapshotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBackup(backup: BackupSnapshotEntity)

    @Query("DELETE FROM backup_snapshots WHERE createdAtMillis < :cutoffMillis")
    suspend fun deleteBackupsOlderThan(cutoffMillis: Long)

    // Offline Sync Queue
    @Query("SELECT * FROM sync_queue ORDER BY createdAtMillis ASC")
    fun observeSyncQueue(): Flow<List<SyncQueueEntity>>

    @Query("SELECT * FROM sync_queue ORDER BY createdAtMillis ASC")
    suspend fun getSyncQueueOnce(): List<SyncQueueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueSync(item: SyncQueueEntity)

    @Query("DELETE FROM sync_queue WHERE queueKey = :queueKey")
    suspend fun dequeueSync(queueKey: String)

    // Clear operational tables during full restore
    @Query("DELETE FROM master_data")
    suspend fun clearMasterData()

    @Query("DELETE FROM parties")
    suspend fun clearParties()

    @Query("DELETE FROM inventory_items")
    suspend fun clearInventory()

    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    @Query("DELETE FROM shipments")
    suspend fun clearShipments()

    @Query("DELETE FROM important_tasks")
    suspend fun clearImportantTasks()
}
