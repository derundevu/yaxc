package io.github.derundevu.yaxc.activity

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.os.Build
import android.os.Bundle
import android.os.PersistableBundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.presentation.designsystem.YaxcAppTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.FeedbackKind
import io.github.derundevu.yaxc.presentation.designsystem.components.LocalYaxcFeedback
import io.github.derundevu.yaxc.presentation.logs.LogEntry
import io.github.derundevu.yaxc.presentation.logs.LogsScreen
import io.github.derundevu.yaxc.viewmodel.LogsViewModel
import io.github.derundevu.yaxc.viewmodel.logsClipboardText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LogsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.enableYaxcEdgeToEdge()

        setContent {
            YaxcAppTheme {
                window.YaxcSystemBarAppearance()
                LogsEditor(host = this, onBack = ::finish)
            }
        }
    }
}

@Composable
internal fun LogsEditor(
    host: ComponentActivity,
    onBack: () -> Unit,
    embedded: Boolean = false,
) {
    val model = remember(host) { ViewModelProvider(host)[LogsViewModel::class.java] }
    val state by model.uiState.collectAsStateWithLifecycle()
    val feedback = LocalYaxcFeedback.current
    val scope = rememberCoroutineScope()
    var copyJob by remember { mutableStateOf<Job?>(null) }
    val exportDocument = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) {
        model.completeExport(it)
    }

    LaunchedEffect(model) {
        model.exportResults.collect { success ->
            feedback.show(
                host.getString(if (success) R.string.logsExported else R.string.logsExportFailed),
                if (success) FeedbackKind.Success else FeedbackKind.Error,
            )
        }
    }

    val copyEntries: (List<LogEntry>) -> Unit = { entries ->
        if (entries.isNotEmpty() && copyJob?.isActive != true) {
            copyJob = scope.launch {
                try {
                    val text = withContext(Dispatchers.Default) { logsClipboardText(entries) }
                    if (text == null) {
                        feedback.show(host.getString(R.string.logsClipboardTooLarge), FeedbackKind.Warning)
                        return@launch
                    }
                    val clip = ClipData.newPlainText(host.getString(R.string.logs), text)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        clip.description.extras = PersistableBundle().apply {
                            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                        }
                    }
                    host.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
                    feedback.show(host.getString(R.string.logsCopied), FeedbackKind.Success)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    feedback.show(host.getString(R.string.logsCopyFailed), FeedbackKind.Error)
                }
            }
        }
    }

    LogsScreen(
        state = state,
        onBack = onBack,
        onQueryChange = model::setQuery,
        onToggleLevel = model::toggleLevel,
        onSelectAllLevels = model::selectAllLevels,
        onToggleSource = model::toggleSource,
        onSelectAllSources = model::selectAllSources,
        onTogglePause = model::togglePause,
        onClear = model::clear,
        onCopyEntry = { copyEntries(listOf(it)) },
        onCopyVisible = { copyEntries(model.uiState.value.entries) },
        onExportVisible = {
            if (model.prepareExport()) {
                try {
                    exportDocument.launch("yaxc-logs-${System.currentTimeMillis()}.txt")
                } catch (_: Exception) {
                    model.completeExport(null)
                    feedback.show(host.getString(R.string.logsExportFailed), FeedbackKind.Error)
                }
            }
        },
        embedded = embedded,
    )
}
