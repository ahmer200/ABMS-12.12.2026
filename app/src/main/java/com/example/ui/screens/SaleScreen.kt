package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCartCheckout
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.export.PdfAndCsvExporter
import com.example.data.local.*
import com.example.model.*
import com.example.ui.components.AbmsCard
import com.example.ui.components.AbmsSectionHeading
import com.example.ui.components.MasterDropdownField
import com.example.ui.components.OwnerOverrideDialog
import com.example.ui.components.SendDocumentDialog
import com.example.ui.components.abmsFilterChipColors
import com.example.ui.components.abmsGoldButtonColors
import com.example.ui.theme.AbmsAlertRed
import com.example.ui.theme.AbmsDarkBorder
import com.example.ui.theme.AbmsGold
import com.example.ui.theme.AbmsNavy
import com.example.ui.theme.AbmsNavySurface
import com.example.ui.theme.AbmsSuccessGreen
import com.example.ui.viewmodel.ActionOutcome
import kotlinx.coroutines.launch

@Composable
fun SaleScreen(
    lang: AppLanguage,
    profile: WorkspaceProfileEntity,
    inventory: List<InventoryEntity>,
    parties: List<PartyEntity>,
    salesHistory: List<TransactionEntity>,
    canEdit: Boolean = true,
    masterOptions: (MasterDataType) -> List<String>,
    isOnline: Boolean,
    onCheckoutSale: suspend (
        invoiceNo: String, party: PartyEntity?, walkInName: String, walkInPhone: String,
        cart: List<SaleCartLine>, paymentMethod: PaymentMethod, paidAmount: Double,
        dispatched: Boolean, remarks: String, overrideReason: String?
    ) -> ActionOutcome,
    onProcessReturn: suspend (
        originalSale: TransactionEntity, itemId: String, returnQty: Double,
        unitPrice: Double, paymentMethod: PaymentMethod, remarks: String
    ) -> ActionOutcome,
    onSendInvoiceToChat: (String, String, Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fSize by remember { mutableStateOf("") }
    var fCat by remember { mutableStateOf("") }
    var fSub by remember { mutableStateOf("") }
    var fColor by remember { mutableStateOf("") }
    var fShape by remember { mutableStateOf("") }
    var fOneTp by remember { mutableStateOf("") }
    var fUnit by remember { mutableStateOf("") }
    var fBatch by remember { mutableStateOf("") }
    var searchApplied by remember { mutableStateOf(false) }

    val matchingItems = remember(
        inventory, searchApplied, fSize, fCat, fSub, fColor, fShape, fOneTp, fUnit, fBatch
    ) {
        if (!searchApplied) {
            inventory
        } else {
            inventory.filter { item ->
                (fSize.isBlank() || item.size.contains(fSize.trim(), true)) &&
                    (fCat.isBlank() || item.category.contains(fCat.trim(), true)) &&
                    (fSub.isBlank() || item.subCategory.contains(fSub.trim(), true)) &&
                    (fColor.isBlank() || item.colour.contains(fColor.trim(), true)) &&
                    (fShape.isBlank() || item.shape.contains(fShape.trim(), true)) &&
                    (fOneTp.isBlank() || item.oneTp.contains(fOneTp.trim(), true)) &&
                    (fUnit.isBlank() || item.unit.contains(fUnit.trim(), true)) &&
                    (fBatch.isBlank() || item.batchNo.contains(fBatch.trim(), true))
            }
        }
    }

    var selectedItem by remember { mutableStateOf<InventoryEntity?>(null) }
    var cart by remember { mutableStateOf<List<SaleCartLine>>(emptyList()) }
    var showCheckoutDialog by remember { mutableStateOf(false) }
    var showReturnDialog by remember { mutableStateOf(false) }
    var completedSaleTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    val hScroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AbmsNavy)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Card 1: Filters
        AbmsCard {
            AbmsSectionHeading(AbmsStrings.t(lang, "SALE FILTERS", "فروخت فلٹرز"))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterMiniField(fSize, { fSize = it }, AbmsStrings.t(lang, "Size", "سائز"), Modifier.weight(1f))
                FilterMiniField(fCat, { fCat = it }, AbmsStrings.t(lang, "Category", "کیٹیگری"), Modifier.weight(1f))
                FilterMiniField(fSub, { fSub = it }, AbmsStrings.t(lang, "Sub", "سب"), Modifier.weight(1f))
                FilterMiniField(fColor, { fColor = it }, AbmsStrings.t(lang, "Color", "رنگ"), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterMiniField(fShape, { fShape = it }, AbmsStrings.t(lang, "Shape", "شکل"), Modifier.weight(1f))
                FilterMiniField(fOneTp, { fOneTp = it }, "1TP", Modifier.weight(1f))
                FilterMiniField(fUnit, { fUnit = it }, AbmsStrings.t(lang, "Unit", "یونٹ"), Modifier.weight(1f))
                FilterMiniField(fBatch, { fBatch = it }, AbmsStrings.t(lang, "Batch", "بیچ"), Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { searchApplied = true },
                    modifier = Modifier.height(42.dp).testTag("sale_search_button"),
                    colors = abmsGoldButtonColors()
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("SEARCH", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = {
                        fSize = ""; fCat = ""; fSub = ""; fColor = ""
                        fShape = ""; fOneTp = ""; fUnit = ""; fBatch = ""
                        searchApplied = false
                    },
                    border = BorderStroke(1.dp, AbmsDarkBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AbmsGold),
                    modifier = Modifier.height(42.dp).testTag("sale_clear_button")
                ) {
                    Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("CLEAR")
                }
                Spacer(Modifier.weight(1f))
                if (canEdit) {
                    OutlinedButton(
                        onClick = { showReturnDialog = true },
                        border = BorderStroke(1.dp, AbmsAlertRed),
                        modifier = Modifier.height(42.dp).testTag("sale_return_button")
                    ) {
                        Icon(Icons.Default.AssignmentReturn, contentDescription = null, tint = AbmsAlertRed, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(AbmsStrings.t(lang, "Return", "واپسی"), color = AbmsAlertRed)
                    }
                }
            }
        }

        if (!statusMsg.isNullOrBlank()) {
            Text(
                text = statusMsg!!,
                color = if (isError) AbmsAlertRed else AbmsSuccessGreen,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // Card 2: Stock Table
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
                        .horizontalScroll(hScroll)
                        .background(AbmsNavySurface)
                        .padding(vertical = 10.dp, horizontal = 8.dp)
                ) {
                    TableCell("SKU ID", 95.dp, true)
                    TableCell("SKU Name", 130.dp, true)
                    TableCell("In Hand", 80.dp, true)
                    TableCell("Size", 70.dp, true)
                    TableCell("Category", 85.dp, true)
                    TableCell("Sub", 80.dp, true)
                    TableCell("Color", 75.dp, true)
                    TableCell("Shape", 75.dp, true)
                    TableCell("1TP", 65.dp, true)
                    TableCell("Unit", 65.dp, true)
                    TableCell("Batch", 75.dp, true)
                    TableCell("Cent", 65.dp, true)
                    TableCell("Freight", 130.dp, true)
                    TableCell("Rec Date", 90.dp, true)
                    TableCell("Remarks", 110.dp, true)
                }
                HorizontalDivider(color = AbmsGold.copy(alpha = 0.7f))

                LazyColumn(modifier = Modifier.weight(1f)) {
                    if (matchingItems.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(AbmsStrings.t(lang, "No matching items in inventory.", "کوئی آئٹم نہیں ملا۔"), color = Color(0xFFCBD5E1))
                            }
                        }
                    } else {
                        items(matchingItems, key = { it.id }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(hScroll)
                                    .clickable(enabled = canEdit) { selectedItem = item }
                                    .padding(vertical = 10.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TableCell(item.skuId, 95.dp)
                                TableCell(item.skuName, 130.dp)
                                TableCell("${AbmsDateUtils.formatMoney(item.inHandQty)} ${item.unit}", 80.dp)
                                TableCell(item.size, 70.dp)
                                TableCell(item.category, 85.dp)
                                TableCell(item.subCategory, 80.dp)
                                TableCell(item.colour, 75.dp)
                                TableCell(item.shape, 75.dp)
                                TableCell(item.oneTp, 65.dp)
                                TableCell(item.unit, 65.dp)
                                TableCell(item.batchNo, 75.dp)
                                TableCell(item.centRmb.toString(), 65.dp)
                                TableCell(item.ferigdSingleLine(), 130.dp)
                                TableCell(item.recDate, 90.dp)
                                TableCell(item.remarks, 110.dp)
                            }
                            HorizontalDivider(thickness = 0.8.dp, color = AbmsDarkBorder)
                        }
                    }
                }
            }
        }

        // Cart bottom card (#13233F)
        if (cart.isNotEmpty()) {
            val cartTotal = cart.sumOf { it.lineTotal }
            AbmsCard(borderColor = AbmsGold.copy(alpha = 0.6f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${cart.size} ${AbmsStrings.t(lang, "Items in Cart", "آئٹمز کارٹ میں")}",
                            color = AbmsGold,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "PKR ${AbmsDateUtils.formatMoney(cartTotal)}",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Button(
                        onClick = { showCheckoutDialog = true },
                        colors = abmsGoldButtonColors(),
                        modifier = Modifier.height(48.dp).testTag("sale_checkout_button")
                    ) {
                        Icon(Icons.Default.ShoppingCartCheckout, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(AbmsStrings.t(lang, "Checkout", "بل مکمل کریں"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    selectedItem?.let { item ->
        SaleItemAddToCartDialog(
            item = item,
            lang = lang,
            onDismiss = { selectedItem = null },
            onAddToCart = { line ->
                cart = cart + line
                selectedItem = null
                statusMsg = "${line.skuId} x ${line.qty} added to cart"
                isError = false
            }
        )
    }

    var pendingOverrideCheckout by remember { mutableStateOf<ActionOutcome.DuplicateNeedsOverride?>(null) }
    var lastCheckoutArgs by remember { mutableStateOf<Triple<String, PartyEntity?, Triple<String, String, Triple<PaymentMethod, Double, Pair<Boolean, String>>>>?>(null) }

    if (showCheckoutDialog) {
        SaleCheckoutDialog(
            lang = lang,
            cart = cart,
            customers = parties.filter { it.partyType == PartyType.CUSTOMER.code },
            onDismiss = { showCheckoutDialog = false },
            onConfirm = { invNo, party, walkName, walkPhone, method, paid, dispatched, remarks, overrideReason ->
                lastCheckoutArgs = Triple(invNo, party, Triple(walkName, walkPhone, Triple(method, paid, dispatched to remarks)))
                scope.launch {
                    val outcome = onCheckoutSale(invNo, party, walkName, walkPhone, cart, method, paid, dispatched, remarks, overrideReason)
                    when (outcome) {
                        is ActionOutcome.Success -> {
                            showCheckoutDialog = false
                            cart = emptyList()
                            isError = false
                            statusMsg = outcome.message
                            completedSaleTx = salesHistory.firstOrNull { it.id == outcome.generatedId }
                                ?: TransactionEntity(
                                    id = outcome.generatedId,
                                    txType = TransactionType.SALE.code,
                                    invoiceNo = invNo,
                                    partyId = party?.id ?: "",
                                    partyName = party?.name ?: walkName.ifBlank { "Walk-In" },
                                    partyPhone = party?.phone ?: walkPhone,
                                    shipmentMode = "",
                                    paymentMethod = method.code,
                                    totalAmount = cart.sumOf { it.lineTotal },
                                    paidAmount = paid,
                                    balanceAmount = cart.sumOf { it.lineTotal } - paid,
                                    dispatched = dispatched,
                                    returnForInvoice = "",
                                    remarks = remarks,
                                    itemsJson = AbmsJsonMapper.serializeCartLines(cart),
                                    createdByCode = "",
                                    txDate = AbmsDateUtils.todayIso()
                                )
                        }
                        is ActionOutcome.DuplicateNeedsOverride -> {
                            pendingOverrideCheckout = outcome
                        }
                        is ActionOutcome.Error -> {
                            isError = true
                            statusMsg = outcome.message
                        }
                        else -> Unit
                    }
                }
            }
        )
    }

    pendingOverrideCheckout?.let { dup ->
        OwnerOverrideDialog(
            title = dup.title,
            message = dup.message,
            isOwner = dup.isOwner,
            lang = lang,
            onDismiss = { pendingOverrideCheckout = null },
            onOwnerOverride = { reason ->
                val args = lastCheckoutArgs
                pendingOverrideCheckout = null
                if (args != null) {
                    val (invNo, party, rest) = args
                    val (walkName, walkPhone, rest2) = rest
                    val (method, paid, dispRem) = rest2
                    scope.launch {
                        val outcome = onCheckoutSale(invNo, party, walkName, walkPhone, cart, method, paid, dispRem.first, dispRem.second, reason)
                        if (outcome is ActionOutcome.Success) {
                            showCheckoutDialog = false
                            cart = emptyList()
                            isError = false
                            statusMsg = outcome.message
                        } else if (outcome is ActionOutcome.Error) {
                            isError = true
                            statusMsg = outcome.message
                        }
                    }
                }
            }
        )
    }

    completedSaleTx?.let { tx ->
        SendDocumentDialog(
            title = "${AbmsStrings.t(lang, "Send Invoice", "انوائس بھیجیں")} #${tx.invoiceNo}",
            recipientName = tx.partyName,
            recipientPhone = tx.partyPhone,
            recipientEmail = parties.firstOrNull { it.id == tx.partyId }?.email ?: "",
            summaryText = "ABMS Invoice #${tx.invoiceNo} | Total: PKR ${AbmsDateUtils.formatMoney(tx.totalAmount)} | Paid: PKR ${AbmsDateUtils.formatMoney(tx.paidAmount)} | Balance: PKR ${AbmsDateUtils.formatMoney(tx.balanceAmount)}",
            pdfFileProvider = { PdfAndCsvExporter.generateInvoicePdf(context, profile, tx) },
            isOnline = isOnline,
            lang = lang,
            onSendToAbmsChat = { pdf ->
                onSendInvoiceToChat("Invoice #${tx.invoiceNo} for ${tx.partyName}", pdf.name, pdf.length())
            },
            onDismiss = { completedSaleTx = null }
        )
    }

    if (showReturnDialog) {
        ReturnWapsiDialog(
            lang = lang,
            sales = salesHistory,
            onDismiss = { showReturnDialog = false },
            onConfirmReturn = { saleTx, itemId, retQty, unitPrice, method, remarks ->
                scope.launch {
                    val res = onProcessReturn(saleTx, itemId, retQty, unitPrice, method, remarks)
                    when (res) {
                        is ActionOutcome.Success -> {
                            showReturnDialog = false
                            isError = false
                            statusMsg = res.message
                        }
                        is ActionOutcome.Error -> {
                            isError = true
                            statusMsg = res.message
                        }
                        else -> Unit
                    }
                }
            }
        )
    }
}

@Composable
private fun FilterMiniField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        modifier = modifier
    )
}

@Composable
private fun TableCell(text: String, width: Dp, header: Boolean = false) {
    Text(
        text = text.ifBlank { "-" },
        style = if (header) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodySmall,
        fontWeight = if (header) FontWeight.Bold else FontWeight.Normal,
        color = if (header) AbmsGold else Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp)
    )
}

@Composable
private fun SaleItemAddToCartDialog(
    item: InventoryEntity,
    lang: AppLanguage,
    onDismiss: () -> Unit,
    onAddToCart: (SaleCartLine) -> Unit
) {
    var qtyText by remember { mutableStateOf("1") }
    var pricingMode by remember { mutableStateOf("+10%") }
    var customPctText by remember { mutableStateOf("25") }
    var manualPriceText by remember { mutableStateOf(item.pricePkr.toString()) }

    val baseCost = if (item.costPkr > 0) item.costPkr else item.pricePkr
    val computedUnitPrice = when (pricingMode) {
        "+10%" -> baseCost * 1.10
        "+15%" -> baseCost * 1.15
        "+20%" -> baseCost * 1.20
        "Custom %" -> baseCost * (1.0 + ((customPctText.toDoubleOrNull() ?: 0.0) / 100.0))
        else -> manualPriceText.toDoubleOrNull() ?: 0.0
    }
    val qtyVal = qtyText.toDoubleOrNull() ?: 0.0
    val invalidQty = qtyVal <= 0.0 || qtyVal > item.inHandQty

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AbmsNavySurface,
        titleContentColor = AbmsGold,
        textContentColor = Color.White,
        title = { Text("${item.skuId} • ${item.skuName}", fontWeight = FontWeight.Bold, color = AbmsGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // In Hand Locked Read-Only
                OutlinedTextField(
                    value = AbmsDateUtils.formatMoney(item.inHandQty),
                    onValueChange = {},
                    readOnly = true,
                    enabled = false,
                    label = { Text(AbmsStrings.t(lang, "In Hand (Locked)", "موجودہ اسٹاک (لاک)")) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text(AbmsStrings.t(lang, "Qty (Manual)", "مقدار")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = invalidQty,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Cost PKR: ${AbmsDateUtils.formatMoney(baseCost)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AbmsGold
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("+10%", "+15%", "+20%", "Custom %", "Manual").forEach { mode ->
                        FilterChip(
                            selected = pricingMode == mode,
                            onClick = { pricingMode = mode },
                            colors = abmsFilterChipColors(),
                            label = { Text(mode) }
                        )
                    }
                }
                if (pricingMode == "Custom %") {
                    OutlinedTextField(
                        value = customPctText,
                        onValueChange = { customPctText = it },
                        label = { Text("Custom %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (pricingMode == "Manual") {
                    OutlinedTextField(
                        value = manualPriceText,
                        onValueChange = { manualPriceText = it },
                        label = { Text(AbmsStrings.t(lang, "Manual Price (PKR)", "دستی قیمت")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text(
                    text = "${AbmsStrings.t(lang, "Unit Price:", "فی یونٹ:")} PKR ${AbmsDateUtils.formatMoney(computedUnitPrice)} | ${AbmsStrings.t(lang, "Total:", "کل:")} PKR ${AbmsDateUtils.formatMoney(computedUnitPrice * qtyVal)}",
                    fontWeight = FontWeight.Bold,
                    color = AbmsGold
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAddToCart(
                        SaleCartLine(
                            itemId = item.id,
                            skuId = item.skuId,
                            skuName = item.skuName,
                            qty = qtyVal,
                            costPkr = baseCost,
                            unitPrice = computedUnitPrice,
                            inHandBefore = item.inHandQty,
                            pricingLabel = pricingMode
                        )
                    )
                },
                enabled = !invalidQty && computedUnitPrice > 0.0,
                colors = abmsGoldButtonColors()
            ) {
                Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(AbmsStrings.t(lang, "Add to Cart", "کارٹ میں شامل کریں"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(AbmsStrings.t(lang, "Back", "واپس"), color = AbmsGold)
            }
        }
    )
}

@Composable
private fun SaleCheckoutDialog(
    lang: AppLanguage,
    cart: List<SaleCartLine>,
    customers: List<PartyEntity>,
    onDismiss: () -> Unit,
    onConfirm: (
        invNo: String, party: PartyEntity?, walkName: String, walkPhone: String,
        method: PaymentMethod, paid: Double, dispatched: Boolean, remarks: String, overrideReason: String?
    ) -> Unit
) {
    val total = cart.sumOf { it.lineTotal }
    var invoiceNo by remember { mutableStateOf("INV-${System.currentTimeMillis().toString().takeLast(6)}") }
    var selectedCustomer by remember { mutableStateOf<PartyEntity?>(null) }
    var walkName by remember { mutableStateOf("") }
    var walkPhone by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var paidText by remember { mutableStateOf(total.toString()) }
    var dispatched by remember { mutableStateOf(false) }
    var remarks by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AbmsNavySurface,
        titleContentColor = AbmsGold,
        textContentColor = Color.White,
        title = { Text(AbmsStrings.t(lang, "Sale Checkout", "بل مکمل کریں"), fontWeight = FontWeight.Bold, color = AbmsGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = invoiceNo,
                    onValueChange = { invoiceNo = it },
                    label = { Text(AbmsStrings.t(lang, "Invoice No", "انوائس نمبر")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                MasterDropdownField(
                    label = AbmsStrings.t(lang, "Select Customer", "کسٹمر منتخب کریں"),
                    value = selectedCustomer?.name ?: walkName,
                    options = customers.map { it.name },
                    onValueChange = { name ->
                        selectedCustomer = customers.firstOrNull { it.name.equals(name, true) }
                        walkName = name
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (selectedCustomer == null) {
                    OutlinedTextField(
                        value = walkPhone,
                        onValueChange = { walkPhone = it },
                        label = { Text(AbmsStrings.t(lang, "Customer Phone (WhatsApp)", "فون نمبر")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PaymentMethod.entries.forEach { method ->
                        FilterChip(
                            selected = paymentMethod == method,
                            onClick = { paymentMethod = method },
                            colors = abmsFilterChipColors(),
                            label = { Text(if (lang == AppLanguage.UR) method.labelUr else method.labelEn) }
                        )
                    }
                }
                OutlinedTextField(
                    value = paidText,
                    onValueChange = { paidText = it },
                    label = { Text("${AbmsStrings.t(lang, "Paid Amount", "ادا شدہ")} (Total: ${AbmsDateUtils.formatMoney(total)})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = dispatched, onCheckedChange = { dispatched = it })
                    Text(AbmsStrings.t(lang, "Dispatched", "ڈسپیچ ہوگیا"))
                }
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text(AbmsStrings.t(lang, "Remarks", "ریمارکس")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        invoiceNo, selectedCustomer, walkName, walkPhone,
                        paymentMethod, paidText.toDoubleOrNull() ?: 0.0, dispatched, remarks, null
                    )
                },
                colors = abmsGoldButtonColors()
            ) {
                Text(AbmsStrings.t(lang, "Confirm & Send Invoice", "محفوظ کریں"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(AbmsStrings.t(lang, "Back", "واپس"), color = AbmsGold)
            }
        }
    )
}

@Composable
private fun ReturnWapsiDialog(
    lang: AppLanguage,
    sales: List<TransactionEntity>,
    onDismiss: () -> Unit,
    onConfirmReturn: (TransactionEntity, String, Double, Double, PaymentMethod, String) -> Unit
) {
    var selectedSale by remember { mutableStateOf(sales.firstOrNull()) }
    val lines = remember(selectedSale) {
        selectedSale?.let { AbmsJsonMapper.parseCartLines(it.itemsJson) }.orEmpty()
    }
    var selectedLine by remember(lines) { mutableStateOf(lines.firstOrNull()) }
    var returnQtyText by remember { mutableStateOf("1") }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var remarks by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AbmsNavySurface,
        titleContentColor = AbmsGold,
        textContentColor = Color.White,
        title = { Text(AbmsStrings.t(lang, "Return / Wapsi", "واپسی (Return)"), fontWeight = FontWeight.Bold, color = AbmsGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (sales.isEmpty()) {
                    Text(AbmsStrings.t(lang, "No sale invoices available to return.", "واپسی کے لیے کوئی فروخت موجود نہیں۔"))
                } else {
                    MasterDropdownField(
                        label = AbmsStrings.t(lang, "Invoice #", "انوائس نمبر"),
                        value = selectedSale?.invoiceNo ?: "",
                        options = sales.map { it.invoiceNo },
                        onValueChange = { inv ->
                            selectedSale = sales.firstOrNull { it.invoiceNo == inv }
                        }
                    )
                    if (lines.isNotEmpty()) {
                        MasterDropdownField(
                            label = AbmsStrings.t(lang, "Item SKU", "آئٹم"),
                            value = selectedLine?.let { "${it.skuId} (${it.qty})" } ?: "",
                            options = lines.map { "${it.skuId} (${it.qty})" },
                            onValueChange = { label ->
                                selectedLine = lines.firstOrNull { "${it.skuId} (${it.qty})" == label }
                            }
                        )
                    }
                    OutlinedTextField(
                        value = returnQtyText,
                        onValueChange = { returnQtyText = it },
                        label = { Text(AbmsStrings.t(lang, "Return Qty", "واپسی مقدار")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PaymentMethod.entries.forEach { m ->
                            FilterChip(
                                selected = method == m,
                                onClick = { method = m },
                                colors = abmsFilterChipColors(),
                                label = { Text(m.labelEn) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = remarks,
                        onValueChange = { remarks = it },
                        label = { Text(AbmsStrings.t(lang, "Remarks", "وجہ / ریمارکس")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            if (selectedSale != null && selectedLine != null) {
                Button(
                    onClick = {
                        val qty = returnQtyText.toDoubleOrNull() ?: 0.0
                        onConfirmReturn(
                            selectedSale!!,
                            selectedLine!!.itemId,
                            qty,
                            selectedLine!!.unitPrice,
                            method,
                            remarks
                        )
                    },
                    colors = abmsGoldButtonColors()
                ) {
                    Text(AbmsStrings.t(lang, "Process Return", "واپسی درج کریں"), fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(AbmsStrings.t(lang, "Back", "واپس"), color = AbmsGold)
            }
        }
    )
}
