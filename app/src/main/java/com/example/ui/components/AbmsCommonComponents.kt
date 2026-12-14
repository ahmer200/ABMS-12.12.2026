package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.export.PdfAndCsvExporter
import com.example.data.export.QrCodeUtils
import com.example.data.local.TransactionEntity
import com.example.data.local.WorkspaceProfileEntity
import com.example.model.AbmsDateUtils
import com.example.model.AbmsStrings
import com.example.model.AppLanguage
import com.example.model.SyncStatus
import com.example.ui.theme.AbmsAlertRed
import com.example.ui.theme.AbmsBlackText
import com.example.ui.theme.AbmsDarkBorder
import com.example.ui.theme.AbmsGold
import com.example.ui.theme.AbmsNavy
import com.example.ui.theme.AbmsNavySurface
import com.example.ui.theme.AbmsSuccessGreen
import com.example.ui.theme.AbmsWarningAmber
import java.io.File
import java.util.concurrent.Executors

@Composable
fun AbmsCard(
    modifier: Modifier = Modifier,
    containerColor: Color = AbmsNavySurface,
    borderColor: Color = AbmsDarkBorder,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

@Composable
fun AbmsSectionHeading(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = AbmsGold,
        fontWeight = FontWeight.Bold,
        modifier = modifier
    )
}

@Composable
fun abmsGoldButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = AbmsGold,
    contentColor = AbmsBlackText,
    disabledContainerColor = AbmsGold.copy(alpha = 0.35f),
    disabledContentColor = AbmsBlackText.copy(alpha = 0.6f)
)

@Composable
fun abmsFilterChipColors(): SelectableChipColors = FilterChipDefaults.filterChipColors(
    containerColor = AbmsNavy,
    labelColor = Color(0xFFCBD5E1),
    selectedContainerColor = AbmsGold,
    selectedLabelColor = AbmsBlackText,
    selectedLeadingIconColor = AbmsBlackText
)

/**
 * Exact ABMS combined logo (no separate ABMS text on top).
 */
@Composable
fun AbmsLogoImage(
    size: Dp,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(id = R.drawable.img_abms_logo_1797145975906),
        contentDescription = "ABMS Logo",
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(1.5.dp, AbmsGold, CircleShape),
        contentScale = ContentScale.Crop
    )
}

@Composable
fun AbmsTopBar(
    title: String,
    lang: AppLanguage,
    syncStatus: SyncStatus,
    pendingSyncCount: Int,
    onToggleLanguage: () -> Unit,
    onOpenHelp: () -> Unit,
    onBack: (() -> Unit)? = null,
    onSyncTap: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(AbmsNavy)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("top_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = AbmsStrings.t(lang, "Back", "واپس"),
                        tint = AbmsGold
                    )
                }
            } else {
                AbmsLogoImage(size = 34.dp)
                Spacer(Modifier.width(8.dp))
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = AbmsGold,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            // Sync / Offline badge
            val (badgeLabel, badgeColor) = when (syncStatus) {
                SyncStatus.OFFLINE -> AbmsStrings.t(lang, "Offline", "آف لائن") +
                    (if (pendingSyncCount > 0) " ($pendingSyncCount)" else "") to AbmsAlertRed
                SyncStatus.SYNCING -> AbmsStrings.t(lang, "Syncing", "سنک") + " ($pendingSyncCount)" to AbmsWarningAmber
                SyncStatus.SYNCED -> AbmsStrings.t(lang, "Synced", "سنکڈ") to AbmsSuccessGreen
                SyncStatus.LOCAL_ONLY -> AbmsStrings.t(lang, "Local", "مقامی") +
                    (if (pendingSyncCount > 0) " ($pendingSyncCount)" else "") to AbmsGold
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .border(1.dp, badgeColor, RoundedCornerShape(4.dp))
                    .clickable(onClick = onSyncTap)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("sync_status_badge")
            ) {
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor
                )
            }

            Spacer(Modifier.width(6.dp))

            // Urdu / English Switch
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .border(1.dp, AbmsGold, RoundedCornerShape(4.dp))
                    .clickable(onClick = onToggleLanguage)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("language_switch_button")
            ) {
                Text(
                    text = if (lang == AppLanguage.EN) "اردو" else "EN",
                    style = MaterialTheme.typography.labelSmall,
                    color = AbmsGold,
                    fontWeight = FontWeight.Bold
                )
            }

            // (?) Help icon on every screen top
            IconButton(
                onClick = onOpenHelp,
                modifier = Modifier.testTag("top_help_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                    contentDescription = AbmsStrings.t(lang, "Help", "مدد"),
                    tint = AbmsGold
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = AbmsGold.copy(alpha = 0.45f))
    }
}

/**
 * Card-styled Single-Line Row (#13233F surface on #0A1628 background).
 */
@Composable
fun SingleLineListRow(
    leadingLabel: String,
    valueText: String,
    accentColor: Color = MaterialTheme.colorScheme.onSurface,
    rowBackground: Color = AbmsNavySurface,
    onClick: (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = rowBackground,
        border = BorderStroke(1.dp, AbmsDarkBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = leadingLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = if (accentColor == MaterialTheme.colorScheme.onSurface) AbmsGold else accentColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (trailingIcon != null) {
                Spacer(Modifier.width(8.dp))
                trailingIcon()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MasterDropdownField(
    label: String,
    value: String,
    options: List<String>,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryEditable, true)
        )
        if (options.isNotEmpty()) {
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { opt ->
                    DropdownMenuItem(
                        text = { Text(opt, maxLines = 1) },
                        onClick = {
                            onValueChange(opt)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun OwnerOverrideDialog(
    title: String,
    message: String,
    isOwner: Boolean,
    lang: AppLanguage,
    onDismiss: () -> Unit,
    onOwnerOverride: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AbmsNavySurface,
        titleContentColor = AbmsGold,
        textContentColor = Color.White,
        title = { Text(title, fontWeight = FontWeight.Bold, color = AbmsGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(message)
                if (isOwner) {
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text(AbmsStrings.t(lang, "Owner Override Reason (Logged)", "اونر اوور رائیڈ کی وجہ (محفوظ ہوگی)")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        text = AbmsStrings.t(
                            lang,
                            "Double entry blocked. Only Owner can override with a logged reason.",
                            "ڈبل انٹری بلاک ہے۔ صرف اونر وجہ درج کر کے اوور رائیڈ کر سکتا ہے۔"
                        ),
                        color = AbmsAlertRed,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            if (isOwner) {
                Button(
                    onClick = { if (reason.isNotBlank()) onOwnerOverride(reason.trim()) },
                    enabled = reason.isNotBlank(),
                    colors = abmsGoldButtonColors()
                ) {
                    Text(AbmsStrings.t(lang, "Override & Save", "اوور رائیڈ کریں"), fontWeight = FontWeight.Bold)
                }
            } else {
                Button(onClick = onDismiss, colors = abmsGoldButtonColors()) {
                    Text(AbmsStrings.t(lang, "OK", "ٹھیک ہے"), fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            if (isOwner) {
                TextButton(onClick = onDismiss) {
                    Text(AbmsStrings.t(lang, "Close", "بند کریں"), color = AbmsGold)
                }
            }
        }
    )
}

@Composable
fun QrScannerDialog(
    lang: AppLanguage,
    onDismiss: () -> Unit,
    onCodeScanned: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }
    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var manualCode by remember { mutableStateOf("") }
    var scannedOnce by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AbmsNavySurface,
        titleContentColor = AbmsGold,
        textContentColor = Color.White,
        title = { Text(AbmsStrings.t(lang, "QR Scanner", "کیو آر اسکینر"), color = AbmsGold, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (hasCameraPermission) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .border(1.dp, AbmsGold)
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx)
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                val executor = Executors.newSingleThreadExecutor()
                                cameraProviderFuture.addListener({
                                    val cameraProvider = cameraProviderFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }
                                    val analysis = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()
                                    analysis.setAnalyzer(executor) { proxy ->
                                        val decoded = QrCodeUtils.decodeFromImageProxy(proxy)
                                        if (!decoded.isNullOrBlank() && !scannedOnce) {
                                            scannedOnce = true
                                            previewView.post { onCodeScanned(decoded) }
                                        }
                                    }
                                    try {
                                        cameraProvider.unbindAll()
                                        cameraProvider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            analysis
                                        )
                                    } catch (_: Exception) {
                                    }
                                }, ContextCompat.getMainExecutor(ctx))
                                previewView
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    Text(
                        AbmsStrings.t(
                            lang,
                            "Camera permission not granted. Enter SKU / QR code below.",
                            "کیمرہ کی اجازت نہیں ملی۔ نیچے SKU یا QR کوڈ درج کریں۔"
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                OutlinedTextField(
                    value = manualCode,
                    onValueChange = { manualCode = it },
                    label = { Text(AbmsStrings.t(lang, "Or Enter SKU / QR Code", "یا SKU / QR کوڈ لکھیں")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (manualCode.isNotBlank()) onCodeScanned(manualCode.trim()) },
                enabled = manualCode.isNotBlank(),
                colors = abmsGoldButtonColors()
            ) {
                Text(AbmsStrings.t(lang, "Find Item", "آئٹم تلاش کریں"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(AbmsStrings.t(lang, "Close", "بند کریں"), color = AbmsGold)
            }
        }
    )
}

/**
 * Requirement 11: Always-On Send Invoice / Send Ledger dialog (WhatsApp, Email, ABMS Chat, PDF Download).
 */
@Composable
fun SendDocumentDialog(
    title: String,
    recipientName: String,
    recipientPhone: String,
    recipientEmail: String,
    summaryText: String,
    pdfFileProvider: () -> File,
    isOnline: Boolean,
    lang: AppLanguage,
    onSendToAbmsChat: (File) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val generatedPdf = remember { pdfFileProvider() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AbmsNavySurface,
        titleContentColor = AbmsGold,
        textContentColor = Color.White,
        title = { Text(title, fontWeight = FontWeight.Bold, color = AbmsGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("$recipientName • $recipientPhone", style = MaterialTheme.typography.bodyMedium)
                if (!isOnline) {
                    Text(
                        text = AbmsStrings.t(
                            lang,
                            "Offline: PDF generated locally. Online sends will complete once connected.",
                            "آف لائن: پی ڈی ایف محفوظ ہوگئی۔ آن لائن ہونے پر ارسال مکمل ہوگا۔"
                        ),
                        color = AbmsWarningAmber,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                HorizontalDivider(color = AbmsDarkBorder)
                SingleLineListRow(
                    leadingLabel = AbmsStrings.t(lang, "WhatsApp to Customer", "واٹس ایپ پر بھیجیں"),
                    valueText = recipientPhone.ifBlank { "Open" },
                    rowBackground = AbmsNavy,
                    onClick = {
                        PdfAndCsvExporter.sendViaWhatsApp(context, recipientPhone, summaryText, generatedPdf)
                    },
                    trailingIcon = { Icon(Icons.Default.Share, contentDescription = "WhatsApp", tint = AbmsGold) }
                )
                SingleLineListRow(
                    leadingLabel = AbmsStrings.t(lang, "Email with PDF", "ای میل مع پی ڈی ایف"),
                    valueText = recipientEmail.ifBlank { "Email" },
                    rowBackground = AbmsNavy,
                    onClick = {
                        PdfAndCsvExporter.sendViaEmail(context, recipientEmail, title, summaryText, generatedPdf)
                    },
                    trailingIcon = { Icon(Icons.Default.Email, contentDescription = "Email", tint = AbmsGold) }
                )
                SingleLineListRow(
                    leadingLabel = AbmsStrings.t(lang, "Send in ABMS Chat", "ABMS چیٹ میں بھیجیں"),
                    valueText = "Chat",
                    rowBackground = AbmsNavy,
                    onClick = {
                        onSendToAbmsChat(generatedPdf)
                        onDismiss()
                    },
                    trailingIcon = { Icon(Icons.Default.Chat, contentDescription = "Chat", tint = AbmsGold) }
                )
                SingleLineListRow(
                    leadingLabel = AbmsStrings.t(lang, "PDF Download / Print", "پی ڈی ایف ڈاؤن لوڈ / پرنٹ"),
                    valueText = generatedPdf.name.take(14),
                    rowBackground = AbmsNavy,
                    onClick = {
                        PdfAndCsvExporter.shareFile(context, generatedPdf, "application/pdf", title)
                    },
                    trailingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF", tint = AbmsGold) }
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, colors = abmsGoldButtonColors()) {
                Text(AbmsStrings.t(lang, "Done", "مکمل"), fontWeight = FontWeight.Bold)
            }
        }
    )
}
