package com.loaderforge.editor.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.loaderforge.editor.core.ColorResItem
import com.loaderforge.editor.core.StringResItem
import com.loaderforge.editor.core.Utils
import com.loaderforge.editor.core.XmlColorItem
import com.loaderforge.editor.core.XmlTextItem
import com.loaderforge.editor.ui.ColorValueDialog
import com.loaderforge.editor.ui.EditValueDialog
import com.loaderforge.editor.ui.EditorViewModel
import com.loaderforge.editor.ui.OpenFirstPane
import com.loaderforge.editor.ui.Panel
import com.loaderforge.editor.ui.SectionTitle
import java.util.Locale

@Composable
fun PopupScreen(vm: EditorViewModel) {
    val meta = vm.meta ?: run {
        OpenFirstPane()
        return
    }
    if (meta.popupLayouts.isEmpty()) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            SectionTitle("Popup", "Is APK mein koi popup/menu layout detect nahi hua")
            Panel {
                Text("Jis loader mein game ke andar popup aata hai, usi mein ye tab dikhega.")
            }
        }
        return
    }

    var editString by remember { mutableStateOf<StringResItem?>(null) }
    var editXmlText by remember { mutableStateOf<XmlTextItem?>(null) }
    var editResColor by remember { mutableStateOf<ColorResItem?>(null) }
    var editXmlColor by remember { mutableStateOf<XmlColorItem?>(null) }
    var editOverlay by remember { mutableStateOf<String?>(null) }

    val popupXmlTexts = remember(meta) {
        meta.xmlTexts.filter { it.file in meta.popupLayouts }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionTitle(
                "Popup / floating menu",
                meta.popupLayouts.joinToString(", ") { it.substringAfterLast('/') }
            )
            Panel {
                Text(
                    "Yahan popup ka title, menu texts, size, rang aur style badlo — sab isi popup par apply hoga.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            SectionTitle("Title & texts", "Popup ke saare labels — ESP title bhi yahin hai")
        }
        items(meta.popupStrings, key = { "s_" + it.name }) { item ->
            val edited = vm.stringEdits[item.name]
            PopupTextRow(
                title = item.name,
                value = edited ?: item.value,
                edited = edited != null,
                onClick = { editString = item },
                onReset = edited?.let { { vm.clearStringEdit(item.name) } }
            )
        }
        items(popupXmlTexts, key = { "x_" + it.key }) { item ->
            val edited = vm.xmlTextEdits[item.key]
            PopupTextRow(
                title = "${item.file.substringAfterLast('/')} · ${item.attrName}",
                value = edited ?: item.value,
                edited = edited != null,
                onClick = { editXmlText = item },
                onReset = edited?.let { { vm.clearXmlTextEdit(item.key) } }
            )
        }
        if (meta.popupStrings.isEmpty() && popupXmlTexts.isEmpty()) {
            item {
                Text(
                    "Popup ke koi text nahi mile — texts All tab mein Find & Replace se badal sakte ho.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            SectionTitle("Popup size", "Horizontal aur vertical alag-alag badlo")
            Panel {
                Text(
                    "Horizontal (chaudai): ${(vm.popupWidthScale * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Slider(
                    value = vm.popupWidthScale,
                    onValueChange = { vm.popupWidthScale = it },
                    valueRange = 0.5f..2f,
                    steps = 29
                )
                Text(
                    "Vertical (lambai): ${(vm.popupHeightScale * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Slider(
                    value = vm.popupHeightScale,
                    onValueChange = { vm.popupHeightScale = it },
                    valueRange = 0.5f..2f,
                    steps = 29
                )
                TextButton(
                    onClick = {
                        vm.popupWidthScale = 1f
                        vm.popupHeightScale = 1f
                    }
                ) { Text("Reset size (100%)") }
            }
        }

        item {
            SectionTitle("Colours", "Border, background, text aur checkbox ke rang")
        }
        items(meta.popupColorNames, key = { "c_" + it }) { name ->
            val res = meta.colors.firstOrNull { it.name == name }
            if (res != null) {
                val edited = vm.colorEdits[name]
                PopupColorRow(
                    title = "@color/$name",
                    hex = edited ?: res.hex,
                    edited = edited != null,
                    onClick = { editResColor = res },
                    onReset = edited?.let { { vm.clearColorEdit(name) } }
                )
            }
        }
        items(meta.popupColors, key = { "xc_" + it.key }) { item ->
            val edited = vm.xmlColorEdits[item.key]
            PopupColorRow(
                title = "${item.file.substringAfterLast('/')} · ${item.tag} ${item.attrName}",
                hex = edited ?: item.hex,
                edited = edited != null,
                onClick = { editXmlColor = item },
                onReset = edited?.let { { vm.clearXmlColorEdit(item.key) } }
            )
        }

        item {
            SectionTitle("Text style", "Sirf popup ke texts par apply hoga")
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
                            selected = vm.popupTextStyle == value,
                            onClick = { vm.popupTextStyle = value },
                            label = { Text(label) }
                        )
                    }
                }
                Text(
                    "Game screen par dikhne wala ESP watermark/title agar code mein hard-coded hai " +
                        "to All tab mein wahi purana text Find karke naya daal do.",
                    modifier = Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (meta.hasOverlayWatermark || meta.hasOverlayExpire) {
            item {
                SectionTitle(
                    "Game screen overlay",
                    "Watermark aur expiry date text ke rang — game ke andar jo dikhta hai"
                )
                Panel {
                    if (meta.hasOverlayWatermark) {
                        OverlayColorRow(
                            label = "Watermark text",
                            sub = meta.overlayWatermarkText ?: "Loader watermark",
                            currentHex = vm.overlayWatermarkColor,
                            onChange = { editOverlay = "wm" },
                            onReset = { vm.updateOverlayWatermarkColor(null) }
                        )
                    }
                    if (meta.hasOverlayExpire) {
                        OverlayColorRow(
                            label = "Expiry date text",
                            sub = "EXPIRE: … wali line",
                            currentHex = vm.overlayExpiryColor,
                            onChange = { editOverlay = "ex" },
                            onReset = { vm.updateOverlayExpiryColor(null) }
                        )
                    }
                    Text(
                        "Ye rang game screen par draw hone wale texts ke hain. Build time par code mein set hote hain.",
                        modifier = Modifier.padding(top = 6.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    editString?.let { item ->
        EditValueDialog(
            title = item.name,
            label = "Popup text",
            initial = vm.stringEdits[item.name] ?: item.value,
            onDismiss = { editString = null },
            onSave = { value ->
                vm.setStringEdit(item.name, value)
                editString = null
            }
        )
    }
    editXmlText?.let { item ->
        EditValueDialog(
            title = item.attrName,
            label = "Popup text",
            initial = vm.xmlTextEdits[item.key] ?: item.value,
            onDismiss = { editXmlText = null },
            onSave = { value ->
                vm.setXmlTextEdit(item.key, value, item.value)
                editXmlText = null
            }
        )
    }
    editResColor?.let { item ->
        ColorValueDialog(
            title = "@color/${item.name}",
            initial = vm.colorEdits[item.name] ?: item.hex,
            onDismiss = { editResColor = null },
            onSave = { hex ->
                vm.setColorEdit(item.name, hex)
                editResColor = null
            }
        )
    }
    editXmlColor?.let { item ->
        ColorValueDialog(
            title = item.attrName,
            initial = vm.xmlColorEdits[item.key] ?: item.hex,
            onDismiss = { editXmlColor = null },
            onSave = { hex ->
                vm.setXmlColorEdit(item.key, hex, item.hex)
                editXmlColor = null
            }
        )
    }
    editOverlay?.let { which ->
        val current = if (which == "wm") vm.overlayWatermarkColor else vm.overlayExpiryColor
        ColorValueDialog(
            title = if (which == "wm") "Watermark colour" else "Expiry colour",
            initial = current ?: "#FFFFA000",
            onDismiss = { editOverlay = null },
            onSave = { hex ->
                if (which == "wm") vm.updateOverlayWatermarkColor(hex) else vm.updateOverlayExpiryColor(hex)
                editOverlay = null
            }
        )
    }
}

@Composable
private fun OverlayColorRow(
    label: String,
    sub: String,
    currentHex: String?,
    onChange: () -> Unit,
    onReset: () -> Unit
) {
    Row(
        Modifier.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(30.dp)
                .background(
                    if (currentHex != null) Color(Utils.colorInt(currentHex)) else Color.Transparent,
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
                label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                if (currentHex != null) "$sub · ${currentHex.uppercase(Locale.US)}" else "$sub · default",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        TextButton(onClick = onChange) { Text("Change") }
        if (currentHex != null) {
            TextButton(onClick = onReset) { Text("Reset") }
        }
    }
}

@Composable
private fun PopupTextRow(
    title: String,
    value: String,
    edited: Boolean,
    onClick: () -> Unit,
    onReset: (() -> Unit)?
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
                    if (edited) {
                        Text(
                            "EDITED",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Text(
                    value,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onReset != null) {
                TextButton(onClick = onReset) { Text("Reset") }
            }
        }
    }
}

@Composable
private fun PopupColorRow(
    title: String,
    hex: String,
    edited: Boolean,
    onClick: () -> Unit,
    onReset: (() -> Unit)?
) {
    val normalized = Utils.normalizeHex(hex)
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
                    .size(28.dp)
                    .background(
                        if (normalized != null) Color(Utils.colorInt(normalized)) else Color.Transparent,
                        CircleShape
                    )
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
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
                    hex.uppercase(Locale.US),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            if (onReset != null) {
                TextButton(onClick = onReset) { Text("Reset") }
            }
        }
    }
}
