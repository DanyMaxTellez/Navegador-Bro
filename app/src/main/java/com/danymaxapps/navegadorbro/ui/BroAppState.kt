package com.danymaxapps.navegadorbro.ui

import android.content.SharedPreferences
import android.view.View
import android.webkit.WebChromeClient
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import com.danymaxapps.navegadorbro.ai.BroAiPageContext
import com.danymaxapps.navegadorbro.data.BroBookmark
import com.danymaxapps.navegadorbro.data.BroReleaseInfo
import java.io.File

/**
 * Shared UI state holder for NavegadorBroApp, keeping navigation/dialog/overlay flags
 * cleanly accessible across NavegadorBroApp, NavegadorBroWebTab, NavegadorBroOverlays,
 * and NavegadorBroDialogs without prop-drilling dozens of callbacks.
 */
@Stable
internal class BroAppUiState(
    prefs: SharedPreferences,
    wallpaperFile: File,
) {
    var showBookmarks by mutableStateOf(false)
    var showSettings by mutableStateOf(false)
    var showFeed by mutableStateOf(false)
    var showFeedSettings by mutableStateOf(false)
    var broAiPageContext by mutableStateOf<BroAiPageContext?>(null)

    var showTabs by mutableStateOf(false)
    var showDownloads by mutableStateOf(false)
    var showMedia by mutableStateOf(false)
    var showHistory by mutableStateOf(false)
    var showShield by mutableStateOf(false)
    var showShieldFilters by mutableStateOf(false)
    var updatingFilters by mutableStateOf(false)
    var showBackup by mutableStateOf(false)
    var showPageMenu by mutableStateOf(false)
    var showFindInPage by mutableStateOf(false)
    var showBurnConfirm by mutableStateOf(false)
    var pendingDownload by mutableStateOf<PendingDownloadRequest?>(null)
    var blockedRedirectUrl by mutableStateOf<String?>(null)
    var httpsFallbackUrl by mutableStateOf<String?>(null)
    var customVideoView by mutableStateOf<View?>(null)
    var customVideoCallback by mutableStateOf<WebChromeClient.CustomViewCallback?>(null)

    var actionBookmark by mutableStateOf<Pair<BroBookmark, IntOffset>?>(null)
    var pendingRemoveShortcut by mutableStateOf<BroBookmark?>(null)
    var pendingDeleteBookmark by mutableStateOf<BroBookmark?>(null)
    var editingBookmark by mutableStateOf<BroBookmark?>(null)

    val homeDropState = HomeDropState()
    var drawerDragBookmark by mutableStateOf<BroBookmark?>(null)
    var drawerDragCenter by mutableStateOf(Offset.Zero)

    var showAddDialog by mutableStateOf(false)
    var showAbout by mutableStateOf(false)
    var availableUpdate by mutableStateOf<BroReleaseInfo?>(null)
    var showUpdateDialog by mutableStateOf(false)
    var checkingUpdate by mutableStateOf(false)

    var feedEnabled by mutableStateOf(prefs.getBoolean("feed_enabled", true))
    var feedOnRight by mutableStateOf(prefs.getBoolean("feed_on_right", false))
    var toolbarLeftAction by mutableStateOf(ToolbarLeftAction.fromKey(prefs.getString("toolbar_left_action", null)))
    var showTutorial by mutableStateOf(!prefs.getBoolean("tutorial_v1_seen", false))

    var showWallpaperDialog by mutableStateOf(false)
    var webHitTarget by mutableStateOf<WebHitTarget?>(null)
    var wallpaperVersion by mutableIntStateOf(if (wallpaperFile.exists()) 1 else 0)
}
