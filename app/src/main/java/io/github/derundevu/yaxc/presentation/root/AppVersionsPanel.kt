package io.github.derundevu.yaxc.presentation.root

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.helper.AppUpdateUiState
import io.github.derundevu.yaxc.helper.InstalledChangelog
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.FeedbackKind
import io.github.derundevu.yaxc.presentation.designsystem.components.LocalYaxcFeedback
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDivider
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcFeedbackState
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcGlassPanel
import io.github.derundevu.yaxc.presentation.designsystem.components.isYaxcTv
import io.github.derundevu.yaxc.presentation.designsystem.components.rememberYaxcDialogExitFocus
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcClickable
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcDialogAction
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcDialogScroll
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcTvFocus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val APP_REPOSITORY_URL = "https://github.com/derundevu/yaxc"

@Composable
internal fun AppVersionsPanel(
    appVersion: String,
    xrayVersion: String,
    tun2socksVersion: String,
    updateState: AppUpdateUiState,
    onCheckUpdate: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val feedback = LocalYaxcFeedback.current
    var showChangelog by rememberSaveable { mutableStateOf(false) }
    var showAvailableReleaseNotes by rememberSaveable { mutableStateOf(false) }
    var showLicenses by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = modifier.fillMaxWidth().testTag("settings:versions"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = stringResource(R.string.appName),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.appInstalledVersion, appVersion),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = YaxcTheme.extendedColors.textMuted,
                )
            }
            AppUpdateCheckButton(state = updateState, onClick = onCheckUpdate)
        }

        AppUpdatePanel(
            state = updateState,
            onDownload = onDownloadUpdate,
            onInstall = onInstallUpdate,
            onOpenReleaseNotes = if (updateState.availableRelease?.releaseNotes.isNullOrBlank()) {
                null
            } else {
                { showAvailableReleaseNotes = true }
            },
            modifier = Modifier.padding(top = 12.dp),
        )

        Spacer(Modifier.height(14.dp))
        YaxcDivider()
        Spacer(Modifier.height(4.dp))

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            AboutActionRow(
                label = stringResource(R.string.appWhatsNew, appVersion),
                onClick = { showChangelog = true },
                modifier = Modifier.testTag("settings:whats-new"),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.NewReleases,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                },
            )
            YaxcDivider(modifier = Modifier.padding(horizontal = 4.dp))
            AboutActionRow(
                label = stringResource(R.string.appSourceCode),
                onClick = { openRepositoryUrl(context, feedback) },
                modifier = Modifier.testTag("settings:source-code"),
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_github),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(19.dp),
                    )
                },
            )
            YaxcDivider(modifier = Modifier.padding(horizontal = 4.dp))
            AboutActionRow(
                label = stringResource(R.string.appOpenSourceLicenses),
                onClick = { showLicenses = true },
                modifier = Modifier.testTag("settings:licenses"),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        tint = YaxcTheme.extendedColors.textMuted,
                        modifier = Modifier.size(20.dp),
                    )
                },
            )
        }

        Spacer(Modifier.height(4.dp))
        YaxcDivider()
        Spacer(Modifier.height(14.dp))

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.appComponents),
                style = MaterialTheme.typography.labelLarge,
                color = YaxcTheme.extendedColors.textMuted,
            )
            ComponentVersionRow(stringResource(R.string.xrayLabel), xrayVersion)
            ComponentVersionRow(stringResource(R.string.tun2socksLabel), tun2socksVersion)
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.madeWithPeople),
            style = MaterialTheme.typography.bodySmall,
            color = YaxcTheme.extendedColors.textMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (showChangelog) {
        InstalledChangelogDialog(appVersion = appVersion, onDismiss = { showChangelog = false })
    }
    if (showAvailableReleaseNotes) {
        val availableRelease = updateState.availableRelease
        val notesText = availableRelease?.releaseNotes
        if (availableRelease != null && !notesText.isNullOrBlank()) {
            val blocks = remember(notesText) { parseChangelog(notesText) }
            ChangelogDialog(
                title = stringResource(R.string.appWhatsNew, availableRelease.versionName),
                state = if (blocks.isEmpty()) ChangelogState.Failed else ChangelogState.Ready(blocks),
                onDismiss = { showAvailableReleaseNotes = false },
            )
        }
    }
    if (showLicenses) {
        OpenSourceLicensesDialog(onDismiss = { showLicenses = false })
    }
}

@Composable
private fun AboutActionRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable () -> Unit,
) {
    val shape = MaterialTheme.shapes.medium
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .yaxcTvFocus(shape)
            .yaxcClickable(shape = shape, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        leadingIcon()
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = YaxcTheme.extendedColors.textMuted,
            modifier = Modifier.size(18.dp),
        )
    }
}

private fun openRepositoryUrl(context: Context, feedback: YaxcFeedbackState) {
    val intent = Intent(Intent.ACTION_VIEW, APP_REPOSITORY_URL.toUri()).apply {
        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        feedback.show(context.getString(R.string.appSourceCodeUnavailable), FeedbackKind.Warning)
    }
}

@Composable
private fun ComponentVersionRow(label: String, version: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = YaxcTheme.extendedColors.textMuted,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = version,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

private sealed interface ChangelogState {
    data object Loading : ChangelogState
    data class Ready(val blocks: List<ChangelogBlock>) : ChangelogState
    data object Failed : ChangelogState
}

@Composable
private fun InstalledChangelogDialog(appVersion: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales.toLanguageTags()
    val state by produceState<ChangelogState>(ChangelogState.Loading, context, locale) {
        value = try {
            val text = InstalledChangelog.load(context)
            ChangelogState.Ready(withContext(Dispatchers.Default) { parseChangelog(text) })
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            ChangelogState.Failed
        }
    }
    ChangelogDialog(
        title = stringResource(R.string.appWhatsNew, appVersion),
        state = state,
        onDismiss = onDismiss,
    )
}

@Composable
private fun ChangelogDialog(
    title: String,
    state: ChangelogState,
    onDismiss: () -> Unit,
) {
    val bodyColor = MaterialTheme.colorScheme.onSurfaceVariant
    val boldColor = MaterialTheme.colorScheme.onSurface
    val codeColor = MaterialTheme.colorScheme.onSurface
    val codeBackground = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val listState = rememberLazyListState()
        val closeFocus = rememberYaxcDialogExitFocus()
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            YaxcGlassPanel(
                modifier = Modifier.widthIn(max = 560.dp).heightIn(max = maxHeight).testTag("changelog:dialog"),
                contentPadding = PaddingValues(20.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(16.dp))
                when (state) {
                    ChangelogState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                    ChangelogState.Failed -> Text(
                        stringResource(R.string.appChangelogUnavailable),
                        color = MaterialTheme.colorScheme.error,
                    )
                    is ChangelogState.Ready -> LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f, fill = false).testTag("changelog:content")
                            .yaxcDialogScroll(listState, closeFocus),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.blocks) { block ->
                            when (block.kind) {
                                ChangelogBlockKind.Heading -> Text(
                                    text = formatChangelogInline(
                                        text = block.text,
                                        boldColor = MaterialTheme.colorScheme.primary,
                                        codeColor = codeColor,
                                        codeBackground = codeBackground,
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                ChangelogBlockKind.Bullet -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("•", color = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = formatChangelogInline(
                                            text = block.text,
                                            boldColor = boldColor,
                                            codeColor = codeColor,
                                            codeBackground = codeBackground,
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = bodyColor,
                                    )
                                }
                                ChangelogBlockKind.Paragraph -> Text(
                                    text = formatChangelogInline(
                                        text = block.text,
                                        boldColor = boldColor,
                                        codeColor = codeColor,
                                        codeBackground = codeBackground,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = bodyColor,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End).testTag("changelog:close")
                        .yaxcDialogAction(initialFocus = true, focusRequester = closeFocus),
                ) {
                    Text(stringResource(R.string.close))
                }
            }
        }
    }
}

private fun formatChangelogInline(
    text: String,
    boldColor: Color,
    codeColor: Color,
    codeBackground: Color,
): AnnotatedString = buildAnnotatedString {
    parseChangelogInline(text).forEach { segment ->
        when (segment.style) {
            ChangelogInlineStyle.Plain -> append(segment.text)
            ChangelogInlineStyle.Bold -> withStyle(
                SpanStyle(fontWeight = FontWeight.SemiBold, color = boldColor),
            ) { append(segment.text) }
            ChangelogInlineStyle.Code -> withStyle(
                SpanStyle(fontFamily = FontFamily.Monospace, color = codeColor, background = codeBackground),
            ) { append(segment.text) }
        }
    }
}

private data class LicenseDocument(val name: String, val paragraphs: List<String>)

private sealed interface LicensesState {
    data object Loading : LicensesState
    data class Ready(val documents: List<LicenseDocument>) : LicensesState
    data object Failed : LicensesState
}

@Composable
private fun OpenSourceLicensesDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val state by produceState<LicensesState>(LicensesState.Loading, context) {
        value = try {
            LicensesState.Ready(withContext(Dispatchers.IO) {
                listOf("NOTICE.txt", "NaiveProxy.txt", "Chromium.txt", "Cronet.txt", "GPL-3.0.txt", "MPL-2.0.txt", "MIT.txt").map { name ->
                    val text = context.assets.open("licenses/$name").bufferedReader(Charsets.UTF_8).use { it.readText() }
                    LicenseDocument(name, text.split(Regex("\\r?\\n\\s*\\r?\\n")).filter { it.isNotBlank() })
                }
            })
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            LicensesState.Failed
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val listState = rememberLazyListState()
        val closeFocus = rememberYaxcDialogExitFocus()
        val television = isYaxcTv()
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            YaxcGlassPanel(
                modifier = Modifier.widthIn(max = 560.dp).heightIn(max = maxHeight).testTag("licenses:dialog"),
                contentPadding = PaddingValues(20.dp),
            ) {
                Text(stringResource(R.string.appOpenSourceLicenses), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(16.dp))
                when (val licenses = state) {
                    LicensesState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                    LicensesState.Failed -> Text(
                        stringResource(R.string.appLicensesUnavailable), color = MaterialTheme.colorScheme.error,
                    )
                    is LicensesState.Ready -> LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f, fill = false).testTag("licenses:content")
                            .yaxcDialogScroll(listState, closeFocus),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        licenses.documents.forEach { document ->
                            item(key = document.name) {
                                Text(document.name, style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary)
                            }
                            items(count = document.paragraphs.size, key = { "${document.name}:$it" }) { index ->
                                val text = document.paragraphs[index]
                                if (television) {
                                    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    SelectionContainer {
                                        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End).testTag("licenses:close")
                        .yaxcDialogAction(initialFocus = true, focusRequester = closeFocus),
                ) {
                    Text(stringResource(R.string.close))
                }
            }
        }
    }
}

internal enum class ChangelogBlockKind { Heading, Bullet, Paragraph }
internal data class ChangelogBlock(val kind: ChangelogBlockKind, val text: String)
internal enum class ChangelogInlineStyle { Plain, Bold, Code }
internal data class ChangelogInlineSegment(val style: ChangelogInlineStyle, val text: String)

internal fun parseChangelogInline(text: String): List<ChangelogInlineSegment> = buildList {
    val plain = StringBuilder()
    fun flushPlain() {
        if (plain.isNotEmpty()) {
            add(ChangelogInlineSegment(ChangelogInlineStyle.Plain, plain.toString()))
            plain.setLength(0)
        }
    }
    var index = 0
    while (index < text.length) {
        if (text.startsWith("**", startIndex = index)) {
            val close = text.indexOf("**", startIndex = index + 2)
            if (close > index + 2) {
                flushPlain()
                add(ChangelogInlineSegment(ChangelogInlineStyle.Bold, text.substring(index + 2, close)))
                index = close + 2
                continue
            }
        } else if (text[index] == '`') {
            val close = text.indexOf('`', startIndex = index + 1)
            if (close > index + 1) {
                flushPlain()
                add(ChangelogInlineSegment(ChangelogInlineStyle.Code, text.substring(index + 1, close)))
                index = close + 1
                continue
            }
        }
        plain.append(text[index])
        index += 1
    }
    flushPlain()
}

/** Release notes use a leading #/## title, ### sections, bullets and wrapped paragraphs. */
internal fun parseChangelog(markdown: String): List<ChangelogBlock> = buildList {
    val text = StringBuilder()
    var kind = ChangelogBlockKind.Paragraph
    var firstContent = true
    fun flush() {
        if (text.isNotEmpty()) {
            add(ChangelogBlock(kind, text.toString()))
            text.setLength(0)
        }
        kind = ChangelogBlockKind.Paragraph
    }
    markdown.lineSequence().forEach { raw ->
        val line = raw.trim()
        when {
            line.isEmpty() -> flush()
            firstContent && (line.startsWith("# ") || line.startsWith("## ")) -> firstContent = false
            line.startsWith("#") && line.substringBefore(' ').all { it == '#' } && ' ' in line -> {
                firstContent = false
                flush()
                add(ChangelogBlock(ChangelogBlockKind.Heading, line.substringAfter(' ').trim()))
            }
            line.startsWith("- ") || line.startsWith("* ") -> {
                firstContent = false
                flush()
                kind = ChangelogBlockKind.Bullet
                text.append(line.drop(2))
            }
            else -> {
                firstContent = false
                if (text.isNotEmpty()) text.append(' ')
                text.append(line)
            }
        }
    }
    flush()
}
