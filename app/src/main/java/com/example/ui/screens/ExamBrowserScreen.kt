package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.model.ExamUiState
import com.example.model.LockTaskStatus
import com.example.security.ExamKioskController
import com.example.security.SimulationExamHtml
import com.example.ui.components.ProctorPinModal
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldShieldBright
import com.example.ui.theme.SovereignNavy
import com.example.ui.theme.SovereignNavyDark
import java.util.Locale

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ExamBrowserScreen(
    uiState: ExamUiState,
    isUrlAllowed: (String) -> Boolean,
    onBlockedNavigation: (String, Boolean) -> Unit,
    onBackBlocked: () -> Unit,
    onPageProgressChanged: (Int) -> Unit,
    onPageTitleOrUrlChanged: (String?, String?) -> Unit,
    onRequestRelock: () -> Unit,
    onDismissViolationAndRelock: () -> Unit,
    onVerifyPin: (String) -> Boolean,
    onConfirmExitExam: (WebView?) -> Unit
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var showExitPinModal by remember { mutableStateOf(false) }
    var showIntegrityLogDialog by remember { mutableStateOf(false) }
    var webErrorMessage by remember { mutableStateOf<String?>(null) }

    // Disable Android system Back button during active exam
    BackHandler(enabled = true) {
        val wv = webViewRef
        if (uiState.settings.allowInPageBack && wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onBackBlocked()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (uiState.settings.clearCacheOnExit) {
                ExamKioskController.clearExamWebViewData(webViewRef)
            }
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SovereignNavyDark)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact Security & Telemetry Status Bar
            ExamSecurityTopBar(
                uiState = uiState,
                onRelockClick = onRequestRelock,
                onReloadClick = {
                    webErrorMessage = null
                    if (uiState.isSimulationMode) {
                        webViewRef?.loadDataWithBaseURL(
                            SimulationExamHtml.BASE_URL,
                            SimulationExamHtml.CONTENT,
                            "text/html",
                            "UTF-8",
                            null
                        )
                    } else {
                        webViewRef?.reload()
                    }
                },
                onShowLogClick = { showIntegrityLogDialog = true },
                onExitClick = { showExitPinModal = true }
            )

            // Loading progress strip
            if (uiState.isPageLoading) {
                LinearProgressIndicator(
                    progress = { uiState.pageLoadProgress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = EmeraldShieldBright,
                    trackColor = SovereignNavy
                )
            }

            // Hardened WebView container
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("exam_webview"),
                    factory = { context ->
                        WebView(context).apply {
                            webViewRef = this
                            isLongClickable = !uiState.settings.blockCopyPaste
                            setOnLongClickListener { uiState.settings.blockCopyPaste }
                            isHapticFeedbackEnabled = !uiState.settings.blockCopyPaste

                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = true
                                allowFileAccess = false
                                allowContentAccess = false
                                setSupportMultipleWindows(false)
                                javaScriptCanOpenWindowsAutomatically = false
                                builtInZoomControls = true
                                displayZoomControls = false
                                loadWithOverviewMode = true
                                useWideViewPort = true
                                cacheMode = WebSettings.LOAD_DEFAULT
                                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    onPageProgressChanged(newProgress)
                                }

                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    onPageTitleOrUrlChanged(title, view?.url)
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val targetUrl = request?.url?.toString() ?: return true
                                    val scheme = request.url?.scheme?.lowercase(Locale.ROOT)
                                    if (scheme != "http" && scheme != "https") {
                                        onBlockedNavigation(targetUrl, true)
                                        return true
                                    }
                                    if (!isUrlAllowed(targetUrl)) {
                                        onBlockedNavigation(targetUrl, false)
                                        return true
                                    }
                                    return false
                                }

                                override fun onPageStarted(
                                    view: WebView?,
                                    url: String?,
                                    favicon: Bitmap?
                                ) {
                                    webErrorMessage = null
                                    onPageTitleOrUrlChanged(view?.title, url)
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    onPageTitleOrUrlChanged(view?.title, url)
                                    if (uiState.settings.blockCopyPaste) {
                                        view?.evaluateJavascript(
                                            """
                                            (function() {
                                              var style = document.createElement('style');
                                              style.innerHTML = 'body, p, div, span, h1, h2, h3, label { -webkit-user-select: none !important; user-select: none !important; -webkit-touch-callout: none !important; } input, textarea { -webkit-user-select: text !important; user-select: text !important; }';
                                              document.head.appendChild(style);
                                              document.addEventListener('copy', function(e){ e.preventDefault(); });
                                              document.addEventListener('cut', function(e){ e.preventDefault(); });
                                              document.addEventListener('contextmenu', function(e){ e.preventDefault(); });
                                            })();
                                            """.trimIndent(),
                                            null
                                        )
                                    }
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        webErrorMessage = error?.description?.toString()
                                            ?: "Gagal memuat halaman ujian. Periksa koneksi internet Anda."
                                    }
                                }
                            }

                            if (uiState.isSimulationMode) {
                                loadDataWithBaseURL(
                                    SimulationExamHtml.BASE_URL,
                                    SimulationExamHtml.CONTENT,
                                    "text/html",
                                    "UTF-8",
                                    null
                                )
                            } else {
                                loadUrl(uiState.activeExamUrl)
                            }
                        }
                    }
                )

                // Connection / Page Load Error Recovery Overlay
                if (webErrorMessage != null) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WifiOff,
                                contentDescription = null,
                                tint = CrimsonAlert,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Halaman Ujian Tidak Dapat Dimuat",
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = webErrorMessage ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(
                                onClick = {
                                    webErrorMessage = null
                                    webViewRef?.loadUrl(uiState.activeExamUrl)
                                }
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Muat Ulang Portal Ujian")
                            }
                        }
                    }
                }

                // Transient security notification banner
                androidx.compose.animation.AnimatedVisibility(
                    visible = !uiState.transientBannerMessage.isNullOrBlank(),
                    enter = slideInVertically { -it } + fadeIn(),
                    exit = slideOutVertically { -it } + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CrimsonAlert,
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = uiState.transientBannerMessage.orEmpty(),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Full-Screen Security Violation Lockout Overlay
        AnimatedVisibility(
            visible = uiState.violationOverlayVisible,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            ViolationAlertOverlay(
                message = uiState.latestViolationMessage,
                totalViolations = uiState.highSeverityViolations,
                onRelockAndContinue = onDismissViolationAndRelock,
                onRequestProctorExit = { showExitPinModal = true }
            )
        }
    }

    if (showIntegrityLogDialog) {
        IntegrityLogDialog(
            uiState = uiState,
            onDismiss = { showIntegrityLogDialog = false }
        )
    }

    if (showExitPinModal) {
        ProctorPinModal(
            title = stringResource(R.string.pin_dialog_exit_title),
            description = stringResource(R.string.pin_dialog_exit_desc),
            onVerifyPin = onVerifyPin,
            onSuccess = {
                showExitPinModal = false
                onConfirmExitExam(webViewRef)
            },
            onDismiss = { showExitPinModal = false }
        )
    }
}

@Composable
private fun ExamSecurityTopBar(
    uiState: ExamUiState,
    onRelockClick: () -> Unit,
    onReloadClick: () -> Unit,
    onShowLogClick: () -> Unit,
    onExitClick: () -> Unit
) {
    val isPinned = uiState.lockTaskStatus != LockTaskStatus.NONE
    val timerText = if (uiState.settings.enableTimer) {
        formatDuration(uiState.remainingSeconds)
    } else {
        formatDuration(uiState.elapsedSeconds)
    }
    val timerColor = when {
        uiState.isTimeUp -> Color(0xFFFCA5A5)
        uiState.settings.enableTimer && uiState.remainingSeconds <= 300L -> Color(0xFFFDE68A)
        else -> Color.White
    }

    Surface(
        color = SovereignNavy,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Lock Status Pill (tappable to re-pin if unpinned)
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onRelockClick)
                        .testTag("lock_status_pill"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (isPinned) {
                        EmeraldShieldBright.copy(alpha = 0.22f)
                    } else {
                        AmberWarning.copy(alpha = 0.28f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isPinned) EmeraldShieldBright else AmberWarning
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isPinned) Icons.Filled.Lock else Icons.Filled.LockOpen,
                            contentDescription = stringResource(R.string.browser_lock_desc),
                            tint = if (isPinned) Color(0xFF6EE7B7) else Color(0xFFFDE68A),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isPinned) "TERKUNCI" else "KUNCI",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Live Timer + Telemetry
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = null,
                            tint = timerColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = timerText,
                            style = MaterialTheme.typography.labelMedium,
                            color = timerColor,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = if (uiState.telemetry.isOnline) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                            contentDescription = uiState.telemetry.connectionLabel,
                            tint = if (uiState.telemetry.isOnline) Color(0xFF6EE7B7) else Color(0xFFFCA5A5),
                            modifier = Modifier.size(15.dp)
                        )
                        Icon(
                            imageVector = if (uiState.telemetry.isCharging) {
                                Icons.Filled.BatteryChargingFull
                            } else {
                                Icons.Filled.BatteryStd
                            },
                            contentDescription = "Baterai ${uiState.telemetry.batteryPercent}%",
                            tint = if (uiState.telemetry.batteryPercent <= 15) Color(0xFFFCA5A5) else Color(0xFFCBD5E1),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${uiState.telemetry.batteryPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                }

                // Action controls: Violation Log, Reload, Exit
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (uiState.securityEvents.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onShowLogClick)
                                .testTag("violation_badge_button"),
                            shape = CircleShape,
                            color = if (uiState.highSeverityViolations > 0) CrimsonAlert else AmberWarning
                        ) {
                            Text(
                                text = "${uiState.securityEvents.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onReloadClick,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("browser_reload_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.browser_reload_desc),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onExitClick)
                            .testTag("browser_exit_button"),
                        shape = RoundedCornerShape(10.dp),
                        color = CrimsonAlert
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = stringResource(R.string.browser_exit_button),
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(R.string.browser_exit_button),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Secondary compact subtitle bar with locked domain
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = uiState.currentPageTitle.ifBlank { uiState.activeExamHost },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF94A3B8),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (uiState.studentNameInput.isNotBlank()) {
                    Text(
                        text = uiState.studentNameInput,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF93C5FD),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ViolationAlertOverlay(
    message: String,
    totalViolations: Int,
    onRelockAndContinue: () -> Unit,
    onRequestProctorExit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEE18080A))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(2.dp, CrimsonAlert),
            tonalElevation = 10.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(CrimsonAlert.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.GppBad,
                        contentDescription = null,
                        tint = CrimsonAlert,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.violation_overlay_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = CrimsonAlert,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = message.ifBlank { stringResource(R.string.violation_overlay_subtitle) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = "Total Pelanggaran Tercatat: $totalViolations",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = onRelockAndContinue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("violation_relock_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary
                    )
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.violation_btn_relock))
                }

                OutlinedButton(
                    onClick = onRequestProctorExit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("violation_proctor_exit_button"),
                    border = BorderStroke(1.dp, CrimsonAlert)
                ) {
                    Text(
                        text = stringResource(R.string.violation_btn_proctor_exit),
                        color = CrimsonAlert
                    )
                }
            }
        }
    }
}

@Composable
private fun IntegrityLogDialog(
    uiState: ExamUiState,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Catatan Integritas Sesi") },
        text = {
            if (uiState.securityEvents.isEmpty()) {
                Text("Tidak ada pelanggaran tercatat.")
            } else {
                LazyColumn(
                    modifier = Modifier.height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.securityEvents, key = { it.id }) { event ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (event.type.severityHigh) {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (event.type.severityHigh) CrimsonAlert else AmberWarning,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "${event.timestamp} • ${event.type.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = event.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}

internal fun formatDuration(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val seconds = safe % 60
    return if (hours > 0) {
        String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
