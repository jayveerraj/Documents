package com.jayveerraj.documents.office

import com.jayveerraj.documents.ReaderSettings
import com.jayveerraj.documents.ReaderTheme

/**
 * The viewer's style sheet, added after the page's own styles. The padding (in CSS pixels, which are dp)
 * keeps the content clear of the app's top and bottom bars. Text documents get the theme's colours;
 * spreadsheets and slides keep their own colours, and only the background around them follows the theme.
 */
fun viewerCss(settings: ReaderSettings, kind: DocKind, topPadding: Int, bottomPadding: Int): String {
    val theme = settings.theme
    val background = "#%06X".format(theme.background and 0xFFFFFF)
    if (kind != DocKind.Document) {
        return """
            html, body { background-color: $background !important; }
            body { margin: 0 !important; padding: ${topPadding}px 0 ${bottomPadding}px 0 !important; }
            .sn { scroll-margin-top: ${topPadding}px; }
        """.trimIndent()
    }
    val colors = if (theme == ReaderTheme.Light) "" else """
        body * { color: inherit !important; background-color: transparent !important; border-color: ${theme.text} !important; }
        a, a * { color: ${theme.link} !important; }
    """
    // Paper softens pictures a little so they don't glare against the warm page.
    val images = if (theme == ReaderTheme.Paper) "img, svg { filter: sepia(0.08) brightness(0.96); }" else ""
    return """
        html, body { background-color: $background !important; color: ${theme.text} !important; }
        body { margin: 0 !important; padding: ${topPadding}px 20px ${bottomPadding}px 20px !important; }
        $colors
        $images
    """.trimIndent()
}
