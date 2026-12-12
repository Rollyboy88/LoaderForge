package com.loaderforge.editor.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.loaderforge.editor.core.ProjectState
import com.loaderforge.editor.core.Utils
import com.loaderforge.editor.ui.EditorViewModel
import com.loaderforge.editor.ui.InfoRow
import com.loaderforge.editor.ui.Panel
import com.loaderforge.editor.ui.SectionTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OpenScreen(vm: EditorViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hasAccess by remember { mutableStateOf(Utils.hasStorageAccess()) }
    var recent by remember { mutableStateOf<List<File>>(emptyList()) }
    var scanning by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasAccess = Utils.hasStorageAccess()
    }

    LaunchedEffect(hasAccess, vm.projectState) {
        if (!hasAccess) {
            recent = emptyList()
            return@LaunchedEffect
        }
        scanning = true
        recent = withContext(Dispatchers.IO) { findApkFiles() }
        scanning = false
    }

    val apkPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val file = withContext(Dispatchers.IO) { importApk(context, uri) }
                if (file != null) vm.openApk(file) else vm.showMessage("Could not import that APK")
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!hasAccess) {
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "File access needed",
                        modifier = Modifier
                            .padding(start = 10.dp)
                            .weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    "LoaderForge needs all-files access to read loaders from MT2/apks and write the rebuilt APK.",
                    modifier = Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { Utils.openStorageAccessSettings(context) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) { Text("Grant files access") }
            }
        }

        Panel {
            Text(
                "Customise a loader",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "Pick an APK. Everything is rebuilt and signed on this device.",
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = {
                    apkPicker.launch(
                        arrayOf(
                            "application/vnd.android.package-archive",
                            "application/octet-stream",
                            "*/*"
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .padding(top = 10.dp)
            ) { Text("Choose APK file") }
        }

        when (val state = vm.projectState) {
            is ProjectState.Loading -> Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.height(26.dp))
                    Text(
                        state.step,
                        modifier = Modifier.padding(start = 12.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            is ProjectState.Failed -> Panel {
                Text(
                    "Could not open APK",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    state.message,
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodySmall
                )
                TextButton(onClick = { vm.closeProject() }) { Text("Dismiss") }
            }

            is ProjectState.Loaded -> {
                val meta = state.meta
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                meta.displayName.ifBlank { "Loaded APK" },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                meta.sourceApk.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(onClick = { vm.closeProject() }) { Text("Close") }
                    }
                    Spacer(Modifier.height(8.dp))
                    InfoRow("Package", meta.packageName)
                    InfoRow("Version", "${meta.versionName} (${meta.versionCode})")
                    InfoRow(
                        "Found",
                        "${meta.strings.size} strings • ${meta.colors.size} colours"
                    )
                    InfoRow(
                        "Media",
                        "${meta.images.size} images • ${meta.fonts.size} fonts"
                    )
                    InfoRow(
                        "Layout text",
                        "${meta.xmlTexts.size} attributes • ${meta.urls.size} links"
                    )
                    if (meta.dexFiles.isNotEmpty()) {
                        InfoRow("DEX", meta.dexFiles.joinToString(", "))
                    }
                    TextButton(
                        onClick = { vm.resetAllEdits() },
                        modifier = Modifier.padding(top = 4.dp)
                    ) { Text("Reset all edits") }
                }
            }

            ProjectState.Empty -> Unit
        }

        if (hasAccess) {
            SectionTitle(
                "APKs on this device",
                if (scanning) "Scanning folders…" else "Tap a file to load it"
            )
            Panel {
                if (recent.isEmpty() && !scanning) {
                    Text(
                        "No APKs found in MT2/apks, Download or Documents.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val formatter = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.US) }
                recent.forEach { file ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { vm.openApk(file) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                file.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${Utils.humanSize(file.length())} • ${formatter.format(Date(file.lastModified()))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            "Open",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

private fun importApk(context: Context, uri: Uri): File? {
    return try {
        val display = Utils.displayName(context, uri) ?: "import.apk"
        var name = Utils.safeFileName(display)
        if (!name.lowercase(Locale.US).endsWith(".apk")) name = "$name.apk"
        val dir = File(context.cacheDir, "imports").apply { mkdirs() }
        val dst = File(dir, "${System.currentTimeMillis()}_$name")
        Utils.copyUriToFile(context, uri, dst)
        dst
    } catch (_: Throwable) {
        null
    }
}

private fun findApkFiles(): List<File> {
    val dirs = listOf(
        File("/storage/emulated/0/MT2/apks"),
        File("/storage/emulated/0/Download"),
        File("/storage/emulated/0/Documents")
    )
    val seen = HashSet<String>()
    return dirs.asSequence()
        .flatMap { dir ->
            (dir.listFiles() ?: emptyArray())
                .asSequence()
                .filter { it.isFile && it.extension.equals("apk", ignoreCase = true) }
        }
        .filter { seen.add(it.absolutePath) }
        .sortedByDescending { it.lastModified() }
        .take(30)
        .toList()
}
