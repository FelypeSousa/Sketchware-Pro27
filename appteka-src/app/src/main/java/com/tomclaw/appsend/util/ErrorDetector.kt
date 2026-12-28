package com.tomclaw.appsend.util

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import com.tomclaw.appsend.BuildConfig
import com.tomclaw.appsend.R
import com.tomclaw.appsend.screen.error.ErrorActivity
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Forge error detector: every failure worth telling the user about is
 * recorded locally (never sent anywhere automatically) and can be
 * opened on the dedicated error screen with a Copy button.
 */
object ErrorDetector {

    private const val DIR = "error_reports"
    private const val PENDING_CRASH = "pending_crash.txt"
    private const val MAX_REPORTS = 20
    private const val PREFS = "forge_error_detector"
    private const val KEY_SHOWN = "shown_report_hashes"

    fun init(app: Application) {
        val previous = try {
            Thread.getDefaultUncaughtExceptionHandler()
        } catch (_: Throwable) {
            null
        }
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val report = buildReport(app, "O aplicativo fechou inesperadamente", error)
                save(app, report)
                File(dir(app), PENDING_CRASH).writeText(report)
            } catch (_: Throwable) {
                // Never mask the original crash.
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** Record a handled failure and return the full report text. */
    fun record(context: Context, title: String, error: Throwable? = null): String {
        val report = buildReport(context, title, error)
        try {
            save(context, report)
        } catch (_: Throwable) {
        }
        return report
    }

    /** Record and immediately open the dedicated error screen. */
    fun show(context: Context, title: String, error: Throwable? = null) {
        val report = record(context, title, error)
        try {
            context.startActivity(ErrorActivity.createIntent(context, title, report))
        } catch (_: Throwable) {
        }
    }

    fun pendingCrash(context: Context): String? =
        // The detector itself must never keep the app from opening.
        try {
            pendingCrashInternal(context)
        } catch (_: Throwable) {
            null
        }

    private fun pendingCrashInternal(context: Context): String? {
        val file = File(dir(context), PENDING_CRASH)
        if (!file.exists()) return null
        val text = try {
            file.readText()
        } catch (_: Throwable) {
            null
        }
        // Consume first, whatever happens next: a pending crash is
        // shown at most once and Voltar/Fechar dismisses it forever.
        try {
            file.delete()
        } catch (_: Throwable) {
        }
        val report = text?.takeIf { it.isNotBlank() } ?: return null
        // Reports from an older build stay in history only; after an
        // update the error screen must not reopen with a stale crash.
        // The version line is localized ("Versão do aplicativo:",
        // "App version:", "Версия приложения:", "应用版本："), so match
        // the language-independent "x.y.z (versionCode)" shape in the
        // report header instead of any localized label. Searching only
        // the first lines keeps stack-trace text from matching, and
        // the "Android: 13 (API 33)" line cannot match because it has
        // no dotted version before the parentheses.
        val reportVersion = Regex("""\b\d+(?:\.\d+){1,3}\s*\((\d+)\)""").find(
            report.lineSequence().take(10).joinToString("\n")
        )?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (reportVersion != null && reportVersion < BuildConfig.VERSION_CODE) {
            return null
        }
        if (!markShown(context, report)) return null
        return report
    }

    /** Returns false when this exact report was already shown. */
    fun markShown(context: Context, report: String): Boolean {
        return try {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val shown = prefs.getStringSet(KEY_SHOWN, emptySet())?.toMutableSet()
                ?: mutableSetOf()
            val hash = report.hashCode().toString()
            if (hash in shown) {
                false
            } else {
                shown.add(hash)
                // Keep only the most recent hashes.
                val trimmed = shown.toList().takeLast(MAX_REPORTS).toSet()
                prefs.edit().putStringSet(KEY_SHOWN, trimmed).commit()
                true
            }
        } catch (_: Throwable) {
            true
        }
    }

    fun latest(context: Context): String? =
        reports(context).firstOrNull()?.let {
            try {
                it.readText()
            } catch (_: Throwable) {
                null
            }
        }

    fun clear(context: Context) {
        reports(context).forEach { runCatching { it.delete() } }
    }

    fun shareIntent(report: String): Intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, report)
        }

    private fun dir(context: Context): File =
        File(context.filesDir, DIR).apply { mkdirs() }

    private fun reports(context: Context): List<File> =
        dir(context).listFiles()
            ?.filter { it.name.startsWith("error_") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()

    private fun save(context: Context, report: String) {
        val file = File(dir(context), "error_${System.currentTimeMillis()}.txt")
        file.writeText(report)
        reports(context).drop(MAX_REPORTS).forEach { runCatching { it.delete() } }
    }

    private fun buildReport(context: Context, title: String, error: Throwable?): String {
        val time = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())
            .format(Date())
        val stack = error?.let {
            val writer = StringWriter()
            it.printStackTrace(PrintWriter(writer))
            writer.toString()
        }
        return buildString {
            appendLine(context.getString(R.string.error_report_header))
            appendLine(context.getString(R.string.error_report_when, time))
            appendLine(context.getString(R.string.error_report_what, title))
            appendLine(context.getString(R.string.error_report_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE))
            appendLine(context.getString(R.string.error_report_device, Build.MANUFACTURER, Build.MODEL))
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            if (stack != null) {
                appendLine()
                appendLine(context.getString(R.string.error_report_technical))
                append(stack)
            }
        }
    }
}

// test.18
