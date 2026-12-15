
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
        header.createCell(1).setCellValue("File")
        header.createCell(2).setCellValue("Line")
        header.createCell(3).setCellValue("Speaker")
        header.createCell(4).setCellValue("Original (EN)")
        header.createCell(5).setCellValue("Translation (TR)")

        for ((index, item) in texts.withIndex()) {

            val row = sheet.createRow(index + 1)

            row.createCell(0).setCellValue(item.id.toDouble())
            row.createCell(1).setCellValue(item.file)
            row.createCell(2).setCellValue(item.line.toDouble())
            row.createCell(3).setCellValue(item.speaker)
            row.createCell(4).setCellValue(item.original)
            row.createCell(5).setCellValue("")
        }

        for (i in 0..5) {
            sheet.setColumnWidth(i, 6000)
        }

        workbook.write(output)
        workbook.close()
    }

    fun readTranslations(
        input: InputStream
    ): Map<Int, String> {

        val translations = mutableMapOf<Int, String>()

        val workbook = WorkbookFactory.create(input)
        val sheet = workbook.getSheet("Translations")
            ?: workbook.getSheetAt(0)

        for (rowIndex in 1..sheet.lastRowNum) {

            val row = sheet.getRow(rowIndex) ?: continue

            val id = row.getCell(0)
                ?.numericCellValue
                ?.toInt()
                ?: continue

            val translated = row.getCell(5)
                ?.toString()
                ?.trim()
                .orEmpty()

            if (translated.isNotEmpty()) {
                translations[id] = translated
            }
        }

        workbook.close()

        return translations
    }
}
