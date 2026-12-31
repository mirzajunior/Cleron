package com.skincode.ggufstudio

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF0B1120),
                    surface = Color(0xFF111827),
                    primary = Color(0xFF10B981),
                    onPrimary = Color.White,
                    onBackground = Color(0xFFF1F5F9),
                    onSurface = Color(0xFFF1F5F9)
                )
            ) {
                ImageToSkinScreen()
            }
        }
    }
}

@Composable
private fun ImageToSkinScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mem = remember { GgufEngine.getMemoryInfo(context) }

    var refBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var skinBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var framing by remember { mutableStateOf(FramingMode.FULL_BODY) }
    var eyeStyle by remember { mutableStateOf(EyeStyle.SLEEPY) }
    var isAlex by remember { mutableStateOf(false) }

    var qwenJson by remember { mutableStateOf("""{"skin":"#F2E1D7","hair":"#BFC4CC","top":"#18191E","pants":"#22242B","shoes":"#F1F5F9","accent":"#E5E7EB","hair_style":"cat","eye_style":"sleepy","short_sleeve":false,"model":"steve"}""") }
    var selectedGgufPath by remember { mutableStateOf<String?>(null) }
    var ggufInfo by remember { mutableStateOf("Opsional: belum ada file .gguf dimuat.") }
    var busy by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Pilih foto karakter untuk langsung diubah menjadi skin Minecraft 64×64.") }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val bmp = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }
            if (bmp != null) {
                refBitmap = bmp
                val out = withContext(Dispatchers.Default) {
                    ImageToSkinConverter.convert(bmp, framing, eyeStyle)
                }
                skinBitmap = out
                statusText = "Foto dimuat (${bmp.width}×${bmp.height}) → Skin 64×64 siap disimpan!"
            } else {
                statusText = "Gagal membaca gambar. Coba file PNG atau JPG."
            }
        }
    }

    val ggufPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            try {
                var fileName = "model.gguf"
                context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && c.moveToFirst()) fileName = c.getString(idx) ?: fileName
                }
                statusText = "Menyalin $fileName (streaming 1 MB buffer)..."
                val dest = GgufEngine.importGgufStreaming(context, uri, fileName) { copied ->
                    statusText = "Menyalin $fileName: ${copied / (1024L * 1024L)} MB..."
                }
                selectedGgufPath = dest.absolutePath
                val inspect = withContext(Dispatchers.IO) { GgufEngine.nativeInspectGguf(dest.absolutePath) }
                ggufInfo = "$fileName (${dest.length() / (1024L * 1024L)} MB)
$inspect"
                statusText = "File GGUF siap."
            } catch (e: Exception) {
                statusText = "Gagal import GGUF: ${e.message}"
            } finally {
                busy = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Image → Skin Studio", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text(
            "RAM: ${mem.totalRamMb} MB total / ${mem.availRamMb} MB bebas • Loader GGUF ~2 GB siap",
            fontSize = 11.sp,
            color = Color(0xFF94A3B8)
        )

        // Photo Input & 64x64 Skin Preview Side-by-Side
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("1. Foto Referensi & Hasil UV 64×64", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(140.dp)
                            .background(Color(0xFF0F172A), RoundedCornerShape(10.dp))
                            .border(1.dp, Color(0xFF334155), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        val rb = refBitmap
                        if (rb != null) {
                            Image(
                                bitmap = rb.asImageBitmap(),
                                contentDescription = "Foto referensi",
                                modifier = Modifier.fillMaxSize().padding(4.dp),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            Text("Belum ada foto", fontSize = 11.sp, color = Color(0xFF64748B))
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(140.dp)
                            .background(Color(0xFF0F172A), RoundedCornerShape(10.dp))
                            .border(1.dp, Color(0xFF10B981), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        val sb = skinBitmap
                        if (sb != null) {
                            Image(
                                bitmap = sb.asImageBitmap(),
                                contentDescription = "Hasil UV Skin 64x64",
                                modifier = Modifier.fillMaxSize().padding(4.dp),
                                contentScale = ContentScale.Fit,
                                filterQuality = FilterQuality.None
                            )
                        } else {
                            Text("Skin 64×64", fontSize = 11.sp, color = Color(0xFF64748B))
                        }
                    }
                }
                Button(
                    onClick = { imagePicker.launch("image/*") },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Pilih Foto dari Galeri")
                }
            }
        }

        // Conversion Options
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("2. Pengaturan Image → Skin", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FramingMode.entries.forEach { m ->
                        FilterChip(
                            selected = framing == m,
                            onClick = { framing = m },
                            label = { Text(m.label, fontSize = 11.sp) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EyeStyle.entries.forEach { e ->
                        FilterChip(
                            selected = eyeStyle == e,
                            onClick = { eyeStyle = e },
                            label = { Text(e.label, fontSize = 11.sp) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !isAlex, onClick = { isAlex = false }, label = { Text("Steve 4px") })
                    FilterChip(selected = isAlex, onClick = { isAlex = true }, label = { Text("Alex 3px") })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val rb = refBitmap
                            if (rb == null) {
                                statusText = "Pilih foto dari galeri dulu."
                                return@Button
                            }
                            scope.launch {
                                busy = true
                                skinBitmap = withContext(Dispatchers.Default) {
                                    ImageToSkinConverter.convert(rb, framing, eyeStyle)
                                }
                                statusText = "Skin 64×64 (${if (isAlex) "Alex 3px" else "Steve 4px"}) berhasil dibuat!"
                                busy = false
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Ubah Jadi Skin")
                    }
                    OutlinedButton(
                        onClick = {
                            val sb = skinBitmap
                            if (sb == null) {
                                statusText = "Belum ada skin untuk disimpan."
                                return@OutlinedButton
                            }
                            scope.launch {
                                try {
                                    val msg = withContext(Dispatchers.IO) {
                                        val name = "skin_${System.currentTimeMillis()}.png"
                                        ImageToSkinConverter.saveSkinToGallery(context, sb, name)
                                    }
                                    statusText = msg
                                } catch (e: Exception) {
                                    statusText = "Gagal simpan: ${e.message}"
                                }
                            }
                        },
                        enabled = skinBitmap != null && !busy
                    ) {
                        Text("Simpan PNG")
                    }
                }
            }
        }

        // Qwen3-0.6B-Visual (BF16 + mmproj) JSON → Skin Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("3. Parser JSON Qwen3-0.6B-Visual (BF16)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text(
                    "Paste JSON hasil analisis foto dari Qwen3-0.6B-Visual-BF16.gguf + mmproj-F16.gguf:",
                    fontSize = 10.5.sp,
                    color = Color(0xFF94A3B8)
                )
                OutlinedTextField(
                    value = qwenJson,
                    onValueChange = { qwenJson = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    textStyle = LocalTextStyle.current.copy(fontSize = 11.sp)
                )
                Button(
                    onClick = {
                        try {
                            val spec = QwenSkinJsonParser.parse(qwenJson)
                            skinBitmap = QwenSkinJsonParser.renderSkin(spec)
                            isAlex = spec.model == "alex"
                            statusText = "Skin 64×64 dibuat dari JSON Qwen (${spec.hairStyle}, ${spec.eyeStyle}, ${spec.model})!"
                        } catch (e: Exception) {
                            statusText = "JSON tidak valid: ${e.message}"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Render JSON Qwen → Skin 64×64")
                }
            }
        }

        // Optional 2GB GGUF Engine Slot
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("4. Loader File .gguf BF16 + mmproj (~1.5 GB)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text(ggufInfo, fontSize = 11.sp, color = Color(0xFFCBD5E1))
                OutlinedButton(
                    onClick = { ggufPicker.launch(arrayOf("*/*")) },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (selectedGgufPath == null) "Import File .gguf (Streaming)" else "Ganti File .gguf")
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(statusText, fontSize = 11.5.sp, color = Color(0xFF94A3B8), modifier = Modifier.padding(12.dp))
        }
    }
}
