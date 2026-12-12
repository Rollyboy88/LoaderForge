package com.loaderforge.editor.core

import java.io.File

data class StringResItem(
    val name: String,
    val value: String,
    val configs: Int
)

data class ColorResItem(
    val name: String,
    val hex: String,
    val configs: Int
)

data class ImageResItem(
    val path: String,
    val resourceName: String,
    val type: String,
    val size: Long
)

data class FontResItem(
    val path: String,
    val resourceName: String,
    val size: Long
)

data class XmlTextItem(
    val file: String,
    val elementIndex: Int,
    val attrName: String,
    val attrUri: String?,
    val attrId: Int,
    val tag: String,
    val value: String,
    val textLike: Boolean
) {
    val key: String get() = "$file|$elementIndex|$attrId|$attrName"
}

data class XmlColorItem(
    val file: String,
    val elementIndex: Int,
    val attrName: String,
    val attrUri: String?,
    val attrId: Int,
    val tag: String,
    val hex: String
) {
    val key: String get() = "$file|$elementIndex|$attrId|$attrName"
}

data class UrlHit(
    val url: String,
    val dexCount: Int,
    val assetCount: Int,
    val resourceCount: Int
) {
    val total: Int get() = dexCount + assetCount + resourceCount
}

data class ProjectMeta(
    val sourceApk: File,
    val workingApk: File,
    val displayName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Int,
    val iconPaths: List<String>,
    val strings: List<StringResItem>,
    val colors: List<ColorResItem>,
    val images: List<ImageResItem>,
    val fonts: List<FontResItem>,
    val xmlTexts: List<XmlTextItem>,
    val xmlColors: List<XmlColorItem>,
    val urls: List<UrlHit>,
    val dexFiles: List<String>,
    val popupLayouts: List<String> = emptyList(),
    val popupStrings: List<StringResItem> = emptyList(),
    val popupColors: List<XmlColorItem> = emptyList(),
    val popupColorNames: List<String> = emptyList(),
    val nativeLibs: List<String> = emptyList(),
    val layoutNodes: List<LayoutNodeItem> = emptyList(),
    val hasOverlayExpire: Boolean = false,
    val hasOverlayWatermark: Boolean = false,
    val overlayWatermarkText: String? = null
)

data class FindReplace(
    val old: String,
    val new: String,
    val inDex: Boolean = true,
    val inAssets: Boolean = true,
    val inXml: Boolean = true,
    val inStrings: Boolean = true,
    val inNative: Boolean = true
)

data class LayoutNodeItem(
    val file: String,
    val elementIndex: Int,
    val tag: String,
    val text: String,
    val stringName: String?,
    val xmlTextKey: String?,
    val textColorHex: String?,
    val colorName: String?,
    val xmlColorKey: String?,
    val backgroundHex: String?,
    val backgroundName: String?,
    val bgXmlColorKey: String?,
    val textSizeSp: Float?,
    val textStyleFlags: Int,
    val widthDp: Float?,
    val heightDp: Float?,
    val marginStartDp: Float,
    val marginTopDp: Float,
    val imageName: String?,
    val drawableColors: List<XmlColorItem> = emptyList(),
    val isContainer: Boolean = false
) {
    val key: String get() = "$file|$elementIndex"
}

data class AllHits(
    val query: String,
    val stringHits: Int,
    val xmlHits: Int,
    val dexHits: Int,
    val assetHits: Int,
    val nativeHits: Int
)

enum class KeyMode { BUILT_IN, CUSTOM }

data class SigningOptions(
    val mode: KeyMode = KeyMode.BUILT_IN,
    val customPath: String? = null,
    val storePassword: String = "loaderforge123",
    val keyPassword: String = "loaderforge123",
    val alias: String = "loaderforge"
)

data class BuildRequest(
    val inputApk: File,
    val outputApk: File,
    val appName: String?,
    val stringEdits: Map<String, String>,
    val colorEdits: Map<String, String>,
    val xmlTextEdits: Map<String, String>,
    val xmlColorEdits: Map<String, String>,
    val imageReplacements: Map<String, String>,
    val fontReplacements: Map<String, String>,
    val replacements: List<FindReplace>,
    val uiScale: Float,
    val resizeImages: Boolean,
    val signing: SigningOptions,
    val textStyle: Int = -1,
    val newPackageName: String? = null,
    val popupWidthScale: Float = 1f,
    val popupHeightScale: Float = 1f,
    val popupTextStyle: Int = -1,
    val popupPaths: List<String> = emptyList(),
    val nodeOffsets: Map<String, Pair<Float, Float>> = emptyMap(),
    val nodeScales: Map<String, Float> = emptyMap(),
    val nodeTextStyles: Map<String, Int> = emptyMap(),
    val overlayWatermarkColor: String? = null,
    val overlayExpiryColor: String? = null,
    val overlayWatermarkText: String? = null,
    val hiddenNodes: List<String> = emptyList(),
    val removeAnimations: Boolean = false,
    val backgroundSongPath: String? = null,
    val getKeyLabel: String? = null,
    val telegramLink: String? = null
)

sealed interface BuildState {
    data object Idle : BuildState
    data class Running(val progress: Float, val step: String) : BuildState
    data class Success(val output: File, val warnings: List<String>) : BuildState
    data class Failed(val message: String) : BuildState
}

sealed interface ProjectState {
    data object Empty : ProjectState
    data class Loading(val step: String) : ProjectState
    data class Loaded(val meta: ProjectMeta) : ProjectState
    data class Failed(val message: String) : ProjectState
}
