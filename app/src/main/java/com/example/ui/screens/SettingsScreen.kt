package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.model.*
import com.example.ui.components.AbmsLogoImage
import com.example.ui.components.OwnerOverrideDialog
import com.example.ui.components.SingleLineListRow
import com.example.ui.theme.AbmsAlertRed
import com.example.ui.theme.AbmsGold
import com.example.ui.theme.AbmsNavy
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
    onAddMasterData: suspend (MasterDataType, String, String?) -> ActionOutcome,
    onDeleteMasterData: suspend (String) -> ActionOutcome,
    onBackupNow: suspend () -> ActionOutcome,
    onRestoreBackup: suspend (BackupSnapshotEntity) -> ActionOutcome
) {
    val scope = rememberCoroutineScope()
    val isOwner = currentEmployee.role == EmployeeRole.OWNER.code

    var activeTab by remember { mutableStateOf("B") } // A, B, C, D, E, F
    var statusMsg by remember { mutableStateOf<String?>(null) }

    // Company Profile State
    var compName by remember(profile.companyName) { mutableStateOf(profile.companyName) }
    var compAddress by remember(profile.address) { mutableStateOf(profile.address) }
    var compPhones by remember(profile.phones) { mutableStateOf(profile.phones) }
    var compEmail by remember(profile.email) { mutableStateOf(profile.email) }
    var lowStockText by remember(profile.lowStockLimit) { mutableStateOf(profile.lowStockLimit.toInt().toString()) }
    var rmbRateText by remember(profile.defaultRmbRate) { mutableStateOf(profile.defaultRmbRate.toString()) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            onUpdateProfile(profile.copy(logoUri = uri.toString()))
            statusMsg = "Company Logo Updated"
        }
    }

    // Master Data State
    var selectedMasterType by remember { mutableStateOf(MasterDataType.CATEGORY) }
    var newMasterName by remember { mutableStateOf("") }
    var pendingMasterOverride by remember { mutableStateOf<ActionOutcome.DuplicateNeedsOverride?>(null) }

    // Role Assign Dialog State
    var editingEmployee by remember { mutableStateOf<EmployeeEntity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Sub-section selector A..F
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "A" to AbmsStrings.t(lang, "A) App Info", "A) ایپ معلومات"),
                "B" to AbmsStrings.t(lang, "B) Company", "B) کمپنی"),
                "C" to AbmsStrings.t(lang, "C) Role Assign", "C) رول اسائن"),
                "D" to AbmsStrings.t(lang, "D) Master Data", "D) ماسٹر ڈیٹا"),
                "E" to AbmsStrings.t(lang, "E) Backup", "E) بیک اپ"),
                "F" to AbmsStrings.t(lang, "F) Audit Log", "F) آڈٹ لاگ")
            ).forEach { (key, label) ->
                FilterChip(
                    selected = activeTab == key,
                    onClick = { activeTab = key },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        if (!statusMsg.isNullOrBlank()) {
            Text(
                text = statusMsg!!,
                color = AbmsSuccessGreen,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        LazyColumn(modifier = Modifier.weight(1f)) {
            when (activeTab) {
                "A" -> {
                    // A) App Info Locked
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AbmsLogoImage(size = 64.dp)
                            Column {
                                Text("ABMS (App Name Locked)", fontWeight = FontWeight.Bold, color = AbmsGold)
                                Text("App Logo Locked • Navy #0A1428 + Gold #D4AF37", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        SingleLineListRow("App Name", "ABMS (Locked)")
                        SingleLineListRow("Version", "1.0.0 (24 Points Locked)")
                        SingleLineListRow("Backup Schedule", "Daily 3:00 AM PKT (30 Days)")
                    }
                }
                "B" -> {
                    // B) Company Profile Editable + Theme + Font Size + Urdu/English
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(value = compName, onValueChange = { compName = it }, label = { Text("Company Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = compAddress, onValueChange = { compAddress = it }, label = { Text("Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = compPhones, onValueChange = { compPhones = it }, label = { Text("Phone Numbers") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = compEmail, onValueChange = { compEmail = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = lowStockText, onValueChange = { lowStockText = it },
                                    label = { Text("Low Stock Alert <") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true, modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = rmbRateText, onValueChange = { rmbRateText = it },
                                    label = { Text("Default RMB->PKR") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true, modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(AbmsStrings.t(lang, "Company Logo Upload", "کمپنی لوگو"))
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
                                        statusMsg = "Profile saved"
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text(AbmsStrings.t(lang, "Save Profile", "محفوظ کریں"))
                                }
                            }
                        }
                        HorizontalDivider()
                        SingleLineListRow(
                            leadingLabel = AbmsStrings.t(lang, "Theme Mode (One Click)", "تھیم (لائٹ / ڈارک)"),
                            valueText = if (profile.darkMode) "Dark" else "Light",
                            onClick = { onUpdateProfile(profile.copy(darkMode = !profile.darkMode)) },
                            trailingIcon = { Switch(checked = profile.darkMode, onCheckedChange = { onUpdateProfile(profile.copy(darkMode = it)) }) }
                        )
                        SingleLineListRow(
                            leadingLabel = AbmsStrings.t(lang, "Language Switch", "زبان"),
                            valueText = if (profile.language == AppLanguage.UR.code) "اردو" else "English",
                            onClick = {
                                val next = if (profile.language == AppLanguage.EN.code) AppLanguage.UR.code else AppLanguage.EN.code
                                onUpdateProfile(profile.copy(language = next))
                            }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(AbmsStrings.t(lang, "Font Size:", "فونٹ سائز:"), modifier = Modifier.weight(1f))
                            AppFontSize.entries.forEach { fs ->
                                FilterChip(
                                    selected = profile.fontSize == fs.code,
                                    onClick = { onUpdateProfile(profile.copy(fontSize = fs.code)) },
                                    label = { Text(fs.code) }
                                )
                            }
                        }
                    }
                }
                "C" -> {
                    // C) Role Assign Paid Version Only (Owner decides Edit, Delete, Screens, Reports)
                    item {
                        if (!isOwner) {
                            Text(
                                AbmsStrings.t(lang, "Only Owner can manage Role Assign.", "صرف اونر رول اسائن کر سکتا ہے۔"),
                                color = AbmsAlertRed, modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Role Assign (Paid Version)", fontWeight = FontWeight.Bold, color = AbmsGold)
                                Button(onClick = {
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
                                }) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Employee")
                                }
                            }
                        }
                    }
                    if (isOwner) {
                        items(employees, key = { it.id }) { emp ->
                            SingleLineListRow(
                                leadingLabel = "${emp.name} (${emp.code}) • ${emp.role}",
                                valueText = "Edit:${if (emp.canEdit) "Y" else "N"} Del:${if (emp.canDelete) "Y" else "N"}",
                                onClick = { editingEmployee = emp }
                            )
                        }
                    }
                }
                "D" -> {
                    // D) Master Data + Add New
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MasterDataType.entries.forEach { t ->
                                    FilterChip(
                                        selected = selectedMasterType == t,
                                        onClick = { selectedMasterType = t },
                                        label = { Text(if (lang == AppLanguage.UR) t.labelUr else t.labelEn) }
                                    )
                                }
                            }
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
                                                    statusMsg = res.message
                                                }
                                                is ActionOutcome.DuplicateNeedsOverride -> pendingMasterOverride = res
                                                is ActionOutcome.Error -> statusMsg = res.message
                                                else -> Unit
                                            }
                                        }
                                    },
                                    modifier = Modifier.height(48.dp).testTag("master_data_add_button")
                                ) { Text("Add") }
                            }
                        }
                        HorizontalDivider()
                    }
                    val typeItems = masterData.filter { it.masterType == selectedMasterType.code }
                    items(typeItems, key = { it.id }) { m ->
                        SingleLineListRow(
                            leadingLabel = m.name,
                            valueText = m.masterType,
                            trailingIcon = {
                                IconButton(onClick = {
                                    scope.launch {
                                        val res = onDeleteMasterData(m.id)
                                        if (res is ActionOutcome.Error) statusMsg = res.message
                                    }
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = AbmsAlertRed)
                                }
                            }
                        )
                    }
                }
                "E" -> {
                    // E) Backup (3:00 AM PKT, Last Backup Time, 30 Days Restore)
                    item {
                        SingleLineListRow("Last Backup Time", AbmsDateUtils.formatDateTime(profile.lastBackupAtMillis))
                        SingleLineListRow("Auto Schedule", "Daily 3:00 AM PKT (30 Days)")
                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        val res = onBackupNow()
                                        if (res is ActionOutcome.Success) statusMsg = res.message
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AbmsNavy, contentColor = AbmsGold)
                            ) {
                                Icon(Icons.Default.Backup, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(AbmsStrings.t(lang, "Backup Now to Cloud & Local", "ابھی بیک اپ لیں"))
                            }
                        }
                        HorizontalDivider()
                    }
                    items(backups, key = { it.id }) { bkp ->
                        SingleLineListRow(
                            leadingLabel = "${bkp.backupDateKey} • ${bkp.itemCount} SKUs / ${bkp.txCount} Txs",
                            valueText = AbmsStrings.t(lang, "Restore", "بحال"),
                            accentColor = AbmsGold,
                            onClick = {
                                scope.launch {
                                    val res = onRestoreBackup(bkp)
                                    statusMsg = when (res) {
                                        is ActionOutcome.Success -> res.message
                                        is ActionOutcome.Error -> res.message
                                        else -> null
                                    }
                                }
                            }
                        )
                    }
                }
                "F" -> {
                    // F) History / Audit Log - Only Owner
                    if (!isOwner) {
                        item {
                            Text(
                                AbmsStrings.t(lang, "History / Audit Log is visible to Owner only.", "آڈٹ لاگ صرف اونر دیکھ سکتا ہے۔"),
                                color = AbmsAlertRed, modifier = Modifier.padding(16.dp)
                            )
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
            onSave = { updated ->
                scope.launch {
                    val res = onSaveEmployee(updated)
                    if (res is ActionOutcome.Success) {
                        editingEmployee = null
                        statusMsg = res.message
                    } else if (res is ActionOutcome.Error) {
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
    onSave: (EmployeeEntity) -> Unit
) {
    var code by remember { mutableStateOf(employee.code) }
    var name by remember { mutableStateOf(employee.name) }
    var pin by remember { mutableStateOf(employee.pinHash) }
    var role by remember { mutableStateOf(employee.role) }
    var canEdit by remember { mutableStateOf(employee.canEdit) }
    var canDelete by remember { mutableStateOf(employee.canDelete) }
    var canChat by remember { mutableStateOf(employee.canChat) }
    var fpEnabled by remember { mutableStateOf(employee.fingerprintEnabled) }
    var selectedScreens by remember { mutableStateOf(employee.allowedScreensCsv.split(",").filter { it.isNotBlank() }.toSet()) }
    var selectedReports by remember { mutableStateOf(employee.allowedReportsCsv.split(",").filter { it.isNotBlank() }.toSet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Role Assign: ${employee.code.ifBlank { "New" }}", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Employee Code") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Employee Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = pin, onValueChange = { pin = it }, label = { Text("PIN") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = role == EmployeeRole.OWNER.code, onClick = { role = EmployeeRole.OWNER.code }, label = { Text("OWNER") })
                        FilterChip(selected = role == EmployeeRole.STAFF.code, onClick = { role = EmployeeRole.STAFF.code }, label = { Text("STAFF") })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = canEdit, onCheckedChange = { canEdit = it }); Text("Edit")
                        Checkbox(checked = canDelete, onCheckedChange = { canDelete = it }); Text("Delete")
                        Checkbox(checked = canChat, onCheckedChange = { canChat = it }); Text("Chat")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = fpEnabled, onCheckedChange = { fpEnabled = it }); Text("Fingerprint Login")
                    }
                    Text("Allowed Screens:", fontWeight = FontWeight.Bold, color = AbmsGold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        AppScreen.entries.forEach { scr ->
                            val has = scr.code in selectedScreens
                            FilterChip(
                                selected = has,
                                onClick = { selectedScreens = if (has) selectedScreens - scr.code else selectedScreens + scr.code },
                                label = { Text(scr.titleEn, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Text("Allowed Reports (13):", fontWeight = FontWeight.Bold, color = AbmsGold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ReportType.entries.forEach { r ->
                            val has = r.code in selectedReports
                            FilterChip(
                                selected = has,
                                onClick = { selectedReports = if (has) selectedReports - r.code else selectedReports + r.code },
                                label = { Text(r.titleEn, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    employee.copy(
                        code = code.trim(),
                        name = name.trim(),
                        pinHash = pin.trim(),
                        role = role,
                        canEdit = canEdit,
                        canDelete = canDelete,
                        canChat = canChat,
                        fingerprintEnabled = fpEnabled,
                        allowedScreensCsv = selectedScreens.joinToString(","),
                        allowedReportsCsv = selectedReports.joinToString(",")
                    )
                )
            }) { Text("Save Role") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Back") } }
    )
}
