# Documents

A simple viewer for PDFs, eBooks and office documents on Android. It only shows files; it never edits them.

It replaces three earlier apps, PDF Reader, eBook Reader and Document Viewer, with one app.

## Features

- Opens files from the phone with the **Open file** button, or from other apps with **Open with** or **Share**
- One **Recent** list for every type, with a coloured badge for the type and the position (page, chapter, sheet or percentage), each file reopening where you left off. Books also show their author
- Tap the page to hide the bars and read full screen
- Light, Paper, Sepia and Dark themes, shared by every viewer and remembered between sessions. Paper is a warm off-white, low-glare page
- The type is detected from what is inside the file, not from its name

### PDF

- Pages scroll from top to bottom
- Pinch to zoom (up to 5×), double-tap to zoom in or back out
- Go to page: tap the page number at the bottom, or use the menu
- The Dark theme turns white pages black with light text
- Search the text of the PDF, with every match highlighted and buttons for the previous and next match (Android 15, or Android 12 to 14 with a recent Google Play system update)
- Password-protected PDFs ask for their password (same Android versions as search). The password is never stored

### eBooks (EPUB)

- EPUB 2 and EPUB 3 books, without DRM
- Chapters scroll from top to bottom, with buttons for the previous and next chapter
- Table of contents: tap an entry to jump to it, or tap the chapter number at the bottom
- Text size (A− / A+) and line spacing, remembered between sessions
- Links inside the book work; links to websites do nothing

### Office documents

- **DOCX** (Word) and **ODT** (OpenDocument text): paragraphs and headings; bold, italic, underline, strikethrough, text size, colour, highlight and alignment; bulleted and numbered lists; tables with merged cells; pictures (PNG, JPEG, GIF, WebP, BMP and SVG); page breaks shown as a thin line
- **XLSX** (Excel) and **ODS** (OpenDocument spreadsheet): one sheet at a time, with sheet tabs at the bottom and a header row of column letters and a column of row numbers that stay in place while scrolling; merged cells; bold, italic, text colour, fill colour, alignment and column widths. Numbers, dates and percentages are shown with the file's number formats (built-in and simple custom ones), and formulas show their saved results; they are never calculated
- **PPTX** (PowerPoint) and **ODP** (OpenDocument presentation): all slides one below the other, each as wide as the screen, with text boxes and pictures in their places, the same text formatting as documents, bullets and numbering, tables and solid slide backgrounds. Tap "Slide n / total" at the bottom, or use **Go to slide** in the menu, to jump to a slide
- Text size (A− / A+). Spreadsheets and slides keep their own colours; only the background around them follows the theme
- Links to headings and bookmarks inside the document work; links to websites do nothing

## Privacy

No ads, no analytics, no tracking and no logging.

- The app has **no internet permission**, so it can't send anything anywhere. The build removes that permission even if a library asks for it.
- PDFs are drawn by Android's built-in PDF renderer. No third-party PDF library is used.
- Books, and documents converted to a page in the app, are shown in Android's built-in WebView with JavaScript, file access and Safe Browsing turned off. Every file is served from inside the book or document; any other address gets an empty answer. WebView usage statistics are turned off too.
- No third-party EPUB or office library is used. Books and documents are read with Java's built-in zip support and Android's XML pull parser, with limits against damaged or malicious files. All text from documents is escaped, and only checked colours and sizes are used for styling.
- The app only reads the files you open. It doesn't ask for storage permission.
- The recent files list, positions and settings are stored only in the app's own storage. Remove a file with ✕, or use **Clear recent files**. Removing a file also gives up the app's access to it.
- Android backup and device-to-device transfer are turned off.
- If a file can't be read directly, the app makes a temporary private copy, deleted when the file is closed (or the next time the app starts).
- Only `content://` links are accepted from other apps, never direct file paths.

## Limitations

- **PDF:** on Android 11 and older, and on Android 12 to 14 without a recent Google Play system update, text can't be searched and password-protected PDFs can't be opened. Text can't be selected or copied.
- **eBooks:** only EPUB; MOBI, AZW and FB2 aren't supported. Books with DRM (for example Adobe DRM from shops and libraries) can't be opened. Fixed-layout books (comics, picture books) may not look right, and books that need JavaScript, audio or video won't fully work.
- **Office documents:**
  - Old binary Office files (.doc, .xls, .ppt) and password-protected files can't be opened. Macros never run.
  - Comments, tracked changes, headers, footers and footnotes aren't shown. Charts, SmartArt, equations, shapes, embedded objects and EMF/WMF pictures are shown as a grey box with a label.
  - Layout is simplified: fonts, line spacing, indents, columns, text wrapping around pictures and page size aren't kept. Lists use simple bullets and numbers.
  - Very long documents and very large presentations are cut short, with a note at the end. Only the first 5,000 rows and 100 columns of a sheet are shown.
  - In presentations, shapes other than rectangles aren't drawn (their text is shown), and gradient or picture backgrounds, animations, transitions, speaker notes, theme fonts and text sizes set only in the slide master aren't used. Text that doesn't fit its box may overlap.
  - In spreadsheets, formulas are never recalculated: if a file was saved without results, those cells are empty. Charts, pictures, comments, conditional formatting, cell borders and indexed (legacy palette) colours aren't shown; hidden rows and columns are shown like the others; complex custom number formats fall back to the plain value. Hidden sheets aren't listed.
- Files opened with **Open with** or **Share** only appear under Recent when the sending app allows lasting access. Files picked with **Open file** always do.

## Download / build

Download the newest signed APK: **[Documents.apk](https://github.com/jayveerraj/Documents/releases/latest/download/Documents.apk)**

The app is built by GitHub Actions ([`.github/workflows/android.yml`](.github/workflows/android.yml)) on every push to `main`, or manually from the **Actions** tab (**Android Build** → **Run workflow**).
Only a signed release build is made: minified, without logging, and not debuggable. No debug or unsigned APK is ever built; the build fails if the key is missing.
It is signed with the Documents release key, stored only as GitHub Actions secrets (`DOCUMENTS_KEYSTORE_BASE64`, `DOCUMENTS_KEYSTORE_PASSWORD`, `DOCUMENTS_KEY_ALIAS`), so every new build installs as an update and keeps your recent files. The key must never change, or new builds can't be installed over an older one.
Each build on `main` replaces the APK in the `latest-build` release, and is also kept as the `Documents-release` artifact of its workflow run.

## License

GPL-3.0, see [LICENSE](LICENSE).