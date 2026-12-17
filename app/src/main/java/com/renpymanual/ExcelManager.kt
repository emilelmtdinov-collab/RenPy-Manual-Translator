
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

        // Başlıq stili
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

        // Mətn stili
        val textStyle = workbook.createCellStyle()
        textStyle.wrapText = true
        textStyle.verticalAlignment =
            VerticalAlignment.TOP

        // ID və rəqəm stili
        val numberStyle = workbook.createCellStyle()
        numberStyle.alignment =
            HorizontalAlignment.CENTER
        numberStyle.verticalAlignment =
            VerticalAlignment.CENTER

        // Başlıq sətri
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

        // Məlumatlar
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
                ) {
                    numberStyle
                } else {
                    textStyle
                }
            }
        }

        // Sütun enləri
        sheet.setColumnWidth(0, 2500)
        sheet.setColumnWidth(1, 6500)
        sheet.setColumnWidth(2, 10000)
        sheet.setColumnWidth(3, 2500)
        sheet.setColumnWidth(4, 4500)
        sheet.setColumnWidth(5, 16000)
        sheet.setColumnWidth(6, 16000)

        // İlk sətri sabit saxla
        sheet.createFreezePane(0, 1)

        // Filtr düymələri
        if (texts.isNotEmpty()) {
            sheet.setAutoFilter(
                CellRangeAddress(
                    0,
                    texts.size,
                    0,
                    6
                )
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

        val translationColumn =
            (0 until header.lastCellNum.toInt())
                .firstOrNull { column ->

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

            val row = sheet.getRow(rowIndex)
                ?: continue

            val idCell = row.getCell(0)
                ?: continue

            // ID-ni həm mətn, həm rəqəm kimi oxu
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


        val translations = mutableMapOf<Int, String>()

        val workbook = WorkbookFactory.create(input)

        try {
            val sheet = workbook.getSheet("Translations")
                ?: workbook.getSheetAt(0)

            val header = sheet.getRow(0)
                ?: throw Exception(
                    "Excel başlıq sətri tapılmadı."
                )

            val translationColumn =
                (0 until header.lastCellNum.toInt())
                    .firstOrNull { column ->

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

                val row = sheet.getRow(rowIndex)
                    ?: continue

                val idCell = row.getCell(0)
                    ?: continue

                val id = try {
                    idCell.numericCellValue.toInt()
                } catch (e: Exception) {
                    continue
                }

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
