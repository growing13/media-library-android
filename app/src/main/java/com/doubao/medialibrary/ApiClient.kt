package com.doubao.medialibrary

import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class ApiException(val code: Int, message: String) : Exception(message)

data class LibInfo(val id: String, val label: String, val count: Int)
data class Profile(val mediaOnline: Boolean, val total: Int, val libraries: List<LibInfo>)

data class MediaSummary(
    val id: Int,
    val libId: String,
    val libLabel: String,
    val code: String,
    val title: String,
    val shortName: String,
    val actors: List<String>,
    val genres: List<String>,
    val date: String,
    val posterUrl: String,
    val hasSubtitle: Boolean,
    val videoCount: Int,
    val ltxUpdate: Boolean
)

data class LibraryPage(
    val page: Int,
    val pages: Int,
    val total: Int,
    val items: List<MediaSummary>
)

data class SubtitleInfo(
    val name: String,
    val lang: String,
    val vttUrl: String,
    val srtUrl: String
)

data class VideoFile(
    val name: String,
    val ext: String,
    val size: Long,
    val codec: String,
    val isHevc: Boolean,
    val streamUrl: String,
    val subtitleName: String,
    val subtitle: SubtitleInfo?
)

data class ActorInfo(val name: String, val role: String)

data class MediaDetail(
    val id: Int,
    val libId: String,
    val libLabel: String,
    val code: String,
    val title: String,
    val shortName: String,
    val note: String,
    val date: String,
    val genres: List<String>,
    val actors: List<ActorInfo>,
    val posterUrl: String,
    val fanartUrl: String,
    val online: Boolean,
    val hasSubtitle: Boolean,
    val videos: List<VideoFile>,
    val subtitles: List<SubtitleInfo>
)

object ApiClient {
    private const val PREFS = "media_library_prefs"
    private const val KEY_BASE = "base_url"
    private const val KEY_COOKIE = "session_cookie"
    private const val KEY_USER = "username"
    private const val KEY_PASS = "password"

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    @Volatile
    var baseUrl: String = ""
    @Volatile
    var cookie: String = ""

    fun init(context: Context) {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        baseUrl = sp.getString(KEY_BASE, "") ?: ""
        cookie = sp.getString(KEY_COOKIE, "") ?: ""
    }

    fun isLoggedIn(): Boolean = baseUrl.isNotBlank() && cookie.isNotBlank()

    fun saveSession(context: Context, base: String, cookieValue: String, user: String, pass: String) {
        baseUrl = base.trimEnd('/')
        cookie = cookieValue
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_BASE, baseUrl)
            .putString(KEY_COOKIE, cookie)
            .putString(KEY_USER, user)
            .putString(KEY_PASS, pass)
            .apply()
    }

    fun savedCredentials(context: Context): Triple<String, String, String> {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Triple(
            sp.getString(KEY_BASE, "") ?: "",
            sp.getString(KEY_USER, "") ?: "",
            sp.getString(KEY_PASS, "") ?: ""
        )
    }

    fun logout(context: Context) {
        cookie = ""
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .remove(KEY_COOKIE)
            .apply()
    }

    fun absolute(path: String): String {
        if (path.startsWith("http://") || path.startsWith("https://")) return path
        return baseUrl.trimEnd('/') + (if (path.startsWith("/")) path else "/$path")
    }

    fun login(base: String, user: String, pass: String): String {
        val cleanBase = base.trim().trimEnd('/')
        if (cleanBase.isBlank()) throw ApiException(-1, "请填写服务器地址")
        val body = JSONObject().put("username", user).put("password", pass)
            .toString().toRequestBody(JSON_MEDIA)
        val req = Request.Builder()
            .url(cleanBase + "/login")
            .header("Accept", "application/json")
            .post(body)
            .build()
        try {
            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string() ?: ""
                val json = try {
                    if (text.isNotBlank()) JSONObject(text) else JSONObject()
                } catch (e: Exception) {
                    JSONObject()
                }
                if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
                    throw ApiException(resp.code, json.optString("error", "登录失败（HTTP ${resp.code}）"))
                }
                val cookies = resp.headers("Set-Cookie")
                    .map { it.substringBefore(";").trim() }
                    .filter { it.contains("=") }
                if (cookies.isEmpty()) throw ApiException(-1, "服务器没有返回登录会话")
                return cookies.joinToString("; ")
            }
        } catch (e: ApiException) {
            throw e
        } catch (e: IOException) {
            throw ApiException(-1, "连接失败：${e.message ?: "请检查服务器地址和网络"}")
        }
    }

    private fun request(method: String, path: String, body: JSONObject? = null): JSONObject {
        val b = Request.Builder().url(absolute(path)).header("Accept", "application/json")
        if (cookie.isNotEmpty()) b.header("Cookie", cookie)
        when (method.uppercase()) {
            "POST" -> b.post((body ?: JSONObject()).toString().toRequestBody(JSON_MEDIA))
            else -> b.get()
        }
        try {
            http.newCall(b.build()).execute().use { resp ->
                val text = resp.body?.string() ?: ""
                if (resp.code == 401) throw ApiException(401, "登录已过期，请重新登录")
                if (!resp.isSuccessful) {
                    throw ApiException(resp.code, "HTTP ${resp.code}：${text.take(160)}")
                }
                val json = try {
                    JSONObject(text)
                } catch (e: Exception) {
                    throw ApiException(-1, "服务器返回格式异常")
                }
                if (!json.optBoolean("ok", true)) {
                    throw ApiException(-1, json.optString("error", "请求失败"))
                }
                return json
            }
        } catch (e: ApiException) {
            throw e
        } catch (e: IOException) {
            throw ApiException(-1, "连接失败：${e.message ?: "请检查网络"}")
        }
    }

    fun getProfile(): Profile {
        val j = request("GET", "/api/app/profile")
        val libs = mutableListOf<LibInfo>()
        val arr = j.optJSONArray("libraries") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            libs.add(
                LibInfo(
                    id = o.optString("id"),
                    label = o.optString("label"),
                    count = o.optInt("count", 0)
                )
            )
        }
        return Profile(
            mediaOnline = j.optBoolean("media_online", false),
            total = j.optInt("total", 0),
            libraries = libs
        )
    }

    private fun parseMediaSummary(o: JSONObject): MediaSummary {
        fun strList(key: String): List<String> {
            val a = o.optJSONArray(key) ?: return emptyList()
            val out = mutableListOf<String>()
            for (i in 0 until a.length()) {
                val s = a.optString(i, "")
                if (s.isNotBlank()) out.add(s)
            }
            return out
        }
        return MediaSummary(
            id = o.optInt("id", 0),
            libId = o.optString("lib_id"),
            libLabel = o.optString("lib_label"),
            code = o.optString("code"),
            title = o.optString("title"),
            shortName = o.optString("short_name"),
            actors = strList("actors"),
            genres = strList("genres"),
            date = o.optString("date"),
            posterUrl = o.optString("poster_url"),
            hasSubtitle = o.optBoolean("has_subtitle", false),
            videoCount = o.optInt("video_count", 0),
            ltxUpdate = o.optBoolean("ltx_update", false)
        )
    }

    fun getLibrary(lib: String, query: String, filter: String, page: Int, perPage: Int = 30): LibraryPage {
        val sb = StringBuilder("/api/app/library?page=").append(page).append("&per_page=").append(perPage)
        if (lib.isNotBlank()) sb.append("&lib=").append(URLEncoder.encode(lib, "UTF-8"))
        if (query.isNotBlank()) sb.append("&q=").append(URLEncoder.encode(query, "UTF-8"))
        if (filter.isNotBlank()) sb.append("&filter=").append(URLEncoder.encode(filter, "UTF-8"))
        val j = request("GET", sb.toString())
        val items = mutableListOf<MediaSummary>()
        val arr = j.optJSONArray("items") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            items.add(parseMediaSummary(o))
        }
        return LibraryPage(
            page = j.optInt("page", page),
            pages = j.optInt("pages", 1),
            total = j.optInt("total", 0),
            items = items
        )
    }

    private fun parseSubtitle(o: JSONObject?): SubtitleInfo? {
        if (o == null) return null
        return SubtitleInfo(
            name = o.optString("name"),
            lang = o.optString("lang"),
            vttUrl = o.optString("vtt_url"),
            srtUrl = o.optString("srt_url")
        )
    }

    fun getMedia(id: Int): MediaDetail {
        val j = request("GET", "/api/app/media/$id")
        val m = j.optJSONObject("media") ?: throw ApiException(-1, "影片数据为空")

        val genres = mutableListOf<String>()
        m.optJSONArray("genres")?.let { a ->
            for (i in 0 until a.length()) genres.add(a.optString(i, ""))
        }

        val actors = mutableListOf<ActorInfo>()
        m.optJSONArray("actors")?.let { a ->
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                actors.add(ActorInfo(o.optString("name"), o.optString("role")))
            }
        }

        val videos = mutableListOf<VideoFile>()
        m.optJSONArray("videos")?.let { a ->
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                videos.add(
                    VideoFile(
                        name = o.optString("name"),
                        ext = o.optString("ext"),
                        size = o.optLong("size", 0L),
                        codec = o.optString("codec"),
                        isHevc = o.optBoolean("is_hevc", false),
                        streamUrl = o.optString("stream_url"),
                        subtitleName = o.optString("subtitle_name"),
                        subtitle = parseSubtitle(o.optJSONObject("subtitle"))
                    )
                )
            }
        }

        val subs = mutableListOf<SubtitleInfo>()
        m.optJSONArray("subtitles")?.let { a ->
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                subs.add(
                    SubtitleInfo(
                        name = o.optString("name"),
                        lang = o.optString("lang"),
                        vttUrl = o.optString("vtt_url"),
                        srtUrl = o.optString("srt_url")
                    )
                )
            }
        }

        return MediaDetail(
            id = m.optInt("id", id),
            libId = m.optString("lib_id"),
            libLabel = m.optString("lib_label"),
            code = m.optString("code"),
            title = m.optString("title"),
            shortName = m.optString("short_name"),
            note = m.optString("note"),
            date = m.optString("date"),
            genres = genres,
            actors = actors,
            posterUrl = m.optString("poster_url"),
            fanartUrl = m.optString("fanart_url"),
            online = m.optBoolean("online", false),
            hasSubtitle = m.optBoolean("has_subtitle", false),
            videos = videos,
            subtitles = subs
        )
    }

    fun getJson(url: String): JSONObject = request("GET", url)
}