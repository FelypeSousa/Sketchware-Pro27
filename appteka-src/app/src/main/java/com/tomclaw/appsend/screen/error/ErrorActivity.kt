package com.tomclaw.appsend.screen.error

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.tomclaw.appsend.R
import com.tomclaw.appsend.util.ErrorDetector

/**
 * Dedicated error screen: any failure routed here shows what failed in
 * plain language, the technical detail, and a primary Copy button.
 * Errors inside this screen only toast — never loop.
 */
class ErrorActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.error_activity)

        val title = intent.getStringExtra(EXTRA_TITLE)
            ?: getString(R.string.error_screen_title)
        val report = intent.getStringExtra(EXTRA_REPORT)
            ?: ErrorDetector.latest(this)
            ?: getString(R.string.error_screen_empty)

        ErrorDetector.markShown(this, report)
        findViewById<TextView>(R.id.error_title).text =
            getString(R.string.error_screen_title)
        findViewById<TextView>(R.id.error_message).text = title
        findViewById<TextView>(R.id.error_detail).text = report

        findViewById<MaterialButton>(R.id.error_copy).setOnClickListener {
            try {
                val clipboard =
                    getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(
                    ClipData.newPlainText(getString(R.string.error_screen_title), report)
                )
                Toast.makeText(this, R.string.error_screen_copied, Toast.LENGTH_SHORT)
                    .show()
            } catch (_: Throwable) {
                Toast.makeText(this, R.string.error_screen_copy_failed, Toast.LENGTH_SHORT)
                    .show()
            }
        }
        findViewById<MaterialButton>(R.id.error_share).setOnClickListener {
            try {
                startActivity(
                    Intent.createChooser(
                        ErrorDetector.shareIntent(report),
                        getString(R.string.error_screen_share)
                    )
                )
            } catch (_: Throwable) {
                Toast.makeText(this, R.string.error_screen_copy_failed, Toast.LENGTH_SHORT)
                    .show()
            }
        }
        findViewById<MaterialButton>(R.id.error_back).setOnClickListener {
            finish()
        }
    }

    companion object {
        private const val EXTRA_TITLE = "error_title"
        private const val EXTRA_REPORT = "error_report"

        fun createIntent(context: Context, title: String, report: String): Intent =
            Intent(context, ErrorActivity::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_REPORT, report)
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
    }
}
