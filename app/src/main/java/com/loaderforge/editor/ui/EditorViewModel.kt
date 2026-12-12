package com.loaderforge.editor.ui

import android.app.Application
import android.os.Environment
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.loaderforge.editor.core.ApkBuilder
import com.loaderforge.editor.core.ApkScanner
import com.loaderforge.editor.core.BuildRequest
import com.loaderforge.editor.core.BuildState
import com.loaderforge.editor.core.FindReplace
import com.loaderforge.editor.core.KeyMode
import com.loaderforge.editor.core.ProjectMeta
import com.loaderforge.editor.core.ProjectState
import com.loaderforge.editor.core.SigningOptions
import com.loaderforge.editor.core.Utils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

class EditorViewModel(application: Application) : AndroidViewModel(application) {
    private val scanner = ApkScanner(application)
    private val builder = ApkBuilder(application)

    var projectState by mutableStateOf<ProjectState>(ProjectState.Empty)
        private set
    var buildState by mutableStateOf<BuildState>(BuildState.Idle)
        private set
    val buildLog = mutableStateListOf<String>()

    var appName by mutableStateOf("")
    var outputDir by mutableStateOf(defaultOutputDir())
    var outputName by mutableStateOf("")
    var uiScale by mutableStateOf(1f)
    var textStyle by mutableStateOf(-1)
    var resizeImages by mutableStateOf(true)
    var signing by mutableStateOf(SigningOptions())
    var message by mutableStateOf<String?>(null)

    var stringEdits by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var colorEdits by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var xmlTextEdits by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var xmlColorEdits by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var imageReplacements by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var fontReplacements by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var replacements by mutableStateOf<List<FindReplace>>(emptyList())
        private set

    val meta: ProjectMeta? get() = (projectState as? ProjectState.Loaded)?.meta

    fun openApk(file: File) {
        if (!file.isFile) {
            message = "APK not found: ${file.absolutePath}"
            return
        }
        projectState = ProjectState.Loading("Copying APK")
        buildState = BuildState.Idle
        buildLog.clear()
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val loaded = scanner.load(file) { step ->
                    projectState = ProjectState.Loading(step)
                }
                projectState = ProjectState.Loaded(loaded)
                appName = loaded.displayName
                outputName = Utils.apkOutputName(loaded.sourceApk.name)
                outputDir = defaultOutputDir()
                clearEditMaps()
                loadMessage(loaded)
            } catch (e: Throwable) {
                projectState = ProjectState.Failed(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    private fun loadMessage(meta: ProjectMeta) {
        val parts = ArrayList<String>()
        parts.add("${meta.strings.size} strings")
        parts.add("${meta.colors.size} colours")
        parts.add("${meta.images.size} images")
        if (meta.urls.isNotEmpty()) parts.add("${meta.urls.size} links")
        message = "APK loaded: ${parts.joinToString(", ")}"
    }

    fun closeProject() {
        projectState = ProjectState.Empty
        buildState = BuildState.Idle
        buildLog.clear()
        appName = ""
        outputName = ""
        clearEditMaps()
    }

    private fun clearEditMaps() {
        stringEdits = emptyMap()
        colorEdits = emptyMap()
        xmlTextEdits = emptyMap()
        xmlColorEdits = emptyMap()
        imageReplacements = emptyMap()
        fontReplacements = emptyMap()
        replacements = emptyList()
        uiScale = 1f
        textStyle = -1
        resizeImages = true
    }

    fun resetAllEdits() {
        val current = meta ?: return
        appName = current.displayName
        outputName = Utils.apkOutputName(current.sourceApk.name)
        clearEditMaps()
        message = "All edits reset"
    }

    fun setStringEdit(name: String, value: String) {
        val original = meta?.strings?.firstOrNull { it.name == name }?.value
        stringEdits = if (value == original) stringEdits - name else stringEdits + (name to value)
    }

    fun clearStringEdit(name: String) {
        stringEdits = stringEdits - name
    }

    fun setColorEdit(name: String, hex: String) {
        val normalized = Utils.normalizeHex(hex)
        if (normalized == null) {
            message = "Invalid colour: $hex"
            return
        }
        val original = meta?.colors?.firstOrNull { it.name == name }?.hex
        colorEdits = if (normalized.equals(original, ignoreCase = true)) {
            colorEdits - name
        } else {
            colorEdits + (name to normalized)
        }
    }

    fun clearColorEdit(name: String) {
        colorEdits = colorEdits - name
    }

    fun setXmlTextEdit(key: String, value: String, original: String) {
        xmlTextEdits = if (value == original) xmlTextEdits - key else xmlTextEdits + (key to value)
    }

    fun clearXmlTextEdit(key: String) {
        xmlTextEdits = xmlTextEdits - key
    }

    fun setXmlColorEdit(key: String, hex: String, original: String) {
        val normalized = Utils.normalizeHex(hex) ?: run {
            message = "Invalid colour: $hex"
            return
        }
        xmlColorEdits = if (normalized.equals(original, ignoreCase = true)) {
            xmlColorEdits - key
        } else {
            xmlColorEdits + (key to normalized)
        }
    }

    fun clearXmlColorEdit(key: String) {
        xmlColorEdits = xmlColorEdits - key
    }

    fun addReplacement(old: String, new: String, dex: Boolean, assets: Boolean, xml: Boolean): Boolean {
        if (old.isEmpty()) {
            message = "Enter the text to find"
            return false
        }
        if (old == new) {
            message = "Old and new text are identical"
            return false
        }
        if (!dex && !assets && !xml) {
            message = "Select at least one target"
            return false
        }
        val item = FindReplace(old, new, dex, assets, xml)
        replacements = replacements.filterNot { it.old == old && it.new == new && it.inDex == dex && it.inAssets == assets && it.inXml == xml } + item
        return true
    }

    fun removeReplacement(index: Int) {
        replacements = replacements.filterIndexed { i, _ -> i != index }
    }

    fun clearReplacements() {
        replacements = emptyList()
    }

    fun setImageReplacement(path: String, localFile: File) {
        if (!localFile.isFile) {
            message = "Image not found: ${localFile.absolutePath}"
            return
        }
        imageReplacements = imageReplacements + (path to localFile.absolutePath)
    }

    fun clearImageReplacement(path: String) {
        imageReplacements = imageReplacements - path
    }

    fun clearAllImageReplacements() {
        imageReplacements = emptyMap()
    }

    fun setFontReplacement(path: String, localFile: File) {
        if (!localFile.isFile) {
            message = "Font not found: ${localFile.absolutePath}"
            return
        }
        fontReplacements = fontReplacements + (path to localFile.absolutePath)
    }

    fun clearFontReplacement(path: String) {
        fontReplacements = fontReplacements - path
    }

    fun applyIconImage(file: File) {
        val current = meta ?: return
        val paths = iconTargetPaths(current)
        if (paths.isEmpty()) {
            message = "Could not detect the launcher icon files"
            return
        }
        imageReplacements = imageReplacements + paths.associateWith { file.absolutePath }
        message = "Logo/icon set for ${paths.size} file(s)"
    }

    fun iconTargetPaths(meta: ProjectMeta): List<String> {
        val byManifest = meta.iconPaths.filter { meta.images.any { image -> image.path == it } }
        if (byManifest.isNotEmpty()) return byManifest.distinct()
        val byName = meta.images.filter { image ->
            val rn = image.resourceName.lowercase(Locale.US)
            val path = image.path.lowercase(Locale.US)
            rn.contains("ic_launcher") || rn.contains("ic_logo") || rn == "logo" ||
                path.contains("/ic_launcher") || path.contains("/ic_logo") || path.contains("/logo")
        }.map { it.path }
        return byName.distinct()
    }

    fun backgroundTargetPaths(meta: ProjectMeta): List<String> {
        return meta.images.filter { image ->
            val name = (image.resourceName + " " + image.path).lowercase(Locale.US)
            name.contains("bg") || name.contains("background") || name.contains("nebula") ||
                name.contains("backdrop") || name.contains("wallpaper")
        }.map { it.path }.distinct()
    }

    fun applyBackgroundImages(file: File) {
        val current = meta ?: return
        val paths = backgroundTargetPaths(current)
        if (paths.isEmpty()) {
            message = "No background image resources detected. Pick images individually."
            return
        }
        imageReplacements = imageReplacements + paths.associateWith { file.absolutePath }
        message = "Background set for ${paths.size} image file(s)"
    }

    fun updateOutputDir(dir: String) {
        val file = File(dir)
        if (!file.isDirectory) {
            message = "Folder not found: $dir"
            return
        }
        outputDir = dir
    }

    fun build() {
        val current = meta ?: run {
            message = "Open an APK first"
            return
        }
        if (buildState is BuildState.Running) return
        val name = outputName.trim().ifBlank { Utils.apkOutputName(current.sourceApk.name) }
        val finalName = if (name.lowercase(Locale.US).endsWith(".apk")) name else "$name.apk"
        val outDir = File(outputDir)
        if (!outDir.exists() && !outDir.mkdirs()) {
            message = "Could not create output folder"
            return
        }
        val output = File(outDir, finalName)
        if (output.canonicalFile == current.workingApk.canonicalFile) {
            message = "Output cannot overwrite the working copy"
            return
        }
        val request = BuildRequest(
            inputApk = current.workingApk,
            outputApk = output,
            appName = appName.trim().takeIf { it.isNotEmpty() && it != current.displayName },
            stringEdits = stringEdits,
            colorEdits = colorEdits,
            xmlTextEdits = xmlTextEdits,
            xmlColorEdits = xmlColorEdits,
            imageReplacements = imageReplacements,
            fontReplacements = fontReplacements,
            replacements = replacements,
            uiScale = uiScale,
            resizeImages = resizeImages,
            signing = signing,
            textStyle = textStyle
        )
        buildLog.clear()
        buildLog.add("Building ${current.sourceApk.name}")
        buildLog.add("Output: ${output.absolutePath}")
        buildState = BuildState.Running(0f, "Starting")
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val result = builder.build(
                    request,
                    onProgress = { progress, step ->
                        buildState = BuildState.Running(progress, step)
                        buildLog.add("[$step]")
                    },
                    onLog = { line ->
                        buildLog.add(line)
                        if (buildLog.size > 300) buildLog.removeAt(0)
                    }
                )
                buildLog.add("Signed APK: ${result.output.absolutePath}")
                result.warnings.forEach { buildLog.add("Warning: $it") }
                buildState = BuildState.Success(result.output, result.warnings)
            } catch (e: Throwable) {
                val text = e.message ?: e.javaClass.simpleName
                buildLog.add("ERROR: $text")
                buildState = BuildState.Failed(text)
            }
        }
    }

    fun showMessage(text: String) {
        message = text
    }

    fun dismissMessage() {
        message = null
    }

    private fun defaultOutputDir(): String {
        val app = getApplication<Application>()
        val candidates = listOf(
            File(Environment.getExternalStorageDirectory(), "MT2/apks").absolutePath,
            File(Environment.getExternalStorageDirectory(), "Download").absolutePath,
            app.getExternalFilesDir(null)?.absolutePath,
            app.filesDir.absolutePath
        ).filterNotNull()
        for (path in candidates) {
            val dir = File(path)
            if (dir.isDirectory && dir.canWrite()) return dir.absolutePath
            if (!dir.exists() && dir.mkdirs() && dir.canWrite()) return dir.absolutePath
        }
        return app.filesDir.absolutePath
    }
}
