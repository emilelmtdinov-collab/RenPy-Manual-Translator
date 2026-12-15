
package com.renpymanual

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

    var gameName by remember { mutableStateOf("Oyun seçilməyib") }
    var status by remember { mutableStateOf("Hazırdır") }

    val gamePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            gameName = uri.lastPathSegment ?: "Oyun seçildi"
            status = "Oyun faylı seçildi"
        }
    }

    val excelPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            status = "Excel faylı seçildi"
        }
    }

    val excelSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        if (uri != null) {
            status = "Excel faylı üçün yer seçildi"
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
                text = "RenPy Manual Translator",
                style = MaterialTheme.typography.headlineSmall
            )

            Text(
                text = "English → Turkish",
                style = MaterialTheme.typography.titleMedium
            )

            HorizontalDivider()

            Text("1. Ren'Py oyunu")

            Button(
                onClick = {
                    gamePicker.launch(
                        arrayOf(
                            "application/zip",
                            "application/vnd.android.package-archive",
                            "application/octet-stream"
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Oyun seç")
            }

            Text(gameName)

            HorizontalDivider()

            Text("2. Mətnləri çıxart")

            Button(
                onClick = {
                    status = "Mətn çıxarma modulu hazırlanır"
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Mətnləri çıxart")
            }

            HorizontalDivider()

            Text("3. Tərcümə Excel faylı")

            Button(
                onClick = {
                    excelSaver.launch("RenPy_Translations.xlsx")
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Excel yarat")
            }

            Button(
                onClick = {
                    excelPicker.launch(
                        arrayOf(
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Tərcümə olunmuş Excel-i seç")
            }

            HorizontalDivider()

            Text("4. Oyuna yerləşdir")

            Button(
                onClick = {
                    status = "Tərcümələrin yerləşdirilməsi modulu hazırlanır"
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Tərcümələri oyuna yerləşdir")
            }

            HorizontalDivider()

            Text("Vəziyyət: $status")
        }
    }
}
