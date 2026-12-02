package io.github.derundevu.yaxc.activity

import android.app.Application
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import io.github.derundevu.yaxc.Settings
import io.github.derundevu.yaxc.Settings.AppsRoutingMode
import io.github.derundevu.yaxc.dto.AppList
import io.github.derundevu.yaxc.presentation.designsystem.YaxcAppTheme
import io.github.derundevu.yaxc.presentation.routing.AppsRoutingScreen
import io.github.derundevu.yaxc.service.TProxyService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppsRoutingActivity : AppCompatActivity() {

    private val draft: AppsRoutingEditorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.navigationBarColor = Color.TRANSPARENT
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        setContent {
            YaxcAppTheme {
                AppsRoutingEditor(draft = draft, onBack = ::finish, onSaved = ::finish)
            }
        }
    }
}

@Composable
internal fun AppsRoutingEditor(
    draft: AppsRoutingEditorViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    embedded: Boolean = false,
) {
    val reportSaved by rememberUpdatedState(onSaved)
    LaunchedEffect(draft) {
        draft.saveCompleted.filter { it }.collect {
            draft.consumeSaveCompletion()
            reportSaved()
        }
    }
    AppsRoutingScreen(
        apps = draft.apps,
        isLoading = draft.isLoading,
        selectedPackages = draft.selectedPackages,
        appsRoutingMode = draft.mode,
        onBack = onBack,
        onModeChange = draft::selectMode,
        onTogglePackage = draft::togglePackage,
        onSetPackagesSelected = draft::setPackagesSelected,
        onSave = draft::save,
        embedded = embedded,
        isSaving = draft.isSaving,
    )
}

internal class AppsRoutingEditorViewModel(
    application: Application,
    savedState: SavedStateHandle,
) : AndroidViewModel(application) {
    private val settings = Settings(application)
    private val restored = savedState.get<Bundle>("draft")
    var apps by mutableStateOf<List<AppList>>(emptyList())
        private set
    var selectedPackages by mutableStateOf(
        restored?.getStringArrayList("selectedPackages")?.toSet() ?: settings.appsRouting
            .lineSequence()
            .map(String::trim)
            .filter { it.isNotEmpty() && it != application.packageName }
            .toSet(),
    )
        private set
    var mode by mutableStateOf(
        restored?.getString("routingMode")?.let(AppsRoutingMode::fromValue) ?: settings.appsRoutingMode,
    )
        private set
    var isLoading by mutableStateOf(true)
        private set
    var isSaving by mutableStateOf(false)
        private set
    private val saved = MutableStateFlow(false)
    val saveCompleted = saved.asStateFlow()

    init {
        savedState.setSavedStateProvider("draft") {
            Bundle().apply {
                putStringArrayList("selectedPackages", ArrayList(selectedPackages))
                putString("routingMode", mode.value)
            }
        }
        viewModelScope.launch {
            apps = withContext(Dispatchers.IO) {
                val packageManager = application.packageManager
                packageManager.getInstalledApplications(0).mapNotNull { info ->
                    if (info.packageName == application.packageName) return@mapNotNull null

                    AppList(
                        appIcon = info.loadIcon(packageManager),
                        appName = info.loadLabel(packageManager).toString(),
                        packageName = info.packageName,
                        isSystem = info.flags and
                            (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0,
                    )
                }
            }
            isLoading = false
        }
    }

    fun selectMode(mode: AppsRoutingMode) {
        this.mode = mode
    }

    fun togglePackage(packageName: String) {
        val selected = packageName !in selectedPackages
        selectedPackages = if (selected) selectedPackages + packageName else selectedPackages - packageName
    }

    fun setPackagesSelected(packages: Set<String>, selected: Boolean) {
        selectedPackages = if (selected) selectedPackages + packages else selectedPackages - packages
    }

    fun save() {
        if (isSaving || saved.value) return
        isSaving = true
        val mode = this.mode
        val selectedPackages = this.selectedPackages
        viewModelScope.launch {
            try {
                val restart = withContext(Dispatchers.IO) {
                    val packages = selectedPackages.asSequence()
                        .map(String::trim)
                        .filter(String::isNotEmpty)
                        .sorted()
                        .joinToString("\n")
                    val changed = settings.appsRoutingMode != mode || settings.appsRouting != packages
                    settings.appsRoutingMode = mode
                    settings.appsRouting = packages
                    changed && TProxyService.isActive()
                }
                if (restart) TProxyService.restart(getApplication<Application>())
                saved.value = true
            } finally {
                isSaving = false
            }
        }
    }

    fun consumeSaveCompletion() {
        saved.value = false
    }
}
