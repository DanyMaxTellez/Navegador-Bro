package com.danymaxapps.navegadorbro.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwipeUp
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors
import kotlinx.coroutines.launch

private data class TutorialTip(
    val icon: ImageVector,
    val title: String,
    val desc: String,
    val accent: Color,
)

private data class TutorialSection(
    val badge: String,
    val title: String,
    val subtitle: String,
    val accent: Color,
    val heroIcon: ImageVector,
    val tips: List<TutorialTip>,
)

@Composable
fun GestureTutorialScreen(
    onFinish: () -> Unit,
) {
    val sections = listOf(
        TutorialSection(
            badge = BroI18n.tr("GESTOS RÁPIDOS", "QUICK GESTURES", "GESTES RAPIDES"),
            title = BroI18n.tr("Navega con una sola mano", "Browse with one hand", "Naviguez d'une seule main"),
            subtitle = BroI18n.tr(
                "Navegador Bro funciona como un escritorio rápido con gestos naturales.",
                "Bro Browser works like a fast desktop with natural gestures.",
                "Navigateur Bro fonctionne comme un bureau rapide avec des gestes naturels.",
            ),
            accent = Color(0xFF38BDF8),
            heroIcon = Icons.Rounded.SwipeUp,
            tips = listOf(
                TutorialTip(
                    icon = Icons.Rounded.Bookmark,
                    title = BroI18n.tr("Deslizar arriba en el escritorio → Marcadores", "Swipe up on Home → Bookmarks drawer", "Glissez sur l'accueil → Favoris"),
                    desc = BroI18n.tr(
                        "Igual que el cajón de apps de un launcher: desliza hacia arriba sobre el fondo del inicio para abrir todos tus marcadores (y desliza abajo para cerrarlo).",
                        "Just like a launcher app drawer: swipe up on the home background to open all your bookmarks (and pull down to close).",
                        "Comme un tiroir d'applications : glissez vers le haut sur l'accueil pour ouvrir vos favoris.",
                    ),
                    accent = Color(0xFFF59E0B),
                ),
                TutorialTip(
                    icon = Icons.Rounded.SwipeUp,
                    title = BroI18n.tr("Deslizar arriba en el dock o barra → Pestañas", "Swipe up on dock or toolbar → Recent tabs", "Glissez sur le dock ou la barre → Onglets"),
                    desc = BroI18n.tr(
                        "Desliza hacia arriba desde el dock inferior (o desde la barra inferior dentro de una web) para abrir tus pestañas abiertas, igual que Recientes en Android.",
                        "Flick up from the bottom dock (or from the bottom toolbar inside a web page) to open your recent tabs.",
                        "Glissez vers le haut depuis le dock ou la barre inférieure pour afficher vos onglets ouverts.",
                    ),
                    accent = Color(0xFF38BDF8),
                ),
                TutorialTip(
                    icon = Icons.Rounded.Refresh,
                    title = BroI18n.tr("Deslizar derecha en inicio → Bro Feed", "Swipe right on Home → Bro Feed", "Droite sur l'accueil → Bro Feed"),
                    desc = BroI18n.tr(
                        "En el inicio, desliza hacia la derecha para abrir Bro Feed (noticias Discover con resumen Bro AI, Seguidos y lectura en voz alta).",
                        "On Home, swipe right to open Bro Feed (Discover news with Bro AI summary, Following keywords, and read-aloud).",
                        "Sur l'accueil, glissez à droite pour ouvrir Bro Feed (actualités Discover avec résumé Bro AI et lecture vocale).",
                    ),
                    accent = Color(0xFF22D3EE),
                ),
                TutorialTip(
                    icon = Icons.Rounded.TouchApp,
                    title = BroI18n.tr("Mantén pulsado un marcador", "Long-press a bookmark", "Appui long sur un favori"),
                    desc = BroI18n.tr(
                        "Mantén pulsado cualquier acceso directo para editarlo, cambiar su color, fijarlo en el dock o eliminarlo.",
                        "Long-press any bookmark to edit it, change its color, pin it to the dock, or delete it.",
                        "Appuyez longuement sur un favori pour le modifier, l'épingler ou le supprimer.",
                    ),
                    accent = Color(0xFFA78BFA),
                ),
            ),
        ),
        TutorialSection(
            badge = BroI18n.tr("PESTAÑAS Y PRIVACIDAD", "TABS & PRIVACY", "ONGLETS ET VIE PRIVÉE"),
            title = BroI18n.tr("Control total de tus pestañas", "Full tab control", "Contrôle total des onglets"),
            subtitle = BroI18n.tr(
                "Cambia entre pestañas, activa Incógnito o limpia todo con un solo toque.",
                "Switch tabs, toggle Incognito, or close everything in one tap.",
                "Changez d'onglet, activez Privé ou fermez tout en un geste.",
            ),
            accent = Color(0xFFA78BFA),
            heroIcon = Icons.Rounded.Tab,
            tips = listOf(
                TutorialTip(
                    icon = Icons.Rounded.VisibilityOff,
                    title = BroI18n.tr("Incógnito · Contador · Nueva pestaña", "Incognito · Counter · New tab", "Privé · Compteur · Nouvel onglet"),
                    desc = BroI18n.tr(
                        "En la pantalla de pestañas tienes Incógnito a la izquierda, la cantidad de pestañas al centro y el botón + a la derecha.",
                        "In the tab switcher, Incognito is on the left, the tab counter in the center, and + on the right.",
                        "Dans le sélecteur d'onglets : Privé à gauche, compteur au centre et + à droite.",
                    ),
                    accent = Color(0xFFA78BFA),
                ),
                TutorialTip(
                    icon = Icons.Rounded.Tab,
                    title = BroI18n.tr("Botón «Cerrar todo» abajo", "«Close all» pill at the bottom", "Bouton «Tout fermer» en bas"),
                    desc = BroI18n.tr(
                        "Justo encima de los botones inferiores aparece «Cerrar todo» al estilo Android para vaciar todas las pestañas de golpe.",
                        "Right above the bottom controls, an Android-style «Close all» pill clears every tab in one tap.",
                        "Juste au-dessus de la barre, «Tout fermer» ferme tous les onglets d'un seul coup.",
                    ),
                    accent = Color(0xFF6366F1),
                ),
                TutorialTip(
                    icon = Icons.Rounded.Bookmark,
                    title = BroI18n.tr("Cajón de marcadores por categorías", "Categorized bookmarks drawer", "Favoris par catégories"),
                    desc = BroI18n.tr(
                        "Abre todos tus marcadores desde el escritorio o el menú lateral y desliza hacia abajo para cerrar el cajón.",
                        "Open all bookmarks from Home or the side menu, and pull down at the top to close the drawer.",
                        "Ouvrez vos favoris depuis l'accueil ou le menu, et tirez vers le bas pour fermer.",
                    ),
                    accent = Color(0xFFF59E0B),
                ),
            ),
        ),
        TutorialSection(
            badge = BroI18n.tr("IA INTEGRADA", "BUILT-IN AI", "IA INTÉGRÉE"),
            title = BroI18n.tr("Bro AI y Gemini en tus pestañas", "Bro AI & Gemini in your tabs", "Bro AI et Gemini en onglets"),
            subtitle = BroI18n.tr(
                "Asistente inteligente como una pestaña más del navegador, con o sin clave API.",
                "Smart assistant running as a native browser tab, with or without an API key.",
                "Assistant intelligent intégré en onglet, avec ou sans clé API.",
            ),
            accent = Color(0xFF818CF8),
            heroIcon = Icons.Rounded.AutoAwesome,
            tips = listOf(
                TutorialTip(
                    icon = Icons.Rounded.AutoAwesome,
                    title = BroI18n.tr("Bro AI es una pestaña más", "Bro AI is a native tab", "Bro AI est un onglet"),
                    desc = BroI18n.tr(
                        "Toca cualquier enlace en sus respuestas para abrirlo, o pídele «ábrelos en pestañas separadas» para comparar páginas al instante.",
                        "Tap any link in replies to open it, or ask it to «open them in separate tabs» to compare pages.",
                        "Touchez un lien pour l'ouvrir ou demandez d'ouvrir plusieurs liens dans des onglets séparés.",
                    ),
                    accent = Color(0xFF818CF8),
                ),
                TutorialTip(
                    icon = Icons.Rounded.TouchApp,
                    title = BroI18n.tr("Menú de página → Abrir con Gemini", "Page menu → Open with Gemini", "Menu page → Ouvrir avec Gemini"),
                    desc = BroI18n.tr(
                        "Si prefieres usar tu cuenta de Google sin API key, pulsa «Abrir con Gemini» en el menú de la página: pega el enlace automáticamente para que solo escribas tu pregunta.",
                        "Prefer your Google account without an API key? Tap «Open with Gemini» in the page menu to auto-paste the current URL.",
                        "Sans clé API ? «Ouvrir avec Gemini» dans le menu de la page colle automatiquement le lien.",
                    ),
                    accent = Color(0xFF38BDF8),
                ),
            ),
        ),
        TutorialSection(
            badge = BroI18n.tr("ESCUDO, MEDIOS Y QR", "SHIELD, MEDIA & QR", "BOUCLIER, MÉDIAS & QR"),
            title = BroI18n.tr("Protección y herramientas rápidas", "Protection & quick tools", "Protection et outils rapides"),
            subtitle = BroI18n.tr(
                "Bloqueo instantáneo, descargas multi-hilo, detector de videos y escáner QR.",
                "Instant ad blocking, multi-thread downloads, video sniffer, and QR scanner.",
                "Blocage instantané, téléchargements rapides, détecteur vidéo et scanner QR.",
            ),
            accent = Color(0xFF34D399),
            heroIcon = Icons.Rounded.Shield,
            tips = listOf(
                TutorialTip(
                    icon = Icons.Rounded.Shield,
                    title = BroI18n.tr("Escudo Web y Modo Estándar", "Web Shield & Standard Mode", "Bouclier Web & Mode Standard"),
                    desc = BroI18n.tr(
                        "Bloquea anuncios, rastreadores y redirecciones. Si alguna web falla, activa «Modo navegador estándar» en 1 toque para desactivar todas las protecciones extra.",
                        "Blocks ads, trackers, and redirects. If a site misbehaves, toggle «Standard browser mode» in 1 tap.",
                        "Bloque pubs et redirections. Activez le «Mode navigateur standard» en 1 geste si un site bloque.",
                    ),
                    accent = Color(0xFF34D399),
                ),
                TutorialTip(
                    icon = Icons.Rounded.Movie,
                    title = BroI18n.tr("Detector de medios y Descargas", "Media detector & Downloads", "Détecteur médias & Téléchargements"),
                    desc = BroI18n.tr(
                        "Cuando una web reproduce video o audio, aparece el botón de Medios en la barra superior con miniaturas y descarga rápida multi-hilo.",
                        "When a page plays video or audio, the Media button appears in the top bar with thumbnails and fast multi-thread downloads.",
                        "Quand une page lit une vidéo, le bouton Médias apparaît avec miniatures et téléchargement rapide.",
                    ),
                    accent = Color(0xFFA78BFA),
                ),
                TutorialTip(
                    icon = Icons.Rounded.QrCodeScanner,
                    title = BroI18n.tr("Escáner QR en la barra de inicio", "QR scanner in the search bar", "Scanner QR dans la barre"),
                    desc = BroI18n.tr(
                        "Toca el ícono QR a la derecha de la barra de búsqueda para escanear cualquier código y abrir su enlace al instante.",
                        "Tap the QR icon on the right of the search bar to scan any code and open its link immediately.",
                        "Touchez l'icône QR dans la barre de recherche pour scanner et ouvrir un lien instantanément.",
                    ),
                    accent = Color(0xFF38BDF8),
                ),
                TutorialTip(
                    icon = Icons.Rounded.Download,
                    title = BroI18n.tr("Ajustes al estilo launcher", "Launcher-style Settings", "Paramètres façon launcher"),
                    desc = BroI18n.tr(
                        "Mantén pulsado el fondo del inicio (o toca ⋮ → Ajustes en cualquier web) para abrir Escudo Web, Descargas, Actualizaciones y volver a ver esta guía.",
                        "Long-press the Home background (or tap ⋮ → Settings on any web page) to open Web Shield, Downloads, Updates, and revisit this guide.",
                        "Appuyez longuement sur l'accueil (ou ⋮ → Paramètres) pour accéder aux outils et revoir ce guide.",
                    ),
                    accent = Color(0xFF10B981),
                ),
            ),
        ),
    )

    val pagerState = rememberPagerState(pageCount = { sections.size })
    val scope = rememberCoroutineScope()
    val current = sections[pagerState.currentPage]
    val isLast = pagerState.currentPage == sections.lastIndex

    BackHandler(enabled = pagerState.currentPage > 0) {
        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A1224), BroColors.BgDark, Color(0xFF070C18)),
                ),
            )
            .consumeClicks()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = BroI18n.tr("Guía de Navegador Bro", "Bro Browser Guide", "Guide Navigateur Bro"),
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onFinish) {
                Text(
                    BroI18n.tr("Saltar", "Skip", "Passer"),
                    color = BroColors.TextMuted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { pageIdx ->
            val sec = sections[pageIdx]
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(sec.accent.copy(alpha = 0.16f))
                        .border(1.dp, sec.accent.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(sec.heroIcon, contentDescription = null, tint = sec.accent, modifier = Modifier.size(32.dp))
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = sec.badge,
                    color = sec.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = sec.title,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = sec.subtitle,
                    color = BroColors.TextMuted,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(18.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    sec.tips.forEach { tip ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(BroColors.SurfaceDark)
                                .border(1.dp, BroColors.DockBorder, RoundedCornerShape(18.dp))
                                .padding(14.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(tip.accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(tip.icon, contentDescription = null, tint = tip.accent, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tip.title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(3.dp))
                                Text(tip.desc, color = BroColors.TextMuted, fontSize = 12.5.sp, lineHeight = 17.5.sp)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(sections.size) { idx ->
                    val selected = idx == pagerState.currentPage
                    val pageDesc = BroI18n.tr(
                        "Página ${idx + 1} de ${sections.size}",
                        "Page ${idx + 1} of ${sections.size}",
                        "Page ${idx + 1} sur ${sections.size}",
                    )
                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { scope.launch { pagerState.animateScrollToPage(idx) } }
                            .semantics { contentDescription = pageDesc }
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .height(7.dp)
                                .width(if (selected) 24.dp else 7.dp)
                                .clip(CircleShape)
                                .background(if (selected) current.accent else Color(0x44FFFFFF)),
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = {
                    if (isLast) onFinish()
                    else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                },
                colors = ButtonDefaults.buttonColors(containerColor = current.accent),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                Text(
                    text = if (isLast) {
                        BroI18n.tr("¡Empezar a navegar!", "Start browsing!", "Commencer !")
                    } else {
                        BroI18n.tr("Siguiente", "Next", "Suivant")
                    },
                    color = Color(0xFF07111F),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                if (!isLast) {
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = Color(0xFF07111F), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
