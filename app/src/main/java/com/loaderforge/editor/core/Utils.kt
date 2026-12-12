package com.loaderforge.editor.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.roundToInt

object Utils {
    fun countByteOccurrences(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || needle.size > haystack.size) return 0
        var count = 0
        var i = 0
        val last = haystack.size - needle.size
        outer@ while (i <= last) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) {
                    i++
                    continue@outer
                }
            }
            count++
            i += needle.size
        }
        return count
    }

    fun humanSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
        return String.format(Locale.US, "%.2f GB", mb / 1024.0)
    }

    fun copyFile(src: File, dst: File) {
        dst.parentFile?.mkdirs()
        src.inputStream().use { input ->
            FileOutputStream(dst).use { output ->
                input.copyTo(output, 1024 * 128)
            }
        }
    }

    fun deleteRecursively(file: File?) {
        if (file == null || !file.exists()) return
        if (file.isDirectory) {
            file.listFiles()?.forEach { deleteRecursively(it) }
        }
        file.delete()
    }

    fun safeFileName(name: String): String {
        val cleaned = name.replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_").trim('_')
        return cleaned.ifBlank { "loader" }
    }

    fun apkOutputName(sourceName: String): String {
        val base = sourceName.removeSuffix(".apk").ifBlank { "loader" }
        return "${safeFileName(base)}_LF.apk"
    }

    fun displayName(context: Context, uri: Uri): String? {
        var result: String? = null
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) result = cursor.getString(idx)
            }
        }
        return result
    }

    fun copyUriToFile(context: Context, uri: Uri, dst: File): File {
        dst.parentFile?.mkdirs()
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dst).use { output -> input.copyTo(output, 1024 * 128) }
        } ?: throw IllegalStateException("Could not read selected file")
        return dst
    }

    fun isTextAsset(path: String): Boolean {
        val lower = path.lowercase(Locale.US)
        if (lower.startsWith("res/")) return false
        val ext = lower.substringAfterLast('.', "")
        return ext in setOf(
            "json", "xml", "txt", "html", "htm", "js", "css", "cfg", "ini",
            "properties", "yml", "yaml", "lua", "smali", "csv", "md", "conf", "dat"
        ) || (!lower.contains('.') && lower.startsWith("assets/"))
    }

    fun isImagePath(path: String): Boolean {
        val ext = path.substringAfterLast('.', "").lowercase(Locale.US)
        return ext in setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")
    }

    fun isFontPath(path: String): Boolean {
        val ext = path.substringAfterLast('.', "").lowercase(Locale.US)
        return ext in setOf("ttf", "otf", "ttc", "woff", "woff2")
    }

    fun normalizeHex(input: String): String? {
        var s = input.trim()
        if (s.isEmpty()) return null
        if (!s.startsWith("#")) s = "#$s"
        val hex = s.substring(1)
        if (!hex.matches(Regex("[0-9a-fA-F]+"))) return null
        return when (hex.length) {
            3 -> {
                val r = hex[0]; val g = hex[1]; val b = hex[2]
                "#FF$r$r$g$g$b$b".uppercase(Locale.US)
            }
            4 -> {
                val a = hex[0]; val r = hex[1]; val g = hex[2]; val b = hex[3]
                "#$a$a$r$r$g$g$b$b".uppercase(Locale.US)
            }
            6 -> "#FF${hex.uppercase(Locale.US)}"
            8 -> "#${hex.uppercase(Locale.US)}"
            else -> null
        }
    }

    fun hexToArgb(hex: String): Long {
        val clean = hex.removePrefix("#")
        return clean.toLong(16)
    }

    fun argbToHex(argb: Long): String = String.format(Locale.US, "#%08X", argb and 0xFFFFFFFFL)

    // Android Res_value dimension encoding.
    const val UNIT_PX = 0
    const val UNIT_DIP = 1
    const val UNIT_SP = 2
    const val UNIT_PT = 3
    const val UNIT_IN = 4
    const val UNIT_MM = 5

    // Android Res_value complex (dimension/fraction) encoding:
    // mantissa in bits 8..31, radix in bits 4..5, unit in bits 0..3.
    fun dimensionValue(data: Int): Float {
        val mantissa = data and 0xFFFFFF00.toInt()
        val radixFlag = (data shr 4) and 0x3
        val multiplier = when (radixFlag) {
            0 -> 1f / (1 shl 8)
            1 -> 1f / (1 shl 7) * (1f / (1 shl 8))
            2 -> 1f / (1 shl 15) * (1f / (1 shl 8))
            else -> 1f / (1 shl 23) * (1f / (1 shl 8))
        }
        return mantissa * multiplier
    }

    fun dimensionUnit(data: Int): Int = data and 0xFF

    fun unitName(unit: Int): String = when (unit) {
        UNIT_DIP -> "dp"
        UNIT_SP -> "sp"
        UNIT_PT -> "pt"
        UNIT_IN -> "in"
        UNIT_MM -> "mm"
        else -> "px"
    }

    fun encodeDimension(valueIn: Float, unit: Int): Int {
        var value = valueIn
        if (!value.isFinite()) value = 0f
        val neg = value < 0f
        if (neg) value = -value
        value = value.coerceAtMost(1_000_000f)
        val bits = (value.toDouble() * (1L shl 23) + 0.5).toLong()
        val (flag, shift) = when {
            (bits and 0x7FFFFFL) == 0L -> 0 to 23
            (bits and -0x800000L) == 0L -> 3 to 0
            (bits and -0x80000000L) == 0L -> 2 to 8
            (bits and -0x8000000000L) == 0L -> 1 to 16
            else -> 0 to 23
        }
        var mantissa = ((bits shr shift) and 0xFFFFFFL).toInt()
        if (neg) mantissa = (-mantissa) and 0xFFFFFF
        return (flag shl 4) or (mantissa shl 8) or (unit and 0xF)
    }

    fun scaleDimension(data: Int, scale: Float): Int? {
        val unit = dimensionUnit(data)
        if (unit > 5) return null
        val value = dimensionValue(data)
        if (!value.isFinite()) return null
        return encodeDimension(value * scale, unit)
    }

    fun formatDimension(data: Int): String {
        val unit = dimensionUnit(data)
        if (unit > 5) return "0x${Integer.toHexString(data)}"
        return String.format(Locale.US, "%.4f%s", dimensionValue(data), unitName(unit))
    }

    fun parseDimension(text: String): Pair<Float, Int>? {
        val match = Regex("^\\s*(-?\\d+(?:\\.\\d+)?)\\s*(dp|dip|sp|px|pt|in|mm)?\\s*$", RegexOption.IGNORE_CASE)
            .matchEntire(text) ?: return null
        val value = match.groupValues[1].toFloatOrNull() ?: return null
        val unit = when (match.groupValues[2].lowercase(Locale.US)) {
            "dp", "dip" -> UNIT_DIP
            "sp" -> UNIT_SP
            "pt" -> UNIT_PT
            "in" -> UNIT_IN
            "mm" -> UNIT_MM
            else -> UNIT_PX
        }
        return value to unit
    }

    fun colorInt(hex: String): Int {
        return try {
            android.graphics.Color.parseColor(hex)
        } catch (_: Exception) {
            0xFF888888.toInt()
        }
    }

    fun formatCount(n: Int): String = when {
        n > 999_999 -> String.format(Locale.US, "%.1fM", n / 1_000_000.0)
        n > 999 -> String.format(Locale.US, "%.1fK", n / 1000.0)
        else -> n.toString()
    }

    fun clampPercent(value: Float): Int = (value * 100).roundToInt().coerceIn(0, 100)

    fun hasStorageAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    fun openStorageAccessSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
            intent.data = Uri.parse("package:${context.packageName}")
            try {
                context.startActivity(intent)
            } catch (_: Throwable) {
                context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
            try {
                context.startActivity(intent)
            } catch (_: Throwable) {
            }
        }
    }

    fun installApk(context: Context, file: File) {
        if (!file.isFile) throw IllegalStateException("APK not found: ${file.absolutePath}")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            openInstallPermissionSettings(context)
            return
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun shareApk(context: Context, file: File) {
        if (!file.isFile) throw IllegalStateException("APK not found: ${file.absolutePath}")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.android.package-archive"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share APK"))
    }

    fun treeUriToPath(context: Context, uri: Uri): String? {
        return try {
            val docId = android.provider.DocumentsContract.getTreeDocumentId(uri)
            val parts = docId.split(":", limit = 2)
            val volume = parts[0]
            val relative = parts.getOrElse(1) { "" }
            val root = when (volume) {
                "primary" -> Environment.getExternalStorageDirectory()
                else -> File("/storage/$volume")
            }
            File(root, relative).absolutePath
        } catch (_: Throwable) {
            null
        }
    }
}
