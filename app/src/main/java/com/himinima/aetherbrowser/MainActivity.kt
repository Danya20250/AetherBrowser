package com.himinima.aetherbrowser

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.himinima.aetherbrowser.data.HistoryStore
import com.himinima.aetherbrowser.data.Settings
import com.himinima.aetherbrowser.download.DownloadWatchService
import com.himinima.aetherbrowser.ui.AetherTheme
import com.himinima.aetherbrowser.ui.FileChooserHolder

class MainActivity : androidx.activity.ComponentActivity() {

    companion object {
        const val EXTRA_FOCUS_SEARCH = "aether_focus_search"
        const val EXTRA_SEARCH_QUERY = "aether_search_query"
        const val EXTRA_VOICE_SEARCH = "aether_voice_search"
    }

    private var incomingUrl by mutableStateOf<String?>(null)
    private var focusSearchRequest by mutableStateOf(false)
    private var voiceSearchRequest by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        com.himinima.aetherbrowser.ui.AetherAppContextHolder.context = applicationContext
        Loc.init(this)
        HistoryStore.autoPurge()
        handleIntent(intent)
        setContent {
            val configuration = androidx.compose.ui.platform.LocalConfiguration.current
            var follow by remember { mutableStateOf(Settings.followSystemTheme) }
            var manual by remember { mutableStateOf(Settings.darkModePref) }
            val dark = remember(configuration.uiMode, follow, manual) {
                if (follow) {
                    (configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                        android.content.res.Configuration.UI_MODE_NIGHT_YES
                } else manual
            }
            LaunchedEffect(dark) {
                Settings.darkModePref = dark
            }
            AetherTheme(dark = dark) {
                var onboardingDone by remember { mutableStateOf(Settings.onboardingDone) }
                var interestsAsked by remember { mutableStateOf(Settings.interestsAsked) }
                if (!onboardingDone) {
                    OnboardingScreen(onFinish = { name, interests ->
                        Settings.nickname = name
                        Settings.interests = Interests.encode(interests)
                        Settings.interestsAsked = true
                        Settings.onboardingDone = true
                        interestsAsked = true
                        onboardingDone = true
                    })
                } else if (!interestsAsked) {
                    InterestSetupScreen(
                        initial = Interests.parse(Settings.interests),
                        onDone = { selected ->
                            Settings.interests = Interests.encode(selected)
                            Settings.interestsAsked = true
                            interestsAsked = true
                        },
                        onSkip = {
                            Settings.interestsAsked = true
                            interestsAsked = true
                        }
                    )
                } else {
                    BrowserRoot(
                        incomingUrl = incomingUrl,
                        onConsumeIncoming = { incomingUrl = null },
                        focusSearch = focusSearchRequest,
                        onFocusConsumed = { focusSearchRequest = false },
                        voiceSearch = voiceSearchRequest,
                        onVoiceConsumed = { voiceSearchRequest = false }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val data = intent.data
        if (data != null && (data.scheme == "http" || data.scheme == "https")) {
            incomingUrl = data.toString()
        }
        val query = intent.getStringExtra(EXTRA_SEARCH_QUERY)
        if (!query.isNullOrBlank()) {
            incomingUrl = "search:$query"
        }
        if (intent.getBooleanExtra(EXTRA_VOICE_SEARCH, false)) {
            voiceSearchRequest = true
        }
        if (intent.getBooleanExtra(EXTRA_FOCUS_SEARCH, false)) {
            focusSearchRequest = true
        }
        if (intent.action == Intent.ACTION_WEB_SEARCH) {
            incomingUrl = "search:" + (intent.getStringExtra(android.app.SearchManager.QUERY) ?: "")
        }
    }
}
