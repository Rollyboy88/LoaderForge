package com.loaderforge.editor.core

import android.content.Context
import com.reandroid.apk.ApkModule
import com.reandroid.apk.ResFile
import com.reandroid.arsc.chunk.PackageBlock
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
            val xmlPaths = resFiles.mapNotNull { it.filePath }.toHashSet()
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
                        val attrs = element.attributes
                        while (attrs.hasNext()) {
                            val attr = attrs.next() ?: continue
                            collectXmlAttribute(path, myIndex, tag, attr, xmlTexts, xmlColors)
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
            dexFiles = dexFiles
        )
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
