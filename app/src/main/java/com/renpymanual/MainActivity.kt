
package com.renpymanual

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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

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

@Composable
fun TranslatorScreen() {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var gameUri by remember { mutableStateOf<Uri?>(null) }
    var gameRootDir by remember { mutableStateOf<File?>(null) }

    var originalFiles by remember {
        mutableStateOf<Map<String, String>>(emptyMap())
    }

    var extractedTexts by remember {
        mutableStateOf<List<RenPyText>>(emptyList())
    }

    var translations by remember {
        mutableStateOf<Map<Int, String>>(emptyMap())
    }

    var status by remember { mutableStateOf("Hazırdır") }
    var loading by remember { mutableStateOf(false) }

    val gamePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        gameUri = uri
        status = if (uri != null) "Oyun seçildi" else "Oyun seçilmədi"
    }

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
                        context.contentResolver.openOutputStream(uri)?.use {
                            ExcelManager.createExcel(extractedTexts, it)
                        } ?: throw Exception("Excel yaradıla bilmədi.")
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

    val excelPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    loading = true

                    val result = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use {
                            ExcelManager.readTranslations(it)
                        } ?: throw Exception("Excel açıla bilmədi.")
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

    val zipSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->

        if (uri != null) {

            scope.launch {
                try {
                    loading = true
                    status = "Tərcümələr oyuna tətbiq edilir..."

                    val root = gameRootDir
                        ?: throw Exception("Əvvəlcə oyun seçilməlidir.")

                    val translatedFiles = withContext(Dispatchers.Default) {
                        RenPyImporter.applyTranslations(
                            originalFiles,
                            extractedTexts,
                            translations
                        )
                    }

                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use {
                            GameArchiveWriter.createTranslatedZip(
                                root,
                                translatedFiles,
                                it
                            )
                        } ?: throw Exception("ZIP yaradıla bilmədi.")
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

            Button(
                enabled = !loading,
                onClick = {
                    gamePicker.launch(
                        arrayOf("application/zip", "application/octet-stream")
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Oyun ZIP seç")
            }

            Button(
                enabled = gameUri != null && !loading,
                onClick = {
                    val uri = gameUri ?: return@Button

                    scope.launch {
                        try {
                            loading = true
                            status = "Oyun arxivdən çıxarılır..."

                            val game = withContext(Dispatchers.IO) {
                                GameArchiveManager.extractGame(context, uri)
                            }

                            val texts = withContext(Dispatchers.Default) {
                                RenPyExtractor.extract(game.rpyFiles)
                            }

                            gameRootDir = game.rootDir
                            originalFiles = game.rpyFiles
                            extractedTexts = texts
                            translations = emptyMap()

                            status = "${texts.size} mətn tapıldı."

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

            Button(
                enabled = extractedTexts.isNotEmpty() && !loading,
                onClick = {
                    excelSaver.launch("RenPy_Translations.xlsx")
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Excel yarat")
            }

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

            Button(
                enabled = gameRootDir != null &&
                        translations.isNotEmpty() &&
                        !loading,
                onClick = {
                    zipSaver.launch("RenPy_Translated_Game.zip")
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Tərcümə olunmuş oyunu ZIP saxla")
            }

            HorizontalDivider()

            Text("Tapılan mətn: ${extractedTexts.size}")
            Text("Tərcümə olunan mətn: ${translations.size}")

            if (loading) {
                CircularProgressIndicator()
            }

            Text("Vəziyyət: $status")
        }
    }
}
