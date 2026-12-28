package com.tomclaw.appsend.screen.splash

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.tomclaw.appsend.R
import com.tomclaw.appsend.screen.home.HomeActivity

/**
 * Branded cold-start splash. Shows briefly, then forwards to [HomeActivity]
 * preserving the incoming intent (action, data, categories and extras), so
 * launcher shortcuts and any future entry points keep working. Deep links
 * target their own activities directly and never pass through here.
 */
class SplashActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private var navigated = false

    private val navigateRunnable = Runnable { openHome() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Even if the splash layout fails on some OEM build, still
        // forward to Home instead of closing on the launcher tap.
        runCatching { setContentView(R.layout.splash_activity) }
        handler.postDelayed(navigateRunnable, SPLASH_DELAY_MS)
    }

    override fun onDestroy() {
        handler.removeCallbacks(navigateRunnable)
        super.onDestroy()
    }

    private fun openHome() {
        if (navigated || isFinishing || isDestroyed) return
        navigated = true
        val homeIntent = Intent(this, HomeActivity::class.java).apply {
            // Preserve how the app was opened (shortcut actions, extras, data).
            action = intent.action
            data = intent.data
            intent.categories?.forEach { category ->
                if (category != Intent.CATEGORY_LAUNCHER) addCategory(category)
            }
            intent.extras?.let { putExtras(it) }
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        try {
            startActivity(homeIntent)
        } catch (_: Throwable) {
            runCatching {
                startActivity(Intent(this, HomeActivity::class.java))
            }
        }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    private companion object {
        const val SPLASH_DELAY_MS = 800L
    }
}
