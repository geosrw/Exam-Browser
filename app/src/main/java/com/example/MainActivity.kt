package com.example

import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.model.AppScreen
import com.example.security.DeviceTelemetryMonitor
import com.example.security.ExamKioskController
import com.example.ui.components.ProctorPinModal
import com.example.ui.screens.ExamBrowserScreen
import com.example.ui.screens.HomeSetupScreen
import com.example.ui.screens.ProctorSettingsScreen
import com.example.ui.screens.SessionSummaryScreen
import com.example.ui.theme.ExamGuardTheme
import com.example.viewmodel.ExamViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val examViewModel: ExamViewModel by viewModels()
    private lateinit var telemetryMonitor: DeviceTelemetryMonitor

    private var pinRequestGraceUntilMs: Long = 0L
    private var isAuthorizedExitInProgress: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        telemetryMonitor = DeviceTelemetryMonitor(applicationContext)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                telemetryMonitor.telemetry.collect { telemetry ->
                    examViewModel.updateTelemetry(telemetry)
                }
            }
        }

        setContent {
            ExamGuardTheme {
                val uiState by examViewModel.uiState.collectAsStateWithLifecycle()
                var showSettingsPinGate by remember { mutableStateOf(false) }

                // Enforce or release Kiosk Lock when switching into/out of ExamBrowser
                LaunchedEffect(uiState.currentScreen) {
                    if (uiState.currentScreen == AppScreen.ExamBrowser) {
                        isAuthorizedExitInProgress = false
                        activateExamLockWithGrace()
                        // Poll Lock Task state periodically to detect immediate unpinning
                        while (examViewModel.uiState.value.currentScreen == AppScreen.ExamBrowser) {
                            val status = ExamKioskController.getLockTaskStatus(this@MainActivity)
                            examViewModel.updateLockTaskStatus(status)
                            if (examViewModel.uiState.value.settings.hideSystemNavigation) {
                                ExamKioskController.hideSystemBars(this@MainActivity)
                            }
                            delay(1000L)
                        }
                    } else {
                        ExamKioskController.disableExamLock(this@MainActivity)
                    }
                }

                // Trigger audible + haptic proctor alert on each new high-severity violation
                LaunchedEffect(uiState.highSeverityViolations) {
                    if (
                        uiState.currentScreen == AppScreen.ExamBrowser &&
                        uiState.highSeverityViolations > 0 &&
                        uiState.settings.alertSoundAndVibrate
                    ) {
                        ExamKioskController.triggerSecurityAlertFeedback(this@MainActivity)
                    }
                }

                when (uiState.currentScreen) {
                    AppScreen.Home -> {
                        HomeSetupScreen(
                            uiState = uiState,
                            onUrlChanged = examViewModel::onUrlInputChanged,
                            onStudentNameChanged = examViewModel::onStudentNameChanged,
                            onStartRealExam = {
                                examViewModel.startRealExam()
                            },
                            onStartSimulation = {
                                examViewModel.startSimulationExam()
                            },
                            onOpenSettings = {
                                if (uiState.settings.requirePinForSettings) {
                                    showSettingsPinGate = true
                                } else {
                                    examViewModel.navigateToSettings()
                                }
                            },
                            onSelectPortal = examViewModel::selectPortal,
                            onSavePortal = examViewModel::saveCurrentUrlAsPortal,
                            onDeletePortal = examViewModel::deletePortal
                        )
                    }

                    AppScreen.ExamBrowser -> {
                        ExamBrowserScreen(
                            uiState = uiState,
                            isUrlAllowed = examViewModel::isUrlAllowedInExam,
                            onBlockedNavigation = examViewModel::onBlockedNavigation,
                            onBackBlocked = examViewModel::onBackButtonBlocked,
                            onPageProgressChanged = examViewModel::onPageProgressChanged,
                            onPageTitleOrUrlChanged = examViewModel::onPageTitleOrUrlChanged,
                            onRequestRelock = { activateExamLockWithGrace() },
                            onDismissViolationAndRelock = {
                                examViewModel.dismissViolationOverlay()
                                activateExamLockWithGrace()
                            },
                            onVerifyPin = examViewModel::verifyProctorPin,
                            onConfirmExitExam = { webView ->
                                isAuthorizedExitInProgress = true
                                if (uiState.settings.clearCacheOnExit) {
                                    ExamKioskController.clearExamWebViewData(webView)
                                }
                                ExamKioskController.disableExamLock(this@MainActivity)
                                examViewModel.finishExamSession()
                            }
                        )
                    }

                    AppScreen.ProctorSettings -> {
                        ProctorSettingsScreen(
                            settings = uiState.settings,
                            onUpdateSettings = examViewModel::updateSettings,
                            onBack = examViewModel::navigateToHome
                        )
                    }

                    AppScreen.SessionSummary -> {
                        val summary = uiState.lastSessionSummary
                        if (summary != null) {
                            SessionSummaryScreen(
                                summary = summary,
                                onReturnHome = examViewModel::navigateToHome
                            )
                        } else {
                            examViewModel.navigateToHome()
                        }
                    }
                }

                if (showSettingsPinGate) {
                    ProctorPinModal(
                        title = stringResource(R.string.pin_dialog_settings_title),
                        description = stringResource(R.string.pin_dialog_settings_desc),
                        onVerifyPin = examViewModel::verifyProctorPin,
                        onSuccess = {
                            showSettingsPinGate = false
                            examViewModel.navigateToSettings()
                        },
                        onDismiss = { showSettingsPinGate = false }
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        telemetryMonitor.start()
    }

    override fun onStop() {
        super.onStop()
        telemetryMonitor.stop()
    }

    override fun onResume() {
        super.onResume()
        val state = examViewModel.uiState.value
        if (state.currentScreen == AppScreen.ExamBrowser) {
            ExamKioskController.applyWindowFlags(this, state.settings)
            if (state.settings.hideSystemNavigation) {
                ExamKioskController.hideSystemBars(this)
            }
            examViewModel.updateLockTaskStatus(ExamKioskController.getLockTaskStatus(this))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                examViewModel.onMultiWindowChanged(isInMultiWindowMode)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        val state = examViewModel.uiState.value
        val withinPinDialogGrace = System.currentTimeMillis() < pinRequestGraceUntilMs
        if (
            state.currentScreen == AppScreen.ExamBrowser &&
            !isAuthorizedExitInProgress &&
            !withinPinDialogGrace &&
            !isChangingConfigurations
        ) {
            examViewModel.onAppBackgroundedDuringExam()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val state = examViewModel.uiState.value
        val withinPinDialogGrace = System.currentTimeMillis() < pinRequestGraceUntilMs
        if (
            state.currentScreen == AppScreen.ExamBrowser &&
            !isAuthorizedExitInProgress &&
            !withinPinDialogGrace
        ) {
            examViewModel.onAppBackgroundedDuringExam()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        val state = examViewModel.uiState.value
        if (hasFocus && state.currentScreen == AppScreen.ExamBrowser) {
            if (state.settings.hideSystemNavigation) {
                ExamKioskController.hideSystemBars(this)
            }
            examViewModel.updateLockTaskStatus(ExamKioskController.getLockTaskStatus(this))
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean) {
        super.onMultiWindowModeChanged(isInMultiWindowMode)
        examViewModel.onMultiWindowChanged(isInMultiWindowMode)
    }

    override fun onMultiWindowModeChanged(
        isInMultiWindowMode: Boolean,
        newConfig: Configuration
    ) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        examViewModel.onMultiWindowChanged(isInMultiWindowMode)
    }

    private fun activateExamLockWithGrace() {
        val settings = examViewModel.uiState.value.settings
        if (settings.enableScreenPinning) {
            // Brief grace window so Android's system "Pin this app?" prompt does not flag a violation
            pinRequestGraceUntilMs = System.currentTimeMillis() + 3500L
        }
        ExamKioskController.enableExamLock(this, settings)
        examViewModel.updateLockTaskStatus(ExamKioskController.getLockTaskStatus(this))
    }
}
