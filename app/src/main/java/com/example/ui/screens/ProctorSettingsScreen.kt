package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.SecuritySettings
import com.example.ui.components.ChangeProctorPinDialog
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProctorSettingsScreen(
    settings: SecuritySettings,
    onUpdateSettings: ((SecuritySettings) -> SecuritySettings) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var showChangePinDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Section 1: Kiosk & Navigation Lock
                item {
                    SettingsSectionCard(
                        icon = Icons.Filled.Lock,
                        title = stringResource(R.string.settings_section_kiosk)
                    ) {
                        SettingSwitchRow(
                            title = "Kunci Layar Otomatis (Screen Pinning)",
                            subtitle = "Mengunci aplikasi agar peserta tidak bisa membuka aplikasi lain atau tombol Home/Recents.",
                            checked = settings.enableScreenPinning,
                            testTag = "switch_screen_pinning",
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(enableScreenPinning = enabled) }
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingSwitchRow(
                            title = "Nonaktifkan Tombol Navigasi Sistem",
                            subtitle = "Menyembunyikan bilah navigasi & status bar (mode layar penuh imersif) serta memblokir tombol Kembali.",
                            checked = settings.hideSystemNavigation,
                            testTag = "switch_hide_nav",
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(hideSystemNavigation = enabled) }
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingSwitchRow(
                            title = "Blokir Screenshot & Rekam Layar",
                            subtitle = "Mengaktifkan FLAG_SECURE untuk mencegah tangkapan layar dan perekaman soal ujian.",
                            checked = settings.blockScreenshots,
                            testTag = "switch_block_screenshots",
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(blockScreenshots = enabled) }
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingSwitchRow(
                            title = "Layar Tetap Menyala",
                            subtitle = "Mencegah layar perangkat mati otomatis saat peserta sedang membaca soal.",
                            checked = settings.keepScreenOn,
                            testTag = "switch_keep_screen_on",
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(keepScreenOn = enabled) }
                            }
                        )
                    }
                }

                // Section 2: Browser Restrictions
                item {
                    SettingsSectionCard(
                        icon = Icons.Filled.Security,
                        title = stringResource(R.string.settings_section_browser)
                    ) {
                        SettingSwitchRow(
                            title = "Kunci Domain Ujian",
                            subtitle = "Memblokir tautan keluar agar peserta hanya bisa mengakses situs ujian yang ditentukan.",
                            checked = settings.lockExamDomain,
                            testTag = "switch_lock_domain",
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(lockExamDomain = enabled) }
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingSwitchRow(
                            title = "Blokir Salin-Tempel (Copy-Paste)",
                            subtitle = "Menonaktifkan klik tahan dan penyalinan teks soal di dalam halaman ujian.",
                            checked = settings.blockCopyPaste,
                            testTag = "switch_block_copy",
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(blockCopyPaste = enabled) }
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingSwitchRow(
                            title = "Izinkan Kembali Antar Halaman Ujian",
                            subtitle = "Jika nonaktif, tombol Kembali diblokir total bahkan di dalam portal ujian.",
                            checked = settings.allowInPageBack,
                            testTag = "switch_allow_in_page_back",
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(allowInPageBack = enabled) }
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingSwitchRow(
                            title = "Hapus Cache & Cookie Saat Keluar",
                            subtitle = "Membersihkan riwayat sesi login dan data formulir secara otomatis setelah ujian selesai.",
                            checked = settings.clearCacheOnExit,
                            testTag = "switch_clear_cache",
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(clearCacheOnExit = enabled) }
                            }
                        )
                    }
                }

                // Section 3: Alerts & Timer
                item {
                    SettingsSectionCard(
                        icon = Icons.Filled.NotificationsActive,
                        title = stringResource(R.string.settings_section_alert)
                    ) {
                        SettingSwitchRow(
                            title = "Alarm & Getar Pelanggaran",
                            subtitle = "Membunyikan sinyal peringatan dan getaran saat peserta mencoba keluar dari kunci layar.",
                            checked = settings.alertSoundAndVibrate,
                            testTag = "switch_alert_sound",
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(alertSoundAndVibrate = enabled) }
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingSwitchRow(
                            title = "Tampilkan Hitung Mundur Timer",
                            subtitle = "Menampilkan sisa waktu pengerjaan ujian pada bilah keamanan atas.",
                            checked = settings.enableTimer,
                            testTag = "switch_enable_timer",
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(enableTimer = enabled) }
                            }
                        )

                        if (settings.enableTimer) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Timer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Durasi Ujian (${settings.examDurationMinutes} menit)",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(15, 30, 45, 60, 90, 120).forEach { minutes ->
                                    FilterChip(
                                        selected = settings.examDurationMinutes == minutes,
                                        onClick = {
                                            onUpdateSettings { it.copy(examDurationMinutes = minutes) }
                                        },
                                        label = { Text("$minutes mnt") }
                                    )
                                }
                            }
                        }
                    }
                }

                // Section 4: Proctor PIN Management
                item {
                    SettingsSectionCard(
                        icon = Icons.Filled.Key,
                        title = stringResource(R.string.settings_section_pin)
                    ) {
                        SettingSwitchRow(
                            title = "Kunci Menu Pengaturan dengan PIN",
                            subtitle = "Meminta PIN Pengawas sebelum membuka halaman pengaturan ini.",
                            checked = settings.requirePinForSettings,
                            testTag = "switch_pin_for_settings",
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(requirePinForSettings = enabled) }
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = { showChangePinDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("change_pin_button"),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Ubah 6-Digit PIN Pengawas")
                        }
                    }
                }
            }
        }
    }

    if (showChangePinDialog) {
        ChangeProctorPinDialog(
            currentPin = settings.proctorPin,
            onSaveNewPin = { newPin ->
                onUpdateSettings { it.copy(proctorPin = newPin) }
                scope.launch {
                    snackbarHostState.showSnackbar("PIN Pengawas berhasil diperbarui")
                }
            },
            onDismiss = { showChangePinDialog = false }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            content()
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
