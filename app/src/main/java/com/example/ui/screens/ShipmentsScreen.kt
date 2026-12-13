package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.AbmsJsonMapper
import com.example.data.local.ShipmentEntity
import com.example.model.*
import com.example.ui.components.MasterDropdownField
import com.example.ui.components.OwnerOverrideDialog
import com.example.ui.components.SingleLineListRow
import com.example.ui.theme.AbmsAlertRed
import com.example.ui.theme.AbmsGold
import com.example.ui.theme.AbmsNavy
import com.example.ui.viewmodel.ActionOutcome
import kotlinx.coroutines.launch

@Composable
fun ShipmentsScreen(
    lang: AppLanguage,
    shipments: List<ShipmentEntity>,
    masterOptions: (MasterDataType) -> List<String>,
    onAddShipment: suspend (
        date: String, mode: String, boxes: Int, weightKg: Double, detail: String,
        supplier: String, rate: Double, paid: Double, partyItems: List<ShipmentPartyItem>,
        overrideReason: String?
    ) -> ActionOutcome,
    onUpdateShipmentPayment: suspend (
        shipment: ShipmentEntity, payAmount: Double, method: PaymentMethod,
        note: String, newPartyItems: List<ShipmentPartyItem>?
    ) -> ActionOutcome
) {
    val scope = rememberCoroutineScope()
    var modeFilter by remember { mutableStateOf("All") }
    var showAddDialog by remember { mutableStateOf(false) }
    var detailShipment by remember { mutableStateOf<ShipmentEntity?>(null) }
    var overrideOutcome by remember { mutableStateOf<ActionOutcome.DuplicateNeedsOverride?>(null) }
    var pendingShipmentArgs by remember { mutableStateOf<ShipmentArgs?>(null) }

    val filtered = remember(shipments, modeFilter) {
        when (modeFilter) {
            "By Sea" -> shipments.filter { it.mode.equals("By Sea", true) }
            "By Air" -> shipments.filter { it.mode.equals("By Air", true) }
            else -> shipments
        }
    }

    val totalCount = shipments.size
    val bySeaCount = shipments.count { it.mode.equals("By Sea", true) }
    val byAirCount = shipments.count { it.mode.equals("By Air", true) }
    val totalAmount = shipments.sumOf { it.amount }
    val totalPaid = shipments.sumOf { it.paidAmount }
    val totalBalance = (totalAmount - totalPaid).coerceAtLeast(0.0)

    val hScroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Summary Strip: Total, By Sea, By Air, Total Amount, Paid, Balance
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("${AbmsStrings.t(lang, "Total:", "کل:")} $totalCount", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text("By Sea: $bySeaCount", style = MaterialTheme.typography.labelMedium)
                Text("By Air: $byAirCount", style = MaterialTheme.typography.labelMedium)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Amount: ${AbmsDateUtils.formatMoney(totalAmount)}", style = MaterialTheme.typography.labelMedium)
                Text("Paid: ${AbmsDateUtils.formatMoney(totalPaid)}", style = MaterialTheme.typography.labelMedium)
                Text(
                    "Balance: ${AbmsDateUtils.formatMoney(totalBalance)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (totalBalance > 0) AbmsAlertRed else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("All", "By Sea", "By Air").forEach { tab ->
                    FilterChip(
                        selected = modeFilter == tab,
                        onClick = { modeFilter = tab },
                        label = { Text(tab) }
                    )
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.height(40.dp).testTag("shipment_add_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = AbmsNavy, contentColor = AbmsGold)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(AbmsStrings.t(lang, "Add", "نئی شپمنٹ"))
                }
            }
        }

        // Exact Column Order: Date | Mode | Box | Weight | Days | Detail | Supplier | Rate | Amount | Paid/Partial | Status
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(hScroll)
                .background(AbmsNavy)
                .padding(vertical = 8.dp, horizontal = 8.dp)
        ) {
            ShpCell("Date", 88.dp, true)
            ShpCell("Mode", 75.dp, true)
            ShpCell("Box", 55.dp, true)
            ShpCell("Weight", 70.dp, true)
            ShpCell("Days", 55.dp, true)
            ShpCell("Detail", 110.dp, true)
            ShpCell("Supplier", 105.dp, true)
            ShpCell("Rate", 70.dp, true)
            ShpCell("Amount", 90.dp, true)
            ShpCell("Paid/Partial", 95.dp, true)
            ShpCell("Status", 75.dp, true)
        }
        HorizontalDivider(color = AbmsGold)

        LazyColumn(modifier = Modifier.weight(1f)) {
            if (filtered.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(AbmsStrings.t(lang, "No shipments recorded.", "کوئی شپمنٹ موجود نہیں۔"))
                    }
                }
            } else {
                items(filtered, key = { it.id }) { shp ->
                    val days = AbmsDateUtils.calculateShipmentDays(shp.shipmentDate)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(hScroll)
                            .clickable { detailShipment = shp }
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ShpCell(shp.shipmentDate, 88.dp)
                        ShpCell(shp.mode, 75.dp)
                        ShpCell(shp.boxes.toString(), 55.dp)
                        ShpCell("${shp.weightKg} kg", 70.dp)
                        ShpCell(days.toString(), 55.dp)
                        ShpCell(shp.detail.ifBlank { "View Detail" }, 110.dp, highlight = true)
                        ShpCell(shp.supplierName, 105.dp)
                        ShpCell(AbmsDateUtils.formatMoney(shp.rate), 70.dp)
                        ShpCell(AbmsDateUtils.formatMoney(shp.amount), 90.dp)
                        ShpCell(AbmsDateUtils.formatMoney(shp.paidAmount), 95.dp)
                        ShpCell(shp.status, 75.dp)
                    }
                    HorizontalDivider(thickness = 0.8.dp, color = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }

    if (showAddDialog) {
        AddShipmentDialog(
            lang = lang,
            suppliers = masterOptions(MasterDataType.SUPPLIER),
            modes = masterOptions(MasterDataType.SHIPMENT_MODE).ifEmpty { listOf("By Sea", "By Air") },
            onDismiss = { showAddDialog = false },
            onSave = { args ->
                pendingShipmentArgs = args
                scope.launch {
                    val res = onAddShipment(
                        args.date, args.mode, args.boxes, args.weightKg, args.detail,
                        args.supplier, args.rate, args.paid, args.partyItems, null
                    )
                    when (res) {
                        is ActionOutcome.Success -> showAddDialog = false
                        is ActionOutcome.DuplicateNeedsOverride -> overrideOutcome = res
                        else -> Unit
                    }
                }
            }
        )
    }

    overrideOutcome?.let { dup ->
        OwnerOverrideDialog(
            title = dup.title,
            message = dup.message,
            isOwner = dup.isOwner,
            lang = lang,
            onDismiss = { overrideOutcome = null },
            onOwnerOverride = { reason ->
                val args = pendingShipmentArgs
                overrideOutcome = null
                if (args != null) {
                    scope.launch {
                        val res = onAddShipment(
                            args.date, args.mode, args.boxes, args.weightKg, args.detail,
                            args.supplier, args.rate, args.paid, args.partyItems, reason
                        )
                        if (res is ActionOutcome.Success) showAddDialog = false
                    }
                }
            }
        )
    }

    // Detail Click: Party Items + Payment History Only There
    detailShipment?.let { shp ->
        ShipmentDetailDialog(
            lang = lang,
            shipment = shipments.firstOrNull { it.id == shp.id } ?: shp,
            onDismiss = { detailShipment = null },
            onRecordPayment = { payAmt, method, note, updatedItems ->
                scope.launch {
                    onUpdateShipmentPayment(shp, payAmt, method, note, updatedItems)
                }
            }
        )
    }
}

private data class ShipmentArgs(
    val date: String,
    val mode: String,
    val boxes: Int,
    val weightKg: Double,
    val detail: String,
    val supplier: String,
    val rate: Double,
    val paid: Double,
    val partyItems: List<ShipmentPartyItem>
)

@Composable
private fun ShpCell(text: String, width: Dp, header: Boolean = false, highlight: Boolean = false) {
    Text(
        text = text.ifBlank { "-" },
        style = if (header) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodySmall,
        fontWeight = if (header || highlight) FontWeight.Bold else FontWeight.Normal,
        color = when {
            header -> AbmsGold
            highlight -> AbmsGold
            else -> MaterialTheme.colorScheme.onSurface
        },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp)
    )
}

@Composable
private fun AddShipmentDialog(
    lang: AppLanguage,
    suppliers: List<String>,
    modes: List<String>,
    onDismiss: () -> Unit,
    onSave: (ShipmentArgs) -> Unit
) {
    var date by remember { mutableStateOf(AbmsDateUtils.todayIso()) }
    var mode by remember { mutableStateOf(modes.firstOrNull() ?: "By Sea") }
    var boxesText by remember { mutableStateOf("1") }
    var weightText by remember { mutableStateOf("100") }
    var detail by remember { mutableStateOf("") }
    var supplier by remember { mutableStateOf("") }
    var rateText by remember { mutableStateOf("1.80") }
    var paidText by remember { mutableStateOf("0") }

    val weight = weightText.toDoubleOrNull() ?: 0.0
    val rate = rateText.toDoubleOrNull() ?: 0.0
    val amount = weight * rate

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(AbmsStrings.t(lang, "Add Shipment", "نئی شپمنٹ"), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = date, onValueChange = { date = it },
                    label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                MasterDropdownField(
                    label = "Mode", value = mode, options = modes, onValueChange = { mode = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = boxesText, onValueChange = { boxesText = it },
                        label = { Text("Box") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = weightText, onValueChange = { weightText = it },
                        label = { Text("Weight") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                }
                MasterDropdownField(
                    label = "Supplier", value = supplier, options = suppliers, onValueChange = { supplier = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = rateText, onValueChange = { rateText = it },
                        label = { Text("Rate") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = AbmsDateUtils.formatMoney(amount), onValueChange = {}, readOnly = true,
                        label = { Text("Amount") }, singleLine = true, modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = paidText, onValueChange = { paidText = it },
                    label = { Text("Paid") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = detail, onValueChange = { detail = it },
                    label = { Text("Detail") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    ShipmentArgs(
                        date = date,
                        mode = mode,
                        boxes = boxesText.toIntOrNull() ?: 0,
                        weightKg = weight,
                        detail = detail,
                        supplier = supplier,
                        rate = rate,
                        paid = paidText.toDoubleOrNull() ?: 0.0,
                        partyItems = emptyList()
                    )
                )
            }) {
                Text(AbmsStrings.t(lang, "Save", "محفوظ کریں"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(AbmsStrings.t(lang, "Back", "واپس")) }
        }
    )
}

@Composable
private fun ShipmentDetailDialog(
    lang: AppLanguage,
    shipment: ShipmentEntity,
    onDismiss: () -> Unit,
    onRecordPayment: (Double, PaymentMethod, String, List<ShipmentPartyItem>?) -> Unit
) {
    val partyItems = remember(shipment.partyItemsJson) {
        AbmsJsonMapper.parseShipmentPartyItems(shipment.partyItemsJson)
    }
    val payments = remember(shipment.paymentsJson) {
        AbmsJsonMapper.parseShipmentPayments(shipment.paymentsJson)
    }

    var newParty by remember { mutableStateOf("") }
    var newItemName by remember { mutableStateOf("") }
    var newItemWeight by remember { mutableStateOf("") }
    var payAmountText by remember { mutableStateOf("") }
    var payMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var payNote by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${shipment.supplierName} • ${shipment.shipmentDate}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Mode: ${shipment.mode} | Amount: ${AbmsDateUtils.formatMoney(shipment.amount)} | Paid: ${AbmsDateUtils.formatMoney(shipment.paidAmount)} | Balance: ${AbmsDateUtils.formatMoney((shipment.amount - shipment.paidAmount).coerceAtLeast(0.0))}",
                    style = MaterialTheme.typography.bodySmall
                )
                HorizontalDivider()
                Text(AbmsStrings.t(lang, "Party Items", "پارٹی آئٹمز"), fontWeight = FontWeight.Bold, color = AbmsGold)
                if (partyItems.isEmpty()) {
                    Text(AbmsStrings.t(lang, "No party items added yet.", "کوئی پارٹی آئٹم نہیں۔"), style = MaterialTheme.typography.bodySmall)
                } else {
                    partyItems.forEach { p ->
                        SingleLineListRow("${p.partyName}: ${p.itemName}", "${p.weightKg} kg")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(value = newParty, onValueChange = { newParty = it }, label = { Text("Party") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = newItemName, onValueChange = { newItemName = it }, label = { Text("Item") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = newItemWeight, onValueChange = { newItemWeight = it }, label = { Text("Kg") }, singleLine = true, modifier = Modifier.weight(0.7f))
                }
                OutlinedButton(
                    onClick = {
                        if (newParty.isNotBlank() && newItemName.isNotBlank()) {
                            val updated = partyItems + ShipmentPartyItem(newParty, newItemName, 1.0, newItemWeight.toDoubleOrNull() ?: 0.0, 0.0)
                            onRecordPayment(0.0, payMethod, "", updated)
                            newParty = ""; newItemName = ""; newItemWeight = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(AbmsStrings.t(lang, "Add Party Item", "پارٹی آئٹم شامل کریں"))
                }

                HorizontalDivider()
                Text(AbmsStrings.t(lang, "Payment History", "ادائیگی کی تاریخ"), fontWeight = FontWeight.Bold, color = AbmsGold)
                payments.forEach { p ->
                    SingleLineListRow("${p.date} (${p.method})", AbmsDateUtils.formatMoney(p.amount))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = payAmountText, onValueChange = { payAmountText = it },
                        label = { Text("Pay Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = payNote, onValueChange = { payNote = it },
                        label = { Text("Note") }, singleLine = true, modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PaymentMethod.entries.forEach { m ->
                        FilterChip(selected = payMethod == m, onClick = { payMethod = m }, label = { Text(m.labelEn) })
                    }
                }
                Button(
                    onClick = {
                        val amt = payAmountText.toDoubleOrNull() ?: 0.0
                        if (amt > 0.0) {
                            onRecordPayment(amt, payMethod, payNote, null)
                            payAmountText = ""; payNote = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(AbmsStrings.t(lang, "Record Payment", "ادائیگی درج کریں"))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(AbmsStrings.t(lang, "Close", "بند کریں")) }
        }
    )
}
