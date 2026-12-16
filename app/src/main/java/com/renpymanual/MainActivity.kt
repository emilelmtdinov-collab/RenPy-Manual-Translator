package com.renpymanual

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

// =====================================================
// RENPY TEXT MODEL
// =====================================================

data class RenPyText(
    val id: Int,
    val file: String,
    val line: Int,
    val original: String,
    val speaker: String = "",
    val category: String = "Oyun menyuları"
)

// =====================================================
// MAIN ACTIVITY
// =====================================================

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                TranslatorScreen()
            }
        }
    }
}

// =====================================================
// PYTHON ANALYZER
// =====================================================

private fun analyzeWithPython(
    context: Context,
    files: Map<String, String>
): List<RenPyText> {

    if (!Python.isStarted()) {
        Python.start(AndroidPlatform(context))
    }

    val inputFolder = File(
        context.cacheDir,
        "python_analyzer_input"
    )

    if (inputFolder.exists()) {
        inputFolder.deleteRecursively()
    }

    inputFolder.mkdirs()

    for ((relativePath, content) in files) {

        val outputFile = File(inputFolder, relativePath)

        val canonicalRoot = inputFolder.canonicalFile
        val canonicalFile = outputFile.canonicalFile

        if (!canonicalFile.toPath().startsWith(canonicalRoot.toPath())) {
            continue
        }

        outputFile.parentFile?.mkdirs()

        outputFile.writeText(
            content,
            Charsets.UTF_8
        )
    }

    val jsonFile = File(
        context.cacheDir,
        "translation_data.json"
    )

    if (jsonFile.exists()) {
        jsonFile.delete()
    }

    val python = Python.getInstance()
    val module = python.getModule("rpy_analyzer")

    module.callAttr(
        "analyze_folder",
        inputFolder.absolutePath,
        jsonFile.absolutePath
    )

    if (!jsonFile.exists()) {
        throw Exception("Python JSON fayli yaratmadi.")
    }

    val json = JSONObject(
        jsonFile.readText(Charsets.UTF_8)
    )

    val array = json.getJSONArray("translations")
    val result = mutableListOf<RenPyText>()

    for (i in 0 until array.length()) {

        val item = array.getJSONObject(i)

        result.add(
            RenPyText(
                id = item.getInt("id"),
                file = item.getString("file"),
                line = item.getInt("line"),
                original = item.getString("original"),
                speaker = item.optString("speaker", ""),
                category = item.optString(
                    "category",
                    "Oyun menyuları"
                )
            )
        )
    }

    return result
}

// =====================================================
// RPYC DECOMPILER
// =====================================================

private fun decompileRpyc(
    context: Context,
    inputFolder: File
): Pair<String, Map<String, String>> {

    if (!Python.isStarted()) {
        Python.start(AndroidPlatform(context))
    }

    val outputFolder = File(
        context.cacheDir,
        "renpy_decompiled"
    )

    if (outputFolder.exists()) {
        outputFolder.deleteRecursively()
    }

    outputFolder.mkdirs()

    val python = Python.getInstance()
    val module = python.getModule("renpy_tools_py")

    val result = module.callAttr(
        "decompile_folder",
        inputFolder.absolutePath,
        outputFolder.absolutePath
    ).toString()

    if (result.startsWith("DEKOMPİLYASİYA XƏTASI")) {
        throw Exception(result)
    }

    val files = mutableMapOf<String, String>()

    outputFolder.walkTopDown()
        .filter {
            it.isFile && it.extension.equals("rpy", true)
        }
        .forEach { file ->

            val relativePath = file.relativeTo(outputFolder)
                .invariantSeparatorsPath

            files[relativePath] = file.readText(
                Charsets.UTF_8
            )
        }

    if (files.isEmpty()) {
        throw Exception(
            "Dekom­pilyasiya tamamlandı, amma .rpy faylı tapılmadı.\n$result"
        )
    }

    return Pair(result, files)
}

// =====================================================
// MAIN TRANSLATOR SCREEN
// =====================================================

@Composable
fun TranslatorScreen() {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var gameUri by remember {
        mutableStateOf<Uri?>(null)
    }

    var gameRootDir by remember {
        mutableStateOf<File?>(null)
    }

    var originalFiles by remember {
        mutableStateOf<Map<String, String>>(emptyMap())
    }

    var extractedTexts by remember {
        mutableStateOf<List<RenPyText>>(emptyList())
    }

    var translations by remember {
        mutableStateOf<Map<Int, String>>(emptyMap())
    }

    var status by remember {
        mutableStateOf("Hazırdır")
    }

    var loading by remember {
        mutableStateOf(false)
    }

    // GAME PICKER

    val gamePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->

        gameUri = uri

        status = if (uri != null) {
            "Oyun seçildi"
        } else {
            "Oyun seçilmədi"
        }
    }

    // EXCEL EXPORT

    val excelSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->

        if (uri != null) {
            scope.launch {
                try {
                    loading = true

                    withContext(Dispatchers.IO) {
                        context.contentResolver
                            .openOutputStream(uri)?.use {

                                ExcelManager.createExcel(
                                    extractedTexts,
                                    it
                                )

                            } ?: throw Exception(
                            "Excel yaradıla bilmədi."
                        )
                    }

                    status = "Excel yaradıldı!"

                } catch (e: Exception) {

                    status = "Excel xətası: ${e.message}"

                } finally {
                    loading = false
                }
            }
        }
    }

    // EXCEL IMPORT

    val excelPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->

        if (uri != null) {
            scope.launch {
                try {
                    loading = true

                    val result = withContext(Dispatchers.IO) {

                        context.contentResolver
                            .openInputStream(uri)?.use {

                                ExcelManager.readTranslations(it)

                            } ?: throw Exception(
                            "Excel açıla bilmədi."
                        )
                    }

                    translations = result
                    status = "${result.size} tərcümə oxundu."

                } catch (e: Exception) {

                    status = "Excel xətası: ${e.message}"

                } finally {
                    loading = false
                }
            }
        }
    }

    // ZIP EXPORT

    val zipSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(
            "application/zip"
        )
    ) { uri ->

        if (uri != null) {
            scope.launch {
                try {
                    loading = true
                    status = "Tərcümələr oyuna tətbiq edilir..."

                    val root = gameRootDir
                        ?: throw Exception(
                            "Əvvəlcə oyun seçilməlidir."
                        )

                    val translatedFiles = withContext(
                        Dispatchers.Default
                    ) {

                        RenPyImporter.applyTranslations(
                            originalFiles,
                            extractedTexts,
                            translations
                        )
                    }

                    withContext(Dispatchers.IO) {

                        context.contentResolver
                            .openOutputStream(uri)?.use {

                                GameArchiveWriter.createTranslatedZip(
                                    root,
                                    translatedFiles,
                                    it
                                )

                            } ?: throw Exception(
                            "ZIP yaradıla bilmədi."
                        )
                    }

                    status = "Tərcümə olunmuş ZIP yaradıldı!"

                } catch (e: Exception) {

                    status = "ZIP xətası: ${e.message}"

                } finally {
                    loading = false
                }
            }
        }
    }

    // USER INTERFACE

    Scaffold { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),

            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            Text(
                "RenPy Manual Translator",
                style = MaterialTheme.typography.headlineSmall
            )

            Text("English → Turkish")

            HorizontalDivider()

            // SELECT GAME

            Button(
                enabled = !loading,

                onClick = {
                    gamePicker.launch(
                        arrayOf(
                            "application/vnd.android.package-archive",
                            "application/zip",
                            "application/octet-stream"
                        )
                    )
                },

                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Oyun APK / ZIP seç")
            }

            // EXTRACT TEXTS

            Button(
                enabled = gameUri != null && !loading,

                onClick = {

                    val uri = gameUri ?: return@Button

                    scope.launch {
                        try {
                            loading = true
                            status = "Oyun arxivdən çıxarılır..."

                            val game = withContext(Dispatchers.IO) {

                                GameArchiveManager.extractGame(
                                    context,
                                    uri
                                )
                            }

                            val allFiles = game.rpyFiles.toMutableMap()

                            if (game.rpycFiles.isNotEmpty()) {

                                status = ".rpyc faylları dekompilyasiya edilir..."

                                val decompiled = withContext(
                                    Dispatchers.IO
                                ) {

                                    decompileRpyc(
                                        context,
                                        game.rootDir
                                    )
                                }

                                allFiles.putAll(decompiled.second)

                                status = decompiled.first
                            }

                            if (allFiles.isEmpty()) {
                                throw Exception(
                                    "Oyunda oxuna bilən .rpy faylı tapılmadı."
                                )
                            }

                            status = "Ren'Py mətnləri analiz edilir..."

                            val texts = withContext(
                                Dispatchers.IO
                            ) {

                                analyzeWithPython(
                                    context,
                                    allFiles
                                )
                            }

                            gameRootDir = game.rootDir
                            originalFiles = allFiles
                            extractedTexts = texts
                            translations = emptyMap()

                            status =
                                "${texts.size} mətn tapıldı. " +
                                ".rpyc faylları: ${game.rpycFiles.size}"

                        } catch (e: Exception) {

                            status = "Xəta: ${e.message}"

                        } finally {
                            loading = false
                        }
                    }
                },

                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Mətnləri çıxart")
            }

            // CREATE EXCEL

            Button(
                enabled = extractedTexts.isNotEmpty() && !loading,

                onClick = {
                    excelSaver.launch(
                        "RenPy_Translations.xlsx"
                    )
                },

                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Excel yarat")
            }

            // IMPORT TRANSLATIONS

            Button(
                enabled = !loading,

                onClick = {
                    excelPicker.launch(
                        arrayOf(
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        )
                    )
                },

                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Tərcümə Excel-ini seç")
            }

            // CREATE TRANSLATED ZIP

            Button(
                enabled = gameRootDir != null &&
                        translations.isNotEmpty() &&
                        !loading,

                onClick = {
                    zipSaver.launch(
                        "RenPy_Translated_Game.zip"
                    )
                },

                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Tərcümə olunmuş oyunu ZIP saxla")
            }

            HorizontalDivider()

            Text(
                "Tapılan mətn: ${extractedTexts.size}"
            )

            Text(
                "Tərcümə olunan mətn: ${translations.size}"
            )

            if (loading) {
                CircularProgressIndicator()
            }

            Text("Vəziyyət: $status")
        }
    }
}
