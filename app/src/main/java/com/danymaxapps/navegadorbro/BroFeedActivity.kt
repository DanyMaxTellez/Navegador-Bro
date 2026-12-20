package com.danymaxapps.navegadorbro

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import com.danymaxapps.navegadorbro.ai.BroAiMemory
import com.danymaxapps.navegadorbro.data.BookmarksRepository
import com.danymaxapps.navegadorbro.feed.BroFeedRepository
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.NavegadorBroTheme
import com.danymaxapps.navegadorbro.ui.BroFeedScreen
import kotlinx.coroutines.launch

/**
 * Standalone Compose Activity for "Bro Feed" (Familia Bro / Launcher Bro right-side feed).
 * Runs in its own taskAffinity so Launcher Bro always opens Bro Feed reliably without ever
 * interfering with MainActivity's browser Home / tabs state.
 */
class BroFeedActivity : ComponentActivity() {
    private lateinit var feedRepo: BroFeedRepository
    private lateinit var aiMemory: BroAiMemory
    private lateinit var bookmarksRepo: BookmarksRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        feedRepo = BroFeedRepository(this)
        aiMemory = BroAiMemory(this)
        bookmarksRepo = BookmarksRepository(this)

        setContent {
            NavegadorBroTheme {
                val scope = rememberCoroutineScope()
                val feedState by feedRepo.state.collectAsState()

                LaunchedEffect(Unit) {
                    feedRepo.refreshIfNeeded(force = false)
                }

                BroFeedScreen(
                    state = feedState,
                    isRightSide = true,
                    onOpenArticle = { article ->
                        val intent = Intent(this, MainActivity::class.java).apply {
                            action = Intent.ACTION_VIEW
                            data = Uri.parse(article.url)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        startActivity(intent)
                    },
                    onToggleFollow = { topic ->
                        val followed = feedRepo.toggleFollowTopic(topic, aiMemory)
                        Toast.makeText(
                            this,
                            if (followed) {
                                BroI18n.tr(
                                    "Siguiendo «$topic» · Guardado en Bro AI",
                                    "Following «$topic» · Saved to Bro AI",
                                    "Suivi «$topic» · Enregistré dans Bro AI",
                                )
                            } else {
                                BroI18n.tr(
                                    "Dejaste de seguir «$topic»",
                                    "Unfollowed «$topic»",
                                    "Ne suit plus «$topic»",
                                )
                            },
                            Toast.LENGTH_SHORT,
                        ).show()
                        if (followed) {
                            scope.launch { feedRepo.refreshIfNeeded(force = true) }
                        }
                    },
                    onHideArticle = { article ->
                        feedRepo.hideArticle(article.id)
                        Toast.makeText(
                            this,
                            BroI18n.tr("Noticia ocultada", "Article hidden", "Article masqué"),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    onMuteTopic = { topic ->
                        feedRepo.muteTopic(topic, aiMemory)
                        Toast.makeText(
                            this,
                            BroI18n.tr(
                                "Ocultado «$topic» · Guardado en Bro AI",
                                "Muted «$topic» · Saved to Bro AI",
                                "Masqué «$topic» · Enregistré dans Bro AI",
                            ),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    onUnmuteTopic = { topic ->
                        feedRepo.unmuteTopic(topic, aiMemory)
                        Toast.makeText(
                            this,
                            BroI18n.tr("Restaurado «$topic»", "Restored «$topic»", "Restauré «$topic»"),
                            Toast.LENGTH_SHORT,
                        ).show()
                        scope.launch { feedRepo.refreshIfNeeded(force = true) }
                    },
                    onBookmarkArticle = { article ->
                        bookmarksRepo.add(article.title.take(60), article.url, "Noticias")
                        Toast.makeText(
                            this,
                            BroI18n.tr("Guardado en marcadores", "Saved to bookmarks"),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    onShareArticle = { article ->
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, article.title)
                            putExtra(Intent.EXTRA_TEXT, article.url)
                        }
                        startActivity(Intent.createChooser(intent, BroI18n.tr("Compartir noticia", "Share article", "Partager")))
                    },
                    onAskBroAi = { briefText ->
                        val headlines = feedState.articles.take(10).joinToString("\n") { a ->
                            "- ${a.title} (${a.source}) ${a.url}"
                        }
                        val content = buildString {
                            if (briefText.isNotBlank()) {
                                append("Resumen del día:\n").append(briefText).append("\n\n")
                            }
                            if (headlines.isNotBlank()) {
                                append("Titulares recientes:\n").append(headlines)
                            }
                        }
                        val intent = Intent(this, MainActivity::class.java).apply {
                            action = MainActivity.ACTION_ASK_AI_FEED
                            putExtra(MainActivity.EXTRA_AI_TITLE, BroI18n.tr("Resumen del día · Bro Feed", "Daily Brief · Bro Feed", "Résumé du jour · Bro Feed"))
                            putExtra(MainActivity.EXTRA_AI_CONTENT, content)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        startActivity(intent)
                    },
                    onRegenerateBrief = { scope.launch { feedRepo.generateDailyBrief(force = true) } },
                    onRefresh = { scope.launch { feedRepo.refreshIfNeeded(force = true) } },
                    onOpenToolsMenu = {
                        val intent = Intent(this, MainActivity::class.java).apply {
                            action = Intent.ACTION_MAIN
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        startActivity(intent)
                    },
                    onClose = { finish() },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        feedRepo.refreshAiKeyStatus()
    }
}
