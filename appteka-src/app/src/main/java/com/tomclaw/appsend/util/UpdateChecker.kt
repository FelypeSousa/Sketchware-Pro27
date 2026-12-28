package com.tomclaw.appsend.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.tomclaw.appsend.BuildConfig
import com.tomclaw.appsend.R
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

/**
 * Forge in-app update system. Checks a small JSON manifest Felipe
 * controls on the appteka-build branch; never the official Appteka
 * update. Manifest fields: versionCode, versionName, apkUrl,
 * sha256 (optional), notesPt, notesEn.
 */
object UpdateChecker {

    private const val MANIFEST_URL =
        "https://raw.githubusercontent.com/FelypeSousa/Sketchware-Pro27/appteka-build/appteka-update.json"
    private const val PREFS = "forge_updates"
    private const val KEY_LAST_CHECK = "last_check"
    private const val KEY_SNOOZE_UNTIL = "snooze_until"
    private const val DAY_MS = 24L * 60 * 60 * 1000

    data class UpdateInfo(
        val versionCode: Int,
        val versionName: String,
        val apkUrl: String,
        val sha256: String?,
        val notes: String
    )

    /** Automatic check: at most once per day, respects snooze. */
    fun checkOnStart(activity: Activity) {
        // Optional on open: never block/crash the store opening.
        runCatching { checkOnStartInternal(activity) }
    }

    private fun checkOnStartInternal(activity: Activity) {
        if (activity.isFinishing || activity.isDestroyed) return
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - prefs.getLong(KEY_LAST_CHECK, 0) < DAY_MS) return
        if (now < prefs.getLong(KEY_SNOOZE_UNTIL, 0)) return
        prefs.edit().putLong(KEY_LAST_CHECK, now).apply()
        check(activity, manual = false)
    }

    fun check(activity: Activity, manual: Boolean) {
        Thread {
            try {
                val info = fetchManifest()
                activity.runOnUiThread {
                    if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                    // Do not stack the update dialog over another
                    // foreground screen (e.g. the error screen). A
                    // manual check from Settings is resumed normally.
                    val owner = activity as? LifecycleOwner
                    if (owner != null &&
                        !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
                    ) {
                        return@runOnUiThread
                    }
                    if (info != null && info.versionCode > BuildConfig.VERSION_CODE) {
                        runCatching { showUpdateDialog(activity, info) }
                    } else if (manual) {
                        Toast.makeText(
                            activity, R.string.update_up_to_date, Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            } catch (error: Throwable) {
                if (manual) {
                    activity.runOnUiThread {
                        ErrorDetector.show(
                            activity,
                            activity.getString(R.string.update_check_failed),
                            error
                        )
                    }
                }
            }
        }.start()
    }

    private fun fetchManifest(): UpdateInfo? {
        val connection = URL(MANIFEST_URL).openConnection() as HttpURLConnection
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.setRequestProperty("Cache-Control", "no-cache")
        val text = connection.inputStream.bufferedReader().use { it.readText() }
        val json = JSONObject(text)
        val pt = Locale.getDefault().language == "pt"
        return UpdateInfo(
            versionCode = json.optInt("versionCode", 0),
            versionName = json.optString("versionName"),
            apkUrl = json.optString("apkUrl"),
            sha256 = json.optString("sha256").takeIf { it.isNotBlank() },
            notes = if (pt) json.optString("notesPt") else json.optString("notesEn")
        )
    }

    private fun showUpdateDialog(activity: Activity, info: UpdateInfo) {
        val message = buildString {
            append(activity.getString(R.string.update_available_message, info.versionName))
            if (info.notes.isNotBlank()) {
                append("\n\n")
                append(info.notes)
            }
        }
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.update_available_title)
            .setMessage(message)
            .setPositiveButton(R.string.update_now) { _, _ ->
                downloadAndInstall(activity, info)
            }
            .setNegativeButton(R.string.update_later) { dialog, _ ->
                activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putLong(KEY_SNOOZE_UNTIL, System.currentTimeMillis() + DAY_MS)
                    .apply()
                dialog.dismiss()
            }
            .show()
    }

    private fun downloadAndInstall(activity: Activity, info: UpdateInfo) {
        if (info.apkUrl.isBlank()) {
            ErrorDetector.show(
                activity,
                activity.getString(R.string.update_no_url),
                IllegalStateException("apkUrl vazio no manifesto de atualização")
            )
            return
        }
        val progressBar = ProgressBar(
            activity, null, android.R.attr.progressBarStyleHorizontal
        ).apply { max = 100 }
        val percent = TextView(activity).apply { text = "0%" }
        val container = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (24 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad)
            addView(progressBar)
            addView(percent)
        }
        val dialog = MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.update_downloading)
            .setView(container)
            .setCancelable(false)
            .show()

        Thread {
            try {
                val dir = File(activity.cacheDir, "apk_cache").apply { mkdirs() }
                val file = File(dir, "appteka-forge-update.apk")
                val connection = URL(info.apkUrl).openConnection() as HttpURLConnection
                connection.connectTimeout = 20000
                connection.readTimeout = 60000
                connection.instanceFollowRedirects = true
                val total = connection.contentLengthLong
                var done = 0L
                connection.inputStream.use { input ->
                    file.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            done += read
                            if (total > 0) {
                                val pct = (done * 100 / total).toInt()
                                activity.runOnUiThread {
                                    progressBar.progress = pct
                                    percent.text = "$pct%"
                                }
                            }
                        }
                    }
                }
                if (info.sha256 != null) {
                    val digest = MessageDigest.getInstance("SHA-256")
                    file.inputStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            digest.update(buffer, 0, read)
                        }
                    }
                    val actual = digest.digest().joinToString("") { "%02x".format(it) }
                    if (!actual.equals(info.sha256, ignoreCase = true)) {
                        throw IllegalStateException(
                            "SHA-256 do APK baixado não confere com o manifesto"
                        )
                    }
                }
                activity.runOnUiThread {
                    dialog.dismiss()
                    install(activity, file)
                }
            } catch (error: Throwable) {
                activity.runOnUiThread {
                    dialog.dismiss()
                    ErrorDetector.show(
                        activity,
                        activity.getString(R.string.update_download_failed),
                        error
                    )
                }
            }
        }.start()
    }

    private fun install(activity: Activity, file: File) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !activity.packageManager.canRequestPackageInstalls()
            ) {
                MaterialAlertDialogBuilder(activity)
                    .setTitle(R.string.update_install_permission_title)
                    .setMessage(R.string.update_install_permission_message)
                    .setPositiveButton(R.string.update_open_settings) { _, _ ->
                        activity.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:" + activity.packageName)
                            )
                        )
                    }
                    .setNegativeButton(R.string.update_later, null)
                    .show()
                return
            }
            val uri = FileProvider.getUriForFile(
                activity, activity.packageName + ".provider", file
            )
            activity.startActivity(
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        } catch (error: Throwable) {
            ErrorDetector.show(
                activity,
                activity.getString(R.string.update_install_failed),
                error
            )
        }
    }
}
