package com.tomclaw.appsend.util

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import com.tomclaw.appsend.BuildConfig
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

    fun init(app: Application) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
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

    fun pendingCrash(context: Context): String? {
        val file = File(dir(context), PENDING_CRASH)
        if (!file.exists()) return null
        val text = try {
            file.readText()
        } catch (_: Throwable) {
            null
        }
        try {
            file.delete()
        } catch (_: Throwable) {
        }
        return text?.takeIf { it.isNotBlank() }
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
            appendLine("Appteka Forge — relatório de erro")
            appendLine("Quando: $time")
            appendLine("O que falhou: $title")
            appendLine("Versão do aplicativo: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Aparelho: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            if (stack != null) {
                appendLine()
                appendLine("Detalhe técnico:")
                append(stack)
            }
        }
    }
}

// test.18
