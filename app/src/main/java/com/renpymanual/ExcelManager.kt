
package com.renpymanual

import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.apache.poi.ss.usermodel.*
import org.apache.poi.ss.util.CellRangeAddress
import java.io.InputStream
import java.io.OutputStream

object ExcelManager {

    fun createExcel(
        texts: List<RenPyText>,
        output: OutputStream
    ) {
        val workbook = XSSFWorkbook()
        val sheet = workbook.createSheet("Translations")

        val headerStyle = workbook.createCellStyle()
        headerStyle.fillForegroundColor =
            IndexedColors.DARK_BLUE.index
        headerStyle.fillPattern =
            FillPatternType.SOLID_FOREGROUND
        headerStyle.alignment =
            HorizontalAlignment.CENTER
        headerStyle.verticalAlignment =
            VerticalAlignment.CENTER
        headerStyle.wrapText = true

        val headerFont = workbook.createFont()
        headerFont.bold = true
        headerFont.color = IndexedColors.WHITE.index
        headerFont.fontHeightInPoints = 11
        headerStyle.setFont(headerFont)

        val textStyle = workbook.createCellStyle()
        textStyle.wrapText = true
        textStyle.verticalAlignment =
            VerticalAlignment.TOP

        val numberStyle = workbook.createCellStyle()
        numberStyle.alignment =
            HorizontalAlignment.CENTER
        numberStyle.verticalAlignment =
            VerticalAlignment.CENTER

        val headers = listOf(
            "ID",
            "Category",
            "File",
            "Line",
            "Speaker",
            "Original (EN)",
            "Translation (TR)"
        )

        val header = sheet.createRow(0)
        header.heightInPoints = 30f

        headers.forEachIndexed { index, title ->
            val cell = header.createCell(index)
            cell.setCellValue(title)
            cell.cellStyle = headerStyle
        }

        for ((index, item) in texts.withIndex()) {
            val row = sheet.createRow(index + 1)
            row.heightInPoints = 45f

            val values = listOf(
                item.id.toString(),
                item.category,
                item.file,
                item.line.toString(),
                item.speaker,
                item.original,
                ""
            )

            values.forEachIndexed { column, value ->
                val cell = row.createCell(column)
                cell.setCellValue(value)

                cell.cellStyle = if (
                    column == 0 || column == 3
                ) numberStyle else textStyle
            }
        }

        sheet.setColumnWidth(0, 2500)
        sheet.setColumnWidth(1, 6500)
        sheet.setColumnWidth(2, 10000)
        sheet.setColumnWidth(3, 2500)
        sheet.setColumnWidth(4, 4500)
        sheet.setColumnWidth(5, 16000)
        sheet.setColumnWidth(6, 16000)

        sheet.createFreezePane(0, 1)

        if (texts.isNotEmpty()) {
            sheet.setAutoFilter(
                CellRangeAddress(0, texts.size, 0, 6)
            )
        }

        workbook.write(output)
        workbook.close()
    }

    fun readTranslations(
        input: InputStream
    ): Map<Int, String> {

        val translations = mutableMapOf<Int, String>()
        val workbook = WorkbookFactory.create(input)

        try {
            val sheet = workbook.getSheet("Translations")
                ?: workbook.getSheetAt(0)

            val header = sheet.getRow(0)
                ?: throw Exception("Excel başlıq sətri tapılmadı.")

            val columnCount = header.lastCellNum.toInt()

            val translationColumn =
                (0 until columnCount).firstOrNull { column ->
                    header.getCell(column)
                        ?.toString()
                        ?.trim()
                        ?.equals(
                            "Translation (TR)",
                            ignoreCase = true
                        ) == true
                } ?: throw Exception(
                    "Translation (TR) sütunu tapılmadı."
                )

            for (rowIndex in 1..sheet.lastRowNum) {
                val row = sheet.getRow(rowIndex) ?: continue
                val idCell = row.getCell(0) ?: continue

                val id = idCell.toString()
                    .trim()
                    .toDoubleOrNull()
                    ?.toInt()
                    ?: continue

                val translated = row
                    .getCell(translationColumn)
                    ?.toString()
                    ?.trim()
                    .orEmpty()

                if (translated.isNotEmpty()) {
                    translations[id] = translated
                }
            }

        } finally {
            workbook.close()
        }

        return translations
    }
}
