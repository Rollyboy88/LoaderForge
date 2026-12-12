package com.loaderforge.editor.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.loaderforge.editor.ui.screens.BrandScreen
import com.loaderforge.editor.ui.screens.BuildScreen
import com.loaderforge.editor.ui.screens.ColorScreen
import com.loaderforge.editor.ui.screens.LinksScreen
import com.loaderforge.editor.ui.screens.MediaScreen
import com.loaderforge.editor.ui.screens.OpenScreen
import com.loaderforge.editor.ui.screens.PopupScreen
import com.loaderforge.editor.ui.screens.PreviewScreen
import com.loaderforge.editor.ui.screens.TextScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(vm: EditorViewModel) {
    val snackbar = remember { SnackbarHostState() }
    var tabKey by rememberSaveable { mutableStateOf("Open") }
    val hasPopup = vm.meta?.popupLayouts?.isNotEmpty() == true
    val tabs = buildList {
        add("Open")
        add("Brand")
        add("Text")
        add("Colours")
        add("Media")
        add("Preview")
        if (hasPopup) add("Popup")
        add("All")
        add("Build")
    }
    val tabIndex = tabs.indexOf(tabKey).coerceAtLeast(0)

    LaunchedEffect(tabs) {
        if (tabKey !in tabs) tabKey = "Open"
    }

    val message = vm.message
    LaunchedEffect(message) {
        if (!message.isNullOrBlank()) {
            snackbar.showSnackbar(message)
            vm.dismissMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "LoaderForge",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            vm.meta?.displayName?.takeIf { it.isNotBlank() }
                                ?: "on-device loader customiser",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            ScrollableTabRow(
                selectedTabIndex = tabIndex,
                edgePadding = 8.dp,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                tabs.forEach { title ->
                    Tab(
                        selected = tabKey == title,
                        onClick = { tabKey = title },
                        text = { Text(title) }
                    )
                }
            }
            Box(Modifier.weight(1f)) {
                when (tabKey) {
                    "Open" -> OpenScreen(vm)
                    "Brand" -> BrandScreen(vm)
                    "Text" -> TextScreen(vm)
                    "Colours" -> ColorScreen(vm)
                    "Media" -> MediaScreen(vm)
                    "Preview" -> PreviewScreen(vm)
                    "Popup" -> PopupScreen(vm)
                    "All" -> LinksScreen(vm)
                    else -> BuildScreen(vm)
                }
            }
        }
    }
}
