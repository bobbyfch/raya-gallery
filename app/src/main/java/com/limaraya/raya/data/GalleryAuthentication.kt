package com.limaraya.raya.data

import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal

enum class GalleryLockMethod { LegacyVaultPin, RayaPin, Device }

internal fun Context.hasDeviceScreenLock(): Boolean =
    getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

internal fun authenticateGalleryDevice(
    context: Context,
    signal: CancellationSignal,
    onSuccess: () -> Unit,
    onError: (CharSequence) -> Unit,
) {
    if (!context.hasDeviceScreenLock()) {
        onError(t("Set a device screen lock first.", "Atur kunci layar perangkat dulu."))
        return
    }
    runCatching {
        BiometricPrompt.Builder(context)
            .setTitle(t("Unlock Raya", "Buka kunci Raya"))
            .setConfirmationRequired(false)
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            )
            .build()
            .authenticate(signal, context.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    if (!signal.isCanceled) onSuccess()
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (!signal.isCanceled) onError(errString)
                }
            })
    }.onFailure { onError(t("Device authentication is unavailable.", "Autentikasi perangkat tidak tersedia.")) }
}
