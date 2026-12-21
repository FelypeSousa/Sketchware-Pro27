package com.tomclaw.appsend.util

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.tomclaw.appsend.BuildConfig
import com.tomclaw.appsend.R
import com.tomclaw.appsend.screen.home.HomeActivity
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Receiving side of "Install on another device". When the store
 * opens (and every 25s while home is in front) this device registers
 * itself under the signed-in account and looks for pending commands.
 * A command always asks the user here first; install/update then
 * download the APK from the store and hand it to the Android
 * installer, which confirms again — never silent, never hidden.
 * The outcome is written back so the sending device sees it.
 */
object ForgeDeviceCommands {

    private const val POLL_MS = 25_000L
    private const val CHANNEL_ID = "forge_devices"
    private val checking = AtomicBoolean(false)
    private val handler = Handler(Looper.getMainLooper())
    private var pollingActivity: Activity? = null
    private val handledIds = HashSet<String>()

    /** Called when the signed-in account becomes known (or changes). */
    fun onAccountKnown(activity: Activity, accountId: Int?) {
        ForgeDevices.cacheAccountId(activity, accountId)
        if (accountId != null) {
            checkNow(activity, accountId)
            startPolling(activity)
        }
    }

    /** Called when home comes to front; uses the cached account. */
    fun onHomeResumed(activity: Activity) {
        val accountId = ForgeDevices.cachedAccountId(activity) ?: return
        checkNow(activity, accountId)
        startPolling(activity)
    }

    private fun startPolling(activity: Activity) {
        if (pollingActivity === activity) return
        pollingActivity = activity
        handler.postDelayed(object : Runnable {
            override fun run() {
                val current = pollingActivity ?: return
                if (current.isFinishing || current.isDestroyed) {
                    pollingActivity = null
                    return
                }
                ForgeDevices.cachedAccountId(current)?.let { checkNow(current, it) }
                handler.postDelayed(this, POLL_MS)
            }
        }, POLL_MS)
    }

    fun checkNow(activity: Activity, accountId: Int) {
        if (!checking.compareAndSet(false, true)) return
        Thread {
            try {
                ForgeDevices.register(activity, accountId)
                val pending = ForgeDevices.fetchPendingCommands(activity, accountId)
                for (command in pending) {
                    synchronized(handledIds) {
                        if (!handledIds.add(command.id)) continue
                    }
                    try {
                        ForgeDevices.updateCommandState(
                            command.id, ForgeDevices.STATE_RECEIVED
                        )
                    } catch (_: Throwable) {
                        // The dialog still shows; state sync retries on
                        // the next outcome write.
                    }
                    activity.runOnUiThread {
                        if (activity.isFinishing || activity.isDestroyed) {
                            notifyPending(activity, command)
                        } else {
                            askUser(activity, accountId, command)
                        }
                    }
                }
            } catch (_: Throwable) {
                // Background check: a missing server or no network
                // must not interrupt using the store. The devices
                // sheet surfaces the same error visibly on demand.
            } finally {
                checking.set(false)
            }
        }.start()
    }

    private fun askUser(activity: Activity, accountId: Int, command: ForgeDevices.Command) {
        val messageRes = when (command.action) {
            ForgeDevices.ACTION_UPDATE -> R.string.devices_request_update
            ForgeDevices.ACTION_OPEN -> R.string.devices_request_open
            else -> R.string.devices_request_install
        }
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.devices_request_title)
            .setMessage(
                activity.getString(
                    messageRes,
                    command.fromModel.ifBlank { "Appteka Forge" },
                    command.label.ifBlank { command.packageName }
                )
            )
            .setPositiveButton(R.string.devices_accept) { _, _ ->
                execute(activity, accountId, command)
            }
            .setNegativeButton(R.string.devices_decline) { _, _ ->
                writeState(command.id, ForgeDevices.STATE_DECLINED)
            }
            .setOnCancelListener {
                writeState(command.id, ForgeDevices.STATE_DECLINED)
            }
            .show()
    }

    private fun execute(activity: Activity, accountId: Int, command: ForgeDevices.Command) {
        if (command.action == ForgeDevices.ACTION_OPEN) {
            val intent = activity.packageManager
                .getLaunchIntentForPackage(command.packageName)
            if (intent == null) {
                Toast.makeText(
                    activity, R.string.non_launchable_package, Toast.LENGTH_LONG
                ).show()
                writeState(
                    command.id, ForgeDevices.STATE_ERROR,
                    activity.getString(R.string.non_launchable_package)
                )
            } else {
                activity.startActivity(intent)
                writeState(command.id, ForgeDevices.STATE_DONE)
            }
            return
        }
        Toast.makeText(
            activity,
            activity.getString(
                R.string.devices_downloading,
                command.label.ifBlank { command.packageName }
            ),
            Toast.LENGTH_LONG
        ).show()
        Thread {
            try {
                writeStateBlocking(command.id, ForgeDevices.STATE_INSTALLING)
                val apk = downloadApk(activity, command)
                activity.runOnUiThread {
                    if (activity.isFinishing || activity.isDestroyed) {
                        writeState(
                            command.id, ForgeDevices.STATE_ERROR,
                            activity.getString(R.string.devices_install_not_confirmed)
                        )
                        return@runOnUiThread
                    }
                    try {
                        val uri: Uri = FileProvider.getUriForFile(
                            activity,
                            BuildConfig.APPLICATION_ID + ".provider",
                            apk
                        )
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "application/vnd.android.package-archive")
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                        }
                        activity.startActivity(intent)
                        watchInstall(activity, accountId, command)
                    } catch (error: Throwable) {
                        writeState(command.id, ForgeDevices.STATE_ERROR, error.message)
                        ErrorDetector.show(
                            activity,
                            activity.getString(R.string.error_screen_title),
                            error
                        )
                    }
                }
            } catch (error: Throwable) {
                writeState(
                    command.id, ForgeDevices.STATE_ERROR,
                    activity.getString(R.string.devices_download_failed) +
                        " " + (error.message ?: "")
                )
                activity.runOnUiThread {
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        ErrorDetector.show(
                            activity,
                            activity.getString(R.string.devices_download_failed),
                            error
                        )
                    }
                }
            }
        }.start()
    }

    /** Waits for the installed version to reach the target. */
    private fun watchInstall(activity: Activity, accountId: Int, command: ForgeDevices.Command) {
        Thread {
            val deadline = System.currentTimeMillis() + 3 * 60 * 1000
            while (System.currentTimeMillis() < deadline) {
                Thread.sleep(4000)
                val installed = ForgeDevices.installedVersionCode(
                    activity, command.packageName
                )
                if (installed != null && installed >= command.versionCode) {
                    writeStateBlocking(command.id, ForgeDevices.STATE_DONE)
                    try {
                        ForgeDevices.register(activity, accountId)
                    } catch (_: Throwable) {
                    }
                    return@Thread
                }
            }
            writeStateBlocking(
                command.id, ForgeDevices.STATE_ERROR,
                activity.getString(R.string.devices_install_not_confirmed)
            )
        }.start()
    }

    /**
     * Fetches a fresh download link from the store API (links expire,
     * so the sender never passes one along) and downloads the APK,
     * verifying the SHA-1 the store publishes when present.
     */
    private fun downloadApk(activity: Activity, command: ForgeDevices.Command): File {
        val locale = Locale.getDefault().language.ifBlank { "en" }
        val infoUrl = "https://appteka.store/api/1/app/info?package=" +
            URLEncoder.encode(command.packageName, "UTF-8") +
            "&locale=" + URLEncoder.encode(locale, "UTF-8")
        val infoBody = httpGet(infoUrl)
        val result = JSONObject(infoBody).optJSONObject("result")
            ?: throw IllegalStateException("Empty store response")
        val link = result.optString("link")
        if (link.isBlank()) throw IllegalStateException("No download link from store")
        val expectedSha1 = result.optJSONObject("info")?.optString("sha1").orEmpty()

        val dir = File(activity.cacheDir, "forge-devices").apply { mkdirs() }
        val apk = File(dir, command.packageName + ".apk")
        val tmp = File(dir, command.packageName + ".apk.tmp")
        var connection: HttpURLConnection? = null
        try {
            connection = URL(link).openConnection() as HttpURLConnection
            connection.connectTimeout = 15000
            connection.readTimeout = 60000
            connection.instanceFollowRedirects = true
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            val digest = MessageDigest.getInstance("SHA-1")
            connection.inputStream.use { input ->
                tmp.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                    }
                }
            }
            if (expectedSha1.isNotBlank()) {
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actual.equals(expectedSha1, ignoreCase = true)) {
                    tmp.delete()
                    throw IllegalStateException("SHA-1 mismatch")
                }
            }
            if (apk.exists()) apk.delete()
            if (!tmp.renameTo(apk)) {
                tmp.copyTo(apk, overwrite = true)
                tmp.delete()
            }
            return apk
        } finally {
            connection?.disconnect()
        }
    }

    private fun httpGet(url: String): String {
        var connection: HttpURLConnection? = null
        try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = 10000
            connection.readTimeout = 20000
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream
            else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.readText().orEmpty()
            if (code !in 200..299) throw IllegalStateException("HTTP $code: $text")
            return text
        } finally {
            connection?.disconnect()
        }
    }

    private fun writeState(commandId: String, state: String, error: String? = null) {
        Thread { writeStateBlocking(commandId, state, error) }.start()
    }

    private fun writeStateBlocking(commandId: String, state: String, error: String? = null) {
        try {
            ForgeDevices.updateCommandState(commandId, state, error)
        } catch (_: Throwable) {
            // The sender keeps the last known state; nothing is faked.
        }
    }

    private fun notifyPending(activity: Activity, command: ForgeDevices.Command) {
        try {
            val manager = activity.getSystemService(Context.NOTIFICATION_SERVICE)
                as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        activity.getString(R.string.devices_sheet_title),
                        NotificationManager.IMPORTANCE_DEFAULT
                    )
                )
            }
            val intent = Intent(activity, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pending = PendingIntent.getActivity(
                activity,
                command.id.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(activity, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(
                    activity.getString(
                        R.string.devices_notification_title,
                        command.fromModel.ifBlank { "Appteka Forge" }
                    )
                )
                .setContentText(activity.getString(R.string.devices_notification_text))
                .setContentIntent(pending)
                .setAutoCancel(true)
                .build()
            manager.notify(command.id.hashCode(), notification)
        } catch (_: Throwable) {
            // Notification is a fallback; the command stays pending
            // and is asked again next time the store opens.
            synchronized(handledIds) { handledIds.remove(command.id) }
        }
    }
}
