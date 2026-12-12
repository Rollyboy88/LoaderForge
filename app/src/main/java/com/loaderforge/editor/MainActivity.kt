package com.loaderforge.editor

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.loaderforge.editor.core.Utils
import com.loaderforge.editor.ui.EditorScreen
import com.loaderforge.editor.ui.EditorViewModel
import com.loaderforge.editor.ui.theme.LoaderForgeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val handleIntent = savedInstanceState == null
        setContent {
            LoaderForgeTheme {
                val vm: EditorViewModel = viewModel()
                if (handleIntent) {
                    LaunchedEffect(Unit) {
                        importIntentApk(vm)
                    }
                }
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    EditorScreen(vm)
                }
            }
        }
    }

    private suspend fun importIntentApk(vm: EditorViewModel) {
        val intent = intent ?: return
        val uri: Uri = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            else -> null
        } ?: return
        val file = withContext(Dispatchers.IO) {
            try {
                val display = Utils.displayName(this@MainActivity, uri) ?: "shared.apk"
                var name = Utils.safeFileName(display)
                if (!name.lowercase(Locale.US).endsWith(".apk")) name = "$name.apk"
                val dir = File(cacheDir, "imports").apply { mkdirs() }
                val dst = File(dir, "${System.currentTimeMillis()}_$name")
                Utils.copyUriToFile(this@MainActivity, uri, dst)
                dst
            } catch (_: Throwable) {
                null
            }
        }
        if (file != null) {
            vm.openApk(file)
        } else {
            vm.showMessage("Could not import the shared file")
        }
    }
}
