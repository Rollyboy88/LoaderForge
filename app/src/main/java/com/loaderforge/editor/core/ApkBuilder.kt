package com.loaderforge.editor.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.android.apksig.ApkSigner
import com.android.apksig.ApkVerifier
import com.android.tools.smali.baksmali.Baksmali
import com.android.tools.smali.baksmali.BaksmaliOptions
import com.android.tools.smali.dexlib2.DexFileFactory
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.smali.Smali
import com.android.tools.smali.smali.SmaliOptions
import com.reandroid.apk.ApkModule
import com.reandroid.apk.ResFile
import com.reandroid.archive.ByteInputSource
import com.reandroid.archive.InputSource
import com.reandroid.arsc.chunk.PackageBlock
import com.reandroid.arsc.chunk.xml.AndroidManifestBlock
import com.reandroid.arsc.chunk.xml.ResXmlAttribute
import com.reandroid.arsc.chunk.xml.ResXmlElement
import com.reandroid.arsc.value.DataType
import com.reandroid.dex.model.DexFile as ArscDexFile
import com.reandroid.dex.sections.SectionType
import com.reandroid.graphics.AndroidColor
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Files
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.util.Locale
import java.util.zip.ZipFile
import kotlin.math.max

class ApkBuilder(private val context: Context) {

    data class Result(val output: File, val warnings: List<String>)

    private companion object {
        val PACKAGE_REGEX = Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$")
        val NODE_SCALABLE_ATTRS = setOf(
            "textsize", "layout_width", "layout_height", "width", "height",
            "minwidth", "minheight", "maxwidth", "maxheight",
            "padding", "paddingstart", "paddingend", "paddingleft", "paddingright",
            "paddingtop", "paddingbottom",
            "layout_margin", "layout_margintop", "layout_marginbottom",
            "layout_marginstart", "layout_marginend", "layout_marginleft", "layout_marginright"
        )

        const val MUSIC_HELPER_SMALI = """
.class public Lcom/loaderforge/music/MusicHelper;
.super Ljava/lang/Object;
.source "LoaderForge"

# static fields
.field private static app:Landroid/app/Application;
.field private static player:Landroid/media/MediaPlayer;
.field private static registered:Z
.field private static started:I

# direct methods
.method public constructor <init>()V
    .locals 0

    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    return-void
.end method

.method public static declared-synchronized init(Landroid/app/Application;)V
    .locals 2

    sget-boolean v0, Lcom/loaderforge/music/MusicHelper;->registered:Z

    if-eqz v0, :cond_0

    return-void

    :cond_0
    const/4 v0, 0x1

    sput-boolean v0, Lcom/loaderforge/music/MusicHelper;->registered:Z

    sput-object p0, Lcom/loaderforge/music/MusicHelper;->app:Landroid/app/Application;

    new-instance v0, Lcom/loaderforge/music/MusicHelper__INNER__;

    invoke-direct {v0}, Lcom/loaderforge/music/MusicHelper__INNER__;-><init>()V

    invoke-virtual {p0, v0}, Landroid/app/Application;->registerActivityLifecycleCallbacks(Landroid/app/Application__DLR__ActivityLifecycleCallbacks;)V

    return-void
.end method

.method static declared-synchronized onStarted()V
    .locals 2

    sget v0, Lcom/loaderforge/music/MusicHelper;->started:I

    add-int/lit8 v0, v0, 0x1

    sput v0, Lcom/loaderforge/music/MusicHelper;->started:I

    const/4 v1, 0x1

    if-eq v0, v1, :cond_0

    return-void

    :cond_0
    invoke-static {}, Lcom/loaderforge/music/MusicHelper;->startMusic()V

    return-void
.end method

.method static declared-synchronized onStopped()V
    .locals 2

    sget v0, Lcom/loaderforge/music/MusicHelper;->started:I

    add-int/lit8 v0, v0, -0x1

    if-ltz v0, :cond_0

    goto :goto_0

    :cond_0
    const/4 v0, 0x0

    :goto_0
    sput v0, Lcom/loaderforge/music/MusicHelper;->started:I

    if-eqz v0, :cond_1

    return-void

    :cond_1
    invoke-static {}, Lcom/loaderforge/music/MusicHelper;->stopMusic()V

    return-void
.end method

.method private static startMusic()V
    .locals 4

    sget-object v0, Lcom/loaderforge/music/MusicHelper;->player:Landroid/media/MediaPlayer;

    if-eqz v0, :cond_0

    return-void

    :cond_0
    :try_start_0
    sget-object v0, Lcom/loaderforge/music/MusicHelper;->app:Landroid/app/Application;

    invoke-virtual {v0}, Landroid/content/Context;->getAssets()Landroid/content/res/AssetManager;

    move-result-object v0

    const-string v1, "__ASSET__"

    invoke-virtual {v0, v1}, Landroid/content/res/AssetManager;->openFd(Ljava/lang/String;)Landroid/content/res/AssetFileDescriptor;

    move-result-object v0

    new-instance v1, Landroid/media/MediaPlayer;

    invoke-direct {v1}, Landroid/media/MediaPlayer;-><init>()V

    invoke-virtual {v1, v0}, Landroid/media/MediaPlayer;->setDataSource(Landroid/content/res/AssetFileDescriptor;)V

    invoke-virtual {v0}, Landroid/content/res/AssetFileDescriptor;->close()V

    new-instance v2, Landroid/media/AudioAttributes__DLR__Builder;

    invoke-direct {v2}, Landroid/media/AudioAttributes__DLR__Builder;-><init>()V

    const/4 v3, 0x1

    invoke-virtual {v2, v3}, Landroid/media/AudioAttributes__DLR__Builder;->setUsage(I)Landroid/media/AudioAttributes__DLR__Builder;

    move-result-object v2

    const/4 v3, 0x2

    invoke-virtual {v2, v3}, Landroid/media/AudioAttributes__DLR__Builder;->setContentType(I)Landroid/media/AudioAttributes__DLR__Builder;

    move-result-object v2

    invoke-virtual {v2}, Landroid/media/AudioAttributes__DLR__Builder;->build()Landroid/media/AudioAttributes;

    move-result-object v2

    invoke-virtual {v1, v2}, Landroid/media/MediaPlayer;->setAudioAttributes(Landroid/media/AudioAttributes;)V

    const/4 v2, 0x1

    invoke-virtual {v1, v2}, Landroid/media/MediaPlayer;->setLooping(Z)V

    invoke-virtual {v1}, Landroid/media/MediaPlayer;->prepare()V

    sput-object v1, Lcom/loaderforge/music/MusicHelper;->player:Landroid/media/MediaPlayer;

    invoke-virtual {v1}, Landroid/media/MediaPlayer;->start()V
    :try_end_0
    .catchall {:try_start_0 .. :try_end_0} :catch_0

    return-void

    :catch_0
    move-exception v0

    const/4 v0, 0x0

    sput-object v0, Lcom/loaderforge/music/MusicHelper;->player:Landroid/media/MediaPlayer;

    return-void
.end method

.method private static stopMusic()V
    .locals 2

    sget-object v0, Lcom/loaderforge/music/MusicHelper;->player:Landroid/media/MediaPlayer;

    if-eqz v0, :goto_return

    :try_start_0
    invoke-virtual {v0}, Landroid/media/MediaPlayer;->stop()V

    invoke-virtual {v0}, Landroid/media/MediaPlayer;->release()V
    :try_end_0
    .catchall {:try_start_0 .. :try_end_0} :catch_0

    goto :goto_null

    :catch_0
    move-exception v1

    :goto_null
    const/4 v0, 0x0

    sput-object v0, Lcom/loaderforge/music/MusicHelper;->player:Landroid/media/MediaPlayer;

    :goto_return
    return-void
.end method
"""

        const val MUSIC_HELPER_INNER_SMALI = """
.class public Lcom/loaderforge/music/MusicHelper__INNER__;
.super Ljava/lang/Object;
.source "LoaderForge"

.implements Landroid/app/Application__DLR__ActivityLifecycleCallbacks;

# direct methods
.method public constructor <init>()V
    .locals 0

    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    return-void
.end method

# virtual methods
.method public onActivityCreated(Landroid/app/Activity;Landroid/os/Bundle;)V
    .locals 0

    return-void
.end method

.method public onActivityDestroyed(Landroid/app/Activity;)V
    .locals 0

    return-void
.end method

.method public onActivityPaused(Landroid/app/Activity;)V
    .locals 0

    return-void
.end method

.method public onActivityResumed(Landroid/app/Activity;)V
    .locals 0

    return-void
.end method

.method public onActivitySaveInstanceState(Landroid/app/Activity;Landroid/os/Bundle;)V
    .locals 0

    return-void
.end method

.method public onActivityStarted(Landroid/app/Activity;)V
    .locals 0

    invoke-static {}, Lcom/loaderforge/music/MusicHelper;->onStarted()V

    return-void
.end method

.method public onActivityStopped(Landroid/app/Activity;)V
    .locals 0

    invoke-static {}, Lcom/loaderforge/music/MusicHelper;->onStopped()V

    return-void
.end method
"""

        const val GETKEY_HELPER_SMALI = """
.class public Lcom/loaderforge/music/GetKeyHelper;
.super Ljava/lang/Object;
.source "LoaderForge"

# direct methods
.method public static install(Landroid/app/Activity;Ljava/lang/String;)V
    .locals 3

    :try_start_0
    invoke-virtual {p0}, Landroid/app/Activity;->getWindow()Landroid/view/Window;

    move-result-object v0

    invoke-virtual {v0}, Landroid/view/Window;->getDecorView()Landroid/view/View;

    move-result-object v0

    const-string v1, "loaderforge_get_key"

    invoke-static {v0, v1}, Lcom/loaderforge/music/GetKeyHelper;->find(Landroid/view/View;Ljava/lang/String;)Landroid/view/View;

    move-result-object v0

    if-eqz v0, :cond_done

    new-instance v1, Lcom/loaderforge/music/GetKeyHelper__DLR__1;

    invoke-direct {v1, p0, p1}, Lcom/loaderforge/music/GetKeyHelper__DLR__1;-><init>(Landroid/app/Activity;Ljava/lang/String;)V

    invoke-virtual {v0, v1}, Landroid/view/View;->setOnClickListener(Landroid/view/View__DLR__OnClickListener;)V

    :cond_done
    :try_end_0
    .catchall {:try_start_0 .. :try_end_0} :catch_0

    return-void

    :catch_0
    move-exception v0

    return-void
.end method

.method private static find(Landroid/view/View;Ljava/lang/String;)Landroid/view/View;
    .locals 5

    invoke-virtual {p0}, Landroid/view/View;->getTag()Ljava/lang/Object;

    move-result-object v0

    if-eqz v0, :cond_check_children

    invoke-virtual {v0, p1}, Ljava/lang/Object;->equals(Ljava/lang/Object;)Z

    move-result v0

    if-nez v0, :cond_found

    :cond_check_children
    instance-of v0, p0, Landroid/view/ViewGroup;

    if-eqz v0, :cond_none

    move-object v0, p0

    check-cast v0, Landroid/view/ViewGroup;

    const/4 v1, 0x0

    :loop_start
    invoke-virtual {v0}, Landroid/view/ViewGroup;->getChildCount()I

    move-result v2

    if-lt v1, v2, :cond_loop_body

    goto :cond_none

    :cond_loop_body
    invoke-virtual {v0, v1}, Landroid/view/ViewGroup;->getChildAt(I)Landroid/view/View;

    move-result-object v2

    invoke-static {v2, p1}, Lcom/loaderforge/music/GetKeyHelper;->find(Landroid/view/View;Ljava/lang/String;)Landroid/view/View;

    move-result-object v2

    if-eqz v2, :cond_next_child

    return-object v2

    :cond_next_child
    add-int/lit8 v1, v1, 0x1

    goto :loop_start

    :cond_found
    return-object p0

    :cond_none
    const/4 v0, 0x0

    return-object v0
.end method
"""

        const val GETKEY_HELPER_INNER_SMALI = """
.class public Lcom/loaderforge/music/GetKeyHelper__DLR__1;
.super Ljava/lang/Object;
.source "LoaderForge"

.implements Landroid/view/View__DLR__OnClickListener;

# instance fields
.field private final act:Landroid/app/Activity;
.field private final url:Ljava/lang/String;

# direct methods
.method public constructor <init>(Landroid/app/Activity;Ljava/lang/String;)V
    .locals 0

    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    iput-object p1, p0, Lcom/loaderforge/music/GetKeyHelper__DLR__1;->act:Landroid/app/Activity;

    iput-object p2, p0, Lcom/loaderforge/music/GetKeyHelper__DLR__1;->url:Ljava/lang/String;

    return-void
.end method

# virtual methods
.method public onClick(Landroid/view/View;)V
    .locals 3

    :try_start_0
    iget-object v0, p0, Lcom/loaderforge/music/GetKeyHelper__DLR__1;->url:Ljava/lang/String;

    invoke-static {v0}, Landroid/net/Uri;->parse(Ljava/lang/String;)Landroid/net/Uri;

    move-result-object v0

    new-instance v1, Landroid/content/Intent;

    const-string v2, "android.intent.action.VIEW"

    invoke-direct {v1, v2, v0}, Landroid/content/Intent;-><init>(Ljava/lang/String;Landroid/net/Uri;)V

    const/high16 v0, 0x10000000

    invoke-virtual {v1, v0}, Landroid/content/Intent;->addFlags(I)Landroid/content/Intent;

    iget-object v0, p0, Lcom/loaderforge/music/GetKeyHelper__DLR__1;->act:Landroid/app/Activity;

    invoke-virtual {v0, v1}, Landroid/app/Activity;->startActivity(Landroid/content/Intent;)V
    :try_end_0
    .catchall {:try_start_0 .. :try_end_0} :catch_0

    return-void

    :catch_0
    move-exception v0

    return-void
.end method
"""
    }

    fun build(
        request: BuildRequest,
        onProgress: (Float, String) -> Unit,
        onLog: (String) -> Unit
    ): Result {
        val input = request.inputApk
        require(input.isFile) { "Input APK does not exist" }
        val output = request.outputApk
        if (output.exists() && output.canonicalFile == input.canonicalFile) {
            throw IllegalArgumentException("Output cannot overwrite the source APK")
        }
        output.parentFile?.mkdirs()

        val workspace = File(context.filesDir, "workspace/build")
        Utils.deleteRecursively(workspace)
        workspace.mkdirs()
        val unsigned = File(workspace, "unsigned.apk")
        val signed = File(workspace, "signed.apk")
        val warnings = ArrayList<String>()
        var minSdk = 24

        onProgress(0.02f, "Opening APK")
        val module = ApkModule.loadApkFile(input)
        try {
            val manifest = module.androidManifestBlock
                ?: throw IllegalStateException("AndroidManifest.xml not found")
            val table = module.tableBlock
                ?: throw IllegalStateException("resources.arsc not found")
            val pkg = table.pickOne()
                ?: throw IllegalStateException("No package found")
            minSdk = manifest.minSdkVersion ?: 24
            val oldPackage = manifest.packageName ?: pkg.name ?: ""
            val newPackage = request.newPackageName?.trim()
                ?.takeIf { it.isNotEmpty() && it != oldPackage }
            if (newPackage != null && !PACKAGE_REGEX.matches(newPackage)) {
                throw IllegalArgumentException("Invalid package name: $newPackage")
            }
            // BGMI/ACE host gate: only com.google.* host packages survive startup.
            // Any other package name makes the game SIGBUS (status=7) ~25s after start.
            val effectivePackage = newPackage ?: oldPackage
            if (effectivePackage.isNotEmpty() && !effectivePackage.startsWith("com.google.")) {
                throw IllegalArgumentException(
                    "BGMI/ACE host gate: package name com.google.* se start hona chahiye " +
                        "(e.g. com.google.codexmaster). Warna game SIGBUS crash karta hai."
                )
            }
            // A package rename also rewrites the old package text in DEX,
            // assets, string resources and native libraries.
            val effectiveReplacements = if (newPackage != null && oldPackage.isNotEmpty()) {
                request.replacements + FindReplace(oldPackage, newPackage, true, true, true, true, true)
            } else {
                request.replacements
            }

            onProgress(0.06f, "Applying app name")
            applyAppName(manifest, pkg, request.appName)

            if (newPackage != null) {
                onProgress(0.09f, "Renaming package")
                applyPackageRename(manifest, pkg, oldPackage, newPackage, warnings)
            }

            onProgress(0.12f, "Applying strings")
            applyStringEdits(pkg, request.stringEdits, request.appName, warnings)
            applyStringResourceReplacements(pkg, effectiveReplacements, onLog)

            onProgress(0.16f, "Applying colours")
            applyColorEdits(pkg, request.colorEdits, warnings)

            onProgress(0.20f, "Scaling dimensions")
            if (request.uiScale != 1f) {
                scaleDimenResources(pkg, request.uiScale)
            }

            onProgress(0.24f, "Editing layouts and XML")
            applyXmlChanges(module, pkg, request, effectiveReplacements, warnings)

            onProgress(0.30f, "Adding GET KEY button")
            if (!request.telegramLink.isNullOrBlank()) {
                applyGetKeyButton(module, table, pkg, request, warnings)
            }

            onProgress(0.42f, "Replacing images and fonts")
            applyFileReplacements(module, request.imageReplacements, request.fontReplacements, request.resizeImages, warnings)

            onProgress(0.50f, "Patching DEX strings")
            applyDexReplacements(module, effectiveReplacements, workspace, onProgress, onLog)

            onProgress(0.64f, "Patching overlay colours")
            applyOverlayColors(module, request, workspace, onLog, warnings)

            onProgress(0.67f, "Adding background song")
            applyBackgroundSong(module, manifest, oldPackage, request, workspace, onLog, warnings)

            onProgress(0.69f, "Wiring GET KEY button")
            if (!request.telegramLink.isNullOrBlank()) {
                applyGetKeyHook(module, manifest, oldPackage, request, workspace, onLog, warnings)
            }

            onProgress(0.68f, "Patching native libraries")
            applyNativeReplacements(module, effectiveReplacements, warnings, onLog)

            onProgress(0.72f, "Patching asset files")
            applyAssetReplacements(module, effectiveReplacements, onLog)

            onProgress(0.78f, "Writing unsigned APK")
            module.setApkSignatureBlock(null)
            removeOldSignatures(module)
            ensureUncompressed(module)
            module.writeApk(unsigned)
        } finally {
            try {
                module.close()
            } catch (_: Throwable) {
            }
        }

        if (!unsigned.isFile || unsigned.length() < 1024L) {
            throw IllegalStateException("APK writer produced an invalid file")
        }

        onProgress(0.86f, "Signing APK")
        Signer(context).sign(unsigned, signed, request.signing, minSdk)
        onProgress(0.94f, "Verifying signature")
        val verified = try {
            ApkVerifier.Builder(signed)
                .setMinCheckedPlatformVersion(minSdk.coerceIn(21, 36))
                .build()
                .verify()
                .isVerified
        } catch (e: Throwable) {
            throw IllegalStateException("Signature verification failed: ${e.message}", e)
        }
        if (!verified) throw IllegalStateException("APK signature verification failed")

        if (output.exists()) output.delete()
        Utils.copyFile(signed, output)
        onProgress(1f, "Done")
        try {
            Utils.deleteRecursively(workspace)
        } catch (_: Throwable) {
        }
        return Result(output, warnings)
    }

    private fun applyAppName(manifest: AndroidManifestBlock, pkg: PackageBlock, appName: String?) {
        if (appName.isNullOrBlank()) return
        manifest.setApplicationLabel(appName)
        val resource = pkg.getResource("string", "app_name") ?: return
        val iterator = resource.iterator(false)
        while (iterator.hasNext()) {
            val entry = iterator.next() ?: continue
            try {
                if (entry.valueType == DataType.STRING || entry.valueType == null) {
                    entry.setDataAsString(appName)
                }
            } catch (_: Throwable) {
            }
        }
    }

    private fun applyStringEdits(
        pkg: PackageBlock,
        edits: Map<String, String>,
        appName: String?,
        warnings: MutableList<String>
    ) {
        for ((name, value) in edits) {
            if (name == "app_name" && !appName.isNullOrBlank()) continue
            val resource = pkg.getResource("string", name)
            if (resource == null) {
                warnings.add("String resource not found: $name")
                continue
            }
            var changed = false
            val iterator = resource.iterator(false)
            while (iterator.hasNext()) {
                val entry = iterator.next() ?: continue
                try {
                    val type = entry.valueType
                    if (type == null || type == DataType.STRING) {
                        entry.setDataAsString(value)
                        changed = true
                    }
                } catch (_: Throwable) {
                }
            }
            if (!changed) warnings.add("Could not edit string: $name")
        }
    }

    private fun applyColorEdits(
        pkg: PackageBlock,
        edits: Map<String, String>,
        warnings: MutableList<String>
    ) {
        for ((name, hex) in edits) {
            val normalized = Utils.normalizeHex(hex)
            if (normalized == null) {
                warnings.add("Invalid colour for $name: $hex")
                continue
            }
            val color = try {
                AndroidColor.parseHex(normalized)
            } catch (_: Throwable) {
                null
            }
            if (color == null) {
                warnings.add("Invalid colour for $name: $hex")
                continue
            }
            val resource = pkg.getResource("color", name)
            if (resource == null) {
                warnings.add("Colour resource not found: $name")
                continue
            }
            var changed = false
            val iterator = resource.iterator(false)
            while (iterator.hasNext()) {
                val entry = iterator.next() ?: continue
                try {
                    val type = entry.valueType
                    if (type != null && type.isColor) {
                        entry.setDataAsColor(color)
                        changed = true
                    }
                } catch (_: Throwable) {
                }
            }
            if (!changed) warnings.add("Could not edit colour: $name")
        }
    }

    private fun scaleDimenResources(pkg: PackageBlock, scale: Float) {
        val iterator = pkg.getResources("dimen")
        while (iterator.hasNext()) {
            val resource = iterator.next() ?: continue
            val entries = resource.iterator(false)
            while (entries.hasNext()) {
                val entry = entries.next() ?: continue
                try {
                    if (entry.valueType != DataType.DIMENSION) continue
                    val value = entry.resValue?.data ?: continue
                    val scaled = Utils.scaleDimension(value, scale) ?: continue
                    entry.setDataAsRaw(DataType.DIMENSION, scaled)
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun applyXmlChanges(
        module: ApkModule,
        pkg: PackageBlock,
        request: BuildRequest,
        effectiveReplacements: List<FindReplace>,
        warnings: MutableList<String>
    ) {
        val replacements = effectiveReplacements.filter { it.inXml }
        val popupPaths = request.popupPaths.toHashSet()
        val popupActive = request.popupPaths.isNotEmpty() &&
            (request.popupWidthScale != 1f || request.popupHeightScale != 1f)
        val resFiles = module.listResFiles()
        for (resFile in resFiles) {
            val path = resFile.filePath ?: continue
            if (!path.startsWith("res/") || !path.endsWith(".xml")) continue
            if (!resFile.isBinaryXml) continue
            var modified = false
            try {
                val doc = resFile.readAsXmlDocument() ?: continue
                doc.setPackageBlock(pkg)
                val root = doc.documentElement ?: continue
                var index = -1
                fun walk(element: ResXmlElement) {
                    index++
                    val myIndex = index
                    val tagName = element.name ?: ""
                    var hasText = tagName.endsWith("TextView") ||
                        tagName.endsWith("Button") ||
                        tagName.endsWith("EditText")
                    val attrList = ArrayList<ResXmlAttribute>()
                    val attrs = element.attributes
                    while (attrs.hasNext()) {
                        val attr = attrs.next() ?: continue
                        attrList.add(attr)
                        val name = attr.name ?: continue
                        if (name == "text" || name == "hint") hasText = true
                        val key = "$path|$myIndex|${attr.nameId}|$name"

                        val textEdit = request.xmlTextEdits[key]
                        if (textEdit != null) {
                            if (applyAttributeValue(attr, textEdit)) modified = true
                        }

                        val colorEdit = request.xmlColorEdits[key]
                        if (colorEdit != null) {
                            val normalized = Utils.normalizeHex(colorEdit)
                            if (normalized != null) {
                                try {
                                    setXmlColor(attr, normalized)
                                    modified = true
                                } catch (_: Throwable) {
                                    warnings.add("Invalid XML colour: $colorEdit ($path)")
                                }
                            }
                        }

                        val scale = when {
                            popupActive && path in popupPaths -> popupScaleFor(
                                name, request.popupWidthScale, request.popupHeightScale
                            )
                            request.uiScale != 1f -> request.uiScale
                            else -> 1f
                        }
                        if (scale != 1f) {
                            try {
                                if (attr.dataType == DataType.DIMENSION) {
                                    val raw = attr.data
                                    val scaled = Utils.scaleDimension(raw, scale)
                                    if (scaled != null) {
                                        attr.setTypeAndData(DataType.DIMENSION, scaled)
                                        modified = true
                                    }
                                }
                            } catch (_: Throwable) {
                            }
                        }

                        if (replacements.isNotEmpty()) {
                            val type = try {
                                attr.dataType
                            } catch (_: Throwable) {
                                null
                            }
                            if (type == DataType.STRING) {
                                val value = try {
                                    attr.valueString
                                } catch (_: Throwable) {
                                    null
                                }
                                if (!value.isNullOrEmpty()) {
                                    var next: String = value ?: ""
                                    for (r in replacements) {
                                        if (r.old.isNotEmpty() && next.contains(r.old)) {
                                            next = next.replace(r.old, r.new)
                                        }
                                    }
                                    if (next != value && applyAttributeValue(attr, next)) {
                                        modified = true
                                    }
                                }
                            } else if (type != null && type.isColor) {
                                val current = try {
                                    attr.valueString
                                } catch (_: Throwable) {
                                    null
                                }
                                if (current != null) {
                                    for (r in replacements) {
                                        if (r.old.equals(current, ignoreCase = true)) {
                                            val normalized = Utils.normalizeHex(r.new)
                                            if (normalized != null) {
                                                try {
                                                    setXmlColor(attr, normalized)
                                                    modified = true
                                                } catch (_: Throwable) {
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    // Visual editor: drag offset + zoom for this element.
                    val nodeKey = "$path|$myIndex"
                    if (request.removeAnimations) {
                        for (a in ArrayList(attrList)) {
                            val an = (a.name ?: "").lowercase(Locale.US)
                            if (an == "animation" || an == "layoutanimation") {
                                try {
                                    if (element.removeAttribute(a)) modified = true
                                } catch (_: Throwable) {
                                }
                            }
                        }
                    }
                    val hideElement = nodeKey in request.hiddenNodes ||
                        (request.removeAnimations && tagName.endsWith("LottieAnimationView"))
                    if (hideElement) {
                        try {
                            element.getOrCreateAndroidAttribute("visibility", 0x010100dc)
                                .setTypeAndData(DataType.DEC, 8)
                            modified = true
                        } catch (_: Throwable) {
                        }
                    }
                    val nodeScale = request.nodeScales[nodeKey]
                    if (nodeScale != null && nodeScale != 1f) {
                        for (a in attrList) {
                            try {
                                val an = (a.name ?: "").lowercase(Locale.US)
                                if (a.dataType == DataType.DIMENSION && an in NODE_SCALABLE_ATTRS) {
                                    val scaled = Utils.scaleDimension(a.data, nodeScale)
                                    if (scaled != null) {
                                        a.setTypeAndData(DataType.DIMENSION, scaled)
                                        modified = true
                                    }
                                }
                            } catch (_: Throwable) {
                            }
                        }
                    }
                    val nodeOffset = request.nodeOffsets[nodeKey]
                    if (nodeOffset != null && (nodeOffset.first != 0f || nodeOffset.second != 0f)) {
                        if (applyNodeOffset(element, attrList, nodeOffset.first, nodeOffset.second)) {
                            modified = true
                        }
                    }

                    val effectiveStyle = request.nodeTextStyles[nodeKey]
                        ?: if (path in popupPaths && request.popupTextStyle in 0..3) {
                            request.popupTextStyle
                        } else {
                            request.textStyle
                        }
                    if (hasText && effectiveStyle in 0..3) {
                        try {
                            val styleAttr = element.getOrCreateAndroidAttribute(
                                "textStyle",
                                0x01010097
                            )
                            styleAttr.setTypeAndData(DataType.DEC, effectiveStyle)
                            modified = true
                        } catch (e: Throwable) {
                            warnings.add("Could not set textStyle in $path (${e.message})")
                        }
                    }
                    val children = element.iterator()
                    while (children.hasNext()) {
                        val node = children.next()
                        if (node is ResXmlElement) walk(node)
                    }
                }
                walk(root)
                if (modified) {
                    doc.refreshFull()
                    val bytes = ByteArrayOutputStream()
                    doc.writeBytes(bytes)
                    val oldSource = module.getZipEntryMap().getInputSource(path)
                    val source = ByteInputSource(bytes.toByteArray(), path)
                    if (oldSource != null) source.copyAttributes(oldSource)
                    module.add(source)
                }
            } catch (e: Throwable) {
                if (modified) {
                    warnings.add("Could not rebuild XML: $path (${e.message})")
                }
            }
        }
    }

    private fun applyNodeOffset(
        element: ResXmlElement,
        attrs: List<ResXmlAttribute>,
        dxDp: Float,
        dyDp: Float
    ): Boolean {
        var changed = false
        fun shift(names: List<String>, createName: String, delta: Float) {
            if (delta == 0f) return
            val existing = attrs.firstOrNull { a ->
                try {
                    a.name?.lowercase(Locale.US) in names && a.dataType == DataType.DIMENSION
                } catch (_: Throwable) {
                    false
                }
            }
            try {
                if (existing != null) {
                    val unit = Utils.dimensionUnit(existing.data)
                    val value = Utils.dimensionValue(existing.data)
                    val next = (value + delta).coerceAtLeast(0f)
                    existing.setTypeAndData(
                        DataType.DIMENSION,
                        Utils.encodeDimension(next, unit)
                    )
                } else {
                    val created = element.getOrCreateAndroidAttribute(createName, 0)
                    created.setTypeAndData(
                        DataType.DIMENSION,
                        Utils.encodeDimension(delta.coerceAtLeast(0f), Utils.UNIT_DIP)
                    )
                }
                changed = true
            } catch (_: Throwable) {
            }
        }
        shift(listOf("layout_marginstart", "layout_marginleft"), "layout_marginStart", dxDp)
        shift(listOf("layout_margintop"), "layout_marginTop", dyDp)
        return changed
    }

    private fun popupScaleFor(name: String, widthScale: Float, heightScale: Float): Float {
        val n = name.lowercase(Locale.US)
        val avg = (widthScale + heightScale) / 2f
        return when {
            n.contains("width") || n.endsWith("start") || n.endsWith("end") ||
                n.contains("left") || n.contains("right") -> widthScale
            n.contains("height") || n.contains("top") || n.contains("bottom") -> heightScale
            n == "textsize" -> avg
            n.contains("padding") || n.contains("margin") || n.contains("radius") ||
                n.contains("elevation") -> avg
            else -> widthScale
        }
    }

    private fun applyPackageRename(
        manifest: AndroidManifestBlock,
        pkg: PackageBlock,
        oldPackage: String,
        newPackage: String,
        warnings: MutableList<String>
    ) {
        try {
            manifest.setPackageName(newPackage)
            pkg.setName(newPackage)
        } catch (e: Throwable) {
            warnings.add("Could not rename package in manifest/resources: ${e.message}")
            return
        }
        // Provider authorities and permission names embed the old package.
        val root = try {
            manifest.documentElement
        } catch (_: Throwable) {
            null
        } ?: return
        var changed = 0
        fun walkManifest(element: ResXmlElement) {
            val attrs = element.attributes
            while (attrs.hasNext()) {
                val attr = attrs.next() ?: continue
                val value = try {
                    attr.valueString
                } catch (_: Throwable) {
                    null
                } ?: continue
                if (value.contains(oldPackage)) {
                    try {
                        attr.setDataAsString(value.replace(oldPackage, newPackage))
                        changed++
                    } catch (_: Throwable) {
                    }
                }
            }
            val children = element.iterator()
            while (children.hasNext()) {
                val node = children.next()
                if (node is ResXmlElement) walkManifest(node)
            }
        }
        walkManifest(root)
        if (changed > 0) {
            warnings.add("Package rename updated $changed manifest value(s) containing $oldPackage")
        }
    }

    private fun applyStringResourceReplacements(
        pkg: PackageBlock,
        replacements: List<FindReplace>,
        onLog: (String) -> Unit
    ) {
        val active = replacements.filter { it.inStrings && it.old.isNotEmpty() }
        if (active.isEmpty()) return
        var hits = 0
        try {
            val iterator = pkg.getResources("string")
            while (iterator.hasNext()) {
                val resource = iterator.next() ?: continue
                val entries = resource.iterator(false)
                while (entries.hasNext()) {
                    val entry = entries.next() ?: continue
                    try {
                        val type = entry.valueType
                        if (type != null && type != DataType.STRING) continue
                        val value = entry.dataAsString ?: continue
                        var next = value
                        for (r in active) {
                            if (next.contains(r.old)) next = next.replace(r.old, r.new)
                        }
                        if (next != value) {
                            entry.setDataAsString(next)
                            hits++
                        }
                    } catch (_: Throwable) {
                    }
                }
            }
        } catch (_: Throwable) {
        }
        if (hits > 0) onLog("Replaced text in $hits string resource(s)")
    }

    private fun applyNativeReplacements(
        module: ApkModule,
        replacements: List<FindReplace>,
        warnings: MutableList<String>,
        onLog: (String) -> Unit
    ) {
        val active = replacements.filter { it.inNative && it.old.isNotEmpty() }
        if (active.isEmpty()) return
        for (source in module.getInputSources()) {
            val path = source.alias
            if (!path.startsWith("lib/") || !path.endsWith(".so")) continue
            val bytes = try {
                source.openStream().use { it.readBytes() }
            } catch (_: Throwable) {
                continue
            }
            var out = bytes
            var hits = 0
            for (r in active) {
                val oldBytes = r.old.toByteArray(Charsets.UTF_8)
                val newBytes = r.new.toByteArray(Charsets.UTF_8)
                if (Utils.countByteOccurrences(out, oldBytes) == 0) continue
                if (newBytes.size > oldBytes.size) {
                    warnings.add(
                        "Native lib ${path.substringAfterLast('/')}: replacement longer than " +
                            "'${r.old}' skipped (${newBytes.size} > ${oldBytes.size} bytes)"
                    )
                    continue
                }
                // Same-length in-place patch: pad the tail with NULs so the
                // ELF string table offsets stay valid.
                val padded = newBytes + ByteArray(oldBytes.size - newBytes.size)
                val copy = out.copyOf()
                var pos = 0
                while (pos <= copy.size - oldBytes.size) {
                    val found = indexOfBytes(copy, oldBytes, pos)
                    if (found < 0) break
                    System.arraycopy(padded, 0, copy, found, padded.size)
                    hits++
                    pos = found + oldBytes.size
                }
                out = copy
            }
            if (hits > 0) {
                val replacement = ByteInputSource(out, path)
                replacement.copyAttributes(source)
                module.add(replacement)
                onLog("${path.substringAfterLast('/')}: replaced $hits native string(s)")
            }
        }
    }

    private fun applyAttributeValue(attr: ResXmlAttribute, value: String): Boolean {
        val name = attr.name?.lowercase(Locale.US) ?: ""
        try {
            val normalized = Utils.normalizeHex(value)
            if (normalized != null) {
                val type = attr.dataType
                if ((type != null && type.isColor) || name.contains("color")) {
                    setXmlColor(attr, normalized)
                    return true
                }
            }
            val dim = Utils.parseDimension(value)
            if (dim != null) {
                val type = attr.dataType
                if (type == DataType.DIMENSION || name.endsWith("size") || name.contains("width") ||
                    name.contains("height") || name.contains("padding") || name.contains("margin") ||
                    name.contains("radius") || name.contains("elevation")
                ) {
                    attr.setTypeAndData(DataType.DIMENSION, Utils.encodeDimension(dim.first, dim.second))
                    return true
                }
            }
            if (value == "true" || value == "false") {
                if (attr.dataType == DataType.BOOLEAN) {
                    attr.setTypeAndData(DataType.BOOLEAN, if (value.toBoolean()) -1 else 0)
                    return true
                }
            }
            attr.encode(attr.uri, attr.prefix, attr.name, value, false)
            return true
        } catch (_: Throwable) {
            return try {
                attr.setDataAsString(value)
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    private fun setXmlColor(attr: ResXmlAttribute, hex: String) {
        val argb = android.graphics.Color.parseColor(hex)
        attr.setTypeAndData(DataType.COLOR_ARGB8, argb)
    }

    private fun applyFileReplacements(
        module: ApkModule,
        images: Map<String, String>,
        fonts: Map<String, String>,
        resizeImages: Boolean,
        warnings: MutableList<String>
    ) {
        for ((zipPath, localPath) in images) {
            val oldSource = module.getZipEntryMap().getInputSource(zipPath)
            if (oldSource == null) {
                warnings.add("Image entry not found: $zipPath")
                continue
            }
            val file = File(localPath)
            if (!file.isFile) {
                warnings.add("Replacement image missing: $localPath")
                continue
            }
            val bytes = try {
                if (resizeImages && !zipPath.endsWith(".9.png")) {
                    resizeImage(file, oldSource)
                } else {
                    file.readBytes()
                }
            } catch (_: Throwable) {
                try {
                    file.readBytes()
                } catch (_: Throwable) {
                    warnings.add("Could not read image: $localPath")
                    continue
                }
            }
            val source = ByteInputSource(bytes, zipPath)
            source.copyAttributes(oldSource)
            if (zipPath.endsWith(".9.png")) {
                source.setUncompressed(false)
            }
            module.add(source)
        }
        for ((zipPath, localPath) in fonts) {
            val oldSource = module.getZipEntryMap().getInputSource(zipPath)
            if (oldSource == null) {
                warnings.add("Font entry not found: $zipPath")
                continue
            }
            val file = File(localPath)
            if (!file.isFile) {
                warnings.add("Replacement font missing: $localPath")
                continue
            }
            val source = ByteInputSource(file.readBytes(), zipPath)
            source.copyAttributes(oldSource)
            module.add(source)
        }
    }

    private fun resizeImage(file: File, oldSource: InputSource): ByteArray {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        try {
            oldSource.openStream().use { BitmapFactory.decodeStream(it, null, bounds) }
        } catch (_: Throwable) {
        }
        val targetW = bounds.outWidth
        val targetH = bounds.outHeight
        if (targetW <= 0 || targetH <= 0 || targetW > 4096 || targetH > 4096) {
            return file.readBytes()
        }
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateSampleSize(file, targetW, targetH)
        }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, decodeOptions) ?: return file.readBytes()
        val scaled = try {
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        } catch (_: Throwable) {
            bitmap
        }
        val isJpeg = file.extension.lowercase(Locale.US) in setOf("jpg", "jpeg")
        val out = ByteArrayOutputStream()
        if (isJpeg) {
            scaled.compress(Bitmap.CompressFormat.JPEG, 92, out)
        } else {
            scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        if (scaled !== bitmap) scaled.recycle()
        bitmap.recycle()
        return out.toByteArray()
    }

    private fun calculateSampleSize(file: File, targetW: Int, targetH: Int): Int {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        var sample = 1
        var w = options.outWidth
        var h = options.outHeight
        while (w / 2 >= targetW && h / 2 >= targetH) {
            w /= 2
            h /= 2
            sample *= 2
        }
        return max(1, sample)
    }

    private fun applyDexReplacements(
        module: ApkModule,
        replacements: List<FindReplace>,
        workspace: File,
        onProgress: (Float, String) -> Unit,
        onLog: (String) -> Unit
    ) {
        val dexReplacements = replacements.filter { it.inDex && it.old.isNotEmpty() }
        if (dexReplacements.isEmpty()) return
        val sources = module.getInputSources().filter {
            Regex("classes\\d*\\.dex").matches(it.alias)
        }
        if (sources.isEmpty()) {
            onLog("No DEX files found")
            return
        }
        val dexRoot = File(workspace, "dex")
        dexRoot.mkdirs()
        sources.forEachIndexed { dexIndex, source ->
            val name = source.alias
            val base = 0.50f + 0.22f * (dexIndex.toFloat() / sources.size)
            onProgress(base, "Reading $name")
            val bytes = try {
                source.openStream().use { it.readBytes() }
            } catch (e: Throwable) {
                onLog("Could not read $name: ${e.message}")
                return@forEachIndexed
            }
            val applicable = dexReplacements.filter { containsBytes(bytes, it.old.toByteArray(Charsets.UTF_8)) }
            if (applicable.isEmpty()) return@forEachIndexed

            val direct = applicable.all {
                it.old.toByteArray(Charsets.UTF_8).size == it.new.toByteArray(Charsets.UTF_8).size &&
                    isDirectPatchSafe(it.old)
            }
            if (direct) {
                var patched = bytes
                var total = 0
                for (r in applicable) {
                    val oldBytes = r.old.toByteArray(Charsets.UTF_8)
                    val newBytes = r.new.toByteArray(Charsets.UTF_8)
                    val result = replaceBytes(patched, oldBytes, newBytes)
                    patched = result.first
                    total += result.second
                }
                val out = ByteInputSource(patched, name)
                out.copyAttributes(source)
                module.add(out)
                onLog("$name: patched $total string(s) directly")
                return@forEachIndexed
            }

            onProgress(base, "Patching $name strings")
            val pooled = patchDexStrings(bytes, applicable)
            if (pooled != null) {
                val out = ByteInputSource(pooled.first, name)
                out.copyAttributes(source)
                module.add(out)
                onLog("$name: replaced ${pooled.second} string(s) in the DEX string pool")
                return@forEachIndexed
            }

            onProgress(base, "Disassembling $name")
            val dexFile = File(dexRoot, name.replace('/', '_'))
            dexFile.writeBytes(bytes)
            val smaliDir = File(workspace, "smali/${name.replace('/', '_')}")
            Utils.deleteRecursively(smaliDir)
            smaliDir.mkdirs()
            val api = dexApiLevel(bytes)
            try {
                val dex = DexFileFactory.loadDexFile(dexFile, Opcodes.getDefault())
                val options = BaksmaliOptions().apply {
                    this.apiLevel = api
                    this.debugInfo = true
                    this.parameterRegisters = true
                    this.localsDirective = true
                    this.sequentialLabels = true
                }
                val ok = Baksmali.disassembleDexFile(dex, smaliDir, 2, options)
                if (!ok) throw IllegalStateException("baksmali failed")
                onProgress(base + 0.04f, "Replacing text in $name")
                var changedFiles = 0
                var occurrences = 0
                Files.walk(smaliDir.toPath()).use { stream ->
                    stream.filter { Files.isRegularFile(it) }.forEach { path ->
                        val data = Files.readAllBytes(path)
                        var text = String(data, Charsets.UTF_8)
                        var changed = false
                        for (r in applicable) {
                            if (r.old.isNotEmpty() && text.contains(r.old)) {
                                occurrences += countOccurrences(text, r.old)
                                text = text.replace(r.old, r.new)
                                changed = true
                            }
                        }
                        if (changed) {
                            Files.write(path, text.toByteArray(Charsets.UTF_8))
                            changedFiles++
                        }
                    }
                }
                onLog("$name: smali replace in $changedFiles file(s), $occurrences occurrence(s)")
                onProgress(base + 0.10f, "Assembling $name")
                val outDex = File(workspace, "out_${name.replace('/', '_')}")
                val smaliOptions = SmaliOptions().apply {
                    outputDexFile = outDex.absolutePath
                    apiLevel = api
                    jobs = 2
                    verboseErrors = true
                }
                val assembled = Smali.assemble(smaliOptions, smaliDir.absolutePath)
                if (!assembled || !outDex.isFile || outDex.length() < 64) {
                    throw IllegalStateException("smali failed")
                }
                val out = ByteInputSource(outDex.readBytes(), name)
                out.copyAttributes(source)
                module.add(out)
                outDex.delete()
            } catch (e: Throwable) {
                throw IllegalStateException("Could not rebuild $name: ${e.message}", e)
            } finally {
                Utils.deleteRecursively(smaliDir)
                dexFile.delete()
            }
        }
    }

    private fun applyOverlayColors(
        module: ApkModule,
        request: BuildRequest,
        workspace: File,
        onLog: (String) -> Unit,
        warnings: MutableList<String>
    ) {
        fun colorInt(hex: String?): Int? {
            if (hex == null) return null
            val normalized = Utils.normalizeHex(hex) ?: return null
            return try {
                android.graphics.Color.parseColor(normalized)
            } catch (_: Throwable) {
                null
            }
        }
        val watermarkInt = colorInt(request.overlayWatermarkColor)
        val expiryInt = colorInt(request.overlayExpiryColor)
        if (watermarkInt == null && expiryInt == null) return

        val sources = module.getInputSources().filter {
            Regex("classes\\d*\\.dex").matches(it.alias)
        }
        var patchedAny = false
        val overlayRoot = File(workspace, "overlay")
        overlayRoot.mkdirs()
        for (source in sources) {
            val name = source.alias
            val bytes = try {
                source.openStream().use { it.readBytes() }
            } catch (_: Throwable) {
                continue
            }
            val needsExpiry = expiryInt != null &&
                containsBytes(bytes, "EXPIRE".toByteArray(Charsets.UTF_8))
            val wmLabel = request.overlayWatermarkText
            val needsWatermark = watermarkInt != null &&
                (wmLabel.isNullOrBlank() || containsBytes(bytes, wmLabel.toByteArray(Charsets.UTF_8)))
            if (!needsExpiry && !needsWatermark) continue

            val dexFile = File(overlayRoot, name.replace('/', '_'))
            dexFile.writeBytes(bytes)
            val smaliDir = File(overlayRoot, "smali_${name.replace('/', '_')}")
            Utils.deleteRecursively(smaliDir)
            smaliDir.mkdirs()
            val api = dexApiLevel(bytes)
            try {
                val dex = DexFileFactory.loadDexFile(dexFile, Opcodes.getDefault())
                val options = BaksmaliOptions().apply {
                    this.apiLevel = api
                    this.debugInfo = true
                    this.parameterRegisters = true
                    this.localsDirective = true
                    this.sequentialLabels = true
                }
                val ok = Baksmali.disassembleDexFile(dex, smaliDir, 2, options)
                if (!ok) throw IllegalStateException("baksmali failed")
                val (wmHits, exHits) = patchOverlaySmali(smaliDir.toPath(), watermarkInt, expiryInt)
                if (wmHits == 0 && exHits == 0) continue
                val outDex = File(overlayRoot, "out_${name.replace('/', '_')}")
                val smaliOptions = SmaliOptions().apply {
                    outputDexFile = outDex.absolutePath
                    apiLevel = api
                    jobs = 2
                    verboseErrors = true
                }
                val assembled = Smali.assemble(smaliOptions, smaliDir.absolutePath)
                if (!assembled || !outDex.isFile || outDex.length() < 64) {
                    throw IllegalStateException("smali failed")
                }
                val out = ByteInputSource(outDex.readBytes(), name)
                out.copyAttributes(source)
                module.add(out)
                outDex.delete()
                patchedAny = true
                onLog("$name: overlay colours patched (watermark $wmHits, expiry $exHits)")
            } catch (e: Throwable) {
                warnings.add("Could not patch overlay colours in $name: ${e.message}")
            } finally {
                Utils.deleteRecursively(smaliDir)
                dexFile.delete()
            }
        }
        if (!patchedAny) {
            warnings.add("Overlay colour target not found in DEX (text may be drawn by native code)")
        }
    }

    private fun patchOverlaySmali(
        root: java.nio.file.Path,
        watermarkInt: Int?,
        expiryInt: Int?
    ): Pair<Int, Int> {
        var wmHits = 0
        var exHits = 0
        val setColorRegex = Regex("""invoke-virtual \{(\w+),\s*(\w+)\}, Landroid/graphics/Paint;->setColor\(I\)V""")
        val stringRegex = Regex("""const-string\s+\w+,\s*"((?:[^"\\]|\\.)*)"""")
        val constCache = HashMap<String, Regex>()
        Files.walk(root).use { stream ->
            stream.filter { Files.isRegularFile(it) && it.toString().endsWith(".smali") }
                .forEach { path ->
                    try {
                        val text = String(Files.readAllBytes(path), Charsets.UTF_8)
                        val lines = text.split("\n").toMutableList()
                        var wmDone = false
                        var exDone = false
                        val patches = HashMap<Int, String>()
                        for (i in lines.indices) {
                            val m = setColorRegex.find(lines[i]) ?: continue
                            val paint = m.groupValues[1]
                            val colorReg = m.groupValues[2]
                            val constRegex = constCache.getOrPut(colorReg) {
                                Regex("""^\s*const(?:/16|/4|/high16)?\s+""" + Regex.escape(colorReg) + """,\s*(.+?)\s*$""")
                            }
                            var constLine = -1
                            var j = i - 1
                            while (j >= 0 && j >= i - 16) {
                                if (lines[j].contains(".method")) break
                                if (constRegex.matches(lines[j].trimEnd())) {
                                    constLine = j
                                    break
                                }
                                j--
                            }
                            if (constLine < 0) continue
                            val labels = ArrayList<String>()
                            var hasDraw = false
                            var k = i + 1
                            while (k < lines.size && k < i + 220) {
                                val line = lines[k]
                                if (line.contains(".end method")) break
                                val sm = stringRegex.find(line)
                                if (sm != null) labels.add(sm.groupValues[1])
                                if (line.contains("drawText") && line.contains("$paint}")) {
                                    hasDraw = true
                                    break
                                }
                                k++
                            }
                            if (!hasDraw) continue
                            val isExpiry = labels.any { it.contains("EXPIRE", ignoreCase = true) }
                            val replacement = when {
                                isExpiry && expiryInt != null && !exDone -> {
                                    exDone = true
                                    expiryInt to 1
                                }
                                !isExpiry && labels.isNotEmpty() && watermarkInt != null && !wmDone -> {
                                    wmDone = true
                                    watermarkInt to 0
                                }
                                else -> null
                            } ?: continue
                            val prefixRegex = Regex(
                                """^(\s*const\S*\s+""" + Regex.escape(colorReg) + """,\s*).*$"""
                            )
                            val pm = prefixRegex.find(lines[constLine]) ?: continue
                            patches[constLine] = pm.groupValues[1] + replacement.first.toString()
                            if (replacement.second == 1) exHits++ else wmHits++
                        }
                        if (patches.isNotEmpty()) {
                            for ((idx, newLine) in patches) lines[idx] = newLine
                            Files.write(path, lines.joinToString("\n").toByteArray(Charsets.UTF_8))
                        }
                    } catch (_: Throwable) {
                    }
                }
        }
        return wmHits to exHits
    }

    private fun applyBackgroundSong(
        module: ApkModule,
        manifest: AndroidManifestBlock,
        oldPackage: String,
        request: BuildRequest,
        workspace: File,
        onLog: (String) -> Unit,
        warnings: MutableList<String>
    ) {
        val songPath = request.backgroundSongPath ?: return
        val songFile = File(songPath)
        if (!songFile.isFile) {
            warnings.add("Background song file missing: $songPath")
            return
        }
        val ext = songFile.extension.lowercase(Locale.US)
            .takeIf { it in setOf("mp3", "ogg", "oga", "wav", "m4a") } ?: "mp3"
        val assetName = "loaderforge_song.$ext"
        val assetPath = "assets/$assetName"
        val songBytes = try {
            songFile.readBytes()
        } catch (e: Throwable) {
            warnings.add("Could not read song file: ${e.message}")
            return
        }
        val assetSource = ByteInputSource(songBytes, assetPath)
        assetSource.setUncompressed(true)
        try {
            module.getUncompressedFiles().addPath(assetPath)
        } catch (_: Throwable) {
        }
        module.add(assetSource)

        val appClassRaw = try {
            manifest.applicationClassName
        } catch (_: Throwable) {
            null
        }
        if (appClassRaw.isNullOrBlank()) {
            module.getZipEntryMap().remove(assetPath)
            warnings.add("Background song: no Application class in manifest, song skipped")
            return
        }
        val appClass = when {
            appClassRaw.startsWith(".") -> oldPackage + appClassRaw
            !appClassRaw.contains('.') -> "$oldPackage.$appClassRaw"
            else -> appClassRaw
        }
        val relPath = appClass.replace('.', '/')
        val marker = "L$relPath;"
        val sources = module.getInputSources().filter {
            Regex("classes\\d*\\.dex").matches(it.alias)
        }
        var patchedAny = false
        val songRoot = File(workspace, "song")
        songRoot.mkdirs()
        for (source in sources) {
            if (patchedAny) break
            val name = source.alias
            val bytes = try {
                source.openStream().use { it.readBytes() }
            } catch (_: Throwable) {
                continue
            }
            if (!containsBytes(bytes, marker.toByteArray(Charsets.UTF_8))) continue
            val dexFile = File(songRoot, name.replace('/', '_'))
            dexFile.writeBytes(bytes)
            val smaliDir = File(songRoot, "smali_${name.replace('/', '_')}")
            Utils.deleteRecursively(smaliDir)
            smaliDir.mkdirs()
            val api = dexApiLevel(bytes)
            try {
                val dex = DexFileFactory.loadDexFile(dexFile, Opcodes.getDefault())
                val options = BaksmaliOptions().apply {
                    this.apiLevel = api
                    this.debugInfo = true
                    this.parameterRegisters = true
                    this.localsDirective = true
                    this.sequentialLabels = true
                }
                val ok = Baksmali.disassembleDexFile(dex, smaliDir, 2, options)
                if (!ok) throw IllegalStateException("baksmali failed")
                val appSmali = findSmaliFile(smaliDir, relPath)
                    ?: throw IllegalStateException("Application smali not found: $relPath")
                if (!patchApplicationSmali(appSmali)) {
                    throw IllegalStateException("Could not patch $appClass onCreate")
                }
                writeMusicHelperFiles(smaliDir, assetName)
                val outDex = File(songRoot, "out_${name.replace('/', '_')}")
                val smaliOptions = SmaliOptions().apply {
                    outputDexFile = outDex.absolutePath
                    apiLevel = api
                    jobs = 2
                    verboseErrors = true
                }
                val assembled = Smali.assemble(smaliOptions, smaliDir.absolutePath)
                if (!assembled || !outDex.isFile || outDex.length() < 64) {
                    throw IllegalStateException("smali failed")
                }
                val out = ByteInputSource(outDex.readBytes(), name)
                out.copyAttributes(source)
                module.add(out)
                outDex.delete()
                patchedAny = true
                onLog("$name: background song hook added ($assetName)")
            } catch (e: Throwable) {
                warnings.add("Background song patch failed in $name: ${e.message}")
            } finally {
                Utils.deleteRecursively(smaliDir)
                dexFile.delete()
            }
        }
        if (!patchedAny) {
            try {
                module.getZipEntryMap().remove(assetPath)
            } catch (_: Throwable) {
            }
            warnings.add("Background song could not be added (Application class patch failed)")
        }
    }

    private fun findSmaliFile(root: File, relPath: String): File? {
        val target = "$relPath.smali"
        var found: File? = null
        Files.walk(root.toPath()).use { stream ->
            stream.filter { Files.isRegularFile(it) }.forEach { path ->
                if (found == null && path.toString().replace('\\', '/').endsWith(target)) {
                    found = path.toFile()
                }
            }
        }
        return found
    }

    private fun patchApplicationSmali(file: File): Boolean {
        val text = String(Files.readAllBytes(file.toPath()), Charsets.UTF_8)
        val lines = text.split("\n").toMutableList()
        val hook = "Lcom/loaderforge/music/MusicHelper;->init(Landroid/app/Application;)V"
        var methodStart = -1
        var methodEnd = -1
        for (i in lines.indices) {
            val t = lines[i].trim()
            if (methodStart < 0 && t.startsWith(".method") && t.contains("onCreate()V")) {
                methodStart = i
            } else if (methodStart >= 0 && t.startsWith(".end method")) {
                methodEnd = i
                break
            }
        }
        if (methodStart >= 0) {
            val end = if (methodEnd >= 0) methodEnd else lines.size
            val superRegex = Regex("""invoke-super \{(\w+)\}, Landroid/app/Application;->onCreate\(\)V""")
            for (i in methodStart until end) {
                val m = superRegex.find(lines[i])
                if (m != null) {
                    val indent = lines[i].takeWhile { it == ' ' || it == '\t' }
                    lines.add(i + 1, indent + "invoke-static {" + m.groupValues[1] + "}, " + hook)
                    Files.write(file.toPath(), lines.joinToString("\n").toByteArray(Charsets.UTF_8))
                    return true
                }
            }
            for (i in methodStart until end) {
                if (lines[i].trim().startsWith(".locals") || lines[i].trim().startsWith(".registers")) {
                    val indent = lines[i].takeWhile { it == ' ' || it == '\t' }
                    lines.add(i + 1, indent + "invoke-static {p0}, " + hook)
                    Files.write(file.toPath(), lines.joinToString("\n").toByteArray(Charsets.UTF_8))
                    return true
                }
            }
            return false
        }
        // No onCreate override: append one before .end class.
        val newMethod = listOf(
            ".method public onCreate()V",
            "    .locals 1",
            "",
            "    invoke-super {p0}, Landroid/app/Application;->onCreate()V",
            "",
            "    invoke-static {p0}, $hook",
            "",
            "    return-void",
            ".end method",
            ""
        )
        var insertAt = lines.size
        for (i in lines.indices.reversed()) {
            if (lines[i].trim().startsWith(".end class")) {
                insertAt = i
                break
            }
        }
        lines.addAll(insertAt, newMethod)
        Files.write(file.toPath(), lines.joinToString("\n").toByteArray(Charsets.UTF_8))
        return true
    }

    private fun writeMusicHelperFiles(smaliDir: File, assetName: String) {
        val dir = File(smaliDir, "com/loaderforge/music").apply { mkdirs() }
        val dollar = "\u0024"
        val helper = MUSIC_HELPER_SMALI
            .replace("__ASSET__", assetName)
            .replace("__DLR__", dollar)
            .replace("MusicHelper__INNER__", "MusicHelper" + dollar + "1")
        File(dir, "MusicHelper.smali").writeText(helper)
        val inner = MUSIC_HELPER_INNER_SMALI
            .replace("__DLR__", dollar)
            .replace("MusicHelper__INNER__", "MusicHelper" + dollar + "1")
        File(dir, "MusicHelper" + dollar + "1.smali").writeText(inner)
    }

    private fun applyGetKeyButton(
        module: ApkModule,
        table: com.reandroid.arsc.chunk.TableBlock,
        pkg: PackageBlock,
        request: BuildRequest,
        warnings: MutableList<String>
    ) {
        val label = request.getKeyLabel?.trim()?.takeIf { it.isNotEmpty() } ?: "GET KEY"
        val scale = if (request.uiScale != 1f) request.uiScale else 1f
        for (resFile in module.listResFiles()) {
            val path = resFile.filePath ?: continue
            if (!path.startsWith("res/layout") || !path.endsWith(".xml")) continue
            if (!resFile.isBinaryXml) continue
            var doc: com.reandroid.arsc.chunk.xml.ResXmlDocument? = null
            try {
                doc = resFile.readAsXmlDocument() ?: continue
                doc.setPackageBlock(pkg)
                val root = doc.documentElement ?: continue
                var found: Pair<ResXmlElement, ResXmlElement>? = null
                fun walk(element: ResXmlElement, parent: ResXmlElement?) {
                    if (found != null) return
                    val simple = (element.name ?: "").substringAfterLast('.')
                    if (simple.equals("Button", ignoreCase = true) && parent != null &&
                        isLoginButton(element, table, pkg)
                    ) {
                        found = element to parent
                        return
                    }
                    val children = element.iterator()
                    while (children.hasNext()) {
                        val node = children.next()
                        if (node is ResXmlElement) walk(node, element)
                        if (found != null) return
                    }
                }
                walk(root, null)
                val hit = found ?: continue
                val (loginBtn, parent) = hit
                val pos = parent.indexOf(loginBtn)
                if (pos < 0) continue
                val btn = parent.newElementAt(pos + 1, "Button")
                fun copyAttr(name: String, resId: Int) {
                    val src = loginBtn.attributes.asSequence()
                        .firstOrNull { it.name?.equals(name, ignoreCase = true) == true } ?: return
                    try {
                        val type = src.dataType
                        val data = src.data
                        if (type != null) {
                            btn.getOrCreateAndroidAttribute(name, resId).setTypeAndData(type, data)
                        }
                    } catch (_: Throwable) {
                    }
                }
                copyAttr("textColor", 0x01010098)
                copyAttr("background", 0x010100d4)
                btn.getOrCreateAndroidAttribute("layout_width", 0x010100f4)
                    .setTypeAndData(DataType.DEC, -1)
                btn.getOrCreateAndroidAttribute("layout_height", 0x010100f5)
                    .setTypeAndData(DataType.DIMENSION, Utils.encodeDimension(40f * scale, Utils.UNIT_DIP))
                btn.getOrCreateAndroidAttribute("layout_marginTop", 0x010100f8)
                    .setTypeAndData(DataType.DIMENSION, Utils.encodeDimension(10f * scale, Utils.UNIT_DIP))
                btn.getOrCreateAndroidAttribute("textSize", 0x01010095)
                    .setTypeAndData(DataType.DIMENSION, Utils.encodeDimension(14f * scale, Utils.UNIT_SP))
                btn.getOrCreateAndroidAttribute("gravity", 0x010100af)
                    .setTypeAndData(DataType.DEC, 17)
                val style = if (request.textStyle in 0..3) request.textStyle else 1
                btn.getOrCreateAndroidAttribute("textStyle", 0x01010097)
                    .setTypeAndData(DataType.DEC, style)
                btn.getOrCreateAndroidAttribute("text", 0x0101014f).setDataAsString(label)
                btn.getOrCreateAndroidAttribute("tag", 0x010100d1)
                    .setDataAsString("loaderforge_get_key")
                doc.refreshFull()
                val bytes = ByteArrayOutputStream()
                doc.writeBytes(bytes)
                val oldSource = module.getZipEntryMap().getInputSource(path)
                val source = ByteInputSource(bytes.toByteArray(), path)
                if (oldSource != null) source.copyAttributes(oldSource)
                module.add(source)
                return
            } catch (e: Throwable) {
                warnings.add("GET KEY button could not be added to $path: ${e.message}")
                return
            }
        }
        warnings.add("GET KEY button: LOGIN button not found in any layout")
    }

    private fun isLoginButton(
        element: ResXmlElement,
        table: com.reandroid.arsc.chunk.TableBlock,
        pkg: PackageBlock
    ): Boolean {
        var idAttr: ResXmlAttribute? = null
        var textAttr: ResXmlAttribute? = null
        val attrs = element.attributes
        while (attrs.hasNext()) {
            val a = attrs.next() ?: continue
            when (a.name?.lowercase(Locale.US)) {
                "id" -> idAttr = a
                "text" -> textAttr = a
            }
        }
        try {
            val ia = idAttr
            if (ia != null && ia.dataType == DataType.REFERENCE) {
                val entry = table.getResource(ia.data)
                if (entry?.name?.equals("login", ignoreCase = true) == true) return true
            }
        } catch (_: Throwable) {
        }
        try {
            val ta = textAttr ?: return false
            return when (ta.dataType) {
                DataType.STRING -> ta.valueString?.equals("LOGIN", ignoreCase = true) == true
                DataType.REFERENCE -> {
                    val entry = table.getResource(ta.data)
                    val resName = entry?.name
                    val value = resName?.let { rn ->
                        try {
                            pkg.getResource("string", rn)?.get()?.dataAsString
                        } catch (_: Throwable) {
                            null
                        }
                    }
                    value?.equals("LOGIN", ignoreCase = true) == true ||
                        resName?.equals("login", ignoreCase = true) == true
                }
                else -> false
            }
        } catch (_: Throwable) {
            return false
        }
    }

    private fun applyGetKeyHook(
        module: ApkModule,
        manifest: AndroidManifestBlock,
        oldPackage: String,
        request: BuildRequest,
        workspace: File,
        onLog: (String) -> Unit,
        warnings: MutableList<String>
    ) {
        val rawLink = request.telegramLink?.trim().orEmpty()
        if (rawLink.isEmpty()) return
        val url = if (rawLink.contains("://")) rawLink else "https://$rawLink"
        val activityClass = findLauncherActivity(manifest) ?: "com.gLoader.LoginActivity"
        val relPath = activityClass.replace('.', '/')
        val marker = "L$relPath;"
        val sources = module.getInputSources().filter {
            Regex("classes\\d*\\.dex").matches(it.alias)
        }
        var patchedAny = false
        val root = File(workspace, "getkey")
        root.mkdirs()
        for (source in sources) {
            if (patchedAny) break
            val name = source.alias
            val bytes = try {
                source.openStream().use { it.readBytes() }
            } catch (_: Throwable) {
                continue
            }
            if (!containsBytes(bytes, marker.toByteArray(Charsets.UTF_8))) continue
            val dexFile = File(root, name.replace('/', '_'))
            dexFile.writeBytes(bytes)
            val smaliDir = File(root, "smali_${name.replace('/', '_')}")
            Utils.deleteRecursively(smaliDir)
            smaliDir.mkdirs()
            val api = dexApiLevel(bytes)
            try {
                val dex = DexFileFactory.loadDexFile(dexFile, Opcodes.getDefault())
                val options = BaksmaliOptions().apply {
                    this.apiLevel = api
                    this.debugInfo = true
                    this.parameterRegisters = true
                    this.localsDirective = true
                    this.sequentialLabels = true
                }
                val ok = Baksmali.disassembleDexFile(dex, smaliDir, 2, options)
                if (!ok) throw IllegalStateException("baksmali failed")
                val actSmali = findSmaliFile(smaliDir, relPath)
                    ?: throw IllegalStateException("Activity smali not found: $relPath")
                if (!patchLoginOnCreate(actSmali, url)) {
                    throw IllegalStateException("Could not patch $activityClass onCreate")
                }
                writeGetKeyHelperFiles(smaliDir)
                val outDex = File(root, "out_${name.replace('/', '_')}")
                val smaliOptions = SmaliOptions().apply {
                    outputDexFile = outDex.absolutePath
                    apiLevel = api
                    jobs = 2
                    verboseErrors = true
                }
                val assembled = Smali.assemble(smaliOptions, smaliDir.absolutePath)
                if (!assembled || !outDex.isFile || outDex.length() < 64) {
                    throw IllegalStateException("smali failed")
                }
                val out = ByteInputSource(outDex.readBytes(), name)
                out.copyAttributes(source)
                module.add(out)
                outDex.delete()
                patchedAny = true
                onLog("$name: GET KEY click hook added ($activityClass)")
            } catch (e: Throwable) {
                warnings.add("GET KEY hook failed in $name: ${e.message}")
            } finally {
                Utils.deleteRecursively(smaliDir)
                dexFile.delete()
            }
        }
        if (!patchedAny) {
            warnings.add("GET KEY button click could not be wired (activity patch failed)")
        }
    }

    private fun findLauncherActivity(manifest: AndroidManifestBlock): String? {
        val root = try {
            manifest.documentElement
        } catch (_: Throwable) {
            null
        } ?: return null
        var result: String? = null
        fun walk(element: ResXmlElement) {
            if (result != null) return
            val tag = (element.name ?: "").substringAfterLast('.').lowercase(Locale.US)
            if (tag == "activity" || tag == "activity-alias") {
                var hasMain = false
                var hasLauncher = false
                var actName: String? = null
                val attrs = element.attributes
                while (attrs.hasNext()) {
                    val a = attrs.next() ?: continue
                    if (a.name?.equals("name", ignoreCase = true) == true) {
                        actName = a.valueString
                    }
                }
                val children = element.iterator()
                while (children.hasNext()) {
                    val node = children.next() as? ResXmlElement ?: continue
                    val ctag = (node.name ?: "").substringAfterLast('.').lowercase(Locale.US)
                    if (ctag == "intent-filter") {
                        val sub = node.iterator()
                        while (sub.hasNext()) {
                            val s = sub.next() as? ResXmlElement ?: continue
                            val stag = (s.name ?: "").substringAfterLast('.').lowercase(Locale.US)
                            val sattrs = s.attributes
                            while (sattrs.hasNext()) {
                                val sa = sattrs.next() ?: continue
                                if (sa.name?.equals("name", ignoreCase = true) != true) continue
                                if (stag == "action" && sa.valueString == "android.intent.action.MAIN") hasMain = true
                                if (stag == "category" && sa.valueString == "android.intent.category.LAUNCHER") hasLauncher = true
                            }
                        }
                    }
                }
                if (hasMain && hasLauncher && !actName.isNullOrBlank()) {
                    result = actName
                    return
                }
            }
            val children = element.iterator()
            while (children.hasNext()) {
                val node = children.next()
                if (node is ResXmlElement) walk(node)
                if (result != null) return
            }
        }
        walk(root)
        return result
    }

    private fun patchLoginOnCreate(file: File, url: String): Boolean {
        val text = String(Files.readAllBytes(file.toPath()), Charsets.UTF_8)
        val lines = text.split("\n").toMutableList()
        var start = -1
        var end = -1
        var regs = -1
        var isLocals = false
        for (i in lines.indices) {
            val t = lines[i].trim()
            if (start < 0 && t.startsWith(".method") && t.contains("onCreate(")) {
                start = i
                continue
            }
            if (start >= 0) {
                if (regs < 0) {
                    val m = Regex("""^\.(locals|registers)\s+(\d+)""").find(t)
                    if (m != null) {
                        isLocals = m.groupValues[1] == "locals"
                        regs = m.groupValues[2].toIntOrNull() ?: -1
                    }
                }
                if (t.startsWith(".end method")) {
                    end = i
                    break
                }
            }
        }
        if (start < 0 || end < 0 || regs < 2) return false
        var lastReturn = -1
        for (i in end - 1 downTo start) {
            if (lines[i].trim() == "return-void") {
                lastReturn = i
                break
            }
        }
        if (lastReturn < 0) return false
        val aReg: Int
        val bReg: Int
        if (isLocals) {
            if (regs < 2) return false
            aReg = regs - 2
            bReg = regs - 1
        } else {
            if (regs < 4) return false
            aReg = regs - 4
            bReg = regs - 3
        }
        val escaped = url.replace("\\", "\\\\").replace("\"", "\\\"")
            .replace("\n", "").replace("\r", "")
        val indent = lines[lastReturn].takeWhile { it == ' ' || it == '\t' }
        val insertion = listOf(
            indent + "move-object/16 v$aReg, p0",
            indent + "const-string v$bReg, \"$escaped\"",
            indent + "invoke-static/range {v$aReg..v$bReg}, " +
                "Lcom/loaderforge/music/GetKeyHelper;->install(Landroid/app/Activity;Ljava/lang/String;)V"
        )
        lines.addAll(lastReturn, insertion)
        Files.write(file.toPath(), lines.joinToString("\n").toByteArray(Charsets.UTF_8))
        return true
    }

    private fun writeGetKeyHelperFiles(smaliDir: File) {
        val dir = File(smaliDir, "com/loaderforge/music").apply { mkdirs() }
        val dollar = "\u0024"
        val helper = GETKEY_HELPER_SMALI.replace("__DLR__", dollar)
        File(dir, "GetKeyHelper.smali").writeText(helper)
        val inner = GETKEY_HELPER_INNER_SMALI.replace("__DLR__", dollar)
        File(dir, "GetKeyHelper" + dollar + "1.smali").writeText(inner)
    }

    private fun patchDexStrings(
        bytes: ByteArray,
        replacements: List<FindReplace>
    ): Pair<ByteArray, Int>? {
        var dex: ArscDexFile? = null
        return try {
            val dexFile = ArscDexFile.read(bytes)
            dex = dexFile
            var hits = 0
            for (layout in dexFile) {
                val section = layout.getSection(SectionType.STRING_ID)
                for (id in section) {
                    val value = try {
                        id.string
                    } catch (_: Throwable) {
                        null
                    } ?: continue
                    var next = value
                    for (r in replacements) {
                        if (r.old.isNotEmpty() && next.contains(r.old)) {
                            next = next.replace(r.old, r.new)
                        }
                    }
                    if (next != value) {
                        id.setString(next)
                        hits++
                    }
                }
            }
            if (hits == 0) {
                null
            } else {
                dexFile.refreshFull()
                val out = ByteArrayOutputStream()
                dexFile.write(out)
                out.toByteArray() to hits
            }
        } catch (_: Throwable) {
            null
        } finally {
            try {
                dex?.close()
            } catch (_: Throwable) {
            }
        }
    }

    private fun applyAssetReplacements(
        module: ApkModule,
        replacements: List<FindReplace>,
        onLog: (String) -> Unit
    ) {
        val assetReplacements = replacements.filter { it.inAssets && it.old.isNotEmpty() }
        if (assetReplacements.isEmpty()) return
        var count = 0
        val sources = module.getInputSources()
        for (source in sources) {
            val path = source.alias
            if (!Utils.isTextAsset(path)) continue
            if (Regex("classes\\d*\\.dex").matches(path)) continue
            if (path == "resources.arsc" || path == "AndroidManifest.xml") continue
            val bytes = try {
                source.openStream().use { it.readBytes() }
            } catch (_: Throwable) {
                continue
            }
            var text = String(bytes, Charsets.UTF_8)
            var changed = false
            for (r in assetReplacements) {
                if (text.contains(r.old)) {
                    text = text.replace(r.old, r.new)
                    changed = true
                }
            }
            if (changed) {
                val out = ByteInputSource(text.toByteArray(Charsets.UTF_8), path)
                out.copyAttributes(source)
                module.add(out)
                count++
            }
        }
        if (count > 0) onLog("Patched $count text asset file(s)")
    }

    private fun removeOldSignatures(module: ApkModule) {
        val remove = ArrayList<String>()
        for (source in module.getInputSources()) {
            val path = source.alias
            if (path == "META-INF/MANIFEST.MF" ||
                path == "META-INF/CERT.SF" ||
                path == "META-INF/CERT.RSA" ||
                path == "stamp-cert-sha256" ||
                (path.startsWith("META-INF/") && (path.endsWith(".SF") || path.endsWith(".RSA") || path.endsWith(".SIG")))
            ) {
                remove.add(path)
            }
        }
        for (path in remove) module.getZipEntryMap().remove(path)
    }

    private fun ensureUncompressed(module: ApkModule) {
        module.getUncompressedFiles().addPath("resources.arsc")
        val table = module.getZipEntryMap().getInputSource("resources.arsc")
        table?.setUncompressed(true)
        for (source in module.getInputSources()) {
            if (source.alias.startsWith("lib/") && source.alias.endsWith(".so")) {
                source.setUncompressed(true)
                module.getUncompressedFiles().addPath(source.alias)
            }
        }
    }

    private fun dexApiLevel(bytes: ByteArray): Int {
        if (bytes.size < 8) return 26
        val version = String(bytes, 4, 3, Charsets.US_ASCII)
        return when (version) {
            "035" -> 23
            "037" -> 24
            "038" -> 26
            "039" -> 28
            "040" -> 30
            else -> 26
        }
    }

    private fun isDirectPatchSafe(old: String): Boolean {
        if (old.contains("://")) return true
        if (old.length < 12) return false
        val punctuation = old.count { !it.isLetterOrDigit() && it != ' ' }
        return punctuation >= 3
    }

    private fun containsBytes(haystack: ByteArray, needle: ByteArray): Boolean {
        if (needle.isEmpty() || needle.size > haystack.size) return false
        return indexOfBytes(haystack, needle, 0) >= 0
    }

    private fun replaceBytes(haystack: ByteArray, needle: ByteArray, replacement: ByteArray): Pair<ByteArray, Int> {
        if (needle.isEmpty() || needle.size > haystack.size) return haystack to 0
        var out = ByteArrayOutputStream(haystack.size)
        var pos = 0
        var count = 0
        while (pos <= haystack.size - needle.size) {
            val found = indexOfBytes(haystack, needle, pos)
            if (found < 0) break
            out.write(haystack, pos, found - pos)
            out.write(replacement)
            pos = found + needle.size
            count++
        }
        if (count == 0) return haystack to 0
        out.write(haystack, pos, haystack.size - pos)
        return out.toByteArray() to count
    }

    private fun indexOfBytes(haystack: ByteArray, needle: ByteArray, start: Int): Int {
        if (needle.isEmpty()) return -1
        val last = haystack.size - needle.size
        var i = start
        outer@ while (i <= last) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) {
                    i++
                    continue@outer
                }
            }
            return i
        }
        return -1
    }

    private fun countOccurrences(text: String, needle: String): Int {
        if (needle.isEmpty()) return 0
        var count = 0
        var index = text.indexOf(needle)
        while (index >= 0) {
            count++
            index = text.indexOf(needle, index + needle.length)
        }
        return count
    }

    private class Signer(private val context: Context) {
        private data class LoadedKey(
            val alias: String,
            val key: PrivateKey,
            val certs: List<X509Certificate>
        )

        fun sign(input: File, output: File, options: SigningOptions, minSdk: Int) {
            val loaded = loadKey(options)
            val safeMinSdk = minSdk.coerceIn(21, 36)
            // SDK-targeted signer configs require V3 on P (28)+. Loaders with
            // minSdk < 28 must not get a targeted config, and V3 stays enabled
            // for every APK (older platforms ignore the V3 block).
            val configBuilder = ApkSigner.SignerConfig.Builder("CERT", loaded.key, loaded.certs)
            if (safeMinSdk >= 28) {
                configBuilder.setMinSdkVersion(safeMinSdk)
            }
            ApkSigner.Builder(listOf(configBuilder.build()))
                .setInputApk(input)
                .setOutputApk(output)
                .setMinSdkVersion(safeMinSdk)
                .setV1SigningEnabled(true)
                .setV2SigningEnabled(true)
                .setV3SigningEnabled(true)
                .setV4SigningEnabled(false)
                .setAlignmentPreserved(true)
                .build()
                .sign()
        }

        private fun loadKey(options: SigningOptions): LoadedKey {
            // Built-in key always uses its own credentials. A previous
            // "Use beat.jks" tap must not leak its alias/passwords into this mode.
            val storePassword: String
            val wantedAlias: String
            val keyPassword: String
            val input: () -> java.io.InputStream
            when (options.mode) {
                KeyMode.BUILT_IN -> {
                    storePassword = "loaderforge123"
                    wantedAlias = "loaderforge"
                    keyPassword = "loaderforge123"
                    input = {
                        try {
                            context.assets.open("loaderforge.p12")
                        } catch (_: Throwable) {
                            context.assets.open("loaderforge.jks")
                        }
                    }
                }
                KeyMode.CUSTOM -> {
                    storePassword = options.storePassword
                    wantedAlias = options.alias
                    keyPassword = options.keyPassword.ifBlank { storePassword }
                    val file = options.customPath?.let { File(it) }
                        ?: throw IllegalArgumentException("Choose a keystore file")
                    if (!file.isFile) throw IllegalArgumentException("Keystore not found: ${file.absolutePath}")
                    input = { FileInputStream(file) }
                }
            }
            val bytes = try {
                input().use { it.readBytes() }
            } catch (e: Throwable) {
                throw IllegalArgumentException("Could not read keystore: ${e.message}", e)
            }
            val errors = ArrayList<String>()
            val keyStore = openKeyStore(bytes, storePassword.toCharArray(), errors)
                ?: throw IllegalArgumentException(
                    "Could not open keystore (PKCS12/JKS): ${errors.joinToString("; ")}"
                )

            val alias = wantedAlias.takeIf { it.isNotBlank() }
                ?: firstKeyAlias(keyStore)
                ?: throw IllegalArgumentException("No private key found in keystore")
            if (!keyStore.isKeyEntry(alias)) {
                throw IllegalArgumentException("Alias not found in keystore: $alias")
            }
            val keyPass = keyPassword
            val key = try {
                keyStore.getKey(alias, keyPass.toCharArray()) as? PrivateKey
            } catch (e: Throwable) {
                throw IllegalArgumentException("Wrong key password for alias $alias", e)
            } ?: throw IllegalArgumentException("Alias is not a private key: $alias")
            val chain = keyStore.getCertificateChain(alias)
                ?: throw IllegalArgumentException("No certificate chain for alias: $alias")
            val certs = chain.mapNotNull { it as? X509Certificate }
            if (certs.isEmpty()) throw IllegalArgumentException("No X.509 certificate for alias: $alias")
            return LoadedKey(alias, key, certs)
        }

        private fun openKeyStore(
            bytes: ByteArray,
            password: CharArray,
            errors: MutableList<String>
        ): KeyStore? {
            // Android's default keystore is PKCS12; JKS engines are not
            // guaranteed to exist on-device. Try PKCS12 first.
            for (type in listOf("PKCS12", "JKS")) {
                val store = try {
                    KeyStore.getInstance(type)
                } catch (e: Throwable) {
                    errors.add("$type unavailable (${e.message})")
                    continue
                }
                try {
                    java.io.ByteArrayInputStream(bytes).use { store.load(it, password) }
                    return store
                } catch (e: Throwable) {
                    errors.add("$type: ${e.message ?: e.javaClass.simpleName}")
                }
            }
            return null
        }

        private fun firstKeyAlias(store: KeyStore): String? {
            val aliases = store.aliases()
            while (aliases.hasMoreElements()) {
                val alias = aliases.nextElement()
                if (store.isKeyEntry(alias)) return alias
            }
            return null
        }
    }
}
