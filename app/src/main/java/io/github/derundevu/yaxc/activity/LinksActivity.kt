package io.github.derundevu.yaxc.activity

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.derundevu.yaxc.database.Link
import io.github.derundevu.yaxc.presentation.designsystem.YaxcAppTheme
import io.github.derundevu.yaxc.presentation.designsystem.components.LocalYaxcFeedback
import io.github.derundevu.yaxc.presentation.links.LinksScreen
import io.github.derundevu.yaxc.viewmodel.LinkViewModel

class LinksActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.enableYaxcEdgeToEdge()

        setContent {
            YaxcAppTheme {
                window.YaxcSystemBarAppearance()
                LinksEditor(host = this, onBack = ::finish)
            }
        }
    }
}

@Composable
internal fun LinksEditor(
    host: ComponentActivity,
    onBack: () -> Unit,
    embedded: Boolean = false,
) {
    val linkViewModel = remember(host) { ViewModelProvider(host)[LinkViewModel::class.java] }
    val links by linkViewModel.links.collectAsStateWithLifecycle(initialValue = emptyList())
    val feedback = LocalYaxcFeedback.current
    var managerLaunched by rememberSaveable { mutableStateOf(false) }
    val linksManager = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        managerLaunched = false
        LinksManagerActivity.readFeedback(result.data)?.let { feedback.show(it.message, it.kind) }
    }
    val launchManager: (Intent) -> Unit = { intent ->
        if (!managerLaunched) {
            managerLaunched = true
            linksManager.launch(intent)
        }
    }

    LinksScreen(
        links = links,
        onBack = onBack,
        onRefresh = { launchManager(LinksManagerActivity.refreshLinks(host.applicationContext)) },
        onNewLink = { launchManager(LinksManagerActivity.openLink(host.applicationContext, Link())) },
        onEditLink = { link -> launchManager(LinksManagerActivity.openLink(host.applicationContext, link)) },
        onDeleteLink = { link -> launchManager(LinksManagerActivity.deleteLink(host.applicationContext, link)) },
        embedded = embedded,
    )
}
