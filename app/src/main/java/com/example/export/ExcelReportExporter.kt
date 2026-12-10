package com.example.export

import com.example.data.local.BookingStatus
import com.example.ui.screens.UnifiedReportEntry
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ExcelReportExporter {

    fun suggestedFileName(): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date())
        return "ApnoFix_Report_$stamp.xlsx"
    }

    fun writeReportXlsx(
        outputStream: OutputStream,
        entries: List<UnifiedReportEntry>
    ) {
        val dateFmt = SimpleDateFormat("dd-MMM-yyyy hh:mm a", Locale.US)
        val totalRevenue = entries.filter { it.status != BookingStatus.CANCELLED }.sumOf { it.amountInr }

        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
            append("<cols>")
            val widths = listOf(14, 16, 26, 22, 16, 30, 32, 24, 14, 14, 22)
            widths.forEachIndexed { idx, w ->
                val c = idx + 1
                append("""<col min="$c" max="$c" width="$w" customWidth="1"/>""")
            }
            append("</cols>")
            append("<sheetData>")

            // Header row (row 1, bold style s="1")
            val headers = listOf(
                "Booking ID",
                "Category",
                "Worker / Salon",
                "Customer Name",
                "Customer Mobile",
                "Customer Address",
                "Work / Services",
                "Date / Slot",
                "Amount (Rs.)",
                "Status",
                "Created At"
            )
            append("""<row r="1">""")
            headers.forEachIndexed { colIdx, title ->
                append(inlineStrCell(colIdx, 1, title, styleIndex = 1))
            }
            append("</row>")

            // Data rows
            entries.forEachIndexed { idx, entry ->
                val rowNum = idx + 2
                val createdLabel = dateFmt.format(Date(entry.createdAtMillis))
                append("""<row r="$rowNum">""")
                append(inlineStrCell(0, rowNum, entry.uid))
                append(inlineStrCell(1, rowNum, entry.typeLabel))
                append(inlineStrCell(2, rowNum, entry.workerName))
                append(inlineStrCell(3, rowNum, entry.customerName))
                append(inlineStrCell(4, rowNum, entry.customerPhone))
                append(inlineStrCell(5, rowNum, entry.customerAddress))
                append(inlineStrCell(6, rowNum, entry.details))
                append(inlineStrCell(7, rowNum, entry.slotOrDate))
                append(numberCell(8, rowNum, entry.amountInr))
                append(inlineStrCell(9, rowNum, entry.status.label))
                append(inlineStrCell(10, rowNum, createdLabel))
                append("</row>")
            }

            // Summary row
            val summaryRow = entries.size + 2
            append("""<row r="$summaryRow">""")
            append(inlineStrCell(0, summaryRow, "TOTAL", styleIndex = 1))
            append(inlineStrCell(1, summaryRow, "${entries.size} Bookings", styleIndex = 1))
            append(numberCell(8, summaryRow, totalRevenue, styleIndex = 1))
            append("</row>")

            append("</sheetData>")
            append("</worksheet>")
        }

        ZipOutputStream(outputStream).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", CONTENT_TYPES_XML)
            writeZipEntry(zip, "_rels/.rels", ROOT_RELS_XML)
            writeZipEntry(zip, "xl/workbook.xml", WORKBOOK_XML)
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", WORKBOOK_RELS_XML)
            writeZipEntry(zip, "xl/styles.xml", STYLES_XML)
            writeZipEntry(zip, "xl/worksheets/sheet1.xml", sheetXml)
        }
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun colLetter(colIndex: Int): String {
        var idx = colIndex
        val sb = StringBuilder()
        while (idx >= 0) {
            sb.append(('A'.code + (idx % 26)).toChar())
            idx = (idx / 26) - 1
        }
        return sb.reverse().toString()
    }

    private fun inlineStrCell(
        colIndex: Int,
        rowNum: Int,
        value: String,
        styleIndex: Int = 0
    ): String {
        val ref = "${colLetter(colIndex)}$rowNum"
        val styleAttr = if (styleIndex > 0) """ s="$styleIndex"""" else ""
        return """<c r="$ref" t="inlineStr"$styleAttr><is><t xml:space="preserve">${escapeXml(value)}</t></is></c>"""
    }

    private fun numberCell(
        colIndex: Int,
        rowNum: Int,
        value: Int,
        styleIndex: Int = 0
    ): String {
        val ref = "${colLetter(colIndex)}$rowNum"
        val styleAttr = if (styleIndex > 0) """ s="$styleIndex"""" else ""
        return """<c r="$ref"$styleAttr><v>$value</v></c>"""
    }

    private fun escapeXml(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> {
                    if (ch.code >= 0x20 || ch == '\t' || ch == '\n' || ch == '\r') {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }

    private const val CONTENT_TYPES_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""" +
            """<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""" +
            """<Default Extension="xml" ContentType="application/xml"/>""" +
            """<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""" +
            """<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""" +
            """<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""" +
            """</Types>"""

    private const val ROOT_RELS_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private const val WORKBOOK_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""" +
            """<sheets><sheet name="ApnoFix Report" sheetId="1" r:id="rId1"/></sheets>""" +
            """</workbook>"""

    private const val WORKBOOK_RELS_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>""" +
            """<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""" +
            """</Relationships>"""

    private const val STYLES_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
            """<fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts>""" +
            """<fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills>""" +
            """<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>""" +
            """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
            """<cellXfs count="2"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/></cellXfs>""" +
            """</styleSheet>"""
}
