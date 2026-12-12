package com.loaderforge.editor.core

import android.content.Context
import com.reandroid.apk.ApkModule
import com.reandroid.apk.ResFile
import com.reandroid.arsc.chunk.PackageBlock
import com.reandroid.arsc.chunk.TableBlock
import com.reandroid.dex.model.DexFile as ArscDexFile
import com.reandroid.dex.sections.SectionType
import com.reandroid.arsc.chunk.xml.ResXmlAttribute
import com.reandroid.arsc.chunk.xml.ResXmlElement
import com.reandroid.arsc.model.ResourceEntry
import com.reandroid.arsc.value.DataType
import java.io.File
import java.util.Locale
import java.util.zip.ZipFile

class ApkScanner(private val context: Context) {

    fun load(source: File, onProgress: (String) -> Unit): ProjectMeta {
        require(source.isFile) { "APK not found: ${source.absolutePath}" }
        val workspace = File(context.filesDir, "workspace").apply { mkdirs() }
        val working = File(workspace, "input.apk")
        if (!sameFile(source, working)) {
            onProgress("Copying APK")
            val temp = File(workspace, "input.copying.apk")
            Utils.copyFile(source, temp)
            if (working.exists()) working.delete()
            if (!temp.renameTo(working)) {
                Utils.copyFile(temp, working)
                temp.delete()
            }
        }

        val strings = LinkedHashMap<String, StringResItem>()
        val colors = LinkedHashMap<String, ColorResItem>()
        val images = LinkedHashMap<String, ImageResItem>()
        val fonts = LinkedHashMap<String, FontResItem>()
        val xmlTexts = ArrayList<XmlTextItem>()
        val xmlColors = ArrayList<XmlColorItem>()
        val layoutNodes = ArrayList<LayoutNodeItem>()
        val allXmlPaths = LinkedHashSet<String>()
        val refStringsByFile = HashMap<String, LinkedHashSet<String>>()
        val refDrawablesByFile = HashMap<String, LinkedHashSet<String>>()
        val refColorsByFile = HashMap<String, LinkedHashSet<String>>()
        var appName = ""
        var packageName = ""
        var versionName = ""
        var versionCode = 0
        val iconPaths = LinkedHashSet<String>()

        val module = ApkModule.loadApkFile(working)
        try {
            val manifest = module.androidManifestBlock
                ?: throw IllegalStateException("AndroidManifest.xml not found")
            val table = module.tableBlock
                ?: throw IllegalStateException("resources.arsc not found")
            val pkg = table.pickOne()
                ?: throw IllegalStateException("No package found in resources.arsc")

            packageName = manifest.packageName ?: pkg.name ?: ""
            versionName = manifest.versionName ?: ""
            versionCode = manifest.versionCode ?: 0

            val labelRef = manifest.applicationLabelReference
            appName = when {
                labelRef != null -> table.getResource(labelRef)?.get()?.dataAsString
                else -> manifest.applicationLabelString
            }?.takeIf { it.isNotBlank() } ?: packageName

            val iconIds = listOf(manifest.iconResourceId, manifest.roundIconResourceId)
                .filter { it != 0 }
            for (iconId in iconIds) {
                val res = table.getResource(iconId) ?: continue
                for (entry in res) {
                    if (entry.valueType == DataType.STRING) {
                        entry.dataAsString?.let { iconPaths.add(it) }
                    }
                }
            }

            onProgress("Reading strings and colours")
            readStrings(pkg, strings)
            readColors(pkg, colors)

            onProgress("Scanning resource files")
            val resFiles = module.listResFiles()
            for (resFile in resFiles) {
                val path = resFile.filePath ?: continue
                if (!path.startsWith("res/")) continue
                collectFileResource(resFile, path, images, fonts)
            }

            onProgress("Reading layouts and XML text")
            allXmlPaths.addAll(resFiles.mapNotNull { it.filePath })
            for (resFile in resFiles) {
                val path = resFile.filePath ?: continue
                if (!path.startsWith("res/") || !path.endsWith(".xml")) continue
                if (!resFile.isBinaryXml) continue
                if (path.startsWith("res/anim/") || path.startsWith("res/animator/")) continue
                try {
                    val doc = resFile.readAsXmlDocument() ?: continue
                    val root = doc.documentElement ?: continue
                    var index = -1
                    fun walk(element: ResXmlElement) {
                        index++
                        val myIndex = index
                        val tag = element.name ?: ""
                        val elemAttrs = ArrayList<ResXmlAttribute>()
                        val attrs = element.attributes
                        while (attrs.hasNext()) {
                            val attr = attrs.next() ?: continue
                            elemAttrs.add(attr)
                            collectXmlAttribute(path, myIndex, tag, attr, xmlTexts, xmlColors)
                            collectReference(path, attr, table, refStringsByFile, refDrawablesByFile, refColorsByFile)
                        }
                        if (path.startsWith("res/layout") && layoutNodes.size < 600) {
                            collectLayoutNode(
                                path, myIndex, tag, elemAttrs, table, strings, colors, xmlColors, layoutNodes
                            )
                        }
                        val children = element.iterator()
                        while (children.hasNext()) {
                            val node = children.next()
                            if (node is ResXmlElement) walk(node)
                        }
                    }
                    walk(root)
                } catch (_: Throwable) {
                    // Some obfuscated/protected XML files cannot be read. Skip them.
                }
            }
        } finally {
            try {
                module.close()
            } catch (_: Throwable) {
            }
        }

        onProgress("Scanning panel links")
        val dexFiles = ArrayList<String>()
        val urls = scanZipUrls(working, strings.values.map { it.value }, dexFiles)

        // Popup / floating menu detection: layouts whose name or referenced
        // strings look like a game popup, floating window or ESP menu.
        val popupKeywords = listOf(
            "float", "popup", "menu", "esp", "overlay", "dialog", "panel", "sheet", "window"
        )
        val popupLayouts = ArrayList<String>()
        for ((file, names) in refStringsByFile) {
            val lowerFile = file.lowercase(Locale.US)
            val isLayout = lowerFile.startsWith("res/layout")
            val byName = popupKeywords.any { lowerFile.contains(it) }
            val byRefs = names.any { n -> popupKeywords.any { n.lowercase(Locale.US).contains(it) } }
            if (isLayout && (byName || byRefs) && file !in popupLayouts) popupLayouts.add(file)
        }
        // Layouts with float/popup keywords in their file name but no string refs.
        for (file in allXmlPaths) {
            val lowerFile = file.lowercase(Locale.US)
            if (lowerFile.startsWith("res/layout") && lowerFile.endsWith(".xml") &&
                listOf("float", "popup", "overlay").any { lowerFile.contains(it) } &&
                file !in popupLayouts
            ) {
                popupLayouts.add(file)
            }
        }
        val popupStringNames = LinkedHashSet<String>()
        val popupDrawableNames = LinkedHashSet<String>()
        val popupColorNames = LinkedHashSet<String>()
        for (file in popupLayouts) {
            refStringsByFile[file]?.let { popupStringNames.addAll(it) }
            refDrawablesByFile[file]?.let { popupDrawableNames.addAll(it) }
            refColorsByFile[file]?.let { popupColorNames.addAll(it) }
        }
        val popupStrings = popupStringNames.mapNotNull { strings[it] }
            .sortedWith(
                compareByDescending<StringResItem> {
                    if (it.name.lowercase(Locale.US).contains("title")) 1 else 0
                }.thenBy { it.name.lowercase(Locale.US) }
            )
        val popupColors = xmlColors.filter { item ->
            val base = item.file.substringAfterLast('/').substringBeforeLast('.')
                .lowercase(Locale.US)
            item.file in popupLayouts || base in popupDrawableNames
        }
        // Fill each node's background-drawable colours (solid/stroke/gradient)
        // now that every drawable XML has been scanned.
        val filledNodes = layoutNodes.map { node ->
            val bg = node.backgroundName
            if (bg != null && node.drawableColors.isEmpty()) {
                val cols = xmlColors.filter { item ->
                    item.file.substringAfterLast('/').substringBeforeLast('.')
                        .equals(bg, ignoreCase = true)
                }.take(6)
                if (cols.isNotEmpty()) node.copy(drawableColors = cols) else node
            } else {
                node
            }
        }
        val nativeLibs = ArrayList<String>()
        try {
            ZipFile(working).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val name = entries.nextElement().name
                    if (name.startsWith("lib/") && name.endsWith(".so")) nativeLibs.add(name)
                }
            }
        } catch (_: Throwable) {
        }

        // Overlay-drawn texts (game watermark / expiry line) live as DEX
        // string-pool entries drawn on a Canvas, not as resources.
        var hasOverlayExpire = false
        var hasOverlayWatermark = false
        var overlayWatermarkText: String? = null
        try {
            ZipFile(working).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (!Regex("classes\\d*\\.dex").matches(entry.name)) continue
                    if (entry.size > 64L * 1024 * 1024) continue
                    val bytes = try {
                        zip.getInputStream(entry).use { it.readBytes() }
                    } catch (_: Throwable) {
                        continue
                    }
                    var dex: ArscDexFile? = null
                    try {
                        val dexFile = ArscDexFile.read(bytes)
                        dex = dexFile
                        for (layout in dexFile) {
                            val section = layout.getSection(SectionType.STRING_ID)
                            for (id in section) {
                                val s = try {
                                    id.string
                                } catch (_: Throwable) {
                                    null
                                } ?: continue
                                if (s.contains("EXPIRE", ignoreCase = true)) hasOverlayExpire = true
                                if (appName.isNotBlank() && s.length <= 48 &&
                                    (s == appName || s.contains(appName, ignoreCase = true))
                                ) {
                                    hasOverlayWatermark = true
                                    if (overlayWatermarkText == null) overlayWatermarkText = s
                                }
                            }
                        }
                    } catch (_: Throwable) {
                    } finally {
                        try {
                            dex?.close()
                        } catch (_: Throwable) {
                        }
                    }
                }
            }
        } catch (_: Throwable) {
        }

        return ProjectMeta(
            sourceApk = source,
            workingApk = working,
            displayName = appName,
            packageName = packageName,
            versionName = versionName,
            versionCode = versionCode,
            iconPaths = iconPaths.toList(),
            strings = strings.values.sortedBy { it.name.lowercase(Locale.US) },
            colors = colors.values.sortedBy { it.name.lowercase(Locale.US) },
            images = images.values.sortedBy { it.path.lowercase(Locale.US) },
            fonts = fonts.values.sortedBy { it.path.lowercase(Locale.US) },
            xmlTexts = xmlTexts,
            xmlColors = xmlColors,
            urls = urls,
            dexFiles = dexFiles,
            popupLayouts = popupLayouts.sorted(),
            popupStrings = popupStrings,
            popupColors = popupColors,
            popupColorNames = popupColorNames.toList(),
            nativeLibs = nativeLibs.sorted(),
            layoutNodes = filledNodes,
            hasOverlayExpire = hasOverlayExpire,
            hasOverlayWatermark = hasOverlayWatermark,
            overlayWatermarkText = overlayWatermarkText
        )
    }

    private fun collectReference(
        file: String,
        attr: ResXmlAttribute,
        table: TableBlock,
        refStrings: MutableMap<String, LinkedHashSet<String>>,
        refDrawables: MutableMap<String, LinkedHashSet<String>>,
        refColors: MutableMap<String, LinkedHashSet<String>>
    ) {
        try {
            val raw = try {
                attr.valueString
            } catch (_: Throwable) {
                null
            }
            if (!raw.isNullOrBlank()) {
                when {
                    raw.startsWith("@string/") -> refStrings.getOrPut(file) { LinkedHashSet() }
                        .add(raw.substringAfter('/'))
                    raw.startsWith("@drawable/") -> refDrawables.getOrPut(file) { LinkedHashSet() }
                        .add(raw.substringAfter('/'))
                    raw.startsWith("@color/") -> refColors.getOrPut(file) { LinkedHashSet() }
                        .add(raw.substringAfter('/'))
                }
            }
            val type = try {
                attr.dataType
            } catch (_: Throwable) {
                null
            }
            if (type == DataType.REFERENCE || type == DataType.DYNAMIC_REFERENCE) {
                val resId = try {
                    attr.data
                } catch (_: Throwable) {
                    0
                }
                if (resId != 0) {
                    val entry = try {
                        table.getResource(resId)
                    } catch (_: Throwable) {
                        null
                    }
                    val resName = try {
                        entry?.name
                    } catch (_: Throwable) {
                        null
                    } ?: return
                    val resType = try {
                        entry?.type
                    } catch (_: Throwable) {
                        null
                    }
                    when (resType) {
                        "string" -> refStrings.getOrPut(file) { LinkedHashSet() }.add(resName)
                        "drawable" -> refDrawables.getOrPut(file) { LinkedHashSet() }.add(resName)
                        "color" -> refColors.getOrPut(file) { LinkedHashSet() }.add(resName)
                    }
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun collectLayoutNode(
        file: String,
        elementIndex: Int,
        tag: String,
        attrs: List<ResXmlAttribute>,
        table: TableBlock,
        strings: Map<String, StringResItem>,
        colors: Map<String, ColorResItem>,
        xmlColors: List<XmlColorItem>,
        out: MutableList<LayoutNodeItem>
    ) {
        try {
            val simpleTag = tag.substringAfterLast('.')
            fun find(name: String): ResXmlAttribute? =
                attrs.firstOrNull { it.name?.equals(name, ignoreCase = true) == true }

            fun resolved(attr: ResXmlAttribute?): Triple<String?, String?, String?> {
                // Triple(value, entryName, entryType)
                if (attr == null) return Triple(null, null, null)
                val type = try { attr.dataType } catch (_: Throwable) { null }
                if (type == DataType.REFERENCE || type == DataType.DYNAMIC_REFERENCE) {
                    val resId = try { attr.data } catch (_: Throwable) { 0 }
                    if (resId != 0) {
                        val entry = try { table.getResource(resId) } catch (_: Throwable) { null }
                        val entryName = try { entry?.name } catch (_: Throwable) { null }
                        val entryType = try { entry?.type } catch (_: Throwable) { null }
                        val value = when (entryType) {
                            "string" -> entryName?.let { strings[it]?.value }
                            "color" -> entryName?.let { colors[it]?.hex }
                            else -> entryName
                        }
                        return Triple(value, entryName, entryType)
                    }
                }
                val value = try { attr.valueString } catch (_: Throwable) { null }
                return Triple(value, null, null)
            }

            fun keyOf(attr: ResXmlAttribute?): String? {
                if (attr == null) return null
                val name = try { attr.name } catch (_: Throwable) { null } ?: return null
                val id = try { attr.nameId } catch (_: Throwable) { 0 }
                return "$file|$elementIndex|$id|$name"
            }

            fun dimOf(attr: ResXmlAttribute?): Float? {
                if (attr == null) return null
                val type = try { attr.dataType } catch (_: Throwable) { null }
                if (type != DataType.DIMENSION) return null
                val data = try { attr.data } catch (_: Throwable) { return null }
                val v = Utils.dimensionValue(data)
                return if (v.isFinite() && v > 0f) v else null
            }

            val textAttr = find("text") ?: find("hint")
            val (textValue, stringName, _) = resolved(textAttr)
            val srcAttr = find("src")
            val (srcValue, srcName, srcType) = resolved(srcAttr)
            val imageName = when {
                srcType == "drawable" -> srcName
                !srcValue.isNullOrBlank() && (srcValue.contains('/') || srcValue.endsWith(".png")) -> srcValue
                else -> null
            }
            val bgAttrEarly = find("background")
            val (bgValueEarly, bgNameEarly, bgTypeEarly) = resolved(bgAttrEarly)
            val isContainer = simpleTag in setOf(
                "LinearLayout", "FrameLayout", "RelativeLayout", "ConstraintLayout",
                "CardView", "ScrollView", "View"
            ) && bgAttrEarly != null
            val interesting = simpleTag in setOf(
                "TextView", "Button", "EditText", "CheckBox", "RadioButton", "ImageView", "SeekBar", "Switch"
            ) || !textValue.isNullOrBlank() || imageName != null || isContainer
            if (!interesting) return
            if (textValue.isNullOrBlank() && imageName == null && !isContainer &&
                simpleTag !in setOf("Button", "ImageView", "SeekBar")
            ) {
                return
            }

            val textColorAttr = find("textColor")
            val (colorHex, colorName, colorType) = resolved(textColorAttr)
            val bgAttr = bgAttrEarly
            val bgValue = bgValueEarly
            val bgName = bgNameEarly
            val bgType = bgTypeEarly
            var backgroundHex: String? = if (bgType == "color") bgValue else null
            if (backgroundHex == null && bgType == "drawable" && bgName != null) {
                val entry = xmlColors.firstOrNull { item ->
                    item.file.substringAfterLast('/').substringBeforeLast('.')
                        .equals(bgName, ignoreCase = true) && item.attrName.contains("color")
                }
                backgroundHex = entry?.hex
            }

            val styleAttr = find("textStyle")
            val styleFlags = try {
                if (styleAttr != null) styleAttr.data else 0
            } catch (_: Throwable) {
                0
            }
            val marginStart = dimOf(find("layout_marginStart") ?: find("layout_marginLeft")) ?: 0f
            val marginTop = dimOf(find("layout_marginTop")) ?: 0f

            out.add(
                LayoutNodeItem(
                    file = file,
                    elementIndex = elementIndex,
                    tag = simpleTag,
                    text = textValue ?: "",
                    stringName = stringName,
                    xmlTextKey = if (stringName == null) keyOf(textAttr) else null,
                    textColorHex = colorHex?.takeIf { it.startsWith('#') },
                    colorName = colorName,
                    xmlColorKey = if (colorName == null) keyOf(textColorAttr) else null,
                    backgroundHex = backgroundHex?.takeIf { it.startsWith('#') },
                    backgroundName = bgName,
                    bgXmlColorKey = if (bgType == "color") keyOf(bgAttr) else null,
                    textSizeSp = dimOf(find("textSize")),
                    textStyleFlags = styleFlags,
                    widthDp = dimOf(find("layout_width")),
                    heightDp = dimOf(find("layout_height")),
                    marginStartDp = marginStart,
                    marginTopDp = marginTop,
                    imageName = imageName,
                    isContainer = isContainer
                )
            )
        } catch (_: Throwable) {
        }
    }

    private fun readStrings(pkg: PackageBlock, out: MutableMap<String, StringResItem>) {
        val iterator: Iterator<ResourceEntry> = pkg.getResources("string")
        while (iterator.hasNext()) {
            val resource = iterator.next() ?: continue
            val name = resource.name ?: continue
            val entry = try {
                resource.get() ?: resource.any()
            } catch (_: Throwable) {
                null
            } ?: continue
            val value = try {
                entry.dataAsString
            } catch (_: Throwable) {
                null
            } ?: continue
            if (value.length > 4000) continue
            out[name] = StringResItem(name, value, resource.configsCount)
        }
    }

    private fun readColors(pkg: PackageBlock, out: MutableMap<String, ColorResItem>) {
        val iterator: Iterator<ResourceEntry> = pkg.getResources("color")
        while (iterator.hasNext()) {
            val resource = iterator.next() ?: continue
            val name = resource.name ?: continue
            val entry = try {
                resource.get() ?: resource.any()
            } catch (_: Throwable) {
                null
            } ?: continue
            val color = try {
                entry.dataAsColor
            } catch (_: Throwable) {
                null
            } ?: continue
            out[name] = ColorResItem(name, color.toHexString().uppercase(Locale.US), resource.configsCount)
        }
    }

    private fun collectFileResource(
        resFile: ResFile,
        path: String,
        images: MutableMap<String, ImageResItem>,
        fonts: MutableMap<String, FontResItem>
    ) {
        val isImage = Utils.isImagePath(path)
        val isFont = path.startsWith("res/font/") || Utils.isFontPath(path)
        if (!isImage && !isFont) return
        val entries = try {
            resFile.toList()
        } catch (_: Throwable) {
            emptyList()
        }
        val names = entries.mapNotNull { it.name }.distinct()
        val first = entries.firstOrNull()
        val type = first?.typeName ?: path.substringAfter("res/").substringBefore('/')
        val resName = names.firstOrNull() ?: path.substringAfterLast('/').substringBeforeLast('.')
        val size = try {
            resFile.inputSource.length
        } catch (_: Throwable) {
            resFile.inputSource.length
        }
        if (isImage) {
            images.putIfAbsent(path, ImageResItem(path, names.firstOrNull() ?: resName, type, size))
        }
        if (isFont) {
            fonts.putIfAbsent(path, FontResItem(path, names.firstOrNull() ?: resName, size))
        }
    }

    private fun collectXmlAttribute(
        file: String,
        elementIndex: Int,
        tag: String,
        attr: ResXmlAttribute,
        xmlTexts: MutableList<XmlTextItem>,
        xmlColors: MutableList<XmlColorItem>
    ) {
        val name = attr.name ?: return
        val value = try {
            attr.valueString
        } catch (_: Throwable) {
            null
        } ?: return
        val type = try {
            attr.dataType
        } catch (_: Throwable) {
            null
        }
        val uri = attr.uri
        val attrId = attr.nameId
        if (type != null && type.isColor) {
            xmlColors.add(
                XmlColorItem(
                    file = file,
                    elementIndex = elementIndex,
                    attrName = name,
                    attrUri = uri,
                    attrId = attrId,
                    tag = tag,
                    hex = value.uppercase(Locale.US)
                )
            )
            return
        }
        if (type != DataType.STRING) return
        if (value.isBlank() || value.length > 300) return
        if (value.startsWith("@") || value.startsWith("?") || value.startsWith("http")) return
        if (value.matches(Regex("[\\d.\\-+]+"))) return
        val lowerName = name.lowercase(Locale.US)
        if (lowerName == "tag" || lowerName == "id" || lowerName == "name") return
        val textLike = isTextAttribute(lowerName) ||
            (value.length > 1 && value.any { it.isLetter() } && value.contains(' '))
        xmlTexts.add(
            XmlTextItem(
                file = file,
                elementIndex = elementIndex,
                attrName = name,
                attrUri = uri,
                attrId = attrId,
                tag = tag,
                value = value,
                textLike = textLike
            )
        )
    }

    private fun isTextAttribute(name: String): Boolean {
        return name in setOf(
            "text", "hint", "title", "summary", "label", "message", "placeholder",
            "contentdescription", "errormessage", "buttontext", "texton", "textoff",
            "dialogtitle", "subtitle", "description", "caption", "prompt"
        )
    }

    private fun scanZipUrls(
        apk: File,
        resourceStrings: List<String>,
        dexFiles: MutableList<String>
    ): List<UrlHit> {
        val counts = LinkedHashMap<String, IntArray>() // dex, asset, resource
        fun add(url: String, index: Int) {
            val arr = counts.getOrPut(url) { IntArray(3) }
            arr[index] = arr[index] + 1
        }

        try {
            ZipFile(apk).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (entry.isDirectory) continue
                    val name = entry.name
                    if (name.startsWith("META-INF/") || name == "resources.arsc") continue
                    val isDex = Regex("classes\\d*\\.dex").matches(name)
                    if (!isDex && !Utils.isTextAsset(name)) continue
                    if (entry.size > 8L * 1024 * 1024) continue
                    try {
                        val bytes = zip.getInputStream(entry).use { it.readBytes() }
                        if (isDex) {
                            dexFiles.add(name)
                            extractUrls(bytes).forEach { add(it, 0) }
                        } else {
                            extractUrls(bytes).forEach { add(it, 1) }
                        }
                    } catch (_: Throwable) {
                    }
                }
            }
        } catch (_: Throwable) {
        }
        for (text in resourceStrings) {
            extractUrls(text.toByteArray(Charsets.UTF_8)).forEach { add(it, 2) }
        }
        return counts.entries
            .map { (url, c) -> UrlHit(url, c[0], c[1], c[2]) }
            .sortedWith(compareByDescending<UrlHit> { it.total }.thenBy { it.url })
            .take(300)
    }

    private fun extractUrls(bytes: ByteArray): List<String> {
        if (bytes.isEmpty()) return emptyList()
        val text = String(bytes, Charsets.ISO_8859_1)
        val regex = Regex("""https?://[^\s"'<>\\\u0000-\u001F\u007F]+""", RegexOption.IGNORE_CASE)
        val results = ArrayList<String>()
        for (match in regex.findAll(text)) {
            var url = match.value
                .trimEnd('.', ',', ';', ')', ']', '}', '\'', '"', ':')
                .replace("&amp;", "&")
            if (url.length < 10) continue
            if (url.contains("schemas.android.com")) continue
            results.add(url)
        }
        return results
    }

    private fun sameFile(a: File, b: File): Boolean {
        return try {
            a.canonicalFile == b.canonicalFile
        } catch (_: Throwable) {
            a.absolutePath == b.absolutePath
        }
    }
}
