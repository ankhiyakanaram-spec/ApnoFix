package com.example

import com.example.data.local.BookingStatus
import com.example.export.ExcelReportExporter
import com.example.ui.screens.UnifiedReportEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

class ExcelReportExporterTest {

    @Test
    fun writeReportXlsx_producesValidOpenXmlWorkbook() {
        val entries = listOf(
            UnifiedReportEntry(
                uid = "tech_1",
                typeLabel = "Electrician",
                isSalon = false,
                workerKey = "tech_1",
                workerName = "Ramesh & Sons",
                customerName = "Suresh <Test>",
                customerPhone = "9829000001",
                customerAddress = "Ward 4, Nokhra",
                details = "MCB & Wiring",
                slotOrDate = "Today - Immediate",
                amountInr = 150,
                status = BookingStatus.DISPATCHED,
                createdAtMillis = 1700000000000L
            ),
            UnifiedReportEntry(
                uid = "salon_2",
                typeLabel = "Hair Salon",
                isSalon = true,
                workerKey = "salon_1",
                workerName = "Ankush Hair Stylist",
                customerName = "Vikram",
                customerPhone = "9829000002",
                customerAddress = "Main Market",
                details = "Cutting",
                slotOrDate = "2026-12-10 • 10:00 AM - 10:20 AM",
                amountInr = 60,
                status = BookingStatus.CANCELLED,
                createdAtMillis = 1700000010000L
            )
        )

        val baos = ByteArrayOutputStream()
        ExcelReportExporter.writeReportXlsx(baos, entries)
        val bytes = baos.toByteArray()
        assertTrue(bytes.isNotEmpty())

        val zipContents = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                zipContents[entry.name] = zis.readBytes()
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        assertEquals(
            setOf(
                "[Content_Types].xml",
                "_rels/.rels",
                "xl/workbook.xml",
                "xl/_rels/workbook.xml.rels",
                "xl/styles.xml",
                "xl/worksheets/sheet1.xml"
            ),
            zipContents.keys
        )

        // Verify every XML entry parses cleanly with strict XML parser
        val dbf = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        zipContents.values.forEach { xmlBytes ->
            dbf.newDocumentBuilder().parse(ByteArrayInputStream(xmlBytes))
        }

        val sheetText = zipContents.getValue("xl/worksheets/sheet1.xml").toString(Charsets.UTF_8)
        assertTrue(sheetText.contains("Ramesh &amp; Sons"))
        assertTrue(sheetText.contains("Suresh &lt;Test&gt;"))
        assertTrue(sheetText.contains("<v>150</v>"))
    }
}
