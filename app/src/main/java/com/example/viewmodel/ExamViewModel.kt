package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ExamPreferencesRepository
import com.example.model.AppScreen
import com.example.model.DeviceTelemetry
import com.example.model.ExamPortal
import com.example.model.ExamSessionSummary
import com.example.model.ExamUiState
import com.example.model.LockTaskStatus
import com.example.model.SecurityEvent
import com.example.model.SecuritySettings
import com.example.model.ViolationType
import com.example.security.SimulationExamHtml
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ExamViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ExamPreferencesRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(ExamUiState())
    val uiState: StateFlow<ExamUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var bannerJob: Job? = null
    private var sessionStartTimestamp: String = ""
    private var lastEventTimeMs: Long = 0L
    private var lastEventType: ViolationType? = null
    private var eventCounter: Long = 0L
    private var hasEverBeenPinnedInSession: Boolean = false
    private var previousOnlineState: Boolean = true

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    init {
        viewModelScope.launch {
            combine(
                repository.settingsFlow,
                repository.lastUrlFlow,
                repository.studentNameFlow,
                repository.savedPortalsFlow
            ) { settings, lastUrl, studentName, portals ->
                Quad(settings, lastUrl, studentName, portals)
            }.collect { (settings, lastUrl, studentName, portals) ->
                _uiState.update { current ->
                    current.copy(
                        settings = settings,
                        urlInput = if (current.urlInput.isBlank() && lastUrl.isNotBlank()) lastUrl else current.urlInput,
                        studentNameInput = if (current.studentNameInput.isBlank() && studentName.isNotBlank()) studentName else current.studentNameInput,
                        savedPortals = portals
                    )
                }
            }
        }
    }

    fun onUrlInputChanged(value: String) {
        _uiState.update { it.copy(urlInput = value, urlError = null) }
    }

    fun onStudentNameChanged(value: String) {
        _uiState.update { it.copy(studentNameInput = value) }
    }

    fun selectPortal(portal: ExamPortal) {
        _uiState.update { it.copy(urlInput = portal.url, urlError = null) }
    }

    fun saveCurrentUrlAsPortal(customName: String) {
        val normalized = normalizeAndValidateUrl(_uiState.value.urlInput)
        if (normalized == null) {
            _uiState.update {
                it.copy(urlError = "Alamat URL tidak valid. Gunakan format https:// atau http://")
            }
            return
        }
        val uri = Uri.parse(normalized)
        val displayName = customName.trim().ifBlank { uri.host ?: normalized }
        val existing = _uiState.value.savedPortals
        if (existing.any { it.url.equals(normalized, ignoreCase = true) }) {
            showTransientBanner("URL sudah ada di daftar server tersimpan")
            return
        }
        val newPortal = ExamPortal(
            id = "portal_${System.currentTimeMillis()}",
            name = displayName,
            url = normalized
        )
        val updated = listOf(newPortal) + existing
        viewModelScope.launch {
            repository.savePortals(updated)
        }
        showTransientBanner("Server ujian berhasil disimpan")
    }

    fun deletePortal(portalId: String) {
        val updated = _uiState.value.savedPortals.filterNot { it.id == portalId }
        viewModelScope.launch {
            repository.savePortals(updated)
        }
    }

    fun startRealExam(): Boolean {
        val normalized = normalizeAndValidateUrl(_uiState.value.urlInput)
        if (normalized == null) {
            _uiState.update {
                it.copy(urlError = "Alamat URL tidak valid. Gunakan format https:// atau http://")
            }
            return false
        }
        val studentName = _uiState.value.studentNameInput.trim()
        viewModelScope.launch {
            repository.saveLastInputs(normalized, studentName)
        }
        beginExamSession(
            targetUrl = normalized,
            host = Uri.parse(normalized).host.orEmpty().lowercase(Locale.ROOT),
            simulation = false
        )
        return true
    }

    fun startSimulationExam() {
        val studentName = _uiState.value.studentNameInput.trim()
        viewModelScope.launch {
            repository.saveLastInputs(_uiState.value.urlInput, studentName)
        }
        beginExamSession(
            targetUrl = SimulationExamHtml.BASE_URL,
            host = "simulasi.examguard.local",
            simulation = true
        )
    }

    private fun beginExamSession(targetUrl: String, host: String, simulation: Boolean) {
        val settings = _uiState.value.settings
        sessionStartTimestamp = formatNow()
        hasEverBeenPinnedInSession = false
        eventCounter = 0L
        lastEventTimeMs = 0L
        lastEventType = null

        val durationSeconds = (settings.examDurationMinutes.coerceIn(5, 360) * 60L)
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.ExamBrowser,
                urlError = null,
                activeExamUrl = targetUrl,
                activeExamHost = host,
                isSimulationMode = simulation,
                currentPageTitle = if (simulation) "Simulasi Ujian CBT" else host,
                currentPageUrl = targetUrl,
                pageLoadProgress = 0,
                isPageLoading = true,
                violationOverlayVisible = false,
                latestViolationMessage = "",
                securityEvents = emptyList(),
                highSeverityViolations = 0,
                elapsedSeconds = 0L,
                remainingSeconds = durationSeconds,
                isTimeUp = false,
                transientBannerMessage = null
            )
        }
        startExamTimer()
    }

    private fun startExamTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _uiState.update { state ->
                    if (state.currentScreen != AppScreen.ExamBrowser) return@update state
                    val nextElapsed = state.elapsedSeconds + 1L
                    val nextRemaining = (state.remainingSeconds - 1L).coerceAtLeast(0L)
                    state.copy(
                        elapsedSeconds = nextElapsed,
                        remainingSeconds = nextRemaining,
                        isTimeUp = state.settings.enableTimer && nextRemaining == 0L
                    )
                }
            }
        }
    }

    fun updateTelemetry(telemetry: DeviceTelemetry) {
        val state = _uiState.value
        if (state.currentScreen == AppScreen.ExamBrowser && previousOnlineState != telemetry.isOnline) {
            if (!telemetry.isOnline) {
                recordSecurityEvent(
                    type = ViolationType.NETWORK_DISCONNECTED,
                    detail = "Perangkat kehilangan koneksi internet selama sesi ujian.",
                    triggerOverlay = false
                )
            } else {
                recordSecurityEvent(
                    type = ViolationType.NETWORK_RECONNECTED,
                    detail = "Koneksi internet tersambung kembali (${telemetry.connectionLabel}).",
                    triggerOverlay = false
                )
            }
        }
        previousOnlineState = telemetry.isOnline
        _uiState.update { it.copy(telemetry = telemetry) }
    }

    fun updateLockTaskStatus(newStatus: LockTaskStatus) {
        val current = _uiState.value
        if (newStatus != LockTaskStatus.NONE) {
            hasEverBeenPinnedInSession = true
        }
        val wasPinned = current.lockTaskStatus != LockTaskStatus.NONE
        _uiState.update { it.copy(lockTaskStatus = newStatus) }

        if (
            current.currentScreen == AppScreen.ExamBrowser &&
            current.settings.enableScreenPinning &&
            (wasPinned || hasEverBeenPinnedInSession) &&
            newStatus == LockTaskStatus.NONE
        ) {
            recordSecurityEvent(
                type = ViolationType.LOCK_TASK_EXITED,
                detail = "Peserta melepas kunci layar (Screen Pinning) saat ujian berlangsung.",
                triggerOverlay = true
            )
        }
    }

    fun onMultiWindowChanged(inMultiWindow: Boolean) {
        val current = _uiState.value
        _uiState.update { it.copy(isInMultiWindow = inMultiWindow) }
        if (current.currentScreen == AppScreen.ExamBrowser && inMultiWindow) {
            recordSecurityEvent(
                type = ViolationType.MULTI_WINDOW_DETECTED,
                detail = "Sistem mendeteksi mode layar belah (Split-Screen) aktif.",
                triggerOverlay = true
            )
        }
    }

    fun onAppBackgroundedDuringExam() {
        val current = _uiState.value
        if (current.currentScreen == AppScreen.ExamBrowser) {
            recordSecurityEvent(
                type = ViolationType.APP_SWITCH_ATTEMPT,
                detail = "Aplikasi ExamGuard kehilangan fokus atau peserta mencoba berpindah aplikasi.",
                triggerOverlay = true
            )
        }
    }

    fun onBackButtonBlocked() {
        recordSecurityEvent(
            type = ViolationType.BACK_BUTTON_BLOCKED,
            detail = "Percobaan menekan tombol navigasi Kembali sistem ditolak.",
            triggerOverlay = false
        )
        showTransientBanner("Tombol Kembali dinonaktifkan selama ujian berlangsung")
    }

    fun onBlockedNavigation(url: String, isExternalScheme: Boolean) {
        val type = if (isExternalScheme) {
            ViolationType.EXTERNAL_APP_BLOCKED
        } else {
            ViolationType.DOMAIN_BLOCKED
        }
        val detail = if (isExternalScheme) {
            "Blokir tautan aplikasi eksternal: $url"
        } else {
            "Blokir navigasi ke luar domain ujian: $url"
        }
        recordSecurityEvent(type = type, detail = detail, triggerOverlay = false)
        showTransientBanner(
            if (isExternalScheme) {
                "Diblokir: Tidak boleh membuka aplikasi eksternal"
            } else {
                "Diblokir: Halaman di luar domain ujian"
            }
        )
    }

    fun dismissViolationOverlay() {
        _uiState.update { it.copy(violationOverlayVisible = false) }
    }

    fun onPageProgressChanged(progress: Int) {
        _uiState.update {
            it.copy(
                pageLoadProgress = progress,
                isPageLoading = progress in 1..99
            )
        }
    }

    fun onPageTitleOrUrlChanged(title: String?, url: String?) {
        _uiState.update { state ->
            state.copy(
                currentPageTitle = title?.takeIf { it.isNotBlank() } ?: state.currentPageTitle,
                currentPageUrl = url?.takeIf { it.isNotBlank() } ?: state.currentPageUrl
            )
        }
    }

    fun verifyProctorPin(enteredPin: String): Boolean {
        return enteredPin == _uiState.value.settings.proctorPin
    }

    fun finishExamSession() {
        timerJob?.cancel()
        val state = _uiState.value
        val summary = ExamSessionSummary(
            examTitle = state.currentPageTitle.ifBlank { state.activeExamHost },
            examUrl = if (state.isSimulationMode) "Mode Simulasi Lokal" else state.activeExamUrl,
            studentName = state.studentNameInput.ifBlank { "Peserta Ujian" },
            startedAt = sessionStartTimestamp.ifBlank { formatNow() },
            endedAt = formatNow(),
            elapsedSeconds = state.elapsedSeconds,
            totalViolations = state.highSeverityViolations,
            events = state.securityEvents
        )
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.SessionSummary,
                violationOverlayVisible = false,
                lockTaskStatus = LockTaskStatus.NONE,
                lastSessionSummary = summary
            )
        }
    }

    fun navigateToHome() {
        timerJob?.cancel()
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.Home,
                violationOverlayVisible = false
            )
        }
    }

    fun navigateToSettings() {
        _uiState.update { it.copy(currentScreen = AppScreen.ProctorSettings) }
    }

    fun updateSettings(transform: (SecuritySettings) -> SecuritySettings) {
        val updated = transform(_uiState.value.settings)
        _uiState.update { it.copy(settings = updated) }
        viewModelScope.launch {
            repository.updateSettings(updated)
        }
    }

    fun isUrlAllowedInExam(targetUrl: String): Boolean {
        val state = _uiState.value
        val uri = try {
            Uri.parse(targetUrl)
        } catch (_: Exception) {
            return false
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
        if (scheme != "http" && scheme != "https") {
            return false
        }
        if (!state.settings.lockExamDomain) {
            return true
        }
        val targetHost = uri.host?.lowercase(Locale.ROOT) ?: return false
        val allowedHost = state.activeExamHost
        if (allowedHost.isBlank()) return true

        // Allow exact domain, subdomains of the exam portal, and Google Forms/Auth SSO when using Google Forms
        if (targetHost == allowedHost || targetHost.endsWith(".$allowedHost")) {
            return true
        }
        if (allowedHost.endsWith("google.com") &&
            (targetHost.endsWith("google.com") || targetHost.endsWith("gstatic.com") || targetHost.endsWith("googleusercontent.com"))
        ) {
            return true
        }
        return false
    }

    private fun recordSecurityEvent(
        type: ViolationType,
        detail: String,
        triggerOverlay: Boolean
    ) {
        val nowMs = System.currentTimeMillis()
        if (lastEventType == type && (nowMs - lastEventTimeMs) < 1500L) {
            if (triggerOverlay) {
                _uiState.update {
                    it.copy(
                        violationOverlayVisible = true,
                        latestViolationMessage = detail
                    )
                }
            }
            return
        }
        lastEventTimeMs = nowMs
        lastEventType = type
        eventCounter += 1

        val newEvent = SecurityEvent(
            id = eventCounter,
            timestamp = formatNow(),
            type = type,
            detail = detail
        )
        _uiState.update { state ->
            val updatedEvents = listOf(newEvent) + state.securityEvents
            val highCount = updatedEvents.count { it.type.severityHigh }
            state.copy(
                securityEvents = updatedEvents,
                highSeverityViolations = highCount,
                violationOverlayVisible = if (triggerOverlay) true else state.violationOverlayVisible,
                latestViolationMessage = if (triggerOverlay) detail else state.latestViolationMessage
            )
        }
    }

    private fun showTransientBanner(message: String) {
        bannerJob?.cancel()
        _uiState.update { it.copy(transientBannerMessage = message) }
        bannerJob = viewModelScope.launch {
            delay(3200L)
            _uiState.update { it.copy(transientBannerMessage = null) }
        }
    }

    private fun normalizeAndValidateUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val uri = try {
            Uri.parse(withScheme)
        } catch (_: Exception) {
            return null
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        val host = uri.host
        if ((scheme != "http" && scheme != "https") || host.isNullOrBlank()) {
            return null
        }
        // Must contain a dot (domain or IP) or be localhost
        if (!host.contains(".") && !host.equals("localhost", ignoreCase = true)) {
            return null
        }
        return withScheme
    }

    private fun formatNow(): String = timeFormat.format(Date())

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
