package com.danymaxapps.navegadorbro.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors

@Composable
fun WebTopBar(
    currentUrl: String,
    isBookmarked: Boolean,
    isIncognito: Boolean = false,
    tabCount: Int = 1,
    detectedMediaCount: Int = 0,
    bookmarks: List<com.danymaxapps.navegadorbro.data.BroBookmark> = emptyList(),
    history: List<com.danymaxapps.navegadorbro.data.HistoryEntry> = emptyList(),
    onSubmitUrl: (String) -> Unit,
    onToggleBookmark: () -> Unit,
    onBurnSession: () -> Unit,
    onOpenTabs: () -> Unit = {},
    onOpenMedia: () -> Unit = {},
    onReload: () -> Unit,
) {
    var editing by remember { mutableStateOf(false) }
    var gainedFocus by remember(editing) { mutableStateOf(false) }
    var field by remember {
        mutableStateOf(TextFieldValue(currentUrl, TextRange(0, currentUrl.length)))
    }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    BackHandler(enabled = editing) {
        editing = false
        focusManager.clearFocus()
        keyboard?.hide()
    }

    LaunchedEffect(currentUrl, editing) {
        if (!editing) {
            field = TextFieldValue(currentUrl, TextRange(0, currentUrl.length))
        }
    }

    val suggestions = remember(editing, field.text, currentUrl, bookmarks, history) {
        val q = field.text.trim()
        if (editing && q.isNotEmpty() && q != currentUrl) buildSearchSuggestions(q, bookmarks, history, limit = 5)
        else emptyList()
    }

    val displayHost = remember(currentUrl) {
        val h = try { Uri.parse(currentUrl).host.orEmpty() } catch (_: Exception) { "" }
        when {
            h.isEmpty() -> currentUrl
            h.startsWith("www.") -> h.removePrefix("www.")
            else -> h
        }
    }
    val isSecure = currentUrl.startsWith("https://")
    val pillShape = RoundedCornerShape(24.dp)
    val incognitoPurple = Color(0xFFA855F7)

    LaunchedEffect(editing) {
        if (editing) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }

    androidx.compose.foundation.layout.Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BroColors.BgDark)
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(pillShape)
                .background(if (isIncognito) Color(0xFF1F1630) else BroColors.DrawerSurface)
                .border(
                    1.dp,
                    when {
                        editing -> BroColors.AccentBlue
                        isIncognito -> incognitoPurple
                        else -> BroColors.DockBorder
                    },
                    pillShape,
                )
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onToggleBookmark, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = if (isBookmarked) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = if (isBookmarked) {
                        BroI18n.tr("Quitar marcador", "Remove bookmark", "Retirer des favoris")
                    } else {
                        BroI18n.tr("Añadir a marcadores", "Add bookmark", "Ajouter aux favoris")
                    },
                    tint = if (isBookmarked) BroColors.GoldStar else Color(0xFFB7C5E3),
                    modifier = Modifier.size(20.dp),
                )
            }
            if (!editing) {
                if (isIncognito) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = BroI18n.tr("Modo incógnito", "Incognito mode", "Mode privé"),
                        tint = incognitoPurple,
                        modifier = Modifier.padding(end = 4.dp).size(16.dp),
                    )
                } else if (isSecure) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = BroI18n.tr("Conexión segura HTTPS", "Secure HTTPS connection", "Connexion sécurisée HTTPS"),
                        tint = Color(0xFF8FA3CC),
                        modifier = Modifier.padding(end = 2.dp).size(14.dp),
                    )
                }
                IconButton(onClick = onBurnSession, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = BroI18n.tr("Quemar sesión", "Burn session", "Effacer la session"),
                        tint = Color(0xFFF97316),
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clickable(enabled = !editing) {
                        field = TextFieldValue(currentUrl, TextRange(0, currentUrl.length))
                        editing = true
                    },
                contentAlignment = if (editing) Alignment.CenterStart else Alignment.Center,
            ) {
                if (editing) {
                    BasicTextField(
                        value = field,
                        onValueChange = { field = it },
                        singleLine = true,
                        cursorBrush = SolidColor(Color.White),
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = {
                            val q = field.text.trim()
                            editing = false
                            focusManager.clearFocus()
                            keyboard?.hide()
                            if (q.isNotEmpty()) onSubmitUrl(q)
                        }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .onFocusChanged { state ->
                                if (state.isFocused) gainedFocus = true
                                else if (gainedFocus) editing = false
                            },
                    )
                } else {
                    Text(
                        text = displayHost,
                        color = Color.White,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (editing) {
                IconButton(
                    onClick = {
                        if (field.text.isNotEmpty()) {
                            field = TextFieldValue("")
                        } else {
                            editing = false
                            focusManager.clearFocus()
                            keyboard?.hide()
                        }
                    },
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = BroI18n.tr("Limpiar", "Clear", "Effacer"),
                        tint = Color(0xFFB7C5E3),
                        modifier = Modifier.size(19.dp),
                    )
                }
            } else {
                val tabsDesc = BroI18n.tr("Pestañas ($tabCount)", "Tabs ($tabCount)", "Onglets ($tabCount)")
                IconButton(
                    onClick = onOpenTabs,
                    modifier = Modifier
                        .size(38.dp)
                        .semantics(mergeDescendants = true) { contentDescription = tabsDesc },
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(min = 22.dp)
                            .heightIn(min = 22.dp)
                            .border(1.7.dp, Color(0xFFDDE6F7), RoundedCornerShape(6.dp))
                            .padding(horizontal = 3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (tabCount > 99) "∞" else "$tabCount",
                            style = TextStyle(
                                color = Color.White,
                                fontSize = 11.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                            ),
                        )
                    }
                }
                if (detectedMediaCount > 0) {
                    val mediaDesc = BroI18n.tr(
                        "Medios detectados ($detectedMediaCount)",
                        "Detected media ($detectedMediaCount)",
                        "Médias détectés ($detectedMediaCount)",
                    )
                    Row(
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenMedia)
                            .semantics(mergeDescendants = true) { contentDescription = mediaDesc }
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = BroColors.AccentCyan,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = detectedMediaCount.toString(),
                            color = BroColors.AccentCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(start = 2.dp),
                        )
                    }
                }
                IconButton(onClick = onReload, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = BroI18n.tr("Actualizar", "Reload", "Actualiser"),
                        tint = Color(0xFFB7C5E3),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        if (suggestions.isNotEmpty()) {
            SearchSuggestionsCard(
                suggestions = suggestions,
                onSelect = { url ->
                    editing = false
                    focusManager.clearFocus()
                    keyboard?.hide()
                    onSubmitUrl(url)
                },
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}
