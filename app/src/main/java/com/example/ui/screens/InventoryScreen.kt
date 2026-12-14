package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.InventoryEntity
import com.example.data.local.WorkspaceProfileEntity
import com.example.model.AbmsDateUtils
import com.example.model.AbmsStrings
import com.example.model.AppLanguage
import com.example.ui.components.AbmsCard
import com.example.ui.components.AbmsSectionHeading
import com.example.ui.components.abmsGoldButtonColors
import com.example.ui.theme.AbmsAlertRed
import com.example.ui.theme.AbmsAlertRedDarkBg
import com.example.ui.theme.AbmsDarkBorder
import com.example.ui.theme.AbmsGold
import com.example.ui.theme.AbmsNavy
import com.example.ui.theme.AbmsNavySurface
import com.example.ui.viewmodel.ActionOutcome
import kotlinx.coroutines.launch

@Composable
fun InventoryScreen(
    lang: AppLanguage,
    profile: WorkspaceProfileEntity,
    inventory: List<InventoryEntity>,
    canDelete: Boolean = false,
    onDeleteInventoryItem: suspend (String) -> ActionOutcome = { ActionOutcome.Error("Not allowed") }
) {
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    var optionalRmbRateText by remember { mutableStateOf("") }
    val optionalRmbRate = optionalRmbRateText.toDoubleOrNull() ?: 0.0

    var actionBanner by remember { mutableStateOf<String?>(null) }
    var selectedItemForAction by remember { mutableStateOf<InventoryEntity?>(null) }

    val filtered = remember(inventory, search) {
        val q = search.trim().lowercase()
        if (q.isBlank()) inventory
        else inventory.filter {
            it.skuId.lowercase().contains(q) ||
                it.skuName.lowercase().contains(q) ||
                it.category.lowercase().contains(q) ||
                it.batchNo.lowercase().contains(q)
        }
    }

    val hScroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AbmsNavy)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Card 1: Search & Optional RMB->PKR (NO Import / Export buttons on Inventory)
        AbmsCard {
            AbmsSectionHeading(AbmsStrings.t(lang, "INVENTORY STOCK", "انوینٹری اسٹاک"))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text(AbmsStrings.t(lang, "Search Stock", "اسٹاک تلاش کریں")) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AbmsGold) },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f).testTag("inventory_search_input")
                )
                OutlinedTextField(
                    value = optionalRmbRateText,
                    onValueChange = { optionalRmbRateText = it },
                    label = { Text(AbmsStrings.t(lang, "RMB->PKR (Optional)", "RMB->PKR (اختیاری)")) },
                    placeholder = { Text(profile.defaultRmbRate.toString()) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            if (!actionBanner.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AbmsNavy, RoundedCornerShape(8.dp))
                        .border(1.dp, AbmsGold, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = actionBanner ?: "",
                        color = AbmsGold,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { actionBanner = null },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                    ) {
                        Text("OK", color = AbmsGold)
                    }
                }
            }
        }

        // Card 2: Inventory Table (Cent RMB, Freight single-line By Sea / By Air, RMB->PKR Optional)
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
                    InvCell("SKU ID", 90.dp, true)
                    InvCell("SKU Name", 130.dp, true)
                    InvCell("In Hand", 80.dp, true)
                    InvCell("Cent (RMB)", 80.dp, true)
                    InvCell("RMB Total", 100.dp, true)
                    InvCell("Freight", 145.dp, true)
                    InvCell("Cost PKR", 90.dp, true)
                    InvCell("Batch", 75.dp, true)
                    InvCell("Rec Date", 90.dp, true)
                }
                HorizontalDivider(color = AbmsGold.copy(alpha = 0.7f))

                LazyColumn(modifier = Modifier.weight(1f)) {
                    if (filtered.isEmpty()) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text(AbmsStrings.t(lang, "No inventory items yet.", "اسٹاک خالی ہے۔"), color = Color(0xFFCBD5E1))
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { item ->
                            val isLow = item.inHandQty < profile.lowStockLimit
                            val rmbTotal = item.inHandQty * item.centRmb
                            val effectiveCostPkr = if (optionalRmbRate > 0.0 && item.centRmb > 0.0) {
                                (item.centRmb * optionalRmbRate) + item.ferigdAmount
                            } else {
                                item.costPkr
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(hScroll)
                                    .background(if (isLow) AbmsAlertRedDarkBg else AbmsNavySurface)
                                    .clickable { selectedItemForAction = item }
                                    .padding(vertical = 10.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val ink = if (isLow) Color(0xFFFECACA) else Color.White
                                InvCell(item.skuId, 90.dp, false, ink)
                                InvCell(item.skuName, 130.dp, false, ink)
                                InvCell("${AbmsDateUtils.formatMoney(item.inHandQty)} ${item.unit}", 80.dp, false, ink)
                                InvCell("${item.centRmb}", 80.dp, false, ink)
                                InvCell("${AbmsDateUtils.formatMoney(rmbTotal)} RMB", 100.dp, false, ink)
                                InvCell(item.ferigdSingleLine(), 145.dp, false, ink)
                                InvCell(
                                    if (effectiveCostPkr > 0) "PKR ${AbmsDateUtils.formatMoney(effectiveCostPkr)}" else "-",
                                    90.dp, false, ink
                                )
                                InvCell(item.batchNo, 75.dp, false, ink)
                                InvCell(item.recDate, 90.dp, false, ink)
                            }
                            HorizontalDivider(thickness = 0.8.dp, color = AbmsDarkBorder)
                        }
                    }
                }
            }
        }
    }

    selectedItemForAction?.let { item ->
        AlertDialog(
            onDismissRequest = { selectedItemForAction = null },
            containerColor = AbmsNavySurface,
            titleContentColor = AbmsGold,
            textContentColor = Color.White,
            title = { Text("${item.skuId} • ${item.skuName}", color = AbmsGold, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("In Hand: ${AbmsDateUtils.formatMoney(item.inHandQty)} ${item.unit}")
                    Text("Cent RMB: ${item.centRmb}")
                    Text(item.ferigdSingleLine())
                    Text("Cost PKR: ${AbmsDateUtils.formatMoney(item.costPkr)}")
                    if (item.supplierName.isNotBlank()) Text("Supplier: ${item.supplierName}")
                    if (item.remarks.isNotBlank()) Text("Remarks: ${item.remarks}")
                }
            },
            confirmButton = {
                Button(onClick = { selectedItemForAction = null }, colors = abmsGoldButtonColors()) {
                    Text(AbmsStrings.t(lang, "OK", "ٹھیک ہے"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                if (canDelete) {
                    TextButton(onClick = {
                        scope.launch {
                            val res = onDeleteInventoryItem(item.id)
                            selectedItemForAction = null
                            if (res is ActionOutcome.Success) {
                                actionBanner = res.message
                            } else if (res is ActionOutcome.Error) {
                                actionBanner = res.message
                            }
                        }
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = AbmsAlertRed, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(AbmsStrings.t(lang, "Delete", "حذف"), color = AbmsAlertRed)
                    }
                }
            }
        )
    }
}

@Composable
private fun InvCell(
    text: String,
    width: Dp,
    header: Boolean = false,
    color: Color = if (header) AbmsGold else Color.White
) {
    Text(
        text = text.ifBlank { "-" },
        style = if (header) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodySmall,
        fontWeight = if (header) FontWeight.Bold else FontWeight.Normal,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp)
    )
}
