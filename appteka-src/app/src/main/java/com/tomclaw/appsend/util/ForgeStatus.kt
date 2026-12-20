package com.tomclaw.appsend.util

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.TimeZone
import java.util.UUID

/**
 * Status Forge client: developers/users post news (text + image)
 * with reactions, on our own Supabase server (project forge-ia,
 * same as Forge Caça-Palavras / Forge Admin). Only the public
 * publishable key ships in the app; no secret key.
 *
 * Server tables are created once by Felipe running
 * status-forge-supabase.sql in the Supabase SQL Editor. Until
 * then every call fails with [StatusException.tablesMissing] and
 * the UI shows an honest "server not activated yet" notice —
 * never invented posts, never a silent failure.
 *
 * Identity is local, like Caça-Palavras: a permanent device id
 * plus the display name the user chooses. No Appteka login is
 * claimed and no seal is shown in Status.
 */
object ForgeStatus {

    private const val BASE = "https://aboffimmtcnizdtyefmc.supabase.co"
    private const val KEY = "sb_publishable_7ZsrypGQlryKwqOwIK8B1Q_RGPNrS2l"
    private const val PREFS = "forge_status"
    private const val KEY_DEVICE_ID = "device_id"
    private const val KEY_AUTHOR_NAME = "author_name"

    data class Post(
        val id: String,
        val authorId: String,
        val authorName: String,
        val text: String,
        val imageUrl: String?,
        val createdAtMs: Long,
        var likeCount: Int,
        var likedByMe: Boolean,
    )

    class StatusException(message: String, val tablesMissing: Boolean) :
        Exception(message)

    fun deviceId(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        var id = prefs.getString(KEY_DEVICE_ID, null)
        if (id.isNullOrBlank()) {
            id = "forge-" + UUID.randomUUID().toString()
            prefs.edit().putString(KEY_DEVICE_ID, id).apply()
        }
        return id
    }

    fun authorName(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_AUTHOR_NAME, "").orEmpty()

    fun saveAuthorName(context: Context, name: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_AUTHOR_NAME, name.trim()).apply()
    }

    /** Latest posts with reaction counts. Blocking: call off the UI thread. */
    fun fetchPosts(myDeviceId: String): List<Post> {
        val body = request(
            "GET",
            "$BASE/rest/v1/forge_status?select=*&order=created_at.desc&limit=50",
            null, null,
        )
        val likesBody = request(
            "GET",
            "$BASE/rest/v1/forge_status_likes?select=status_id,device_id&limit=2000",
            null, null,
        )
        val counts = HashMap<String, Int>()
        val mine = HashSet<String>()
        val likes = JSONArray(likesBody)
        for (i in 0 until likes.length()) {
            val like = likes.optJSONObject(i) ?: continue
            val statusId = like.optString("status_id")
            counts[statusId] = (counts[statusId] ?: 0) + 1
            if (like.optString("device_id") == myDeviceId) mine.add(statusId)
        }
        val posts = ArrayList<Post>()
        val array = JSONArray(body)
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            if (id.isBlank()) continue
            posts.add(
                Post(
                    id = id,
                    authorId = obj.optString("author_id"),
                    authorName = obj.optString("author_name"),
                    text = obj.optString("text"),
                    imageUrl = obj.optString("image_url").takeIf { it.isNotBlank() },
                    createdAtMs = parseTime(obj.optString("created_at")),
                    likeCount = counts[id] ?: 0,
                    likedByMe = id in mine,
                )
            )
        }
        return posts
    }

    fun createPost(authorId: String, authorName: String, text: String, imageUrl: String?) {
        val payload = JSONObject()
            .put("author_id", authorId)
            .put("author_name", authorName)
            .put("text", text)
            .put("image_url", imageUrl ?: JSONObject.NULL)
        request(
            "POST", "$BASE/rest/v1/forge_status",
            payload.toString().toByteArray(Charsets.UTF_8),
            "application/json",
        )
    }

    /** Uploads a JPEG to the public bucket and returns its public URL. */
    fun uploadImage(authorId: String, jpeg: ByteArray): String {
        val path = "$authorId/${System.currentTimeMillis()}.jpg"
        request(
            "POST", "$BASE/storage/v1/object/forge-status/$path",
            jpeg, "image/jpeg",
        )
        return "$BASE/storage/v1/object/public/forge-status/$path"
    }

    fun setLiked(postId: String, deviceId: String, liked: Boolean) {
        if (liked) {
            val payload = JSONObject()
                .put("status_id", postId)
                .put("device_id", deviceId)
            request(
                "POST", "$BASE/rest/v1/forge_status_likes",
                payload.toString().toByteArray(Charsets.UTF_8),
                "application/json",
            )
        } else {
            request(
                "DELETE",
                "$BASE/rest/v1/forge_status_likes?status_id=eq.$postId&device_id=eq.$deviceId",
                null, null,
            )
        }
    }

    fun deletePost(postId: String) {
        request(
            "DELETE", "$BASE/rest/v1/forge_status?id=eq.$postId",
            null, null,
        )
    }

    private fun parseTime(value: String): Long {
        // 2026-12-20T17:00:00.123456+00:00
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
                    (text.contains("PGRST205") || text.contains("Bucket not found") ||
                        text.contains("forge_status"))
                throw StatusException("HTTP $code: $text", missing)
            }
            return text
        } catch (e: StatusException) {
            throw e
        } catch (e: Exception) {
            throw StatusException(e.message ?: e.toString(), false)
        } finally {
            connection?.disconnect()
        }
    }
}
