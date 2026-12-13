package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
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
import com.example.data.local.InventoryEntity
import com.example.data.local.WorkspaceProfileEntity
import com.example.model.AbmsDateUtils
import com.example.model.AbmsStrings
import com.example.model.AppLanguage
import com.example.ui.theme.AbmsAlertRed
import com.example.ui.theme.AbmsAlertRedDarkBg
import com.example.ui.theme.AbmsAlertRedLightBg
import com.example.ui.theme.AbmsGold
import com.example.ui.theme.AbmsNavy

@Composable
fun InventoryScreen(
    lang: AppLanguage,
    profile: WorkspaceProfileEntity,
    inventory: List<InventoryEntity>
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var optionalRmbRateText by remember { mutableStateOf(profile.defaultRmbRate.toString()) }
    val optionalRmbRate = optionalRmbRateText.toDoubleOrNull() ?: 0.0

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
    val alertBg = if (profile.darkMode) AbmsAlertRedDarkBg else AbmsAlertRedLightBg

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
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text(AbmsStrings.t(lang, "Search Stock", "اسٹاک تلاش کریں")) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f).testTag("inventory_search_input")
                )
                OutlinedTextField(
                    value = optionalRmbRateText,
                    onValueChange = { optionalRmbRateText = it },
                    label = { Text(AbmsStrings.t(lang, "RMB->PKR (Opt)", "RMB->PKR")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = "Cent = Vendor Rate RMB (e.g. 500000 x 0.021 RMB = 10500 RMB)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val headers = listOf("SKU ID", "SKU Name", "Batch", "In Hand", "Cent RMB", "RMB Total", "Ferigd", "Cost PKR")
                        val rows = filtered.map { item ->
                            val rmbTotal = item.inHandQty * item.centRmb
                            val costPkr = if (optionalRmbRate > 0 && item.centRmb > 0) (item.centRmb * optionalRmbRate) + item.ferigdAmount else item.costPkr
                            listOf(
                                item.skuId, item.skuName, item.batchNo,
                                AbmsDateUtils.formatMoney(item.inHandQty),
                                item.centRmb.toString(),
                                AbmsDateUtils.formatMoney(rmbTotal),
                                item.ferigdSingleLine(),
                                AbmsDateUtils.formatMoney(costPkr)
                            )
                        }
                        val csv = PdfAndCsvExporter.generateCsvFile(context, "ABMS_Stock", headers, rows)
                        PdfAndCsvExporter.shareFile(context, csv, "text/csv", "Stock CSV")
                    },
                    modifier = Modifier.height(40.dp).testTag("inventory_export_csv")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Excel / CSV")
                }
                OutlinedButton(
                    onClick = {
                        val headers = listOf("SKU ID", "Name", "Batch", "In Hand", "Cent RMB", "RMB Total", "Ferigd", "Cost PKR")
                        val rows = filtered.map { item ->
                            val rmbTotal = item.inHandQty * item.centRmb
                            val costPkr = if (optionalRmbRate > 0 && item.centRmb > 0) (item.centRmb * optionalRmbRate) + item.ferigdAmount else item.costPkr
                            listOf(
                                item.skuId, item.skuName, item.batchNo,
                                AbmsDateUtils.formatMoney(item.inHandQty),
                                item.centRmb.toString(),
                                AbmsDateUtils.formatMoney(rmbTotal),
                                item.ferigdSingleLine(),
                                AbmsDateUtils.formatMoney(costPkr)
                            )
                        }
                        val pdf = PdfAndCsvExporter.generateTableReportPdf(context, profile, "Stock Report", headers, rows)
                        PdfAndCsvExporter.shareFile(context, pdf, "application/pdf", "Stock PDF")
                    },
                    modifier = Modifier.height(40.dp).testTag("inventory_export_pdf")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PDF")
                }
            }
        }

        // Single-line Table Header (Ferigd is ONE single line column, no separate mode column!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(hScroll)
                .background(AbmsNavy)
                .padding(vertical = 8.dp, horizontal = 8.dp)
        ) {
            InvCell("SKU ID", 90.dp, true)
            InvCell("SKU Name", 130.dp, true)
            InvCell("In Hand", 80.dp, true)
            InvCell("Cent (RMB)", 80.dp, true)
            InvCell("RMB Total", 100.dp, true)
            InvCell("Ferigd", 145.dp, true)
            InvCell("Cost PKR", 90.dp, true)
            InvCell("Batch", 75.dp, true)
            InvCell("Rec Date", 90.dp, true)
        }
        HorizontalDivider(color = AbmsGold)

        LazyColumn(modifier = Modifier.weight(1f)) {
            if (filtered.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(AbmsStrings.t(lang, "No inventory items yet.", "اسٹاک خالی ہے۔"))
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
                            .background(if (isLow) alertBg else MaterialTheme.colorScheme.surface)
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val ink = if (isLow) AbmsAlertRed else MaterialTheme.colorScheme.onSurface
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
                    HorizontalDivider(thickness = 0.8.dp, color = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }
}

@Composable
private fun InvCell(
    text: String,
    width: Dp,
    header: Boolean = false,
    color: Color = if (header) AbmsGold else MaterialTheme.colorScheme.onSurface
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
