package com.loaderforge.editor.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.loaderforge.editor.core.BuildState
import com.loaderforge.editor.core.KeyMode
import com.loaderforge.editor.core.ProjectState
import com.loaderforge.editor.core.Utils
import com.loaderforge.editor.ui.EditorViewModel
import com.loaderforge.editor.ui.OpenFirstPane
import com.loaderforge.editor.ui.Panel
import com.loaderforge.editor.ui.SectionTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Composable
fun BuildScreen(vm: EditorViewModel) {
    val meta = (vm.projectState as? ProjectState.Loaded)?.meta ?: run {
        OpenFirstPane()
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val keystorePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val file = withContext(Dispatchers.IO) { importKeystore(context, uri) }
                if (file != null) {
                    vm.signing = vm.signing.copy(
                        mode = KeyMode.CUSTOM,
                        customPath = file.absolutePath
                    )
                    vm.showMessage("Keystore selected: ${file.name}")
                } else {
                    vm.showMessage("Could not import keystore")
                }
            }
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Throwable) {
            }
            val path = Utils.treeUriToPath(context, uri)
            if (path != null) vm.updateOutputDir(path) else vm.showMessage("Could not resolve that folder")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionTitle("Output", "Where the rebuilt, signed APK is written")
            Panel {
                OutlinedTextField(
                    value = vm.outputName,
                    onValueChange = { vm.outputName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("File name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = vm.outputDir,
                    onValueChange = { vm.outputDir = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    label = { Text("Folder") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                Row(
                    Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = vm.outputDir == "/storage/emulated/0/MT2/apks",
                        onClick = { vm.updateOutputDir("/storage/emulated/0/MT2/apks") },
                        label = { Text("MT2/apks") }
                    )
                    FilterChip(
                        selected = vm.outputDir == "/storage/emulated/0/Download",
                        onClick = { vm.updateOutputDir("/storage/emulated/0/Download") },
                        label = { Text("Download") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { folderPicker.launch(null) },
                        label = { Text("Browse…") }
                    )
                }
                Text(
                    "Source: ${meta.sourceApk.name}",
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        item {
            SectionTitle("Signing", "Use the bundled key or your own JKS / PKCS12")
            Panel {
                SigningModeRow(
                    label = "Built-in LoaderForge key",
                    selected = vm.signing.mode == KeyMode.BUILT_IN,
                    onClick = { vm.signing = vm.signing.copy(mode = KeyMode.BUILT_IN) }
                )
                SigningModeRow(
                    label = "Custom keystore",
                    selected = vm.signing.mode == KeyMode.CUSTOM,
                    onClick = { vm.signing = vm.signing.copy(mode = KeyMode.CUSTOM) }
                )

                if (vm.signing.mode == KeyMode.CUSTOM) {
                    OutlinedTextField(
                        value = vm.signing.customPath ?: "",
                        onValueChange = { vm.signing = vm.signing.copy(customPath = it) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        label = { Text("Keystore path") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    Row(
                        Modifier.padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = { keystorePicker.launch(arrayOf("*/*")) }) {
                            Text("Choose keystore")
                        }
                        TextButton(
                            onClick = {
                                vm.signing = vm.signing.copy(
                                    mode = KeyMode.CUSTOM,
                                    customPath = "/storage/emulated/0/MT2/apks/beat.jks",
                                    alias = "beat",
                                    storePassword = "beat123",
                                    keyPassword = "beat123"
                                )
                            }
                        ) { Text("Use beat.jks") }
                    }
                    OutlinedTextField(
                        value = vm.signing.alias,
                        onValueChange = { vm.signing = vm.signing.copy(alias = it) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        label = { Text("Key alias") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = vm.signing.storePassword,
                        onValueChange = { vm.signing = vm.signing.copy(storePassword = it) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        label = { Text("Store password") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = vm.signing.keyPassword,
                        onValueChange = { vm.signing = vm.signing.copy(keyPassword = it) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        label = { Text("Key password") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                } else {
                    Text(
                        "Alias loaderforge · password loaderforge123. Installed loaders signed with another key must use that key (for example beat.jks).",
                        modifier = Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            val running = vm.buildState is BuildState.Running
            Button(
                onClick = { vm.build() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !running
            ) {
                Text(if (running) "Building…" else "Build & sign APK")
            }
            val state = vm.buildState
            if (state is BuildState.Running) {
                LinearProgressIndicator(
                    progress = { state.progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
                Text(
                    "${state.step} · ${Utils.clampPercent(state.progress)}%",
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val state = vm.buildState
        if (state is BuildState.Success) {
            item {
                Panel {
                    Text(
                        "Build complete",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        state.output.absolutePath,
                        modifier = Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        Utils.humanSize(state.output.length()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        Modifier.padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                try {
                                    Utils.installApk(context, state.output)
                                } catch (e: Throwable) {
                                    vm.showMessage("Install failed: ${e.message}")
                                }
                            }
                        ) { Text("Install") }
                        OutlinedButton(
                            onClick = {
                                try {
                                    Utils.shareApk(context, state.output)
                                } catch (e: Throwable) {
                                    vm.showMessage("Share failed: ${e.message}")
                                }
                            }
                        ) { Text("Share") }
                    }
                    if (state.warnings.isNotEmpty()) {
                        Text(
                            "${state.warnings.size} warning(s)",
                            modifier = Modifier.padding(top = 6.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        } else if (state is BuildState.Failed) {
            item {
                Panel {
                    Text(
                        "Build failed",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        state.message,
                        modifier = Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        if (vm.buildLog.isNotEmpty()) {
            item {
                SectionTitle("Build log", null)
            }
            items(vm.buildLog) { line ->
                Text(
                    line,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = if (line.startsWith("ERROR")) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SigningModeRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(
            label,
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

private fun importKeystore(context: Context, uri: Uri): File? {
    return try {
        val display = Utils.displayName(context, uri) ?: "keystore.bks"
        val dir = File(context.filesDir, "keystores").apply { mkdirs() }
        val safe = Utils.safeFileName(display)
        val dst = File(dir, safe)
        Utils.copyUriToFile(context, uri, dst)
        dst
    } catch (_: Throwable) {
        null
    }
}
