package com.example.data.export

import android.content.Context
import android.net.Uri
import com.example.data.local.InventoryEntity
import com.example.data.local.PartyEntity
import java.io.File
import java.io.OutputStream

data class PurchaseBulkRow(
    val rowNumber: Int,
    val itemName: String,
    val sku: String,
    val size: String,
    val qty: Double?,
    val purchasePrice: Double?,
    val salePrice: Double?,
    val vendorName: String,
    val error: String?
)

data class PartyBulkRow(
    val rowNumber: Int,
    val name: String,
    val phone: String,
    val city: String,
    val address: String,
    val openingBalance: Double?,
    val notes: String,
    val error: String?
)

/**
 * Bulk Import / Export ONLY for the 3 allowed modules:
 * 1. PURCHASE: Item Name | SKU | Size | Qty | Purchase Price | Sale Price | Vendor Name
 * 2. VENDOR:   Vendor Name | Phone | City | Address | Opening Balance | Notes
 * 3. CUSTOMER: Customer Name | Phone | City | Address | Opening Balance | Notes
 */
object AbmsBulkExcelManager {

    val PURCHASE_HEADERS = listOf(
        "Item Name",
        "SKU",
        "Size",
        "Qty",
        "Purchase Price",
        "Sale Price",
        "Vendor Name"
    )

    val PURCHASE_SAMPLE_ROWS: List<List<Any>> = listOf(
        listOf("Gold Ring 18K", "SKU-2001", "Medium", 120.0, 1850.0, 2400.0, "Al-Noor Traders"),
        listOf("Crystal Beads Pack", "SKU-2002", "Small", 80.0, 620.0, 850.0, "Shenzhen Craft Co"),
        listOf("Diamond Stone Box", "SKU-2003", "Large", 500.0, 310.0, 450.0, "Pak Gems Supply")
    )

    val VENDOR_HEADERS = listOf(
        "Vendor Name",
        "Phone",
        "City",
        "Address",
        "Opening Balance",
        "Notes"
    )

    val VENDOR_SAMPLE_ROWS: List<List<Any>> = listOf(
        listOf("Al-Noor Traders", "03001234567", "Karachi", "Tariq Road, Block 2", 25000.0, "Main Jewelry Supplier"),
        listOf("Shenzhen Craft Co", "03219876543", "Lahore", "Shah Alam Market", 0.0, "By Sea / Air Freight")
    )

    val CUSTOMER_HEADERS = listOf(
        "Customer Name",
        "Phone",
        "City",
        "Address",
        "Opening Balance",
        "Notes"
    )

    val CUSTOMER_SAMPLE_ROWS: List<List<Any>> = listOf(
        listOf("Bilal Jewellers", "03112233445", "Lahore", "Liberty Market", 15000.0, "Regular Wholesale Buyer"),
        listOf("Zainab Boutique", "03334455667", "Islamabad", "F-10 Markaz", 0.0, "Cash / Bank")
    )

    // --- PURCHASE ---

    fun writePurchaseSampleXlsx(out: OutputStream) {
        InventoryExcelHelper.writeWorkbookXlsxToStream(out, "Purchase", PURCHASE_HEADERS, PURCHASE_SAMPLE_ROWS)
    }

    fun generatePurchaseSampleXlsx(context: Context): File =
        InventoryExcelHelper.generateXlsxFile(
            context,
            "ABMS_Sample_Purchase.xlsx",
            "Purchase",
            PURCHASE_HEADERS,
            PURCHASE_SAMPLE_ROWS
        )

    fun writePurchaseExportXlsx(out: OutputStream, inventory: List<InventoryEntity>) {
        val rows = inventory.map { item ->
            listOf<Any>(
                item.skuName,
                item.skuId,
                item.size,
                item.inHandQty,
                item.costPkr,
                item.pricePkr,
                item.supplierName
            )
        }
        InventoryExcelHelper.writeWorkbookXlsxToStream(out, "Purchase Export", PURCHASE_HEADERS, rows)
    }

    fun generatePurchaseExportXlsx(context: Context, inventory: List<InventoryEntity>): File {
        val rows = inventory.map { item ->
            listOf<Any>(
                item.skuName,
                item.skuId,
                item.size,
                item.inHandQty,
                item.costPkr,
                item.pricePkr,
                item.supplierName
            )
        }
        return InventoryExcelHelper.generateXlsxFile(
            context,
            "ABMS_Purchase_Export.xlsx",
            "Purchase Export",
            PURCHASE_HEADERS,
            rows
        )
    }

    fun parsePurchaseExcel(context: Context, uri: Uri): List<PurchaseBulkRow> {
        val table = InventoryExcelHelper.readExcelOrCsvTable(context, uri)
        if (table.isEmpty()) return emptyList()

        val headerMap = mapPurchaseHeaders(table.first())
        val hasHeader = headerMap.containsKey("itemName") || headerMap.containsKey("sku")
        val startIdx = if (hasHeader) 1 else 0

        val results = mutableListOf<PurchaseBulkRow>()
        for (i in startIdx until table.size) {
            val row = table[i]
            if (row.all { it.isBlank() }) continue
            val rowNum = i + 1

            fun col(key: String, defaultIdx: Int): String {
                val idx = if (hasHeader) headerMap[key] ?: defaultIdx else defaultIdx
                return row.getOrNull(idx)?.trim() ?: ""
            }

            val itemName = col("itemName", 0)
            val sku = col("sku", 1)
            val size = col("size", 2)
            val qtyRaw = col("qty", 3)
            val buyRaw = col("purchasePrice", 4)
            val sellRaw = col("salePrice", 5)
            val vendorName = col("vendorName", 6)

            val qty = parseNumberOrNull(qtyRaw)
            val purchasePrice = parseNumberOrNull(buyRaw)
            val salePrice = if (sellRaw.isBlank()) 0.0 else parseNumberOrNull(sellRaw)

            val errors = mutableListOf<String>()
            if (itemName.isBlank()) errors.add("Item Name missing")
            if (sku.isBlank()) errors.add("SKU missing")
            if (qtyRaw.isBlank() || qty == null || qty <= 0.0) errors.add("Qty galat hai")
            if (buyRaw.isBlank() || purchasePrice == null || purchasePrice <= 0.0) errors.add("Purchase Price galat hai")
            if (salePrice == null || salePrice < 0.0) errors.add("Sale Price galat hai")

            results.add(
                PurchaseBulkRow(
                    rowNumber = rowNum,
                    itemName = itemName,
                    sku = sku,
                    size = size,
                    qty = qty,
                    purchasePrice = purchasePrice,
                    salePrice = salePrice,
                    vendorName = vendorName,
                    error = if (errors.isEmpty()) null else errors.joinToString(" | ")
                )
            )
        }
        return results
    }

    // --- VENDOR & CUSTOMER ---

    fun partyHeaders(isVendor: Boolean): List<String> = if (isVendor) VENDOR_HEADERS else CUSTOMER_HEADERS

    fun writePartySampleXlsx(out: OutputStream, isVendor: Boolean) {
        val sheet = if (isVendor) "Vendor" else "Customer"
        val headers = partyHeaders(isVendor)
        val rows = if (isVendor) VENDOR_SAMPLE_ROWS else CUSTOMER_SAMPLE_ROWS
        InventoryExcelHelper.writeWorkbookXlsxToStream(out, sheet, headers, rows)
    }

    fun generatePartySampleXlsx(context: Context, isVendor: Boolean): File {
        val fileName = if (isVendor) "ABMS_Sample_Vendor.xlsx" else "ABMS_Sample_Customer.xlsx"
        val sheet = if (isVendor) "Vendor" else "Customer"
        val headers = partyHeaders(isVendor)
        val rows = if (isVendor) VENDOR_SAMPLE_ROWS else CUSTOMER_SAMPLE_ROWS
        return InventoryExcelHelper.generateXlsxFile(context, fileName, sheet, headers, rows)
    }

    fun writePartyExportXlsx(out: OutputStream, isVendor: Boolean, parties: List<PartyEntity>) {
        val sheet = if (isVendor) "Vendors" else "Customers"
        val rows = parties.map { p ->
            listOf<Any>(p.name, p.phone, p.city, p.address, p.openingBalance, p.notes)
        }
        InventoryExcelHelper.writeWorkbookXlsxToStream(out, sheet, partyHeaders(isVendor), rows)
    }

    fun generatePartyExportXlsx(context: Context, isVendor: Boolean, parties: List<PartyEntity>): File {
        val fileName = if (isVendor) "ABMS_Vendors_Export.xlsx" else "ABMS_Customers_Export.xlsx"
        val sheet = if (isVendor) "Vendors" else "Customers"
        val rows = parties.map { p ->
            listOf<Any>(p.name, p.phone, p.city, p.address, p.openingBalance, p.notes)
        }
        return InventoryExcelHelper.generateXlsxFile(context, fileName, sheet, partyHeaders(isVendor), rows)
    }

    fun parsePartyExcel(context: Context, uri: Uri, isVendor: Boolean): List<PartyBulkRow> {
        val table = InventoryExcelHelper.readExcelOrCsvTable(context, uri)
        if (table.isEmpty()) return emptyList()

        val headerMap = mapPartyHeaders(table.first())
        val hasHeader = headerMap.containsKey("name") || headerMap.containsKey("phone")
        val startIdx = if (hasHeader) 1 else 0
        val nameLabel = if (isVendor) "Vendor Name" else "Customer Name"

        val results = mutableListOf<PartyBulkRow>()
        for (i in startIdx until table.size) {
            val row = table[i]
            if (row.all { it.isBlank() }) continue
            val rowNum = i + 1

            fun col(key: String, defaultIdx: Int): String {
                val idx = if (hasHeader) headerMap[key] ?: defaultIdx else defaultIdx
                return row.getOrNull(idx)?.trim() ?: ""
            }

            val name = col("name", 0)
            val phone = col("phone", 1)
            val city = col("city", 2)
            val address = col("address", 3)
            val balRaw = col("openingBalance", 4)
            val notes = col("notes", 5)

            val bal = if (balRaw.isBlank()) 0.0 else parseNumberOrNull(balRaw)
            val phoneDigits = phone.filter { it.isDigit() }

            val errors = mutableListOf<String>()
            if (name.isBlank()) errors.add("$nameLabel missing")
            if (phone.isBlank()) {
                errors.add("Phone missing")
            } else if (phoneDigits.length < 5) {
                errors.add("Phone galat hai")
            }
            if (bal == null) errors.add("Opening Balance galat hai")

            results.add(
                PartyBulkRow(
                    rowNumber = rowNum,
                    name = name,
                    phone = phone,
                    city = city,
                    address = address,
                    openingBalance = bal,
                    notes = notes,
                    error = if (errors.isEmpty()) null else errors.joinToString(" | ")
                )
            )
        }
        return results
    }

    private fun mapPurchaseHeaders(headerRow: List<String>): Map<String, Int> {
        val map = mutableMapOf<String, Int>()
        headerRow.forEachIndexed { idx, raw ->
            when (raw.trim().lowercase().replace(Regex("[^a-z0-9]+"), "")) {
                "itemname", "name", "productname", "skuname" -> map["itemName"] = idx
                "sku", "skuid", "itemcode", "code" -> map["sku"] = idx
                "size" -> map["size"] = idx
                "qty", "quantity", "openingstock", "stock" -> map["qty"] = idx
                "purchaseprice", "cost", "costprice", "pricepkr", "costpkr" -> map["purchasePrice"] = idx
                "saleprice", "sellingprice", "mrp" -> map["salePrice"] = idx
                "vendorname", "vendor", "suppliername", "supplier" -> map["vendorName"] = idx
            }
        }
        return map
    }

    private fun mapPartyHeaders(headerRow: List<String>): Map<String, Int> {
        val map = mutableMapOf<String, Int>()
        headerRow.forEachIndexed { idx, raw ->
            when (raw.trim().lowercase().replace(Regex("[^a-z0-9]+"), "")) {
                "vendorname", "customername", "name", "partyname" -> map["name"] = idx
                "phone", "phonenumber", "mobile", "number", "whatsapp" -> map["phone"] = idx
                "city", "town" -> map["city"] = idx
                "address", "location" -> map["address"] = idx
                "openingbalance", "balance", "ob" -> map["openingBalance"] = idx
                "notes", "note", "remarks", "comment" -> map["notes"] = idx
            }
        }
        return map
    }

    private fun parseNumberOrNull(raw: String): Double? {
        val clean = raw.replace(",", "").replace("PKR", "", ignoreCase = true).trim()
        if (clean.isBlank()) return null
        return clean.toDoubleOrNull()
    }
}
