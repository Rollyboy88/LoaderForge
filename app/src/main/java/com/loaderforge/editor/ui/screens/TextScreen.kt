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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.loaderforge.editor.core.StringResItem
import com.loaderforge.editor.core.XmlTextItem
import com.loaderforge.editor.ui.EditValueDialog
import com.loaderforge.editor.ui.EditorViewModel
import com.loaderforge.editor.ui.OpenFirstPane
import com.loaderforge.editor.ui.SearchField
import java.util.Locale

@Composable
fun TextScreen(vm: EditorViewModel) {
    val meta = vm.meta ?: run {
        OpenFirstPane()
        return
    }
    var section by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var textOnly by rememberSaveable { mutableStateOf(true) }
    var stringTarget by remember { mutableStateOf<StringResItem?>(null) }
    var xmlTarget by remember { mutableStateOf<XmlTextItem?>(null) }

    val strings = remember(meta, query) {
        val q = query.trim().lowercase(Locale.US)
        meta.strings.filter {
            q.isEmpty() || it.name.lowercase(Locale.US).contains(q) ||
                it.value.lowercase(Locale.US).contains(q)
        }
    }
    val xmlTexts = remember(meta, query, textOnly) {
        val q = query.trim().lowercase(Locale.US)
        meta.xmlTexts.filter { item ->
            (!textOnly || item.textLike) &&
                (q.isEmpty() ||
                    item.file.lowercase(Locale.US).contains(q) ||
                    item.tag.lowercase(Locale.US).contains(q) ||
                    item.attrName.lowercase(Locale.US).contains(q) ||
                    item.value.lowercase(Locale.US).contains(q))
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
            placeholder = "Search text, key or file"
        )
        Row(
            Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = section == 0,
                onClick = { section = 0 },
                label = { Text("Strings (${meta.strings.size})") }
            )
            FilterChip(
                selected = section == 1,
                onClick = { section = 1 },
                label = { Text("Layout text (${meta.xmlTexts.size})") }
            )
        }
        if (section == 1) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Show label/text attributes only",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall
                )
                Switch(checked = textOnly, onCheckedChange = { textOnly = it })
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (section == 0) {
                items(strings, key = { it.name }) { item ->
                    val edited = vm.stringEdits.containsKey(item.name)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { stringTarget = item },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    ) {
                        Column(Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    item.name,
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
                                item.value.ifBlank { "(empty)" },
                                modifier = Modifier.padding(top = 2.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else {
                items(xmlTexts, key = { it.key }) { item ->
                    val edited = vm.xmlTextEdits.containsKey(item.key)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { xmlTarget = item },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    ) {
                        Column(Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${item.tag} · ${item.attrName}",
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
                                item.value,
                                modifier = Modifier.padding(top = 2.dp),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                item.file,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    stringTarget?.let { target ->
        EditValueDialog(
            title = target.name,
            label = "String value",
            initial = vm.stringEdits[target.name] ?: target.value,
            onDismiss = { stringTarget = null },
            onSave = { value ->
                vm.setStringEdit(target.name, value)
                stringTarget = null
            }
        )
    }

    xmlTarget?.let { target ->
        EditValueDialog(
            title = "${target.tag} · ${target.attrName}",
            label = target.file,
            initial = vm.xmlTextEdits[target.key] ?: target.value,
            onDismiss = { xmlTarget = null },
            onSave = { value ->
                vm.setXmlTextEdit(target.key, value, target.value)
                xmlTarget = null
            }
        )
    }
}
