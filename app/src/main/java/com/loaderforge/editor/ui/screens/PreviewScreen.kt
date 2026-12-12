package com.loaderforge.editor.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.loaderforge.editor.core.LayoutNodeItem
import com.loaderforge.editor.core.Utils
import com.loaderforge.editor.core.XmlColorItem
import com.loaderforge.editor.ui.ColorValueDialog
import com.loaderforge.editor.ui.EditorViewModel
import com.loaderforge.editor.ui.OpenFirstPane
import com.loaderforge.editor.ui.Panel
import com.loaderforge.editor.ui.SectionTitle
import java.util.Locale

private fun previewText(vm: EditorViewModel, node: LayoutNodeItem): String {
    return when {
        node.stringName != null -> vm.stringEdits[node.stringName] ?: node.text
        node.xmlTextKey != null -> vm.xmlTextEdits[node.xmlTextKey] ?: node.text
        else -> node.text
    }
}

private fun previewColor(vm: EditorViewModel, node: LayoutNodeItem): String? {
    return when {
        node.colorName != null -> vm.colorEdits[node.colorName] ?: node.textColorHex
        node.xmlColorKey != null -> vm.xmlColorEdits[node.xmlColorKey] ?: node.textColorHex
        else -> node.textColorHex
    }
}

@Composable
fun PreviewScreen(vm: EditorViewModel) {
    val meta = vm.meta ?: run {
        OpenFirstPane()
        return
    }
    val files = remember(meta) {
        meta.layoutNodes.map { it.file }.distinct()
            .filter { file ->
                val base = file.substringAfterLast('/')
                !base.startsWith("abc_") && !base.startsWith("notification_") &&
                    !base.startsWith("select_dialog")
            }
            .sortedWith(
                compareBy<String> { file ->
                    val base = file.substringAfterLast('/')
                    when {
                        base == "activity_login.xml" -> 0
                        base == "activity_main.xml" -> 1
                        base.contains("floating") -> 2
                        base.contains("activity") -> 3
                        else -> 4
                    }
                }.thenBy { it }
            )
    }
    var selectedFile by rememberSaveable(files.firstOrNull() ?: "") { mutableStateOf(files.firstOrNull() ?: "") }
    if (selectedFile.isBlank() || selectedFile !in files) {
        selectedFile = files.firstOrNull() ?: ""
    }
    val nodes = remember(meta, selectedFile) {
        meta.layoutNodes.filter { it.file == selectedFile }
    }
    var selectedKey by rememberSaveable(selectedFile) { mutableStateOf<String?>(null) }
    val selected = nodes.firstOrNull { it.key == selectedKey }
    var showTextColor by remember { mutableStateOf(false) }
    var showBgColor by remember { mutableStateOf(false) }
    var editDrawable by remember { mutableStateOf<com.loaderforge.editor.core.XmlColorItem?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionTitle(
                "View & Edit — live preview",
                "Element par tap karo, drag karke jagah badlo, wahi se text/rang/size badlo"
            )
            if (files.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    files.forEach { file ->
                        FilterChip(
                            selected = selectedFile == file,
                            onClick = { selectedFile = file },
                            label = { Text(file.substringAfterLast('/').removeSuffix(".xml")) }
                        )
                    }
                }
            }
        }

        item {
            val buttons = nodes.filter { it.tag.equals("Button", ignoreCase = true) }
            if (buttons.isNotEmpty()) {
                SectionTitle(
                    "Buttons — background colour",
                    "START / LOGIN jaise buttons ke rang yahan se seedha badlo"
                )
                Panel {
                    buttons.forEach { btn ->
                        val btnText = previewText(vm, btn)
                        Text(
                            "$btnText · ${btn.file.substringAfterLast('/').removeSuffix(".xml")}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        if (btn.drawableColors.isEmpty() && btn.bgXmlColorKey == null) {
                            Text(
                                "Is button ka background solid/gradient drawable nahi mila — neeche preview mein tap karke dekho.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        btn.drawableColors.forEach { entry ->
                            val curHex = vm.xmlColorEdits[entry.key] ?: entry.hex
                            val label = when {
                                entry.tag.equals("stroke", ignoreCase = true) -> "Border colour"
                                entry.tag.equals("solid", ignoreCase = true) -> "Background colour"
                                entry.tag.equals("gradient", ignoreCase = true) &&
                                    entry.attrName.contains("start", ignoreCase = true) ->
                                    "Background gradient start colour"
                                entry.tag.equals("gradient", ignoreCase = true) ->
                                    "Background gradient end colour"
                                else -> "${entry.tag} ${entry.attrName}"
                            }
                            Row(
                                Modifier.padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .size(28.dp)
                                        .background(Color(Utils.colorInt(curHex)), CircleShape)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                        .clickable { editDrawable = entry }
                                )
                                Text(
                                    "$label · ${curHex.uppercase(Locale.US)}",
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 8.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                TextButton(onClick = { editDrawable = entry }) { Text("Change") }
                            }
                        }
                        if (btn.bgXmlColorKey != null) {
                            TextButton(
                                onClick = {
                                    selectedKey = btn.key
                                    showBgColor = true
                                }
                            ) { Text("Background colour change karo") }
                        }
                        TextButton(onClick = { selectedKey = btn.key }) {
                            Text("Is button ko preview mein select karke text/rang edit karo")
                        }
                    }
                }
            }
        }

        item {
            if (nodes.isEmpty()) {
                Panel {
                    Text("Is layout ka preview nahi ban saka. Text/Colours tabs se edits karo.")
                }
            } else {
                BoxWithConstraints {
                    val frameScale = (maxWidth.value / 360f).coerceIn(0.6f, 1.4f)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp, MaterialTheme.colorScheme.outline
                        )
                    ) {
                        Column(
                            Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            nodes.forEach { node ->
                                PreviewNode(
                                    vm = vm,
                                    node = node,
                                    frameScale = frameScale,
                                    selected = node.key == selectedKey,
                                    onSelect = { selectedKey = node.key }
                                )
                            }
                        }
                    }
                }
                Text(
                    "Preview approximate hai — asal position build ke baad dikhegi. Drag karke element slide karo, chhodo to wahi set.",
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            val node = selected
            if (node == null) {
                Panel {
                    Text("Upar preview mein koi element tap karo — uska text, rang, size aur jagah yahin edit hoga.")
                }
            } else {
                NodeEditorPanel(
                    vm = vm,
                    node = node,
                    onChangeTextColor = { showTextColor = true },
                    onChangeBgColor = { showBgColor = true },
                    onChangeDrawableColor = { editDrawable = it }
                )
            }
        }
    }

    val sel = selected
    if (sel != null && showTextColor) {
        ColorValueDialog(
            title = "Text colour",
            initial = previewColor(vm, sel) ?: "#FFFFFFFF",
            onDismiss = { showTextColor = false },
            onSave = { hex ->
                when {
                    sel.colorName != null -> vm.setColorEdit(sel.colorName, hex)
                    sel.xmlColorKey != null && sel.textColorHex != null ->
                        vm.setXmlColorEdit(sel.xmlColorKey, hex, sel.textColorHex)
                }
                showTextColor = false
            }
        )
    }
    editDrawable?.let { entry ->
        ColorValueDialog(
            title = entry.attrName,
            initial = vm.xmlColorEdits[entry.key] ?: entry.hex,
            onDismiss = { editDrawable = null },
            onSave = { hex ->
                vm.setXmlColorEdit(entry.key, hex, entry.hex)
                editDrawable = null
            }
        )
    }
    if (sel != null && showBgColor && sel.bgXmlColorKey != null && sel.backgroundHex != null) {
        ColorValueDialog(
            title = "Background colour",
            initial = sel.backgroundHex,
            onDismiss = { showBgColor = false },
            onSave = { hex ->
                vm.setXmlColorEdit(sel.bgXmlColorKey, hex, sel.backgroundHex)
                showBgColor = false
            }
        )
    }
}

@Composable
private fun PreviewNode(
    vm: EditorViewModel,
    node: LayoutNodeItem,
    frameScale: Float,
    selected: Boolean,
    onSelect: () -> Unit
) {
    var dragX by remember(node.key) { mutableFloatStateOf(0f) }
    var dragY by remember(node.key) { mutableFloatStateOf(0f) }
    val committed = vm.nodeOffsets[node.key] ?: (0f to 0f)
    val totalDxDp = committed.first + dragX / frameScale
    val totalDyDp = committed.second + dragY / frameScale
    val scale = vm.nodeScales[node.key] ?: 1f
    val text = previewText(vm, node)
    val colorHex = previewColor(vm, node)
    val textColor = if (colorHex != null) Color(Utils.colorInt(colorHex)) else MaterialTheme.colorScheme.onSurface
    val solidEntry = node.drawableColors.firstOrNull { it.tag.equals("solid", ignoreCase = true) }
    val strokeEntry = node.drawableColors.firstOrNull { it.tag.equals("stroke", ignoreCase = true) }
    val gradEntry = node.drawableColors.firstOrNull { it.tag.equals("gradient", ignoreCase = true) }
    val bgHex = when {
        node.bgXmlColorKey != null -> vm.xmlColorEdits[node.bgXmlColorKey] ?: node.backgroundHex
        solidEntry != null -> vm.xmlColorEdits[solidEntry.key] ?: solidEntry.hex
        gradEntry != null -> vm.xmlColorEdits[gradEntry.key] ?: gradEntry.hex
        else -> node.backgroundHex
    }
    val borderHex = strokeEntry?.let { vm.xmlColorEdits[it.key] ?: it.hex }
        ?: gradEntry?.let { vm.xmlColorEdits[it.key] ?: it.hex }
    val styleFlag = vm.nodeTextStyles[node.key] ?: node.textStyleFlags
    val isButton = node.tag.equals("Button", ignoreCase = true)
    val shape = RoundedCornerShape(if (isButton) 24.dp else 10.dp)
    val bgColor = when {
        bgHex != null -> Color(Utils.colorInt(bgHex))
        isButton -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }

    val hidden = node.key in vm.hiddenNodes
    Box(
        Modifier
            .offset(
                x = ((node.marginStartDp + totalDxDp) * frameScale).dp,
                y = ((node.marginTopDp + totalDyDp) * frameScale).dp
            )
            .background(bgColor.copy(alpha = if (hidden) 0.25f else bgColor.alpha), shape)
            .border(
                when {
                    hidden -> 2.dp
                    selected -> 2.dp
                    borderHex != null -> 2.dp
                    else -> 1.dp
                },
                when {
                    hidden -> MaterialTheme.colorScheme.error
                    selected -> MaterialTheme.colorScheme.primary
                    borderHex != null -> Color(Utils.colorInt(borderHex))
                    else -> MaterialTheme.colorScheme.outline
                },
                shape
            )
            .pointerInput(node.key) {
                detectTapGestures(onTap = { onSelect() })
            }
            .pointerInput(node.key) {
                detectDragGestures(
                    onDragStart = { onSelect() },
                    onDragEnd = {
                        val base = vm.nodeOffsets[node.key] ?: (0f to 0f)
                        vm.setNodeOffset(
                            node.key,
                            base.first + dragX / frameScale,
                            base.second + dragY / frameScale
                        )
                        dragX = 0f
                        dragY = 0f
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        dragX += amount.x.toDp().value
                        dragY += amount.y.toDp().value
                    }
                )
            }
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        if (hidden) {
            Text(
                "HIDDEN · ${node.tag}" + if (text.isNotBlank()) " · $text" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else if (node.isContainer) {
            Text(
                "Container · @drawable/${node.backgroundName ?: "?"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else if (node.imageName != null && text.isBlank()) {
            Text(
                "Image · ${node.imageName}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Text(
                text.ifBlank { node.imageName ?: node.tag },
                color = textColor,
                fontSize = (((node.textSizeSp ?: 14f) * scale) * frameScale).coerceAtLeast(9f).sp,
                fontWeight = if (styleFlag == 1 || styleFlag == 3) FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (styleFlag == 2 || styleFlag == 3) FontStyle.Italic else FontStyle.Normal,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NodeEditorPanel(
    vm: EditorViewModel,
    node: LayoutNodeItem,
    onChangeTextColor: () -> Unit,
    onChangeBgColor: () -> Unit,
    onChangeDrawableColor: (XmlColorItem) -> Unit
) {
    val currentText = previewText(vm, node)
    var draft by remember(node.key) { mutableStateOf(currentText) }
    val colorHex = previewColor(vm, node)
    val offset = vm.nodeOffsets[node.key] ?: (0f to 0f)
    val zoom = vm.nodeScales[node.key] ?: 1f
    val style = vm.nodeTextStyles[node.key] ?: -1
    val textEdited = currentText != node.text
    val colorEdited = when {
        node.colorName != null -> vm.colorEdits.containsKey(node.colorName)
        node.xmlColorKey != null -> vm.xmlColorEdits.containsKey(node.xmlColorKey)
        else -> false
    }

    SectionTitle(node.tag, "${node.file.substringAfterLast('/')} · element #${node.elementIndex}")
    Panel {
        if (node.text.isNotBlank() || node.stringName != null || node.xmlTextKey != null) {
            OutlinedTextField(
                value = draft,
                onValueChange = { value ->
                    draft = value
                    when {
                        node.stringName != null -> vm.setStringEdit(node.stringName, value)
                        node.xmlTextKey != null -> vm.setXmlTextEdit(node.xmlTextKey, value, node.text)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Text — turant preview mein badlega") },
                shape = RoundedCornerShape(12.dp)
            )
            if (textEdited) {
                TextButton(onClick = {
                    draft = node.text
                    if (node.stringName != null) vm.clearStringEdit(node.stringName)
                    if (node.xmlTextKey != null) vm.clearXmlTextEdit(node.xmlTextKey)
                }) { Text("Reset text") }
            }
        }
        if (node.imageName != null) {
            Text(
                "Image: ${node.imageName} (Media tab se badlo)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            Modifier.padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Hide element",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Spin ring / animation wala element yahan se poori tarah hata sakte ho.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = node.key in vm.hiddenNodes,
                onCheckedChange = { vm.toggleNodeHidden(node.key) }
            )
        }

        if (colorHex != null) {
            Row(
                Modifier.padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(30.dp)
                        .background(Color(Utils.colorInt(colorHex)), CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                )
                Column(
                    Modifier
                        .weight(1f)
                        .padding(start = 10.dp)
                ) {
                    Text(
                        "Text colour ${colorHex.uppercase(Locale.US)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (node.colorName != null) {
                        Text(
                            "@color/${node.colorName} — shared colour, sab jagah lagega",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(onClick = onChangeTextColor) { Text("Change") }
                if (colorEdited) {
                    TextButton(onClick = {
                        if (node.colorName != null) vm.clearColorEdit(node.colorName)
                        if (node.xmlColorKey != null) vm.clearXmlColorEdit(node.xmlColorKey)
                    }) { Text("Reset") }
                }
            }
        }

        if (node.backgroundHex != null || node.backgroundName != null) {
            Row(
                Modifier.padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(30.dp)
                        .background(
                            if (node.backgroundHex != null) {
                                Color(Utils.colorInt(node.backgroundHex))
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            CircleShape
                        )
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                )
                Column(
                    Modifier
                        .weight(1f)
                        .padding(start = 10.dp)
                ) {
                    Text(
                        "Background${if (node.backgroundHex != null) " ${node.backgroundHex.uppercase(Locale.US)}" else ""}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (node.backgroundName != null && node.bgXmlColorKey == null) {
                        Text(
                            "@drawable/${node.backgroundName} — rang Colours/Popup mein badlo",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (node.bgXmlColorKey != null && node.backgroundHex != null) {
                    TextButton(onClick = onChangeBgColor) { Text("Change") }
                }
            }
        }

        node.drawableColors.forEach { entry ->
            val editedHex = vm.xmlColorEdits[entry.key]
            val curHex = editedHex ?: entry.hex
            val label = when {
                entry.tag.equals("stroke", ignoreCase = true) -> "Border colour"
                entry.tag.equals("solid", ignoreCase = true) -> "Background colour"
                entry.tag.equals("gradient", ignoreCase = true) &&
                    entry.attrName.contains("start", ignoreCase = true) -> when {
                    node.isContainer -> "Border gradient start colour"
                    node.tag.equals("Button", ignoreCase = true) -> "Button background gradient start colour"
                    else -> "Gradient start colour"
                }
                entry.tag.equals("gradient", ignoreCase = true) -> when {
                    node.isContainer -> "Border gradient end colour"
                    node.tag.equals("Button", ignoreCase = true) -> "Button background gradient end colour"
                    else -> "Gradient end colour"
                }
                else -> "${entry.tag} ${entry.attrName}"
            }
            Row(
                Modifier.padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(30.dp)
                        .background(Color(Utils.colorInt(curHex)), CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                )
                Column(
                    Modifier
                        .weight(1f)
                        .padding(start = 10.dp)
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "${entry.file.substringAfterLast('/')} · ${curHex.uppercase(Locale.US)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(onClick = { onChangeDrawableColor(entry) }) { Text("Change") }
                if (editedHex != null) {
                    TextButton(onClick = { vm.clearXmlColorEdit(entry.key) }) { Text("Reset") }
                }
            }
        }

        Text(
            "Zoom: ${(zoom * 100).toInt()}%",
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
        Slider(
            value = zoom,
            onValueChange = { vm.setNodeScale(node.key, it) },
            valueRange = 0.5f..2f,
            steps = 29
        )
        Text(
            "Position X: ${offset.first.toInt()}dp · Y: ${offset.second.toInt()}dp (ya preview mein drag karo)",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
        Slider(
            value = offset.first,
            onValueChange = { vm.setNodeOffset(node.key, it, offset.second) },
            valueRange = -150f..150f,
            steps = 59
        )
        Slider(
            value = offset.second,
            onValueChange = { vm.setNodeOffset(node.key, offset.first, it) },
            valueRange = -150f..150f,
            steps = 59
        )
        if (offset.first != 0f || offset.second != 0f || zoom != 1f) {
            TextButton(onClick = { vm.setNodeOffset(node.key, 0f, 0f); vm.setNodeScale(node.key, 1f) }) {
                Text("Reset position & zoom")
            }
        }

        Text(
            "Text style",
            modifier = Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(-1 to "Keep", 0 to "Normal", 1 to "Bold", 2 to "Italic", 3 to "Bold italic")
                .forEach { (value, label) ->
                    FilterChip(
                        selected = style == value,
                        onClick = { vm.setNodeTextStyle(node.key, value) },
                        label = { Text(label) }
                    )
                }
        }
        if (vm.nodeTextStyles.containsKey(node.key)) {
            TextButton(onClick = { vm.setNodeTextStyle(node.key, -1) }) { Text("Reset style") }
        }
    }
}
