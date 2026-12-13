package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.export.PdfAndCsvExporter
import com.example.data.local.PartyEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.WorkspaceProfileEntity
import com.example.model.*
import com.example.ui.components.SendDocumentDialog
import com.example.ui.components.SingleLineListRow
import com.example.ui.theme.AbmsAlertRed
import com.example.ui.theme.AbmsGold
import com.example.ui.theme.AbmsNavy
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
    onSaveParty: suspend (PartyEntity) -> ActionOutcome,
    onSendLedgerToChat: (String, String, Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeType by remember { mutableStateOf(PartyType.CUSTOMER.code) }
    var search by remember { mutableStateOf("") }
    var editingParty by remember { mutableStateOf<PartyEntity?>(null) }
    var ledgerParty by remember { mutableStateOf<PartyEntity?>(null) }

    val list = remember(parties, activeType, search) {
        val q = search.trim().lowercase()
        parties.filter {
            it.partyType == activeType &&
                (q.isBlank() || it.name.lowercase().contains(q) || it.phone.contains(q))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = activeType == PartyType.CUSTOMER.code,
                    onClick = { activeType = PartyType.CUSTOMER.code },
                    label = { Text(AbmsStrings.t(lang, "Customers", "کسٹمرز")) }
                )
                FilterChip(
                    selected = activeType == PartyType.VENDOR.code,
                    onClick = { activeType = PartyType.VENDOR.code },
                    label = { Text(AbmsStrings.t(lang, "Vendors", "سپلائرز")) }
                )
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = {
                        editingParty = PartyEntity(
                            id = "", partyType = activeType, name = "", phone = "", address = "", email = ""
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AbmsNavy, contentColor = AbmsGold)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(AbmsStrings.t(lang, "Add", "نیا"))
                }
            }
            OutlinedTextField(
                value = search, onValueChange = { search = it },
                label = { Text(AbmsStrings.t(lang, "Search Name / Number", "نام / نمبر تلاش کریں")) },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
        }

        LazyColumn(modifier = Modifier.weight(1f)) {
            if (list.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(AbmsStrings.t(lang, "Directory list is empty.", "فہرست خالی ہے۔"))
                    }
                }
            } else {
                items(list, key = { it.id }) { party ->
                    val partyBal = transactions.filter { it.partyName.equals(party.name, true) }
                        .sumOf { it.balanceAmount } + party.openingBalance
                    SingleLineListRow(
                        leadingLabel = "${party.name} • ${party.phone} • ${party.email}",
                        valueText = "Bal: ${AbmsDateUtils.formatMoney(partyBal)}",
                        onClick = { editingParty = party },
                        trailingIcon = {
                            IconButton(onClick = { ledgerParty = party }) {
                                Icon(Icons.Default.Send, contentDescription = "Send Ledger", tint = AbmsGold)
                            }
                        }
                    )
                }
            }
        }
    }

    editingParty?.let { party ->
        var name by remember { mutableStateOf(party.name) }
        var phone by remember { mutableStateOf(party.phone) }
        var address by remember { mutableStateOf(party.address) }
        var email by remember { mutableStateOf(party.email) }

        AlertDialog(
            onDismissRequest = { editingParty = null },
            title = { Text("${party.partyType} Contact") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Number (WhatsApp)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        onSaveParty(party.copy(name = name, phone = phone, address = address, email = email))
                        editingParty = null
                    }
                }) { Text(AbmsStrings.t(lang, "Save", "محفوظ کریں")) }
            },
            dismissButton = { TextButton(onClick = { editingParty = null }) { Text("Back") } }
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

/**
 * Requirement 20: Daily Closing - Today Sale, Cash, Bank, Balance in One Page.
 */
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
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(AbmsNavy)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${AbmsStrings.t(lang, "Daily Closing", "ڈیلی کلوزنگ")} • $today",
                color = AbmsGold,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
            IconButton(onClick = {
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
            }) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = "Export Daily Closing PDF", tint = AbmsGold)
            }
        }
        HorizontalDivider(color = AbmsGold)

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
