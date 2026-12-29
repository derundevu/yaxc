package io.github.derundevu.yaxc.fragment

import android.app.Dialog
import android.content.DialogInterface
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.Parcelable
import android.view.Window
import android.view.WindowManager
import androidx.activity.ComponentDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.Settings
import io.github.derundevu.yaxc.activity.YaxcSystemBarAppearance
import io.github.derundevu.yaxc.activity.enableYaxcEdgeToEdge
import io.github.derundevu.yaxc.viewmodel.LinksManagerViewModel
import io.github.derundevu.yaxc.database.Link
import io.github.derundevu.yaxc.helper.HttpHelper
import io.github.derundevu.yaxc.presentation.designsystem.YaxcTheme
import io.github.derundevu.yaxc.presentation.designsystem.YaxcAppTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialog
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialogConfirmButton
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialogDismissButton
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcDialogShape
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcProgressDialog
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTonalTextField
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTvHorizontalMargin
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTvVerticalMargin
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcTvMaterialControl
import io.github.derundevu.yaxc.presentation.designsystem.components.isYaxcTv
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcDialogAction
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcDialogContainerColor
import io.github.derundevu.yaxc.presentation.designsystem.components.yaxcTvFocus
import io.github.derundevu.yaxc.presentation.designsystem.yaxcSoftStroke
import io.github.derundevu.yaxc.presentation.links.SubscriptionRefreshDialog
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.parcelize.Parcelize

class LinkFormFragment : DialogFragment() {
    companion object {
        private const val LINK_ARGUMENT = "source"

        fun newInstance(link: Link) = LinkFormFragment().apply {
            arguments = Bundle().apply { putParcelable(LINK_ARGUMENT, link) }
        }
    }

    private val state by lazy { ViewModelProvider(requireActivity())[LinksManagerViewModel::class.java] }

    @Suppress("DEPRECATION")
    private val link: Link by lazy {
        requireNotNull(requireArguments().getParcelable<Link>(LINK_ARGUMENT))
    }

    private enum class SourceMode {
        Subscription,
        Manual,
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        return ComponentDialog(requireContext()).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setCanceledOnTouchOutside(false)
            window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                enableYaxcEdgeToEdge()
            }
            setContentView(
                ComposeView(context).apply {
                    setViewCompositionStrategy(
                        ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
                    )
                    setContent {
                        YaxcAppTheme {
                            window?.YaxcSystemBarAppearance()
                            val report = state.refreshResult
                            LinkFormDialogContent(
                                link = link,
                                busy = state.busy,
                                formError = state.formError,
                                onDismiss = state::cancel,
                                onConfirm = { updated ->
                                    state.save(link.copy(
                                        name = updated.name,
                                        address = updated.address,
                                        userAgent = updated.userAgent,
                                        xHwid = updated.xHwid,
                                        customHeaders = updated.customHeaders,
                                        refreshIntervalMinutes = updated.refreshIntervalMinutes,
                                        isActive = if (link.id == 0L) true else link.isActive,
                                    ))
                                },
                            )
                            LaunchedEffect(state.busy, report) {
                                isCancelable = !state.busy && report == null
                            }
                            if (report != null) {
                                SubscriptionRefreshDialog(
                                    result = report,
                                    onClose = { lifecycleScope.launch { state.acknowledgeReport() } },
                                    titleRes = if (report.refreshed > 0) R.string.subscriptionSourceSavedWithSkipped
                                        else R.string.subscriptionSkippedTitle,
                                )
                            } else if (state.busy) {
                                YaxcProgressDialog(
                                    title = textResource(R.string.feedbackSavingSource),
                                    onCancel = if (state.canCancel) ({ state.cancel() }) else null,
                                )
                            }
                        }
                    }
                }
            )
        }
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
            )
        }
    }

    override fun onCancel(dialog: DialogInterface) {
        super.onCancel(dialog)
        state.cancel()
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun LinkFormDialogContent(
        link: Link,
        busy: Boolean,
        formError: Int?,
        onDismiss: () -> Unit,
        onConfirm: (UpdatedLinkForm) -> Unit,
    ) {
        val context = requireContext()
        val settings = remember { Settings(context.applicationContext) }
        val television = isYaxcTv()
        // Floating TV keyboards report visibility, but no inset for the area they cover.
        val floatingKeyboardClearance = if (television && WindowInsets.isImeVisible &&
            WindowInsets.ime.getBottom(LocalDensity.current) == 0
        ) {
            LocalConfiguration.current.screenHeightDp.dp / 2
        } else 0.dp
        val fieldNavigation = if (television) {
            val focus = LocalFocusManager.current
            Modifier.onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                // TextField consumes the vertical D-pad keys even when its TV keyboard is closed.
                when (event.key) {
                    Key.DirectionUp -> focus.moveFocus(FocusDirection.Previous)
                    Key.DirectionDown -> focus.moveFocus(FocusDirection.Next)
                    else -> false
                }
            }
        } else Modifier
        val defaultLinkName = textResource(R.string.newSource)
        val subscriptionAddressRequiredText = textResource(R.string.subscriptionAddressRequired)
        val invalidLinkText = textResource(R.string.invalidLink)
        val addressSchemeRequiredText = textResource(R.string.subscriptionAddressSchemeRequired)
        val refreshIntervalLabel = textResource(R.string.sourceRefreshInterval)
        val invalidRefreshIntervalText = androidx.compose.ui.res.stringResource(
            R.string.invalidNumberValue,
            refreshIntervalLabel,
        )
        val shortRefreshIntervalText = androidx.compose.ui.res.stringResource(
            R.string.sourceRefreshIntervalMinimum,
            Settings.MIN_REFRESH_LINKS_INTERVAL_MINUTES,
        )
        val initialMode = remember(link.id, link.address) {
            when {
                link.id == 0L && link.address.isBlank() -> SourceMode.Subscription
                link.address.isBlank() -> SourceMode.Manual
                else -> SourceMode.Subscription
            }
        }

        var sourceMode by rememberSaveable(link.id) { mutableStateOf(initialMode) }
        var name by rememberSaveable(link.id) { mutableStateOf(link.name) }
        var address by rememberSaveable(link.id) { mutableStateOf(link.address) }
        var userAgent by rememberSaveable(link.id) { mutableStateOf(link.userAgent.orEmpty()) }
        var xHwid by rememberSaveable(link.id) { mutableStateOf(link.xHwid.orEmpty()) }
        var customHeaders by rememberSaveable(link.id) {
            mutableStateOf(link.customHeaders.orEmpty())
        }
        var refreshInterval by rememberSaveable(link.id) {
            mutableStateOf(link.refreshIntervalMinutes?.toString().orEmpty())
        }
        var refreshIntervalError by rememberSaveable(link.id) { mutableStateOf<String?>(null) }
        var addressError by rememberSaveable(link.id) { mutableStateOf<String?>(null) }
        var pendingHttpDraft by rememberSaveable(link.id) { mutableStateOf<UpdatedLinkForm?>(null) }
        val addressBringIntoView = remember { BringIntoViewRequester() }
        val intervalBringIntoView = remember { BringIntoViewRequester() }
        LaunchedEffect(addressError, refreshIntervalError) {
            when {
                addressError != null -> addressBringIntoView.bringIntoView()
                refreshIntervalError != null -> intervalBringIntoView.bringIntoView()
            }
        }

        fun shouldAutofillName(): Boolean {
            val trimmed = name.trim()
            return trimmed.isEmpty() || trimmed == defaultLinkName
        }

        LaunchedEffect(sourceMode, address, userAgent, xHwid, customHeaders, busy) {
            if (busy || sourceMode != SourceMode.Subscription || !shouldAutofillName()) return@LaunchedEffect

            val trimmedAddress = address.trim()
            val uri = runCatching { URI(trimmedAddress) }.getOrNull() ?: return@LaunchedEffect
            if (uri.scheme != "https") return@LaunchedEffect

            delay(350)
            val title = withContext(Dispatchers.IO) {
                runCatching {
                    HttpHelper.fetch(
                        link = trimmedAddress,
                        userAgent = HttpHelper.resolveSubscriptionUserAgent(
                            settings,
                            userAgent.ifBlank { null },
                        ),
                        headers = HttpHelper.buildSubscriptionHeaders(
                            settings = settings,
                            customHeaders = customHeaders,
                            overrideXHwid = xHwid.ifBlank { null },
                        ),
                    ).let { response ->
                        HttpHelper.extractSubscriptionTitle(response.headers)
                    }
                }.getOrNull()
            }

            if (!title.isNullOrBlank() && shouldAutofillName()) {
                name = title
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .displayCutoutPadding()
                .imePadding()
                .padding(
                    horizontal = if (television) YaxcTvHorizontalMargin else 16.dp,
                    vertical = if (television) YaxcTvVerticalMargin else 12.dp,
                )
                .padding(bottom = floatingKeyboardClearance),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().testTag("source:dialog"),
                shape = YaxcDialogShape,
                color = yaxcDialogContainerColor(),
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 0.dp,
                shadowElevation = 18.dp,
                border = BorderStroke(
                    width = 0.5.dp,
                    color = yaxcSoftStroke(darkAlpha = 0.12f, lightAlpha = 0.85f),
                ),
            ) {
                LinkFormLayout(fields = {
                    Text(
                        text = if (link.id == 0L) {
                            textResource(R.string.newSource)
                        } else {
                            textResource(R.string.editSource)
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    Text(
                        text = textResource(R.string.sourceDialogLead),
                        style = MaterialTheme.typography.bodyMedium,
                        color = YaxcTheme.extendedColors.textMuted,
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = textResource(R.string.sourceKind),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        YaxcTvMaterialControl {
                            SingleChoiceSegmentedButtonRow(
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                SourceMode.entries.forEachIndexed { index, mode ->
                                    val shape = SegmentedButtonDefaults.itemShape(index, SourceMode.entries.size)
                                    SegmentedButton(
                                        selected = sourceMode == mode,
                                        onClick = {
                                            sourceMode = mode
                                            addressError = null
                                            refreshIntervalError = null
                                        },
                                        enabled = !busy,
                                        shape = shape,
                                        modifier = Modifier.yaxcTvFocus(shape),
                                        label = {
                                            Text(
                                                text = textResource(
                                                    when (mode) {
                                                        SourceMode.Subscription -> R.string.sourceKindSubscription
                                                        SourceMode.Manual -> R.string.sourceKindManual
                                                    },
                                                ),
                                            )
                                        },
                                    )
                                }
                            }
                        }
                        Text(
                            text = when (sourceMode) {
                                SourceMode.Subscription -> textResource(
                                    R.string.sourceModeSubscriptionLead
                                )
                                SourceMode.Manual -> textResource(
                                    R.string.sourceModeManualLead
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = YaxcTheme.extendedColors.textMuted,
                        )
                    }

                    YaxcTonalTextField(
                        value = name,
                        onValueChange = { name = it },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().testTag("source:name").then(fieldNavigation),
                        label = { Text(text = textResource(R.string.linkName)) },
                        singleLine = true,
                    )

                    if (sourceMode == SourceMode.Subscription) {
                        YaxcTonalTextField(
                            value = address,
                            onValueChange = {
                                address = it
                                addressError = null
                            },
                            enabled = !busy,
                            isError = addressError != null,
                            modifier = Modifier.fillMaxWidth().testTag("source:address")
                                .bringIntoViewRequester(addressBringIntoView)
                                .then(fieldNavigation),
                            label = { Text(text = textResource(R.string.linkAddress)) },
                            supportingText = {
                                Text(text = addressError ?: textResource(R.string.sourceAddressRemoteLead))
                            },
                            singleLine = true,
                        )

                        YaxcTonalTextField(
                            value = refreshInterval,
                            onValueChange = {
                                refreshInterval = it
                                refreshIntervalError = null
                            },
                            enabled = !busy,
                            isError = refreshIntervalError != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("source:refresh-interval")
                                .bringIntoViewRequester(intervalBringIntoView)
                                .then(fieldNavigation),
                            label = { Text(text = refreshIntervalLabel) },
                            supportingText = {
                                Text(
                                    text = refreshIntervalError
                                        ?: androidx.compose.ui.res.stringResource(
                                            R.string.sourceRefreshIntervalLead,
                                            settings.refreshLinksIntervalMinutes,
                                            Settings.MIN_REFRESH_LINKS_INTERVAL_MINUTES,
                                        ),
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                        )

                        YaxcTonalTextField(
                            value = userAgent,
                            onValueChange = { userAgent = it },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth().testTag("source:user-agent").then(fieldNavigation),
                            label = { Text(text = textResource(R.string.linkUserAgent)) },
                            supportingText = {
                                Text(text = textResource(R.string.sourceUserAgentLead))
                            },
                            singleLine = true,
                        )

                        YaxcTonalTextField(
                            value = xHwid,
                            onValueChange = { xHwid = it },
                            modifier = Modifier.fillMaxWidth().testTag("source:x-hwid").then(fieldNavigation),
                            enabled = !busy,
                            label = { Text(text = textResource(R.string.linkXHwid)) },
                            supportingText = {
                                Text(text = textResource(R.string.sourceXHwidLead))
                            },
                            singleLine = true,
                        )

                        YaxcTonalTextField(
                            value = customHeaders,
                            onValueChange = { customHeaders = it },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth().testTag("source:custom-headers").then(fieldNavigation),
                            label = { Text(text = textResource(R.string.linkCustomHeaders)) },
                            supportingText = {
                                Text(text = textResource(R.string.sourceHeadersLead))
                            },
                            minLines = 4,
                            maxLines = 8,
                        )
                    }
                    if (formError != null) {
                        Text(
                            text = textResource(formError),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = onDismiss, enabled = !busy, modifier = Modifier.yaxcTvFocus(CircleShape)) {
                            Text(text = textResource(R.string.close))
                        }
                        Button(
                            enabled = !busy,
                            modifier = Modifier.yaxcTvFocus(CircleShape),
                            onClick = {
                                val trimmedAddress = address.trim()
                                val modeAddress = if (sourceMode == SourceMode.Subscription) {
                                    trimmedAddress
                                } else {
                                    ""
                                }
                                if (sourceMode == SourceMode.Subscription && modeAddress.isBlank()) {
                                    addressError = subscriptionAddressRequiredText
                                    return@Button
                                }
                                val uri = runCatching { URI(modeAddress) }.getOrNull()
                                if (modeAddress.isNotBlank() && uri == null) {
                                    addressError = invalidLinkText
                                    return@Button
                                }
                                if (modeAddress.isNotBlank() && (uri == null ||
                                    (!uri.scheme.equals("http", ignoreCase = true) && !uri.scheme.equals("https", ignoreCase = true)) ||
                                    uri.host.isNullOrBlank() || (uri.port != -1 && uri.port !in 1..65535))
                                ) {
                                    addressError = addressSchemeRequiredText
                                    return@Button
                                }
                                val intervalText = refreshInterval.trim()
                                val intervalMinutes = if (sourceMode == SourceMode.Subscription &&
                                    intervalText.isNotEmpty()
                                ) {
                                    val parsed = intervalText.toIntOrNull()
                                    if (parsed == null) {
                                        refreshIntervalError = invalidRefreshIntervalText
                                        return@Button
                                    }
                                    if (parsed < Settings.MIN_REFRESH_LINKS_INTERVAL_MINUTES) {
                                        refreshIntervalError = shortRefreshIntervalText
                                        return@Button
                                    }
                                    parsed
                                } else {
                                    null
                                }
                                val draft = UpdatedLinkForm(
                                    name = name.trim().ifBlank { defaultLinkName },
                                    address = modeAddress,
                                    userAgent = userAgent.trim().ifBlank { null }
                                        .takeIf { sourceMode == SourceMode.Subscription },
                                    xHwid = xHwid.trim().ifBlank { null }
                                        .takeIf { sourceMode == SourceMode.Subscription },
                                    customHeaders = customHeaders.trim().ifBlank { null }
                                        .takeIf { sourceMode == SourceMode.Subscription },
                                    refreshIntervalMinutes = intervalMinutes,
                                )
                                if (uri?.scheme.equals("http", ignoreCase = true) &&
                                    (link.id == 0L || modeAddress != link.address.trim())
                                ) {
                                    pendingHttpDraft = draft
                                } else {
                                    onConfirm(draft)
                                }
                            },
                        ) {
                            Text(
                                text = if (link.id == 0L) {
                                    textResource(R.string.createSource)
                                } else {
                                    textResource(R.string.updateSource)
                                }
                            )
                        }
                    }
                }
            }
        }
        pendingHttpDraft?.let { draft ->
            YaxcDialog(
                onDismissRequest = { pendingHttpDraft = null },
                title = textResource(R.string.subscriptionHttpWarningTitle),
                confirmButton = {
                    YaxcDialogConfirmButton(
                        text = textResource(R.string.subscriptionHttpConfirm),
                        modifier = Modifier.yaxcDialogAction(),
                        onClick = {
                            pendingHttpDraft = null
                            onConfirm(draft)
                        },
                    )
                },
                dismissButton = {
                    YaxcDialogDismissButton(
                        text = textResource(R.string.cancel),
                        onClick = { pendingHttpDraft = null },
                        modifier = Modifier.yaxcDialogAction(initialFocus = true),
                    )
                },
            ) {
                Text(
                    text = textResource(R.string.subscriptionHttpWarningMessage),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }

    @Composable
    private fun LinkFormLayout(
        fields: @Composable ColumnScope.() -> Unit,
        actions: @Composable () -> Unit,
    ) {
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f, fill = false).verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = fields,
            )
            actions()
        }
    }

    @Composable
    private fun textResource(id: Int): String {
        return androidx.compose.ui.res.stringResource(id)
    }

    @Parcelize
    internal data class UpdatedLinkForm(
        val name: String,
        val address: String,
        val userAgent: String?,
        val xHwid: String?,
        val customHeaders: String?,
        val refreshIntervalMinutes: Int?,
    ) : Parcelable
}
