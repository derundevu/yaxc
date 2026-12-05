package io.github.derundevu.yaxc.activity

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import io.github.derundevu.yaxc.presentation.designsystem.YaxcAppTheme
import io.github.derundevu.yaxc.presentation.settings.SettingsEditor

class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.enableYaxcEdgeToEdge()

        setContent {
            YaxcAppTheme {
                window.YaxcSystemBarAppearance()
                SettingsEditor(
                    onBack = ::finish,
                    onApplied = { appearanceChanged -> if (!appearanceChanged) finish() },
                )
            }
        }
    }
}
