package com.loaderforge.editor.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.loaderforge.editor.core.FontResItem
import com.loaderforge.editor.core.ImageResItem
import com.loaderforge.editor.core.Utils
import com.loaderforge.editor.ui.EditorViewModel
import com.loaderforge.editor.ui.OpenFirstPane
import com.loaderforge.editor.ui.SearchField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Composable
fun MediaScreen(vm: EditorViewModel) {
    val meta = vm.meta ?: run {
        OpenFirstPane()
        return
    }
    var section by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var pendingImage by remember { mutableStateOf<ImageResItem?>(null) }
    var pendingFont by remember { mutableStateOf<FontResItem?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        val target = pendingImage
        pendingImage = null
        if (uri != null && target != null) {
            scope.launch {
                val file = withContext(Dispatchers.IO) { copyImport(context, uri, "media") }
                if (file != null) vm.setImageReplacement(target.path, file)
                else vm.showMessage("Could not import image")
            }
        }
    }
    val fontPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        val target = pendingFont
        pendingFont = null
        if (uri != null && target != null) {
            scope.launch {
                val file = withContext(Dispatchers.IO) { copyImport(context, uri, "font") }
                if (file != null) vm.setFontReplacement(target.path, file)
                else vm.showMessage("Could not import font")
            }
        }
    }

    val q = query.trim().lowercase(Locale.US)
    val images = remember(meta, q) {
        meta.images.filter {
            q.isEmpty() || it.path.lowercase(Locale.US).contains(q) ||
                it.resourceName.lowercase(Locale.US).contains(q)
        }
    }
    val fonts = remember(meta, q) {
        meta.fonts.filter {
            q.isEmpty() || it.path.lowercase(Locale.US).contains(q) ||
                it.resourceName.lowercase(Locale.US).contains(q)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        SearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = "Search drawable or font"
        )
        Row(
            Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = section == 0,
                onClick = { section = 0 },
                label = { Text("Images (${meta.images.size})") }
            )
            FilterChip(
                selected = section == 1,
                onClick = { section = 1 },
                label = { Text("Fonts (${meta.fonts.size})") }
            )
        }
        Text(
            if (section == 0)
                "Tap an image to replace it. Dimensions are matched to the original drawable."
            else
                "Tap a font to replace the typeface used by the loader.",
            modifier = Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (section == 0) {
                items(images, key = { it.path }) { item ->
                    val replaced = vm.imageReplacements.containsKey(item.path)
                    MediaRow(
                        title = item.path.removePrefix("res/"),
                        subtitle = "${item.resourceName} · ${Utils.humanSize(item.size)}",
                        replaced = replaced,
                        onClick = {
                            pendingImage = item
                            imagePicker.launch("image/*")
                        },
                        onReset = { vm.clearImageReplacement(item.path) }
                    )
                }
            } else {
                items(fonts, key = { it.path }) { item ->
                    val replaced = vm.fontReplacements.containsKey(item.path)
                    MediaRow(
                        title = item.path.removePrefix("res/"),
                        subtitle = "${item.resourceName} · ${Utils.humanSize(item.size)}",
                        replaced = replaced,
                        onClick = {
                            pendingFont = item
                            fontPicker.launch("*/*")
                        },
                        onReset = { vm.clearFontReplacement(item.path) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaRow(
    title: String,
    subtitle: String,
    replaced: Boolean,
    onClick: () -> Unit,
    onReset: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    ) {
        Row(
            Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (replaced) {
                        Text(
                            "REPLACED",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (replaced) {
                TextButton(onClick = onReset) { Text("Reset") }
            }
        }
    }
}

private fun copyImport(context: Context, uri: Uri, prefix: String): File? {
    return try {
        val display = Utils.displayName(context, uri) ?: "$prefix.bin"
        val dir = File(context.filesDir, "imports").apply { mkdirs() }
        val safe = Utils.safeFileName(display)
        val dst = File(dir, "${prefix}_${System.currentTimeMillis()}_$safe")
        Utils.copyUriToFile(context, uri, dst)
        dst
    } catch (_: Throwable) {
        null
    }
}
