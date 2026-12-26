package com.limaraya.raya.ui.components

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.AccentMode
import com.limaraya.raya.data.AvatarMode
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.data.OnboardingStore
import com.limaraya.raya.data.RayaPersona
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.theme.LocalMotionMode

internal enum class PermissionChip { Required, Optional, Granted, Skipped }

/**
 * Sambutan dua langkah. Langkah 1 avatar + warna tema: dua keputusan
 * ringan satu layar tanpa tab, seksi Orang/Pet/Tumbuhan/Punyamu sendiri
 * dengan bahasa yang sama seperti dialog Avatar, warna mengikuti saran
 * avatar sampai pengguna memilih warna sendiri.
 * Langkah 2 ledger izin: media wajib dan memblokir; lokasi foto dan
 * notifikasi opsional, diterangkan, diminta sendiri-sendiri sesudah media
 * diizinkan, dan bisa dilewati. Pengguna lama yang aksesnya dicabut
 * langsung ke langkah 2, tidak dipaksa memilih avatar lagi.
 */
@Composable
internal fun RayaWelcomeScreen(
    mediaGranted: Boolean,
    mediaLimited: Boolean,
    locationGranted: Boolean,
    notificationGranted: Boolean,
    askedMediaOnce: Boolean,
    revokedGate: Boolean,
    persona: RayaPersona,
    avatarMode: AvatarMode,
    themeColor: AccentMode,
    hapticsEnabled: Boolean,
    hapticIntensity: Int,
    onPersonaPreview: (RayaPersona) -> Unit,
    onAvatarMode: (AvatarMode) -> Unit,
    onThemeColorPick: (AccentMode) -> Unit,
    onPersonaConfirm: () -> Unit,
    onRequestMedia: () -> Unit,
    onRequestLocation: () -> Unit,
    onRequestNotification: () -> Unit,
    onOpenSettings: () -> Unit,
    onStart: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    // Opsional yang sudah dilewati tetap tercatat sesudah proses mati,
    // bukan hanya rotasi: tidak ditanya ulang sebagai belum pernah.
    var askedLocation by rememberSaveable {
        mutableStateOf(OnboardingStore.flag(context, OnboardingStore.KEY_ASKED_LOCATION))
    }
    val motionMode = LocalMotionMode.current
    val enterMotion = motionMode == MotionMode.Penuh
    var entered by rememberSaveable { mutableStateOf(!enterMotion) }
    LaunchedEffect(Unit) { entered = true }
    val enterAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "welcomeEnterAlpha",
    )
    val enterShift by animateFloatAsState(
        targetValue = if (entered) 0f else 18f,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "welcomeEnterShift",
    )
    var askedNotification by rememberSaveable {
        mutableStateOf(OnboardingStore.flag(context, OnboardingStore.KEY_ASKED_NOTIFICATION))
    }
    var step by rememberSaveable(revokedGate) { mutableIntStateOf(if (revokedGate) 2 else 1) }
    // Back sistem di langkah izin kembali ke avatar, bukan keluar aplikasi.
    BackHandler(enabled = step == 2 && !revokedGate) { step = 1 }
    Column(
        Modifier
            .graphicsLayer {
                alpha = enterAlpha
                translationY = enterShift
            }
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!revokedGate) WelcomeStepIndicator(step)
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val forward = targetState > initialState
                when (motionMode) {
                    MotionMode.Penuh -> (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) {
                        if (forward) it / 3 else -it / 3
                    } + fadeIn(tween(320))) togetherWith
                        (slideOutHorizontally(tween(320, easing = FastOutSlowInEasing)) {
                            if (forward) -it / 3 else it / 3
                        } + fadeOut(tween(320)))
                    MotionMode.Ringan -> fadeIn(tween(180)) togetherWith fadeOut(tween(180))
                    MotionMode.Mati -> fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                }
            },
            label = "welcomeStep",
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { currentStep ->
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 28.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
          if (currentStep == 1) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    t("Choose your avatar", "Pilih avatarmu"),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    t("Person, pet, plant, or your own. Change anytime in Settings.",
                        "Orang, pet, tumbuhan, atau punyamu sendiri. Bisa diganti kapan pun di Pengaturan."),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                )
                Box(
                    Modifier.size(124.dp).clip(CircleShape)
                        .border(3.dp, personaRingColor(persona), CircleShape)
                        .padding(6.dp),
                    contentAlignment = Alignment.Center,
                ) { PersonaAvatarCircle(persona, 112.dp, avatarMode) }
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(persona.label, style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(
                        if (persona == RayaPersona.You)
                            t("Your own photo and name", "Foto dan namamu sendiri")
                        else avatarMode.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant, maxLines = 1,
                    )
                }
                // Satu halaman tanpa tab, bahasa yang sama dengan dialog
                // Avatar: seksi Orang, Pet, Tumbuhan, Punyamu sendiri.
                AvatarPickerSections(
                    selectedPersona = persona,
                    selectedMode = avatarMode,
                    hapticsEnabled = hapticsEnabled,
                    hapticIntensity = hapticIntensity,
                    onPick = { picked, mode ->
                        if (picked != RayaPersona.You) onAvatarMode(mode)
                        onPersonaPreview(picked)
                    },
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        t("Theme color", "Warna tema"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    ThemeColorPicker(selected = themeColor, onPick = onThemeColorPick)
                }
            }
          } else {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                RayaLauncherArtwork(RayaLauncherIcon.Blue, Modifier.size(72.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Raya Gallery",
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (revokedGate) t(
                            "Photo and video access was turned off. Allow it again to browse your gallery. Your files are unchanged.",
                            "Akses foto dan video dimatikan. Izinkan lagi untuk melihat galerimu. Berkasmu tidak berubah.",
                        ) else t(
                            "A gallery that stays on your phone. No account, no cloud: your photos are grouped and kept here.",
                            "Galeri yang tinggal di HP kamu. Tanpa akun, tanpa cloud: fotomu dikelompokkan dan disimpan di sini.",
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                PermissionLedgerRow(
                    title = t("Photos & videos", "Foto & video"),
                    chip = when {
                        mediaGranted -> PermissionChip.Granted
                        else -> PermissionChip.Required
                    },
                    description = when {
                        mediaLimited -> t(
                            "Only the items you picked are visible. You can widen this later in Raya.",
                            "Hanya yang kamu pilih yang terlihat. Bisa diperluas nanti di Raya.",
                        )
                        Build.VERSION.SDK_INT >= 34 -> t(
                            "To show and organize your gallery. You can allow everything or only the items you pick. Without this, Raya cannot continue.",
                            "Untuk menampilkan dan merapikan galerimu. Boleh semua, boleh hanya yang kamu pilih. Tanpa ini, Raya tidak bisa lanjut.",
                        )
                        else -> t(
                            "To show and organize media on this device. Without this, Raya cannot continue.",
                            "Untuk menampilkan dan merapikan media di perangkat ini. Tanpa ini, Raya tidak bisa lanjut.",
                        )
                    },
                    actionLabel = null,
                    actionEnabled = false,
                    onAction = {},
                )
                PermissionLedgerRow(
                    title = t("Photo location", "Lokasi foto"),
                    chip = when {
                        locationGranted -> PermissionChip.Granted
                        askedLocation -> PermissionChip.Skipped
                        else -> PermissionChip.Optional
                    },
                    description = t(
                        "Reads the GPS saved inside a photo for its location info, which can open in your maps app. Never your current location. Decline and only location details stay empty.",
                        "Membaca GPS yang tersimpan di dalam foto untuk info lokasinya, yang bisa dibuka di aplikasi peta kamu. Bukan lokasi kamu sekarang. Ditolak pun hanya detail lokasi yang kosong.",
                    ),
                    actionLabel = if (locationGranted) null
                        else t("Allow", "Izinkan"),
                    actionEnabled = mediaGranted,
                    onAction = {
                        askedLocation = true
                        OnboardingStore.setFlag(context, OnboardingStore.KEY_ASKED_LOCATION, true)
                        onRequestLocation()
                    },
                )
                if (Build.VERSION.SDK_INT >= 33) {
                    PermissionLedgerRow(
                        title = t("Notifications", "Notifikasi"),
                        chip = when {
                            notificationGranted -> PermissionChip.Granted
                            askedNotification -> PermissionChip.Skipped
                            else -> PermissionChip.Optional
                        },
                        description = t(
                            "Quiet progress for automatic grouping and long file operations, plus a note when an update is ready. Decline and Raya simply stays silent.",
                            "Progres senyap pengelompokan otomatis dan operasi berkas lama, plus kabar saat pembaruan tersedia. Ditolak pun Raya tinggal diam.",
                        ),
                        actionLabel = if (notificationGranted) null
                            else t("Allow", "Izinkan"),
                        actionEnabled = mediaGranted,
                        onAction = {
                            askedNotification = true
                            OnboardingStore.setFlag(
                                context, OnboardingStore.KEY_ASKED_NOTIFICATION, true)
                            onRequestNotification()
                        },
                    )
                }
            }
            if (!mediaGranted && askedMediaOnce) {
                Text(
                    t(
                        "Still no access. If Android no longer asks, allow Photos and videos for Raya in app settings, then come back.",
                        "Akses belum diberikan. Kalau Android tidak bertanya lagi, izinkan Foto dan video untuk Raya di pengaturan aplikasi, lalu kembali ke sini.",
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
          }
        }
        Column(
            Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (currentStep == 1) {
                Button(
                    onClick = { onPersonaConfirm(); step = 2 },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Text(t("Continue", "Lanjut"))
                }
            } else if (mediaGranted) {
                Button(
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Text(t("Start", "Mulai"))
                }
            } else {
                Button(
                    onClick = onRequestMedia,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Text(t("Allow photos & videos", "Izinkan foto & video"))
                }
                if (askedMediaOnce) {
                    TextButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text(t("Open app settings", "Buka pengaturan aplikasi"))
                    }
                }
            }
            if (currentStep == 2 && !revokedGate) {
                TextButton(
                    onClick = { step = 1 },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(t("Back to avatar", "Kembali ke avatar"))
                }
            }
        }
        }
        }
    }
}

/** Indikator langkah: dua bunga kecil, yang aktif penuh warna tema. */
@Composable
private fun WelcomeStepIndicator(step: Int) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.padding(top = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            t("Step $step of 2", "Langkah $step dari 2"),
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        for (index in 1..2) {
            Box(
                Modifier.size(if (index == step) 26.dp else 20.dp).clip(CircleShape)
                    .background(
                        if (index == step) colors.primaryContainer else colors.surfaceVariant)
                    .border(1.dp, colors.outlineVariant, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                FlowerMotif(
                    Modifier.size(if (index == step) 15.dp else 12.dp),
                    color = if (index == step) colors.primary else colors.onSurfaceVariant,
                    alpha = if (index == step) 1f else 0.55f,
                )
            }
        }
    }
}

@Composable
private fun PermissionLedgerRow(
    title: String,
    chip: PermissionChip,
    description: String,
    actionLabel: String?,
    actionEnabled: Boolean,
    onAction: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            PermissionStatusChip(chip)
            if (actionLabel != null) {
                TextButton(
                    onClick = onAction,
                    enabled = actionEnabled,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(actionLabel)
                }
            }
        }
        Text(
            description,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun PermissionStatusChip(chip: PermissionChip) {
    val colors = MaterialTheme.colorScheme
    val (label, container, content) = when (chip) {
        PermissionChip.Required -> Triple(
            t("Required", "Wajib"), colors.primaryContainer, colors.onPrimaryContainer)
        PermissionChip.Optional -> Triple(
            t("Optional", "Opsional"), colors.surfaceVariant, colors.onSurfaceVariant)
        PermissionChip.Granted -> Triple(
            t("Allowed", "Diizinkan"), colors.secondaryContainer, colors.onSecondaryContainer)
        PermissionChip.Skipped -> Triple(
            t("Skipped", "Dilewati"), colors.surfaceVariant, colors.onSurfaceVariant)
    }
    Surface(color = container, shape = RoundedCornerShape(50)) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            color = content,
        )
    }
}
