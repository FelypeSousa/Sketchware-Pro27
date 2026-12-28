package com.tomclaw.appsend.util

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Global visual-scale guard for phones with very large system font /
 * display size.
 *
 * A real user photo (Russian, dark theme) showed the whole store
 * exaggerated: the title ellipsized to "Apptek...", the Publish button
 * clipped its own text, app names cut after a few letters and cards /
 * buttons rendered giant. Layout tweaks alone (test.34) cannot fix
 * that, because the root cause is the configuration the system hands
 * the app: a large fontScale inflates every sp, and a large display
 * size inflates densityDpi, shrinking the width available in dp.
 *
 * This guard normalizes both, once, for every activity:
 *  - fontScale is capped at [MAX_FONT_SCALE], so text stays readable
 *    (basic accessibility preserved) without exploding the layout;
 *  - when the device reports a smallest width below [MIN_WIDTH_DP]
 *    (display size turned up), densityDpi is scaled down just enough
 *    to give the layout [MIN_WIDTH_DP] of width, like a normal phone.
 *
 * Devices already in the normal range (e.g. the owner's Samsung,
 * ~412dp wide, fontScale 1.0) are left completely untouched.
 */
object ForgeScale {

    /** Largest font scale the layout is designed to absorb. */
    const val MAX_FONT_SCALE = 1.15f

    /** Width in dp the layout needs to breathe like on a normal phone. */
    const val MIN_WIDTH_DP = 360

    /** Never shrink density below this factor, even on tiny screens. */
    const val MIN_DENSITY_FACTOR = 0.70f

    fun clampedFontScale(fontScale: Float): Float =
        if (fontScale > MAX_FONT_SCALE) MAX_FONT_SCALE else fontScale

    /**
     * Factor to multiply densityDpi by. 1.0 means "leave it alone":
     * normal phones, tablets, split-screen windows (smallest width
     * stays large) and undefined configurations are untouched.
     */
    fun densityFactor(smallestScreenWidthDp: Int, densityDpi: Int): Float {
        if (densityDpi <= 0) return 1.0f
        if (smallestScreenWidthDp <= 0 ||
            smallestScreenWidthDp == Configuration.SMALLEST_SCREEN_WIDTH_DP_UNDEFINED
        ) {
            return 1.0f
        }
        if (smallestScreenWidthDp >= MIN_WIDTH_DP) return 1.0f
        val factor = smallestScreenWidthDp.toFloat() / MIN_WIDTH_DP.toFloat()
        return max(MIN_DENSITY_FACTOR, min(1.0f, factor))
    }

    /** Returns a normalized copy, or null when nothing needs fixing. */
    fun normalizedConfiguration(base: Configuration): Configuration? {
        val fontScale = clampedFontScale(base.fontScale)
        val factor = densityFactor(base.smallestScreenWidthDp, base.densityDpi)
        if (fontScale == base.fontScale && factor == 1.0f) return null

        val config = Configuration(base)
        config.fontScale = fontScale
        if (factor != 1.0f) {
            config.densityDpi = (base.densityDpi * factor).roundToInt()
            if (base.screenWidthDp > 0) {
                config.screenWidthDp = (base.screenWidthDp / factor).roundToInt()
            }
            if (base.screenHeightDp > 0) {
                config.screenHeightDp = (base.screenHeightDp / factor).roundToInt()
            }
            if (base.smallestScreenWidthDp > 0) {
                config.smallestScreenWidthDp =
                    (base.smallestScreenWidthDp / factor).roundToInt()
            }
        }
        return config
    }

    /** Wrap a base context (Application) with the normalized config. */
    fun wrap(base: Context): Context {
        // The scale guard must never keep the app from opening: on a
        // device where it misbehaves (e.g. some MIUI builds), fall
        // back to the untouched base context and open without it.
        return runCatching {
            val normalized = normalizedConfiguration(base.resources.configuration)
                ?: return base
            base.createConfigurationContext(normalized)
        }.getOrDefault(base)
    }
}

/**
 * Applies [ForgeScale] to every activity before it is created, so
 * store, details, profile, settings, dialogs and bottom sheets (all
 * inflated from the activity context) share the same normal scale.
 */
class ForgeScaleCallback : Application.ActivityLifecycleCallbacks {

    override fun onActivityPreCreated(activity: Activity, savedInstanceState: Bundle?) {
        // Same rule as ForgeScale.wrap: a failure here opens the
        // activity without the scale guard instead of crashing it.
        runCatching {
            val normalized =
                ForgeScale.normalizedConfiguration(activity.resources.configuration)
                    ?: return
            @Suppress("DEPRECATION")
            activity.applyOverrideConfiguration(normalized)
        }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
    override fun onActivityStarted(activity: Activity) {}
    override fun onActivityResumed(activity: Activity) {}
    override fun onActivityPaused(activity: Activity) {}
    override fun onActivityStopped(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
    override fun onActivityDestroyed(activity: Activity) {}
}
