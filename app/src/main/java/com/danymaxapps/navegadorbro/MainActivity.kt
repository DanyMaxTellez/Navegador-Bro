package com.danymaxapps.navegadorbro

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.speech.RecognizerIntent
import android.util.Rational
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.danymaxapps.navegadorbro.browser.BrowserController
import com.danymaxapps.navegadorbro.data.BookmarksRepository
import com.danymaxapps.navegadorbro.data.WeatherService
import com.danymaxapps.navegadorbro.downloads.DownloadRepository
import com.danymaxapps.navegadorbro.theme.NavegadorBroTheme
import com.danymaxapps.navegadorbro.ui.NavegadorBroApp

class MainActivity : ComponentActivity() {
    private val controller = BrowserController()
    private lateinit var bookmarksRepo: BookmarksRepository
    private lateinit var weatherService: WeatherService
    private lateinit var downloadsRepo: DownloadRepository
    private var isInPipMode by mutableStateOf(false)
    private var hasFullscreenVideo by mutableStateOf(false)
    private var openFeedRequestCount by mutableStateOf(0)
    private var closeFeedRequestCount by mutableStateOf(0)
    private var pendingAiFeedContext by mutableStateOf<com.danymaxapps.navegadorbro.ai.BroAiPageContext?>(null)
    private var pendingAiFeedRequestCount by mutableStateOf(0)

    private val voiceLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) controller.openUrl(spoken)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        bookmarksRepo = BookmarksRepository(this)
        weatherService = WeatherService(this)
        downloadsRepo = DownloadRepository.getInstance(this)
        handleIncomingIntent(intent)

        setContent {
            NavegadorBroTheme {
                NavegadorBroApp(
                    controller = controller,
                    bookmarksRepo = bookmarksRepo,
                    weatherService = weatherService,
                    downloadsRepo = downloadsRepo,
                    isInPipMode = isInPipMode,
                    openFeedRequestCount = openFeedRequestCount,
                    closeFeedRequestCount = closeFeedRequestCount,
                    pendingAiFeedContext = pendingAiFeedContext,
                    pendingAiFeedRequestCount = pendingAiFeedRequestCount,
                    onFullscreenVideoChanged = { fs ->
                        hasFullscreenVideo = fs
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                            runCatching {
                                setPictureInPictureParams(
                                    PictureInPictureParams.Builder()
                                        .setAspectRatio(Rational(16, 9))
                                        .setAutoEnterEnabled(fs)
                                        .build(),
                                )
                            }
                        }
                    },
                    onVoiceSearch = ::launchVoiceSearch,
                    onOpenLens = ::launchGoogleLens,
                )
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (hasFullscreenVideo) {
            runCatching {
                enterPictureInPictureMode(
                    PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build(),
                )
            }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onDestroy() {
        controller.closeAllTabs()
        super.onDestroy()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val fromHistory = (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
        val action = intent.action
        val data = intent.data

        if (!fromHistory && action == ACTION_ASK_AI_FEED) {
            val title = intent.getStringExtra(EXTRA_AI_TITLE).orEmpty().ifBlank { "Bro Feed" }
            val content = intent.getStringExtra(EXTRA_AI_CONTENT).orEmpty()
            intent.removeExtra(EXTRA_AI_CONTENT)
            pendingAiFeedContext = com.danymaxapps.navegadorbro.ai.BroAiPageContext(
                title = title,
                url = "bro://feed",
                content = content,
            )
            closeFeedRequestCount++
            pendingAiFeedRequestCount++
            return
        }

        val isOpenFeed = !fromHistory && (
            action == ACTION_OPEN_FEED ||
                (action == Intent.ACTION_VIEW && data?.scheme == "bro" && data.host == "feed") ||
                intent.getBooleanExtra(EXTRA_OPEN_FEED, false)
            )
        if (isOpenFeed) {
            intent.removeExtra(EXTRA_OPEN_FEED)
            controller.goHome()
            openFeedRequestCount++
            return
        }

        if (action == Intent.ACTION_MAIN) {
            // Opening the normal Navegador Bro icon must never get stuck on the Bro Feed overlay.
            closeFeedRequestCount++
            return
        }

        if (action == Intent.ACTION_VIEW) {
            val url = intent.dataString
            if (!url.isNullOrBlank()) {
                closeFeedRequestCount++
                controller.openUrl(url, forceNewTab = true)
            }
        }
    }

    companion object {
        const val ACTION_OPEN_FEED = "com.danymaxapps.navegadorbro.ACTION_OPEN_FEED"
        const val EXTRA_OPEN_FEED = "open_feed"
        const val ACTION_ASK_AI_FEED = "com.danymaxapps.navegadorbro.ACTION_ASK_AI_FEED"
        const val EXTRA_AI_TITLE = "ai_title"
        const val EXTRA_AI_CONTENT = "ai_content"
    }

    private fun launchVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                com.danymaxapps.navegadorbro.i18n.BroI18n.tr(
                    "Habla para buscar en Google",
                    "Speak to search Google",
                    "Parlez pour rechercher sur Google",
                ),
            )
        }
        try {
            voiceLauncher.launch(intent)
        } catch (_: Exception) {
            Toast.makeText(
                this,
                com.danymaxapps.navegadorbro.i18n.BroI18n.tr(
                    "Búsqueda por voz no disponible",
                    "Voice search unavailable",
                    "Recherche vocale indisponible",
                ),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    private fun launchGoogleLens() {
        val options = com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions.Builder()
            .enableAutoZoom()
            .build()
        val scanner = com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(this, options)
        scanner.startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue?.trim().orEmpty()
                if (raw.isNotEmpty()) {
                    controller.openUrl(raw, forceNewTab = true)
                }
            }
            .addOnFailureListener {
                Toast.makeText(
                    this,
                    com.danymaxapps.navegadorbro.i18n.BroI18n.tr(
                        "Escáner QR no disponible en este momento",
                        "QR scanner unavailable right now",
                        "Scanner QR indisponible pour le moment",
                    ),
                    Toast.LENGTH_SHORT,
                ).show()
            }
    }
}
