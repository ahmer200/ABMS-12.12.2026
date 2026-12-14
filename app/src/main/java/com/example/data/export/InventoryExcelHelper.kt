package com.example.data.export

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class XlsxSheetSpec(
    val name: String,
    val headers: List<String>,
    val rows: List<List<Any>>
)

/**
 * Low-level OOXML (.xlsx) and CSV reader/writer engine used by ABMS Excel import & export.
 */
object InventoryExcelHelper {

    fun generateXlsxFile(
        context: Context,
        fileName: String,
        sheetName: String,
        headers: List<String>,
        rows: List<List<Any>>
    ): File = generateMultiSheetXlsxFile(
        context = context,
        fileName = fileName,
        sheets = listOf(XlsxSheetSpec(sheetName, headers, rows))
    )

    fun generateMultiSheetXlsxFile(
        context: Context,
        fileName: String,
        sheets: List<XlsxSheetSpec>
    ): File {
        val dir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            writeMultiSheetXlsxToStream(out, sheets)
        }
        return file
    }

    fun writeWorkbookXlsxToStream(
        out: OutputStream,
        sheetName: String,
        headers: List<String>,
        rows: List<List<Any>>
    ) {
        writeMultiSheetXlsxToStream(out, listOf(XlsxSheetSpec(sheetName, headers, rows)))
    }

    fun writeMultiSheetXlsxToStream(
        out: OutputStream,
        sheets: List<XlsxSheetSpec>
    ) {
        val normalizedSheets = sheets.ifEmpty {
            listOf(XlsxSheetSpec("Sheet1", listOf("Info"), emptyList()))
        }.mapIndexed { idx, s ->
            val clean = s.name.replace(Regex("[\\\\/?*\\[\\]:]"), " ").trim().take(31)
                .ifBlank { "Sheet${idx + 1}" }
            s.copy(name = clean)
        }

        ZipOutputStream(out).use { zip ->
            fun addEntry(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            val sheetOverrides = normalizedSheets.indices.joinToString("\n") { idx ->
                val num = idx + 1
                """  <Override PartName="/xl/worksheets/sheet$num.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
            }
            addEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
$sheetOverrides
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""
            )

            addEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )

            val relsEntries = normalizedSheets.indices.joinToString("\n") { idx ->
                val num = idx + 1
                """  <Relationship Id="rId$num" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$num.xml"/>"""
            }
            val stylesRelId = normalizedSheets.size + 1
            addEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
$relsEntries
  <Relationship Id="rId$stylesRelId" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )

            val sheetRefs = normalizedSheets.mapIndexed { idx, s ->
                val num = idx + 1
                """    <sheet name="${escapeXml(s.name)}" sheetId="$num" r:id="rId$num"/>"""
            }.joinToString("\n")
            addEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
$sheetRefs
  </sheets>
</workbook>"""
            )

            addEntry(
                "xl/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFD4AF37"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF0A1628"/></patternFill></fill>
  </fills>
  <borders count="1">
    <border><left/><right/><top/><bottom/><diagonal/></border>
  </borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="2">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
  </cellXfs>
</styleSheet>"""
            )

            normalizedSheets.forEachIndexed { idx, sheet ->
                val num = idx + 1
                addEntry("xl/worksheets/sheet$num.xml", buildSheetXml(sheet.headers, sheet.rows))
            }
        }
    }

    fun readExcelOrCsvTable(context: Context, uri: Uri): List<List<String>> {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalArgumentException("Could not read selected file")
        val fileName = getDisplayName(context, uri).lowercase()
        return if (isZipHeader(bytes) || fileName.endsWith(".xlsx")) {
            parseXlsxTable(bytes)
        } else {
            parseCsvTable(String(bytes, Charsets.UTF_8))
        }
    }

    private fun colLetter(colIdx: Int): String {
        var n = colIdx + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun buildSheetXml(headers: List<String>, rows: List<List<Any>>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        if (headers.isNotEmpty()) {
            sb.append("""<cols>""")
            headers.forEachIndexed { idx, h ->
                val width = (h.length + 6).coerceIn(14, 30)
                sb.append("""<col min="${idx + 1}" max="${idx + 1}" width="$width" customWidth="1"/>""")
            }
            sb.append("""</cols>""")
        }
        sb.append("""<sheetData>""")

        sb.append("""<row r="1">""")
        headers.forEachIndexed { colIdx, h ->
            val ref = "${colLetter(colIdx)}1"
            sb.append("""<c r="$ref" s="1" t="inlineStr"><is><t>${escapeXml(h)}</t></is></c>""")
        }
        sb.append("""</row>""")

        rows.forEachIndexed { rIdx, row ->
            val rowNum = rIdx + 2
            sb.append("""<row r="$rowNum">""")
            row.forEachIndexed { colIdx, v ->
                val ref = "${colLetter(colIdx)}$rowNum"
                when (v) {
                    is Number -> {
                        val d = v.toDouble()
                        val safeNum = if (d.isFinite()) v else 0
                        sb.append("""<c r="$ref"><v>$safeNum</v></c>""")
                    }
                    else -> sb.append("""<c r="$ref" t="inlineStr"><is><t>${escapeXml(v.toString())}</t></is></c>""")
                }
            }
            sb.append("""</row>""")
        }

        sb.append("""</sheetData>""")
        sb.append("""</worksheet>""")
        return sb.toString()
    }

    private fun isZipHeader(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

    private fun getDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return c.getString(idx) ?: ""
            }
        }
        return uri.lastPathSegment ?: ""
    }

    private fun parseXlsxTable(bytes: ByteArray): List<List<String>> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val sheetEntryName = entries.keys
            .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
            .sorted()
            .firstOrNull() ?: throw IllegalArgumentException("No worksheet found inside Excel file")
        val sheetBytes = entries[sheetEntryName] ?: return emptyList()

        return parseWorksheetXml(sheetBytes, sharedStrings)
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        var inSi = false
        var inT = false
        val sb = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "si" -> {
                        inSi = true
                        sb.setLength(0)
                    }
                    "t" -> if (inSi) inT = true
                }
                XmlPullParser.TEXT -> if (inSi && inT) sb.append(parser.text ?: "")
                XmlPullParser.END_TAG -> when (parser.name) {
                    "t" -> inT = false
                    "si" -> {
                        result.add(sb.toString())
                        inSi = false
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun parseWorksheetXml(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        var currentRow = mutableMapOf<Int, String>()
        var maxCol = 0
        var inRow = false
        var cellColIdx = -1
        var cellType = ""
        var inValue = false
        var inInlineText = false
        val textBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> {
                        inRow = true
                        currentRow = mutableMapOf()
                        maxCol = 0
                    }
                    "c" -> if (inRow) {
                        val ref = parser.getAttributeValue(null, "r") ?: ""
                        cellColIdx = colIndexFromRef(ref, currentRow.size)
                        if (cellColIdx > maxCol) maxCol = cellColIdx
                        cellType = parser.getAttributeValue(null, "t") ?: ""
                        textBuf.setLength(0)
                    }
                    "v" -> if (cellColIdx >= 0) {
                        inValue = true
                        textBuf.setLength(0)
                    }
                    "t" -> if (cellColIdx >= 0 && cellType == "inlineStr") {
                        inInlineText = true
                    }
                }
                XmlPullParser.TEXT -> if (inValue || inInlineText) textBuf.append(parser.text ?: "")
                XmlPullParser.END_TAG -> when (parser.name) {
                    "v" -> inValue = false
                    "t" -> inInlineText = false
                    "c" -> {
                        if (cellColIdx >= 0) {
                            val raw = textBuf.toString()
                            val decoded = if (cellType == "s") {
                                val idx = raw.trim().toIntOrNull()
                                if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else raw
                            } else raw
                            currentRow[cellColIdx] = decoded
                        }
                        cellColIdx = -1
                        cellType = ""
                    }
                    "row" -> {
                        val rowList = MutableList(maxCol + 1) { idx -> currentRow[idx] ?: "" }
                        rows.add(rowList)
                        inRow = false
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun colIndexFromRef(ref: String, fallback: Int): Int {
        val letters = ref.takeWhile { it.isLetter() }.uppercase()
        if (letters.isEmpty()) return fallback
        var col = 0
        for (ch in letters) {
            col = col * 26 + (ch.code - 'A'.code + 1)
        }
        return (col - 1).coerceAtLeast(0)
    }

    private fun parseCsvTable(csv: String): List<List<String>> {
        val clean = csv.removePrefix("\uFEFF")
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < clean.length) {
            val ch = clean[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < clean.length && clean[i + 1] == '"') {
                        cell.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cell.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(cell.toString())
                        cell.setLength(0)
                    }
                    '\r' -> {
                        if (i + 1 < clean.length && clean[i + 1] == '\n') i++
                        currentRow.add(cell.toString())
                        cell.setLength(0)
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow.add(cell.toString())
                        cell.setLength(0)
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    else -> cell.append(ch)
                }
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString())
            rows.add(currentRow.toList())
        }
        return rows
    }
}
