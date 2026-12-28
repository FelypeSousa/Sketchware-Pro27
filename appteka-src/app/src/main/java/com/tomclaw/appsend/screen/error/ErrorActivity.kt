package com.tomclaw.appsend.screen.error

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.tomclaw.appsend.R
import com.tomclaw.appsend.util.ErrorDetector

/**
 * Dedicated error screen: any failure routed here shows what failed in
 * plain language, the technical detail, and a primary Copy button.
 *
 * Built ONLY from plain framework views with hard-coded colors — no
 * Material components, no layout inflation, no theme attributes. If
 * the thing that crashed was the theme/overlay itself (the exact
 * failure this screen exists for), this screen must still open;
 * an error screen that crashes on open locks the user out with the
 * app closing on every launcher tap.
 */
class ErrorActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val title = runCatching {
            intent.getStringExtra(EXTRA_TITLE)
        }.getOrNull() ?: runCatching {
            getString(R.string.error_screen_title)
        }.getOrDefault("Algo deu errado")
        val report = runCatching {
            intent.getStringExtra(EXTRA_REPORT)
        }.getOrNull() ?: runCatching {
            ErrorDetector.latest(this)
        }.getOrNull() ?: runCatching {
            getString(R.string.error_screen_empty)
        }.getOrDefault(title)

        runCatching { ErrorDetector.markShown(this, report) }
        try {
            setContentView(buildView(title, report))
        } catch (_: Throwable) {
            runCatching {
                setContentView(TextView(this).apply {
                    text = "$title\n\n$report"
                    setTextIsSelectable(true)
                    setPadding(48, 48, 48, 48)
                })
            }
        }
    }

    private fun buildView(title: String, report: String): LinearLayout {
        val dark = (resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val bg = if (dark) Color.rgb(0x12, 0x12, 0x14) else Color.WHITE
        val primary = if (dark) Color.WHITE else Color.rgb(0x1A, 0x1A, 0x1A)
        val secondary = if (dark) Color.rgb(0xB0, 0xB0, 0xB5)
        else Color.rgb(0x55, 0x55, 0x55)
        val orange = Color.rgb(0xF9, 0x6D, 0x00)
        fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(20), dp(24), dp(20), dp(20))
        }
        root.addView(TextView(this).apply {
            text = runCatching { getString(R.string.error_screen_title) }
                .getOrDefault("Algo deu errado")
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primary)
        })
        root.addView(TextView(this).apply {
            text = title
            textSize = 16f
            setTextColor(secondary)
            setPadding(0, dp(8), 0, dp(16))
        })
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
            addView(TextView(this@ErrorActivity).apply {
                text = report
                textSize = 12f
                typeface = Typeface.MONOSPACE
                setTextColor(primary)
                setTextIsSelectable(true)
                setPadding(dp(12), dp(12), dp(12), dp(12))
            })
        }
        root.addView(scroll)

        fun actionButton(
            labelRes: Int,
            fallback: String,
            primaryBtn: Boolean,
            action: () -> Unit
        ) = Button(this).apply {
            text = runCatching { getString(labelRes) }.getOrDefault(fallback)
            isAllCaps = false
            textSize = 16f
            gravity = Gravity.CENTER
            if (primaryBtn) {
                setBackgroundColor(orange)
                setTextColor(Color.WHITE)
            } else {
                setTextColor(orange)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(54)
            ).apply { topMargin = dp(10) }
            setOnClickListener { runCatching { action() } }
        }

        root.addView(actionButton(R.string.error_screen_copy, "Copiar erro", true) {
            try {
                val clipboard =
                    getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(
                    ClipData.newPlainText("Appteka Forge", report)
                )
                Toast.makeText(this, R.string.error_screen_copied, Toast.LENGTH_SHORT)
                    .show()
            } catch (_: Throwable) {
                runCatching {
                    Toast.makeText(
                        this, R.string.error_screen_copy_failed, Toast.LENGTH_SHORT
                    ).show()
                }
            }
        })
        root.addView(actionButton(R.string.error_screen_share, "Compartilhar", false) {
            try {
                startActivity(
                    Intent.createChooser(
                        ErrorDetector.shareIntent(report),
                        runCatching { getString(R.string.error_screen_share) }
                            .getOrDefault("Compartilhar")
                    )
                )
            } catch (_: Throwable) {
                runCatching {
                    Toast.makeText(
                        this, R.string.error_screen_copy_failed, Toast.LENGTH_SHORT
                    ).show()
                }
            }
        })
        root.addView(actionButton(R.string.error_screen_back, "Voltar", false) {
            finish()
        })
        return root
    }

    companion object {
        private const val EXTRA_TITLE = "error_title"
        private const val EXTRA_REPORT = "error_report"

        fun createIntent(context: Context, title: String, report: String): Intent =
            Intent(context, ErrorActivity::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_REPORT, report)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
    }
}
