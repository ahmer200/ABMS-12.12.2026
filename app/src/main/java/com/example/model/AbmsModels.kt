package com.example.model

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max

enum class AppLanguage(val code: String, val label: String) {
    EN("EN", "English"),
    UR("UR", "اردو")
}

enum class AppFontSize(val code: String, val scale: Float) {
    SMALL("SMALL", 0.86f),
    MEDIUM("MEDIUM", 1.0f),
    LARGE("LARGE", 1.18f)
}

enum class EmployeeRole(val code: String) {
    OWNER("OWNER"),
    STAFF("STAFF")
}

enum class PaymentMethod(val code: String, val labelEn: String, val labelUr: String) {
    CASH("CASH", "Cash", "نقد"),
    BANK("BANK", "Bank", "بینک"),
    JAZZCASH("JAZZCASH", "JazzCash", "جاز کیش"),
    EASYPAISA("EASYPAISA", "EasyPaisa", "ایزی پیسہ")
}

enum class TransactionType(val code: String) {
    SALE("SALE"),
    PURCHASE("PURCHASE"),
    RETURN("RETURN"),
    PAYMENT("PAYMENT"),
    EXPENSE("EXPENSE"),
    CARRY("CARRY")
}

enum class PartyType(val code: String) {
    CUSTOMER("CUSTOMER"),
    VENDOR("VENDOR")
}

enum class MasterDataType(val code: String, val labelEn: String, val labelUr: String) {
    CATEGORY("CATEGORY", "Category", "کیٹیگری"),
    SUB_CATEGORY("SUB_CATEGORY", "Sub Category", "سب کیٹیگری"),
    ITEM_UNIT("ITEM_UNIT", "Item Unit", "یونٹ"),
    COLOUR("COLOUR", "Colour", "رنگ"),
    SIZE("SIZE", "Size", "سائز"),
    SHAPE("SHAPE", "Shape", "شکل"),
    ONE_TP("ONE_TP", "1TP", "1TP"),
    SUPPLIER("SUPPLIER", "Supplier", "سپلائر"),
    SHIPMENT_MODE("SHIPMENT_MODE", "Shipment Mode", "شپمنٹ موڈ")
}

enum class ChatMsgType(val code: String) {
    TEXT("TEXT"),
    PHOTO("PHOTO"),
    PDF("PDF"),
    INVOICE("INVOICE"),
    QR("QR"),
    VOICE("VOICE")
}

enum class AppScreen(val code: String, val titleEn: String, val titleUr: String) {
    DASHBOARD("DASHBOARD", "Dashboard", "ڈیش بورڈ"),
    PURCHASE("PURCHASE", "Purchase", "خریداری"),
    SALE("SALE", "Sale", "فروخت"),
    INVENTORY("INVENTORY", "Inventory", "اسٹاک"),
    SHIPMENTS("SHIPMENTS", "Shipments", "شپمنٹس"),
    REPORTS("REPORTS", "Reports", "رپورٹس"),
    CHAT("CHAT", "Chat", "چیٹ"),
    DIRECTORY("DIRECTORY", "Directory", "ڈائریکٹری"),
    DAILY_CLOSING("DAILY_CLOSING", "Daily Closing", "ڈیلی کلوزنگ"),
    SETTINGS("SETTINGS", "Settings", "سیٹنگز")
}

enum class ReportType(val number: Int, val code: String, val titleEn: String, val titleUr: String) {
    SALE(1, "R1_SALE", "1. Sale Report", "1. سیل رپورٹ"),
    PURCHASE(2, "R2_PURCHASE", "2. Purchase Report", "2. خریداری رپورٹ"),
    STOCK(3, "R3_STOCK", "3. Stock Report", "3. اسٹاک رپورٹ"),
    PROFIT(4, "R4_PROFIT", "4. Profit Report", "4. منافع رپورٹ"),
    SHIPMENT(5, "R5_SHIPMENT", "5. Shipment Report", "5. شپمنٹ رپورٹ"),
    PAYMENT_DUE(6, "R6_PAYMENT_DUE", "6. Payment Due", "6. واجب الادا رقم"),
    VENDOR_LEDGER(7, "R7_VENDOR_LEDGER", "7. Vendor Balance Ledger", "7. سپلائر لیجر"),
    CUSTOMER_LEDGER(8, "R8_CUSTOMER_LEDGER", "8. Customer Balance Ledger", "8. کسٹمر لیجر"),
    ITEM_POSTMORTEM(9, "R9_ITEM_POSTMORTEM", "9. Item Postmortem", "9. آئٹم پوسٹ مارٹم"),
    DISPATCH_STATUS(10, "R10_DISPATCH", "10. Invoice Dispatched / Not Dispatched", "10. انوائس ڈسپیچ"),
    EXTRA_EXPENSE(11, "R11_EXPENSE", "11. Extra Expense", "11. اضافی اخراجات"),
    CARRY(12, "R12_CARRY", "12. Carry Report", "12. کیری رپورٹ"),
    BANK(13, "R13_BANK", "13. Bank & Digital Report", "13. بینک اور ڈیجیٹل رپورٹ")
}

enum class SyncStatus {
    OFFLINE,
    SYNCING,
    SYNCED,
    LOCAL_ONLY
}

data class SaleCartLine(
    val itemId: String,
    val skuId: String,
    val skuName: String,
    val qty: Double,
    val costPkr: Double,
    val unitPrice: Double,
    val inHandBefore: Double,
    val pricingLabel: String
) {
    val lineTotal: Double get() = qty * unitPrice
}

data class ShipmentPartyItem(
    val partyName: String,
    val itemName: String,
    val qty: Double,
    val weightKg: Double,
    val amount: Double
)

data class ShipmentPaymentEntry(
    val date: String,
    val amount: Double,
    val method: String,
    val note: String
)

object AbmsDateUtils {
    private val pktZone = TimeZone.getTimeZone("Asia/Karachi")

    fun todayIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = pktZone
        return sdf.format(Date())
    }

    fun formatDateTime(millis: Long): String {
        if (millis <= 0L) return "-"
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        sdf.timeZone = pktZone
        return sdf.format(Date(millis))
    }

    /**
     * Requirement 5: Days = Today - Shipment Date + 1 daily.
     */
    fun calculateShipmentDays(shipmentDateIso: String): Int {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = pktZone
                isLenient = false
            }
            val parsed = sdf.parse(shipmentDateIso.trim()) ?: return 1
            val shipCal = Calendar.getInstance(pktZone).apply {
                time = parsed
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val todayCal = Calendar.getInstance(pktZone).apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val diffDays = ((todayCal.timeInMillis - shipCal.timeInMillis) / 86_400_000L).toInt()
            max(1, diffDays + 1)
        } catch (_: Exception) {
            1
        }
    }

    fun millisUntilNext3AmPkt(): Long {
        val now = Calendar.getInstance(pktZone)
        val target = Calendar.getInstance(pktZone).apply {
            set(Calendar.HOUR_OF_DAY, 3)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) {
                add(Calendar.DAY_OF_MONTH, 1)
            }
        }
        return max(60_000L, target.timeInMillis - now.timeInMillis)
    }

    fun formatMoney(value: Double): String {
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = 2
        }
        return nf.format(value)
    }
}

object AbmsAuthSecurity {
    const val OWNER_ID = "emp_ahmer"
    const val OWNER_EMAIL = "ahmer.iqbal.khan@gmail.com"
    const val OWNER_CODE = "ABMS-AHMER-4829"
    const val OWNER_NAME = "Ahmer"
    const val OWNER_PASSWORD_SHA256 = "2fa20227808708eaeec704ff49a92bbec545ca6054048221be8078038a2ed195"

    fun sha256Hex(input: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

