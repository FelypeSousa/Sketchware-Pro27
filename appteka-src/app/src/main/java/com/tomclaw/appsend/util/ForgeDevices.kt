package com.tomclaw.appsend.util

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Calendar
import java.util.TimeZone

/**
 * "Install on another device" (Play Store style), on our own free
 * Supabase server (project forge-ia, same as Status Forge). Only the
 * public publishable key ships in the app; no secret key.
 *
 * A device registers itself under the signed-in Appteka account id
 * with its model and the user-installed apps + version codes, so the
 * other phone of the same account can show a real state per device:
 * Install / Update / Open. Commands travel through
 * forge_device_commands; the target device always asks its user and
 * the Android installer always confirms — never silent.
 *
 * Tables are created once by running devices-forge-supabase.sql in
 * the Supabase SQL Editor. Until then every call fails with
 * [DevicesException.tablesMissing] and the UI shows an honest
 * "server not activated yet" notice — never invented devices,
 * never a silent failure.
 */
object ForgeDevices {

    private const val BASE = "https://mhzegzovqtiqxchzlzjs.supabase.co"
    private const val KEY = "sb_publishable_Ilbeq9OTCjxxBUo6C9m5tA_Rgr8IxRM"
    private const val PREFS = "forge_devices"
    private const val KEY_ACCOUNT_ID = "account_id"

    const val ACTION_INSTALL = "install"
    const val ACTION_UPDATE = "update"
    const val ACTION_OPEN = "open"

    const val STATE_SENT = "sent"
    const val STATE_RECEIVED = "received"
    const val STATE_INSTALLING = "installing"
    const val STATE_DONE = "done"
    const val STATE_DECLINED = "declined"
    const val STATE_ERROR = "error"

    data class Device(
        val deviceId: String,
        val accountId: String,
        val model: String,
        val manufacturer: String,
        val androidVersion: String,
        val installed: Map<String, Long>,
        val lastSeenMs: Long,
    ) {
        fun installedVersionCode(packageName: String): Long? = installed[packageName]
    }

    data class Command(
        val id: String,
        val accountId: String,
        val fromDeviceId: String,
        val fromModel: String,
        val toDeviceId: String,
        val action: String,
        val appId: String,
        val packageName: String,
        val label: String,
        val versionName: String,
        val versionCode: Long,
        val state: String,
        val error: String?,
        val createdAtMs: Long,
    )

    class DevicesException(message: String, val tablesMissing: Boolean) :
        Exception(message)

    fun deviceId(context: Context): String = ForgeStatus.deviceId(context)

    fun modelName(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        return when {
            model.isBlank() -> manufacturer.ifBlank { "Android" }
            manufacturer.isBlank() -> model
            model.startsWith(manufacturer, ignoreCase = true) -> model
            else -> "$manufacturer $model"
        }
    }

    /** Last signed-in account seen on this device, if any. */
    fun cachedAccountId(context: Context): Int? {
        val value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_ACCOUNT_ID, -1)
        return value.takeIf { it > 0 }
    }

    fun cacheAccountId(context: Context, accountId: Int?) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (accountId == null || accountId <= 0) {
            prefs.edit().remove(KEY_ACCOUNT_ID).apply()
        } else {
            prefs.edit().putInt(KEY_ACCOUNT_ID, accountId).apply()
        }
    }

    /**
     * User-installed apps with version codes. System apps are left
     * out: the other device only needs to know about apps the store
     * can install/update/open.
     */
    fun installedApps(context: Context): Map<String, Long> {
        val result = LinkedHashMap<String, Long>()
        try {
            val packages = context.packageManager.getInstalledPackages(0)
            for (info in packages) {
                val appInfo = info.applicationInfo ?: continue
                if (appInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0) continue
                val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    info.longVersionCode
                } else {
                    @Suppress("DEPRECATION")
                    info.versionCode.toLong()
                }
                result[info.packageName] = code
                if (result.size >= 600) break
            }
        } catch (_: Throwable) {
            // A partial snapshot is still honest; an empty one shows
            // "not installed" and the target re-checks before acting.
        }
        return result
    }

    fun installedVersionCode(context: Context, packageName: String): Long? {
        return try {
            val info = context.packageManager.getPackageInfo(packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
        } catch (_: Throwable) {
            null
        }
    }

    /** Upserts this device under the account. Blocking: off UI thread. */
    fun register(context: Context, accountId: Int) {
        val installed = JSONObject()
        installedApps(context).forEach { (pkg, code) -> installed.put(pkg, code) }
        val payload = JSONObject()
            .put("device_id", deviceId(context))
            .put("account_id", accountId.toString())
            .put("model", modelName())
            .put("manufacturer", Build.MANUFACTURER.orEmpty())
            .put("android_version", Build.VERSION.RELEASE.orEmpty())
            .put("installed", installed)
            .put("last_seen", isoNow())
        request(
            "POST",
            "$BASE/rest/v1/forge_devices?on_conflict=device_id",
            payload.toString().toByteArray(Charsets.UTF_8),
            "application/json",
            prefer = "resolution=merge-duplicates,return=minimal",
        )
    }

    fun fetchDevices(accountId: Int): List<Device> {
        val body = request(
            "GET",
            "$BASE/rest/v1/forge_devices?select=*&account_id=eq.$accountId" +
                "&order=last_seen.desc&limit=20",
            null, null,
        )
        val devices = ArrayList<Device>()
        val array = JSONArray(body)
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("device_id")
            if (id.isBlank()) continue
            val installed = HashMap<String, Long>()
            val installedObj = obj.optJSONObject("installed")
            if (installedObj != null) {
                val keys = installedObj.keys()
                while (keys.hasNext()) {
                    val pkg = keys.next()
                    installed[pkg] = installedObj.optLong(pkg, -1L)
                }
            }
            devices.add(
                Device(
                    deviceId = id,
                    accountId = obj.optString("account_id"),
                    model = obj.optString("model").ifBlank { "Android" },
                    manufacturer = obj.optString("manufacturer"),
                    androidVersion = obj.optString("android_version"),
                    installed = installed,
                    lastSeenMs = parseTime(obj.optString("last_seen")),
                )
            )
        }
        return devices
    }

    /** Sends a command and returns its id. Blocking: off UI thread. */
    fun sendCommand(
        context: Context,
        accountId: Int,
        toDeviceId: String,
        action: String,
        appId: String,
        packageName: String,
        label: String,
        versionName: String,
        versionCode: Long,
    ): String {
        val payload = JSONObject()
            .put("account_id", accountId.toString())
            .put("from_device_id", deviceId(context))
            .put("from_model", modelName())
            .put("to_device_id", toDeviceId)
            .put("action", action)
            .put("app_id", appId)
            .put("package_name", packageName)
            .put("label", label)
            .put("version_name", versionName)
            .put("version_code", versionCode)
            .put("state", STATE_SENT)
        val body = request(
            "POST", "$BASE/rest/v1/forge_device_commands",
            payload.toString().toByteArray(Charsets.UTF_8),
            "application/json",
            prefer = "return=representation",
        )
        val array = JSONArray(body)
        val id = array.optJSONObject(0)?.optString("id").orEmpty()
        if (id.isBlank()) throw DevicesException("Empty command id: $body", false)
        return id
    }

    /** Pending commands addressed to this device, oldest first. */
    fun fetchPendingCommands(context: Context, accountId: Int): List<Command> {
        val me = enc(deviceId(context))
        val body = request(
            "GET",
            "$BASE/rest/v1/forge_device_commands?select=*" +
                "&account_id=eq.$accountId&to_device_id=eq.$me" +
                "&state=eq.$STATE_SENT&order=created_at.asc&limit=10",
            null, null,
        )
        return parseCommands(body)
    }

    fun fetchCommand(commandId: String): Command? {
        val body = request(
            "GET",
            "$BASE/rest/v1/forge_device_commands?select=*&id=eq.${enc(commandId)}&limit=1",
            null, null,
        )
        return parseCommands(body).firstOrNull()
    }

    fun updateCommandState(commandId: String, state: String, error: String? = null) {
        val payload = JSONObject()
            .put("state", state)
            .put("error", error ?: JSONObject.NULL)
            .put("updated_at", isoNow())
        request(
            "PATCH",
            "$BASE/rest/v1/forge_device_commands?id=eq.${enc(commandId)}",
            payload.toString().toByteArray(Charsets.UTF_8),
            "application/json",
            prefer = "return=minimal",
        )
    }

    private fun parseCommands(body: String): List<Command> {
        val commands = ArrayList<Command>()
        val array = JSONArray(body)
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            if (id.isBlank()) continue
            commands.add(
                Command(
                    id = id,
                    accountId = obj.optString("account_id"),
                    fromDeviceId = obj.optString("from_device_id"),
                    fromModel = obj.optString("from_model"),
                    toDeviceId = obj.optString("to_device_id"),
                    action = obj.optString("action"),
                    appId = obj.optString("app_id"),
                    packageName = obj.optString("package_name"),
                    label = obj.optString("label"),
                    versionName = obj.optString("version_name"),
                    versionCode = obj.optLong("version_code", -1L),
                    state = obj.optString("state"),
                    error = obj.optString("error").takeIf { it.isNotBlank() },
                    createdAtMs = parseTime(obj.optString("created_at")),
                )
            )
        }
        return commands
    }

    private fun enc(value: String): String =
        URLEncoder.encode(value, "UTF-8")

    private fun isoNow(): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        return String.format(
            "%04d-%02d-%02dT%02d:%02d:%02dZ",
            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE), cal.get(Calendar.SECOND),
        )
    }

    private fun parseTime(value: String): Long {
        val match = Regex(
            """(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})"""
        ).find(value) ?: return 0L
        val (y, mo, d, h, mi, s) = match.destructured
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.set(y.toInt(), mo.toInt() - 1, d.toInt(), h.toInt(), mi.toInt(), s.toInt())
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun request(
        method: String,
        url: String,
        body: ByteArray?,
        contentType: String?,
        prefer: String? = null,
    ): String {
        var connection: HttpURLConnection? = null
        try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = method
            connection.connectTimeout = 10000
            connection.readTimeout = 15000
            connection.setRequestProperty("apikey", KEY)
            connection.setRequestProperty("Authorization", "Bearer $KEY")
            if (contentType != null) {
                connection.setRequestProperty("Content-Type", contentType)
            }
            if (prefer != null) {
                connection.setRequestProperty("Prefer", prefer)
            }
            if (body != null) {
                connection.doOutput = true
                val out: OutputStream = connection.outputStream
                out.write(body)
                out.flush()
                out.close()
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream
            else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.readText().orEmpty()
            if (code !in 200..299) {
                val missing = code == 404 &&
                    (text.contains("PGRST205") || text.contains("forge_device"))
                throw DevicesException("HTTP $code: $text", missing)
            }
            return text
        } catch (e: DevicesException) {
            throw e
        } catch (e: Exception) {
            throw DevicesException(e.message ?: e.toString(), false)
        } finally {
            connection?.disconnect()
        }
    }
}
