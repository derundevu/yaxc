package io.github.derundevu.yaxc.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import io.github.derundevu.yaxc.R
import io.github.derundevu.yaxc.presentation.configs.ConfigSection
import io.github.derundevu.yaxc.presentation.configs.ConfigsScreen
import io.github.derundevu.yaxc.presentation.designsystem.YaxcAppTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.FeedbackKind
import io.github.derundevu.yaxc.presentation.designsystem.components.YaxcFeedbackState
import io.github.derundevu.yaxc.viewmodel.ConfigsEditorViewModel
import kotlinx.coroutines.launch

class ConfigsActivity : AppCompatActivity() {
    private val feedback = YaxcFeedbackState()
    private val draft: ConfigsEditorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && intent.getBooleanExtra(OPEN_DNS, false)) {
            draft.selectedSection = ConfigSection.Dns
        }
        window.enableYaxcEdgeToEdge()
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        setContent {
            YaxcAppTheme(feedback = feedback) {
                window.YaxcSystemBarAppearance()
                ConfigsScreen(
                    selectedSection = draft.selectedSection,
                    currentMode = draft.modes.getValue(draft.selectedSection),
                    isLoading = draft.isLoading,
                    isSaving = draft.isSaving,
                    editorState = draft.documents.getValue(draft.selectedSection),
                    onBack = ::finish,
                    onSave = ::saveConfigs,
                    onSectionSelected = { draft.selectedSection = it },
                    onModeSelected = draft::selectMode,
                    loadDnsPreview = draft::previewDns,
                )
            }
        }
    }

    private fun saveConfigs() {
        if (draft.isLoading || draft.isSaving) return
        lifecycleScope.launch {
            if (draft.save()) finish()
            else feedback.show(getString(R.string.invalidConfig), FeedbackKind.Error)
        }
    }

    companion object {
        private const val OPEN_DNS = "openDns"

        internal fun openDns(context: Context): Intent =
            Intent(context, ConfigsActivity::class.java).putExtra(OPEN_DNS, true)
    }
}
