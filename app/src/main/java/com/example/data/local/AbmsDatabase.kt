package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.model.AbmsAuthSecurity
import com.example.model.AppScreen
import com.example.model.MasterDataType
import com.example.model.ReportType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        WorkspaceProfileEntity::class,
        EmployeeEntity::class,
        MasterDataEntity::class,
        PartyEntity::class,
        InventoryEntity::class,
        TransactionEntity::class,
        ShipmentEntity::class,
        ChatMessageEntity::class,
        ImportantTaskEntity::class,
        AuditLogEntity::class,
        BackupSnapshotEntity::class,
        SyncQueueEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AbmsDatabase : RoomDatabase() {
    abstract fun abmsDao(): AbmsDao

    companion object {
        @Volatile
        private var INSTANCE: AbmsDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE parties ADD COLUMN city TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE parties ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): AbmsDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AbmsDatabase::class.java,
                    "abms_database"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build().also { db ->
                        INSTANCE = db
                        CoroutineScope(Dispatchers.IO).launch {
                            seedDefaultsIfEmpty(db.abmsDao())
                        }
                    }
            }
        }

        suspend fun seedDefaultsIfEmpty(dao: AbmsDao) {
            if (dao.getProfileOnce() == null) {
                dao.upsertProfile(
                    WorkspaceProfileEntity(
                        id = "profile",
                        companyName = "ABMS",
                        address = "",
                        phones = "",
                        email = "",
                        logoUri = "",
                        darkMode = true,
                        language = "EN",
                        fontSize = "MEDIUM",
                        lowStockLimit = 100.0,
                        defaultRmbRate = 39.5,
                        lastBackupAtMillis = 0L
                    )
                )
            }

            val allScreens = AppScreen.entries.joinToString(",") { it.code }
            val allReports = ReportType.entries.joinToString(",") { it.code }
            val existingEmployees = dao.getEmployeesOnce()

            if (existingEmployees.isEmpty()) {
                dao.upsertEmployees(
                    listOf(
                        EmployeeEntity(
                            id = AbmsAuthSecurity.OWNER_ID,
                            code = AbmsAuthSecurity.OWNER_CODE,
                            name = AbmsAuthSecurity.OWNER_NAME,
                            pinHash = AbmsAuthSecurity.OWNER_PASSWORD_SHA256,
                            role = "OWNER",
                            canEdit = true,
                            canDelete = true,
                            canChat = true,
                            fingerprintEnabled = false,
                            allowedScreensCsv = allScreens,
                            allowedReportsCsv = allReports
                        ),
                        EmployeeEntity(
                            id = "emp_staff_101",
                            code = "EMP-101",
                            name = "Staff 101",
                            pinHash = "1111",
                            role = "STAFF",
                            canEdit = true,
                            canDelete = false,
                            canChat = true,
                            fingerprintEnabled = false,
                            allowedScreensCsv = listOf(
                                AppScreen.DASHBOARD.code,
                                AppScreen.SALE.code,
                                AppScreen.PURCHASE.code,
                                AppScreen.INVENTORY.code,
                                AppScreen.CHAT.code,
                                AppScreen.DIRECTORY.code
                            ).joinToString(","),
                            allowedReportsCsv = listOf(
                                ReportType.SALE.code,
                                ReportType.STOCK.code,
                                ReportType.CUSTOMER_LEDGER.code
                            ).joinToString(",")
                        )
                    )
                )
            } else {
                val owner = existingEmployees.firstOrNull { it.id == AbmsAuthSecurity.OWNER_ID }
                if (owner != null && (
                        owner.pinHash == "4829" ||
                            owner.pinHash != AbmsAuthSecurity.OWNER_PASSWORD_SHA256 ||
                            owner.role != "OWNER" ||
                            !owner.canEdit ||
                            !owner.canDelete ||
                            owner.allowedScreensCsv != allScreens ||
                            owner.allowedReportsCsv != allReports
                        )
                ) {
                    dao.upsertEmployees(
                        listOf(
                            owner.copy(
                                code = AbmsAuthSecurity.OWNER_CODE,
                                name = AbmsAuthSecurity.OWNER_NAME,
                                pinHash = AbmsAuthSecurity.OWNER_PASSWORD_SHA256,
                                role = "OWNER",
                                canEdit = true,
                                canDelete = true,
                                canChat = true,
                                fingerprintEnabled = false,
                                allowedScreensCsv = allScreens,
                                allowedReportsCsv = allReports
                            )
                        )
                    )
                }
            }

            if (dao.getMasterDataOnce().isEmpty()) {
                val defaults = listOf(
                    MasterDataType.ITEM_UNIT to listOf("Pcs", "Kg", "Gram", "Box", "Dozen"),
                    MasterDataType.SHIPMENT_MODE to listOf("By Sea", "By Air"),
                    MasterDataType.CATEGORY to listOf("Jewelry", "Beads", "Stones", "Accessories"),
                    MasterDataType.SUB_CATEGORY to listOf("Ring", "Chain", "Bangle", "Pendant"),
                    MasterDataType.COLOUR to listOf("Gold", "Silver", "Rose Gold", "Black"),
                    MasterDataType.SIZE to listOf("Small", "Medium", "Large", "Free Size"),
                    MasterDataType.SHAPE to listOf("Round", "Oval", "Square", "Diamond"),
                    MasterDataType.ONE_TP to listOf("1TP", "2TP", "Standard")
                )
                val entities = mutableListOf<MasterDataEntity>()
                defaults.forEach { (type, values) ->
                    values.forEach { value ->
                        val norm = value.trim().lowercase()
                        val safeId = "${type.code}_${norm.replace(Regex("[^a-z0-9]+"), "_")}"
                        entities.add(
                            MasterDataEntity(
                                id = safeId,
                                masterType = type.code,
                                name = value,
                                normalizedName = norm
                            )
                        )
                    }
                }
                dao.upsertMasterDataList(entities)
            }
        }
    }
}
