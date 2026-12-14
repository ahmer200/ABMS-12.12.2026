package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.*
import com.example.model.*
import com.example.ui.components.AbmsCard
import com.example.ui.components.AbmsSectionHeading
import com.example.ui.components.SingleLineListRow
import com.example.ui.components.abmsFilterChipColors
import com.example.ui.components.abmsGoldButtonColors
import com.example.ui.theme.AbmsAlertRed
import com.example.ui.theme.AbmsDarkBorder
import com.example.ui.theme.AbmsGold
import com.example.ui.theme.AbmsNavy
import com.example.ui.theme.AbmsNavySurface
import com.example.ui.theme.AbmsSuccessGreen
import com.example.ui.theme.AbmsWarningAmber
import com.example.ui.viewmodel.ActionOutcome
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun ChatScreen(
    lang: AppLanguage,
    currentEmployee: EmployeeEntity,
    employees: List<EmployeeEntity>,
    messages: List<ChatMessageEntity>,
    inventory: List<InventoryEntity>,
    sales: List<TransactionEntity>,
    onSendMessage: suspend (
        roomId: String, roomTitle: String, groupChat: Boolean,
        msgType: ChatMsgType, text: String, attachmentName: String,
        attachmentUri: String, attachmentSizeBytes: Long, refId: String
    ) -> ActionOutcome
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val hasChatPermission = currentEmployee.role == EmployeeRole.OWNER.code || currentEmployee.canChat
    if (!hasChatPermission) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AbmsNavy)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            AbmsCard {
                Text(
                    AbmsStrings.t(lang, "Chat access is disabled for your role by Owner.", "اونر کی جانب سے آپ کے لیے چیٹ بند ہے۔"),
                    color = AbmsAlertRed,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        return
    }

    val peers = remember(employees, currentEmployee) {
        employees.filter { it.code != currentEmployee.code }
    }
    var selectedRoomId by remember { mutableStateOf("GROUP_MAIN") }
    var selectedRoomTitle by remember { mutableStateOf("ABMS Group Chat") }
    var isGroupRoom by remember { mutableStateOf(true) }

    val roomMessages = remember(messages, selectedRoomId) {
        messages.filter { it.roomId == selectedRoomId }
    }

    var textInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showInvoicePicker by remember { mutableStateOf(false) }
    var showQrPicker by remember { mutableStateOf(false) }

    var isRecording by remember { mutableStateOf(false) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordedFile by remember { mutableStateOf<File?>(null) }
    var hasAudioPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    val audioPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasAudioPerm = granted
    }

    fun getFileMeta(uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment ?: "file"
        var size = 0L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
            }
        }
        return name to size
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val (name, size) = getFileMeta(uri)
            scope.launch {
                val res = onSendMessage(
                    selectedRoomId, selectedRoomTitle, isGroupRoom,
                    ChatMsgType.PHOTO, "Photo: $name", name, uri.toString(), size, ""
                )
                if (res is ActionOutcome.Error) errorMsg = res.message
            }
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val (name, size) = getFileMeta(uri)
            scope.launch {
                val res = onSendMessage(
                    selectedRoomId, selectedRoomTitle, isGroupRoom,
                    ChatMsgType.PDF, "PDF: $name", name, uri.toString(), size, ""
                )
                if (res is ActionOutcome.Error) errorMsg = res.message
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AbmsNavy)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AbmsCard {
            AbmsSectionHeading(AbmsStrings.t(lang, "TEAM CHAT ROOMS", "ٹیم چیٹ رومز"))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedRoomId == "GROUP_MAIN",
                    onClick = {
                        selectedRoomId = "GROUP_MAIN"
                        selectedRoomTitle = "ABMS Group Chat"
                        isGroupRoom = true
                    },
                    colors = abmsFilterChipColors(),
                    label = { Text(AbmsStrings.t(lang, "Group Chat", "گروپ چیٹ")) }
                )
                peers.forEach { peer ->
                    val pair = listOf(currentEmployee.code, peer.code).sorted().joinToString("_")
                    val rid = "DM_$pair"
                    FilterChip(
                        selected = selectedRoomId == rid,
                        onClick = {
                            selectedRoomId = rid
                            selectedRoomTitle = peer.name
                            isGroupRoom = false
                        },
                        colors = abmsFilterChipColors(),
                        label = { Text("${peer.name} (1:1)") }
                    )
                }
            }
        }

        if (!errorMsg.isNullOrBlank()) {
            Text(errorMsg!!, color = AbmsAlertRed, style = MaterialTheme.typography.bodySmall)
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (roomMessages.isEmpty()) {
                item {
                    AbmsCard {
                        Text(
                            AbmsStrings.t(lang, "No messages in $selectedRoomTitle yet.", "ابھی کوئی پیغام نہیں۔"),
                            color = Color(0xFFCBD5E1)
                        )
                    }
                }
            } else {
                items(roomMessages, key = { it.id }) { msg ->
                    Card(
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = AbmsNavySurface),
                        border = BorderStroke(1.dp, AbmsDarkBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(msg.senderName, fontWeight = FontWeight.Bold, color = AbmsGold, style = MaterialTheme.typography.labelMedium)
                                    Text(msg.msgType, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                                    Text(AbmsDateUtils.formatDateTime(msg.sentAtMillis), style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                                }
                                Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                if (msg.attachmentName.isNotBlank()) {
                                    Text(
                                        text = "${msg.attachmentName} (${(msg.attachmentSizeBytes / 1024).coerceAtLeast(1)} KB)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AbmsGold
                                    )
                                }
                            }
                            if (msg.msgType == ChatMsgType.VOICE.code && msg.attachmentUri.isNotBlank()) {
                                IconButton(onClick = {
                                    try {
                                        MediaPlayer().apply {
                                            setDataSource(msg.attachmentUri)
                                            prepare()
                                            start()
                                        }
                                    } catch (_: Exception) {
                                    }
                                }) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Play Voice", tint = AbmsGold)
                                }
                            }
                            Text(
                                text = if (msg.pendingSync) AbmsStrings.t(lang, "Queued", "کیو") else AbmsStrings.t(lang, "Sent", "بھیجا"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (msg.pendingSync) AbmsWarningAmber else AbmsSuccessGreen
                            )
                        }
                    }
                }
            }
        }

        AbmsCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) {
                    Icon(Icons.Default.Image, contentDescription = "Photo", tint = AbmsGold)
                }
                IconButton(onClick = { pdfPicker.launch(arrayOf("application/pdf")) }) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF", tint = AbmsGold)
                }
                IconButton(onClick = { showInvoicePicker = true }) {
                    Icon(Icons.Default.ReceiptLong, contentDescription = "Invoice", tint = AbmsGold)
                }
                IconButton(onClick = { showQrPicker = true }) {
                    Icon(Icons.Default.QrCode, contentDescription = "QR", tint = AbmsGold)
                }
                IconButton(onClick = {
                    if (!hasAudioPerm) {
                        audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        return@IconButton
                    }
                    if (!isRecording) {
                        try {
                            val outFile = File(context.filesDir, "voice_${System.currentTimeMillis()}.m4a")
                            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                MediaRecorder(context)
                            } else {
                                @Suppress("DEPRECATION")
                                MediaRecorder()
                            }
                            rec.apply {
                                setAudioSource(MediaRecorder.AudioSource.MIC)
                                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                                setOutputFile(outFile.absolutePath)
                                prepare()
                                start()
                            }
                            recorder = rec
                            recordedFile = outFile
                            isRecording = true
                        } catch (e: Exception) {
                            errorMsg = e.localizedMessage
                        }
                    } else {
                        try {
                            recorder?.stop()
                            recorder?.release()
                        } catch (_: Exception) {
                        }
                        recorder = null
                        isRecording = false
                        recordedFile?.let { file ->
                            scope.launch {
                                onSendMessage(
                                    selectedRoomId, selectedRoomTitle, isGroupRoom,
                                    ChatMsgType.VOICE, "Voice Note", file.name, file.absolutePath, file.length(), ""
                                )
                            }
                        }
                    }
                }) {
                    Icon(
                        imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = "Voice",
                        tint = if (isRecording) AbmsAlertRed else AbmsGold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it; errorMsg = null },
                    label = { Text(AbmsStrings.t(lang, "Message (Max 50MB files)", "پیغام لکھیں")) },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("chat_text_input")
                )
                Button(
                    onClick = {
                        if (textInput.isNotBlank()) {
                            val txt = textInput
                            textInput = ""
                            scope.launch {
                                onSendMessage(
                                    selectedRoomId, selectedRoomTitle, isGroupRoom,
                                    ChatMsgType.TEXT, txt, "", "", 0L, ""
                                )
                            }
                        }
                    },
                    modifier = Modifier.height(48.dp).testTag("chat_send_button"),
                    colors = abmsGoldButtonColors()
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                }
            }
        }
    }

    if (showInvoicePicker) {
        AlertDialog(
            onDismissRequest = { showInvoicePicker = false },
            containerColor = AbmsNavySurface,
            titleContentColor = AbmsGold,
            textContentColor = Color.White,
            title = { Text(AbmsStrings.t(lang, "Attach Invoice", "انوائس منسلک کریں"), fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    if (sales.isEmpty()) Text("No invoices yet.", color = Color(0xFFCBD5E1))
                    sales.take(8).forEach { tx ->
                        SingleLineListRow(
                            leadingLabel = "#${tx.invoiceNo} • ${tx.partyName}",
                            valueText = "PKR ${AbmsDateUtils.formatMoney(tx.totalAmount)}",
                            onClick = {
                                showInvoicePicker = false
                                scope.launch {
                                    onSendMessage(
                                        selectedRoomId, selectedRoomTitle, isGroupRoom,
                                        ChatMsgType.INVOICE,
                                        "Invoice #${tx.invoiceNo} (${tx.partyName}) Total PKR ${AbmsDateUtils.formatMoney(tx.totalAmount)}",
                                        "Invoice_${tx.invoiceNo}.pdf", "", 1024L, tx.id
                                    )
                                }
                            }
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showInvoicePicker = false }, colors = abmsGoldButtonColors()) {
                    Text("Close", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showQrPicker) {
        AlertDialog(
            onDismissRequest = { showQrPicker = false },
            containerColor = AbmsNavySurface,
            titleContentColor = AbmsGold,
            textContentColor = Color.White,
            title = { Text(AbmsStrings.t(lang, "Attach Item QR", "آئٹم کیو آر منسلک کریں"), fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    if (inventory.isEmpty()) Text("No items yet.", color = Color(0xFFCBD5E1))
                    inventory.take(8).forEach { item ->
                        SingleLineListRow(
                            leadingLabel = "${item.skuId} • ${item.skuName}",
                            valueText = "Qty: ${AbmsDateUtils.formatMoney(item.inHandQty)}",
                            onClick = {
                                showQrPicker = false
                                scope.launch {
                                    onSendMessage(
                                        selectedRoomId, selectedRoomTitle, isGroupRoom,
                                        ChatMsgType.QR, "QR: ${item.qrPayload}", "${item.skuId}.qr", "", 512L, item.id
                                    )
                                }
                            }
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showQrPicker = false }, colors = abmsGoldButtonColors()) {
                    Text("Close", fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
