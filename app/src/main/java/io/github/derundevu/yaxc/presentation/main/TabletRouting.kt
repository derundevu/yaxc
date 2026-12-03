package io.github.derundevu.yaxc.presentation.main

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.activity.AppsRoutingEditor
import io.github.derundevu.yaxc.activity.AppsRoutingEditorViewModel
import io.github.derundevu.yaxc.activity.CoreRoutingEditor
import io.github.derundevu.yaxc.activity.LiveRoutingEditor
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.FeedbackKind
import io.github.derundevu.yaxc.presentation.designsystem.components.LocalYaxcFeedback
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTabOption
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTabRow
import io.github.derundevu.yaxc.viewmodel.CoreRoutingEditorViewModel
import io.github.derundevu.yaxc.viewmodel.LiveRoutingViewModel

private enum class RoutingTab(val label: Int, val key: String) {
    Live(R.string.liveRouting, "routing:tablet:live"),
    Apps(R.string.appsRouting, "routing:tablet:apps"),
    Core(R.string.coreRouting, "routing:tablet:core"),
}

@Composable
internal fun TabletRouting(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val host = checkNotNull(LocalActivity.current as? ComponentActivity)
    val viewModels = remember(host) { ViewModelProvider(host) }
    val feedback = LocalYaxcFeedback.current
    val spacing = YaxcTheme.spacing
    var tab by rememberSaveable { mutableStateOf(RoutingTab.Live) }
    val editors = rememberSaveableStateHolder()

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 1120.dp).fillMaxSize()) {
            YaxcTabRow(
                options = RoutingTab.entries.map { route ->
                    YaxcTabOption(route, stringResource(route.label), testTag = route.key)
                },
                selected = tab,
                onSelect = { tab = it },
                modifier = Modifier.padding(horizontal = spacing.md).testTag("routing:tablet:tabs"),
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                Crossfade(
                    targetState = tab,
                    animationSpec = tween(180),
                    label = "tablet_routing_tab",
                ) { currentTab ->
                    editors.SaveableStateProvider(currentTab.key) {
                        when (currentTab) {
                            RoutingTab.Live -> LiveRoutingEditor(
                                draft = viewModels[RoutingTab.Live.key, LiveRoutingViewModel::class.java],
                                onBack = onBack,
                                onOpenConnection = onBack,
                                embedded = true,
                            )
                            RoutingTab.Apps -> AppsRoutingEditor(
                                draft = viewModels[RoutingTab.Apps.key, AppsRoutingEditorViewModel::class.java],
                                onBack = onBack,
                                onSaved = { feedback.show(host.getString(R.string.routingSaved), FeedbackKind.Success) },
                                embedded = true,
                            )
                            RoutingTab.Core -> CoreRoutingEditor(
                                host = host,
                                draft = viewModels[RoutingTab.Core.key, CoreRoutingEditorViewModel::class.java],
                                onBack = onBack,
                                embedded = true,
                            )
                        }
                    }
                }
            }
        }
    }
}
