
package com.renpymanual
import kotlinx.coroutines.launch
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                TranslatorScreen(
                    onExtract = { uri ->
                        GameArchiveManager.extractRpyFiles(this, uri)
                    }
                )
            }
        }
    }
}

@Composable
fun TranslatorScreen(
    onExtract: suspend (Uri) -> Map<String, String>
) {

    var gameUri by remember { mutableStateOf<Uri?>(null) }
    var originalFiles by remember {
        mutableStateOf<Map<String, String>>(emptyMap())
    }
    var extractedTexts by remember {
        mutableStateOf<List<RenPyText>>(emptyList())
    }
    var status by remember { mutableStateOf("Hazırdır") }
    var loading by remember { mutableStateOf(false) }

    val context = androidx.compose.ui.platform.LocalContext.current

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
            loading = true
            status = "Excel yaradılır..."

            val currentTexts = extractedTexts

            if (currentTexts.isNotEmpty()) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use {
                        ExcelManager.createExcel(currentTexts, it)
                    }
                    status = "Excel uğurla yaradıldı!"
                } catch (e: Exception) {
                    status = "Excel xətası: ${e.message}"
                }
            }

            loading = false
        }
    }

    Scaffold { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            Text(
                "RenPy Manual Translator",
                style = MaterialTheme.typography.headlineSmall
            )

            Text("English → Turkish")

            HorizontalDivider()

            Button(
                onClick = {
                    gamePicker.launch(
                        arrayOf(
                            "application/zip",
                            "application/octet-stream"
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Oyun ZIP seç")
            }

            Button(
                enabled = gameUri != null && !loading,
                onClick = {
                    val selectedUri = gameUri ?: return@Button

                    loading = true
                    status = "Oyun analiz edilir..."

                    kotlinx.coroutines.MainScope().launch {
                        try {
                            val files = withContext(Dispatchers.IO) {
                                onExtract(selectedUri)
                            }

                            originalFiles = files

                            val texts = withContext(Dispatchers.Default) {
                                RenPyExtractor.extract(files)
                            }

                            extractedTexts = texts

                            status = "${files.size} fayl, ${texts.size} mətn tapıldı"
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

            Text("Tapılan mətn: ${extractedTexts.size}")

            Text("Vəziyyət: $status")
        }
    }
}
