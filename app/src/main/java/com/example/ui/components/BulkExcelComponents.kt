package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.AbmsAlertRed
import com.example.ui.theme.AbmsAlertRedDarkBg
import com.example.ui.theme.AbmsDarkBorder
import com.example.ui.theme.AbmsGold
import com.example.ui.theme.AbmsNavy
import com.example.ui.theme.AbmsNavySurface
import com.example.ui.theme.AbmsSuccessGreen

data class ExcelPreviewColumn(
    val label: String,
    val width: Dp
)

data class ExcelPreviewRowData(
    val rowNumber: Int,
    val error: String?,
    val cells: List<String>
)

@Composable
fun AbmsBulkExcelToolbarCard(
    heading: String,
    tagPrefix: String,
    canEdit: Boolean,
    bannerMessage: String?,
    onDismissBanner: () -> Unit,
    onDownloadSample: () -> Unit,
    onUploadExcel: () -> Unit,
    onExportExcel: () -> Unit,
    headerContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    val buttonScroll = rememberScrollState()
    AbmsCard {
        AbmsSectionHeading(heading)
        if (headerContent != null) {
            headerContent()
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(buttonScroll),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onDownloadSample,
                colors = abmsGoldButtonColors(),
                modifier = Modifier
                    .height(44.dp)
                    .testTag("${tagPrefix}_download_sample_excel")
            ) {
                Icon(Icons.Default.TableView, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Download Sample Excel", maxLines = 1, fontWeight = FontWeight.Bold)
            }

            Button(
                enabled = canEdit,
                onClick = onUploadExcel,
                colors = abmsGoldButtonColors(),
                modifier = Modifier
                    .height(44.dp)
                    .testTag("${tagPrefix}_upload_excel")
            ) {
                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Upload Excel", maxLines = 1, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = onExportExcel,
                colors = abmsGoldButtonColors(),
                modifier = Modifier
                    .height(44.dp)
                    .testTag("${tagPrefix}_export_excel")
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Export Excel", maxLines = 1, fontWeight = FontWeight.Bold)
            }
        }

        if (!bannerMessage.isNullOrBlank()) {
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
                    text = bannerMessage,
                    color = AbmsGold,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onDismissBanner,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    Text("OK", color = AbmsGold)
                }
            }
        }
    }
}

@Composable
fun AbmsBulkPreviewDialog(
    title: String,
    columns: List<ExcelPreviewColumn>,
    rows: List<ExcelPreviewRowData>,
    isImporting: Boolean,
    tagPrefix: String,
    onDismiss: () -> Unit,
    onConfirmImport: () -> Unit
) {
    val validCount = remember(rows) { rows.count { it.error == null } }
    val errorCount = rows.size - validCount
    val hScroll = rememberScrollState()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.86f)
                .background(AbmsNavySurface, RoundedCornerShape(12.dp))
                .border(1.dp, AbmsGold, RoundedCornerShape(12.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AbmsNavy)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = AbmsGold,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Valid: $validCount | Error: $errorCount",
                    color = if (errorCount > 0) AbmsAlertRed else AbmsSuccessGreen,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge
                )
            }
            HorizontalDivider(color = AbmsGold)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(hScroll)
                    .background(AbmsNavySurface)
                    .padding(vertical = 8.dp, horizontal = 6.dp)
            ) {
                PreviewCell("Row", 44.dp, header = true)
                PreviewCell("Error / Status", 175.dp, header = true)
                columns.forEach { col ->
                    PreviewCell(col.label, col.width, header = true)
                }
            }
            HorizontalDivider(color = AbmsGold)

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(rows, key = { "${it.rowNumber}_${it.cells.firstOrNull().orEmpty()}" }) { r ->
                    val hasErr = r.error != null
                    val ink = if (hasErr) Color(0xFFFECACA) else Color.White
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(hScroll)
                            .background(if (hasErr) AbmsAlertRedDarkBg else AbmsNavySurface)
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PreviewCell(r.rowNumber.toString(), 44.dp, color = ink)
                        PreviewCell(
                            text = r.error ?: "OK",
                            width = 175.dp,
                            color = if (hasErr) Color(0xFFFCA5A5) else AbmsSuccessGreen
                        )
                        columns.forEachIndexed { idx, col ->
                            PreviewCell(r.cells.getOrNull(idx).orEmpty(), col.width, color = ink)
                        }
                    }
                    HorizontalDivider(thickness = 0.8.dp, color = AbmsDarkBorder)
                }
            }

            HorizontalDivider(color = AbmsGold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AbmsNavy)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isImporting,
                    border = BorderStroke(1.dp, AbmsDarkBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AbmsGold),
                    modifier = Modifier.height(44.dp)
                ) {
                    Text("Close")
                }
                Button(
                    onClick = onConfirmImport,
                    enabled = !isImporting && validCount > 0,
                    colors = abmsGoldButtonColors(),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("${tagPrefix}_confirm_bulk_import")
                ) {
                    Text(
                        text = if (isImporting) "Importing..." else "Confirm & Import ($validCount)",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewCell(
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
