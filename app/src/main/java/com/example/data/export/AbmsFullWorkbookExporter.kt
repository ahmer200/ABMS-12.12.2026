package com.example.data.export

import android.content.Context
import com.example.data.local.*
import com.example.model.AbmsDateUtils
import com.example.model.PartyType
import com.example.model.PaymentMethod
import com.example.model.TransactionType
import java.io.File
import java.io.OutputStream

/**
 * Generates a real 9-sheet OOXML (.xlsx) workbook populated with live ABMS business data:
 * 1. Dashboard
 * 2. Purchase
 * 3. Sale
 * 4. Inventory
 * 5. Vendor
 * 6. Customer
 * 7. Shipments
 * 8. Daily Closing
 * 9. Settings & Roles
 */
object AbmsFullWorkbookExporter {

    fun buildNineSheets(
        profile: WorkspaceProfileEntity,
        inventory: List<InventoryEntity>,
        transactions: List<TransactionEntity>,
        parties: List<PartyEntity>,
        shipments: List<ShipmentEntity>,
        tasks: List<ImportantTaskEntity>,
        employees: List<EmployeeEntity>
    ): List<XlsxSheetSpec> {
        val today = AbmsDateUtils.todayIso()
        val invById = inventory.associateBy { it.id }

        // 1. Dashboard
        val sales = transactions.filter { it.txType == TransactionType.SALE.code }
        val paymentDue = sales.sumOf { it.balanceAmount.coerceAtLeast(0.0) }
        val pendingCount = sales.count { it.balanceAmount > 0.01 }
        val notDispatchedCount = sales.count { !it.dispatched }
        val lowStockItems = inventory.filter { it.inHandQty < profile.lowStockLimit }

        val dashboardRows = mutableListOf<List<Any>>(
            listOf("Company", inventory.size, 0.0, "${profile.companyName} | Low Stock Limit: ${profile.lowStockLimit}"),
            listOf("Payment Due", pendingCount, paymentDue, "Unpaid balance across pending sales invoices"),
            listOf("Pending Invoices", pendingCount, paymentDue, "Invoices with balance > 0"),
            listOf("Not Dispatched", notDispatchedCount, sales.filter { !it.dispatched }.sumOf { it.totalAmount }, "Sales awaiting dispatch"),
            listOf("Low Stock SKUs", lowStockItems.size, lowStockItems.sumOf { it.inHandQty }, "Below threshold ${profile.lowStockLimit}"),
            listOf("Total Inventory Value (PKR)", inventory.size, inventory.sumOf { it.inHandQty * it.costPkr }, "In Hand x Cost PKR"),
            listOf("Total Shipments", shipments.size, shipments.sumOf { it.amount }, "Paid: ${AbmsDateUtils.formatMoney(shipments.sumOf { it.paidAmount })}")
        )
        tasks.forEach { t ->
            dashboardRows.add(
                listOf("Important Kaam: ${t.title}", if (t.done) 1 else 0, 0.0, if (t.done) "Done" else "Pending")
            )
        }

        val dashboardSheet = XlsxSheetSpec(
            name = "Dashboard",
            headers = listOf("Metric / Task", "Count", "Amount (PKR)", "Details"),
            rows = dashboardRows
        )

        // 2. Purchase
        val purchaseTxs = transactions.filter { it.txType == TransactionType.PURCHASE.code }
        val purchaseRows = mutableListOf<List<Any>>()
        val referencedItemIds = mutableSetOf<String>()
        purchaseTxs.forEach { tx ->
            val lines = AbmsJsonMapper.parseCartLines(tx.itemsJson)
            if (lines.isEmpty()) {
                purchaseRows.add(
                    listOf(
                        tx.txDate, tx.invoiceNo, tx.remarks.ifBlank { "Purchase" }, "", "",
                        1.0, tx.totalAmount, 0.0, tx.partyName, tx.paymentMethod, tx.paidAmount, tx.balanceAmount
                    )
                )
            } else {
                lines.forEach { line ->
                    referencedItemIds.add(line.itemId)
                    val item = invById[line.itemId]
                    purchaseRows.add(
                        listOf(
                            tx.txDate,
                            tx.invoiceNo,
                            line.skuName,
                            line.skuId,
                            item?.size ?: "",
                            line.qty,
                            line.costPkr,
                            item?.pricePkr ?: line.unitPrice,
                            tx.partyName,
                            tx.paymentMethod,
                            tx.paidAmount,
                            tx.balanceAmount
                        )
                    )
                }
            }
        }
        inventory.filter { it.id !in referencedItemIds }.forEach { item ->
            purchaseRows.add(
                listOf(
                    item.recDate,
                    "BULK-${item.skuId}",
                    item.skuName,
                    item.skuId,
                    item.size,
                    item.openingQty,
                    item.costPkr,
                    item.pricePkr,
                    item.supplierName,
                    "CASH",
                    item.openingQty * item.costPkr,
                    0.0
                )
            )
        }

        val purchaseSheet = XlsxSheetSpec(
            name = "Purchase",
            headers = listOf(
                "Date", "Invoice No", "Item Name", "SKU", "Size", "Qty",
                "Purchase Price", "Sale Price", "Vendor Name", "Payment Method", "Paid", "Balance"
            ),
            rows = purchaseRows
        )

        // 3. Sale
        val saleAndReturnTxs = transactions.filter {
            it.txType == TransactionType.SALE.code || it.txType == TransactionType.RETURN.code
        }
        val saleRows = mutableListOf<List<Any>>()
        saleAndReturnTxs.forEach { tx ->
            val lines = AbmsJsonMapper.parseCartLines(tx.itemsJson)
            if (lines.isEmpty()) {
                saleRows.add(
                    listOf(
                        tx.txDate, tx.txType, tx.invoiceNo, tx.partyName, tx.partyPhone,
                        "", tx.remarks, 0.0, 0.0, tx.totalAmount, tx.paymentMethod,
                        tx.paidAmount, tx.balanceAmount, if (tx.dispatched) "Yes" else "No"
                    )
                )
            } else {
                lines.forEach { line ->
                    saleRows.add(
                        listOf(
                            tx.txDate,
                            tx.txType,
                            tx.invoiceNo,
                            tx.partyName,
                            tx.partyPhone,
                            line.skuId,
                            line.skuName,
                            line.qty,
                            line.unitPrice,
                            line.lineTotal,
                            tx.paymentMethod,
                            tx.paidAmount,
                            tx.balanceAmount,
                            if (tx.dispatched) "Yes" else "No"
                        )
                    )
                }
            }
        }

        val saleSheet = XlsxSheetSpec(
            name = "Sale",
            headers = listOf(
                "Date", "Type", "Invoice No", "Customer Name", "Phone", "SKU", "Item Name",
                "Qty", "Unit Price", "Line Total", "Payment Method", "Paid", "Balance", "Dispatched"
            ),
            rows = saleRows
        )

        // 4. Inventory
        val inventorySheet = XlsxSheetSpec(
            name = "Inventory",
            headers = listOf(
                "SKU ID", "SKU Name", "Category", "Size", "Unit", "Batch", "In Hand",
                "Cent (RMB)", "RMB Total", "Freight", "Cost PKR", "Sale Price PKR", "Supplier", "Rec Date"
            ),
            rows = inventory.map { item ->
                listOf<Any>(
                    item.skuId,
                    item.skuName,
                    item.category,
                    item.size,
                    item.unit,
                    item.batchNo,
                    item.inHandQty,
                    item.centRmb,
                    item.inHandQty * item.centRmb,
                    item.ferigdSingleLine(),
                    item.costPkr,
                    item.pricePkr,
                    item.supplierName,
                    item.recDate
                )
            }
        )

        // 5. Vendor
        val vendors = parties.filter { it.partyType == PartyType.VENDOR.code }
        val vendorSheet = XlsxSheetSpec(
            name = "Vendor",
            headers = listOf(
                "Vendor Name", "Phone", "City", "Address", "Opening Balance",
                "Total Transactions", "Net Balance", "Notes"
            ),
            rows = vendors.map { v ->
                val vTxs = transactions.filter { it.partyName.equals(v.name, ignoreCase = true) }
                val netBal = v.openingBalance + vTxs.sumOf { it.balanceAmount }
                listOf<Any>(
                    v.name, v.phone, v.city, v.address, v.openingBalance,
                    vTxs.sumOf { it.totalAmount }, netBal, v.notes
                )
            }
        )

        // 6. Customer
        val customers = parties.filter { it.partyType == PartyType.CUSTOMER.code }
        val customerSheet = XlsxSheetSpec(
            name = "Customer",
            headers = listOf(
                "Customer Name", "Phone", "City", "Address", "Opening Balance",
                "Total Sales", "Net Balance", "Notes"
            ),
            rows = customers.map { c ->
                val cTxs = transactions.filter { it.partyName.equals(c.name, ignoreCase = true) }
                val netBal = c.openingBalance + cTxs.sumOf { it.balanceAmount }
                listOf<Any>(
                    c.name, c.phone, c.city, c.address, c.openingBalance,
                    cTxs.sumOf { it.totalAmount }, netBal, c.notes
                )
            }
        )

        // 7. Shipments
        val shipmentsSheet = XlsxSheetSpec(
            name = "Shipments",
            headers = listOf(
                "Date", "Mode", "Box", "Weight (Kg)", "Days", "Detail",
                "Supplier", "Rate", "Amount", "Paid", "Balance", "Status"
            ),
            rows = shipments.map { s ->
                listOf<Any>(
                    s.shipmentDate,
                    s.mode,
                    s.boxes,
                    s.weightKg,
                    AbmsDateUtils.calculateShipmentDays(s.shipmentDate),
                    s.detail,
                    s.supplierName,
                    s.rate,
                    s.amount,
                    s.paidAmount,
                    (s.amount - s.paidAmount),
                    s.status
                )
            }
        )

        // 8. Daily Closing
        val todayTxs = transactions.filter { it.txDate == today }
        val todaySales = todayTxs.filter { it.txType == TransactionType.SALE.code }.sumOf { it.totalAmount }
        val todayReturns = todayTxs.filter { it.txType == TransactionType.RETURN.code }.sumOf { it.totalAmount }
        val todayPurchases = todayTxs.filter { it.txType == TransactionType.PURCHASE.code }.sumOf { it.totalAmount }
        val todayExpenses = todayTxs.filter { it.txType == TransactionType.EXPENSE.code }.sumOf { it.totalAmount }
        val todayCarry = todayTxs.filter { it.txType == TransactionType.CARRY.code }.sumOf { it.totalAmount }
        val cashIn = todayTxs.filter { it.txType == TransactionType.SALE.code && it.paymentMethod == PaymentMethod.CASH.code }.sumOf { it.paidAmount }
        val bankIn = todayTxs.filter { it.txType == TransactionType.SALE.code && it.paymentMethod == PaymentMethod.BANK.code }.sumOf { it.paidAmount }
        val jazzCashIn = todayTxs.filter { it.txType == TransactionType.SALE.code && it.paymentMethod == PaymentMethod.JAZZCASH.code }.sumOf { it.paidAmount }
        val easyPaisaIn = todayTxs.filter { it.txType == TransactionType.SALE.code && it.paymentMethod == PaymentMethod.EASYPAISA.code }.sumOf { it.paidAmount }
        val cashOut = todayTxs.filter {
            (it.txType == TransactionType.PURCHASE.code || it.txType == TransactionType.EXPENSE.code ||
                it.txType == TransactionType.CARRY.code || it.txType == TransactionType.RETURN.code || it.txType == TransactionType.PAYMENT.code) &&
                it.paymentMethod == PaymentMethod.CASH.code
        }.sumOf { it.paidAmount }
        val closingBalance = (cashIn + bankIn + jazzCashIn + easyPaisaIn) - (todayReturns + todayExpenses + todayCarry + cashOut)

        val closingRows = mutableListOf<List<Any>>(
            listOf(today, "Today Sale", "ALL", todaySales),
            listOf(today, "Today Returns / Wapsi", "ALL", todayReturns),
            listOf(today, "Cash In", "CASH", cashIn),
            listOf(today, "Bank In", "BANK", bankIn),
            listOf(today, "JazzCash In", "JAZZCASH", jazzCashIn),
            listOf(today, "EasyPaisa In", "EASYPAISA", easyPaisaIn),
            listOf(today, "Today Purchase", "ALL", todayPurchases),
            listOf(today, "Extra Expense", "ALL", todayExpenses),
            listOf(today, "Carry", "ALL", todayCarry),
            listOf(today, "Net Closing Balance", "NET", closingBalance)
        )
        transactions.filter {
            it.txType == TransactionType.EXPENSE.code || it.txType == TransactionType.CARRY.code || it.txType == TransactionType.PAYMENT.code
        }.forEach { tx ->
            closingRows.add(listOf(tx.txDate, "${tx.txType}: ${tx.partyName} ${tx.remarks}".trim(), tx.paymentMethod, tx.paidAmount))
        }

        val dailyClosingSheet = XlsxSheetSpec(
            name = "Daily Closing",
            headers = listOf("Date", "Account / Entry", "Payment Method", "Amount (PKR)"),
            rows = closingRows
        )

        // 9. Settings & Roles
        val settingsSheet = XlsxSheetSpec(
            name = "Settings & Roles",
            headers = listOf(
                "User Code", "Name", "Role", "Can Edit", "Can Delete",
                "Can Chat", "Allowed Screens", "Allowed Reports"
            ),
            rows = employees.map { e ->
                listOf<Any>(
                    e.code,
                    e.name,
                    e.role,
                    if (e.canEdit) "Yes" else "No",
                    if (e.canDelete) "Yes" else "No",
                    if (e.canChat) "Yes" else "No",
                    e.allowedScreensCsv,
                    e.allowedReportsCsv
                )
            }
        )

        return listOf(
            dashboardSheet,
            purchaseSheet,
            saleSheet,
            inventorySheet,
            vendorSheet,
            customerSheet,
            shipmentsSheet,
            dailyClosingSheet,
            settingsSheet
        )
    }

    fun writeFullWorkbookToStream(
        out: OutputStream,
        profile: WorkspaceProfileEntity,
        inventory: List<InventoryEntity>,
        transactions: List<TransactionEntity>,
        parties: List<PartyEntity>,
        shipments: List<ShipmentEntity>,
        tasks: List<ImportantTaskEntity>,
        employees: List<EmployeeEntity>
    ) {
        val sheets = buildNineSheets(
            profile = profile,
            inventory = inventory,
            transactions = transactions,
            parties = parties,
            shipments = shipments,
            tasks = tasks,
            employees = employees
        )
        InventoryExcelHelper.writeMultiSheetXlsxToStream(out, sheets)
    }

    fun generateFullWorkbookFile(
        context: Context,
        profile: WorkspaceProfileEntity,
        inventory: List<InventoryEntity>,
        transactions: List<TransactionEntity>,
        parties: List<PartyEntity>,
        shipments: List<ShipmentEntity>,
        tasks: List<ImportantTaskEntity>,
        employees: List<EmployeeEntity>
    ): File {
        val sheets = buildNineSheets(
            profile = profile,
            inventory = inventory,
            transactions = transactions,
            parties = parties,
            shipments = shipments,
            tasks = tasks,
            employees = employees
        )
        return InventoryExcelHelper.generateMultiSheetXlsxFile(
            context = context,
            fileName = "ABMS_Full_Workbook.xlsx",
            sheets = sheets
        )
    }
}
