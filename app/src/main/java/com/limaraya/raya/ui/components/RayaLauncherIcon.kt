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
import com.limaraya.raya.data.t

internal enum class LauncherIconCategory {
    Chromatic, Monochrome, Midnight, Colorful;

    val label: String get() = when (this) {
        Chromatic -> t("Chromatic background", "Latar berwarna")
        Monochrome -> t("White monochrome", "Monokrom putih")
        Midnight -> t("Midnight multicolor", "Warna-warni gelap")
        Colorful -> t("White multicolor", "Warna-warni putih")
    }
}

internal enum class RayaLauncherIcon(
    private val componentSuffix: String,
    val foreground: Int,
    val background: Int,
    val category: LauncherIconCategory,
    private val editionName: String,
) {
    // BEGIN GENERATED ICONS
    Blue("Blue", R.drawable.ic_launcher_foreground, R.drawable.ic_launcher_background, LauncherIconCategory.Chromatic, "Artistic Blue"),
    ChromaticLavender("ChromaticLavender", R.drawable.ic_launcher_chromatic_lavender_foreground, R.drawable.ic_launcher_chromatic_lavender_background, LauncherIconCategory.Chromatic, "Lavender"),
    ChromaticSakura("ChromaticSakura", R.drawable.ic_launcher_chromatic_sakura_foreground, R.drawable.ic_launcher_chromatic_sakura_background, LauncherIconCategory.Chromatic, "Sakura"),
    ChromaticOcean("ChromaticOcean", R.drawable.ic_launcher_chromatic_ocean_foreground, R.drawable.ic_launcher_chromatic_ocean_background, LauncherIconCategory.Chromatic, "Ocean"),
    ChromaticAomori("ChromaticAomori", R.drawable.ic_launcher_chromatic_aomori_foreground, R.drawable.ic_launcher_chromatic_aomori_background, LauncherIconCategory.Chromatic, "Aomori"),
    ChromaticSunset("ChromaticSunset", R.drawable.ic_launcher_chromatic_sunset_foreground, R.drawable.ic_launcher_chromatic_sunset_background, LauncherIconCategory.Chromatic, "Sunset"),
    ChromaticInk("ChromaticInk", R.drawable.ic_launcher_chromatic_ink_foreground, R.drawable.ic_launcher_chromatic_ink_background, LauncherIconCategory.Chromatic, "Ink"),
    ChromaticSky("ChromaticSky", R.drawable.ic_launcher_chromatic_sky_foreground, R.drawable.ic_launcher_chromatic_sky_background, LauncherIconCategory.Chromatic, "Sky"),
    ChromaticIvory("ChromaticIvory", R.drawable.ic_launcher_chromatic_ivory_foreground, R.drawable.ic_launcher_chromatic_ivory_background, LauncherIconCategory.Chromatic, "Ivory"),
    MonoBlue("MonoBlue", R.drawable.ic_launcher_mono_blue_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Monochrome, "Artistic Blue"),
    Spectrum("Spectrum", R.drawable.ic_launcher_spectrum_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Monochrome, "Lavender"),
    Nebula("Nebula", R.drawable.ic_launcher_nebula_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Monochrome, "Sakura"),
    Aurora("Aurora", R.drawable.ic_launcher_aurora_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Monochrome, "Ocean"),
    MonoAomori("MonoAomori", R.drawable.ic_launcher_mono_aomori_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Monochrome, "Aomori"),
    Coral("Coral", R.drawable.ic_launcher_coral_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Monochrome, "Sunset"),
    Ink("Ink", R.drawable.ic_launcher_ink_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Monochrome, "Ink"),
    Eclipse("Eclipse", R.drawable.ic_launcher_eclipse_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Monochrome, "Sky"),
    Gold("Gold", R.drawable.ic_launcher_gold_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Monochrome, "Ivory"),
    Midnight("Midnight", R.drawable.ic_launcher_midnight_foreground, R.drawable.ic_launcher_midnight_background, LauncherIconCategory.Midnight, "01"),
    NightColor02("NightColor02", R.drawable.ic_launcher_night_color02_foreground, R.drawable.ic_launcher_midnight_background, LauncherIconCategory.Midnight, "02"),
    NightColor03("NightColor03", R.drawable.ic_launcher_night_color03_foreground, R.drawable.ic_launcher_midnight_background, LauncherIconCategory.Midnight, "03"),
    NightColor04("NightColor04", R.drawable.ic_launcher_night_color04_foreground, R.drawable.ic_launcher_midnight_background, LauncherIconCategory.Midnight, "04"),
    NightColor05("NightColor05", R.drawable.ic_launcher_night_color05_foreground, R.drawable.ic_launcher_midnight_background, LauncherIconCategory.Midnight, "05"),
    NightColor06("NightColor06", R.drawable.ic_launcher_night_color06_foreground, R.drawable.ic_launcher_midnight_background, LauncherIconCategory.Midnight, "06"),
    NightColor07("NightColor07", R.drawable.ic_launcher_night_color07_foreground, R.drawable.ic_launcher_midnight_background, LauncherIconCategory.Midnight, "07"),
    NightColor08("NightColor08", R.drawable.ic_launcher_night_color08_foreground, R.drawable.ic_launcher_midnight_background, LauncherIconCategory.Midnight, "08"),
    Color09("Color09", R.drawable.ic_launcher_color09_foreground, R.drawable.ic_launcher_midnight_background, LauncherIconCategory.Midnight, "09"),
    Color01("Color01", R.drawable.ic_launcher_color01_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Colorful, "01"),
    Color02("Color02", R.drawable.ic_launcher_color02_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Colorful, "02"),
    Color03("Color03", R.drawable.ic_launcher_color03_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Colorful, "03"),
    Color04("Color04", R.drawable.ic_launcher_color04_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Colorful, "04"),
    Color05("Color05", R.drawable.ic_launcher_color05_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Colorful, "05"),
    Color06("Color06", R.drawable.ic_launcher_color06_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Colorful, "06"),
    Color07("Color07", R.drawable.ic_launcher_color07_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Colorful, "07"),
    Color08("Color08", R.drawable.ic_launcher_color08_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Colorful, "08"),
    WhiteColor09("WhiteColor09", R.drawable.ic_launcher_white_color09_foreground, R.drawable.ic_launcher_porcelain_background, LauncherIconCategory.Colorful, "09");
    // END GENERATED ICONS

    val label: String
        get() = when (category) {
            LauncherIconCategory.Midnight, LauncherIconCategory.Colorful -> t("Color $editionName", "Warna $editionName")
            else -> editionName
        }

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
        val previous = runCatching { current(context) }.getOrDefault(Blue)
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
            restoreLegacySelection(context, previous)
            false
        } catch (_: SecurityException) {
            restoreLegacySelection(context, previous)
            false
        }
    }

    private fun restoreLegacySelection(context: Context, previous: RayaLauncherIcon) {
        // API 33+ is atomic. On 30–32 keep a valid entry available even if
        // one vendor-specific operation failed midway through the switch.
        if (Build.VERSION.SDK_INT >= 33) return
        val pm = context.packageManager
        val flags = PackageManager.DONT_KILL_APP
        val recovered = runCatching {
            pm.setComponentEnabledSetting(previous.component(context), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, flags)
        }.isSuccess
        if (!recovered) return
        entries.filterNot { it == previous }.forEach {
            runCatching { pm.setComponentEnabledSetting(it.component(context), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, flags) }
        }
    }

    companion object {
        // PackageManager stores explicit alias states across process restarts
        // and in-place updates; no theme or DataStore setting is coupled here.
        fun current(context: Context) = runCatching {
            entries.firstOrNull { it.enabled(context) } ?: Blue
        }.getOrDefault(Blue)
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
