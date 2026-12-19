package com.jayveerraj.documents.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.jayveerraj.documents.FileKind
import com.jayveerraj.documents.FileType
import com.jayveerraj.documents.OpenBook
import com.jayveerraj.documents.OpenDoc
import com.jayveerraj.documents.OpenPdf
import com.jayveerraj.documents.R
import com.jayveerraj.documents.ReaderViewModel
import com.jayveerraj.documents.RecentFile
import com.jayveerraj.documents.epub.BookViewerScreen
import com.jayveerraj.documents.office.DocViewerScreen
import com.jayveerraj.documents.pdf.PageTheme
import com.jayveerraj.documents.pdf.PdfViewerScreen
import kotlin.math.roundToInt

private val PdfRed = Color(0xFFD32F2F)
private val BookBrown = Color(0xFF6D4C41)
private val WordBlue = Color(0xFF2B579A)
private val ExcelGreen = Color(0xFF217346)
private val PowerPointOrange = Color(0xFFC43E1C)

@Composable
fun ReaderApp(viewModel: ReaderViewModel, onLeave: () -> Unit) {
    // Kept here so the list stays where it was after reading a file.
    val listState = rememberLazyListState()
    AnimatedContent(
        targetState = viewModel.document,
        transitionSpec = { screenTransition() },
        label = "screen",
    ) { document ->
        if (document == null) {
            HomeScreen(
                recents = viewModel.recents,
                loading = viewModel.loading,
                error = viewModel.error,
                listState = listState,
                onErrorShown = viewModel::clearError,
                onOpen = { viewModel.open(it, external = false) },
                onOpenRecent = { viewModel.open(Uri.parse(it.uri), external = false) },
                onRemove = viewModel::remove,
                onClear = viewModel::clearRecents,
            )
            viewModel.passwordRequest?.let { request ->
                PasswordDialog(
                    wrongPassword = request.wrongPassword,
                    onOpen = viewModel::submitPassword,
                    onDismiss = viewModel::cancelPassword,
                )
            }
        } else {
            // While it animates away after closing, the viewer no longer reports back.
            val current = { viewModel.document === document }
            val onPositionChange = { page: Int, fraction: Float ->
                if (current()) {
                    viewModel.currentPage = page
                    viewModel.currentFraction = fraction
                }
            }
            val onBack = {
                if (current()) {
                    viewModel.closeDocument()
                    if (document.external) onLeave()
                }
            }
            val settings = viewModel.settings
            when (document) {
                is OpenPdf -> PdfViewerScreen(
                    document = document,
                    theme = PageTheme.of(settings.theme),
                    onThemeChange = { viewModel.updateSettings(settings.copy(theme = it.readerTheme)) },
                    onPageChange = { if (current()) viewModel.currentPage = it },
                    onBack = onBack,
                )
                is OpenBook -> BookViewerScreen(
                    document = document,
                    settings = settings,
                    onSettingsChange = viewModel::updateSettings,
                    onPositionChange = onPositionChange,
                    onBack = onBack,
                )
                is OpenDoc -> DocViewerScreen(
                    document = document,
                    settings = settings,
                    onSettingsChange = viewModel::updateSettings,
                    onPositionChange = onPositionChange,
                    onBack = onBack,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun HomeScreen(
    recents: List<RecentFile>,
    loading: Boolean,
    error: Int?,
    listState: LazyListState,
    onErrorShown: () -> Unit,
    onOpen: (Uri) -> Unit,
    onOpenRecent: (RecentFile) -> Unit,
    onRemove: (RecentFile) -> Unit,
    onClear: () -> Unit,
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onOpen(uri)
    }
    val openPicker = { if (!loading) picker.launch(FileType.MIME_TYPES) }
    val snackbar = remember { SnackbarHostState() }
    val errorText = error?.let { stringResource(it) }
    LaunchedEffect(errorText) {
        if (errorText != null) {
            snackbar.showSnackbar(errorText)
            onErrorShown()
        }
    }
    var menuOpen by remember { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val atTop by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 } }
    // Insets that ignore the viewer's full-screen mode, so nothing jumps while it closes.
    val insets = WindowInsets.systemBarsIgnoringVisibility

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    if (recents.isNotEmpty()) {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more))
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.clear_recent)) },
                                onClick = {
                                    menuOpen = false
                                    onClear()
                                },
                            )
                        }
                    }
                },
                windowInsets = insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = openPicker,
                expanded = atTop || recents.isEmpty(),
                icon = { Icon(painterResource(R.drawable.ic_files), contentDescription = null) },
                text = { Text(stringResource(R.string.open_file)) },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = insets,
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            Crossfade(targetState = recents.isEmpty(), label = "home") { empty ->
                if (empty) {
                    EmptyState(onOpen = openPicker, modifier = Modifier.fillMaxSize().padding(padding))
                } else {
                    RecentList(
                        recents = recents,
                        loading = loading,
                        padding = padding,
                        listState = listState,
                        onOpen = onOpenRecent,
                        onRemove = onRemove,
                    )
                }
            }
            AnimatedVisibility(
                visible = loading,
                enter = fadeIn() + scaleIn(initialScale = 0.8f),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center),
            ) {
                CircularProgressIndicator()
            }
        }
    }
}

@Composable
private fun RecentList(
    recents: List<RecentFile>,
    loading: Boolean,
    padding: PaddingValues,
    listState: LazyListState,
    onOpen: (RecentFile) -> Unit,
    onRemove: (RecentFile) -> Unit,
) {
    val intro = rememberIntroProgress()
    val layoutDirection = LocalLayoutDirection.current
    val latest = recents.firstOrNull()
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = padding.calculateStartPadding(layoutDirection) + 16.dp,
            top = padding.calculateTopPadding() + 8.dp,
            end = padding.calculateEndPadding(layoutDirection) + 16.dp,
            bottom = padding.calculateBottomPadding() + 96.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (latest != null) {
            item(key = "continue:${latest.uri}") {
                ContinueCard(
                    file = latest,
                    onOpen = { if (!loading) onOpen(latest) },
                    onRemove = { onRemove(latest) },
                    modifier = Modifier.animateItem().introItem(intro, 0),
                )
            }
        }
        if (recents.size > 1) {
            item(key = "header") {
                Text(
                    stringResource(R.string.recent),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .animateItem()
                        .introItem(intro, 1)
                        .padding(start = 4.dp, top = 16.dp, bottom = 4.dp),
                )
            }
            itemsIndexed(recents.drop(1), key = { _, file -> file.uri }) { index, file ->
                RecentCard(
                    file = file,
                    onOpen = { if (!loading) onOpen(file) },
                    onRemove = { onRemove(file) },
                    modifier = Modifier.animateItem().introItem(intro, index + 2),
                )
            }
        }
    }
}

@Composable
private fun ContinueCard(file: RecentFile, onOpen: () -> Unit, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    ElevatedCard(
        onClick = onOpen,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        interactionSource = interaction,
        modifier = modifier.fillMaxWidth().pressScale(interaction),
    ) {
        Column(Modifier.padding(start = 20.dp, top = 4.dp, end = 4.dp, bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.continue_reading),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onRemove) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.remove))
                }
            }
            Column(Modifier.padding(end = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FileTypeBadge(file, size = 64.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(file.name, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (file.author.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(file.author, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            positionText(file),
                            style = MaterialTheme.typography.bodyMedium,
                            color = LocalContentColor.current.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (file.kind == FileKind.Document || file.kind == FileKind.Presentation) {
                    Spacer(Modifier.height(16.dp))
                    LinearProgressIndicator(
                        progress = { file.fraction },
                        trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentCard(file: RecentFile, onOpen: () -> Unit, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    Card(
        onClick = onOpen,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        interactionSource = interaction,
        modifier = modifier.fillMaxWidth().pressScale(interaction),
    ) {
        Row(Modifier.padding(start = 12.dp, top = 12.dp, end = 4.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            FileTypeBadge(file, size = 44.dp)
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text(file.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (file.author.isNotBlank()) {
                    Text(
                        file.author,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    positionText(file),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onRemove) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.remove),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * A rounded square colored by the file's type: red for PDF, brown for books, and blue, green or orange
 * for documents, spreadsheets and presentations, labelled with the file's extension.
 */
@Composable
private fun FileTypeBadge(file: RecentFile, size: Dp, modifier: Modifier = Modifier) {
    val container = when (file.kind) {
        FileKind.Pdf -> PdfRed
        FileKind.Book -> BookBrown
        FileKind.Document -> WordBlue
        FileKind.Spreadsheet -> ExcelGreen
        FileKind.Presentation -> PowerPointOrange
    }
    val label = when (file.kind) {
        FileKind.Pdf -> stringResource(R.string.pdf_badge)
        FileKind.Book -> null
        else -> file.name.substringAfterLast('.', "").uppercase().takeIf { it.length in 1..4 && it.all(Char::isLetterOrDigit) }
    }
    Box(
        modifier.size(size).clip(MaterialTheme.shapes.small).background(container),
        contentAlignment = Alignment.Center,
    ) {
        if (label != null) {
            Text(
                label,
                color = Color.White,
                style = if (size >= 56.dp) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
        } else {
            val icon = if (file.kind == FileKind.Book) R.drawable.ic_book else R.drawable.ic_document
            Icon(painterResource(icon), contentDescription = null, tint = Color.White, modifier = Modifier.size(size / 2))
        }
    }
}

@Composable
private fun positionText(file: RecentFile): String {
    val kind = stringResource(
        when (file.kind) {
            FileKind.Pdf -> R.string.kind_pdf
            FileKind.Book -> R.string.kind_book
            FileKind.Document -> R.string.kind_document
            FileKind.Spreadsheet -> R.string.kind_spreadsheet
            FileKind.Presentation -> R.string.kind_presentation
        },
    )
    return when (file.kind) {
        FileKind.Pdf -> stringResource(R.string.recent_page, kind, file.page + 1)
        FileKind.Book -> file.chapterTitle.ifBlank { stringResource(R.string.chapter_n, file.page + 1) }
        FileKind.Spreadsheet -> stringResource(R.string.recent_sheet, kind, file.page + 1)
        FileKind.Document, FileKind.Presentation -> stringResource(R.string.recent_position, kind, (file.fraction * 100).roundToInt())
    }
}

@Composable
private fun EmptyState(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = visible,
        enter = fadeIn(tween(400)) + scaleIn(tween(400), initialScale = 0.92f),
        modifier = modifier,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(160.dp).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.size(112.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_files),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(52.dp),
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
                Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.empty_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                FilledTonalButton(onClick = onOpen) {
                    Icon(painterResource(R.drawable.ic_files), contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.open_file))
                }
            }
        }
    }
}

@Composable
private fun PasswordDialog(wrongPassword: Boolean, onOpen: (String) -> Unit, onDismiss: () -> Unit) {
    var password by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.password_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(if (wrongPassword) R.string.password_wrong else R.string.password_text))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.password_hint)) },
                    singleLine = true,
                    isError = wrongPassword && password.isEmpty(),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                        autoCorrectEnabled = false,
                    ),
                    keyboardActions = KeyboardActions(onDone = { if (password.isNotEmpty()) onOpen(password) }),
                    modifier = Modifier.focusRequester(focus),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onOpen(password) }, enabled = password.isNotEmpty()) {
                Text(stringResource(R.string.open))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
