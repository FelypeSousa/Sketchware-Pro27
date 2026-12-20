package com.tomclaw.appsend.screen.forge

import android.content.Context
import android.util.Log
import com.tomclaw.appsend.util.ErrorDetector
import io.reactivex.rxjava3.core.Single
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Real data of the official Sketchware Forge release on GitHub,
 * fetched from the release API so the Forge tab never goes stale:
 * the download URL, the APK size and the release notes always come
 * from the release itself. The last known release is cached in
 * SharedPreferences; with no cache and no network the tab keeps the
 * embedded fallback (v7.0.1 strings + [SKETCHWARE_FORGE_APK_URL]).
 * Nothing here invents stats: a field the release does not carry
 * stays null and the screen keeps its embedded text for it.
 */
data class ForgeReleaseInfo(
    val downloadUrl: String,
    /** Normalized "v7.0.2", or null when the release names no version. */
    val version: String?,
    /** Real asset size in bytes, 0 when unknown. */
    val sizeBytes: Long,
    /** Plain-text release notes, or null when the body is empty. */
    val whatsNew: String?
)

class ForgeReleaseProvider(context: Context) {

    private val appContext: Context = context.applicationContext

    /** Last known release, shown instantly while a fresh fetch runs. */
    fun cached(): ForgeReleaseInfo? {
        val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val url = prefs.getString(KEY_URL, null)?.takeIf { isTrustedDownloadUrl(it) }
            ?: return null
        return ForgeReleaseInfo(
            downloadUrl = url,
            version = prefs.getString(KEY_VERSION, null)?.takeIf { it.isNotBlank() },
            sizeBytes = prefs.getLong(KEY_SIZE, 0L),
            whatsNew = prefs.getString(KEY_WHATS_NEW, null)?.takeIf { it.isNotBlank() }
        )
    }

    fun lastFetchAt(): Long =
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_FETCHED_AT, 0L)

    /**
     * Fetches and caches the release. Subscribe on a background
     * scheduler. Failures are delivered as onError and never crash:
     * plain network trouble (offline, timeout, DNS) is only logged —
     * it is expected, and recording it would flood the error reports
     * and push real failures out of the history. Anything else (bad
     * HTTP status, unparseable JSON, missing APK asset, untrusted
     * URL) is recorded with the error detector, without opening the
     * error screen for what is only a background refresh.
     */
    fun fetch(): Single<ForgeReleaseInfo> = Single.fromCallable {
        try {
            val fetched = requestRelease()
            // A field the new release does not carry (version or
            // notes) keeps the last known value instead of reverting
            // to the older embedded text.
            val previous = cached()
            val info = fetched.copy(
                version = fetched.version ?: previous?.version,
                whatsNew = fetched.whatsNew ?: previous?.whatsNew
            )
            save(info)
            info
        } catch (error: IOException) {
            Log.w(TAG, "Forge release fetch failed (network)", error)
            throw error
        } catch (error: Throwable) {
            Log.w(TAG, "Forge release fetch failed", error)
            ErrorDetector.record(
                appContext,
                appContext.getString(com.tomclaw.appsend.R.string.forge_release_fetch_failed),
                error
            )
            throw error
        }
    }

    private fun requestRelease(): ForgeReleaseInfo {
        // HttpURLConnection like UpdateChecker, deliberately not the
        // shared OkHttpClient: that one carries the store cookie jar
        // and device-id/app-info interceptors, which must not leak
        // to GitHub.
        val connection = URL(RELEASE_API_URL).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            connection.setRequestProperty("User-Agent", "ApptekaForge")
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                // Includes 403/429 rate limiting: keep cache/fallback.
                throw IllegalStateException("GitHub release API respondeu HTTP $code")
            }
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            return parseRelease(JSONObject(text))
        } finally {
            connection.disconnect()
        }
    }

    private fun parseRelease(json: JSONObject): ForgeReleaseInfo {
        val assets = json.optJSONArray("assets")
            ?: throw IllegalStateException("Release do GitHub sem assets")
        var downloadUrl: String? = null
        var sizeBytes = 0L
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            if (asset.optString("name") == APK_ASSET_NAME) {
                downloadUrl = asset.optString("browser_download_url")
                sizeBytes = asset.optLong("size", 0L)
                break
            }
        }
        val url = downloadUrl?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Asset $APK_ASSET_NAME não encontrado na release")
        if (!isTrustedDownloadUrl(url)) {
            throw IllegalStateException("URL de download inesperada na release: $url")
        }
        return ForgeReleaseInfo(
            downloadUrl = url,
            version = parseVersion(json.optString("name"), json.optString("tag_name")),
            sizeBytes = sizeBytes.coerceAtLeast(0L),
            whatsNew = plainTextNotes(json.optString("body"))
        )
    }

    /**
     * The rolling tag ("sketchware-infinyte-latest") carries no
     * version, so it comes from the release name (e.g. "Sketchware
     * Forge v7.0.2") or, if a versioned tag is ever used, the tag.
     * The body is not searched: any number in the notes could be
     * mistaken for the version. No match means null and the screen
     * keeps the last known / embedded version text.
     */
    private fun parseVersion(name: String, tag: String): String? {
        val match = VERSION_REGEX.find(name) ?: VERSION_REGEX.find(tag) ?: return null
        return "v" + match.groupValues[1]
    }

    /** Release body is Markdown; the tab shows it as plain text. */
    private fun plainTextNotes(body: String): String? {
        if (body.isBlank()) return null
        val text = body
            .replace(Regex("!\\[[^]]*]\\([^)]*\\)"), "") // images
            .replace(Regex("\\[([^]]+)]\\([^)]*\\)"), "$1") // links keep label
            .replace(Regex("(?m)^#{1,6}\\s*"), "") // headings
            .replace(Regex("(?m)^\\s*[-*+]\\s+"), "• ") // bullets
            .replace("**", "")
            .replace("__", "")
            .replace("`", "")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
        if (text.isBlank()) return null
        return if (text.length > MAX_NOTES_LENGTH) {
            text.take(MAX_NOTES_LENGTH).trimEnd() + "…"
        } else {
            text
        }
    }

    private fun save(info: ForgeReleaseInfo) {
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_URL, info.downloadUrl)
            .putString(KEY_VERSION, info.version)
            .putLong(KEY_SIZE, info.sizeBytes)
            .putString(KEY_WHATS_NEW, info.whatsNew)
            .putLong(KEY_FETCHED_AT, System.currentTimeMillis())
            .apply()
    }

    private fun isTrustedDownloadUrl(url: String): Boolean = try {
        val parsed = URL(url)
        parsed.protocol == "https" &&
            (parsed.host == "github.com" || parsed.host.endsWith(".github.com"))
    } catch (_: Throwable) {
        false
    }

    private companion object {
        const val TAG = "ForgeRelease"
        const val RELEASE_API_URL =
            "https://api.github.com/repos/FelypeSousa/Sketchware-Pro27" +
                "/releases/tags/sketchware-infinyte-latest"
        const val APK_ASSET_NAME = "Sketchware-Infinyte.apk"
        const val PREFS = "forge_release"
        const val KEY_URL = "download_url"
        const val KEY_VERSION = "version"
        const val KEY_SIZE = "size_bytes"
        const val KEY_WHATS_NEW = "whats_new"
        const val KEY_FETCHED_AT = "fetched_at"
        const val MAX_NOTES_LENGTH = 1500
        val VERSION_REGEX = Regex("(?i)\\bv?(\\d+\\.\\d+(?:\\.\\d+)?)\\b")
    }
}
