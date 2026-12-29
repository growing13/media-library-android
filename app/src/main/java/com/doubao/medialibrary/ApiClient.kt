package com.doubao.medialibrary

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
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
    val hasZhSubtitle: Boolean = false,
    val videoCount: Int,
    val ltxUpdate: Boolean,
    val status: String = "",
    val note: String = ""
)

data class LibraryPage(
    val page: Int,
    val pages: Int,
    val total: Int,
    val items: List<MediaSummary>,
    val deletedMatches: List<DeletedHistoryItem> = emptyList(),
    val wishMatches: List<WishItem> = emptyList(),
    val notFoundCode: String = ""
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

data class PlaylistMembership(val id: Int, val name: String, val checked: Boolean)

data class MediaDetail(
    val id: Int,
    val libId: String,
    val libLabel: String,
    val code: String,
    val title: String,
    val shortName: String,
    val name: String,
    val note: String,
    val date: String,
    val genres: List<String>,
    val actors: List<ActorInfo>,
    val posterUrl: String,
    val fanartUrl: String,
    val online: Boolean,
    val hasSubtitle: Boolean,
    val hasZhSubtitle: Boolean = false,
    val videos: List<VideoFile>,
    val subtitles: List<SubtitleInfo>,
    val status: String = "",
    val ltxUpdate: Boolean = false,
    val playlists: List<PlaylistMembership> = emptyList()
)

data class ActorSummary(
    val name: String,
    val count: Int,
    val gender: String,
    val isFavorite: Boolean,
    val avatarUrl: String
)

data class ActorsPage(
    val page: Int,
    val pages: Int,
    val total: Int,
    val favCount: Int,
    val items: List<ActorSummary>
)

data class ActorExtraInfo(
    val birthDate: String = "",
    val height: String = "",
    val bloodType: String = "",
    val birthplace: String = "",
    val bust: String = "",
    val waist: String = "",
    val hip: String = "",
    val cup: String = "",
    val aliases: List<String> = emptyList(),
    val summary: String = ""
) {
    fun isEmpty(): Boolean =
        birthDate.isBlank() && height.isBlank() && bloodType.isBlank() && birthplace.isBlank() &&
            bust.isBlank() && waist.isBlank() && hip.isBlank() && cup.isBlank() &&
            aliases.isEmpty() && summary.isBlank()
}

data class ActorDetail(
    val name: String,
    val gender: String,
    val avatarUrl: String,
    val isFavorite: Boolean,
    val favoriteNote: String,
    val info: ActorExtraInfo,
    val libraryCount: Int,
    val deletedCount: Int,
    val deletedItems: List<DeletedHistoryItem>,
    val page: Int,
    val pages: Int,
    val total: Int,
    val items: List<MediaSummary>
)

data class GenreInfo(val name: String, val count: Int)

data class DeletedHistoryItem(
    val id: Int,
    val code: String,
    val num: String,
    val title: String,
    val folderName: String,
    val note: String,
    val actors: List<String>,
    val genres: List<String>,
    val deletedAtStr: String
)

data class DeletedHistoryPage(
    val page: Int,
    val pages: Int,
    val total: Int,
    val restoredCount: Int,
    val items: List<DeletedHistoryItem>
)

data class WishItem(
    val id: Int,
    val code: String,
    val title: String,
    val actors: List<String>,
    val note: String,
    val addedAtStr: String,
    val matchedId: Int = 0,
    val matchedName: String = "",
    val matchedPosterUrl: String = ""
)

data class PlaylistInfo(
    val id: Int,
    val name: String,
    val description: String,
    val itemCount: Int,
    val missingCount: Int,
    val createdAtStr: String,
    val coverUrl: String
)

data class PlaylistFilm(
    val playlistItemId: Int,
    val missing: Boolean,
    val media: MediaSummary
)

data class RandomResult(val total: Int, val items: List<MediaSummary>)

data class SubSearchItem(
    val id: String,
    val name: String,
    val fileName: String,
    val lang: String,
    val ext: String
)

data class SubPreview(
    val name: String,
    val ext: String,
    val lang: String,
    val encoding: String,
    val size: Long,
    val text: String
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
        .readTimeout(60, TimeUnit.SECONDS)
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
        // 不再保留明文密码
        if (sp.contains(KEY_PASS)) {
            sp.edit().remove(KEY_PASS).apply()
        }
    }

    fun isLoggedIn(): Boolean = baseUrl.isNotBlank() && cookie.isNotBlank()

    fun saveSession(context: Context, base: String, cookieValue: String, user: String, @Suppress("UNUSED_PARAMETER") pass: String) {
        baseUrl = base.trimEnd('/')
        cookie = cookieValue
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_BASE, baseUrl)
            .putString(KEY_COOKIE, cookie)
            .putString(KEY_USER, user)
            .remove(KEY_PASS)
            .apply()
    }

    fun savedCredentials(context: Context): Triple<String, String, String> {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Triple(
            sp.getString(KEY_BASE, "") ?: "",
            sp.getString(KEY_USER, "") ?: "",
            ""
        )
    }

    fun savedUser(context: Context): String {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_USER, "") ?: ""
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
                val parsed = try {
                    if (text.isNotBlank()) JSONObject(text) else null
                } catch (e: Exception) {
                    null
                }
                if (resp.code == 401) throw ApiException(401, "登录已过期，请重新登录")
                if (!resp.isSuccessful) {
                    val msg = parsed?.optString("error")?.takeIf { it.isNotBlank() }
                        ?: "HTTP ${resp.code}：${text.take(160)}"
                    throw ApiException(resp.code, msg)
                }
                val json = parsed ?: throw ApiException(-1, "服务器返回格式异常")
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

    private fun post(path: String, body: JSONObject = JSONObject()): JSONObject = request("POST", path, body)

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
    private fun qenc(s: String): String = URLEncoder.encode(s, "UTF-8")

    fun getProfile(): Profile {
        val j = request("GET", "/api/app/profile")
        val libs = mutableListOf<LibInfo>()
        val arr = j.optJSONArray("libraries") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            libs.add(LibInfo(o.optString("id"), o.optString("label"), o.optInt("count", 0)))
        }
        return Profile(j.optBoolean("media_online", false), j.optInt("total", 0), libs)
    }

    private fun strList(o: JSONObject, key: String): List<String> {
        val a = o.optJSONArray(key) ?: return emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until a.length()) {
            val s = a.optString(i, "")
            if (s.isNotBlank()) out.add(s)
        }
        return out
    }

    private fun parseMediaSummary(o: JSONObject): MediaSummary {
        return MediaSummary(
            id = o.optInt("id", 0),
            libId = o.optString("lib_id"),
            libLabel = o.optString("lib_label"),
            code = o.optString("code"),
            title = o.optString("title"),
            shortName = o.optString("short_name"),
            actors = strList(o, "actors"),
            genres = strList(o, "genres"),
            date = o.optString("date"),
            posterUrl = o.optString("poster_url"),
            hasSubtitle = o.optBoolean("has_subtitle", false),
            hasZhSubtitle = o.optBoolean("has_zh_subtitle", false),
            videoCount = o.optInt("video_count", 0),
            ltxUpdate = o.optBoolean("ltx_update", false),
            status = o.optString("status"),
            note = o.optString("note")
        )
    }

    private fun parseWishItem(o: JSONObject): WishItem {
        return WishItem(
            id = o.optInt("id", 0),
            code = o.optString("code"),
            title = o.optString("title"),
            actors = strList(o, "actors"),
            note = o.optString("note"),
            addedAtStr = o.optString("added_at_str"),
            matchedId = o.optInt("matched_id", 0),
            matchedName = o.optString("matched_name"),
            matchedPosterUrl = o.optString("matched_poster_url")
        )
    }

    private fun parseDeletedItem(o: JSONObject): DeletedHistoryItem {
        return DeletedHistoryItem(
            id = o.optInt("id", 0),
            code = o.optString("code"),
            num = o.optString("num"),
            title = o.optString("title"),
            folderName = o.optString("folder_name"),
            note = o.optString("note"),
            actors = strList(o, "actors"),
            genres = strList(o, "genres"),
            deletedAtStr = o.optString("deleted_at_str")
        )
    }

    fun getLibrary(
        lib: String,
        query: String,
        filter: String,
        page: Int,
        perPage: Int = 30,
        sort: String = "mtime_desc"
    ): LibraryPage {
        val sb = StringBuilder("/api/app/library?page=").append(page)
            .append("&per_page=").append(perPage)
            .append("&sort=").append(qenc(sort))
        if (lib.isNotBlank()) sb.append("&lib=").append(qenc(lib))
        if (query.isNotBlank()) sb.append("&q=").append(qenc(query))
        if (filter.isNotBlank()) sb.append("&filter=").append(qenc(filter))
        val j = request("GET", sb.toString())
        val items = mutableListOf<MediaSummary>()
        val arr = j.optJSONArray("items") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            items.add(parseMediaSummary(o))
        }
        val dm = mutableListOf<DeletedHistoryItem>()
        j.optJSONArray("deleted_matches")?.let { a ->
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { dm.add(parseDeletedItem(it)) }
        }
        val wm = mutableListOf<WishItem>()
        j.optJSONArray("wish_matches")?.let { a ->
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { wm.add(parseWishItem(it)) }
        }
        return LibraryPage(
            page = j.optInt("page", page),
            pages = j.optInt("pages", 1),
            total = j.optInt("total", 0),
            items = items,
            deletedMatches = dm,
            wishMatches = wm,
            notFoundCode = j.optString("not_found")
        )
    }

    fun getRandom(): RandomResult {
        val j = request("GET", "/api/app/random")
        val arr = j.optJSONArray("items") ?: JSONArray()
        val items = mutableListOf<MediaSummary>()
        for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { items.add(parseMediaSummary(it)) }
        return RandomResult(j.optInt("total", 0), items)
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
                subs.add(SubtitleInfo(o.optString("name"), o.optString("lang"), o.optString("vtt_url"), o.optString("srt_url")))
            }
        }

        val actors = mutableListOf<ActorInfo>()
        m.optJSONArray("actors")?.let { a ->
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                actors.add(ActorInfo(o.optString("name"), o.optString("role")))
            }
        }

        val playlists = mutableListOf<PlaylistMembership>()
        m.optJSONArray("playlists")?.let { a ->
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                playlists.add(PlaylistMembership(o.optInt("id"), o.optString("name"), o.optBoolean("checked")))
            }
        }

        // 详情接口若未直接透出 has_zh_subtitle，则用同番号兜底查一次列表数据
        var zhSubtitle = m.optBoolean("has_zh_subtitle", false)
        if (!zhSubtitle && m.optBoolean("has_subtitle", false)) {
            try {
                val q = m.optString("code").ifBlank { m.optString("short_name") }
                if (q.isNotBlank()) {
                    val page = getLibrary("", q, "", 1, perPage = 10)
                    val hit = page.items.firstOrNull { it.id == m.optInt("id", id) }
                        ?: page.items.firstOrNull { it.code.equals(m.optString("code"), ignoreCase = true) }
                    if (hit != null) zhSubtitle = hit.hasZhSubtitle
                }
            } catch (_: Exception) {
            }
        }

        return MediaDetail(
            id = m.optInt("id", id),
            libId = m.optString("lib_id"),
            libLabel = m.optString("lib_label"),
            code = m.optString("code"),
            title = m.optString("title"),
            shortName = m.optString("short_name"),
            name = m.optString("name"),
            note = m.optString("note"),
            date = m.optString("date"),
            genres = strList(m, "genres"),
            actors = actors,
            posterUrl = m.optString("poster_url"),
            fanartUrl = m.optString("fanart_url"),
            online = m.optBoolean("online", false),
            hasSubtitle = m.optBoolean("has_subtitle", false),
            hasZhSubtitle = zhSubtitle,
            videos = videos,
            subtitles = subs,
            status = m.optString("status"),
            ltxUpdate = m.optBoolean("ltx_update", false),
            playlists = playlists
        )
    }

    fun setStatus(name: String, status: String?): JSONObject {
        val body = JSONObject().put("name", name).put("status", status ?: JSONObject.NULL)
        return post("/api/status", body)
    }

    fun saveNote(name: String, note: String): JSONObject {
        return post("/api/nfo_note", JSONObject().put("name", name).put("note", note))
    }

    fun saveGenres(name: String, genres: List<String>): JSONObject {
        val arr = JSONArray()
        genres.forEach { arr.put(it) }
        return post("/api/nfo_genres", JSONObject().put("name", name).put("genres", arr))
    }

    fun getActors(gender: String, favOnly: Boolean, query: String, page: Int, perPage: Int = 60): ActorsPage {
        val sb = StringBuilder("/api/app/actors?page=").append(page).append("&per_page=").append(perPage)
        if (gender.isNotBlank()) sb.append("&gender=").append(qenc(gender))
        if (favOnly) sb.append("&fav=1")
        if (query.isNotBlank()) sb.append("&q=").append(qenc(query))
        val j = request("GET", sb.toString())
        val items = mutableListOf<ActorSummary>()
        j.optJSONArray("items")?.let { a ->
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                items.add(
                    ActorSummary(
                        name = o.optString("name"),
                        count = o.optInt("count", 0),
                        gender = o.optString("gender"),
                        isFavorite = o.optBoolean("is_favorite", false),
                        avatarUrl = o.optString("avatar_url")
                    )
                )
            }
        }
        return ActorsPage(
            page = j.optInt("page", page),
            pages = j.optInt("pages", 1),
            total = j.optInt("total", 0),
            favCount = j.optInt("fav_count", 0),
            items = items
        )
    }

    fun getActor(name: String, page: Int = 1): ActorDetail {
        val j = request("GET", "/api/app/actor/${enc(name)}?page=$page")
        val infoObj = j.optJSONObject("info") ?: JSONObject()
        val info = ActorExtraInfo(
            birthDate = infoObj.optString("birth_date"),
            height = infoObj.optString("height"),
            bloodType = infoObj.optString("blood_type"),
            birthplace = infoObj.optString("birthplace"),
            bust = infoObj.optString("bust"),
            waist = infoObj.optString("waist"),
            hip = infoObj.optString("hip"),
            cup = infoObj.optString("cup"),
            aliases = strList(infoObj, "aliases"),
            summary = infoObj.optString("summary")
        )
        val deleted = mutableListOf<DeletedHistoryItem>()
        j.optJSONArray("deleted_items")?.let { a ->
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { deleted.add(parseDeletedItem(it)) }
        }
        val items = mutableListOf<MediaSummary>()
        j.optJSONArray("items")?.let { a ->
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { items.add(parseMediaSummary(it)) }
        }
        return ActorDetail(
            name = j.optString("name", name),
            gender = j.optString("gender", "unknown"),
            avatarUrl = j.optString("avatar_url"),
            isFavorite = j.optBoolean("is_favorite", false),
            favoriteNote = j.optString("favorite_note"),
            info = info,
            libraryCount = j.optInt("library_count", 0),
            deletedCount = j.optInt("deleted_count", 0),
            deletedItems = deleted,
            page = j.optInt("page", page),
            pages = j.optInt("pages", 1),
            total = j.optInt("total", 0),
            items = items
        )
    }

    fun setActorFavorite(name: String, favorite: Boolean): JSONObject {
        return post("/api/actor_favorite", JSONObject().put("name", name).put("favorite", favorite))
    }

    fun getGenres(): List<GenreInfo> {
        val j = request("GET", "/api/app/genres")
        val out = mutableListOf<GenreInfo>()
        j.optJSONArray("items")?.let { a ->
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                out.add(GenreInfo(o.optString("name"), o.optInt("count", 0)))
            }
        }
        return out
    }

    fun getGenre(name: String, page: Int, perPage: Int = 30): LibraryPage {
        val j = request("GET", "/api/app/genre/${enc(name)}?page=$page&per_page=$perPage")
        val items = mutableListOf<MediaSummary>()
        j.optJSONArray("items")?.let { a ->
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { items.add(parseMediaSummary(it)) }
        }
        return LibraryPage(
            page = j.optInt("page", page),
            pages = j.optInt("pages", 1),
            total = j.optInt("total", 0),
            items = items
        )
    }

    fun getDeletedHistory(query: String, page: Int, perPage: Int = 30): DeletedHistoryPage {
        val sb = StringBuilder("/api/app/deleted_history?page=").append(page).append("&per_page=").append(perPage)
        if (query.isNotBlank()) sb.append("&q=").append(qenc(query))
        val j = request("GET", sb.toString())
        val items = mutableListOf<DeletedHistoryItem>()
        j.optJSONArray("items")?.let { a ->
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { items.add(parseDeletedItem(it)) }
        }
        return DeletedHistoryPage(
            page = j.optInt("page", page),
            pages = j.optInt("pages", 1),
            total = j.optInt("total", 0),
            restoredCount = j.optInt("restored_count", 0),
            items = items
        )
    }

    fun deleteHistoryEntry(id: Int): JSONObject = post("/api/deleted_history/delete", JSONObject().put("id", id))
    fun historyToWishlist(id: Int): JSONObject = post("/api/deleted_history/to_wishlist", JSONObject().put("id", id))

    fun getWishlist(): List<WishItem> {
        val j = request("GET", "/api/app/wishlist")
        val out = mutableListOf<WishItem>()
        j.optJSONArray("items")?.let { a ->
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { out.add(parseWishItem(it)) }
        }
        return out
    }

    fun addWish(code: String, title: String, actors: List<String>, note: String): JSONObject {
        val arr = JSONArray()
        actors.forEach { arr.put(it) }
        return post(
            "/api/wishlist/add",
            JSONObject().put("code", code).put("title", title).put("actors", arr).put("note", note)
        )
    }

    fun removeWish(id: Int): JSONObject = post("/api/wishlist/remove", JSONObject().put("id", id))

    fun getPlaylists(): List<PlaylistInfo> {
        val j = request("GET", "/api/app/playlists")
        val out = mutableListOf<PlaylistInfo>()
        j.optJSONArray("items")?.let { a ->
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                out.add(
                    PlaylistInfo(
                        id = o.optInt("id"),
                        name = o.optString("name"),
                        description = o.optString("description"),
                        itemCount = o.optInt("item_count", 0),
                        missingCount = o.optInt("missing_count", 0),
                        createdAtStr = o.optString("created_at_str"),
                        coverUrl = o.optString("cover_url")
                    )
                )
            }
        }
        return out
    }

    fun getPlaylist(id: Int): Pair<PlaylistInfo, List<PlaylistFilm>> {
        val j = request("GET", "/api/app/playlist/$id")
        val p = j.optJSONObject("playlist") ?: throw ApiException(-1, "片单不存在")
        val info = PlaylistInfo(
            id = p.optInt("id", id),
            name = p.optString("name"),
            description = p.optString("description"),
            itemCount = p.optInt("total", 0),
            missingCount = 0,
            createdAtStr = p.optString("created_at_str"),
            coverUrl = ""
        )
        val films = mutableListOf<PlaylistFilm>()
        j.optJSONArray("items")?.let { a ->
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                val m = parseMediaSummary(o)
                films.add(
                    PlaylistFilm(
                        playlistItemId = o.optInt("playlist_item_id", 0),
                        missing = o.optBoolean("missing", false),
                        media = m
                    )
                )
            }
        }
        return Pair(info, films)
    }

    fun createPlaylist(name: String, desc: String): Int {
        val j = post("/api/playlist/create", JSONObject().put("name", name).put("description", desc))
        return j.optInt("id", 0)
    }

    fun updatePlaylist(id: Int, name: String, desc: String): JSONObject =
        post("/api/playlist/update", JSONObject().put("id", id).put("name", name).put("description", desc))

    fun deletePlaylist(id: Int): JSONObject = post("/api/playlist/delete", JSONObject().put("id", id))

    fun addToPlaylist(pid: Int, mediaName: String): JSONObject =
        post("/api/playlist/add", JSONObject().put("playlist_id", pid).put("name", mediaName))

    fun removeFromPlaylistByMedia(pid: Int, mediaName: String): JSONObject =
        post("/api/playlist/remove_by_media", JSONObject().put("playlist_id", pid).put("name", mediaName))

    fun removePlaylistItem(itemId: Int): JSONObject = post("/api/playlist/remove", JSONObject().put("id", itemId))

    fun prepareLtxExport(): JSONObject = post("/api/ltx/prepare_export")
    fun getLtxStatus(): JSONObject = request("GET", "/api/ltx/status")

    /** 下载服务端生成的 CSV 到手机「下载」目录，返回保存位置描述。 */
    fun downloadCsv(context: Context, path: String, filename: String): String {
        val req = Request.Builder().url(absolute(path)).header("Cookie", cookie).get().build()
        val bytes: ByteArray
        try {
            http.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw ApiException(401, "登录已过期，请重新登录")
                if (!resp.isSuccessful) throw ApiException(resp.code, "下载失败（HTTP ${resp.code}）")
                bytes = resp.body?.bytes() ?: throw ApiException(-1, "下载内容为空")
            }
        } catch (e: ApiException) {
            throw e
        } catch (e: IOException) {
            throw ApiException(-1, "下载失败：${e.message ?: "网络错误"}")
        }
        return saveToDownloads(context, filename, bytes, "text/csv")
    }

    /** 保存任意文本文件到手机「下载」目录，返回保存位置描述。 */
    fun saveTextToDownloads(context: Context, filename: String, text: String, mime: String = "text/plain"): String {
        return saveToDownloads(context, filename, text.toByteArray(Charsets.UTF_8), mime)
    }

    private fun saveToDownloads(context: Context, filename: String, bytes: ByteArray, mime: String = "text/csv"): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, filename)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw ApiException(-1, "无法创建下载文件")
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "下载/$filename"
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?: context.filesDir
                val f = java.io.File(dir, filename)
                f.writeBytes(bytes)
                f.absolutePath
            }
        } catch (e: ApiException) {
            throw e
        } catch (e: Exception) {
            throw ApiException(-1, "保存文件失败：${e.message}")
        }
    }

    // ---------- 字幕搜索 / 预览 / 保存（NAS 后端代理迅雷字幕源） ----------

    fun searchSubtitles(code: String): List<SubSearchItem> {
        val j = request("GET", "/api/app/subtitle/search?code=" + qenc(code.trim()))
        val out = mutableListOf<SubSearchItem>()
        j.optJSONArray("items")?.let { a ->
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                out.add(
                    SubSearchItem(
                        id = id,
                        name = o.optString("name"),
                        fileName = o.optString("file_name", o.optString("name")),
                        lang = o.optString("lang"),
                        ext = o.optString("ext")
                    )
                )
            }
        }
        return out
    }

    fun previewSubtitle(id: String): SubPreview {
        val j = request("GET", "/api/app/subtitle/preview?id=" + qenc(id))
        return SubPreview(
            name = j.optString("name"),
            ext = j.optString("ext"),
            lang = j.optString("lang"),
            encoding = j.optString("encoding"),
            size = j.optLong("size", 0L),
            text = j.optString("text")
        )
    }

    fun saveSubtitleToLibrary(mediaId: Int, id: String, videoIndex: Int): JSONObject {
        return post(
            "/api/app/subtitle/save",
            JSONObject()
                .put("media_id", mediaId)
                .put("id", id)
                .put("video_index", videoIndex)
        )
    }

    fun getJson(url: String): JSONObject = request("GET", url)
}