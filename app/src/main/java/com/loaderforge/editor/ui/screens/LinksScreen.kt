package com.loaderforge.editor.ui.screens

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
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.loaderforge.editor.core.UrlHit
import com.loaderforge.editor.ui.EditorViewModel
import com.loaderforge.editor.ui.OpenFirstPane
import com.loaderforge.editor.ui.Panel
import com.loaderforge.editor.ui.SearchField
import com.loaderforge.editor.ui.SectionTitle
import java.util.Locale

@Composable
fun LinksScreen(vm: EditorViewModel) {
    val meta = vm.meta ?: run {
        OpenFirstPane()
        return
    }
    var oldValue by rememberSaveable { mutableStateOf("") }
    var newValue by rememberSaveable { mutableStateOf("") }
    var inDex by rememberSaveable { mutableStateOf(true) }
    var inAssets by rememberSaveable { mutableStateOf(true) }
    var inXml by rememberSaveable { mutableStateOf(true) }
    var query by rememberSaveable { mutableStateOf("") }

    val urls = meta.urls.filter {
        query.isBlank() || it.url.lowercase(Locale.US).contains(query.trim().lowercase(Locale.US))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionTitle(
                "Find & replace",
                "Panel URLs, API hosts, keys, text — DEX, assets and XML"
            )
            Panel {
                OutlinedTextField(
                    value = oldValue,
                    onValueChange = { oldValue = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Find") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = newValue,
                    onValueChange = { newValue = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    label = { Text("Replace with") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                TargetRow("DEX classes", inDex) { inDex = it }
                TargetRow("Assets / text files", inAssets) { inAssets = it }
                TargetRow("Layouts / XML", inXml) { inXml = it }
                Button(
                    onClick = {
                        if (vm.addReplacement(oldValue, newValue, inDex, inAssets, inXml)) {
                            oldValue = ""
                            newValue = ""
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    enabled = oldValue.isNotBlank() && oldValue != newValue
                ) { Text("Add replacement") }
                Text(
                    "Same-length DEX strings are patched directly. Different lengths rebuild the DEX with smali (slower, still on-device).",
                    modifier = Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (vm.replacements.isNotEmpty()) {
            item {
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Queued replacements (${vm.replacements.size})",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(onClick = { vm.clearReplacements() }) { Text("Clear all") }
                    }
                    vm.replacements.forEachIndexed { index, item ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    item.old,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "→ ${item.new}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(onClick = { vm.removeReplacement(index) }) {
                                Text("Remove")
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionTitle(
                "Detected links (${meta.urls.size})",
                "Tap Use to load a link into the replace box"
            )
            SearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Filter links"
            )
        }

        items(urls, key = { it.url }) { hit ->
            UrlRow(hit) {
                oldValue = hit.url
                newValue = ""
            }
        }

        if (urls.isEmpty()) {
            item {
                Text(
                    "No links matched.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TargetRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun UrlRow(hit: UrlHit, onUse: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    ) {
        Column(Modifier.padding(10.dp)) {
            Text(
                hit.url,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                Modifier.padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val parts = ArrayList<String>()
                if (hit.dexCount > 0) parts.add("DEX ${hit.dexCount}")
                if (hit.assetCount > 0) parts.add("asset ${hit.assetCount}")
                if (hit.resourceCount > 0) parts.add("string ${hit.resourceCount}")
                Text(
                    parts.joinToString(" · "),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = onUse) { Text("Use") }
            }
        }
    }
}
