package com.loaderforge.editor.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.loaderforge.editor.core.ColorResItem
import com.loaderforge.editor.core.Utils
import com.loaderforge.editor.core.XmlColorItem
import com.loaderforge.editor.ui.ColorValueDialog
import com.loaderforge.editor.ui.EditorViewModel
import com.loaderforge.editor.ui.OpenFirstPane
import com.loaderforge.editor.ui.SearchField
import java.util.Locale

@Composable
fun ColorScreen(vm: EditorViewModel) {
    val meta = vm.meta ?: run {
        OpenFirstPane()
        return
    }
    var section by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var colorTarget by remember { mutableStateOf<ColorResItem?>(null) }
    var xmlTarget by remember { mutableStateOf<XmlColorItem?>(null) }

    val colors = remember(meta, query) {
        val q = query.trim().lowercase(Locale.US)
        meta.colors.filter {
            q.isEmpty() || it.name.lowercase(Locale.US).contains(q) ||
                it.hex.lowercase(Locale.US).contains(q)
        }
    }
    val xmlColors = remember(meta, query) {
        val q = query.trim().lowercase(Locale.US)
        meta.xmlColors.filter {
            q.isEmpty() || it.file.lowercase(Locale.US).contains(q) ||
                it.attrName.lowercase(Locale.US).contains(q) ||
                it.hex.lowercase(Locale.US).contains(q)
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
            placeholder = "Search colour name, hex or file"
        )
        Row(
            Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = section == 0,
                onClick = { section = 0 },
                label = { Text("Resources (${meta.colors.size})") }
            )
            FilterChip(
                selected = section == 1,
                onClick = { section = 1 },
                label = { Text("Layout colours (${meta.xmlColors.size})") }
            )
        }
        Text(
            "Tap a colour to replace it. Hard-coded layout colours are edited per attribute.",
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
                items(colors, key = { it.name }) { item ->
                    val edited = vm.colorEdits.containsKey(item.name)
                    ColorRow(
                        title = item.name,
                        subtitle = vm.colorEdits[item.name] ?: item.hex,
                        hex = vm.colorEdits[item.name] ?: item.hex,
                        edited = edited,
                        onClick = { colorTarget = item }
                    )
                }
            } else {
                items(xmlColors, key = { it.key }) { item ->
                    val edited = vm.xmlColorEdits.containsKey(item.key)
                    ColorRow(
                        title = "${item.tag} · ${item.attrName}",
                        subtitle = item.file,
                        hex = vm.xmlColorEdits[item.key] ?: item.hex,
                        edited = edited,
                        onClick = { xmlTarget = item }
                    )
                }
            }
        }
    }

    colorTarget?.let { target ->
        ColorValueDialog(
            title = target.name,
            initial = vm.colorEdits[target.name] ?: target.hex,
            onDismiss = { colorTarget = null },
            onSave = { hex ->
                vm.setColorEdit(target.name, hex)
                colorTarget = null
            }
        )
    }

    xmlTarget?.let { target ->
        ColorValueDialog(
            title = "${target.tag} · ${target.attrName}",
            initial = vm.xmlColorEdits[target.key] ?: target.hex,
            onDismiss = { xmlTarget = null },
            onSave = { hex ->
                vm.setXmlColorEdit(target.key, hex, target.hex)
                xmlTarget = null
            }
        )
    }
}

@Composable
private fun ColorRow(
    title: String,
    subtitle: String,
    hex: String,
    edited: Boolean,
    onClick: () -> Unit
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
            Box(
                Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(Utils.colorInt(hex)))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
            )
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (edited) {
                        Text(
                            "EDITED",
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
            Text(
                hex,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
