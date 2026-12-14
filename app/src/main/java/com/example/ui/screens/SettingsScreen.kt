package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.model.*
import com.example.ui.components.AbmsCard
import com.example.ui.components.AbmsLogoImage
import com.example.ui.components.AbmsSectionHeading
import com.example.ui.components.OwnerOverrideDialog
import com.example.ui.components.SingleLineListRow
import com.example.ui.components.abmsFilterChipColors
import com.example.ui.components.abmsGoldButtonColors
import com.example.ui.theme.AbmsAlertRed
import com.example.ui.theme.AbmsBlackText
import com.example.ui.theme.AbmsDarkBorder
import com.example.ui.theme.AbmsGold
import com.example.ui.theme.AbmsNavy
import com.example.ui.theme.AbmsNavySurface
import com.example.ui.theme.AbmsSuccessGreen
import com.example.ui.viewmodel.ActionOutcome
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    lang: AppLanguage,
    profile: WorkspaceProfileEntity,
    currentEmployee: EmployeeEntity,
    employees: List<EmployeeEntity>,
    masterData: List<MasterDataEntity>,
    backups: List<BackupSnapshotEntity>,
    auditLogs: List<AuditLogEntity>,
    onUpdateProfile: (WorkspaceProfileEntity) -> Unit,
    onSaveEmployee: suspend (EmployeeEntity) -> ActionOutcome,
    onDeleteEmployee: suspend (String) -> ActionOutcome = { ActionOutcome.Error("Not allowed") },
    onAddMasterData: suspend (MasterDataType, String, String?) -> ActionOutcome,
    onDeleteMasterData: suspend (String) -> ActionOutcome,
    onBackupNow: suspend () -> ActionOutcome,
    onRestoreBackup: suspend (BackupSnapshotEntity) -> ActionOutcome
) {
    val scope = rememberCoroutineScope()
    val isOwner = currentEmployee.role == EmployeeRole.OWNER.code || currentEmployee.id == AbmsAuthSecurity.OWNER_ID
    val canEdit = isOwner || currentEmployee.canEdit
    val canDelete = isOwner || currentEmployee.canDelete

    var activeTab by remember { mutableStateOf("C") } // Role Assign, Company, Master Data, Backup, Audit, App Info
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    // Company Profile State
    var compName by remember(profile.companyName) { mutableStateOf(profile.companyName) }
    var compAddress by remember(profile.address) { mutableStateOf(profile.address) }
    var compPhones by remember(profile.phones) { mutableStateOf(profile.phones) }
    var compEmail by remember(profile.email) { mutableStateOf(profile.email) }
    var lowStockText by remember(profile.lowStockLimit) { mutableStateOf(profile.lowStockLimit.toInt().toString()) }
    var rmbRateText by remember(profile.defaultRmbRate) { mutableStateOf(profile.defaultRmbRate.toString()) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && canEdit) {
            onUpdateProfile(profile.copy(logoUri = uri.toString()))
            isError = false
            statusMsg = "Company Logo Updated"
        }
    }

    var selectedMasterType by remember { mutableStateOf(MasterDataType.CATEGORY) }
    var newMasterName by remember { mutableStateOf("") }
    var pendingMasterOverride by remember { mutableStateOf<ActionOutcome.DuplicateNeedsOverride?>(null) }
    var editingEmployee by remember { mutableStateOf<EmployeeEntity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AbmsNavy)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Tab Selector Card (#13233F)
        AbmsCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AbmsSectionHeading(AbmsStrings.t(lang, "SETTINGS", "سیٹنگز"))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = AbmsGold
                ) {
                    Text(
                        text = "PAID VERSION",
                        style = MaterialTheme.typography.labelSmall,
                        color = AbmsBlackText,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "C" to AbmsStrings.t(lang, "Role Assign", "رول اسائن"),
                    "B" to AbmsStrings.t(lang, "Company", "کمپنی"),
                    "D" to AbmsStrings.t(lang, "Master Data", "ماسٹر ڈیٹا"),
                    "E" to AbmsStrings.t(lang, "Backup", "بیک اپ"),
                    "F" to AbmsStrings.t(lang, "Audit Log", "آڈٹ لاگ"),
                    "A" to AbmsStrings.t(lang, "App Info", "ایپ معلومات")
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = activeTab == key,
                        onClick = { activeTab = key },
                        colors = abmsFilterChipColors(),
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        if (!statusMsg.isNullOrBlank()) {
            Text(
                text = statusMsg!!,
                color = if (isError) AbmsAlertRed else AbmsSuccessGreen,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activeTab) {
                "A" -> {
                    item {
                        AbmsCard {
                            AbmsSectionHeading(AbmsStrings.t(lang, "APP INFORMATION", "ایپ معلومات"))
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AbmsLogoImage(size = 64.dp)
                                Column {
                                    Text("ABMS — Paid Version", fontWeight = FontWeight.Bold, color = AbmsGold)
                                    Text("Locked Design: Dark Navy #0A1628 • Card #13233F • Gold #D4AF37", style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
                                }
                            }
                            SingleLineListRow("App Name", "ABMS (Locked)", rowBackground = AbmsNavy)
                            SingleLineListRow("Version", "Paid Version (Full Suite)", rowBackground = AbmsNavy)
                            SingleLineListRow("Backup Schedule", "Daily 3:00 AM PKT (30 Days)", rowBackground = AbmsNavy)
                        }
                    }
                }
                "B" -> {
                    item {
                        AbmsCard {
                            AbmsSectionHeading(AbmsStrings.t(lang, "COMPANY & PREFERENCES", "کمپنی پروفائل"))
                            OutlinedTextField(value = compName, onValueChange = { compName = it }, enabled = canEdit, label = { Text("Company Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = compAddress, onValueChange = { compAddress = it }, enabled = canEdit, label = { Text("Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = compPhones, onValueChange = { compPhones = it }, enabled = canEdit, label = { Text("Phone Numbers") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = compEmail, onValueChange = { compEmail = it }, enabled = canEdit, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = lowStockText, onValueChange = { lowStockText = it }, enabled = canEdit,
                                    label = { Text("Low Stock Alert <") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true, modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = rmbRateText, onValueChange = { rmbRateText = it }, enabled = canEdit,
                                    label = { Text("Default RMB->PKR") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true, modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    enabled = canEdit,
                                    border = BorderStroke(1.dp, AbmsDarkBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AbmsGold),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(AbmsStrings.t(lang, "Logo Upload", "کمپنی لوگو"))
                                }
                                Button(
                                    onClick = {
                                        onUpdateProfile(
                                            profile.copy(
                                                companyName = compName.ifBlank { "ABMS" },
                                                address = compAddress,
                                                phones = compPhones,
                                                email = compEmail,
                                                lowStockLimit = lowStockText.toDoubleOrNull() ?: 100.0,
                                                defaultRmbRate = rmbRateText.toDoubleOrNull() ?: 39.5
                                            )
                                        )
                                        isError = false
                                        statusMsg = "Profile saved"
                                    },
                                    enabled = canEdit,
                                    colors = abmsGoldButtonColors(),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text(AbmsStrings.t(lang, "Save Profile", "محفوظ کریں"), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    item {
                        AbmsCard {
                            AbmsSectionHeading(AbmsStrings.t(lang, "DISPLAY & LANGUAGE", "زبان اور فونٹ"))
                            SingleLineListRow("Locked Design", "Dark Navy #0A1628 + Gold #D4AF37", rowBackground = AbmsNavy)
                            SingleLineListRow(
                                leadingLabel = AbmsStrings.t(lang, "Language Switch", "زبان"),
                                valueText = if (profile.language == AppLanguage.UR.code) "اردو" else "English",
                                rowBackground = AbmsNavy,
                                onClick = {
                                    val next = if (profile.language == AppLanguage.EN.code) AppLanguage.UR.code else AppLanguage.EN.code
                                    onUpdateProfile(profile.copy(language = next))
                                }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(AbmsStrings.t(lang, "Font Size:", "فونٹ سائز:"), color = Color.White, modifier = Modifier.weight(1f))
                                AppFontSize.entries.forEach { fs ->
                                    FilterChip(
                                        selected = profile.fontSize == fs.code,
                                        onClick = { onUpdateProfile(profile.copy(fontSize = fs.code)) },
                                        colors = abmsFilterChipColors(),
                                        label = { Text(fs.code) }
                                    )
                                }
                            }
                        }
                    }
                }
                "C" -> {
                    // Role Assign (Paid Version) — Sirf Owner / Super User decide karega Edit / Delete / Reports
                    item {
                        AbmsCard {
                            if (!isOwner) {
                                AbmsSectionHeading(AbmsStrings.t(lang, "ROLE ASSIGN (PAID VERSION)", "رول اسائن (پیڈ ورژن)"))
                                Text(
                                    AbmsStrings.t(
                                        lang,
                                        "Only Owner / Super User can decide Edit, Delete, Screens, and Reports permissions.",
                                        "صرف اونر / سپر یوزر ہی Edit، Delete اور Reports کے اختیارات طے کر سکتا ہے۔"
                                    ),
                                    color = AbmsAlertRed
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        AbmsSectionHeading("ROLE ASSIGN (PAID VERSION)")
                                        Text(
                                            text = AbmsStrings.t(
                                                lang,
                                                "Owner / Super User controls Edit, Delete & 13 Reports per user.",
                                                "صرف اونر Edit، Delete اور 13 رپورٹس کے اختیارات دیتا ہے۔"
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFCBD5E1)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Button(
                                        onClick = {
                                            editingEmployee = EmployeeEntity(
                                                id = "",
                                                code = "EMP-${(102..999).random()}",
                                                name = "",
                                                pinHash = "1234",
                                                role = EmployeeRole.STAFF.code,
                                                canEdit = true,
                                                canDelete = false,
                                                canChat = true,
                                                fingerprintEnabled = false,
                                                allowedScreensCsv = "${AppScreen.DASHBOARD.code},${AppScreen.SALE.code},${AppScreen.INVENTORY.code}",
                                                allowedReportsCsv = ReportType.SALE.code
                                            )
                                        },
                                        colors = abmsGoldButtonColors()
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Add Staff", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                    if (isOwner) {
                        items(employees, key = { it.id }) { emp ->
                            val isLockedOwner = emp.id == AbmsAuthSecurity.OWNER_ID
                            val repCount = if (isLockedOwner) 13 else emp.allowedReportsCsv.split(",").count { it.isNotBlank() }
                            SingleLineListRow(
                                leadingLabel = if (isLockedOwner) {
                                    "${emp.name} (Owner / Super User)"
                                } else {
                                    "${emp.name} (${emp.code}) • Reports:$repCount/13"
                                },
                                valueText = "Edit:${if (isLockedOwner || emp.canEdit) "Y" else "N"} Del:${if (isLockedOwner || emp.canDelete) "Y" else "N"}",
                                onClick = { editingEmployee = emp }
                            )
                        }
                    }
                }
                "D" -> {
                    item {
                        AbmsCard {
                            AbmsSectionHeading(AbmsStrings.t(lang, "MASTER DATA", "ماسٹر ڈیٹا"))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MasterDataType.entries.forEach { t ->
                                    FilterChip(
                                        selected = selectedMasterType == t,
                                        onClick = { selectedMasterType = t },
                                        colors = abmsFilterChipColors(),
                                        label = { Text(if (lang == AppLanguage.UR) t.labelUr else t.labelEn) }
                                    )
                                }
                            }
                            if (canEdit) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = newMasterName,
                                        onValueChange = { newMasterName = it },
                                        label = { Text("Add New ${selectedMasterType.labelEn}") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("master_data_input")
                                    )
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                when (val res = onAddMasterData(selectedMasterType, newMasterName, null)) {
                                                    is ActionOutcome.Success -> {
                                                        newMasterName = ""
                                                        isError = false
                                                        statusMsg = res.message
                                                    }
                                                    is ActionOutcome.DuplicateNeedsOverride -> pendingMasterOverride = res
                                                    is ActionOutcome.Error -> {
                                                        isError = true
                                                        statusMsg = res.message
                                                    }
                                                    else -> Unit
                                                }
                                            }
                                        },
                                        colors = abmsGoldButtonColors(),
                                        modifier = Modifier.height(48.dp).testTag("master_data_add_button")
                                    ) { Text("Add", fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }
                    val typeItems = masterData.filter { it.masterType == selectedMasterType.code }
                    items(typeItems, key = { it.id }) { m ->
                        SingleLineListRow(
                            leadingLabel = m.name,
                            valueText = m.masterType,
                            trailingIcon = if (canDelete) {
                                {
                                    IconButton(onClick = {
                                        scope.launch {
                                            val res = onDeleteMasterData(m.id)
                                            if (res is ActionOutcome.Error) {
                                                isError = true
                                                statusMsg = res.message
                                            }
                                        }
                                    }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = AbmsAlertRed)
                                    }
                                }
                            } else null
                        )
                    }
                }
                "E" -> {
                    item {
                        AbmsCard {
                            AbmsSectionHeading(AbmsStrings.t(lang, "CLOUD & LOCAL BACKUP", "بیک اپ"))
                            SingleLineListRow("Last Backup Time", AbmsDateUtils.formatDateTime(profile.lastBackupAtMillis), rowBackground = AbmsNavy)
                            SingleLineListRow("Auto Schedule", "Daily 3:00 AM PKT (30 Days)", rowBackground = AbmsNavy)
                            Button(
                                onClick = {
                                    scope.launch {
                                        val res = onBackupNow()
                                        if (res is ActionOutcome.Success) {
                                            isError = false
                                            statusMsg = res.message
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                colors = abmsGoldButtonColors()
                            ) {
                                Icon(Icons.Default.Backup, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(AbmsStrings.t(lang, "Backup Now to Cloud & Local", "ابھی بیک اپ لیں"), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    items(backups, key = { it.id }) { bkp ->
                        SingleLineListRow(
                            leadingLabel = "${bkp.backupDateKey} • ${bkp.itemCount} SKUs / ${bkp.txCount} Txs",
                            valueText = if (isOwner) AbmsStrings.t(lang, "Restore", "بحال") else "Saved",
                            accentColor = AbmsGold,
                            onClick = if (isOwner) {
                                {
                                    scope.launch {
                                        val res = onRestoreBackup(bkp)
                                        statusMsg = when (res) {
                                            is ActionOutcome.Success -> { isError = false; res.message }
                                            is ActionOutcome.Error -> { isError = true; res.message }
                                            else -> null
                                        }
                                    }
                                }
                            } else null
                        )
                    }
                }
                "F" -> {
                    if (!isOwner) {
                        item {
                            AbmsCard {
                                Text(
                                    AbmsStrings.t(lang, "History / Audit Log is visible to Owner only.", "آڈٹ لاگ صرف اونر دیکھ سکتا ہے۔"),
                                    color = AbmsAlertRed
                                )
                            }
                        }
                    } else {
                        items(auditLogs, key = { it.id }) { log ->
                            val reasonTxt = if (log.overrideReason.isNotBlank()) " [Override: ${log.overrideReason}]" else ""
                            SingleLineListRow(
                                leadingLabel = "${log.actorCode} • ${log.actionType}: ${log.summary}$reasonTxt",
                                valueText = AbmsDateUtils.formatDateTime(log.createdAtMillis)
                            )
                        }
                    }
                }
            }
        }
    }

    pendingMasterOverride?.let { dup ->
        OwnerOverrideDialog(
            title = dup.title,
            message = dup.message,
            isOwner = dup.isOwner,
            lang = lang,
            onDismiss = { pendingMasterOverride = null },
            onOwnerOverride = { reason ->
                pendingMasterOverride = null
                scope.launch {
                    val res = onAddMasterData(selectedMasterType, newMasterName, reason)
                    if (res is ActionOutcome.Success) {
                        newMasterName = ""
                        isError = false
                        statusMsg = res.message
                    }
                }
            }
        )
    }

    editingEmployee?.let { emp ->
        RoleAssignDialog(
            employee = emp,
            onDismiss = { editingEmployee = null },
            onDelete = if (emp.id.isNotBlank() && emp.id != AbmsAuthSecurity.OWNER_ID) {
                {
                    scope.launch {
                        val res = onDeleteEmployee(emp.id)
                        editingEmployee = null
                        if (res is ActionOutcome.Success) {
                            isError = false
                            statusMsg = res.message
                        } else if (res is ActionOutcome.Error) {
                            isError = true
                            statusMsg = res.message
                        }
                    }
                }
            } else null,
            onSave = { updated ->
                scope.launch {
                    val res = onSaveEmployee(updated)
                    if (res is ActionOutcome.Success) {
                        editingEmployee = null
                        isError = false
                        statusMsg = res.message
                    } else if (res is ActionOutcome.Error) {
                        isError = true
                        statusMsg = res.message
                    }
                }
            }
        )
    }
}

@Composable
private fun RoleAssignDialog(
    employee: EmployeeEntity,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (EmployeeEntity) -> Unit
) {
    val isLockedOwner = employee.id == AbmsAuthSecurity.OWNER_ID
    var code by remember { mutableStateOf(employee.code) }
    var name by remember { mutableStateOf(employee.name) }
    var password by remember { mutableStateOf(if (employee.id.isBlank()) "1234" else "") }
    val role = if (isLockedOwner) EmployeeRole.OWNER.code else EmployeeRole.STAFF.code
    var canEdit by remember { mutableStateOf(if (isLockedOwner) true else employee.canEdit) }
    var canDelete by remember { mutableStateOf(if (isLockedOwner) true else employee.canDelete) }
    var canChat by remember { mutableStateOf(if (isLockedOwner) true else employee.canChat) }
    var selectedScreens by remember {
        mutableStateOf(
            if (isLockedOwner) AppScreen.entries.map { it.code }.toSet()
            else employee.allowedScreensCsv.split(",").filter { it.isNotBlank() }.toSet()
        )
    }
    var selectedReports by remember {
        mutableStateOf(
            if (isLockedOwner) ReportType.entries.map { it.code }.toSet()
            else employee.allowedReportsCsv.split(",").filter { it.isNotBlank() }.toSet()
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AbmsNavySurface,
        titleContentColor = AbmsGold,
        textContentColor = Color.White,
        title = {
            Text(
                text = if (isLockedOwner) "Owner / Super User (Locked)" else "Role Assign: ${employee.code.ifBlank { "New Staff" }}",
                fontWeight = FontWeight.Bold,
                color = AbmsGold
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    if (isLockedOwner) {
                        Text(
                            text = "Owner / Super User (${AbmsAuthSecurity.OWNER_EMAIL}) has full access to Edit, Delete, all 13 Reports, and Settings.",
                            color = AbmsGold,
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        OutlinedTextField(
                            value = code,
                            onValueChange = { code = it },
                            label = { Text("Email / Employee Code") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Employee Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text(if (employee.id.isBlank()) "Password / PIN" else "New Password / PIN (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = canEdit, onCheckedChange = { if (!isLockedOwner) canEdit = it }, enabled = !isLockedOwner); Text("Edit")
                        Checkbox(checked = canDelete, onCheckedChange = { if (!isLockedOwner) canDelete = it }, enabled = !isLockedOwner); Text("Delete")
                        Checkbox(checked = canChat, onCheckedChange = { if (!isLockedOwner) canChat = it }, enabled = !isLockedOwner); Text("Chat")
                    }
                    Text("Allowed Screens:", fontWeight = FontWeight.Bold, color = AbmsGold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        AppScreen.entries.forEach { scr ->
                            val has = scr.code in selectedScreens
                            FilterChip(
                                selected = has,
                                colors = abmsFilterChipColors(),
                                onClick = {
                                    if (!isLockedOwner) {
                                        selectedScreens = if (has) selectedScreens - scr.code else selectedScreens + scr.code
                                    }
                                },
                                label = { Text(scr.titleEn, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Allowed Reports (13):", fontWeight = FontWeight.Bold, color = AbmsGold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ReportType.entries.forEach { r ->
                            val has = r.code in selectedReports
                            FilterChip(
                                selected = has,
                                colors = abmsFilterChipColors(),
                                onClick = {
                                    if (!isLockedOwner) {
                                        selectedReports = if (has) selectedReports - r.code else selectedReports + r.code
                                    }
                                },
                                label = { Text(r.titleEn, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        employee.copy(
                            code = code.trim(),
                            name = name.trim(),
                            pinHash = if (isLockedOwner) AbmsAuthSecurity.OWNER_PASSWORD_SHA256 else password.trim(),
                            role = role,
                            canEdit = canEdit,
                            canDelete = canDelete,
                            canChat = canChat,
                            fingerprintEnabled = false,
                            allowedScreensCsv = selectedScreens.joinToString(","),
                            allowedReportsCsv = selectedReports.joinToString(",")
                        )
                    )
                },
                colors = abmsGoldButtonColors()
            ) { Text(if (isLockedOwner) "OK" else "Save Role", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Delete", color = AbmsAlertRed)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Back", color = AbmsGold) }
            }
        }
    )
}
