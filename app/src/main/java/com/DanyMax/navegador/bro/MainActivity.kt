package com.DanyMax.navegador.bro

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
import com.DanyMax.navegador.bro.browser.BrowserController
import com.DanyMax.navegador.bro.data.BookmarksRepository
import com.DanyMax.navegador.bro.data.WeatherService
import com.DanyMax.navegador.bro.downloads.DownloadRepository
import com.DanyMax.navegador.bro.theme.NavegadorBroTheme
import com.DanyMax.navegador.bro.ui.NavegadorBroApp

class MainActivity : ComponentActivity() {
    private val controller = BrowserController()
    private lateinit var bookmarksRepo: BookmarksRepository
    private lateinit var weatherService: WeatherService
    private lateinit var downloadsRepo: DownloadRepository
    private var isInPipMode by mutableStateOf(false)
    private var hasFullscreenVideo by mutableStateOf(false)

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
        handleIncomingIntent(intent)
    }

    override fun onDestroy() {
        controller.closeAllTabs()
        super.onDestroy()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val url = intent.dataString
            if (!url.isNullOrBlank()) controller.openUrl(url, forceNewTab = true)
        }
    }

    private fun launchVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                com.DanyMax.navegador.bro.i18n.BroI18n.tr(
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
                com.DanyMax.navegador.bro.i18n.BroI18n.tr(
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
                    com.DanyMax.navegador.bro.i18n.BroI18n.tr(
                        "Escáner QR no disponible en este momento",
                        "QR scanner unavailable right now",
                        "Scanner QR indisponible pour le moment",
                    ),
                    Toast.LENGTH_SHORT,
                ).show()
            }
    }
}
