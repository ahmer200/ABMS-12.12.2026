package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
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
import com.example.data.export.AbmsBulkExcelManager
import com.example.data.export.PartyBulkRow
import com.example.data.export.PdfAndCsvExporter
import com.example.data.local.PartyEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.WorkspaceProfileEntity
import com.example.model.*
import com.example.ui.components.AbmsBulkExcelToolbarCard
import com.example.ui.components.AbmsBulkPreviewDialog
import com.example.ui.components.AbmsCard
import com.example.ui.components.AbmsSectionHeading
import com.example.ui.components.ExcelPreviewColumn
import com.example.ui.components.ExcelPreviewRowData
import com.example.ui.components.SendDocumentDialog
import com.example.ui.components.SingleLineListRow
import com.example.ui.components.abmsFilterChipColors
import com.example.ui.components.abmsGoldButtonColors
import com.example.ui.theme.AbmsAlertRed
import com.example.ui.theme.AbmsGold
import com.example.ui.theme.AbmsNavy
import com.example.ui.theme.AbmsNavySurface
import com.example.ui.theme.AbmsSuccessGreen
import com.example.ui.viewmodel.ActionOutcome
import kotlinx.coroutines.launch

@Composable
fun DirectoryScreen(
    lang: AppLanguage,
    profile: WorkspaceProfileEntity,
    parties: List<PartyEntity>,
    transactions: List<TransactionEntity>,
    isOnline: Boolean,
    canEdit: Boolean = true,
    canDelete: Boolean = false,
    onSaveParty: suspend (PartyEntity) -> ActionOutcome,
    onBulkImportParties: suspend (String, List<PartyBulkRow>) -> Pair<Int, Int> = { _, _ -> 0 to 0 },
    onDeleteParty: suspend (String) -> ActionOutcome = { ActionOutcome.Error("Not allowed") },
    onSendLedgerToChat: (String, String, Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeType by remember { mutableStateOf(PartyType.CUSTOMER.code) }
    val isVendor = activeType == PartyType.VENDOR.code
    var search by remember { mutableStateOf("") }
    var editingParty by remember { mutableStateOf<PartyEntity?>(null) }
    var ledgerParty by remember { mutableStateOf<PartyEntity?>(null) }

    var previewRows by remember { mutableStateOf<List<PartyBulkRow>?>(null) }
    var bulkBanner by remember { mutableStateOf<String?>(null) }
    var isBulkImporting by remember { mutableStateOf(false) }

    val list = remember(parties, activeType, search) {
        val q = search.trim().lowercase()
        parties.filter {
            it.partyType == activeType &&
                (q.isBlank() || it.name.lowercase().contains(q) || it.phone.contains(q) || it.city.lowercase().contains(q))
        }
    }

    val sampleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    AbmsBulkExcelManager.writePartySampleXlsx(out, isVendor)
                }
                val fileLabel = if (isVendor) "ABMS_Sample_Vendor.xlsx" else "ABMS_Sample_Customer.xlsx"
                val msg = "Sample Excel downloaded: $fileLabel"
                bulkBanner = msg
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                bulkBanner = "Sample save failed: ${e.message ?: "Error"}"
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            try {
                val activeParties = parties.filter { it.partyType == activeType }
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    AbmsBulkExcelManager.writePartyExportXlsx(out, isVendor, activeParties)
                }
                val label = if (isVendor) "vendors" else "customers"
                val msg = "Exported ${activeParties.size} $label to Excel"
                bulkBanner = msg
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                bulkBanner = "Export failed: ${e.message ?: "Error"}"
            }
        }
    }

    val uploadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val parsed = AbmsBulkExcelManager.parsePartyExcel(context, uri, isVendor)
                if (parsed.isEmpty()) {
                    bulkBanner = AbmsStrings.t(lang, "Excel file me koi data row nahi mili.", "فائل میں کوئی ڈیٹا نہیں ملا۔")
                } else {
                    previewRows = parsed
                }
            } catch (e: Exception) {
                bulkBanner = "Excel read error: ${e.message ?: "Unsupported file"}"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AbmsNavy)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Card 1: Vendor / Customer Tabs + 3 Bulk Excel Buttons + Search
        AbmsBulkExcelToolbarCard(
            heading = if (isVendor) {
                AbmsStrings.t(lang, "VENDOR BULK EXCEL & DIRECTORY", "وینڈر بلک ایکسل اور ڈائریکٹری")
            } else {
                AbmsStrings.t(lang, "CUSTOMER BULK EXCEL & DIRECTORY", "کسٹمر بلک ایکسل اور ڈائریکٹری")
            },
            tagPrefix = if (isVendor) "vendor" else "customer",
            canEdit = canEdit,
            bannerMessage = bulkBanner,
            onDismissBanner = { bulkBanner = null },
            onDownloadSample = {
                val fileName = if (isVendor) "ABMS_Sample_Vendor.xlsx" else "ABMS_Sample_Customer.xlsx"
                try {
                    sampleLauncher.launch(fileName)
                } catch (_: Exception) {
                    val file = AbmsBulkExcelManager.generatePartySampleXlsx(context, isVendor)
                    PdfAndCsvExporter.shareFile(
                        context, file,
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        if (isVendor) "ABMS Sample Vendor Excel" else "ABMS Sample Customer Excel"
                    )
                }
            },
            onUploadExcel = {
                uploadLauncher.launch(
                    arrayOf(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "text/csv",
                        "text/comma-separated-values",
                        "application/vnd.ms-excel",
                        "*/*"
                    )
                )
            },
            onExportExcel = {
                val fileName = if (isVendor) "ABMS_Vendors_Export.xlsx" else "ABMS_Customers_Export.xlsx"
                val activeParties = parties.filter { it.partyType == activeType }
                try {
                    exportLauncher.launch(fileName)
                } catch (_: Exception) {
                    val file = AbmsBulkExcelManager.generatePartyExportXlsx(context, isVendor, activeParties)
                    PdfAndCsvExporter.shareFile(
                        context, file,
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        fileName
                    )
                }
            },
            headerContent = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = activeType == PartyType.CUSTOMER.code,
                        onClick = { activeType = PartyType.CUSTOMER.code; bulkBanner = null },
                        colors = abmsFilterChipColors(),
                        label = { Text(AbmsStrings.t(lang, "Customers", "کسٹمرز")) }
                    )
                    FilterChip(
                        selected = activeType == PartyType.VENDOR.code,
                        onClick = { activeType = PartyType.VENDOR.code; bulkBanner = null },
                        colors = abmsFilterChipColors(),
                        label = { Text(AbmsStrings.t(lang, "Vendors", "سپلائرز")) }
                    )
                    Spacer(Modifier.weight(1f))
                    Button(
                        enabled = canEdit,
                        onClick = {
                            editingParty = PartyEntity(
                                id = "", partyType = activeType, name = "", phone = "", city = "", address = "", email = "", openingBalance = 0.0, notes = ""
                            )
                        },
                        colors = abmsGoldButtonColors()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(AbmsStrings.t(lang, "Add", "نیا"), fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedTextField(
                    value = search, onValueChange = { search = it },
                    label = { Text(AbmsStrings.t(lang, "Search Name / Phone / City", "نام / فون / شہر تلاش کریں")) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
            }
        )

        // Card 2: Vendor / Customer List
        AbmsCard(modifier = Modifier.weight(1f)) {
            AbmsSectionHeading(
                if (activeType == PartyType.CUSTOMER.code) {
                    AbmsStrings.t(lang, "CUSTOMERS (${list.size})", "کسٹمرز (${list.size})")
                } else {
                    AbmsStrings.t(lang, "VENDORS (${list.size})", "سپلائرز (${list.size})")
                }
            )
            LazyColumn(modifier = Modifier.weight(1f)) {
                if (list.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(AbmsStrings.t(lang, "Directory list is empty.", "فہرست خالی ہے۔"), color = Color(0xFFCBD5E1))
                        }
                    }
                } else {
                    items(list, key = { it.id }) { party ->
                        val partyBal = transactions.filter { it.partyName.equals(party.name, true) }
                            .sumOf { it.balanceAmount } + party.openingBalance
                        val subMeta = listOf(party.phone, party.city, party.notes).filter { it.isNotBlank() }.joinToString(" • ")
                        SingleLineListRow(
                            leadingLabel = if (subMeta.isNotBlank()) "${party.name} • $subMeta" else party.name,
                            valueText = "Bal: ${AbmsDateUtils.formatMoney(partyBal)}",
                            onClick = { if (canEdit) editingParty = party },
                            trailingIcon = {
                                Row {
                                    IconButton(onClick = { ledgerParty = party }) {
                                        Icon(Icons.Default.Send, contentDescription = "Send Ledger", tint = AbmsGold)
                                    }
                                    if (canDelete) {
                                        IconButton(onClick = { scope.launch { onDeleteParty(party.id) } }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete Contact", tint = AbmsAlertRed)
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    editingParty?.let { party ->
        var name by remember { mutableStateOf(party.name) }
        var phone by remember { mutableStateOf(party.phone) }
        var city by remember { mutableStateOf(party.city) }
        var address by remember { mutableStateOf(party.address) }
        var openBalText by remember { mutableStateOf(if (party.openingBalance == 0.0) "" else party.openingBalance.toString()) }
        var notes by remember { mutableStateOf(party.notes) }
        var email by remember { mutableStateOf(party.email) }

        AlertDialog(
            onDismissRequest = { editingParty = null },
            containerColor = AbmsNavySurface,
            titleContentColor = AbmsGold,
            textContentColor = Color.White,
            title = { Text("${party.partyType} Contact", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone (WhatsApp)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = openBalText,
                        onValueChange = { openBalText = it },
                        label = { Text("Opening Balance") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            onSaveParty(
                                party.copy(
                                    name = name,
                                    phone = phone,
                                    city = city,
                                    address = address,
                                    openingBalance = openBalText.toDoubleOrNull() ?: 0.0,
                                    notes = notes,
                                    email = email
                                )
                            )
                            editingParty = null
                        }
                    },
                    colors = abmsGoldButtonColors()
                ) { Text(AbmsStrings.t(lang, "Save", "محفوظ کریں"), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { editingParty = null }) {
                    Text("Back", color = AbmsGold)
                }
            }
        )
    }

    previewRows?.let { rows ->
        val nameCol = if (isVendor) "Vendor Name" else "Customer Name"
        val columns = remember(nameCol) {
            listOf(
                ExcelPreviewColumn(nameCol, 130.dp),
                ExcelPreviewColumn("Phone", 110.dp),
                ExcelPreviewColumn("City", 90.dp),
                ExcelPreviewColumn("Address", 140.dp),
                ExcelPreviewColumn("Opening Balance", 105.dp),
                ExcelPreviewColumn("Notes", 140.dp)
            )
        }
        val previewData = remember(rows) {
            rows.map { r ->
                ExcelPreviewRowData(
                    rowNumber = r.rowNumber,
                    error = r.error,
                    cells = listOf(
                        r.name,
                        r.phone,
                        r.city,
                        r.address,
                        r.openingBalance?.let { AbmsDateUtils.formatMoney(it) } ?: "-",
                        r.notes
                    )
                )
            }
        }
        AbmsBulkPreviewDialog(
            title = if (isVendor) "Vendor Excel Preview" else "Customer Excel Preview",
            columns = columns,
            rows = previewData,
            isImporting = isBulkImporting,
            tagPrefix = if (isVendor) "vendor" else "customer",
            onDismiss = { if (!isBulkImporting) previewRows = null },
            onConfirmImport = {
                isBulkImporting = true
                scope.launch {
                    try {
                        val (imported, skipped) = onBulkImportParties(activeType, rows)
                        val msg = "$imported items successfully imported, $skipped rows skipped"
                        bulkBanner = msg
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        previewRows = null
                    } finally {
                        isBulkImporting = false
                    }
                }
            }
        )
    }

    ledgerParty?.let { party ->
        val partyTxs = transactions.filter { it.partyName.equals(party.name, true) }
        val headers = listOf("Date", "Type", "Invoice", "Method", "Total", "Paid", "Balance")
        val rows = partyTxs.map {
            listOf(
                it.txDate, it.txType, it.invoiceNo, it.paymentMethod,
                AbmsDateUtils.formatMoney(it.totalAmount),
                AbmsDateUtils.formatMoney(it.paidAmount),
                AbmsDateUtils.formatMoney(it.balanceAmount)
            )
        }
        val netBalance = partyTxs.sumOf { it.balanceAmount } + party.openingBalance
        SendDocumentDialog(
            title = "${party.name} Complete Ledger",
            recipientName = party.name,
            recipientPhone = party.phone,
            recipientEmail = party.email,
            summaryText = "${party.name} Ledger Balance: PKR ${AbmsDateUtils.formatMoney(netBalance)}",
            pdfFileProvider = {
                PdfAndCsvExporter.generateTableReportPdf(
                    context, profile, "${party.name} Ledger", headers, rows,
                    listOf("Closing Balance: PKR ${AbmsDateUtils.formatMoney(netBalance)}")
                )
            },
            isOnline = isOnline,
            lang = lang,
            onSendToAbmsChat = { pdf ->
                onSendLedgerToChat("Ledger for ${party.name}", pdf.name, pdf.length())
            },
            onDismiss = { ledgerParty = null }
        )
    }
}

@Composable
fun DailyClosingScreen(
    lang: AppLanguage,
    profile: WorkspaceProfileEntity,
    transactions: List<TransactionEntity>
) {
    val context = LocalContext.current
    val today = AbmsDateUtils.todayIso()
    val todayTxs = remember(transactions, today) { transactions.filter { it.txDate == today } }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AbmsNavy)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AbmsCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AbmsSectionHeading("${AbmsStrings.t(lang, "DAILY CLOSING", "ڈیلی کلوزنگ")} • $today")
                Button(
                    onClick = {
                        val headers = listOf("Account", "Amount PKR")
                        val rows = listOf(
                            listOf("Today Sale", AbmsDateUtils.formatMoney(todaySales)),
                            listOf("Returns / Wapsi", AbmsDateUtils.formatMoney(todayReturns)),
                            listOf("Cash Received", AbmsDateUtils.formatMoney(cashIn)),
                            listOf("Bank Received", AbmsDateUtils.formatMoney(bankIn)),
                            listOf("JazzCash Received", AbmsDateUtils.formatMoney(jazzCashIn)),
                            listOf("EasyPaisa Received", AbmsDateUtils.formatMoney(easyPaisaIn)),
                            listOf("Today Purchase", AbmsDateUtils.formatMoney(todayPurchases)),
                            listOf("Extra Expense", AbmsDateUtils.formatMoney(todayExpenses)),
                            listOf("Carry", AbmsDateUtils.formatMoney(todayCarry)),
                            listOf("Closing Balance", AbmsDateUtils.formatMoney(closingBalance))
                        )
                        val pdf = PdfAndCsvExporter.generateTableReportPdf(context, profile, "Daily Closing $today", headers, rows)
                        PdfAndCsvExporter.shareFile(context, pdf, "application/pdf", "Daily Closing")
                    },
                    colors = abmsGoldButtonColors()
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = "Export Daily Closing PDF", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PDF", fontWeight = FontWeight.Bold)
                }
            }
        }

        AbmsCard(modifier = Modifier.weight(1f)) {
            AbmsSectionHeading(AbmsStrings.t(lang, "TODAY'S CASHBOOK SUMMARY", "آج کی کلوزنگ تفصیل"))
            LazyColumn(modifier = Modifier.weight(1f)) {
                item {
                    SingleLineListRow(AbmsStrings.t(lang, "Today Sale", "آج کی فروخت"), "PKR ${AbmsDateUtils.formatMoney(todaySales)}", AbmsGold)
                    SingleLineListRow(AbmsStrings.t(lang, "Today Returns / Wapsi", "آج کی واپسی"), "PKR ${AbmsDateUtils.formatMoney(todayReturns)}", AbmsAlertRed)
                    SingleLineListRow(AbmsStrings.t(lang, "Cash In", "نقد وصولی"), "PKR ${AbmsDateUtils.formatMoney(cashIn)}")
                    SingleLineListRow(AbmsStrings.t(lang, "Bank In", "بینک وصولی"), "PKR ${AbmsDateUtils.formatMoney(bankIn)}")
                    SingleLineListRow("JazzCash", "PKR ${AbmsDateUtils.formatMoney(jazzCashIn)}")
                    SingleLineListRow("EasyPaisa", "PKR ${AbmsDateUtils.formatMoney(easyPaisaIn)}")
                    SingleLineListRow(AbmsStrings.t(lang, "Today Purchase", "آج کی خریداری"), "PKR ${AbmsDateUtils.formatMoney(todayPurchases)}")
                    SingleLineListRow(AbmsStrings.t(lang, "Extra Expense", "اضافی اخراجات"), "PKR ${AbmsDateUtils.formatMoney(todayExpenses)}")
                    SingleLineListRow(AbmsStrings.t(lang, "Carry", "کیری"), "PKR ${AbmsDateUtils.formatMoney(todayCarry)}")
                    SingleLineListRow(
                        leadingLabel = AbmsStrings.t(lang, "Net Closing Balance", "اختتامی بیلنس"),
                        valueText = "PKR ${AbmsDateUtils.formatMoney(closingBalance)}",
                        accentColor = if (closingBalance >= 0) AbmsSuccessGreen else AbmsAlertRed
                    )
                }
            }
        }
    }
}
