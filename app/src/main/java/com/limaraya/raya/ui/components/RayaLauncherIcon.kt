package com.limaraya.raya.ui.components

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import com.limaraya.raya.R
import com.limaraya.raya.data.AccentMode
import com.limaraya.raya.data.t

internal enum class RayaLauncherIcon(
    private val componentSuffix: String,
    val foreground: Int,
    val background: Int,
    val accent: AccentMode?,
) {
    Blue("Blue", R.drawable.ic_launcher_foreground, R.drawable.ic_launcher_background, AccentMode.Samudra),
    Spectrum("Spectrum", R.drawable.ic_launcher_spectrum_foreground, R.drawable.ic_launcher_background, AccentMode.Anggrek),
    Coral("Coral", R.drawable.ic_launcher_coral_foreground, R.drawable.ic_launcher_background, AccentMode.Senja),
    Aurora("Aurora", R.drawable.ic_launcher_aurora_foreground, R.drawable.ic_launcher_background, AccentMode.Toska),
    Gold("Gold", R.drawable.ic_launcher_gold_foreground, R.drawable.ic_launcher_background, AccentMode.Kunyit),
    Nebula("Nebula", R.drawable.ic_launcher_nebula_foreground, R.drawable.ic_launcher_background, AccentMode.MerahMuda),
    Eclipse("Eclipse", R.drawable.ic_launcher_eclipse_foreground, R.drawable.ic_launcher_background, AccentMode.Indigo),
    Ink("Ink", R.drawable.ic_launcher_ink_foreground, R.drawable.ic_launcher_background, AccentMode.Arang),
    Midnight("Midnight", R.drawable.ic_launcher_midnight_foreground, R.drawable.ic_launcher_midnight_background, AccentMode.BiruMalam),
    Color01("Color01", R.drawable.ic_launcher_color01_foreground, R.drawable.ic_launcher_background, null),
    Color02("Color02", R.drawable.ic_launcher_color02_foreground, R.drawable.ic_launcher_background, null),
    Color03("Color03", R.drawable.ic_launcher_color03_foreground, R.drawable.ic_launcher_background, null),
    Color04("Color04", R.drawable.ic_launcher_color04_foreground, R.drawable.ic_launcher_background, null),
    Color05("Color05", R.drawable.ic_launcher_color05_foreground, R.drawable.ic_launcher_background, null),
    Color06("Color06", R.drawable.ic_launcher_color06_foreground, R.drawable.ic_launcher_background, null),
    Color07("Color07", R.drawable.ic_launcher_color07_foreground, R.drawable.ic_launcher_background, null),
    Color08("Color08", R.drawable.ic_launcher_color08_foreground, R.drawable.ic_launcher_background, null),
    Color09("Color09", R.drawable.ic_launcher_color09_foreground, R.drawable.ic_launcher_color09_background, null);

    val label: String
        get() = accent?.label ?: t("Color ${componentSuffix.takeLast(2)}", "Warna ${componentSuffix.takeLast(2)}")

    private fun component(context: Context) =
        ComponentName(context.packageName, "com.limaraya.raya.RayaLauncher" + componentSuffix)

    private fun enabled(context: Context): Boolean =
        when (context.packageManager.getComponentEnabledSetting(component(context))) {
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> this == Blue
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            else -> false
        }

    fun set(context: Context): Boolean {
        val pm = context.packageManager
        val flags = PackageManager.DONT_KILL_APP
        // Android 11/12 don't have an atomic API; enable first so a switching
        // error never removes the only entry point from the launcher.
        return try {
            if (Build.VERSION.SDK_INT >= 33) {
                pm.setComponentEnabledSettings(entries.map { icon ->
                    PackageManager.ComponentEnabledSetting(
                        icon.component(context),
                        if (icon == this) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                        else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        flags,
                    )
                })
            } else {
                pm.setComponentEnabledSetting(component(context), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, flags)
                entries.filterNot { it == this }.forEach {
                    pm.setComponentEnabledSetting(it.component(context), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, flags)
                }
            }
            entries.singleOrNull { it.enabled(context) } == this
        } catch (_: IllegalArgumentException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    companion object {
        fun current(context: Context) = entries.singleOrNull { it.enabled(context) } ?: Blue
    }
}

@Composable
internal fun RayaLauncherArtwork(icon: RayaLauncherIcon, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(17.dp)) {
        androidx.compose.foundation.layout.Box {
            Image(painterResource(icon.background), contentDescription = null, modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.48f; scaleY = 1.48f })
            Image(painterResource(icon.foreground), contentDescription = null, modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.48f; scaleY = 1.48f })
        }
    }
}
