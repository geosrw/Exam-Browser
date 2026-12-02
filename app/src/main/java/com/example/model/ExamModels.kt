package com.example.model

enum class AppScreen {
    Home,
    ExamBrowser,
    ProctorSettings,
    SessionSummary
}

enum class LockTaskStatus {
    NONE,
    PINNED,
    LOCKED
}

enum class ViolationType(val label: String, val severityHigh: Boolean) {
    LOCK_TASK_EXITED("Kunci layar dilepas (Unpin)", true),
    APP_SWITCH_ATTEMPT("Meninggalkan aplikasi / Fokus hilang", true),
    MULTI_WINDOW_DETECTED("Mode layar belah (Split-Screen) terdeteksi", true),
    EXTERNAL_APP_BLOCKED("Percobaan membuka aplikasi luar diblokir", false),
    DOMAIN_BLOCKED("Akses halaman di luar domain ujian diblokir", false),
    BACK_BUTTON_BLOCKED("Percobaan tombol Kembali sistem diblokir", false),
    NETWORK_DISCONNECTED("Koneksi internet terputus", false),
    NETWORK_RECONNECTED("Koneksi internet kembali tersambung", false)
}

data class SecurityEvent(
    val id: Long,
    val timestamp: String,
    val type: ViolationType,
    val detail: String
)

data class ExamPortal(
    val id: String,
    val name: String,
    val url: String
)

data class SecuritySettings(
    val proctorPin: String = DEFAULT_PROCTOR_PIN,
    val enableScreenPinning: Boolean = true,
    val hideSystemNavigation: Boolean = true,
    val blockScreenshots: Boolean = true,
    val keepScreenOn: Boolean = true,
    val lockExamDomain: Boolean = true,
    val blockCopyPaste: Boolean = true,
    val allowInPageBack: Boolean = false,
    val alertSoundAndVibrate: Boolean = true,
    val clearCacheOnExit: Boolean = true,
    val examDurationMinutes: Int = 60,
    val enableTimer: Boolean = true,
    val requirePinForSettings: Boolean = false
) {
    companion object {
        const val DEFAULT_PROCTOR_PIN = "123456"
    }
}

data class DeviceTelemetry(
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val isOnline: Boolean = true,
    val connectionLabel: String = "Online"
)

data class ExamSessionSummary(
    val examTitle: String,
    val examUrl: String,
    val studentName: String,
    val startedAt: String,
    val endedAt: String,
    val elapsedSeconds: Long,
    val totalViolations: Int,
    val events: List<SecurityEvent>
)

data class ExamUiState(
    val currentScreen: AppScreen = AppScreen.Home,
    val urlInput: String = "",
    val studentNameInput: String = "",
    val urlError: String? = null,
    val settings: SecuritySettings = SecuritySettings(),
    val savedPortals: List<ExamPortal> = emptyList(),
    val activeExamUrl: String = "",
    val activeExamHost: String = "",
    val isSimulationMode: Boolean = false,
    val currentPageTitle: String = "",
    val currentPageUrl: String = "",
    val pageLoadProgress: Int = 0,
    val isPageLoading: Boolean = false,
    val lockTaskStatus: LockTaskStatus = LockTaskStatus.NONE,
    val isInMultiWindow: Boolean = false,
    val violationOverlayVisible: Boolean = false,
    val latestViolationMessage: String = "",
    val securityEvents: List<SecurityEvent> = emptyList(),
    val highSeverityViolations: Int = 0,
    val elapsedSeconds: Long = 0L,
    val remainingSeconds: Long = 3600L,
    val isTimeUp: Boolean = false,
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val transientBannerMessage: String? = null,
    val lastSessionSummary: ExamSessionSummary? = null
)
