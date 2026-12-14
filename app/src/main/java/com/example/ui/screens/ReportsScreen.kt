package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.export.PdfAndCsvExporter
import com.example.data.local.*
import com.example.model.*
import com.example.ui.components.AbmsCard
import com.example.ui.components.AbmsSectionHeading
import com.example.ui.components.SendDocumentDialog
import com.example.ui.components.SingleLineListRow
import com.example.ui.components.abmsFilterChipColors
import com.example.ui.components.abmsGoldButtonColors
import com.example.ui.theme.AbmsAlertRed
import com.example.ui.theme.AbmsDarkBorder
import com.example.ui.theme.AbmsGold
import com.example.ui.theme.AbmsNavy
import com.example.ui.theme.AbmsNavySurface
import com.example.ui.theme.AbmsSuccessGreen
import kotlinx.coroutines.launch

@Composable
fun ReportsScreen(
    lang: AppLanguage,
    profile: WorkspaceProfileEntity,
    inventory: List<InventoryEntity>,
    transactions: List<TransactionEntity>,
    shipments: List<ShipmentEntity>,
    parties: List<PartyEntity>,
    isOnline: Boolean,
    canEdit: Boolean = true,
    canAccessReport: (ReportType) -> Boolean,
    onToggleDispatch: (TransactionEntity) -> Unit,
    onAddExpenseOrCarry: suspend (TransactionType, String, PaymentMethod, Double, String) -> Unit,
    onSendLedgerToChat: (String, String, Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val allowedReports = ReportType.entries.filter { canAccessReport(it) }
    var selectedReport by remember(allowedReports) {
        mutableStateOf(allowedReports.firstOrNull() ?: ReportType.SALE)
    }

    var dateFrom by remember { mutableStateOf("2026-01-01") }
    var dateTo by remember { mutableStateOf(AbmsDateUtils.todayIso()) }
    var modeFilter by remember { mutableStateOf("All") }
    var search by remember { mutableStateOf("") }

    var showAddEntryDialog by remember { mutableStateOf<TransactionType?>(null) }
    var ledgerSendParty by remember { mutableStateOf<Pair<PartyEntity?, String>?>(null) }

    val filteredTx = remember(transactions, dateFrom, dateTo, modeFilter, search) {
        val q = search.trim().lowercase()
        transactions.filter { tx ->
            val dateOk = (dateFrom.isBlank() || tx.txDate >= dateFrom) && (dateTo.isBlank() || tx.txDate <= dateTo)
            val modeOk = when (modeFilter) {
                "By Sea" -> tx.shipmentMode.equals("By Sea", true) || tx.shipmentMode.isBlank()
                "By Air" -> tx.shipmentMode.equals("By Air", true)
                else -> true
            }
            val qOk = q.isBlank() || tx.invoiceNo.lowercase().contains(q) ||
                tx.partyName.lowercase().contains(q) || tx.remarks.lowercase().contains(q) ||
                tx.itemsJson.lowercase().contains(q)
            dateOk && modeOk && qOk
        }
    }

    val filteredShipments = remember(shipments, dateFrom, dateTo, modeFilter, search) {
        val q = search.trim().lowercase()
        shipments.filter { s ->
            val dateOk = (dateFrom.isBlank() || s.shipmentDate >= dateFrom) && (dateTo.isBlank() || s.shipmentDate <= dateTo)
            val modeOk = modeFilter == "All" || s.mode.equals(modeFilter, true)
            val qOk = q.isBlank() || s.supplierName.lowercase().contains(q) || s.detail.lowercase().contains(q)
            dateOk && modeOk && qOk
        }
    }

    fun buildExportTable(): Triple<String, List<String>, List<List<String>>> {
        return when (selectedReport) {
            ReportType.SALE -> Triple(
                "Sale Report",
                listOf("Date", "Invoice", "Customer", "Method", "Total", "Paid", "Balance"),
                filteredTx.filter { it.txType == TransactionType.SALE.code || it.txType == TransactionType.RETURN.code }
                    .map {
                        listOf(
                            it.txDate, "${it.txType} #${it.invoiceNo}", it.partyName, it.paymentMethod,
                            AbmsDateUtils.formatMoney(it.totalAmount), AbmsDateUtils.formatMoney(it.paidAmount),
                            AbmsDateUtils.formatMoney(it.balanceAmount)
                        )
                    }
            )
            ReportType.PURCHASE -> Triple(
                "Purchase Report",
                listOf("Date", "Invoice", "Vendor", "Mode", "Total", "Paid", "Balance"),
                filteredTx.filter { it.txType == TransactionType.PURCHASE.code }
                    .map {
                        listOf(
                            it.txDate, it.invoiceNo, it.partyName, it.shipmentMode,
                            AbmsDateUtils.formatMoney(it.totalAmount), AbmsDateUtils.formatMoney(it.paidAmount),
                            AbmsDateUtils.formatMoney(it.balanceAmount)
                        )
                    }
            )
            ReportType.STOCK -> Triple(
                "Stock Report",
                listOf("SKU", "Name", "Batch", "In Hand", "Freight", "Cost PKR"),
                inventory.filter {
                    search.isBlank() || it.skuId.contains(search, true) || it.skuName.contains(search, true)
                }.map {
                    listOf(
                        it.skuId, it.skuName, it.batchNo, AbmsDateUtils.formatMoney(it.inHandQty),
                        it.ferigdSingleLine(), AbmsDateUtils.formatMoney(it.costPkr)
                    )
                }
            )
            ReportType.PROFIT -> {
                val salesSum = filteredTx.filter { it.txType == TransactionType.SALE.code }.sumOf { it.totalAmount }
                val retSum = filteredTx.filter { it.txType == TransactionType.RETURN.code }.sumOf { it.totalAmount }
                val cogs = filteredTx.filter { it.txType == TransactionType.SALE.code }.sumOf { tx ->
                    AbmsJsonMapper.parseCartLines(tx.itemsJson).sumOf { it.qty * it.costPkr }
                }
                val exp = filteredTx.filter { it.txType == TransactionType.EXPENSE.code }.sumOf { it.totalAmount }
                val carry = filteredTx.filter { it.txType == TransactionType.CARRY.code }.sumOf { it.totalAmount }
                val net = (salesSum - retSum) - cogs - exp - carry
                Triple(
                    "Profit Report",
                    listOf("Metric", "Amount PKR"),
                    listOf(
                        listOf("Gross Sales", AbmsDateUtils.formatMoney(salesSum)),
                        listOf("Returns / Wapsi", AbmsDateUtils.formatMoney(retSum)),
                        listOf("Cost of Goods", AbmsDateUtils.formatMoney(cogs)),
                        listOf("Extra Expense", AbmsDateUtils.formatMoney(exp)),
                        listOf("Carry", AbmsDateUtils.formatMoney(carry)),
                        listOf("Net Profit", AbmsDateUtils.formatMoney(net))
                    )
                )
            }
            ReportType.SHIPMENT -> Triple(
                "Shipment Report",
                listOf("Date", "Mode", "Supplier", "Box", "Weight", "Days", "Amount", "Paid", "Status"),
                filteredShipments.map {
                    listOf(
                        it.shipmentDate, it.mode, it.supplierName, it.boxes.toString(),
                        it.weightKg.toString(), AbmsDateUtils.calculateShipmentDays(it.shipmentDate).toString(),
                        AbmsDateUtils.formatMoney(it.amount), AbmsDateUtils.formatMoney(it.paidAmount), it.status
                    )
                }
            )
            ReportType.PAYMENT_DUE -> Triple(
                "Payment Due Report",
                listOf("Date", "Invoice", "Customer", "Total", "Paid", "Due Balance"),
                filteredTx.filter { it.txType == TransactionType.SALE.code && it.balanceAmount > 0.01 }
                    .map {
                        listOf(
                            it.txDate, it.invoiceNo, it.partyName,
                            AbmsDateUtils.formatMoney(it.totalAmount), AbmsDateUtils.formatMoney(it.paidAmount),
                            AbmsDateUtils.formatMoney(it.balanceAmount)
                        )
                    }
            )
            ReportType.VENDOR_LEDGER -> Triple(
                "Vendor Balance Ledger",
                listOf("Date", "Ref", "Vendor", "Method", "Amount", "Paid", "Balance"),
                filteredTx.filter { it.txType == TransactionType.PURCHASE.code || it.txType == TransactionType.PAYMENT.code }
                    .map {
                        listOf(
                            it.txDate, it.invoiceNo, it.partyName, it.paymentMethod,
                            AbmsDateUtils.formatMoney(it.totalAmount), AbmsDateUtils.formatMoney(it.paidAmount),
                            AbmsDateUtils.formatMoney(it.balanceAmount)
                        )
                    }
            )
            ReportType.CUSTOMER_LEDGER -> Triple(
                "Customer Balance Ledger",
                listOf("Date", "Invoice", "Customer", "Type", "Amount", "Paid", "Balance"),
                filteredTx.filter { it.txType == TransactionType.SALE.code || it.txType == TransactionType.RETURN.code }
                    .map {
                        listOf(
                            it.txDate, it.invoiceNo, it.partyName, it.txType,
                            AbmsDateUtils.formatMoney(it.totalAmount), AbmsDateUtils.formatMoney(it.paidAmount),
                            AbmsDateUtils.formatMoney(it.balanceAmount)
                        )
                    }
            )
            ReportType.ITEM_POSTMORTEM -> Triple(
                "Item Postmortem",
                listOf("SKU", "Name", "Opening", "Sold", "Returned", "In Hand", "Cost PKR"),
                inventory.filter { search.isBlank() || it.skuId.contains(search, true) || it.skuName.contains(search, true) }
                    .map { item ->
                        val soldQty = filteredTx.filter { it.txType == TransactionType.SALE.code }
                            .flatMap { AbmsJsonMapper.parseCartLines(it.itemsJson) }
                            .filter { it.itemId == item.id || it.skuId == item.skuId }
                            .sumOf { it.qty }
                        val retQty = filteredTx.filter { it.txType == TransactionType.RETURN.code }
                            .flatMap { AbmsJsonMapper.parseCartLines(it.itemsJson) }
                            .filter { it.itemId == item.id || it.skuId == item.skuId }
                            .sumOf { it.qty }
                        listOf(
                            item.skuId, item.skuName, AbmsDateUtils.formatMoney(item.openingQty),
                            AbmsDateUtils.formatMoney(soldQty), AbmsDateUtils.formatMoney(retQty),
                            AbmsDateUtils.formatMoney(item.inHandQty), AbmsDateUtils.formatMoney(item.costPkr)
                        )
                    }
            )
            ReportType.DISPATCH_STATUS -> Triple(
                "Invoice Dispatch Report",
                listOf("Date", "Invoice", "Customer", "Total", "Dispatch Status"),
                filteredTx.filter { it.txType == TransactionType.SALE.code }
                    .map {
                        listOf(
                            it.txDate, it.invoiceNo, it.partyName,
                            AbmsDateUtils.formatMoney(it.totalAmount),
                            if (it.dispatched) "Dispatched" else "Not Dispatched"
                        )
                    }
            )
            ReportType.EXTRA_EXPENSE -> Triple(
                "Extra Expense Report",
                listOf("Date", "Ref", "Title", "Method", "Amount"),
                filteredTx.filter { it.txType == TransactionType.EXPENSE.code }
                    .map {
                        listOf(it.txDate, it.invoiceNo, it.partyName, it.paymentMethod, AbmsDateUtils.formatMoney(it.totalAmount))
                    }
            )
            ReportType.CARRY -> Triple(
                "Carry Report",
                listOf("Date", "Ref", "Party", "Method", "Amount"),
                filteredTx.filter { it.txType == TransactionType.CARRY.code }
                    .map {
                        listOf(it.txDate, it.invoiceNo, it.partyName, it.paymentMethod, AbmsDateUtils.formatMoney(it.totalAmount))
                    }
            )
            ReportType.BANK -> Triple(
                "Bank & Digital Payments Report",
                listOf("Date", "Type", "Invoice", "Party", "Channel", "Paid Amount"),
                filteredTx.filter { it.paymentMethod != PaymentMethod.CASH.code }
                    .map {
                        listOf(it.txDate, it.txType, it.invoiceNo, it.partyName, it.paymentMethod, AbmsDateUtils.formatMoney(it.paidAmount))
                    }
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AbmsNavy)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (allowedReports.isEmpty()) {
            AbmsCard {
                AbmsSectionHeading(AbmsStrings.t(lang, "REPORTS ACCESS RESTRICTED", "رپورٹس تک رسائی بند ہے"))
                Text(
                    AbmsStrings.t(lang, "No reports assigned to your role by Owner.", "اونر کی جانب سے آپ کو کوئی رپورٹ الاٹ نہیں کی گئی۔"),
                    color = AbmsAlertRed
                )
            }
            return@Column
        }

        // Card 1: Filters & 13 Reports Selector
        AbmsCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AbmsSectionHeading(
                    AbmsStrings.t(
                        lang,
                        "REPORTS (${allowedReports.size}/13 ALLOWED)",
                        "رپورٹس (${allowedReports.size}/13)"
                    )
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = {
                        val (title, headers, rows) = buildExportTable()
                        val csv = PdfAndCsvExporter.generateCsvFile(context, title, headers, rows)
                        PdfAndCsvExporter.shareFile(context, csv, "text/csv", title)
                    }) {
                        Icon(Icons.Default.Download, contentDescription = "Export CSV", tint = AbmsGold)
                    }
                    IconButton(onClick = {
                        val (title, headers, rows) = buildExportTable()
                        val pdf = PdfAndCsvExporter.generateTableReportPdf(context, profile, title, headers, rows)
                        PdfAndCsvExporter.shareFile(context, pdf, "application/pdf", title)
                    }) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "Export PDF", tint = AbmsGold)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = dateFrom, onValueChange = { dateFrom = it },
                    label = { Text(AbmsStrings.t(lang, "From", "تاریخ سے")) },
                    singleLine = true, modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = dateTo, onValueChange = { dateTo = it },
                    label = { Text(AbmsStrings.t(lang, "To", "تاریخ تک")) },
                    singleLine = true, modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = search, onValueChange = { search = it },
                    label = { Text(AbmsStrings.t(lang, "Search", "تلاش")) },
                    singleLine = true, modifier = Modifier.weight(1.2f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("All", "By Sea", "By Air").forEach { m ->
                    FilterChip(
                        selected = modeFilter == m,
                        onClick = { modeFilter = m },
                        colors = abmsFilterChipColors(),
                        label = { Text(m) }
                    )
                }
            }

            // Allowed Reports Chips (Sab ko sab allow nahi)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                allowedReports.forEach { report ->
                    FilterChip(
                        selected = selectedReport == report,
                        onClick = { selectedReport = report },
                        colors = abmsFilterChipColors(),
                        label = {
                            Text(
                                if (lang == AppLanguage.UR) report.titleUr else report.titleEn,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }
            }
        }

        // Report-specific actions (Gold + Black Text)
        when (selectedReport) {
            ReportType.EXTRA_EXPENSE -> if (canEdit) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Button(
                        onClick = { showAddEntryDialog = TransactionType.EXPENSE },
                        colors = abmsGoldButtonColors()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(AbmsStrings.t(lang, "Add Extra Expense", "اضافی خرچ درج کریں"), fontWeight = FontWeight.Bold)
                    }
                }
            }
            ReportType.CARRY -> if (canEdit) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Button(
                        onClick = { showAddEntryDialog = TransactionType.CARRY },
                        colors = abmsGoldButtonColors()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(AbmsStrings.t(lang, "Add Carry", "کیری درج کریں"), fontWeight = FontWeight.Bold)
                    }
                }
            }
            ReportType.VENDOR_LEDGER, ReportType.CUSTOMER_LEDGER -> {
                val targetType = if (selectedReport == ReportType.VENDOR_LEDGER) PartyType.VENDOR.code else PartyType.CUSTOMER.code
                val partyNames = parties.filter { it.partyType == targetType }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { ledgerSendParty = null to targetType },
                        colors = abmsGoldButtonColors()
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(AbmsStrings.t(lang, "Send Full Ledger", "مکمل لیجر بھیجیں"), fontWeight = FontWeight.Bold)
                    }
                    partyNames.forEach { p ->
                        OutlinedButton(
                            onClick = { ledgerSendParty = p to targetType },
                            border = BorderStroke(1.dp, AbmsDarkBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AbmsGold)
                        ) {
                            Text("${AbmsStrings.t(lang, "Send:", "بھیجیں:")} ${p.name}")
                        }
                    }
                }
            }
            else -> Unit
        }

        // Card 2: Report Data Card (#13233F)
        val (reportTitle, _, rows) = buildExportTable()
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = AbmsNavySurface),
            border = BorderStroke(1.dp, AbmsDarkBorder),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(reportTitle, color = AbmsGold, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Text("${rows.size} ${AbmsStrings.t(lang, "Rows", "قطاریں")}", color = AbmsGold, style = MaterialTheme.typography.labelMedium)
                }
                HorizontalDivider(color = AbmsGold.copy(alpha = 0.7f))

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    if (selectedReport == ReportType.DISPATCH_STATUS) {
                        val dispatchList = filteredTx.filter { it.txType == TransactionType.SALE.code }
                        items(dispatchList, key = { it.id }) { tx ->
                            SingleLineListRow(
                                leadingLabel = "${tx.txDate} • #${tx.invoiceNo} • ${tx.partyName}",
                                valueText = if (tx.dispatched) "Dispatched" else "Not Dispatched",
                                accentColor = if (tx.dispatched) AbmsSuccessGreen else AbmsAlertRed,
                                rowBackground = AbmsNavy,
                                onClick = if (canEdit) {
                                    { onToggleDispatch(tx) }
                                } else null
                            )
                        }
                    } else if (selectedReport == ReportType.BANK) {
                        val bankSum = filteredTx.filter { it.paymentMethod == PaymentMethod.BANK.code }.sumOf { it.paidAmount }
                        val jcSum = filteredTx.filter { it.paymentMethod == PaymentMethod.JAZZCASH.code }.sumOf { it.paidAmount }
                        val epSum = filteredTx.filter { it.paymentMethod == PaymentMethod.EASYPAISA.code }.sumOf { it.paidAmount }
                        val cashSum = filteredTx.filter { it.paymentMethod == PaymentMethod.CASH.code }.sumOf { it.paidAmount }
                        item {
                            SingleLineListRow("Bank Total", "PKR ${AbmsDateUtils.formatMoney(bankSum)}", AbmsGold, rowBackground = AbmsNavy)
                            SingleLineListRow("JazzCash Total", "PKR ${AbmsDateUtils.formatMoney(jcSum)}", rowBackground = AbmsNavy)
                            SingleLineListRow("EasyPaisa Total", "PKR ${AbmsDateUtils.formatMoney(epSum)}", rowBackground = AbmsNavy)
                            SingleLineListRow("Cash Total", "PKR ${AbmsDateUtils.formatMoney(cashSum)}", rowBackground = AbmsNavy)
                        }
                        items(rows) { r ->
                            SingleLineListRow(
                                leadingLabel = r.dropLast(1).joinToString(" | "),
                                valueText = r.lastOrNull() ?: "",
                                rowBackground = AbmsNavy
                            )
                        }
                    } else {
                        if (rows.isEmpty()) {
                            item {
                                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    Text(AbmsStrings.t(lang, "No records for selected filter.", "کوئی ریکارڈ نہیں ملا۔"), color = Color(0xFFCBD5E1))
                                }
                            }
                        } else {
                            items(rows) { row ->
                                SingleLineListRow(
                                    leadingLabel = row.dropLast(1).joinToString(" | "),
                                    valueText = row.lastOrNull() ?: "",
                                    rowBackground = AbmsNavy
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    showAddEntryDialog?.let { type ->
        AddExpenseOrCarryDialog(
            lang = lang,
            type = type,
            onDismiss = { showAddEntryDialog = null },
            onSave = { title, method, amt, remarks ->
                scope.launch {
                    onAddExpenseOrCarry(type, title, method, amt, remarks)
                    showAddEntryDialog = null
                }
            }
        )
    }

    ledgerSendParty?.let { (party, partyType) ->
        val title = if (party != null) "${party.name} Ledger" else "$partyType Ledger"
        val (_, headers, rows) = buildExportTable()
        val partyRows = if (party == null) rows else rows.filter { it.any { c -> c.equals(party.name, true) } }
        SendDocumentDialog(
            title = title,
            recipientName = party?.name ?: partyType,
            recipientPhone = party?.phone ?: "",
            recipientEmail = party?.email ?: "",
            summaryText = "$title (${partyRows.size} entries)",
            pdfFileProvider = {
                PdfAndCsvExporter.generateTableReportPdf(context, profile, title, headers, partyRows)
            },
            isOnline = isOnline,
            lang = lang,
            onSendToAbmsChat = { pdf ->
                onSendLedgerToChat("Shared $title", pdf.name, pdf.length())
            },
            onDismiss = { ledgerSendParty = null }
        )
    }
}

@Composable
private fun AddExpenseOrCarryDialog(
    lang: AppLanguage,
    type: TransactionType,
    onDismiss: () -> Unit,
    onSave: (String, PaymentMethod, Double, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var remarks by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AbmsNavySurface,
        titleContentColor = AbmsGold,
        textContentColor = Color.White,
        title = { Text(if (type == TransactionType.EXPENSE) "Add Extra Expense" else "Add Carry", color = AbmsGold, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title / Party") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = amountText, onValueChange = { amountText = it },
                    label = { Text("Amount PKR") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentMethod.entries.forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            colors = abmsFilterChipColors(),
                            label = { Text(m.labelEn) }
                        )
                    }
                }
                OutlinedTextField(value = remarks, onValueChange = { remarks = it }, label = { Text("Remarks") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (title.isNotBlank() && amt > 0) onSave(title, method, amt, remarks)
                },
                colors = abmsGoldButtonColors()
            ) { Text(AbmsStrings.t(lang, "Save", "محفوظ کریں"), fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(AbmsStrings.t(lang, "Back", "واپس"), color = AbmsGold) }
        }
    )
}
