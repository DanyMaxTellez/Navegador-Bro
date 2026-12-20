package com.danymaxapps.navegadorbro.ui

import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danymaxapps.navegadorbro.i18n.BroI18n
import com.danymaxapps.navegadorbro.theme.BroColors

@Composable
fun FindInPageBar(
    webView: WebView?,
    onClose: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var activeMatch by remember { mutableIntStateOf(0) }
    var totalMatches by remember { mutableIntStateOf(0) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    DisposableEffect(webView) {
        webView?.setFindListener { active, count, _ ->
            activeMatch = if (count > 0) active + 1 else 0
            totalMatches = count
        }
        onDispose {
            webView?.clearMatches()
            webView?.setFindListener(null)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(BroColors.DrawerSurface)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    BroI18n.tr("Buscar en la página...", "Find in page...", "Rechercher dans la page..."),
                    color = BroColors.TextMuted,
                    fontSize = 14.sp,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = {
                    query = it
                    if (it.isBlank()) {
                        webView?.clearMatches()
                        activeMatch = 0; totalMatches = 0
                    } else {
                        webView?.findAllAsync(it)
                    }
                },
                singleLine = true,
                cursorBrush = SolidColor(Color.White),
                textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { webView?.findNext(true) }),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
        }
        if (query.isNotEmpty()) {
            Text("$activeMatch/$totalMatches", color = BroColors.TextMuted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 6.dp))
        }
        IconButton(onClick = { webView?.findNext(false) }, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = BroI18n.tr("Anterior", "Previous", "Précédent"), tint = Color.White, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = { webView?.findNext(true) }, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = BroI18n.tr("Siguiente", "Next", "Suivant"), tint = Color.White, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = BroI18n.tr("Cerrar", "Close", "Fermer"), tint = Color.White, modifier = Modifier.size(19.dp))
        }
    }
}
