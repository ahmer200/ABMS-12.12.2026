package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.EmployeeEntity
import com.example.data.local.ImportantTaskEntity
import com.example.data.local.InventoryEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.WorkspaceProfileEntity
import com.example.model.AbmsDateUtils
import com.example.model.AbmsStrings
import com.example.model.AppLanguage
import com.example.model.AppScreen
import com.example.model.TransactionType
import com.example.ui.components.SingleLineListRow
import com.example.ui.theme.AbmsAlertRed
import com.example.ui.theme.AbmsAlertRedDarkBg
import com.example.ui.theme.AbmsAlertRedLightBg
import com.example.ui.theme.AbmsGold

@Composable
fun DashboardScreen(
    lang: AppLanguage,
    profile: WorkspaceProfileEntity,
    employee: EmployeeEntity,
    inventory: List<InventoryEntity>,
    transactions: List<TransactionEntity>,
    tasks: List<ImportantTaskEntity>,
    canAccessScreen: (AppScreen) -> Boolean,
    onOpenScreen: (AppScreen) -> Unit,
    onOpenQrScanner: () -> Unit,
    onAddTask: (String) -> Unit,
    onToggleTask: (ImportantTaskEntity) -> Unit,
    onLogoutEmployee: () -> Unit
) {
    val sales = remember(transactions) { transactions.filter { it.txType == TransactionType.SALE.code } }
    val paymentDueTotal = remember(sales) { sales.sumOf { it.balanceAmount.coerceAtLeast(0.0) } }
    val pendingCount = remember(sales) { sales.count { it.balanceAmount > 0.01 } }
    val notDispatchedCount = remember(sales) { sales.count { !it.dispatched } }
    val lowStockItems = remember(inventory, profile.lowStockLimit) {
        inventory.filter { it.inHandQty < profile.lowStockLimit }
    }

    var newTaskTitle by remember { mutableStateOf("") }
    val alertRowBg = if (profile.darkMode) AbmsAlertRedDarkBg else AbmsAlertRedLightBg

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Requirement 1: Welcome Ahmer + Code ABMS-AHMER-4829
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${AbmsStrings.t(lang, "Welcome", "خوش آمدید")} ${employee.name}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${AbmsStrings.t(lang, "Code:", "کوڈ:")} ${employee.code}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = onLogoutEmployee,
                    modifier = Modifier.testTag("dashboard_logout_button")
                ) {
                    Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(AbmsStrings.t(lang, "Switch User", "تبدیل صارف"))
                }
            }
            HorizontalDivider(thickness = 1.dp, color = AbmsGold.copy(alpha = 0.5f))
        }

        // Payment Due Row - Colored Red, word "Red" NOT written
        item {
            SingleLineListRow(
                leadingLabel = AbmsStrings.t(lang, "Payment Due", "واجب الادا رقم"),
                valueText = "PKR ${AbmsDateUtils.formatMoney(paymentDueTotal)}",
                accentColor = if (paymentDueTotal > 0) AbmsAlertRed else MaterialTheme.colorScheme.onSurface,
                rowBackground = if (paymentDueTotal > 0) alertRowBg else MaterialTheme.colorScheme.surface,
                onClick = { if (canAccessScreen(AppScreen.REPORTS)) onOpenScreen(AppScreen.REPORTS) },
                trailingIcon = {
                    Icon(
                        Icons.Default.Payments,
                        contentDescription = null,
                        tint = if (paymentDueTotal > 0) AbmsAlertRed else AbmsGold
                    )
                }
            )
        }

        // Pending
        item {
            SingleLineListRow(
                leadingLabel = AbmsStrings.t(lang, "Pending Invoices", "زیر التواء بل"),
                valueText = "$pendingCount",
                onClick = { if (canAccessScreen(AppScreen.SALE)) onOpenScreen(AppScreen.SALE) },
                trailingIcon = { Icon(Icons.Default.HourglassTop, contentDescription = null, tint = AbmsGold) }
            )
        }

        // Not Dispatched
        item {
            SingleLineListRow(
                leadingLabel = AbmsStrings.t(lang, "Not Dispatched", "غیر ڈسپیچ"),
                valueText = "$notDispatchedCount",
                onClick = { if (canAccessScreen(AppScreen.REPORTS)) onOpenScreen(AppScreen.REPORTS) },
                trailingIcon = { Icon(Icons.Default.LocalShipping, contentDescription = null, tint = AbmsGold) }
            )
        }

        // Low Stock Alert (Alert Red color, word "Red" NOT written)
        item {
            val hasLowStock = lowStockItems.isNotEmpty()
            SingleLineListRow(
                leadingLabel = "${AbmsStrings.t(lang, "Low Stock Alert", "کم اسٹاک الرٹ")} (< ${profile.lowStockLimit.toInt()})",
                valueText = "${lowStockItems.size}",
                accentColor = if (hasLowStock) AbmsAlertRed else MaterialTheme.colorScheme.onSurface,
                rowBackground = if (hasLowStock) alertRowBg else MaterialTheme.colorScheme.surface,
                onClick = { if (canAccessScreen(AppScreen.INVENTORY)) onOpenScreen(AppScreen.INVENTORY) },
                trailingIcon = {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (hasLowStock) AbmsAlertRed else AbmsGold
                    )
                }
            )
        }

        // Quick Flows (Single-line action rows - NO CARDS)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = AbmsStrings.t(lang, "QUICK FLOWS", "فوری عمل"),
                    style = MaterialTheme.typography.labelMedium,
                    color = AbmsGold,
                    fontWeight = FontWeight.Bold
                )
            }
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
        }

        item {
            SingleLineListRow(
                leadingLabel = AbmsStrings.t(lang, "QR Scanner", "کیو آر اسکینر"),
                valueText = AbmsStrings.t(lang, "Scan SKU", "اسکین"),
                onClick = onOpenQrScanner,
                trailingIcon = { Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = AbmsGold) }
            )
        }

        if (canAccessScreen(AppScreen.SALE)) {
            item {
                SingleLineListRow(
                    leadingLabel = AbmsStrings.t(lang, "Sale Flow", "فروخت شروع کریں"),
                    valueText = AbmsStrings.t(lang, "Open", "کھولیں"),
                    onClick = { onOpenScreen(AppScreen.SALE) },
                    trailingIcon = { Icon(Icons.Default.PointOfSale, contentDescription = null, tint = AbmsGold) }
                )
            }
        }

        if (canAccessScreen(AppScreen.PURCHASE)) {
            item {
                SingleLineListRow(
                    leadingLabel = AbmsStrings.t(lang, "Purchase Flow", "خریداری شروع کریں"),
                    valueText = AbmsStrings.t(lang, "Open", "کھولیں"),
                    onClick = { onOpenScreen(AppScreen.PURCHASE) },
                    trailingIcon = { Icon(Icons.Default.AddShoppingCart, contentDescription = null, tint = AbmsGold) }
                )
            }
        }

        if (canAccessScreen(AppScreen.DAILY_CLOSING)) {
            item {
                SingleLineListRow(
                    leadingLabel = AbmsStrings.t(lang, "Daily Closing", "ڈیلی کلوزنگ"),
                    valueText = AbmsDateUtils.todayIso(),
                    onClick = { onOpenScreen(AppScreen.DAILY_CLOSING) },
                    trailingIcon = { Icon(Icons.Default.Assessment, contentDescription = null, tint = AbmsGold) }
                )
            }
        }

        if (canAccessScreen(AppScreen.SHIPMENTS)) {
            item {
                SingleLineListRow(
                    leadingLabel = AbmsStrings.t(lang, "Shipments", "شپمنٹس"),
                    valueText = AbmsStrings.t(lang, "Sea / Air", "سمندری / ہوائی"),
                    onClick = { onOpenScreen(AppScreen.SHIPMENTS) },
                    trailingIcon = { Icon(Icons.Default.DirectionsBoat, contentDescription = null, tint = AbmsGold) }
                )
            }
        }

        if (canAccessScreen(AppScreen.REPORTS)) {
            item {
                SingleLineListRow(
                    leadingLabel = AbmsStrings.t(lang, "13 Reports", "13 رپورٹس"),
                    valueText = AbmsStrings.t(lang, "View", "دیکھیں"),
                    onClick = { onOpenScreen(AppScreen.REPORTS) },
                    trailingIcon = { Icon(Icons.Default.Summarize, contentDescription = null, tint = AbmsGold) }
                )
            }
        }

        if (canAccessScreen(AppScreen.DIRECTORY)) {
            item {
                SingleLineListRow(
                    leadingLabel = AbmsStrings.t(lang, "Customer / Vendor Directory", "کسٹمر / سپلائر ڈائریکٹری"),
                    valueText = AbmsStrings.t(lang, "Open", "کھولیں"),
                    onClick = { onOpenScreen(AppScreen.DIRECTORY) },
                    trailingIcon = { Icon(Icons.Default.Contacts, contentDescription = null, tint = AbmsGold) }
                )
            }
        }

        if (canAccessScreen(AppScreen.SETTINGS)) {
            item {
                SingleLineListRow(
                    leadingLabel = AbmsStrings.t(lang, "Settings & Role Assign", "سیٹنگز اور رولز"),
                    valueText = AbmsStrings.t(lang, "Manage", "انتظام"),
                    onClick = { onOpenScreen(AppScreen.SETTINGS) },
                    trailingIcon = { Icon(Icons.Default.Settings, contentDescription = null, tint = AbmsGold) }
                )
            }
        }

        // Important Kaam Section
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = AbmsStrings.t(lang, "IMPORTANT KAAM", "اہم کام"),
                    style = MaterialTheme.typography.labelMedium,
                    color = AbmsGold,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newTaskTitle,
                    onValueChange = { newTaskTitle = it },
                    label = { Text(AbmsStrings.t(lang, "Add Important Kaam...", "اہم کام شامل کریں...")) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (newTaskTitle.isNotBlank()) {
                            onAddTask(newTaskTitle)
                            newTaskTitle = ""
                        }
                    },
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Task")
                }
            }
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
        }

        items(tasks, key = { it.id }) { task ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleTask(task) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = task.done,
                    onCheckedChange = { onToggleTask(task) }
                )
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (task.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (task.done) AbmsStrings.t(lang, "Done", "مکمل") else AbmsStrings.t(lang, "Open", "باقی"),
                    style = MaterialTheme.typography.labelSmall,
                    color = AbmsGold
                )
            }
            HorizontalDivider(thickness = 0.8.dp, color = MaterialTheme.colorScheme.outline)
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
