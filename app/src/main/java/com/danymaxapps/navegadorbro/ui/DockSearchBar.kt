package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.R
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors
import com.danymaxapps.navegadorbro.theme.BroDimens

@Composable
fun DockSearchBar(
    bookmarks: List<com.danymaxapps.navegadorbro.data.BroBookmark> = emptyList(),
    history: List<com.danymaxapps.navegadorbro.data.HistoryEntry> = emptyList(),
    onSuggestionsVisibleChange: (Boolean) -> Unit = {},
    onSearch: (String) -> Unit,
    onVoiceSearch: () -> Unit,
    onGemini: () -> Unit,
    onLens: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var focused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val shape = RoundedCornerShape(BroDimens.SearchRadius)
    val suggestions = remember(focused, query, bookmarks, history) {
        if (focused && query.isNotBlank()) buildSearchSuggestions(query, bookmarks, history, limit = 3)
        else emptyList()
    }
    androidx.compose.runtime.LaunchedEffect(suggestions.isNotEmpty()) {
        onSuggestionsVisibleChange(suggestions.isNotEmpty())
    }
    androidx.activity.compose.BackHandler(enabled = focused) {
        query = ""
        focusManager.clearFocus()
    }

    fun submit(target: String = query.trim()) {
        if (target.isEmpty()) return
        query = ""
        focusManager.clearFocus()
        onSearch(target)
    }

    androidx.compose.foundation.layout.Column(modifier = modifier.fillMaxWidth()) {
        if (suggestions.isNotEmpty()) {
            SearchSuggestionsCard(
                suggestions = suggestions,
                onSelect = { submit(it) },
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(shape)
                .background(Brush.horizontalGradient(listOf(BroColors.SearchBlueStart, BroColors.SearchBlueEnd)))
                .border(1.dp, Color(0x40FFFFFF), shape)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBtn(R.drawable.ic_super_g_color, "Google", 23.dp) { focusRequester.requestFocus() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        BroI18n.tr("Buscar en Google o URL", "Search Google or URL", "Rechercher ou URL"),
                        color = Color(0xCCFFFFFF),
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    cursorBrush = SolidColor(Color.White),
                    textStyle = TextStyle(color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Medium),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { focused = it.isFocused },
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable { query = "" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = BroI18n.tr("Limpiar", "Clear", "Effacer"),
                        tint = Color(0xE6FFFFFF),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            IconBtn(R.drawable.ic_dock_mic, BroI18n.tr("Búsqueda por voz", "Voice search", "Recherche vocale"), 22.dp, onVoiceSearch)
            IconBtn(R.drawable.ic_google_gemini, "Gemini", 21.dp, onGemini)
            IconBtn(R.drawable.ic_dock_qr, BroI18n.tr("Escanear QR", "Scan QR", "Scanner QR"), 21.dp, onLens)
        }
    }
}

@Composable
private fun IconBtn(resId: Int, desc: String, iconSize: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(painter = painterResource(resId), contentDescription = desc, modifier = Modifier.size(iconSize))
    }
}
