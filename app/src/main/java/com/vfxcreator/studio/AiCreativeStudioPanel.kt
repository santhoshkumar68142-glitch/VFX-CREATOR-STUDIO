package com.vfxcreator.studio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

@Composable
fun AiCreativeStudioPanel() {
    val context = LocalContext.current
    var recognizedText by remember { mutableStateOf("Choose an image to extract visible text using on-device ML Kit.") }
    var busy by remember { mutableStateOf(false) }
    val recognizer = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    DisposableEffect(recognizer) {
        onDispose { recognizer.close() }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            busy = true
            recognizedText = "Reading image text..."
            try {
                val image = InputImage.fromFilePath(context, uri)
                recognizer.process(image)
                    .addOnSuccessListener { result ->
                        recognizedText = result.text.ifBlank { "No readable text was found in this image." }
                        busy = false
                    }
                    .addOnFailureListener { error ->
                        recognizedText = "Text recognition failed: ${error.localizedMessage ?: "unknown error"}"
                        busy = false
                    }
            } catch (error: Exception) {
                recognizedText = "Could not open image: ${error.localizedMessage ?: "unknown error"}"
                busy = false
            }
        }
    }

    Surface(color = Color(0xFF111827), shape = RoundedCornerShape(12.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text("ON-DEVICE AI • TEXT RECOGNITION", color = Color.White, fontSize = 11.sp)
            Text(
                "Uses the bundled Latin ML Kit model on the selected image. No API key or cloud upload is required for this OCR task.",
                color = Color(0xFFA7A4B8),
                fontSize = 10.sp
            )
            Button(
                onClick = {
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (busy) "ANALYZING IMAGE..." else "SELECT IMAGE & EXTRACT TEXT") }
            Column(
                Modifier.fillMaxWidth().heightIn(min = 80.dp, max = 260.dp)
                    .background(Color(0xFF20283A), RoundedCornerShape(8.dp)).padding(10.dp)
            ) {
                Text(recognizedText, color = Color(0xFFF4F2FF), fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = { recognizedText = "Choose an image to extract visible text using on-device ML Kit." },
                modifier = Modifier.fillMaxWidth()
            ) { Text("CLEAR RESULT") }
        }
    }
}
