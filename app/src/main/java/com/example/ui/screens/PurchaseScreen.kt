package com.example.ui.screens

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.export.AbmsBulkExcelManager
import com.example.data.export.PdfAndCsvExporter
import com.example.data.export.PurchaseBulkRow
import com.example.data.export.QrCodeUtils
import com.example.data.local.InventoryEntity
import com.example.data.local.WorkspaceProfileEntity
import com.example.model.*
import com.example.ui.components.AbmsBulkExcelToolbarCard
import com.example.ui.components.AbmsBulkPreviewDialog
import com.example.ui.components.AbmsCard
import com.example.ui.components.AbmsSectionHeading
import com.example.ui.components.ExcelPreviewColumn
import com.example.ui.components.ExcelPreviewRowData
import com.example.ui.components.MasterDropdownField
import com.example.ui.components.SingleLineListRow
import com.example.ui.components.abmsFilterChipColors
import com.example.ui.components.abmsGoldButtonColors
import com.example.ui.theme.AbmsAlertRed
import com.example.ui.theme.AbmsDarkBorder
import com.example.ui.theme.AbmsGold
import com.example.ui.theme.AbmsNavy
import com.example.ui.theme.AbmsSuccessGreen
import com.example.ui.viewmodel.ActionOutcome
import kotlinx.coroutines.launch

@Composable
fun PurchaseScreen(
    lang: AppLanguage,
    profile: WorkspaceProfileEntity,
    inventory: List<InventoryEntity>,
    canEdit: Boolean = true,
    masterOptions: (MasterDataType) -> List<String>,
    onOpenQrScanner: () -> Unit,
    initialScannedQuery: String?,
    onSaveNewPurchase: suspend (
        category: String, subCategory: String, colour: String, size: String, shape: String,
        oneTp: String, unit: String, batchNo: String, centRmb: Double, pricePkr: Double,
        qty: Double, ferigdAmount: Double, ferigdMode: String, rmbToPkrRate: Double,
        supplierName: String, paymentMethod: PaymentMethod, paidAmount: Double, remarks: String
    ) -> ActionOutcome,
    onAddQtyToExisting: suspend (
        item: InventoryEntity, addQty: Double, centRmb: Double, pricePkr: Double,
        ferigdAmount: Double, ferigdMode: String, rmbToPkrRate: Double,
        supplierName: String, paymentMethod: PaymentMethod, paidAmount: Double, remarks: String
    ) -> ActionOutcome,
    onBulkImportPurchase: suspend (List<PurchaseBulkRow>) -> Pair<Int, Int> = { 0 to 0 },
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var bulkPreviewRows by remember { mutableStateOf<List<PurchaseBulkRow>?>(null) }
    var bulkBanner by remember { mutableStateOf<String?>(null) }
    var isBulkImporting by remember { mutableStateOf(false) }

    val sampleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    AbmsBulkExcelManager.writePurchaseSampleXlsx(out)
                }
                val msg = "Sample Excel downloaded: ABMS_Sample_Purchase.xlsx"
                bulkBanner = msg
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                bulkBanner = "Sample save failed: ${e.message ?: "Error"}"
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    AbmsBulkExcelManager.writePurchaseExportXlsx(out, inventory)
                }
                val msg = "Exported ${inventory.size} purchase items to Excel"
                bulkBanner = msg
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                bulkBanner = "Export failed: ${e.message ?: "Error"}"
            }
        }
    }

    val uploadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val parsed = AbmsBulkExcelManager.parsePurchaseExcel(context, uri)
                if (parsed.isEmpty()) {
                    bulkBanner = AbmsStrings.t(lang, "Excel file me koi data row nahi mili.", "فائل میں کوئی ڈیٹا نہیں ملا۔")
                } else {
                    bulkPreviewRows = parsed
                }
            } catch (e: Exception) {
                bulkBanner = "Excel read error: ${e.message ?: "Unsupported file"}"
            }
        }
    }

    var searchQuery by remember(initialScannedQuery) { mutableStateOf(initialScannedQuery ?: "") }
    var matchedExisting by remember { mutableStateOf<InventoryEntity?>(null) }

    // Manual Entry Fields
    var size by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var subCategory by remember { mutableStateOf("") }
    var colour by remember { mutableStateOf("") }
    var shape by remember { mutableStateOf("") }
    var oneTp by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("Pcs") }
    var batchNo by remember { mutableStateOf("") }
    var centText by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("") }
    var freightAmtText by remember { mutableStateOf("1.80") }
    var freightMode by remember { mutableStateOf("By Sea") }
    var rmbRateText by remember { mutableStateOf(profile.defaultRmbRate.toString()) }
    var supplierName by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var paidText by remember { mutableStateOf("") }
    var remarks by remember { mutableStateOf("") }

    var statusMsg by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var lastSavedItem by remember { mutableStateOf<InventoryEntity?>(null) }

    val matchingSearchResults = remember(searchQuery, inventory) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) emptyList()
        else inventory.filter {
            it.skuId.lowercase().contains(q) ||
                it.skuName.lowercase().contains(q) ||
                it.batchNo.lowercase().contains(q) ||
                it.qrPayload.lowercase().contains(q)
        }
    }

    LaunchedEffect(initialScannedQuery, inventory) {
        val q = initialScannedQuery?.trim()?.lowercase()
        if (!q.isNullOrBlank()) {
            val found = inventory.firstOrNull {
                it.qrPayload.lowercase() == q || it.skuId.lowercase() == q
            }
            if (found != null) {
                matchedExisting = found
                lastSavedItem = found
            }
        }
    }

    val qtyVal = qtyText.toDoubleOrNull() ?: 0.0
    val priceVal = priceText.toDoubleOrNull() ?: 0.0
    val amountVal = qtyVal * priceVal

    fun clearFormForNewEntry() {
        matchedExisting = null
        searchQuery = ""
        size = ""; category = ""; subCategory = ""; colour = ""; shape = ""; oneTp = ""
        unit = "Pcs"; batchNo = ""; centText = ""; priceText = ""; qtyText = ""
        paidText = ""; remarks = ""; statusMsg = null; isError = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AbmsNavy)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Card 0: Bulk Purchase Excel (3 Buttons: Download Sample Excel, Upload Excel, Export Excel)
        AbmsBulkExcelToolbarCard(
            heading = AbmsStrings.t(lang, "PURCHASE BULK EXCEL", "خریداری بلک ایکسل"),
            tagPrefix = "purchase",
            canEdit = canEdit,
            bannerMessage = bulkBanner,
            onDismissBanner = { bulkBanner = null },
            onDownloadSample = {
                try {
                    sampleLauncher.launch("ABMS_Sample_Purchase.xlsx")
                } catch (_: Exception) {
                    val file = AbmsBulkExcelManager.generatePurchaseSampleXlsx(context)
                    PdfAndCsvExporter.shareFile(
                        context, file,
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "ABMS Sample Purchase Excel"
                    )
                }
            },
            onUploadExcel = {
                uploadLauncher.launch(
                    arrayOf(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "text/csv",
                        "text/comma-separated-values",
                        "application/vnd.ms-excel",
                        "*/*"
                    )
                )
            },
            onExportExcel = {
                try {
                    exportLauncher.launch("ABMS_Purchase_Export.xlsx")
                } catch (_: Exception) {
                    val file = AbmsBulkExcelManager.generatePurchaseExportXlsx(context, inventory)
                    PdfAndCsvExporter.shareFile(
                        context, file,
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "ABMS Purchase Export"
                    )
                }
            }
        )

        // Card 1: Search / QR Scan
        AbmsCard {
            AbmsSectionHeading(AbmsStrings.t(lang, "SEARCH OR SCAN SKU", "تلاش یا کیو آر اسکین"))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text(AbmsStrings.t(lang, "Search Existing SKU / Name / Batch", "موجودہ آئٹم تلاش کریں")) },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AbmsGold) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("purchase_search_input")
                )
                Button(
                    onClick = onOpenQrScanner,
                    colors = abmsGoldButtonColors(),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan QR")
                }
            }

            if (matchingSearchResults.isNotEmpty() && matchedExisting == null) {
                Text(
                    text = AbmsStrings.t(lang, "Tap existing item to open (Add Quantity Only):", "موجودہ آئٹم منتخب کریں:"),
                    style = MaterialTheme.typography.labelMedium,
                    color = AbmsGold
                )
                matchingSearchResults.take(5).forEach { item ->
                    SingleLineListRow(
                        leadingLabel = "${item.skuId} • ${item.skuName} (${item.batchNo})",
                        valueText = "${AbmsStrings.t(lang, "In Hand", "موجود")}: ${AbmsDateUtils.formatMoney(item.inHandQty)}",
                        rowBackground = AbmsNavy,
                        onClick = {
                            matchedExisting = item
                            lastSavedItem = item
                            searchQuery = item.skuId
                            statusMsg = AbmsStrings.t(
                                lang,
                                "Opened existing ${item.skuId}. Enter quantity to add.",
                                "موجودہ آئٹم ${item.skuId} کھل گیا۔ مقدار شامل کریں۔"
                            )
                            isError = false
                        }
                    )
                }
            }
        }

        // Card 2: Manual Entry or Existing Item
        AbmsCard {
            if (matchedExisting != null) {
                val existing = matchedExisting!!
                AbmsSectionHeading(AbmsStrings.t(lang, "EXISTING ITEM (ADD QTY ONLY)", "موجودہ آئٹم"))
                Text(
                    text = "${existing.skuId} — ${existing.skuName}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = AbmsGold
                )
                Text(
                    text = "${existing.category}/${existing.subCategory} | ${existing.size} | ${existing.colour} | ${existing.shape} | ${existing.oneTp} | ${existing.unit} | Batch: ${existing.batchNo}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1)
                )
                Text(
                    text = "${AbmsStrings.t(lang, "Current In Hand:", "موجودہ اسٹاک:")} ${AbmsDateUtils.formatMoney(existing.inHandQty)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = AbmsGold
                )
            } else {
                AbmsSectionHeading(AbmsStrings.t(lang, "MANUAL ENTRY (AUTO SKU + QR)", "مینوئل انٹری"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MasterDropdownField(
                        label = AbmsStrings.t(lang, "Size", "سائز"),
                        value = size,
                        options = masterOptions(MasterDataType.SIZE),
                        onValueChange = { size = it },
                        modifier = Modifier.weight(1f)
                    )
                    MasterDropdownField(
                        label = AbmsStrings.t(lang, "Category", "کیٹیگری"),
                        value = category,
                        options = masterOptions(MasterDataType.CATEGORY),
                        onValueChange = { category = it },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MasterDropdownField(
                        label = AbmsStrings.t(lang, "Sub Category", "سب کیٹیگری"),
                        value = subCategory,
                        options = masterOptions(MasterDataType.SUB_CATEGORY),
                        onValueChange = { subCategory = it },
                        modifier = Modifier.weight(1f)
                    )
                    MasterDropdownField(
                        label = AbmsStrings.t(lang, "Color", "رنگ"),
                        value = colour,
                        options = masterOptions(MasterDataType.COLOUR),
                        onValueChange = { colour = it },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MasterDropdownField(
                        label = AbmsStrings.t(lang, "Shape", "شکل"),
                        value = shape,
                        options = masterOptions(MasterDataType.SHAPE),
                        onValueChange = { shape = it },
                        modifier = Modifier.weight(1f)
                    )
                    MasterDropdownField(
                        label = "1TP",
                        value = oneTp,
                        options = masterOptions(MasterDataType.ONE_TP),
                        onValueChange = { oneTp = it },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MasterDropdownField(
                        label = AbmsStrings.t(lang, "Unit", "یونٹ"),
                        value = unit,
                        options = masterOptions(MasterDataType.ITEM_UNIT),
                        onValueChange = { unit = it },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = batchNo,
                        onValueChange = { batchNo = it },
                        label = { Text(AbmsStrings.t(lang, "Batch #", "بیچ نمبر")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Card 3: Pricing, Freight, Payment & Save
        AbmsCard {
            AbmsSectionHeading(AbmsStrings.t(lang, "PRICING, FREIGHT & PAYMENT", "قیمت، فریٹ اور ادائیگی"))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = centText,
                    onValueChange = { centText = it },
                    label = { Text(AbmsStrings.t(lang, "Cent (RMB)", "سینٹ RMB")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text(AbmsStrings.t(lang, "Price (PKR)", "قیمت PKR")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text(AbmsStrings.t(lang, "Qty", "مقدار")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = AbmsDateUtils.formatMoney(amountVal),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(AbmsStrings.t(lang, "Amount", "رقم")) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = freightAmtText,
                    onValueChange = { freightAmtText = it },
                    label = { Text("Freight") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                MasterDropdownField(
                    label = AbmsStrings.t(lang, "By Sea / Air", "موڈ"),
                    value = freightMode,
                    options = masterOptions(MasterDataType.SHIPMENT_MODE).ifEmpty { listOf("By Sea", "By Air") },
                    onValueChange = { freightMode = it },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = rmbRateText,
                    onValueChange = { rmbRateText = it },
                    label = { Text("RMB->PKR") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            MasterDropdownField(
                label = AbmsStrings.t(lang, "Supplier", "سپلائر"),
                value = supplierName,
                options = masterOptions(MasterDataType.SUPPLIER),
                onValueChange = { supplierName = it },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PaymentMethod.entries.forEach { method ->
                    FilterChip(
                        selected = paymentMethod == method,
                        onClick = { paymentMethod = method },
                        colors = abmsFilterChipColors(),
                        label = {
                            Text(
                                if (lang == AppLanguage.UR) method.labelUr else method.labelEn,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = paidText,
                    onValueChange = { paidText = it },
                    label = { Text(AbmsStrings.t(lang, "Paid Amount", "ادا شدہ رقم")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text(AbmsStrings.t(lang, "Remarks", "ریمارکس")) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            if (!statusMsg.isNullOrBlank()) {
                Text(
                    text = statusMsg!!,
                    color = if (isError) AbmsAlertRed else AbmsSuccessGreen,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Button(
                enabled = canEdit,
                onClick = {
                    scope.launch {
                        val cent = centText.toDoubleOrNull() ?: 0.0
                        val price = priceText.toDoubleOrNull() ?: 0.0
                        val qty = qtyText.toDoubleOrNull() ?: 0.0
                        val freight = freightAmtText.toDoubleOrNull() ?: 0.0
                        val rmbRate = rmbRateText.toDoubleOrNull() ?: 0.0
                        val paid = paidText.toDoubleOrNull() ?: 0.0

                        val outcome = if (matchedExisting != null) {
                            onAddQtyToExisting(
                                matchedExisting!!, qty, cent, price, freight, freightMode,
                                rmbRate, supplierName, paymentMethod, paid, remarks
                            )
                        } else {
                            onSaveNewPurchase(
                                category, subCategory, colour, size, shape, oneTp, unit, batchNo,
                                cent, price, qty, freight, freightMode, rmbRate,
                                supplierName, paymentMethod, paid, remarks
                            )
                        }
                        when (outcome) {
                            is ActionOutcome.Success -> {
                                isError = false
                                statusMsg = outcome.message
                                lastSavedItem = inventory.firstOrNull { it.id == outcome.generatedId } ?: matchedExisting
                            }
                            is ActionOutcome.ExistingItemFound -> {
                                isError = true
                                statusMsg = outcome.message
                                matchedExisting = outcome.item
                                lastSavedItem = outcome.item
                            }
                            is ActionOutcome.Error -> {
                                isError = true
                                statusMsg = outcome.message
                            }
                            is ActionOutcome.DuplicateNeedsOverride -> {
                                isError = true
                                statusMsg = outcome.message
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("purchase_save_button"),
                colors = abmsGoldButtonColors()
            ) {
                Text(
                    text = if (matchedExisting != null) {
                        AbmsStrings.t(lang, "Add Quantity to Existing SKU", "موجودہ آئٹم میں مقدار شامل کریں")
                    } else {
                        AbmsStrings.t(lang, "Save & Generate SKU + QR", "محفوظ کریں اور SKU + QR بنائیں")
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Card 4: Auto SKU + QR Sticker Preview & Sirf QR Sticker Print
        AbmsCard(borderColor = AbmsGold.copy(alpha = 0.55f)) {
            AbmsSectionHeading(AbmsStrings.t(lang, "QR STICKER PRINT", "صرف QR اسٹیکر پرنٹ"))
            val displayItem = lastSavedItem ?: matchedExisting
            if (displayItem != null) {
                val qrBmp: Bitmap = remember(displayItem.qrPayload) {
                    QrCodeUtils.generateQrBitmap(displayItem.qrPayload, 220)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AbmsNavy, RoundedCornerShape(8.dp))
                        .border(1.dp, AbmsGold.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        bitmap = qrBmp.asImageBitmap(),
                        contentDescription = "SKU QR",
                        modifier = Modifier.size(84.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(displayItem.skuId, fontWeight = FontWeight.Bold, color = AbmsGold)
                        Text(displayItem.skuName, style = MaterialTheme.typography.bodySmall, color = Color.White)
                        Text(displayItem.ferigdSingleLine(), style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
                    }
                }
            } else {
                Text(
                    text = AbmsStrings.t(lang, "Save or open an item to preview & print QR sticker.", "QR اسٹیکر دیکھنے کے لیے آئٹم محفوظ کریں۔"),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val target = lastSavedItem ?: matchedExisting
                        if (target == null) {
                            isError = true
                            statusMsg = AbmsStrings.t(lang, "Save or open an item first to print sticker.", "اسٹیکر پرنٹ کے لیے پہلے آئٹم محفوظ کریں۔")
                        } else {
                            // Sirf QR Sticker Print
                            val file = PdfAndCsvExporter.generateQrStickerPdf(context, profile, target)
                            PdfAndCsvExporter.printPdf(context, file, "QR_${target.skuId}")
                        }
                    },
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                        .testTag("purchase_print_sticker_button"),
                    colors = abmsGoldButtonColors()
                ) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(AbmsStrings.t(lang, "Print QR Sticker", "QR اسٹیکر پرنٹ"), fontWeight = FontWeight.Bold, maxLines = 1)
                }

                OutlinedButton(
                    onClick = { clearFormForNewEntry() },
                    border = BorderStroke(1.dp, AbmsDarkBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AbmsGold),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("purchase_new_entry_button")
                ) {
                    Text(AbmsStrings.t(lang, "New Entry", "نیا"), maxLines = 1)
                }

                OutlinedButton(
                    onClick = onBack,
                    border = BorderStroke(1.dp, AbmsDarkBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AbmsGold),
                    modifier = Modifier
                        .weight(0.8f)
                        .height(48.dp)
                        .testTag("purchase_back_button")
                ) {
                    Text(AbmsStrings.t(lang, "Back", "واپس"), maxLines = 1)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }

    bulkPreviewRows?.let { rows ->
        val columns = remember {
            listOf(
                ExcelPreviewColumn("Item Name", 130.dp),
                ExcelPreviewColumn("SKU", 95.dp),
                ExcelPreviewColumn("Size", 80.dp),
                ExcelPreviewColumn("Qty", 75.dp),
                ExcelPreviewColumn("Purchase Price", 100.dp),
                ExcelPreviewColumn("Sale Price", 90.dp),
                ExcelPreviewColumn("Vendor Name", 125.dp)
            )
        }
        val previewData = remember(rows) {
            rows.map { r ->
                ExcelPreviewRowData(
                    rowNumber = r.rowNumber,
                    error = r.error,
                    cells = listOf(
                        r.itemName,
                        r.sku,
                        r.size,
                        r.qty?.let { AbmsDateUtils.formatMoney(it) } ?: "-",
                        r.purchasePrice?.let { AbmsDateUtils.formatMoney(it) } ?: "-",
                        r.salePrice?.let { AbmsDateUtils.formatMoney(it) } ?: "-",
                        r.vendorName
                    )
                )
            }
        }
        AbmsBulkPreviewDialog(
            title = "Purchase Excel Preview",
            columns = columns,
            rows = previewData,
            isImporting = isBulkImporting,
            tagPrefix = "purchase",
            onDismiss = { if (!isBulkImporting) bulkPreviewRows = null },
            onConfirmImport = {
                isBulkImporting = true
                scope.launch {
                    try {
                        val (imported, skipped) = onBulkImportPurchase(rows)
                        val msg = "$imported items successfully imported, $skipped rows skipped"
                        bulkBanner = msg
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        bulkPreviewRows = null
                    } finally {
                        isBulkImporting = false
                    }
                }
            }
        )
    }
}
