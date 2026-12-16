package com.renpymanual

import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.apache.poi.ss.usermodel.WorkbookFactory
import java.io.InputStream
import java.io.OutputStream

object ExcelManager {

    fun createExcel(
        texts: List<RenPyText>,
        output: OutputStream
    ) {
        val workbook = XSSFWorkbook()
        val sheet = workbook.createSheet("Translations")

        val header = sheet.createRow(0)

        header.createCell(0).setCellValue("ID")
        header.createCell(1).setCellValue("Category")
        header.createCell(2).setCellValue("File")
        header.createCell(3).setCellValue("Line")
        header.createCell(4).setCellValue("Speaker")
        header.createCell(5).setCellValue("Original (EN)")
        header.createCell(6).setCellValue("Translation (TR)")

        for ((index, item) in texts.withIndex()) {

            val row = sheet.createRow(index + 1)

            row.createCell(0).setCellValue(item.id.toDouble())
            row.createCell(1).setCellValue(item.category)
            row.createCell(2).setCellValue(item.file)
            row.createCell(3).setCellValue(item.line.toDouble())
            row.createCell(4).setCellValue(item.speaker)
            row.createCell(5).setCellValue(item.original)
            row.createCell(6).setCellValue("")
        }

        sheet.setColumnWidth(0, 2500)
        sheet.setColumnWidth(1, 7000)
        sheet.setColumnWidth(2, 12000)
        sheet.setColumnWidth(3, 2500)
        sheet.setColumnWidth(4, 4500)
        sheet.setColumnWidth(5, 14000)
        sheet.setColumnWidth(6, 14000)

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

            val translationColumn = (0 until header.lastCellNum.toInt())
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

                val row = sheet.getRow(rowIndex) ?: continue

                val id = row.getCell(0)
                    ?.numericCellValue
                    ?.toInt()
                    ?: continue

                val translated = row.getCell(translationColumn)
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
