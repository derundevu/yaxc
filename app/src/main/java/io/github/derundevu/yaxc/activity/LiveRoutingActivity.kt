package io.github.derundevu.yaxc.activity

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import io.github.derundevu.yaxc.helper.ConnectionFailureState
import io.github.derundevu.yaxc.presentation.designsystem.YaxcAppTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.LocalYaxcFeedback
import io.github.derundevu.yaxc.presentation.routing.LiveRoutingScreen
import io.github.derundevu.yaxc.viewmodel.LiveRoutingViewModel

class LiveRoutingActivity : AppCompatActivity() {
    private val draft: LiveRoutingViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            YaxcAppTheme {
                LiveRoutingEditor(
                    draft = draft,
                    onBack = ::finish,
                    onOpenConnection = {
                        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
                    },
                )
            }
        }
    }
}

@Composable
internal fun LiveRoutingEditor(
    draft: LiveRoutingViewModel,
    onBack: () -> Unit,
    onOpenConnection: () -> Unit,
    embedded: Boolean = false,
) {
    val feedback = LocalYaxcFeedback.current
    val failure by ConnectionFailureState.failure.collectAsStateWithLifecycle()
    val notice = draft.notice
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { draft.refreshEnvironment() }
    LifecycleStartEffect(draft) {
        draft.setRuntimePolling(true)
        onStopOrDispose { draft.setRuntimePolling(false) }
    }
    val message = notice?.let { stringResource(it.message) }
    LaunchedEffect(notice, message) {
        if (notice != null && message != null) {
            feedback.show(message, notice.kind)
            draft.consumeNotice(notice)
        }
    }
    LiveRoutingScreen(
        draft = draft,
        connectionFailed = failure != null,
        onBack = onBack,
        onOpenConnection = onOpenConnection,
        embedded = embedded,
    )
}
