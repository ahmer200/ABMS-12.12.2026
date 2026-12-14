package com.example

import com.example.data.export.AbmsBulkExcelManager
import com.example.data.export.AbmsFullWorkbookExporter
import com.example.data.local.*
import com.example.model.AbmsDateUtils
import com.example.model.EmployeeRole
import com.example.model.PartyType
import com.example.model.PaymentMethod
import com.example.model.SaleCartLine
import com.example.model.TransactionType
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class ExampleUnitTest {

    private fun unzipEntries(bytes: ByteArray): Map<String, String> {
        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = String(zis.readBytes(), Charsets.UTF_8)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return entries
    }

    @Test
    fun fullWorkbookExporter_generatesValidNineSheetXlsxWithRealData() {
        val today = AbmsDateUtils.todayIso()
        val profile = WorkspaceProfileEntity(
            id = "profile",
            companyName = "ABMS Traders",
            lowStockLimit = 10.0,
            defaultRmbRate = 40.0
        )
        val inventory = listOf(
            InventoryEntity(
                id = "inv1",
                skuId = "SKU-901",
                skuName = "Glass Jar 500ml",
                category = "Jar",
                subCategory = "",
                colour = "Clear",
                size = "500ml",
                shape = "Round",
                oneTp = "",
                unit = "Pcs",
                batchNo = "B-01",
                centRmb = 2.5,
                pricePkr = 250.0,
                ferigdAmount = 1.8,
                ferigdMode = "By Sea",
                rmbToPkrRate = 40.0,
                costPkr = 172.0,
                openingQty = 50.0,
                inHandQty = 8.0,
                recDate = today,
                remarks = "",
                supplierName = "Guangzhou Pack",
                qrPayload = "SKU-901",
                createdByCode = "OWN-01"
            )
        )
        val purchaseLinesJson = """[{"itemId":"inv1","skuId":"SKU-901","skuName":"Glass Jar 500ml","qty":50.0,"costPkr":172.0,"unitPrice":250.0,"inHandBefore":0.0,"pricingLabel":"Manual"}]"""
        val saleLinesJson = """[{"itemId":"inv1","skuId":"SKU-901","skuName":"Glass Jar 500ml","qty":5.0,"costPkr":172.0,"unitPrice":250.0,"inHandBefore":50.0,"pricingLabel":"Manual"}]"""
        val transactions = listOf(
            TransactionEntity(
                id = "tx_pur_1",
                txType = TransactionType.PURCHASE.code,
                invoiceNo = "PUR-1001",
                partyId = "p_v1",
                partyName = "Guangzhou Pack",
                partyPhone = "03001112233",
                shipmentMode = "By Sea",
                paymentMethod = PaymentMethod.BANK.code,
                totalAmount = 8600.0,
                paidAmount = 8600.0,
                balanceAmount = 0.0,
                dispatched = true,
                returnForInvoice = "",
                remarks = "Container 1",
                itemsJson = purchaseLinesJson,
                createdByCode = "OWN-01",
                txDate = today
            ),
            TransactionEntity(
                id = "tx_sale_1",
                txType = TransactionType.SALE.code,
                invoiceNo = "SAL-2001",
                partyId = "p_c1",
                partyName = "Al-Noor Mart",
                partyPhone = "03219876543",
                shipmentMode = "",
                paymentMethod = PaymentMethod.CASH.code,
                totalAmount = 1250.0,
                paidAmount = 750.0,
                balanceAmount = 500.0,
                dispatched = false,
                returnForInvoice = "",
                remarks = "",
                itemsJson = saleLinesJson,
                createdByCode = "OWN-01",
                txDate = today
            )
        )
        val parties = listOf(
            PartyEntity(
                id = "p_v1",
                partyType = PartyType.VENDOR.code,
                name = "Guangzhou Pack",
                phone = "03001112233",
                city = "Karachi",
                address = "Bolton Market",
                email = "vendor@example.com",
                openingBalance = 1000.0,
                notes = "Sea Supplier"
            ),
            PartyEntity(
                id = "p_c1",
                partyType = PartyType.CUSTOMER.code,
                name = "Al-Noor Mart",
                phone = "03219876543",
                city = "Lahore",
                address = "Shah Alam",
                email = "customer@example.com",
                openingBalance = 200.0,
                notes = "VIP Wholesale"
            )
        )
        val shipments = listOf(
            ShipmentEntity(
                id = "ship1",
                shipmentDate = today,
                mode = "By Sea",
                boxes = 12,
                weightKg = 140.5,
                detail = "Jars Carton",
                supplierName = "Guangzhou Pack",
                rate = 450.0,
                amount = 63225.0,
                paidAmount = 30000.0,
                status = "Partial",
                partyItemsJson = "[]",
                paymentsJson = "[]",
                createdByCode = "OWN-01"
            )
        )
        val tasks = listOf(
            ImportantTaskEntity(
                id = "task1",
                title = "Clear Port Container",
                note = "Urgent",
                done = false,
                createdByCode = "OWN-01"
            )
        )
        val employees = listOf(
            EmployeeEntity(
                id = "owner_1",
                code = "OWN-01",
                name = "Ahmer Iqbal Khan",
                pinHash = "hash",
                role = EmployeeRole.OWNER.code,
                canEdit = true,
                canDelete = true,
                canChat = true,
                fingerprintEnabled = false,
                allowedScreensCsv = "DASHBOARD,PURCHASE,SALE,INVENTORY,SHIPMENTS,REPORTS,DIRECTORY,DAILY_CLOSING,CHAT,SETTINGS",
                allowedReportsCsv = "ALL"
            )
        )

        val baos = ByteArrayOutputStream()
        AbmsFullWorkbookExporter.writeFullWorkbookToStream(
            out = baos,
            profile = profile,
            inventory = inventory,
            transactions = transactions,
            parties = parties,
            shipments = shipments,
            tasks = tasks,
            employees = employees
        )

        val bytes = baos.toByteArray()
        assertTrue("Generated file must be a ZIP (.xlsx)", bytes.size > 500 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte())

        val entries = unzipEntries(bytes)
        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("_rels/.rels"))
        assertTrue(entries.containsKey("xl/_rels/workbook.xml.rels"))
        assertTrue(entries.containsKey("xl/workbook.xml"))
        assertTrue(entries.containsKey("xl/styles.xml"))

        for (sheetIndex in 1..9) {
            assertTrue("Missing xl/worksheets/sheet$sheetIndex.xml", entries.containsKey("xl/worksheets/sheet$sheetIndex.xml"))
        }

        val workbookXml = entries.getValue("xl/workbook.xml")
        val expectedSheetNames = listOf(
            "Dashboard",
            "Purchase",
            "Sale",
            "Inventory",
            "Vendor",
            "Customer",
            "Shipments",
            "Daily Closing",
            "Settings &amp; Roles"
        )
        expectedSheetNames.forEach { sheetName ->
            assertTrue("Missing sheet $sheetName in workbook.xml", workbookXml.contains("""name="$sheetName""""))
        }

        // Verify Row 1 headers & live business values across all 9 sheets
        val sheet1 = entries.getValue("xl/worksheets/sheet1.xml")
        assertTrue(sheet1.contains("Metric / Task"))
        assertTrue(sheet1.contains("ABMS Traders"))
        assertTrue(sheet1.contains("Clear Port Container"))

        val sheet2 = entries.getValue("xl/worksheets/sheet2.xml")
        assertTrue(sheet2.contains("Purchase Price"))
        assertTrue(sheet2.contains("PUR-1001"))
        assertTrue(sheet2.contains("SKU-901"))

        val sheet3 = entries.getValue("xl/worksheets/sheet3.xml")
        assertTrue(sheet3.contains("Invoice No"))
        assertTrue(sheet3.contains("SAL-2001"))
        assertTrue(sheet3.contains("Al-Noor Mart"))

        val sheet4 = entries.getValue("xl/worksheets/sheet4.xml")
        assertTrue(sheet4.contains("Cent (RMB)"))
        assertTrue(sheet4.contains("Glass Jar 500ml"))
        assertTrue(sheet4.contains("By Sea"))

        val sheet5 = entries.getValue("xl/worksheets/sheet5.xml")
        assertTrue(sheet5.contains("Vendor Name"))
        assertTrue(sheet5.contains("Guangzhou Pack"))
        assertTrue(sheet5.contains("03001112233"))

        val sheet6 = entries.getValue("xl/worksheets/sheet6.xml")
        assertTrue(sheet6.contains("Customer Name"))
        assertTrue(sheet6.contains("Al-Noor Mart"))
        assertTrue(sheet6.contains("03219876543"))

        val sheet7 = entries.getValue("xl/worksheets/sheet7.xml")
        assertTrue(sheet7.contains("Weight (Kg)"))
        assertTrue(sheet7.contains("Jars Carton"))

        val sheet8 = entries.getValue("xl/worksheets/sheet8.xml")
        assertTrue(sheet8.contains("Net Closing Balance"))
        assertTrue(sheet8.contains("Today Sale"))

        val sheet9 = entries.getValue("xl/worksheets/sheet9.xml")
        assertTrue(sheet9.contains("Allowed Screens"))
        assertTrue(sheet9.contains("Ahmer Iqbal Khan"))
        assertTrue(sheet9.contains("OWN-01"))
    }

    @Test
    fun bulkExcelSamples_matchRequiredColumns() {
        val purOut = ByteArrayOutputStream()
        AbmsBulkExcelManager.writePurchaseSampleXlsx(purOut)
        val purXml = unzipEntries(purOut.toByteArray()).getValue("xl/worksheets/sheet1.xml")
        listOf("Item Name", "SKU", "Size", "Qty", "Purchase Price", "Sale Price", "Vendor Name").forEach { col ->
            assertTrue("Missing Purchase column $col", purXml.contains(col))
        }

        val vendorOut = ByteArrayOutputStream()
        AbmsBulkExcelManager.writePartySampleXlsx(vendorOut, isVendor = true)
        val vendorXml = unzipEntries(vendorOut.toByteArray()).getValue("xl/worksheets/sheet1.xml")
        listOf("Vendor Name", "Phone", "City", "Address", "Opening Balance", "Notes").forEach { col ->
            assertTrue("Missing Vendor column $col", vendorXml.contains(col))
        }

        val custOut = ByteArrayOutputStream()
        AbmsBulkExcelManager.writePartySampleXlsx(custOut, isVendor = false)
        val custXml = unzipEntries(custOut.toByteArray()).getValue("xl/worksheets/sheet1.xml")
        listOf("Customer Name", "Phone", "City", "Address", "Opening Balance", "Notes").forEach { col ->
            assertTrue("Missing Customer column $col", custXml.contains(col))
        }
    }
}

