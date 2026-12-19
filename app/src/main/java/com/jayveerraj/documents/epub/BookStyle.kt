package com.jayveerraj.documents.epub

import com.jayveerraj.documents.ReaderSettings
import com.jayveerraj.documents.ReaderTheme

/**
 * The style sheet added after the book's own styles. The padding (in CSS pixels, which are dp)
 * keeps the text clear of the app's top and bottom bars.
 */
fun readerCss(settings: ReaderSettings, topPadding: Int, bottomPadding: Int): String {
    val theme = settings.theme
    val background = "#%06X".format(theme.background and 0xFFFFFF)
    val colors = if (theme == ReaderTheme.Light) "" else """
        body * { color: inherit !important; background-color: transparent !important; }
        a, a * { color: ${theme.link} !important; }
    """
    // Paper softens pictures a little so they don't glare against the warm page.
    val images = if (theme == ReaderTheme.Paper) "img, svg { filter: sepia(0.08) brightness(0.96); }" else ""
    return """
        html, body { background-color: $background !important; color: ${theme.text} !important; }
        body {
            margin: 0 !important;
            padding: ${topPadding}px 20px ${bottomPadding}px 20px !important;
            line-height: ${settings.lineSpacing.value} !important;
            overflow-wrap: break-word;
        }
        body * { line-height: inherit !important; }
        img { max-width: 100% !important; height: auto !important; }
        svg, video { max-width: 100% !important; }
        pre { white-space: pre-wrap !important; }
        $colors
        $images
    """.trimIndent()
}
