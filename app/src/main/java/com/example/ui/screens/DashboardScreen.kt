package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.model.EmployeeRole
import com.example.model.TransactionType
import com.example.ui.components.AbmsCard
import com.example.ui.components.AbmsSectionHeading
import com.example.ui.components.abmsGoldButtonColors
import com.example.ui.theme.AbmsAlertRed
import com.example.ui.theme.AbmsAlertRedDarkBg
import com.example.ui.theme.AbmsBlackText
import com.example.ui.theme.AbmsDarkBorder
import com.example.ui.theme.AbmsGold
import com.example.ui.theme.AbmsNavy
import com.example.ui.theme.AbmsNavySurface
import com.example.ui.theme.AbmsSuccessGreen
import java.io.OutputStream

private data class QuickFlowItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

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
    onDeleteTask: (String) -> Unit = {},
    onWriteFullWorkbook: (OutputStream) -> Unit = {},
    onShareFullWorkbookFallback: () -> Unit = {},
    onLogoutEmployee: () -> Unit
) {
    val context = LocalContext.current
    val workbookSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    onWriteFullWorkbook(out)
                }
                Toast.makeText(context, "Downloaded ABMS_Full_Workbook.xlsx (9 Sheets)", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Workbook save failed: ${e.message ?: "Error"}", Toast.LENGTH_LONG).show()
            }
        }
    }
    val sales = remember(transactions) { transactions.filter { it.txType == TransactionType.SALE.code } }
    val paymentDueTotal = remember(sales) { sales.sumOf { it.balanceAmount.coerceAtLeast(0.0) } }
    val pendingCount = remember(sales) { sales.count { it.balanceAmount > 0.01 } }
    val notDispatchedCount = remember(sales) { sales.count { !it.dispatched } }
    val lowStockItems = remember(inventory, profile.lowStockLimit) {
        inventory.filter { it.inHandQty < profile.lowStockLimit }
    }
    val isOwner = employee.role == EmployeeRole.OWNER.code
    val canDelete = isOwner || employee.canDelete
    val canEdit = isOwner || employee.canEdit

    var newTaskTitle by remember { mutableStateOf("") }

    val quickFlows = remember(lang, employee) {
        buildList {
            add(
                QuickFlowItem(
                    title = AbmsStrings.t(lang, "QR Scanner", "کیو آر اسکینر"),
                    subtitle = AbmsStrings.t(lang, "Scan SKU", "اسکین"),
                    icon = Icons.Default.QrCodeScanner,
                    onClick = onOpenQrScanner
                )
            )
            if (canAccessScreen(AppScreen.SALE)) {
                add(
                    QuickFlowItem(
                        title = AbmsStrings.t(lang, "Sale", "فروخت"),
                        subtitle = AbmsStrings.t(lang, "Invoice & Return", "بل / واپسی"),
                        icon = Icons.Default.PointOfSale,
                        onClick = { onOpenScreen(AppScreen.SALE) }
                    )
                )
            }
            if (canAccessScreen(AppScreen.PURCHASE)) {
                add(
                    QuickFlowItem(
                        title = AbmsStrings.t(lang, "Purchase", "خریداری"),
                        subtitle = AbmsStrings.t(lang, "Auto SKU + QR", "اسٹاک اندراج"),
                        icon = Icons.Default.AddShoppingCart,
                        onClick = { onOpenScreen(AppScreen.PURCHASE) }
                    )
                )
            }
            if (canAccessScreen(AppScreen.INVENTORY)) {
                add(
                    QuickFlowItem(
                        title = AbmsStrings.t(lang, "Inventory", "اسٹاک"),
                        subtitle = AbmsStrings.t(lang, "Excel & Stock", "فہرست"),
                        icon = Icons.Default.Inventory2,
                        onClick = { onOpenScreen(AppScreen.INVENTORY) }
                    )
                )
            }
            if (canAccessScreen(AppScreen.SHIPMENTS)) {
                add(
                    QuickFlowItem(
                        title = AbmsStrings.t(lang, "Shipments", "شپمنٹس"),
                        subtitle = AbmsStrings.t(lang, "Sea / Air", "سمندری / ہوائی"),
                        icon = Icons.Default.DirectionsBoat,
                        onClick = { onOpenScreen(AppScreen.SHIPMENTS) }
                    )
                )
            }
            if (canAccessScreen(AppScreen.REPORTS)) {
                add(
                    QuickFlowItem(
                        title = AbmsStrings.t(lang, "13 Reports", "13 رپورٹس"),
                        subtitle = AbmsStrings.t(lang, "Analytics", "تفصیل"),
                        icon = Icons.Default.Summarize,
                        onClick = { onOpenScreen(AppScreen.REPORTS) }
                    )
                )
            }
            if (canAccessScreen(AppScreen.DAILY_CLOSING)) {
                add(
                    QuickFlowItem(
                        title = AbmsStrings.t(lang, "Daily Closing", "ڈیلی کلوزنگ"),
                        subtitle = AbmsDateUtils.todayIso(),
                        icon = Icons.Default.Assessment,
                        onClick = { onOpenScreen(AppScreen.DAILY_CLOSING) }
                    )
                )
            }
            if (canAccessScreen(AppScreen.DIRECTORY)) {
                add(
                    QuickFlowItem(
                        title = AbmsStrings.t(lang, "Directory", "ڈائریکٹری"),
                        subtitle = AbmsStrings.t(lang, "Customer / Vendor", "کسٹمر / سپلائر"),
                        icon = Icons.Default.Contacts,
                        onClick = { onOpenScreen(AppScreen.DIRECTORY) }
                    )
                )
            }
            if (canAccessScreen(AppScreen.CHAT)) {
                add(
                    QuickFlowItem(
                        title = AbmsStrings.t(lang, "Chat", "چیٹ"),
                        subtitle = AbmsStrings.t(lang, "Team & Docs", "گروپ چیٹ"),
                        icon = Icons.Default.Chat,
                        onClick = { onOpenScreen(AppScreen.CHAT) }
                    )
                )
            }
            if (canAccessScreen(AppScreen.SETTINGS)) {
                add(
                    QuickFlowItem(
                        title = AbmsStrings.t(lang, "Settings", "سیٹنگز"),
                        subtitle = AbmsStrings.t(lang, "Role Assign", "رولز"),
                        icon = Icons.Default.Settings,
                        onClick = { onOpenScreen(AppScreen.SETTINGS) }
                    )
                )
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AbmsNavy),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // User Card (#13233F)
        item {
            AbmsCard(borderColor = AbmsGold.copy(alpha = 0.55f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${AbmsStrings.t(lang, "Welcome", "خوش آمدید")} ${employee.name}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = AbmsGold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (isOwner) "Owner / Super User • ${employee.code}" else "${employee.role} • ${employee.code}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                    Button(
                        onClick = onLogoutEmployee,
                        colors = abmsGoldButtonColors(),
                        modifier = Modifier.height(42.dp).testTag("dashboard_logout_button")
                    ) {
                        Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(AbmsStrings.t(lang, "Switch User", "تبدیل صارف"), fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = {
                        try {
                            workbookSaveLauncher.launch("ABMS_Full_Workbook.xlsx")
                        } catch (_: Exception) {
                            onShareFullWorkbookFallback()
                        }
                    },
                    colors = abmsGoldButtonColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("download_full_excel_workbook_button")
                ) {
                    Icon(Icons.Default.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Download Full Excel Workbook", fontWeight = FontWeight.Bold)
                }
            }
        }

        // KPI Cards Grid (2x2): Payment Due in RED Card (never write the word "Red"), Pending, Not Dispatched, Low Stock
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Payment Due - Always in red card without writing "Red"
                    DashboardKpiCard(
                        label = AbmsStrings.t(lang, "Payment Due", "واجب الادا رقم"),
                        value = "PKR ${AbmsDateUtils.formatMoney(paymentDueTotal)}",
                        icon = Icons.Default.Payments,
                        containerColor = AbmsAlertRedDarkBg,
                        borderColor = AbmsAlertRed,
                        labelColor = Color(0xFFFECACA),
                        valueColor = Color.White,
                        iconTint = Color(0xFFFCA5A5),
                        modifier = Modifier.weight(1f).testTag("dashboard_payment_due_card"),
                        onClick = { if (canAccessScreen(AppScreen.REPORTS)) onOpenScreen(AppScreen.REPORTS) }
                    )

                    // Pending Invoices Card
                    DashboardKpiCard(
                        label = AbmsStrings.t(lang, "Pending", "زیر التواء"),
                        value = "$pendingCount",
                        icon = Icons.Default.HourglassTop,
                        containerColor = AbmsNavySurface,
                        borderColor = AbmsDarkBorder,
                        labelColor = AbmsGold,
                        valueColor = Color.White,
                        iconTint = AbmsGold,
                        modifier = Modifier.weight(1f).testTag("dashboard_pending_card"),
                        onClick = { if (canAccessScreen(AppScreen.SALE)) onOpenScreen(AppScreen.SALE) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Not Dispatched Card
                    DashboardKpiCard(
                        label = AbmsStrings.t(lang, "Not Dispatched", "غیر ڈسپیچ"),
                        value = "$notDispatchedCount",
                        icon = Icons.Default.LocalShipping,
                        containerColor = AbmsNavySurface,
                        borderColor = AbmsDarkBorder,
                        labelColor = AbmsGold,
                        valueColor = Color.White,
                        iconTint = AbmsGold,
                        modifier = Modifier.weight(1f).testTag("dashboard_not_dispatched_card"),
                        onClick = { if (canAccessScreen(AppScreen.REPORTS)) onOpenScreen(AppScreen.REPORTS) }
                    )

                    // Low Stock Alert Card
                    val hasLowStock = lowStockItems.isNotEmpty()
                    DashboardKpiCard(
                        label = "${AbmsStrings.t(lang, "Low Stock", "کم اسٹاک")} (<${profile.lowStockLimit.toInt()})",
                        value = "${lowStockItems.size}",
                        icon = Icons.Default.Warning,
                        containerColor = AbmsNavySurface,
                        borderColor = if (hasLowStock) AbmsAlertRed else AbmsDarkBorder,
                        labelColor = if (hasLowStock) Color(0xFFFCA5A5) else AbmsGold,
                        valueColor = if (hasLowStock) AbmsAlertRed else Color.White,
                        iconTint = if (hasLowStock) AbmsAlertRed else AbmsGold,
                        modifier = Modifier.weight(1f).testTag("dashboard_low_stock_card"),
                        onClick = { if (canAccessScreen(AppScreen.INVENTORY)) onOpenScreen(AppScreen.INVENTORY) }
                    )
                }
            }
        }

        // QR Scanner Dedicated Card (#13233F)
        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = AbmsNavySurface),
                border = BorderStroke(1.dp, AbmsGold.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenQrScanner)
                    .testTag("dashboard_qr_scanner_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = "QR Scanner",
                        tint = AbmsGold,
                        modifier = Modifier.size(30.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = AbmsStrings.t(lang, "QR Scanner", "کیو آر اسکینر"),
                            style = MaterialTheme.typography.titleSmall,
                            color = AbmsGold,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = AbmsStrings.t(lang, "Scan SKU sticker to open item immediately", "آئٹم فوری کھولنے کے لیے اسکین کریں"),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                    Button(
                        onClick = onOpenQrScanner,
                        colors = abmsGoldButtonColors(),
                        modifier = Modifier.height(42.dp)
                    ) {
                        Text(AbmsStrings.t(lang, "Scan", "اسکین"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Quick Flows Gold Heading + 2-Column Card Grid
        item {
            AbmsSectionHeading(
                text = AbmsStrings.t(lang, "QUICK FLOWS", "فوری عمل"),
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        items(quickFlows.chunked(2)) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { flow ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = AbmsNavySurface),
                        border = BorderStroke(1.dp, AbmsDarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 76.dp)
                            .clickable(onClick = flow.onClick)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = flow.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AbmsGold,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = flow.icon,
                                    contentDescription = flow.title,
                                    tint = AbmsGold,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = flow.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFCBD5E1),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        // Important Kaam Inside #13233F Card
        item {
            AbmsCard(modifier = Modifier.testTag("dashboard_important_kaam_card")) {
                AbmsSectionHeading(
                    text = AbmsStrings.t(lang, "IMPORTANT KAAM", "اہم کام")
                )
                if (canEdit) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                            colors = abmsGoldButtonColors(),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add Task", tint = AbmsBlackText)
                        }
                    }
                }
                if (tasks.isEmpty()) {
                    Text(
                        text = AbmsStrings.t(lang, "No pending tasks.", "کوئی اہم کام درج نہیں۔"),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1)
                    )
                } else {
                    tasks.forEach { task ->
                        Card(
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = AbmsNavy),
                            border = BorderStroke(1.dp, AbmsDarkBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = canEdit) { onToggleTask(task) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = task.done,
                                    onCheckedChange = { if (canEdit) onToggleTask(task) },
                                    enabled = canEdit
                                )
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (task.done) Color(0xFF94A3B8) else Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (task.done) AbmsStrings.t(lang, "Done", "مکمل") else AbmsStrings.t(lang, "Open", "باقی"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (task.done) AbmsSuccessGreen else AbmsGold,
                                    fontWeight = FontWeight.Bold
                                )
                                if (canDelete) {
                                    IconButton(
                                        onClick = { onDeleteTask(task.id) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Task", tint = AbmsAlertRed, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun DashboardKpiCard(
    label: String,
    value: String,
    icon: ImageVector,
    containerColor: Color,
    borderColor: Color,
    labelColor: Color,
    valueColor: Color,
    iconTint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.5.dp, borderColor),
        modifier = modifier
            .defaultMinSize(minHeight = 92.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = labelColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = valueColor,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
