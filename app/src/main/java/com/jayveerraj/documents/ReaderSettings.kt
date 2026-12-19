package com.jayveerraj.documents

enum class ReaderTheme(val background: Long, val text: String, val link: String) {
    Light(0xFFFFFFFF, "#1C1C1C", "#1A5FB4"),
    Paper(0xFFF6F1E7, "#2E2A24", "#2F5D8A"),
    Sepia(0xFFF4ECD8, "#5B4636", "#8A4B12"),
    Dark(0xFF121212, "#DDDDDD", "#8AB4F8"),
}

enum class LineSpacing(val value: String) {
    Compact("1.3"),
    Normal("1.5"),
    Wide("1.8"),
}

/**
 * How files are shown. The theme applies to every format; [textZoom] (in percent of the file's own
 * text size) to books and office documents; [lineSpacing] to books only.
 */
data class ReaderSettings(
    val textZoom: Int = 100,
    val theme: ReaderTheme = ReaderTheme.Light,
    val lineSpacing: LineSpacing = LineSpacing.Normal,
) {
    fun smaller() = copy(textZoom = (textZoom - ZOOM_STEP).coerceAtLeast(MIN_ZOOM))
    fun larger() = copy(textZoom = (textZoom + ZOOM_STEP).coerceAtMost(MAX_ZOOM))

    companion object {
        const val MIN_ZOOM = 60
        const val MAX_ZOOM = 250
        const val ZOOM_STEP = 10
    }
}
