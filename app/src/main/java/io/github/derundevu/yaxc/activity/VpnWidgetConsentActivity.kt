package io.github.derundevu.yaxc.activity

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.lifecycle.lifecycleScope
import io.github.derundevu.yaxc.Yaxc
import kotlinx.coroutines.launch

/** Opened only when the launcher widget needs Android's VPN confirmation. */
internal class VpnWidgetConsentActivity : ComponentActivity() {
    private val widgets get() = (application as Yaxc).vpnWidgets

    private val request = registerForActivityResult(StartActivityForResult()) { result ->
        finishRequest(start = result.resultCode == RESULT_OK)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return
        val consent = widgets.consentRequest()
        if (consent == null) {
            finishRequest(start = true)
        } else {
            request.launch(consent)
        }
    }

    private fun finishRequest(start: Boolean) {
        lifecycleScope.launch {
            if (start) widgets.start()
            widgets.refresh()
            finish()
        }
    }
}
