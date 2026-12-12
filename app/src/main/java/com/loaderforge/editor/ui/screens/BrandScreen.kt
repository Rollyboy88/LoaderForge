package com.loaderforge.editor.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.loaderforge.editor.core.ProjectMeta
import com.loaderforge.editor.core.Utils
import com.loaderforge.editor.ui.EditorViewModel
import com.loaderforge.editor.ui.MonoText
import com.loaderforge.editor.ui.OpenFirstPane
import com.loaderforge.editor.ui.Panel
import com.loaderforge.editor.ui.SectionTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Composable
fun BrandScreen(vm: EditorViewModel) {
    val meta = vm.meta ?: run {
        OpenFirstPane()
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val logoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val file = withContext(Dispatchers.IO) { copyImport(context, uri, "logo") }
                if (file != null) vm.applyIconImage(file) else vm.showMessage("Could not import image")
            }
        }
    }
    val backgroundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val file = withContext(Dispatchers.IO) { copyImport(context, uri, "background") }
                if (file != null) vm.applyBackgroundImages(file) else vm.showMessage("Could not import image")
            }
        }
    }
    val songLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val file = withContext(Dispatchers.IO) { copyImport(context, uri, "song") }
                if (file != null) vm.setBackgroundSong(file) else vm.showMessage("Could not import song")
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
        SectionTitle("Identity", "Name shown under the loader icon")
        Panel {
            OutlinedTextField(
                value = vm.appName,
                onValueChange = { vm.appName = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("App name") },
                singleLine = true
            )
            Text(
                "Original: ${meta.displayName}",
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row {
                TextButton(
                    onClick = { vm.appName = meta.displayName },
                    enabled = vm.appName != meta.displayName
                ) { Text("Reset name") }
            }
        }

        IconPanel(meta, vm, onPick = { logoLauncher.launch("image/*") })
        BackgroundPanel(meta, vm, onPick = { backgroundLauncher.launch("image/*") })

        SectionTitle("UI size", "Scales dp/sp dimensions in resources and layouts")
        Panel {
            Row {
                Text(
                    "Scale",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "${Utils.clampPercent(vm.uiScale)}%",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Slider(
                value = vm.uiScale,
                onValueChange = { vm.uiScale = it },
                valueRange = 0.5f..1.5f,
                steps = 19
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.85f, 0.9f, 1f, 1.1f, 1.2f).forEach { value ->
                    FilterChip(
                        selected = kotlin.math.abs(vm.uiScale - value) < 0.001f,
                        onClick = { vm.uiScale = value },
                        label = { Text("${Utils.clampPercent(value)}%") }
                    )
                }
            }
            Text(
                "Mixed sizes are preserved: dp stays dp, sp stays sp.",
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SectionTitle("Text style", "Applied to text views, buttons and input fields")
        Panel {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    -1 to "Keep",
                    0 to "Normal",
                    1 to "Bold",
                    2 to "Italic",
                    3 to "Bold italic"
                ).forEach { (value, label) ->
                    FilterChip(
                        selected = vm.textStyle == value,
                        onClick = { vm.textStyle = value },
                        label = { Text(label) }
                    )
                }
            }
            Text(
                "Custom fonts can be swapped per file in the Media tab.",
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SectionTitle("Animations", "Ghoomti hui / slide wali animations band karo")
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Remove animations",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Logo ke peeche spin ring, layout fade/slide aur Lottie band ho jayega.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = vm.removeAnimations,
                    onCheckedChange = { vm.removeAnimations = it }
                )
            }
            Text(
                "Spin ring ko poori tarah hatana hai to Preview tab mein us element ko tap karke Hide on karo.",
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SectionTitle("Background song", "Login aur main screen par bajega, game start par band")
        Panel {
            if (vm.backgroundSongName != null) {
                Text(
                    vm.backgroundSongName ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2
                )
                Text(
                    "Song loop mein bajega jab tak game launch na ho. App band/background karne par bhi ruk jayega.",
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { songLauncher.launch("audio/*") }) {
                        Text("Change song")
                    }
                    TextButton(onClick = { vm.clearBackgroundSong() }) { Text("Remove song") }
                }
            } else {
                Text(
                    "Koi song select nahi hai. MP3/OGG chuno — loader mein embed ho jayega, app ke andar hi bajega.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { songLauncher.launch("audio/*") },
                    modifier = Modifier.padding(top = 8.dp)
                ) { Text("Choose song") }
            }
        }

        SectionTitle("GET KEY button", "Login button ke neeche patla button — Telegram channel khulega")
        Panel {
            OutlinedTextField(
                value = vm.getKeyLabel,
                onValueChange = { vm.getKeyLabel = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Button text") },
                singleLine = true
            )
            OutlinedTextField(
                value = vm.telegramLink,
                onValueChange = { vm.telegramLink = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                label = { Text("Telegram channel link") },
                placeholder = { Text("https://t.me/yourchannel") },
                singleLine = true
            )
            Text(
                "Link bhara hai to hi button banega. Button patla rahega (40dp) — LOGIN button se chhota.",
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (vm.telegramLink.isNotBlank()) {
                TextButton(onClick = { vm.telegramLink = "" }) { Text("Remove GET KEY button") }
            }
        }
    }
}

@Composable
private fun IconPanel(meta: ProjectMeta, vm: EditorViewModel, onPick: () -> Unit) {
    val targets = vm.iconTargetPaths(meta)
    SectionTitle("Logo / launcher icon", "Replaces the icon files referenced by the manifest")
    Panel {
        if (targets.isEmpty()) {
            Text(
                "No launcher icon files detected. Use the image list in Colours/Images instead.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(
                "${targets.size} icon file(s) detected",
                style = MaterialTheme.typography.bodyMedium
            )
            targets.take(3).forEach { MonoText(it, Modifier.padding(top = 2.dp)) }
            if (targets.size > 3) {
                Text(
                    "+ ${targets.size - 3} more",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row(
            Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(onClick = onPick) { Text("Choose logo") }
            TextButton(
                onClick = { vm.clearAllImageReplacements() },
                enabled = vm.imageReplacements.isNotEmpty()
            ) { Text("Reset images") }
        }
        if (vm.imageReplacements.isNotEmpty()) {
            Text(
                "${vm.imageReplacements.size} image replacement(s) queued",
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun BackgroundPanel(meta: ProjectMeta, vm: EditorViewModel, onPick: () -> Unit) {
    val targets = vm.backgroundTargetPaths(meta)
    SectionTitle("Background", "Any background / nebula / wallpaper drawable")
    Panel {
        Text(
            if (targets.isEmpty()) "No obvious background images detected."
            else "${targets.size} background candidate(s) detected",
            style = MaterialTheme.typography.bodyMedium
        )
        targets.take(6).forEach {
            MonoText(
                it.substringAfterLast('/'),
                Modifier.padding(top = 2.dp)
            )
        }
        Button(
            onClick = onPick,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        ) { Text("Choose background image") }
        Text(
            "JPG/PNG/WebP. Images are scaled to the original drawable size when possible.",
            modifier = Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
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
