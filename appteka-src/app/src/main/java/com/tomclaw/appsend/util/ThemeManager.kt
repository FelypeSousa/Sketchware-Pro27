package com.tomclaw.appsend.util

import android.app.Activity
import android.app.Application
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatDelegate
import androidx.preference.PreferenceManager
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.DynamicColorsOptions
import com.tomclaw.appsend.R

class ThemeManager(private val app: Application) : Application.ActivityLifecycleCallbacks {

    private val prefs = PreferenceManager.getDefaultSharedPreferences(app)
    private val activityFingerprints = HashMap<Activity, Long>()

    fun init() {
        runCatching { migrateToForgeOfficialTheme() }
        runCatching { migrateOldThemePreference() }
        runCatching { migrateThemeToFollowSystem() }
        runCatching { applyNightMode() }
        app.registerActivityLifecycleCallbacks(this)
    }

    fun isDynamicColorsEnabled(): Boolean {
        val key = app.getString(R.string.pref_dynamic_colors)
        return prefs.getBoolean(key, false)
    }

    fun getSeedColor(): Int = prefs.getInt(KEY_SEED_COLOR, DEFAULT_SEED_COLOR)

    fun setSeedColor(color: Int) {
        prefs.edit().putInt(KEY_SEED_COLOR, color).apply()
    }

    fun applyNightMode() {
        val modeKey = app.getString(R.string.pref_theme_mode)
        val defaultMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        } else {
            AppCompatDelegate.MODE_NIGHT_AUTO_BATTERY
        }
        var mode = prefs.getInt(modeKey, defaultMode)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
            && mode == AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        ) {
            mode = AppCompatDelegate.MODE_NIGHT_AUTO_BATTERY
        }
        AppCompatDelegate.setDefaultNightMode(mode)
    }

    /**
     * One-time move to the official Forge light-orange / dark-orange
     * theme: wallpaper dynamic colors used to be on by default and
     * tinted the orange away. The Settings switches stay available,
     * so anyone can turn dynamic colors or a seed color back on.
     */
    private fun migrateToForgeOfficialTheme() {
        if (!prefs.getBoolean(KEY_FORGE_OFFICIAL_THEME, false)) {
            val dynamicKey = app.getString(R.string.pref_dynamic_colors)
            prefs.edit()
                .putBoolean(dynamicKey, false)
                .putBoolean(KEY_FORGE_OFFICIAL_THEME, true)
                .apply()
        }
    }

    /**
     * One-time reset to the official behaviour: light-orange / dark-orange
     * following the phone. A forced dark value carried over from the old
     * dark toggle kept the whole app (details included) dark even with
     * the phone in light theme, and tapping "Claro" appeared to do
     * nothing. The Settings selector stays available afterwards, so a
     * manual Claro/Escuro choice made from now on is kept.
     */
    private fun migrateThemeToFollowSystem() {
        if (!prefs.getBoolean(KEY_THEME_FOLLOW_SYSTEM_V2, false)) {
            val modeKey = app.getString(R.string.pref_theme_mode)
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            } else {
                AppCompatDelegate.MODE_NIGHT_AUTO_BATTERY
            }
            prefs.edit()
                .putInt(modeKey, mode)
                .putBoolean(KEY_THEME_FOLLOW_SYSTEM_V2, true)
                .commit()
        }
    }

    private fun migrateOldThemePreference() {
        val oldKey = app.getString(R.string.pref_dark_theme)
        val modeKey = app.getString(R.string.pref_theme_mode)
        if (prefs.contains(oldKey)) {
            val dark = prefs.getBoolean(oldKey, false)
            val mode =
                if (dark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            prefs.edit().putInt(modeKey, mode).remove(oldKey).apply()
        }
    }

    private fun isSystemDynamicColors(): Boolean {
        return isDynamicColorsEnabled() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    }

    private fun shouldApplyDynamicColors(): Boolean {
        if (isSystemDynamicColors()) return true
        return getSeedColor() != DEFAULT_SEED_COLOR
    }

    private fun buildDynamicColorsOptions(): DynamicColorsOptions {
        return if (isSystemDynamicColors()) {
            DynamicColorsOptions.Builder().build()
        } else {
            DynamicColorsOptions.Builder()
                .setContentBasedSource(getSeedColor())
                .build()
        }
    }

    private fun getColorsFingerprint(): Long {
        val dynamic = if (isSystemDynamicColors()) 1L else 0L
        val seed = getSeedColor().toLong() and 0xFFFFFFFFL
        return (dynamic shl 32) or seed
    }

    fun isSeedColorSupported(): Boolean = DynamicColors.isDynamicColorAvailable()

    override fun onActivityPreCreated(activity: Activity, savedInstanceState: Bundle?) {
        // DynamicColors / theme overlays must never keep an activity
        // from opening (OEM builds such as Realme/ColorOS differ):
        // on any failure fall back to the plain Forge overlay, and
        // if even that fails, open with the base theme untouched.
        runCatching {
            if (shouldApplyDynamicColors() && DynamicColors.isDynamicColorAvailable()) {
                DynamicColors.applyToActivityIfAvailable(activity, buildDynamicColorsOptions())
            } else {
                activity.theme.applyStyle(R.style.DefaultThemeOverlay, true)
            }
        }.onFailure {
            runCatching {
                activity.theme.applyStyle(R.style.DefaultThemeOverlay, true)
            }
        }
        runCatching { activityFingerprints[activity] = getColorsFingerprint() }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
    override fun onActivityStarted(activity: Activity) {}

    override fun onActivityResumed(activity: Activity) {
        runCatching {
            val stored = activityFingerprints[activity]
            val current = getColorsFingerprint()
            if (stored != null && stored != current) {
                // Update first so a recreate can never loop.
                activityFingerprints[activity] = current
                activity.recreate()
            }
        }
    }

    override fun onActivityPaused(activity: Activity) {}
    override fun onActivityStopped(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

    override fun onActivityDestroyed(activity: Activity) {
        activityFingerprints.remove(activity)
    }

    companion object {
        private const val KEY_SEED_COLOR = "seed_color"
        private const val KEY_FORGE_OFFICIAL_THEME = "forge_official_theme_v1"
        private const val KEY_THEME_FOLLOW_SYSTEM_V2 = "forge_theme_follow_system_v2"
        const val DEFAULT_SEED_COLOR = 0xFFF96D00.toInt()
    }
}
