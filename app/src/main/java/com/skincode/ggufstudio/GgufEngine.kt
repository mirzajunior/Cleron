package com.skincode.ggufstudio

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.StatFs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class DeviceMemoryInfo(
    val totalRamMb: Long,
    val availRamMb: Long,
    val freeStorageMb: Long
)

object GgufEngine {
    init {
        System.loadLibrary("gguf_jni")
    }

    external fun nativeInspectGguf(path: String): String

    external fun nativeGenerateImage(
        modelPath: String,
        prompt: String,
        outPath: String,
        width: Int,
        height: Int,
        steps: Int,
        lowRamVae: Boolean
    ): String

    fun getMemoryInfo(context: Context): DeviceMemoryInfo {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val stat = StatFs(context.filesDir.absolutePath)
        val freeMb = stat.availableBytes / (1024L * 1024L)
        return DeviceMemoryInfo(
            totalRamMb = mi.totalMem / (1024L * 1024L),
            availRamMb = mi.availMem / (1024L * 1024L),
            freeStorageMb = freeMb
        )
    }

    fun getModelsDir(context: Context): File {
        val dir = File(context.filesDir, "models")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /**
     * Streaming copy dari Storage Access Framework agar file GGUF 1.5 - 2 GB
     * tidak membuat OutOfMemoryError di heap Kotlin.
     */
    suspend fun importGgufStreaming(
        context: Context,
        uri: Uri,
        targetName: String,
        onProgress: (copiedBytes: Long) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val safeName = if (targetName.endsWith(".gguf", ignoreCase = true)) targetName else "$targetName.gguf"
        val dest = File(getModelsDir(context), safeName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output ->
                val buf = ByteArray(1024 * 1024) // 1 MB buffer
                var total = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    output.write(buf, 0, read)
                    total += read
                    if (total % (16L * 1024L * 1024L) < read) {
                        onProgress(total)
                    }
                }
                output.flush()
                onProgress(total)
            }
        } ?: throw IllegalStateException("Tidak bisa membaca file yang dipilih.")
        dest
    }
}
